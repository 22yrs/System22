package com.system22.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import com.system22.util.ChatUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.nio.file.*;

public class DataStore {

    private static final Logger LOG  = LoggerFactory.getLogger("System22/DataStore");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_DIR           = FabricLoader.getInstance().getConfigDir().resolve("System22");
    private static final Path SETTINGS_FILE        = CONFIG_DIR.resolve("settings").resolve("settings.json");
    private static final Path DATA_FILE            = CONFIG_DIR.resolve("data").resolve("data.json");
    private static final Path COMPOSTER_FILE       = CONFIG_DIR.resolve("data").resolve("composter.json");
    private static final Path SPLITS_FILE          = CONFIG_DIR.resolve("dungeon").resolve("splits.json");
    private static final Path TERMINAL_SPLITS_FILE = CONFIG_DIR.resolve("dungeon").resolve("terminal_splits.json");
    private static final Path SUB_SPLITS_FILE      = CONFIG_DIR.resolve("dungeon").resolve("sub_splits.json");

    public static Settings settings = new Settings();

    // Canonical split order matching dungeon progression — Lag always last
    private static final java.util.List<String> SPLIT_ORDER = java.util.List.of(
        "Blood Open", "Blood Clear", "Portal",
        "Bonzo", "Scarf", "Professor", "Thorn", "Livid",
        "Terracottas", "Giants", "Sadan",
        "Maxor", "Storm", "Terminals", "Goldor", "Necron", "Dragons",
        "Lag"
    );

    public static float puzzleX     = 10;
    public static float puzzleY     = 10;
    public static float puzzleScale = 1.0f;

    public static float clockX     = 10;
    public static float clockY     = 30;
    public static float clockScale = 1.0f;

    public static float splitsX     = 10;
    public static float splitsY     = 50;
    public static float splitsScale = 1.0f;

    public static float terminalX     = 10;
    public static float terminalY     = 70;
    public static float terminalScale = 1.0f;

    public static float exploShotX     = -1f; // -1 = unset, resolved to screen center on first render
    public static float exploShotY     = -1f;
    public static float exploShotScale = 1.0f;

    public static float termSplitX     = 10;
    public static float termSplitY     = 90;
    public static float termSplitScale = 1.0f;

    public static float simonProgressX     = 10;
    public static float simonProgressY     = 110;
    public static float simonProgressScale = 1.0f;

    public static float petSwapX     = -1f; // -1 = unset, resolved to screen-center on first render
    public static float petSwapY     = -1f;
    public static float petSwapScale = 1.0f;

    public static float tacticalX     = 10;
    public static float tacticalY     = 130;
    public static float tacticalScale = 1.0f;

    // Actionbar Parser custom HUD positions — id -> [x, y, scale]
    public static final java.util.Map<String, float[]> actionbarPos = new java.util.HashMap<>();
    private static final String[] AB_DEFAULT_IDS = {
        "health", "defense", "trueDefense", "mana", "manaUse", "skillXp",
        "secrets", "termLaser", "armorStacks", "ragAxe", "bits"
    };
    public static float[] getActionbarPos(String id) {
        float[] p = actionbarPos.get(id);
        if (p == null) {
            int idx = java.util.Arrays.asList(AB_DEFAULT_IDS).indexOf(id);
            p = new float[]{ 100f, 100f + Math.max(0, idx) * 12f, 1.0f };
            actionbarPos.put(id, p);
        }
        return p;
    }

    // Max % above current average before a split time is rejected (value 0.25 = 25% over)
    private static final java.util.Map<String, Double> SPLIT_OUTLIER_THRESHOLDS = java.util.Map.ofEntries(
        java.util.Map.entry("Blood Open",  0.75),
        java.util.Map.entry("Blood Clear", 0.25),
        java.util.Map.entry("Portal",      5.00),
        java.util.Map.entry("Terracottas", 0.50),
        java.util.Map.entry("Giants",      0.50),
        java.util.Map.entry("Sadan",       0.25),
        java.util.Map.entry("Maxor",       0.25),
        java.util.Map.entry("Storm",       0.25),
        java.util.Map.entry("Terminals",   0.50),
        java.util.Map.entry("Goldor",      1.00),
        java.util.Map.entry("Necron",      0.25),
        java.util.Map.entry("Dragons",     0.25),
        java.util.Map.entry("Bonzo",       0.75),
        java.util.Map.entry("Scarf",       0.75),
        java.util.Map.entry("Professor",   0.75),
        java.util.Map.entry("Thorn",       0.75),
        java.util.Map.entry("Livid",       0.75)
    );
    private static final double TERMINAL_OUTLIER_THRESHOLD = 0.50;

    /** Canonical sub-split order within each top-level split — used for stable JSON output. */
    private static final java.util.Map<String, java.util.List<String>> SUB_SPLIT_ORDER = java.util.Map.of(
        "Maxor",   java.util.List.of("crystals", "maxorEnd"),
        "Storm",   java.util.List.of("preEnrage", "postEnrage"),
        "Dragons", java.util.List.of("relics", "firstTwoDragons", "dragon3", "dragon4", "p5end")
    );

    /** Floor → SplitName → [avgSeconds, count] running averages. "Lag" is stored here too. */
    public static final java.util.Map<String, java.util.Map<String, double[]>> splitAverages = new java.util.HashMap<>();

    /**
     * Floor (F7/M7) → section name (S1–S4) → [avgRealSeconds, avgLagSeconds, count].
     * Matches the same style as splitAverages. Tick time = real - lag.
     */
    public static final java.util.Map<String, java.util.Map<String, double[]>> terminalAverages = new java.util.HashMap<>();

    /**
     * Floor → topSplit → subSplit → [avgSeconds, count]. F7/M7 only.
     * Used by DungeonSplits to make Est Run more accurate mid-phase.
     */
    public static final java.util.Map<String, java.util.Map<String, java.util.Map<String, double[]>>> subSplitAverages = new java.util.HashMap<>();

    /** Floors that have at least one real run recorded — used to skip seed-only floors when saving. */
    private static final java.util.Set<String> subSplitRealFloors = new java.util.HashSet<>();

    // "empty at" wall-clock timestamps — when OM / fuel will hit 0
    public static long    composterFueledAt      = -1;
    public static long    composterFuelAt        = -1;
    // Persisted upgrade tiers so drain rates survive between sessions
    public static int     composterSpeedTier     = 0;
    public static int     composterCostTier      = 0;
    // Must be true before /gfs auto-sends — set when upgrades screen is scanned
    public static boolean composterUpgradesScanned = false;

    // Personal best time (ms) for the practice Simon Says — -1 means none recorded yet.
    public static long    simonSaysPB              = -1;

    public static void load() {
        try {
            Files.createDirectories(SETTINGS_FILE.getParent());
            Files.createDirectories(DATA_FILE.getParent()); // also covers composter.json
            Files.createDirectories(SPLITS_FILE.getParent()); // also covers terminal_splits.json
        } catch (IOException e) {
            return;
        }

        if (Files.exists(SETTINGS_FILE)) {
            try (Reader r = Files.newBufferedReader(SETTINGS_FILE)) {
                Settings loaded = GSON.fromJson(r, Settings.class);
                if (loaded != null) settings = loaded;
            } catch (Exception e) {
                settings = new Settings();
            }
        }
        // clamp to valid range after load (tab count changed)
        int maxTab = 3; // 4 if dev mode, but clamp to non-dev max for safety
        if (settings.activeTab < 0 || settings.activeTab > maxTab) settings.activeTab = 0;

        // Load splits from splits.json; migrate from data.json if it doesn't exist yet
        if (Files.exists(SPLITS_FILE)) {
            try (Reader r = Files.newBufferedReader(SPLITS_FILE)) {
                loadSplitAverages(JsonParser.parseReader(r).getAsJsonObject());
            } catch (Exception e) { LOG.warn("[DataStore] Failed to load splits.json: {}", e.getMessage()); }
        }

        // Load sub-split averages (includes Terminals S1-S4 + Maxor/Storm/Dragons granular timings)
        if (Files.exists(SUB_SPLITS_FILE)) {
            try (Reader r = Files.newBufferedReader(SUB_SPLITS_FILE)) {
                loadSubSplitAverages(JsonParser.parseReader(r).getAsJsonObject());
            } catch (Exception e) { LOG.warn("[DataStore] Failed to load sub_splits.json: {}", e.getMessage()); }
        }

        // One-time migration from old standalone terminal_splits.json
        if (Files.exists(TERMINAL_SPLITS_FILE)) {
            try (Reader r = Files.newBufferedReader(TERMINAL_SPLITS_FILE)) {
                loadTerminalAverages(JsonParser.parseReader(r).getAsJsonObject());
                LOG.info("[DataStore] Migrated terminal_splits.json into sub_splits.json");
            } catch (Exception e) { LOG.warn("[DataStore] Failed to migrate terminal_splits.json: {}", e.getMessage()); }
            // Save into the new consolidated file, then delete the old one.
            for (String f : terminalAverages.keySet()) subSplitRealFloors.add(f);
            saveSubSplits();
            try { Files.delete(TERMINAL_SPLITS_FILE); } catch (IOException ignored) {}
        }

        if (Files.exists(DATA_FILE)) {
            try (Reader r = Files.newBufferedReader(DATA_FILE)) {
                JsonObject json = JsonParser.parseReader(r).getAsJsonObject();
                if (json.has("puzzleX"))           puzzleX           = json.get("puzzleX").getAsFloat();
                if (json.has("puzzleY"))           puzzleY           = json.get("puzzleY").getAsFloat();
                if (json.has("puzzleScale"))       puzzleScale       = json.get("puzzleScale").getAsFloat();
                if (json.has("clockX"))            clockX            = json.get("clockX").getAsFloat();
                if (json.has("clockY"))            clockY            = json.get("clockY").getAsFloat();
                if (json.has("clockScale"))        clockScale        = json.get("clockScale").getAsFloat();
                if (json.has("splitsX"))           splitsX           = json.get("splitsX").getAsFloat();
                if (json.has("splitsY"))           splitsY           = json.get("splitsY").getAsFloat();
                if (json.has("splitsScale"))       splitsScale       = json.get("splitsScale").getAsFloat();
                if (json.has("terminalX"))         terminalX         = json.get("terminalX").getAsFloat();
                if (json.has("terminalY"))         terminalY         = json.get("terminalY").getAsFloat();
                if (json.has("terminalScale"))     terminalScale     = json.get("terminalScale").getAsFloat();
                if (json.has("exploShotX"))        exploShotX        = json.get("exploShotX").getAsFloat();
                if (json.has("exploShotY"))        exploShotY        = json.get("exploShotY").getAsFloat();
                if (json.has("exploShotScale"))    exploShotScale    = json.get("exploShotScale").getAsFloat();
                if (json.has("termSplitX"))        termSplitX        = json.get("termSplitX").getAsFloat();
                if (json.has("termSplitY"))        termSplitY        = json.get("termSplitY").getAsFloat();
                if (json.has("termSplitScale"))    termSplitScale    = json.get("termSplitScale").getAsFloat();
                if (json.has("simonProgressX"))    simonProgressX    = json.get("simonProgressX").getAsFloat();
                if (json.has("simonProgressY"))    simonProgressY    = json.get("simonProgressY").getAsFloat();
                if (json.has("simonProgressScale")) simonProgressScale = json.get("simonProgressScale").getAsFloat();
                if (json.has("petSwapX"))          petSwapX          = json.get("petSwapX").getAsFloat();
                if (json.has("petSwapY"))          petSwapY          = json.get("petSwapY").getAsFloat();
                if (json.has("petSwapScale"))      petSwapScale      = json.get("petSwapScale").getAsFloat();
                if (json.has("tacticalX"))         tacticalX         = json.get("tacticalX").getAsFloat();
                if (json.has("tacticalY"))         tacticalY         = json.get("tacticalY").getAsFloat();
                if (json.has("tacticalScale"))     tacticalScale     = json.get("tacticalScale").getAsFloat();
                if (json.has("simonSaysPB"))       simonSaysPB       = json.get("simonSaysPB").getAsLong();
                if (json.has("actionbarPos")) {
                    JsonObject abp = json.getAsJsonObject("actionbarPos");
                    for (String k : abp.keySet()) {
                        var arr = abp.getAsJsonArray(k);
                        if (arr.size() >= 3) {
                            actionbarPos.put(k, new float[]{ arr.get(0).getAsFloat(), arr.get(1).getAsFloat(), arr.get(2).getAsFloat() });
                        }
                    }
                }
                // Migrate splitAvg from data.json if splits.json didn't exist
                if (json.has("splitAvg") && splitAverages.isEmpty()) {
                    loadSplitAverages(json.getAsJsonObject("splitAvg"));
                    saveSplits(); // write to new file immediately
                }
                // Migrate composter fields out of data.json into composter.json (one-time)
                long now = System.currentTimeMillis();
                if (json.has("composterFueledAt") || json.has("composterSpeedTier")) {
                    if (json.has("composterFueledAt")) { long v = json.get("composterFueledAt").getAsLong(); composterFueledAt = v > now ? v : -1; }
                    if (json.has("composterFuelAt"))   { long v = json.get("composterFuelAt").getAsLong();   composterFuelAt   = v > now ? v : -1; }
                    if (json.has("composterSpeedTier"))       composterSpeedTier       = json.get("composterSpeedTier").getAsInt();
                    if (json.has("composterCostTier"))        composterCostTier        = json.get("composterCostTier").getAsInt();
                    if (json.has("composterUpgradesScanned")) composterUpgradesScanned = json.get("composterUpgradesScanned").getAsBoolean();
                    saveComposter(); // write to new file, data.json will no longer include these
                    LOG.info("[DataStore] Migrated composter data to composter.json");
                }
            } catch (Exception e) { LOG.warn("[DataStore] Failed to load data.json: {}", e.getMessage()); }
        }

        // Load composter.json (new dedicated file)
        if (Files.exists(COMPOSTER_FILE)) {
            try (Reader r = Files.newBufferedReader(COMPOSTER_FILE)) {
                JsonObject json = JsonParser.parseReader(r).getAsJsonObject();
                long now = System.currentTimeMillis();
                if (json.has("composterFueledAt")) { long v = json.get("composterFueledAt").getAsLong(); composterFueledAt = v > now ? v : -1; }
                if (json.has("composterFuelAt"))   { long v = json.get("composterFuelAt").getAsLong();   composterFuelAt   = v > now ? v : -1; }
                if (json.has("composterSpeedTier"))       composterSpeedTier       = json.get("composterSpeedTier").getAsInt();
                if (json.has("composterCostTier"))        composterCostTier        = json.get("composterCostTier").getAsInt();
                if (json.has("composterUpgradesScanned")) composterUpgradesScanned = json.get("composterUpgradesScanned").getAsBoolean();
            } catch (Exception e) { LOG.warn("[DataStore] Failed to load composter.json: {}", e.getMessage()); }
        }
    }

    private static void loadSplitAverages(JsonObject obj) {
        splitAverages.clear();
        for (String floor : obj.keySet()) {
            if (floor.startsWith("_")) continue; // skip legacy meta keys
            java.util.Map<String, double[]> floorMap = new java.util.HashMap<>();
            JsonObject splits = obj.getAsJsonObject(floor);
            for (String name : splits.keySet()) {
                var arr = splits.getAsJsonArray(name);
                floorMap.put(name, new double[]{arr.get(0).getAsDouble(), arr.get(1).getAsDouble()});
            }
            splitAverages.put(floor, floorMap);
        }
    }

    public static void saveSettings() {
        try { Files.createDirectories(SETTINGS_FILE.getParent()); } catch (IOException ignored) {}
        try (Writer w = Files.newBufferedWriter(SETTINGS_FILE)) {
            GSON.toJson(settings, w);
        } catch (IOException e) {
            ChatUtil.msg("§cFailed to save settings.");
        }
    }

    public static void saveSplits() {
        try {
            Files.createDirectories(SPLITS_FILE.getParent());
            try (Writer w = Files.newBufferedWriter(SPLITS_FILE)) {
                StringBuilder sb = new StringBuilder("{\n");
                var floors = new java.util.ArrayList<>(splitAverages.entrySet());
                floors.sort(java.util.Map.Entry.comparingByKey());
                for (int fi = 0; fi < floors.size(); fi++) {
                    var fe = floors.get(fi);
                    sb.append("  \"").append(fe.getKey()).append("\": {\n");
                    var splits = new java.util.ArrayList<>(fe.getValue().entrySet());
                    splits.sort(java.util.Comparator.comparingInt(e -> {
                        int idx = SPLIT_ORDER.indexOf(e.getKey());
                        return idx < 0 ? 999 : idx;
                    }));
                    for (int si = 0; si < splits.size(); si++) {
                        var se = splits.get(si);
                        String avgStr = String.format("%.2f", se.getValue()[0]);
                        sb.append("    \"").append(se.getKey()).append("\": [")
                          .append(avgStr).append(", ").append((int) se.getValue()[1]).append("]");
                        if (si < splits.size() - 1) sb.append(",");
                        sb.append("\n");
                    }
                    sb.append("  }");
                    if (fi < floors.size() - 1) sb.append(",");
                    sb.append("\n");
                }
                sb.append("}");
                w.write(sb.toString());
            }
        } catch (IOException e) {
            ChatUtil.msg("§cFailed to save splits.");
        }
    }

    public static void saveData() {
        try {
            Files.createDirectories(DATA_FILE.getParent());
            try (Writer w = Files.newBufferedWriter(DATA_FILE)) {
                w.write(
                    "{\n" +
                    "  \"puzzleX\": "          + puzzleX            + ",\n" +
                    "  \"puzzleY\": "          + puzzleY            + ",\n" +
                    "  \"puzzleScale\": "      + puzzleScale        + ",\n" +
                    "  \"clockX\": "           + clockX             + ",\n" +
                    "  \"clockY\": "           + clockY             + ",\n" +
                    "  \"clockScale\": "       + clockScale         + ",\n" +
                    "  \"splitsX\": "          + splitsX            + ",\n" +
                    "  \"splitsY\": "          + splitsY            + ",\n" +
                    "  \"splitsScale\": "      + splitsScale        + ",\n" +
                    "  \"terminalX\": "        + terminalX          + ",\n" +
                    "  \"terminalY\": "        + terminalY          + ",\n" +
                    "  \"terminalScale\": "    + terminalScale      + ",\n" +
                    "  \"exploShotX\": "       + exploShotX         + ",\n" +
                    "  \"exploShotY\": "       + exploShotY         + ",\n" +
                    "  \"exploShotScale\": "   + exploShotScale     + ",\n" +
                    "  \"termSplitX\": "          + termSplitX         + ",\n" +
                    "  \"termSplitY\": "          + termSplitY         + ",\n" +
                    "  \"termSplitScale\": "      + termSplitScale     + ",\n" +
                    "  \"simonProgressX\": "      + simonProgressX     + ",\n" +
                    "  \"simonProgressY\": "      + simonProgressY     + ",\n" +
                    "  \"simonProgressScale\": "  + simonProgressScale + ",\n" +
                    "  \"petSwapX\": "            + petSwapX           + ",\n" +
                    "  \"petSwapY\": "            + petSwapY           + ",\n" +
                    "  \"petSwapScale\": "        + petSwapScale       + ",\n" +
                    "  \"tacticalX\": "           + tacticalX          + ",\n" +
                    "  \"tacticalY\": "           + tacticalY          + ",\n" +
                    "  \"tacticalScale\": "       + tacticalScale      + ",\n" +
                    "  \"simonSaysPB\": "         + simonSaysPB        + ",\n" +
                    "  \"actionbarPos\": "        + actionbarPosJson() + "\n" +
                    "}"
                );
            }
        } catch (IOException e) {
            ChatUtil.msg("§cFailed to save data.");
        }
    }

    private static String actionbarPosJson() {
        StringBuilder sb = new StringBuilder("{");
        boolean first = true;
        for (var e : actionbarPos.entrySet()) {
            if (!first) sb.append(", ");
            first = false;
            float[] v = e.getValue();
            sb.append("\"").append(e.getKey()).append("\": [")
              .append(v[0]).append(", ").append(v[1]).append(", ").append(v[2]).append("]");
        }
        sb.append("}");
        return sb.toString();
    }

    public static void saveComposter() {
        try {
            Files.createDirectories(COMPOSTER_FILE.getParent());
            try (Writer w = Files.newBufferedWriter(COMPOSTER_FILE)) {
                w.write(
                    "{\n" +
                    "  \"composterFueledAt\": "        + composterFueledAt        + ",\n" +
                    "  \"composterFuelAt\": "          + composterFuelAt          + ",\n" +
                    "  \"composterSpeedTier\": "       + composterSpeedTier       + ",\n" +
                    "  \"composterCostTier\": "        + composterCostTier        + ",\n" +
                    "  \"composterUpgradesScanned\": " + composterUpgradesScanned + "\n" +
                    "}"
                );
            }
        } catch (IOException e) {
            ChatUtil.msg("§cFailed to save composter data.");
        }
    }

    /** Record a completed split time into the running average (stored as seconds). */
    public static void addSplitAverage(String floor, String splitName, long ms) {
        double seconds = ms / 1000.0;
        var floorMap = splitAverages.computeIfAbsent(floor, k -> new java.util.HashMap<>());
        double[] existing = floorMap.get(splitName);
        if (existing != null && existing[1] > 0) {
            Double threshold = SPLIT_OUTLIER_THRESHOLDS.get(splitName);
            if (threshold != null && seconds > existing[0] * (1.0 + threshold)) return;
        }
        floorMap.merge(splitName, new double[]{seconds, 1},
                (old, v) -> new double[]{(old[0] * old[1] + seconds) / (old[1] + 1), old[1] + 1});
    }

    /** Get the average ms for a split, or -1 if no data. */
    public static long getSplitAverage(String floor, String splitName) {
        var floorMap = splitAverages.get(floor);
        if (floorMap == null) return -1;
        double[] data = floorMap.get(splitName);
        if (data == null || data[1] == 0) return -1;
        return (long)(data[0] * 1000); // avgSeconds → ms
    }

    // ── Terminal split averages ───────────────────────────────────────────────

    /**
     * Record a completed terminal section into the running averages.
     * Stores [avgRealSeconds, avgLagSeconds, count] — same style as splitAverages.
     */
    public static void addTerminalAverage(String floor, String section, int ticks, long realMs) {
        double realSec = realMs / 1000.0;
        double lagSec  = (realMs - ticks * 50L) / 1000.0;
        var floorMap = terminalAverages.computeIfAbsent(floor, k -> new java.util.HashMap<>());
        double[] existing = floorMap.get(section);
        if (existing != null && existing[2] > 0 && realSec > existing[0] * (1.0 + TERMINAL_OUTLIER_THRESHOLD)) return;
        floorMap.merge(section, new double[]{realSec, lagSec, 1},
            (old, v) -> new double[]{
                (old[0] * old[2] + realSec) / (old[2] + 1),  // avgRealSeconds
                (old[1] * old[2] + lagSec)  / (old[2] + 1),  // avgLagSeconds
                old[2] + 1                                     // count
            });
        if (floor != null) subSplitRealFloors.add(floor);
    }

    /** Get the average real-time ms for a terminal section, or -1 if no data. */
    public static long getTerminalAverageRealMs(String floor, String section) {
        var floorMap = terminalAverages.get(floor);
        if (floorMap == null) return -1;
        double[] data = floorMap.get(section);
        if (data == null || data[2] == 0) return -1;
        return (long)(data[0] * 1000);
    }

    /** Get the average lag ms for a terminal section, or 0 if no data. */
    public static long getTerminalAverageLagMs(String floor, String section) {
        var floorMap = terminalAverages.get(floor);
        if (floorMap == null) return 0;
        double[] data = floorMap.get(section);
        if (data == null || data[2] == 0) return 0;
        return (long)(data[1] * 1000);
    }

    private static void loadTerminalAverages(JsonObject obj) {
        terminalAverages.clear();
        for (String floor : obj.keySet()) {
            java.util.Map<String, double[]> floorMap = new java.util.HashMap<>();
            JsonObject secs = obj.getAsJsonObject(floor);
            for (String name : secs.keySet()) {
                var arr = secs.getAsJsonArray(name);
                if (arr.size() >= 3) {
                    double v0 = arr.get(0).getAsDouble();
                    double v1 = arr.get(1).getAsDouble();
                    double v2 = arr.get(2).getAsDouble();
                    // Detect old format [avgTicks, avgRealMs, count] where avgRealMs >> 1
                    // (real ms values are in the hundreds/thousands, seconds are small)
                    if (v1 > 100) {
                        // Legacy [avgTicks, avgRealMs, count] — convert to seconds
                        double realSec = v1 / 1000.0;
                        double lagSec  = (v1 - v0 * 50.0) / 1000.0;
                        floorMap.put(name, new double[]{realSec, lagSec, v2});
                    } else {
                        // New format [avgRealSeconds, avgLagSeconds, count]
                        floorMap.put(name, new double[]{v0, v1, v2});
                    }
                } else if (arr.size() == 2) {
                    // Oldest format [avgTicks, count] — assume 0 lag
                    double avgTicks = arr.get(0).getAsDouble();
                    double count    = arr.get(1).getAsDouble();
                    floorMap.put(name, new double[]{avgTicks * 0.05, 0.0, count});
                }
            }
            terminalAverages.put(floor, floorMap);
        }
    }

    // ── Sub-split averages (granular Maxor/Storm/Necron/Dragons timings) ─────

    /** Record a completed sub-split into the running average. F7/M7 only. */
    public static void addSubSplitAverage(String floor, String topSplit, String subSplit, long ms) {
        if (floor == null || (!floor.equals("F7") && !floor.equals("M7"))) return;
        double seconds = ms / 1000.0;
        var topMap = subSplitAverages.computeIfAbsent(floor, k -> new java.util.HashMap<>());
        var subMap = topMap.computeIfAbsent(topSplit, k -> new java.util.HashMap<>());
        subMap.merge(subSplit, new double[]{seconds, 1},
                (old, v) -> new double[]{(old[0] * old[1] + seconds) / (old[1] + 1), old[1] + 1});
        subSplitRealFloors.add(floor);
    }

    /** Get average ms for a sub-split, or -1 if no data. */
    public static long getSubSplitAverage(String floor, String topSplit, String subSplit) {
        var topMap = subSplitAverages.get(floor);
        if (topMap == null) return -1;
        var subMap = topMap.get(topSplit);
        if (subMap == null) return -1;
        double[] data = subMap.get(subSplit);
        if (data == null || data[1] == 0) return -1;
        return (long)(data[0] * 1000);
    }

    private static void loadSubSplitAverages(JsonObject obj) {
        subSplitAverages.clear();
        for (String floor : obj.keySet()) {
            var topMap = new java.util.HashMap<String, java.util.Map<String, double[]>>();
            JsonObject topObj = obj.getAsJsonObject(floor);
            for (String topSplit : topObj.keySet()) {
                JsonObject subObj = topObj.getAsJsonObject(topSplit);
                if ("Terminals".equals(topSplit)) {
                    // Routed to terminalAverages: 3-element arrays [realSec, lagSec, count]
                    var termMap = terminalAverages.computeIfAbsent(floor, k -> new java.util.HashMap<>());
                    for (String subName : subObj.keySet()) {
                        var arr = subObj.getAsJsonArray(subName);
                        if (arr.size() >= 3) {
                            termMap.put(subName, new double[]{
                                arr.get(0).getAsDouble(),
                                arr.get(1).getAsDouble(),
                                arr.get(2).getAsDouble()
                            });
                        }
                    }
                } else {
                    var subMap = new java.util.HashMap<String, double[]>();
                    for (String subName : subObj.keySet()) {
                        var arr = subObj.getAsJsonArray(subName);
                        subMap.put(subName, new double[]{arr.get(0).getAsDouble(), arr.get(1).getAsDouble()});
                    }
                    topMap.put(topSplit, subMap);
                }
            }
            // Legacy rename: Maxor "p3" → "maxorEnd"
            var maxorSubs = topMap.get("Maxor");
            if (maxorSubs != null && maxorSubs.containsKey("p3") && !maxorSubs.containsKey("maxorEnd")) {
                maxorSubs.put("maxorEnd", maxorSubs.remove("p3"));
            }
            // Wipe legacy dragon5 — replaced by p5end which accumulates from real run-end timings.
            var dragonsSubs = topMap.get("Dragons");
            if (dragonsSubs != null) dragonsSubs.remove("dragon5");
            if (!topMap.isEmpty()) subSplitAverages.put(floor, topMap);
            // Any floor present in the file is real data, not seed.
            subSplitRealFloors.add(floor);
        }
    }

    public static void saveSubSplits() {
        try {
            Files.createDirectories(SUB_SPLITS_FILE.getParent());
            try (Writer w = Files.newBufferedWriter(SUB_SPLITS_FILE)) {
                // Union of floors that have real data in either sub-splits or terminals.
                var allFloors = new java.util.TreeSet<String>();
                for (String f : subSplitAverages.keySet())
                    if (subSplitRealFloors.contains(f)) allFloors.add(f);
                for (String f : terminalAverages.keySet())
                    if (subSplitRealFloors.contains(f)) allFloors.add(f);

                StringBuilder sb = new StringBuilder("{\n");
                int fi = 0;
                for (String floor : allFloors) {
                    sb.append("  \"").append(floor).append("\": {\n");

                    // Build the list of top-level split sections to write for this floor — sorted by canonical order.
                    var tops = new java.util.LinkedHashMap<String, java.util.List<String>>();
                    var topNames = new java.util.TreeSet<String>(java.util.Comparator.comparingInt(s -> {
                        int idx = SPLIT_ORDER.indexOf(s);
                        return idx < 0 ? 999 : idx;
                    }));
                    if (terminalAverages.containsKey(floor)) topNames.add("Terminals");
                    var floorSubs = subSplitAverages.get(floor);
                    if (floorSubs != null) topNames.addAll(floorSubs.keySet());
                    for (String t : topNames) tops.put(t, null);

                    int ti = 0;
                    int topCount = tops.size();
                    for (String topName : tops.keySet()) {
                        sb.append("    \"").append(topName).append("\": {\n");
                        if ("Terminals".equals(topName)) {
                            var termMap = terminalAverages.get(floor);
                            String[] order = {"S1", "S2", "S3", "S4"};
                            var keys = new java.util.ArrayList<String>();
                            for (String k : order) if (termMap.containsKey(k)) keys.add(k);
                            for (String k : termMap.keySet()) if (!java.util.Arrays.asList(order).contains(k)) keys.add(k);
                            for (int si = 0; si < keys.size(); si++) {
                                String k = keys.get(si);
                                double[] v = termMap.get(k);
                                sb.append("      \"").append(k).append("\": [")
                                  .append(String.format("%.2f", v[0])).append(", ")
                                  .append(String.format("%.2f", v[1])).append(", ")
                                  .append((int) v[2]).append("]");
                                if (si < keys.size() - 1) sb.append(",");
                                sb.append("\n");
                            }
                        } else {
                            var subMap = subSplitAverages.get(floor).get(topName);
                            var subs = new java.util.ArrayList<>(subMap.entrySet());
                            java.util.List<String> order = SUB_SPLIT_ORDER.get(topName);
                            if (order != null) {
                                subs.sort(java.util.Comparator.comparingInt(e -> {
                                    int idx = order.indexOf(e.getKey());
                                    return idx < 0 ? 999 : idx;
                                }));
                            }
                            for (int si = 0; si < subs.size(); si++) {
                                var se = subs.get(si);
                                sb.append("      \"").append(se.getKey()).append("\": [")
                                  .append(String.format("%.2f", se.getValue()[0])).append(", ")
                                  .append((int) se.getValue()[1]).append("]");
                                if (si < subs.size() - 1) sb.append(",");
                                sb.append("\n");
                            }
                        }
                        sb.append("    }");
                        if (ti < topCount - 1) sb.append(",");
                        sb.append("\n");
                        ti++;
                    }

                    sb.append("  }");
                    if (fi < allFloors.size() - 1) sb.append(",");
                    sb.append("\n");
                    fi++;
                }
                sb.append("}");
                w.write(sb.toString());
            }
        } catch (IOException e) {
            ChatUtil.msg("§cFailed to save sub-splits.");
        }
    }

    /** Terminal averages now live in sub_splits.json — kept as an alias for callers. */
    public static void saveTerminalSplits() { saveSubSplits(); }
}
