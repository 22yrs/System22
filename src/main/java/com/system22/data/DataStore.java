package com.system22.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.system22.util.Background;
import com.system22.util.ChatUtil;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class DataStore {

    private static final Logger LOG  = LoggerFactory.getLogger("System22/DataStore");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_DIR           = FabricLoader.getInstance().getConfigDir().resolve("System22");
    private static final Path SETTINGS_FILE        = CONFIG_DIR.resolve("settings").resolve("settings.json");
    private static final Path DATA_FILE            = CONFIG_DIR.resolve("data").resolve("data.json");
    private static final Path COMPOSTER_FILE       = CONFIG_DIR.resolve("data").resolve("composter.json");
    private static final Path SPLITS_FILE          = CONFIG_DIR.resolve("dungeon").resolve("splits.json");
    private static final Path SPLIT_LAG_FILE       = CONFIG_DIR.resolve("dungeon").resolve("split_lag.json");
    private static final Path FLOOR_XP_FILE        = CONFIG_DIR.resolve("dungeon").resolve("floor_xp.json");
    private static final Path TERMINAL_SPLITS_FILE = CONFIG_DIR.resolve("dungeon").resolve("terminal_splits.json");
    private static final Path SUB_SPLITS_FILE      = CONFIG_DIR.resolve("dungeon").resolve("sub_splits.json");
    private static final Path SPLITS_PB_FILE       = CONFIG_DIR.resolve("dungeon").resolve("splits_pb.json");
    private static final Path ROOM_SECRETS_PB_FILE = CONFIG_DIR.resolve("dungeon").resolve("room_secrets_pb.json");
    private static final Path SCORE_BEST_FILE      = CONFIG_DIR.resolve("dungeon").resolve("score_best.json");
    private static final Path CROESUS_FILE         = CONFIG_DIR.resolve("dungeon").resolve("croesus.json");

    public static Settings settings = new Settings();

    private static final List<String> SPLIT_ORDER = List.of(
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

    public static float timerX     = 100;
    public static float timerY     = 100;
    public static float timerScale = 1.0f;

    public static float timerPopupX     = -1;
    public static float timerPopupY     = -1;
    public static float timerPopupScale = 1.5f;

    public static float pestTitleX     = -1;
    public static float pestTitleY     = -1;
    public static float pestTitleScale = 2.0f;

    public static float mouseLockX     = 100;
    public static float mouseLockY     = 100;
    public static float mouseLockScale = 1.0f;

    public static float stormDeathX     = 100;
    public static float stormDeathY     = 100;
    public static float stormDeathScale = 1.0f;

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
    public static final Map<String, float[]> actionbarPos = new HashMap<>();
    private static final String[] AB_DEFAULT_IDS = {
        "health", "defense", "trueDefense", "mana", "manaUse", "skillXp",
        "secrets", "termLaser", "armorStacks", "ragAxe", "bits", "vitality"
    };
    public static float[] getActionbarPos(String id) {
        float[] p = actionbarPos.get(id);
        if (p == null) {
            int idx = Arrays.asList(AB_DEFAULT_IDS).indexOf(id);
            if (idx < 0) idx = 0;
            p = new float[]{ 100f, 100f + idx * 12f, 1.0f };
            actionbarPos.put(id, p);
        }
        return p;
    }

    private static final Map<String, Double> SPLIT_OUTLIER_THRESHOLDS = Map.ofEntries(
        Map.entry("Blood Open",  0.75),
        Map.entry("Blood Clear", 0.25),
        Map.entry("Portal",      5.00),
        Map.entry("Terracottas", 0.50),
        Map.entry("Giants",      0.50),
        Map.entry("Sadan",       0.25),
        Map.entry("Maxor",       0.25),
        Map.entry("Storm",       0.25),
        Map.entry("Terminals",   0.50),
        Map.entry("Goldor",      1.00),
        Map.entry("Necron",      0.25),
        Map.entry("Dragons",     0.25),
        Map.entry("Bonzo",       0.75),
        Map.entry("Scarf",       0.75),
        Map.entry("Professor",   0.75),
        Map.entry("Thorn",       0.75),
        Map.entry("Livid",       0.75)
    );
    private static final double TERMINAL_OUTLIER_THRESHOLD = 0.50;
    public static final double MAX_LAG_FRACTION = 0.25;
    private static final Map<String, List<String>> SUB_SPLIT_ORDER = Map.of(
        "Maxor",   List.of("crystals", "maxorEnd"),
        "Storm",   List.of("preEnrage", "postEnrage"),
        "Dragons", List.of("relics", "firstTwoDragons", "dragon3", "dragon4", "p5end")
    );
    public static final Map<String, Map<String, double[]>> splitAverages = new HashMap<>();
    public static final Map<String, Map<String, double[]>> splitLagAverages = new HashMap<>();
    public static final Map<String, Map<String, double[]>> floorXpAverages = new HashMap<>();
    public static final Map<String, Map<String, double[]>> terminalAverages = new HashMap<>();
    public static final Map<String, Map<String, Map<String, double[]>>> subSplitAverages = new HashMap<>();

    public static final Map<String, Map<String, long[]>> splitPBs = new HashMap<>();

    public static final Map<String, long[]> roomSecretPBs = new HashMap<>();

    public static final Map<String, String> scoreBestTimes = new HashMap<>();

    public static int croesusRuns = 0;
    public static final Map<String, Integer> croesusLoot = new LinkedHashMap<>();

    public static long    composterFueledAt      = -1;
    public static long    composterFuelAt        = -1;
    public static int     composterSpeedTier     = 0;
    public static int     composterCostTier      = 0;
    public static boolean composterUpgradesScanned = false;

    public static long    simonSaysPB              = -1;
    public static long    blazePB                  = -1;
    public static long    ticTacToePB              = -1;

    public static long    stormDeathPbF7           = -1;
    public static long    stormDeathPbM7           = -1;

    public static long    exploShotPbF7            = -1;
    public static long    exploShotPbM7            = -1;

    public static String  lastRunFloor             = null;

    public static boolean splitsPbReset            = false;

    public static boolean lagAveragesCleaned       = false;

    public static long    chatFiltersDeleted       = 0;

    private static void readJson(Path file, String label, Consumer<JsonObject> body) {
        if (!Files.exists(file)) return;
        try (Reader r = Files.newBufferedReader(file)) {
            body.accept(JsonParser.parseReader(r).getAsJsonObject());
        } catch (Exception e) {
            LOG.warn("Failed to load {}: {}", label, e.getMessage());
        }
    }

    public static void load() {
        try {
            Files.createDirectories(SETTINGS_FILE.getParent());
            Files.createDirectories(DATA_FILE.getParent());
            Files.createDirectories(SPLITS_FILE.getParent());
        } catch (IOException e) {
            LOG.error("Could not create the System22 config directories - running on defaults this session", e);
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
                if (settings.blazeSolver || settings.ticTacToeSolver) {
                    settings.puzzleSolver = true;
                    settings.blazeSolver = settings.ticTacToeSolver = false;
                }
                if (settings.blazeLineWidth > 0f && settings.blazeLineWidth < 1f) {
                    settings.blazeLineWidth = 5.0f;
                    settings.blazeShowLines = true;
                }
            } catch (Exception e) {
                quarantine(SETTINGS_FILE, e);
                settings = new Settings();
            }
        }
        if (settings.mapInfoEnabled == null) settings.mapInfoEnabled = settings.mapInfoWords || settings.mapInfoNoWords;
        if (!settings.mapInfoWords && !settings.mapInfoNoWords) settings.mapInfoWords = true;
        if (settings.activeTab < 0) settings.activeTab = 0;

        readJson(SPLITS_FILE, "splits.json", DataStore::loadSplitAverages);

        readJson(SPLIT_LAG_FILE, "split_lag.json", DataStore::loadSplitLagAverages);

        readJson(FLOOR_XP_FILE, "floor_xp.json", DataStore::loadFloorXp);

        readJson(SPLITS_PB_FILE, "splits_pb.json", DataStore::loadSplitPBs);

        readJson(ROOM_SECRETS_PB_FILE, "room_secrets_pb.json", DataStore::loadRoomSecretPBs);

        readJson(SCORE_BEST_FILE, "score_best.json", DataStore::loadScoreBestTimes);

        readJson(CROESUS_FILE, "croesus.json", json -> {
            if (json.has("runs")) croesusRuns = json.get("runs").getAsInt();
            if (json.has("loot")) {
                for (var e : json.getAsJsonObject("loot").entrySet()) croesusLoot.put(e.getKey(), e.getValue().getAsInt());
            }
        });

        readJson(SUB_SPLITS_FILE, "sub_splits.json", DataStore::loadSubSplitAverages);

        if (Files.exists(TERMINAL_SPLITS_FILE)) {
            try (Reader r = Files.newBufferedReader(TERMINAL_SPLITS_FILE)) {
                loadTerminalAverages(JsonParser.parseReader(r).getAsJsonObject());
                LOG.info("Migrated terminal_splits.json into sub_splits.json");
            } catch (Exception e) { LOG.warn("Failed to migrate terminal_splits.json: {}", e.getMessage()); }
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
                if (json.has("stormDeathX"))       stormDeathX       = json.get("stormDeathX").getAsFloat();
                if (json.has("stormDeathY"))       stormDeathY       = json.get("stormDeathY").getAsFloat();
                if (json.has("stormDeathScale"))   stormDeathScale   = json.get("stormDeathScale").getAsFloat();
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
                if (json.has("timerX"))            timerX            = json.get("timerX").getAsFloat();
                if (json.has("timerY"))            timerY            = json.get("timerY").getAsFloat();
                if (json.has("timerScale"))        timerScale        = json.get("timerScale").getAsFloat();
                if (json.has("timerPopupX"))       timerPopupX       = json.get("timerPopupX").getAsFloat();
                if (json.has("timerPopupY"))       timerPopupY       = json.get("timerPopupY").getAsFloat();
                if (json.has("timerPopupScale"))   timerPopupScale   = json.get("timerPopupScale").getAsFloat();
                if (json.has("pestTitleX"))        pestTitleX        = json.get("pestTitleX").getAsFloat();
                if (json.has("pestTitleY"))        pestTitleY        = json.get("pestTitleY").getAsFloat();
                if (json.has("pestTitleScale"))    pestTitleScale    = json.get("pestTitleScale").getAsFloat();
                if (json.has("mouseLockX"))        mouseLockX        = json.get("mouseLockX").getAsFloat();
                if (json.has("mouseLockY"))        mouseLockY        = json.get("mouseLockY").getAsFloat();
                if (json.has("mouseLockScale"))    mouseLockScale    = json.get("mouseLockScale").getAsFloat();
                if (json.has("simonSaysPB"))       simonSaysPB       = json.get("simonSaysPB").getAsLong();
                if (json.has("blazePB"))           blazePB           = json.get("blazePB").getAsLong();
                if (json.has("ticTacToePB"))       ticTacToePB       = json.get("ticTacToePB").getAsLong();
                if (json.has("stormDeathPbF7"))    stormDeathPbF7    = json.get("stormDeathPbF7").getAsLong();
                if (json.has("stormDeathPbM7"))    stormDeathPbM7    = json.get("stormDeathPbM7").getAsLong();
                if (json.has("exploShotPbF7"))     exploShotPbF7     = json.get("exploShotPbF7").getAsLong();
                if (json.has("exploShotPbM7"))     exploShotPbM7     = json.get("exploShotPbM7").getAsLong();
                if (json.has("lastRunFloor") && !json.get("lastRunFloor").isJsonNull())
                    lastRunFloor = json.get("lastRunFloor").getAsString();
                if (json.has("splitsPbReset")) splitsPbReset = json.get("splitsPbReset").getAsBoolean();
                if (json.has("lagAveragesCleaned")) lagAveragesCleaned = json.get("lagAveragesCleaned").getAsBoolean();
                if (json.has("chatFiltersDeleted")) chatFiltersDeleted = json.get("chatFiltersDeleted").getAsLong();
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
                if (json.has("composterFueledAt") || json.has("composterSpeedTier")) {
                    if (json.has("composterFueledAt")) composterFueledAt = json.get("composterFueledAt").getAsLong();
                    if (json.has("composterFuelAt"))   composterFuelAt   = json.get("composterFuelAt").getAsLong();
                    if (json.has("composterSpeedTier"))       composterSpeedTier       = json.get("composterSpeedTier").getAsInt();
                    if (json.has("composterCostTier"))        composterCostTier        = json.get("composterCostTier").getAsInt();
                    if (json.has("composterUpgradesScanned")) composterUpgradesScanned = json.get("composterUpgradesScanned").getAsBoolean();
                    saveComposter();
                    LOG.info("Migrated composter data to composter.json");
                }
            } catch (Exception e) { LOG.warn("Failed to load data.json: {}", e.getMessage()); }
        }

        if (!splitsPbReset) {
            splitPBs.clear();
            splitsPbReset = true;
            saveSplitPBs();
            saveData();
            LOG.info("Wiped legacy split PBs for the new tracking system");
        }

        if (!lagAveragesCleaned) {
            cleanLagAverages();
            lagAveragesCleaned = true;
            saveData();
        }

        if (Files.exists(COMPOSTER_FILE)) {
            try (Reader r = Files.newBufferedReader(COMPOSTER_FILE)) {
                JsonObject json = JsonParser.parseReader(r).getAsJsonObject();
                if (json.has("composterFueledAt")) composterFueledAt = json.get("composterFueledAt").getAsLong();
                if (json.has("composterFuelAt"))   composterFuelAt   = json.get("composterFuelAt").getAsLong();
                if (json.has("composterSpeedTier"))       composterSpeedTier       = json.get("composterSpeedTier").getAsInt();
                if (json.has("composterCostTier"))        composterCostTier        = json.get("composterCostTier").getAsInt();
                if (json.has("composterUpgradesScanned")) composterUpgradesScanned = json.get("composterUpgradesScanned").getAsBoolean();
            } catch (Exception e) { LOG.warn("Failed to load composter.json: {}", e.getMessage()); }
        }
    }

    private static void loadPairMap(JsonObject obj,
                                    Map<String, Map<String, double[]>> target,
                                    boolean skipUnderscore) {
        target.clear();
        for (String floor : obj.keySet()) {
            if (skipUnderscore && floor.startsWith("_")) continue;
            Map<String, double[]> floorMap = new HashMap<>();
            JsonObject entries = obj.getAsJsonObject(floor);
            for (String name : entries.keySet()) {
                var arr = entries.getAsJsonArray(name);
                floorMap.put(name, new double[]{arr.get(0).getAsDouble(), arr.get(1).getAsDouble()});
            }
            target.put(floor, floorMap);
        }
    }

    private static void loadSplitAverages(JsonObject obj) {
        loadPairMap(obj, splitAverages, true);
    }

    private static void loadSplitLagAverages(JsonObject obj) {
        loadPairMap(obj, splitLagAverages, false);
    }

    private static void writeAsync(Path file, String text, String label) {
        Background.IO.execute(() -> {
            try {
                writeAtomic(file, text);
            } catch (IOException e) {
                Minecraft.getInstance()
                    .execute(() -> ChatUtil.msg("§cFailed to save " + label + "."));
            }
        });
    }

    public static void writeAtomic(Path file, String text) throws IOException {
        Files.createDirectories(file.getParent());
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        Files.writeString(tmp, text);
        Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    public static void quarantine(Path file, Exception cause) {
        Path bak = file.resolveSibling(file.getFileName() + ".bak-" + System.currentTimeMillis());
        try {
            Files.move(file, bak);
            LOG.error("Could not read {}; moved it to {} and fell back to defaults", file.getFileName(), bak.getFileName(), cause);
        } catch (IOException e) {
            LOG.error("Could not read {} and could not back it up", file.getFileName(), e);
        }
    }

    public static void saveSettings() {
        writeAsync(SETTINGS_FILE, GSON.toJson(settings), "settings");
    }

    public static void saveSplits() {
        writeAsync(SPLITS_FILE, GSON.toJson(bySplitOrder(splitAverages, DataStore::avgRow)), "splits");
    }

    public static void saveSplitLag() {
        writeAsync(SPLIT_LAG_FILE, GSON.toJson(bySplitOrder(splitLagAverages, DataStore::avgRow)), "split lag");
    }

    public static void saveFloorXp() {
        writeAsync(FLOOR_XP_FILE, GSON.toJson(bySplitOrder(floorXpAverages, DataStore::avgRow)), "floor xp");
    }

    private static void loadFloorXp(JsonObject obj) {
        loadPairMap(obj, floorXpAverages, false);
    }

    private static final double FLOOR_XP_RECENT_WEIGHT = 0.2;

    public static void addFloorXp(String floor, String kind, double xp) {
        double[] v = floorXpAverages.computeIfAbsent(floor, k -> new HashMap<>())
                .computeIfAbsent(kind, k -> new double[]{0, 0});
        v[1]++;
        v[0] += (xp - v[0]) * Math.max(1.0 / v[1], FLOOR_XP_RECENT_WEIGHT);
    }

    public static double getFloorXp(String floor, String kind) {
        var kinds = floorXpAverages.get(floor);
        double[] v = kinds == null ? null : kinds.get(kind);
        return v == null || v[1] == 0 ? -1 : v[0];
    }

    private static <V> JsonObject bySplitOrder(Map<String, Map<String, V>> src,
                                               Function<V, JsonArray> row) {
        JsonObject root = new JsonObject();
        for (String floor : new TreeSet<>(src.keySet())) {
            var splits = src.get(floor);
            var names = new ArrayList<>(splits.keySet());
            names.sort(Comparator.comparingInt(n -> {
                int idx = SPLIT_ORDER.indexOf(n);
                return idx < 0 ? 999 : idx;
            }));
            JsonObject f = new JsonObject();
            for (String name : names) f.add(name, row.apply(splits.get(name)));
            root.add(floor, f);
        }
        return root;
    }

    private static JsonArray avgRow(double[] v) {
        JsonArray a = new JsonArray();
        a.add(Double.isFinite(v[0]) ? Math.round(v[0] * 100) / 100.0 : 0.0);
        a.add((int) v[1]);
        return a;
    }

    private static JsonArray pbRow(long[] v) {
        JsonArray a = new JsonArray();
        a.add(v[0]);
        a.add(v[1]);
        return a;
    }

    public static void saveData() {
        JsonObject o = new JsonObject();
        o.addProperty("puzzleX", finite(puzzleX));
        o.addProperty("puzzleY", finite(puzzleY));
        o.addProperty("puzzleScale", finite(puzzleScale));
        o.addProperty("clockX", finite(clockX));
        o.addProperty("clockY", finite(clockY));
        o.addProperty("clockScale", finite(clockScale));
        o.addProperty("splitsX", finite(splitsX));
        o.addProperty("splitsY", finite(splitsY));
        o.addProperty("splitsScale", finite(splitsScale));
        o.addProperty("terminalX", finite(terminalX));
        o.addProperty("terminalY", finite(terminalY));
        o.addProperty("terminalScale", finite(terminalScale));
        o.addProperty("exploShotX", finite(exploShotX));
        o.addProperty("exploShotY", finite(exploShotY));
        o.addProperty("exploShotScale", finite(exploShotScale));
        o.addProperty("termSplitX", finite(termSplitX));
        o.addProperty("termSplitY", finite(termSplitY));
        o.addProperty("termSplitScale", finite(termSplitScale));
        o.addProperty("simonProgressX", finite(simonProgressX));
        o.addProperty("simonProgressY", finite(simonProgressY));
        o.addProperty("simonProgressScale", finite(simonProgressScale));
        o.addProperty("petSwapX", finite(petSwapX));
        o.addProperty("petSwapY", finite(petSwapY));
        o.addProperty("petSwapScale", finite(petSwapScale));
        o.addProperty("tacticalX", finite(tacticalX));
        o.addProperty("tacticalY", finite(tacticalY));
        o.addProperty("tacticalScale", finite(tacticalScale));
        o.addProperty("stormDeathX", finite(stormDeathX));
        o.addProperty("stormDeathY", finite(stormDeathY));
        o.addProperty("stormDeathScale", finite(stormDeathScale));
        o.addProperty("secretsX", finite(secretsX));
        o.addProperty("secretsY", finite(secretsY));
        o.addProperty("secretsScale", finite(secretsScale));
        o.addProperty("mapX", finite(mapX));
        o.addProperty("mapY", finite(mapY));
        o.addProperty("mapScale", finite(mapScale));
        o.addProperty("mapInfoX", finite(mapInfoX));
        o.addProperty("mapInfoY", finite(mapInfoY));
        o.addProperty("mapInfoScale", finite(mapInfoScale));
        o.addProperty("scoreTitleX", finite(scoreTitleX));
        o.addProperty("scoreTitleY", finite(scoreTitleY));
        o.addProperty("scoreTitleScale", finite(scoreTitleScale));
        o.addProperty("timerX", finite(timerX));
        o.addProperty("timerY", finite(timerY));
        o.addProperty("timerScale", finite(timerScale));
        o.addProperty("timerPopupX", finite(timerPopupX));
        o.addProperty("timerPopupY", finite(timerPopupY));
        o.addProperty("timerPopupScale", finite(timerPopupScale));
        o.addProperty("pestTitleX", finite(pestTitleX));
        o.addProperty("pestTitleY", finite(pestTitleY));
        o.addProperty("pestTitleScale", finite(pestTitleScale));
        o.addProperty("mouseLockX", finite(mouseLockX));
        o.addProperty("mouseLockY", finite(mouseLockY));
        o.addProperty("mouseLockScale", finite(mouseLockScale));
        o.addProperty("simonSaysPB", simonSaysPB);
        o.addProperty("blazePB", blazePB);
        o.addProperty("ticTacToePB", ticTacToePB);
        o.addProperty("stormDeathPbF7", stormDeathPbF7);
        o.addProperty("stormDeathPbM7", stormDeathPbM7);
        o.addProperty("exploShotPbF7", exploShotPbF7);
        o.addProperty("exploShotPbM7", exploShotPbM7);
        o.addProperty("lastRunFloor", lastRunFloor);
        o.addProperty("splitsPbReset", splitsPbReset);
        o.addProperty("lagAveragesCleaned", lagAveragesCleaned);
        o.addProperty("chatFiltersDeleted", chatFiltersDeleted);
        o.add("actionbarPos", actionbarPosJson());
        writeAsync(DATA_FILE, GSON.toJson(o), "data");
    }

    private static String fixed2(double v) {
        return String.format(Locale.US, "%.2f", Double.isFinite(v) ? v : 0.0);
    }

    private static float finite(float v) {
        return Float.isFinite(v) ? v : 0f;
    }

    private static JsonObject actionbarPosJson() {
        JsonObject o = new JsonObject();
        for (var e : actionbarPos.entrySet()) {
            float[] v = e.getValue();
            JsonArray arr = new JsonArray();
            arr.add(finite(v[0]));
            arr.add(finite(v[1]));
            arr.add(finite(v[2]));
            o.add(e.getKey(), arr);
        }
        return o;
    }

    public static void saveComposter() {
        JsonObject o = new JsonObject();
        o.addProperty("composterFueledAt", composterFueledAt);
        o.addProperty("composterFuelAt", composterFuelAt);
        o.addProperty("composterSpeedTier", composterSpeedTier);
        o.addProperty("composterCostTier", composterCostTier);
        o.addProperty("composterUpgradesScanned", composterUpgradesScanned);
        writeAsync(COMPOSTER_FILE, GSON.toJson(o), "composter data");
    }

    public static void addSplitAverage(String floor, String splitName, long ms) {
        double seconds = ms / 1000.0;
        var floorMap = splitAverages.computeIfAbsent(floor, k -> new HashMap<>());
        double[] existing = floorMap.get(splitName);
        if (existing != null && existing[1] > 0) {
            Double threshold = SPLIT_OUTLIER_THRESHOLDS.get(splitName);
            if (threshold != null && seconds > existing[0] * (1.0 + threshold)) return;
        }
        floorMap.merge(splitName, new double[]{seconds, 1},
                (old, v) -> new double[]{(old[0] * old[1] + seconds) / (old[1] + 1), old[1] + 1});
    }

    public static void addLagAverage(String floor, long lagMs, long realMs) {
        if (lagMs <= 0 || realMs <= 0) return;
        if (lagMs > realMs * MAX_LAG_FRACTION) {
            LOG.info("Rejected bogus lag sample: {}ms of a {}ms run, floor={}", lagMs, realMs, floor);
            return;
        }
        addSplitAverage(floor, "Lag", lagMs);
    }

    private static void cleanLagAverages() {
        boolean changed = false;
        for (var floorEntry : splitAverages.entrySet()) {
            var floorMap = floorEntry.getValue();
            double[] lag = floorMap.get("Lag");
            if (lag == null || lag[1] <= 0) continue;
            double runSec = 0;
            for (var splitEntry : floorMap.entrySet()) {
                String name = splitEntry.getKey();
                if (name.equals("Lag") || name.equals("Boss Entry")) continue;
                runSec += splitEntry.getValue()[0];
            }
            if (runSec > 0 && lag[0] > runSec * MAX_LAG_FRACTION) {
                floorMap.remove("Lag");
                changed = true;
                LOG.info("Dropped bogus Lag average {}s on {} (run averages {}s)",
                        fixed2(lag[0]), floorEntry.getKey(), fixed2(runSec));
            }
        }
        if (changed) saveSplits();
    }

    public static long getSplitAverage(String floor, String splitName) {
        var floorMap = splitAverages.get(floor);
        if (floorMap == null) return -1;
        double[] data = floorMap.get(splitName);
        if (data == null || data[1] == 0) return -1;
        return (long)(data[0] * 1000);
    }

    public static void addSplitLagAverage(String floor, String splitName, long lagMs, long realMs) {
        if (floor == null || realMs <= 0 || lagMs < 0) return;
        if (lagMs > realMs * MAX_LAG_FRACTION) return;
        double lagSec = lagMs / 1000.0;
        var floorMap = splitLagAverages.computeIfAbsent(floor, k -> new HashMap<>());
        floorMap.merge(splitName, new double[]{lagSec, 1},
                (old, v) -> new double[]{(old[0] * old[1] + lagSec) / (old[1] + 1), old[1] + 1});
    }

    public static long getSplitLagAverageMs(String floor, String splitName) {
        var floorMap = splitLagAverages.get(floor);
        if (floorMap == null) return -1;
        double[] data = floorMap.get(splitName);
        if (data == null || data[1] == 0) return -1;
        return (long)(data[0] * 1000);
    }

    public static void addTerminalAverage(String floor, String section, int ticks, long realMs) {
        if (floor == null) return;
        double realSec = realMs / 1000.0;
        double lagSec  = (realMs - ticks * 50L) / 1000.0;
        var floorMap = terminalAverages.computeIfAbsent(floor, k -> new HashMap<>());
        double[] existing = floorMap.get(section);
        if (existing != null && existing[2] > 0 && realSec > existing[0] * (1.0 + TERMINAL_OUTLIER_THRESHOLD)) return;
        floorMap.merge(section, new double[]{realSec, lagSec, 1},
            (old, v) -> new double[]{
                (old[0] * old[2] + realSec) / (old[2] + 1),
                (old[1] * old[2] + lagSec)  / (old[2] + 1),
                old[2] + 1
            });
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
            Map<String, double[]> floorMap = new HashMap<>();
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
        var topMap = subSplitAverages.computeIfAbsent(floor, k -> new HashMap<>());
        var subMap = topMap.computeIfAbsent(topSplit, k -> new HashMap<>());
        subMap.merge(subSplit, new double[]{seconds, 1},
                (old, v) -> new double[]{(old[0] * old[1] + seconds) / (old[1] + 1), old[1] + 1});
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
            var topMap = new HashMap<String, Map<String, double[]>>();
            JsonObject topObj = obj.getAsJsonObject(floor);
            for (String topSplit : topObj.keySet()) {
                JsonObject subObj = topObj.getAsJsonObject(topSplit);
                if ("Terminals".equals(topSplit)) {
                    var termMap = terminalAverages.computeIfAbsent(floor, k -> new HashMap<>());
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
                    var subMap = new HashMap<String, double[]>();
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
            }
    }

    private static double round2(double v) {
        return Math.round(v * 100) / 100.0;
    }

    public static void saveSubSplits() {
        var allFloors = new TreeSet<String>();
        allFloors.addAll(subSplitAverages.keySet());
        allFloors.addAll(terminalAverages.keySet());

        JsonObject root = new JsonObject();
        for (String floor : allFloors) {
            JsonObject floorObj = new JsonObject();

            var topNames = new TreeSet<String>(Comparator.comparingInt(t -> {
                int idx = SPLIT_ORDER.indexOf(t);
                return idx < 0 ? 999 : idx;
            }));
            if (terminalAverages.containsKey(floor)) topNames.add("Terminals");
            var floorSubs = subSplitAverages.get(floor);
            if (floorSubs != null) topNames.addAll(floorSubs.keySet());

            for (String topName : topNames) {
                JsonObject topObj = new JsonObject();
                if ("Terminals".equals(topName)) {
                    var termMap = terminalAverages.get(floor);
                    String[] order = {"S1", "S2", "S3", "S4"};
                    var keys = new ArrayList<String>();
                    for (String k : order) if (termMap.containsKey(k)) keys.add(k);
                    for (String k : termMap.keySet()) if (!Arrays.asList(order).contains(k)) keys.add(k);
                    for (String k : keys) {
                        double[] v = termMap.get(k);
                        JsonArray arr = new JsonArray();
                        arr.add(round2(v[0]));
                        arr.add(round2(v[1]));
                        arr.add((int) v[2]);
                        topObj.add(k, arr);
                    }
                } else {
                    var subMap = subSplitAverages.get(floor).get(topName);
                    var subs = new ArrayList<>(subMap.entrySet());
                    List<String> order = SUB_SPLIT_ORDER.get(topName);
                    if (order != null) {
                        subs.sort(Comparator.comparingInt(e -> {
                            int idx = order.indexOf(e.getKey());
                            return idx < 0 ? 999 : idx;
                        }));
                    }
                    for (var se : subs) {
                        JsonArray arr = new JsonArray();
                        arr.add(round2(se.getValue()[0]));
                        arr.add((int) se.getValue()[1]);
                        topObj.add(se.getKey(), arr);
                    }
                }
                floorObj.add(topName, topObj);
            }
            root.add(floor, floorObj);
        }
        writeAsync(SUB_SPLITS_FILE, GSON.toJson(root), "sub-splits");
    }

    private static final Map<String, Long> SPLIT_MIN_MS = Map.ofEntries(
            Map.entry("Blood Open",   8_000L),
            Map.entry("Blood Clear", 15_000L),
            Map.entry("Portal",       1_000L),
            Map.entry("Boss Entry",  30_000L),
            Map.entry("Bonzo",        5_000L),
            Map.entry("Scarf",        5_000L),
            Map.entry("Professor",    5_000L),
            Map.entry("Thorn",        5_000L),
            Map.entry("Livid",        5_000L),
            Map.entry("Terracottas", 15_000L),
            Map.entry("Giants",       5_000L),
            Map.entry("Sadan",        5_000L),
            Map.entry("Maxor",       10_000L),
            Map.entry("Storm",       20_000L),
            Map.entry("Terminals",   20_000L),
            Map.entry("Goldor",       3_000L),
            Map.entry("Necron",      20_000L),
            Map.entry("Dragons",     25_000L)
    );

    public static long splitMinMs(String splitName) {
        Long v = splitName == null ? null : SPLIT_MIN_MS.get(splitName);
        return v == null ? 0L : v;
    }

    public static void updateSplitPB(String floor, String splitName, long realMs, long tickMs) {
        if (floor == null || splitName == null) return;
        if (realMs > 0 && tickMs > realMs + 1000) tickMs = 0;
        long min = splitMinMs(splitName);
        if (realMs > 0 && realMs < min) {
            LOG.warn("Rejected impossible {} split on {}: {}ms", splitName, floor, realMs);
            realMs = 0;
        }
        if (tickMs > 0 && tickMs < min) tickMs = 0;
        if (realMs <= 0 && tickMs <= 0) return;
        var floorMap = splitPBs.computeIfAbsent(floor, k -> new HashMap<>());
        long[] cur = floorMap.computeIfAbsent(splitName, k -> new long[]{0, 0});
        if (realMs > 0 && (cur[0] == 0 || realMs < cur[0])) cur[0] = realMs;
        if (tickMs > 0 && (cur[1] == 0 || tickMs < cur[1])) cur[1] = tickMs;
    }

    public static long[] getSplitPB(String floor, String splitName) {
        var floorMap = splitPBs.get(floor);
        if (floorMap == null) return null;
        return floorMap.get(splitName);
    }

    public static int clearSplitPBs() {
        int n = 0;
        for (var f : splitPBs.values()) n += f.size();
        splitPBs.clear();
        saveSplitPBs();
        return n;
    }

    public static int clearSplitPBs(String floor) {
        if (floor == null) return 0;
        var floorMap = splitPBs.remove(floor);
        int n = floorMap == null ? 0 : floorMap.size();
        if (n > 0) saveSplitPBs();
        return n;
    }

    public static boolean clearSplitPB(String floor, String splitName) {
        if (floor == null || splitName == null) return false;
        var floorMap = splitPBs.get(floor);
        if (floorMap == null || floorMap.remove(splitName) == null) return false;
        if (floorMap.isEmpty()) splitPBs.remove(floor);
        saveSplitPBs();
        return true;
    }

    private static void loadSplitPBs(JsonObject obj) {
        splitPBs.clear();
        for (String floor : obj.keySet()) {
            Map<String, long[]> floorMap = new HashMap<>();
            JsonObject splits = obj.getAsJsonObject(floor);
            for (String name : splits.keySet()) {
                var arr = splits.getAsJsonArray(name);
                long real = arr.size() > 0 ? arr.get(0).getAsLong() : 0;
                long tick = arr.size() > 1 ? arr.get(1).getAsLong() : 0;
                if (real > 0 && tick > real + 1000) tick = 0;
                long min = splitMinMs(name);
                if (real > 0 && real < min) {
                    LOG.warn("Dropped impossible stored {} PB on {}: {}ms", name, floor, real);
                    real = 0;
                }
                if (tick > 0 && tick < min) tick = 0;
                floorMap.put(name, new long[]{real, tick});
            }
            splitPBs.put(floor, floorMap);
        }
    }

    public static void saveSplitPBs() {
        writeAsync(SPLITS_PB_FILE, GSON.toJson(bySplitOrder(splitPBs, DataStore::pbRow)), "split PBs");
    }

    public static void updateRoomSecretPB(String roomName, long realMs, long tickMs) {
        if (roomName == null || realMs <= 0) return;
        if (tickMs > realMs + 1000) tickMs = 0;
        long[] cur = roomSecretPBs.computeIfAbsent(roomName, k -> new long[]{0, 0});
        if (cur[0] == 0 || realMs < cur[0]) cur[0] = realMs;
        if (tickMs > 0 && (cur[1] == 0 || tickMs < cur[1])) cur[1] = tickMs;
    }

    public static long[] getRoomSecretPB(String roomName) {
        return roomName == null ? null : roomSecretPBs.get(roomName);
    }

    public static int clearRoomSecretPBs() {
        int n = roomSecretPBs.size();
        roomSecretPBs.clear();
        saveRoomSecretPBs();
        return n;
    }

    public static boolean clearRoomSecretPB(String roomName) {
        if (roomName == null || roomSecretPBs.remove(roomName) == null) return false;
        saveRoomSecretPBs();
        return true;
    }

    private static void loadRoomSecretPBs(JsonObject obj) {
        roomSecretPBs.clear();
        for (String name : obj.keySet()) {
            var arr = obj.getAsJsonArray(name);
            long real = arr.size() > 0 ? arr.get(0).getAsLong() : 0;
            long tick = arr.size() > 1 ? arr.get(1).getAsLong() : 0;
            if (real > 0 && tick > real + 1000) tick = 0;
            if (real > 0) roomSecretPBs.put(name, new long[]{real, tick});
        }
    }

    public static void saveRoomSecretPBs() {
        JsonObject root = new JsonObject();
        for (var e : new TreeMap<>(roomSecretPBs).entrySet()) root.add(e.getKey(), pbRow(e.getValue()));
        writeAsync(ROOM_SECRETS_PB_FILE, GSON.toJson(root), "room secrets PBs");
    }

    private static final Pattern HMS =
            Pattern.compile("(?:(\\d+)h)?\\s*(?:(\\d+)m)?\\s*(?:(\\d+)s)?");

    public static long timeToSeconds(String time) {
        if (time == null) return -1;
        Matcher m = HMS.matcher(time.trim());
        if (!m.matches()) return -1;
        long h = m.group(1) != null ? Long.parseLong(m.group(1)) : 0;
        long mi = m.group(2) != null ? Long.parseLong(m.group(2)) : 0;
        long s = m.group(3) != null ? Long.parseLong(m.group(3)) : 0;
        long total = h * 3600 + mi * 60 + s;
        return total > 0 ? total : -1;
    }

    public static String getScoreBest(String key) {
        return key == null ? null : scoreBestTimes.get(key);
    }

    public static boolean updateScoreBest(String key, String time) {
        if (key == null || time == null) return false;
        long cur = timeToSeconds(time);
        if (cur < 0) return false;
        String best = scoreBestTimes.get(key);
        long bestSec = best != null ? timeToSeconds(best) : Long.MAX_VALUE;
        if (cur < bestSec) {
            scoreBestTimes.put(key, time);
            saveScoreBestTimes();
            return true;
        }
        return false;
    }

    private static void loadScoreBestTimes(JsonObject obj) {
        scoreBestTimes.clear();
        boolean dropped = false;
        for (String key : obj.keySet()) {
            if (!key.endsWith("-270") && !key.endsWith("-300")) { dropped = true; continue; }
            try { scoreBestTimes.put(key, obj.get(key).getAsString()); } catch (Exception ignored) {}
        }
        if (dropped) saveScoreBestTimes();
    }

    public static void saveScoreBestTimes() {
        JsonObject obj = new JsonObject();
        var floors = new ArrayList<>(scoreBestTimes.keySet());
        Collections.sort(floors);
        for (String f : floors) obj.addProperty(f, scoreBestTimes.get(f));
        writeAsync(SCORE_BEST_FILE, GSON.toJson(obj), "score PBs");
    }

    public static void saveCroesus() {
        JsonObject o = new JsonObject();
        o.addProperty("runs", croesusRuns);
        o.add("loot", GSON.toJsonTree(croesusLoot));
        writeAsync(CROESUS_FILE, GSON.toJson(o), "croesus loot");
    }
}
