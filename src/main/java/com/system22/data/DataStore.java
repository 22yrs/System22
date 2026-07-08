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
    private static final Path SPLITS_PB_FILE       = CONFIG_DIR.resolve("dungeon").resolve("splits_pb.json");
    private static final Path SCORE_BEST_FILE      = CONFIG_DIR.resolve("dungeon").resolve("score_best.json");

    public static Settings settings = new Settings();

    private static final java.util.List<String> SPLIT_ORDER = java.util.List.of(
        "Blood Open", "Blood Clear", "Portal", "Boss Entry",
        "Bonzo", "Scarf", "Professor", "Thorn", "Livid",
        "Terracottas", "Giants", "Sadan",
        "Maxor", "Storm", "Terminals", "Goldor", "Necron", "Dragons",
        "Lag"
    );

    public static float puzzleX     = 100;
    public static float puzzleY     = 100;
    public static float puzzleScale = 1.0f;

    public static float clockX     = 100;
    public static float clockY     = 100;
    public static float clockScale = 1.0f;

    public static float splitsX     = 100;
    public static float splitsY     = 100;
    public static float splitsScale = 1.0f;

    public static float terminalX     = 100;
    public static float terminalY     = 100;
    public static float terminalScale = 1.0f;

    public static float exploShotX     = 100;
    public static float exploShotY     = 100;
    public static float exploShotScale = 1.0f;

    public static float termSplitX     = 100;
    public static float termSplitY     = 100;
    public static float termSplitScale = 1.0f;

    public static float simonProgressX     = 100;
    public static float simonProgressY     = 100;
    public static float simonProgressScale = 1.0f;

    public static float petSwapX     = 100;
    public static float petSwapY     = 100;
    public static float petSwapScale = 1.0f;

    public static float tacticalX     = 100;
    public static float tacticalY     = 100;
    public static float tacticalScale = 1.0f;

    public static float secretsX     = 100;
    public static float secretsY     = 100;
    public static float secretsScale = 1.0f;

    public static float mapX     = 100;
    public static float mapY     = 100;
    public static float mapScale = 1.5f;

    public static float mapInfoX     = 100;
    public static float mapInfoY     = 100;
    public static float mapInfoScale = 1.0f;

    public static float scoreTitleX     = -1;
    public static float scoreTitleY     = -1;
    public static float scoreTitleScale = 1.5f;
    public static final java.util.Map<String, float[]> actionbarPos = new java.util.HashMap<>();
    private static final String[] AB_DEFAULT_IDS = {
        "health", "defense", "trueDefense", "mana", "manaUse", "skillXp",
        "secrets", "termLaser", "armorStacks", "ragAxe", "bits"
    };
    public static float[] getActionbarPos(String id) {
        float[] p = actionbarPos.get(id);
        if (p == null) {
            int idx = java.util.Arrays.asList(AB_DEFAULT_IDS).indexOf(id);
            if (idx < 0) idx = 0;
            p = new float[]{ 100f, 100f + idx * 12f, 1.0f };
            actionbarPos.put(id, p);
        }
        return p;
    }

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
    private static final java.util.Map<String, java.util.List<String>> SUB_SPLIT_ORDER = java.util.Map.of(
        "Maxor",   java.util.List.of("crystals", "maxorEnd"),
        "Storm",   java.util.List.of("preEnrage", "postEnrage"),
        "Dragons", java.util.List.of("relics", "firstTwoDragons", "dragon3", "dragon4", "p5end")
    );
    public static final java.util.Map<String, java.util.Map<String, double[]>> splitAverages = new java.util.HashMap<>();
    public static final java.util.Map<String, java.util.Map<String, double[]>> terminalAverages = new java.util.HashMap<>();
    public static final java.util.Map<String, java.util.Map<String, java.util.Map<String, double[]>>> subSplitAverages = new java.util.HashMap<>();

    public static final java.util.Map<String, java.util.Map<String, long[]>> splitPBs = new java.util.HashMap<>();

    /** Per-floor best 300-score run time (floor key like "F7"/"M4" -> time string e.g. "12m 34s"). */
    public static final java.util.Map<String, String> scoreBestTimes = new java.util.HashMap<>();

    private static final java.util.Set<String> subSplitRealFloors = new java.util.HashSet<>();
    public static long    composterFueledAt      = -1;
    public static long    composterFuelAt        = -1;
    public static int     composterSpeedTier     = 0;
    public static int     composterCostTier      = 0;
    public static boolean composterUpgradesScanned = false;

    public static long    simonSaysPB              = -1;

    /** Last dungeon floor the player ran (e.g. "F7"/"M7"); used by the idle Splits HUD. */
    public static String  lastRunFloor             = null;

    /** One-time flag: legacy (Blade-era) split PBs get wiped once so the new system rebuilds them. */
    public static boolean splitsPbReset            = false;

    public static void load() {
        try {
            Files.createDirectories(SETTINGS_FILE.getParent());
            Files.createDirectories(DATA_FILE.getParent());
            Files.createDirectories(SPLITS_FILE.getParent());
        } catch (IOException e) {
            return;
        }

        if (!Files.exists(SETTINGS_FILE)) {
            settings.firstInstall = true;
        } else {
            try (Reader r = Files.newBufferedReader(SETTINGS_FILE)) {
                Settings loaded = GSON.fromJson(r, Settings.class);
                if (loaded != null) settings = loaded;
                if (settings.mapScoreCalc == 2) { settings.mapInfo = true; settings.mapScoreCalc = 0; }
                if (settings.mapScoreCalc == 1 && !settings.mapInfoWords && !settings.mapInfoNoWords) {
                    settings.mapInfoNoWords = true; settings.mapInfoMapTied = true;
                }
                if (settings.mapInfo) {
                    if (!settings.mapInfoNoWords) settings.mapInfoWords = true;
                    settings.mapInfoMapTied = false;
                    settings.mapInfo = false;
                }
                if (settings.mapInfoWords && settings.mapInfoNoWords) settings.mapInfoWords = false;
            } catch (Exception e) {
                settings = new Settings();
            }
        }
        if (settings.mapInfoEnabled == null) settings.mapInfoEnabled = settings.mapInfoWords || settings.mapInfoNoWords;
        if (!settings.mapInfoWords && !settings.mapInfoNoWords) settings.mapInfoWords = true;
        int maxTab = 3;
        if (settings.activeTab < 0 || settings.activeTab > maxTab) settings.activeTab = 0;

        if (Files.exists(SPLITS_FILE)) {
            try (Reader r = Files.newBufferedReader(SPLITS_FILE)) {
                loadSplitAverages(JsonParser.parseReader(r).getAsJsonObject());
            } catch (Exception e) { LOG.warn("[DataStore] Failed to load splits.json: {}", e.getMessage()); }
        }

        if (Files.exists(SPLITS_PB_FILE)) {
            try (Reader r = Files.newBufferedReader(SPLITS_PB_FILE)) {
                loadSplitPBs(JsonParser.parseReader(r).getAsJsonObject());
            } catch (Exception e) { LOG.warn("[DataStore] Failed to load splits_pb.json: {}", e.getMessage()); }
        }

        if (Files.exists(SCORE_BEST_FILE)) {
            try (Reader r = Files.newBufferedReader(SCORE_BEST_FILE)) {
                loadScoreBestTimes(JsonParser.parseReader(r).getAsJsonObject());
            } catch (Exception e) { LOG.warn("[DataStore] Failed to load score_best.json: {}", e.getMessage()); }
        }

        if (Files.exists(SUB_SPLITS_FILE)) {
            try (Reader r = Files.newBufferedReader(SUB_SPLITS_FILE)) {
                loadSubSplitAverages(JsonParser.parseReader(r).getAsJsonObject());
            } catch (Exception e) { LOG.warn("[DataStore] Failed to load sub_splits.json: {}", e.getMessage()); }
        }

        if (Files.exists(TERMINAL_SPLITS_FILE)) {
            try (Reader r = Files.newBufferedReader(TERMINAL_SPLITS_FILE)) {
                loadTerminalAverages(JsonParser.parseReader(r).getAsJsonObject());
                LOG.info("[DataStore] Migrated terminal_splits.json into sub_splits.json");
            } catch (Exception e) { LOG.warn("[DataStore] Failed to migrate terminal_splits.json: {}", e.getMessage()); }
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
                if (json.has("secretsX"))          secretsX          = json.get("secretsX").getAsFloat();
                if (json.has("secretsY"))          secretsY          = json.get("secretsY").getAsFloat();
                if (json.has("secretsScale"))      secretsScale      = json.get("secretsScale").getAsFloat();
                if (json.has("mapX"))              mapX              = json.get("mapX").getAsFloat();
                if (json.has("mapY"))              mapY              = json.get("mapY").getAsFloat();
                if (json.has("mapScale"))          mapScale          = json.get("mapScale").getAsFloat();
                if (json.has("mapInfoX"))          mapInfoX          = json.get("mapInfoX").getAsFloat();
                if (json.has("mapInfoY"))          mapInfoY          = json.get("mapInfoY").getAsFloat();
                if (json.has("mapInfoScale"))      mapInfoScale      = json.get("mapInfoScale").getAsFloat();
                if (json.has("scoreTitleX"))       scoreTitleX       = json.get("scoreTitleX").getAsFloat();
                if (json.has("scoreTitleY"))       scoreTitleY       = json.get("scoreTitleY").getAsFloat();
                if (json.has("scoreTitleScale"))   scoreTitleScale   = json.get("scoreTitleScale").getAsFloat();
                if (json.has("simonSaysPB"))       simonSaysPB       = json.get("simonSaysPB").getAsLong();
                if (json.has("lastRunFloor") && !json.get("lastRunFloor").isJsonNull())
                    lastRunFloor = json.get("lastRunFloor").getAsString();
                if (json.has("splitsPbReset")) splitsPbReset = json.get("splitsPbReset").getAsBoolean();
                if (json.has("actionbarPos")) {
                    JsonObject abp = json.getAsJsonObject("actionbarPos");
                    for (String k : abp.keySet()) {
                        var arr = abp.getAsJsonArray(k);
                        if (arr.size() >= 3) {
                            actionbarPos.put(k, new float[]{ arr.get(0).getAsFloat(), arr.get(1).getAsFloat(), arr.get(2).getAsFloat() });
                        }
                    }
                }
                if (json.has("splitAvg") && splitAverages.isEmpty()) {
                    loadSplitAverages(json.getAsJsonObject("splitAvg"));
                    saveSplits();
                }
                long now = System.currentTimeMillis();
                if (json.has("composterFueledAt") || json.has("composterSpeedTier")) {
                    if (json.has("composterFueledAt")) { long v = json.get("composterFueledAt").getAsLong(); composterFueledAt = v > now ? v : -1; }
                    if (json.has("composterFuelAt"))   { long v = json.get("composterFuelAt").getAsLong();   composterFuelAt   = v > now ? v : -1; }
                    if (json.has("composterSpeedTier"))       composterSpeedTier       = json.get("composterSpeedTier").getAsInt();
                    if (json.has("composterCostTier"))        composterCostTier        = json.get("composterCostTier").getAsInt();
                    if (json.has("composterUpgradesScanned")) composterUpgradesScanned = json.get("composterUpgradesScanned").getAsBoolean();
                    saveComposter();
                    LOG.info("[DataStore] Migrated composter data to composter.json");
                }
            } catch (Exception e) { LOG.warn("[DataStore] Failed to load data.json: {}", e.getMessage()); }
        }

        if (!splitsPbReset) {
            splitPBs.clear();
            splitsPbReset = true;
            saveSplitPBs();
            saveData();
            LOG.info("[DataStore] Wiped legacy split PBs for the new tracking system");
        }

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
            if (floor.startsWith("_")) continue;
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
                    "  \"secretsX\": "            + secretsX           + ",\n" +
                    "  \"secretsY\": "            + secretsY           + ",\n" +
                    "  \"secretsScale\": "        + secretsScale       + ",\n" +
                    "  \"mapX\": "                + mapX               + ",\n" +
                    "  \"mapY\": "                + mapY               + ",\n" +
                    "  \"mapScale\": "            + mapScale           + ",\n" +
                    "  \"mapInfoX\": "            + mapInfoX           + ",\n" +
                    "  \"mapInfoY\": "            + mapInfoY           + ",\n" +
                    "  \"mapInfoScale\": "        + mapInfoScale       + ",\n" +
                    "  \"scoreTitleX\": "         + scoreTitleX        + ",\n" +
                    "  \"scoreTitleY\": "         + scoreTitleY        + ",\n" +
                    "  \"scoreTitleScale\": "     + scoreTitleScale    + ",\n" +
                    "  \"simonSaysPB\": "         + simonSaysPB        + ",\n" +
                    "  \"lastRunFloor\": "        + (lastRunFloor == null ? "null" : "\"" + lastRunFloor + "\"") + ",\n" +
                    "  \"splitsPbReset\": "       + splitsPbReset      + ",\n" +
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

    public static long getSplitAverage(String floor, String splitName) {
        var floorMap = splitAverages.get(floor);
        if (floorMap == null) return -1;
        double[] data = floorMap.get(splitName);
        if (data == null || data[1] == 0) return -1;
        return (long)(data[0] * 1000);
    }

    public static void addTerminalAverage(String floor, String section, int ticks, long realMs) {
        double realSec = realMs / 1000.0;
        double lagSec  = (realMs - ticks * 50L) / 1000.0;
        var floorMap = terminalAverages.computeIfAbsent(floor, k -> new java.util.HashMap<>());
        double[] existing = floorMap.get(section);
        if (existing != null && existing[2] > 0 && realSec > existing[0] * (1.0 + TERMINAL_OUTLIER_THRESHOLD)) return;
        floorMap.merge(section, new double[]{realSec, lagSec, 1},
            (old, v) -> new double[]{
                (old[0] * old[2] + realSec) / (old[2] + 1),
                (old[1] * old[2] + lagSec)  / (old[2] + 1),
                old[2] + 1
            });
        if (floor != null) subSplitRealFloors.add(floor);
    }

    public static long getTerminalAverageRealMs(String floor, String section) {
        var floorMap = terminalAverages.get(floor);
        if (floorMap == null) return -1;
        double[] data = floorMap.get(section);
        if (data == null || data[2] == 0) return -1;
        return (long)(data[0] * 1000);
    }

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

                    if (v1 > 100) {
                        double realSec = v1 / 1000.0;
                        double lagSec  = (v1 - v0 * 50.0) / 1000.0;
                        floorMap.put(name, new double[]{realSec, lagSec, v2});
                    } else {
                        floorMap.put(name, new double[]{v0, v1, v2});
                    }
                } else if (arr.size() == 2) {
                    double avgTicks = arr.get(0).getAsDouble();
                    double count    = arr.get(1).getAsDouble();
                    floorMap.put(name, new double[]{avgTicks * 0.05, 0.0, count});
                }
            }
            terminalAverages.put(floor, floorMap);
        }
    }

    public static void addSubSplitAverage(String floor, String topSplit, String subSplit, long ms) {
        if (floor == null || (!floor.equals("F7") && !floor.equals("M7"))) return;
        double seconds = ms / 1000.0;
        var topMap = subSplitAverages.computeIfAbsent(floor, k -> new java.util.HashMap<>());
        var subMap = topMap.computeIfAbsent(topSplit, k -> new java.util.HashMap<>());
        subMap.merge(subSplit, new double[]{seconds, 1},
                (old, v) -> new double[]{(old[0] * old[1] + seconds) / (old[1] + 1), old[1] + 1});
        subSplitRealFloors.add(floor);
    }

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
            var maxorSubs = topMap.get("Maxor");
            if (maxorSubs != null && maxorSubs.containsKey("p3") && !maxorSubs.containsKey("maxorEnd")) {
                maxorSubs.put("maxorEnd", maxorSubs.remove("p3"));
            }
            var dragonsSubs = topMap.get("Dragons");
            if (dragonsSubs != null) dragonsSubs.remove("dragon5");
            if (!topMap.isEmpty()) subSplitAverages.put(floor, topMap);
            subSplitRealFloors.add(floor);
        }
    }

    public static void saveSubSplits() {
        try {
            Files.createDirectories(SUB_SPLITS_FILE.getParent());
            try (Writer w = Files.newBufferedWriter(SUB_SPLITS_FILE)) {
                var allFloors = new java.util.TreeSet<String>();
                for (String f : subSplitAverages.keySet())
                    if (subSplitRealFloors.contains(f)) allFloors.add(f);
                for (String f : terminalAverages.keySet())
                    if (subSplitRealFloors.contains(f)) allFloors.add(f);

                StringBuilder sb = new StringBuilder("{\n");
                int fi = 0;
                for (String floor : allFloors) {
                    sb.append("  \"").append(floor).append("\": {\n");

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

    public static void saveTerminalSplits() { saveSubSplits(); }

    public static void updateSplitPB(String floor, String splitName, long realMs, long tickMs) {
        if (floor == null || splitName == null) return;
        if (realMs > 0 && tickMs > realMs + 1000) tickMs = 0;
        var floorMap = splitPBs.computeIfAbsent(floor, k -> new java.util.HashMap<>());
        long[] cur = floorMap.computeIfAbsent(splitName, k -> new long[]{0, 0});
        if (realMs > 0 && (cur[0] == 0 || realMs < cur[0])) cur[0] = realMs;
        if (tickMs > 0 && (cur[1] == 0 || tickMs < cur[1])) cur[1] = tickMs;
    }

    public static long[] getSplitPB(String floor, String splitName) {
        var floorMap = splitPBs.get(floor);
        if (floorMap == null) return null;
        return floorMap.get(splitName);
    }

    private static void loadSplitPBs(JsonObject obj) {
        splitPBs.clear();
        for (String floor : obj.keySet()) {
            java.util.Map<String, long[]> floorMap = new java.util.HashMap<>();
            JsonObject splits = obj.getAsJsonObject(floor);
            for (String name : splits.keySet()) {
                var arr = splits.getAsJsonArray(name);
                long real = arr.size() > 0 ? arr.get(0).getAsLong() : 0;
                long tick = arr.size() > 1 ? arr.get(1).getAsLong() : 0;
                if (real > 0 && tick > real + 1000) tick = 0;
                floorMap.put(name, new long[]{real, tick});
            }
            splitPBs.put(floor, floorMap);
        }
    }

    public static void saveSplitPBs() {
        try {
            Files.createDirectories(SPLITS_PB_FILE.getParent());
            try (Writer w = Files.newBufferedWriter(SPLITS_PB_FILE)) {
                StringBuilder sb = new StringBuilder("{\n");
                var floors = new java.util.ArrayList<>(splitPBs.entrySet());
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
                        sb.append("    \"").append(se.getKey()).append("\": [")
                          .append(se.getValue()[0]).append(", ").append(se.getValue()[1]).append("]");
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
            ChatUtil.msg("§cFailed to save split PBs.");
        }
    }

    /** Parse a Hypixel run-time string ("1h 2m 3s" / "2m 34s" / "45s") into total seconds; -1 if unparseable. */
    public static long timeToSeconds(String time) {
        if (time == null) return -1;
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("(?:(\\d+)h)?\\s*(?:(\\d+)m)?\\s*(?:(\\d+)s)?").matcher(time.trim());
        if (!m.matches()) return -1;
        long h = m.group(1) != null ? Long.parseLong(m.group(1)) : 0;
        long mi = m.group(2) != null ? Long.parseLong(m.group(2)) : 0;
        long s = m.group(3) != null ? Long.parseLong(m.group(3)) : 0;
        long total = h * 3600 + mi * 60 + s;
        return total > 0 ? total : -1;
    }

    public static String getScoreBest(String floor) {
        return floor == null ? null : scoreBestTimes.get(floor);
    }

    /** Store {@code time} as the floor's best if it's faster than (or replaces) the existing PB.
     *  Returns true when a new best was set. */
    public static boolean updateScoreBest(String floor, String time) {
        if (floor == null || time == null) return false;
        long cur = timeToSeconds(time);
        if (cur < 0) return false;
        String best = scoreBestTimes.get(floor);
        long bestSec = best != null ? timeToSeconds(best) : Long.MAX_VALUE;
        if (cur < bestSec) {
            scoreBestTimes.put(floor, time);
            saveScoreBestTimes();
            return true;
        }
        return false;
    }

    private static void loadScoreBestTimes(JsonObject obj) {
        scoreBestTimes.clear();
        for (String floor : obj.keySet()) {
            try { scoreBestTimes.put(floor, obj.get(floor).getAsString()); } catch (Exception ignored) {}
        }
    }

    public static void saveScoreBestTimes() {
        try {
            Files.createDirectories(SCORE_BEST_FILE.getParent());
            try (Writer w = Files.newBufferedWriter(SCORE_BEST_FILE)) {
                JsonObject obj = new JsonObject();
                var floors = new java.util.ArrayList<>(scoreBestTimes.keySet());
                java.util.Collections.sort(floors);
                for (String f : floors) obj.addProperty(f, scoreBestTimes.get(f));
                w.write(GSON.toJson(obj));
            }
        } catch (IOException e) {
            ChatUtil.msg("§cFailed to save score PBs.");
        }
    }
}
