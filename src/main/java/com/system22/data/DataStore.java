package com.system22.data;

import com.google.gson.Gson;
import com.mojang.blaze3d.platform.InputConstants;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.system22.feature.dev.LegitToggle;
import com.system22.feature.general.InventoryButtons;
import com.system22.util.Background;
import com.system22.util.ErrorReport;
import com.system22.util.GuiUtil;
import net.fabricmc.loader.api.FabricLoader;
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
    private static final Gson SETTINGS_GSON = new GsonBuilder().setPrettyPrinting().registerTypeAdapterFactory(new HexColors()).create();
    private static final Path CONFIG_DIR           = FabricLoader.getInstance().getConfigDir().resolve("System22");
    private static final Path SETTINGS_FILE        = CONFIG_DIR.resolve("settings").resolve("settings.json");
    private static final Path SETTINGS_BACKUP      = CONFIG_DIR.resolve("settings").resolve("settings.json.bak");
    private static final Path DATA_FILE            = CONFIG_DIR.resolve("data").resolve("data.json");
    private static final Path COMPOSTER_FILE       = CONFIG_DIR.resolve("data").resolve("composter.json");
    private static final Path DAILY_FILE           = CONFIG_DIR.resolve("data").resolve("daily.json");
    private static final Path BUTTONS_FILE         = CONFIG_DIR.resolve("data").resolve("inventory_buttons.json");
    private static final Path DUNGEON_DIR          = CONFIG_DIR.resolve("dungeon");
    private static final Path SPLITS_DIR           = DUNGEON_DIR.resolve("splits");
    private static final Path SPLITS_FILE          = SPLITS_DIR.resolve("splits.json");
    private static final Path SPLIT_LAG_FILE       = SPLITS_DIR.resolve("split_lag.json");
    private static final Path SUB_SPLITS_FILE      = SPLITS_DIR.resolve("sub_splits.json");
    private static final Path SPLITS_PB_FILE       = SPLITS_DIR.resolve("splits_pb.json");
    private static final Path FLOOR_XP_FILE        = DUNGEON_DIR.resolve("floor_xp.json");
    private static final Path ROOM_SECRETS_PB_FILE = DUNGEON_DIR.resolve("room_secrets_pb.json");
    private static final Path SCORE_BEST_FILE      = DUNGEON_DIR.resolve("score_best.json");
    private static final Path CROESUS_FILE         = DUNGEON_DIR.resolve("croesus.json");
    private static final Path PBS_FILE             = DUNGEON_DIR.resolve("pbs.json");

    public static Settings settings = new Settings();

    private static final List<String> SPLIT_ORDER = List.of(
        "Blood Open", "Blood Clear", "300 Score", "Portal", "Boss Entry",
        "First Kill", "Second Kill", "Undeads", "Scarf", "Guardians", "Phase 1", "Phase 2",
        "Dialogue", "Thorn Kill", "First Bow", "Second Bow", "Third Bow", "Fourth Bow", "Fifth Bow", "Sixth Bow",
        "Livid Kill",
        "Terracottas", "Giants", "Sadan",
        "Maxor", "Storm", "Terminals", "S1", "S2", "S3", "S4", "Goldor", "Necron", "Dragons",
        "Lag"
    );

    public static final class HudPos {
        public float x, y, scale;
        public final float defX, defY, defScale;
        final String key;

        HudPos(String key, float x, float y, float scale) {
            this.key = key; this.x = defX = x; this.y = defY = y; this.scale = defScale = scale;
        }

        public float lineX(int width) { return x > 0 ? x : 100 + width / 2 * GuiUtil.clampScale(scale); }

        public float lineX(int width, int live) { return Math.max(live / 2 * GuiUtil.clampScale(scale), lineX(width)); }
    }

    private static final List<HudPos> HUDS = new ArrayList<>();

    private static HudPos hud(String key, float x, float y, float scale) {
        HudPos p = new HudPos(key, x, y, scale);
        HUDS.add(p);
        return p;
    }

    public static final HudPos clockHud             = hud("clock",               0, 100, 1.0f);
    public static final HudPos petSwapTitleHud      = hud("petSwapTitle",      100, 100, 1.0f);
    public static final HudPos timerHud             = hud("timer",               0, 100, 1.0f);
    public static final HudPos timerPopupHud        = hud("timerPopup",         -1,  -1, 1.5f);
    public static final HudPos bestiaryHud          = hud("bestiary",          100, 100, 1.0f);
    public static final HudPos dungeonMapHud        = hud("dungeonMap",        100, 100, 1.5f);
    public static final HudPos mapInfoHud           = hud("mapInfo",             0, 100, 1.0f);
    public static final HudPos secretDisplayHud     = hud("secretDisplay",     100, 100, 1.0f);
    public static final HudPos puzzleOverlayHud     = hud("puzzleOverlay",     100, 100, 1.0f);
    public static final HudPos dungeonSplitsHud     = hud("dungeonSplits",     100, 100, 1.0f);
    public static final HudPos bloodRushHud         = hud("bloodRush",         100, 100, 1.0f);
    public static final HudPos terminalSplitsHud    = hud("terminalSplits",    100, 100, 1.0f);
    public static final HudPos scoreTitleHud        = hud("scoreTitle",         -1,  -1, 1.5f);
    public static final HudPos explosiveShotHud     = hud("explosiveShot",     100, 100, 1.0f);
    public static final HudPos stormDeathTimerHud   = hud("stormDeathTimer",     0, 100, 1.0f);
    public static final HudPos terminalTrackerHud   = hud("terminalTracker",   100, 100, 1.0f);
    public static final HudPos positionalAlertsHud  = hud("positionalAlerts",   -1,  -1, 1.5f);
    public static final HudPos simonSaysProgressHud = hud("simonSaysProgress", 100, 100, 1.0f);
    public static final HudPos tacticalInsertionHud = hud("tacticalInsertion",   0, 100, 1.0f);
    public static final HudPos venomousStacksHud    = hud("venomousStacks",      0, 100, 1.0f);
    public static final HudPos pestTimerHud         = hud("pestTimer",          -1,  -1, 2.0f);
    public static final HudPos mouseLockHud         = hud("mouseLock",           0, 100, 1.0f);
    public static final HudPos screenImageHud       = hud("screenImage",       100, 100, 1.0f);
    public static final HudPos screenTextHud        = hud("screenText",          0, 100, 1.0f);
    public static final HudPos dailyHud             = hud("daily",              10, 120, 1.0f);
    public static final HudPos searchBarHud         = hud("searchBar",          -1,  -1, 1.0f);

    private static final String[] AB_IDS = {
        "health", "defense", "trueDefense", "mana", "vitality", "manaUse",
        "skillXp", "termLaser", "armorStacks", "ragAxe", "bits"
    };
    public static final Map<String, HudPos> actionbarPos = new LinkedHashMap<>();
    static {
        for (int i = 0; i < AB_IDS.length; i++) actionbarPos.put(AB_IDS[i], new HudPos(AB_IDS[i], 100f, 100f + i * 12f, 1.0f));
    }
    public static HudPos getActionbarPos(String id) {
        return actionbarPos.computeIfAbsent(id, k -> new HudPos(k, 100f, 100f, 1.0f));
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
        Map.entry("First Kill",     0.75),
        Map.entry("Second Kill",    0.75),
        Map.entry("Undeads",        0.75),
        Map.entry("Scarf",          0.75),
        Map.entry("Guardians",      0.75),
        Map.entry("Phase 1",        0.75),
        Map.entry("Phase 2",        0.75),
        Map.entry("Dialogue",       0.75),
        Map.entry("Thorn Kill",     0.75),
        Map.entry("Livid Kill",     0.75)
    );
    private static final List<String> OLD_BOSS_SPLITS = List.of("Bonzo", "Scarf", "Professor", "Thorn", "Livid");
    private static final double TERMINAL_OUTLIER_THRESHOLD = 0.50;
    public static final double MAX_LAG_FRACTION = 0.25;
    private static final Map<String, List<String>> SUB_SPLIT_ORDER = Map.of(
        "Maxor",   List.of("crystals", "maxorEnd"),
        "Storm",   List.of("preEnrage", "postEnrage"),
        "Dragons", List.of("dragon1", "dragon2", "dragon3", "dragon4", "p5end"),
        "Thorn Kill", List.of("First Bow", "Second Bow", "Third Bow", "Fourth Bow", "Fifth Bow", "Sixth Bow")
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
    public static int croesusKismets = 0;
    public static final Map<String, Integer> croesusLoot = new LinkedHashMap<>();

    public static long    composterFueledAt      = -1;
    public static long    composterFuelAt        = -1;
    public static int     composterSpeedTier     = 0;
    public static int     composterCostTier      = 0;
    public static boolean composterUpgradesScanned = false;
    public static float   composterOmMax         = -1f;
    public static float   composterFuelMax       = -1f;

    public static final Map<String, long[]> daily = new HashMap<>();

    public static long    simonSaysPB              = -1;
    public static long    blazePB                  = -1;
    public static long    ticTacToePB              = -1;

    public static long    stormDeathPbF7           = -1;
    public static long    stormDeathPbM7           = -1;

    public static long    exploShotPbF7            = -1;
    public static long    exploShotPbM7            = -1;

    public static long    chatFiltersDeleted       = 0;

    public static int     potionsSold              = 0;
    public static long    potionCoins              = 0;

    public static String  lastVersion              = null;
    public static boolean hudsSpread;
    public static boolean hudsCentered = true;

    private static boolean bossPiecesSplit         = false;

    public static final Map<String, String> keybinds = new LinkedHashMap<>();

    private static int badEntries;
    private static RuntimeException firstBad;

    private static void entry(Runnable body) {
        try {
            body.run();
        } catch (RuntimeException e) {
            badEntries++;
            if (firstBad == null) firstBad = e;
        }
    }

    private static void readJson(Path file, Consumer<JsonObject> body) {
        String unsaved = unsaved(file, DataStore::wholeObject);
        if (unsaved != null) {
            try {
                body.accept(JsonParser.parseString(unsaved).getAsJsonObject());
                writeAsync(file, unsaved, file.getFileName().toString());
                return;
            } catch (Exception e) {
                ErrorReport.logOnce("E115", "Unsaved " + file.getFileName(), e.toString());
            }
        }
        if (!Files.exists(file)) return;
        badEntries = 0;
        firstBad = null;
        try (Reader r = Files.newBufferedReader(file)) {
            body.accept(JsonParser.parseReader(r).getAsJsonObject());
        } catch (Exception e) {
            quarantine(file, e);
            return;
        }
        if (badEntries > 0) keepBadCopy(file, badEntries, firstBad);
    }

    public static String readText(Path file) throws IOException {
        String unsaved = unsaved(file, DataStore::wholeObject);
        if (unsaved == null) return Files.exists(file) ? Files.readString(file) : null;
        writeAsync(file, unsaved, file.getFileName().toString());
        return unsaved;
    }

    private static boolean wholeObject(String raw) {
        return JsonParser.parseString(raw).isJsonObject();
    }

    public static void keepBadCopy(Path file, int bad, Throwable cause) {
        Path bak = file.resolveSibling(file.getFileName() + ".bak-bad");
        try {
            if (Files.exists(bak) && Files.mismatch(file, bak) == -1) return;
        } catch (IOException ignored) {
        }
        ErrorReport.send("E1818", file.getFileName() + " (" + bad + " bad entries skipped)", cause);
        try {
            Files.copy(file, bak, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            LOG.error("Skipped {} bad entries in {}; copied it to {}", bad, file.getFileName(), bak.getFileName());
        } catch (IOException e) {
            LOG.error("Skipped {} bad entries in {} and could not copy it", bad, file.getFileName(), e);
        }
    }

    private static Settings readSettingsBackup() {
        try {
            Settings s = parseSettings(Files.readString(SETTINGS_BACKUP));
            if (s != null) {
                LOG.warn("Restored settings from {}", SETTINGS_BACKUP.getFileName());
                return s;
            }
            throw new IOException(SETTINGS_BACKUP.getFileName() + " is empty");
        } catch (Exception e) {
            LOG.warn("No usable settings backup: {}", e.getMessage());
            ErrorReport.send("E1801", "Settings Backup", e);
        }
        return new Settings();
    }

    private static Settings parseSettings(String raw) {
        Settings s = SETTINGS_GSON.fromJson(raw, Settings.class);
        if (s != null && !JsonParser.parseString(raw).getAsJsonObject().has("keysScancodes")) s.keysScancodes = false;
        return s;
    }

    private static String unsaved(Path file, java.util.function.Predicate<String> whole) {
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        if (!Files.exists(tmp)) return null;
        try {
            if (Files.exists(file) && Files.getLastModifiedTime(tmp).compareTo(Files.getLastModifiedTime(file)) < 0) return null;
            String raw = Files.readString(tmp);
            if (!whole.test(raw)) throw new IOException(tmp.getFileName() + " is not a whole save");
            LOG.warn("Loaded unsaved {} from {}", file.getFileName(), tmp.getFileName());
            return raw;
        } catch (Exception e) {
            ErrorReport.logOnce("E115", "Unsaved " + file.getFileName(), e.toString());
            return null;
        }
    }

    public static void migrateDashOpacity(Settings s) {
        if (s.mapGuessDashMoved) return;
        s.mapGuessDashMoved = true;
        if (s.mapGuessDashOpacity == 70) s.mapGuessDashOpacity = 40;
    }

    public static void migrateWholeMapSizes(Settings s) {
        s.mapDoorThickness = (float) Math.floor(s.mapDoorThickness);
        s.mapBackgroundSize = (float) Math.floor(s.mapBackgroundSize);
    }

    public static void migrateTextScale(Settings s) {
        if (s.mapTextMoved) return;
        s.mapTextMoved = true;
        if (s.mapTextScaling == 0.45f) s.mapTextScaling = 0.5f;
    }

    public static void load() {
        try {
            Files.createDirectories(SETTINGS_FILE.getParent());
            Files.createDirectories(DATA_FILE.getParent());
            Files.createDirectories(SPLITS_DIR);
        } catch (IOException e) {
            ErrorReport.send("E101", "Config Folder", e);
            return;
        }

        String unsaved = unsaved(SETTINGS_FILE, raw -> parseSettings(raw) != null);
        boolean settingsExisted = unsaved != null || Files.exists(SETTINGS_FILE);
        String settingsRaw = null;
        if (!settingsExisted) {
            settings.firstInstall = true;
            settings.mapGuessDashMoved = true;
            settings.mapTextMoved = true;
        } else {
            try {
                settingsRaw = unsaved != null ? unsaved : Files.readString(SETTINGS_FILE);
                Settings loaded = parseSettings(settingsRaw);
                if (loaded == null) throw new IOException("settings.json is empty");
                settings = loaded;
            } catch (Exception e) {
                settingsRaw = null;
                quarantine(SETTINGS_FILE, e);
                settings = readSettingsBackup();
            }
            if (settings.trackerSessionIdleMins > 0 && settings.trackerSessionIdleMins < 30) settings.trackerSessionIdleMins = 30;
            if (settings.ssProgressProgressText != null) settings.ssProgressProgressText = settings.ssProgressProgressText.replace("(n)", "<progress>");
            if (settings.pestTimerText != null) settings.pestTimerText = settings.pestTimerText.replace("{time}", "<time>");
            if (settings.mapInfoWords && settings.mapInfoNoWords) settings.mapInfoWords = false;
            settings.mapDoorEspWidth = Math.min(settings.mapDoorEspWidth, 5f);
            settings.mapDoorEspNormalWidth = Math.min(settings.mapDoorEspNormalWidth, 5f);
            settings.pestLineWidth = Math.min(settings.pestLineWidth, 5f);
            if (settings.customEspMobs != null && settings.customEspMobs.remove("Redstone Pigman") && !settings.customEspMobs.contains("Redstone Piglin")) settings.customEspMobs.add("Redstone Piglin");
            migrateDashOpacity(settings);
            migrateTextScale(settings);
            migrateWholeMapSizes(settings);
        }
        if (settings.legitOff) settings.legitSaved = null;
        else if (settings.legitSaved == null) settings.legitSaved = new Settings.LegitSaved();
        LegitToggle.enforce(settings);
        if (settings.mapInfoEnabled == null) settings.mapInfoEnabled = settings.mapInfoWords || settings.mapInfoNoWords;
        if (!settings.mapInfoWords && !settings.mapInfoNoWords) settings.mapInfoWords = true;
        if (settings.activeTab < 0) settings.activeTab = 0;
        if (settingsExisted) {
            String json = SETTINGS_GSON.toJson(settings);
            if (unsaved != null || !json.equals(settingsRaw)) writeAsync(SETTINGS_FILE, json, "Settings");
            if (settingsRaw != null) writeAsync(SETTINGS_BACKUP, GSON.toJson(settings), "Settings Backup");
        }

        readJson(SPLITS_FILE, DataStore::loadSplitAverages);

        readJson(SPLIT_LAG_FILE, DataStore::loadSplitLagAverages);

        readJson(FLOOR_XP_FILE, DataStore::loadFloorXp);

        readJson(SPLITS_PB_FILE, DataStore::loadSplitPBs);

        readJson(ROOM_SECRETS_PB_FILE, DataStore::loadRoomSecretPBs);

        readJson(SCORE_BEST_FILE, DataStore::loadScoreBestTimes);

        readJson(CROESUS_FILE, json -> {
            entry(() -> { if (json.has("runs")) croesusRuns = json.get("runs").getAsInt(); });
            entry(() -> { if (json.has("kismets")) croesusKismets = json.get("kismets").getAsInt(); });
            if (json.has("loot")) {
                for (var e : json.getAsJsonObject("loot").entrySet()) entry(() -> croesusLoot.merge(com.system22.feature.dungeon.croesus.CroesusTracker.clean(e.getKey()), e.getValue().getAsInt(), Integer::sum));
            }
        });

        readJson(SUB_SPLITS_FILE, DataStore::loadSubSplitAverages);

        readJson(PBS_FILE, DataStore::loadPbs);

        readJson(DATA_FILE, json -> {
            hudsCentered = json.has("hudsCentered");
            if (!hudsCentered) for (HudPos p : HUDS) if (p.defX == 0) p.x = 100;
            if (json.has("hud")) entry(() -> {
                JsonObject hud = json.getAsJsonObject("hud");
                for (HudPos p : HUDS) if (hud.has(p.key)) entry(() -> readPos(hud.getAsJsonObject(p.key), p));
                if (json.has("actionbar")) {
                    JsonObject ab = json.getAsJsonObject("actionbar");
                    for (String k : ab.keySet()) entry(() -> {
                        HudPos p = actionbarPos.get(k);
                        if (p != null) readPos(ab.getAsJsonObject(k), p);
                    });
                }
            });
            entry(() -> { if (json.has("chatFiltersDeleted")) chatFiltersDeleted = json.get("chatFiltersDeleted").getAsLong(); });
            entry(() -> { if (json.has("potionsSold")) potionsSold = json.get("potionsSold").getAsInt(); });
            entry(() -> { if (json.has("potionCoins")) potionCoins = json.get("potionCoins").getAsLong(); });
            entry(() -> { if (json.has("lastVersion") && !json.get("lastVersion").isJsonNull()) lastVersion = json.get("lastVersion").getAsString(); });
            if (json.has("keybinds")) entry(() -> json.getAsJsonObject("keybinds").entrySet().forEach(e -> entry(() -> keybinds.put(e.getKey(), e.getValue().getAsString()))));
            entry(() -> { if (json.has("hudsSpread")) hudsSpread = json.get("hudsSpread").getAsBoolean(); });
            entry(() -> { if (json.has("bossPiecesSplit")) bossPiecesSplit = json.get("bossPiecesSplit").getAsBoolean(); });
        });

        readJson(COMPOSTER_FILE, json -> {
            entry(() -> { if (json.has("composterFueledAt"))        composterFueledAt        = json.get("composterFueledAt").getAsLong(); });
            entry(() -> { if (json.has("composterFuelAt"))          composterFuelAt          = json.get("composterFuelAt").getAsLong(); });
            entry(() -> { if (json.has("composterSpeedTier"))       composterSpeedTier       = json.get("composterSpeedTier").getAsInt(); });
            entry(() -> { if (json.has("composterCostTier"))        composterCostTier        = json.get("composterCostTier").getAsInt(); });
            entry(() -> { if (json.has("composterUpgradesScanned")) composterUpgradesScanned = json.get("composterUpgradesScanned").getAsBoolean(); });
            entry(() -> { if (json.has("composterOmMax"))           composterOmMax           = json.get("composterOmMax").getAsFloat(); });
            entry(() -> { if (json.has("composterFuelMax"))         composterFuelMax         = json.get("composterFuelMax").getAsFloat(); });
        });

        readJson(DAILY_FILE, json -> {
            for (var e : json.entrySet()) entry(() -> {
                if (!e.getValue().isJsonArray()) return;
                JsonArray a = e.getValue().getAsJsonArray();
                long[] v = new long[4];
                for (int i = 0; i < v.length && i < a.size(); i++) v[i] = a.get(i).getAsLong();
                daily.put(e.getKey(), v);
            });
        });

        readJson(BUTTONS_FILE, json -> {
            for (var e : json.getAsJsonArray("buttons")) entry(() -> InventoryButtons.read(e.getAsJsonObject()));
        });

        ErrorReport.run("E111", "Boss Split Data Update", DataStore::dropOldBossSplits);
        ErrorReport.run("E114", "Key Setting Update", DataStore::convertKeys);
    }

    private static void convertKeys() {
        if (settings.keysScancodes) return;
        settings.keysScancodes = true;
        int cls = settings.classMessageKey, comp = settings.composterRefillKey;
        settings.classMessageKey = scancodeOf(cls);
        settings.composterRefillKey = scancodeOf(comp);
        LOG.info("Key setting update: Class Message {} -> {}, Composter Refill {} -> {}", cls, settings.classMessageKey, comp, settings.composterRefillKey);
        writeAsync(SETTINGS_FILE, SETTINGS_GSON.toJson(settings), "Settings");
        writeAsync(SETTINGS_BACKUP, GSON.toJson(settings), "Settings Backup");
    }

    private static int scancodeOf(int glfw) {
        if (glfw >= 'A' && glfw <= 'Z') return InputConstants.KEY_A + glfw - 'A';
        if (glfw >= '1' && glfw <= '9') return InputConstants.KEY_1 + glfw - '1';
        if (glfw >= 290 && glfw <= 301) return InputConstants.KEY_F1 + glfw - 290;
        if (glfw >= 302 && glfw <= 313) return InputConstants.KEY_F13 + glfw - 302;
        if (glfw >= 321 && glfw <= 329) return InputConstants.KEY_NUMPAD1 + glfw - 321;
        return switch (glfw) {
            case '0' -> InputConstants.KEY_0;
            case ' ' -> InputConstants.KEY_SPACE;
            case '\'' -> InputConstants.KEY_APOSTROPHE;
            case ',' -> InputConstants.KEY_COMMA;
            case '-' -> InputConstants.KEY_MINUS;
            case '.' -> InputConstants.KEY_PERIOD;
            case '/' -> InputConstants.KEY_SLASH;
            case ';' -> InputConstants.KEY_SEMICOLON;
            case '=' -> InputConstants.KEY_EQUALS;
            case '[' -> InputConstants.KEY_LBRACKET;
            case '\\' -> InputConstants.KEY_BACKSLASH;
            case ']' -> InputConstants.KEY_RBRACKET;
            case '`' -> InputConstants.KEY_GRAVE;
            case 256 -> InputConstants.KEY_ESCAPE;
            case 257 -> InputConstants.KEY_RETURN;
            case 258 -> InputConstants.KEY_TAB;
            case 259 -> InputConstants.KEY_BACKSPACE;
            case 260 -> InputConstants.KEY_INSERT;
            case 261 -> InputConstants.KEY_DELETE;
            case 262 -> InputConstants.KEY_RIGHT;
            case 263 -> InputConstants.KEY_LEFT;
            case 264 -> InputConstants.KEY_DOWN;
            case 265 -> InputConstants.KEY_UP;
            case 266 -> InputConstants.KEY_PAGEUP;
            case 267 -> InputConstants.KEY_PAGEDOWN;
            case 268 -> InputConstants.KEY_HOME;
            case 269 -> InputConstants.KEY_END;
            case 280 -> InputConstants.KEY_CAPSLOCK;
            case 281 -> InputConstants.KEY_SCROLLLOCK;
            case 282 -> InputConstants.KEY_NUMLOCK;
            case 283 -> InputConstants.KEY_PRINTSCREEN;
            case 284 -> InputConstants.KEY_PAUSE;
            case 320 -> InputConstants.KEY_NUMPAD0;
            case 330 -> 99;
            case 331 -> 84;
            case 332 -> InputConstants.KEY_MULTIPLY;
            case 333 -> 86;
            case 334 -> InputConstants.KEY_ADD;
            case 335 -> InputConstants.KEY_NUMPADENTER;
            case 336 -> InputConstants.KEY_NUMPADEQUALS;
            case 340 -> InputConstants.KEY_LSHIFT;
            case 341 -> InputConstants.KEY_LCONTROL;
            case 342 -> InputConstants.KEY_LALT;
            case 343 -> InputConstants.KEY_LGUI;
            case 344 -> InputConstants.KEY_RSHIFT;
            case 345 -> InputConstants.KEY_RCONTROL;
            case 346 -> InputConstants.KEY_RALT;
            case 347 -> InputConstants.KEY_RGUI;
            case 348 -> 101;
            case 161 -> 100;
            default -> -1;
        };
    }

    private static void dropOldBossSplits() {
        if (bossPiecesSplit) return;
        boolean pbs = dropOldBoss(splitPBs), avgs = dropOldBoss(splitAverages), lag = dropOldBoss(splitLagAverages);
        if (pbs)  saveSplitPBs();
        if (avgs) saveSplits();
        if (lag)  saveSplitLag();
        bossPiecesSplit = true;
        saveData();
        LOG.info("Boss split data update: old whole-boss splits on floors 1 to 5 removed (bests={} averages={} lag={})", pbs, avgs, lag);
    }

    private static <V> boolean dropOldBoss(Map<String, Map<String, V>> src) {
        boolean changed = false;
        for (int i = 1; i <= 5; i++) {
            for (String mode : new String[]{"F", "M"}) {
                Map<String, V> f = src.get(mode + i);
                if (f != null && f.keySet().removeAll(OLD_BOSS_SPLITS)) changed = true;
            }
        }
        return changed;
    }

    private static void loadPairMap(JsonObject obj,
                                    Map<String, Map<String, double[]>> target,
                                    boolean skipUnderscore) {
        target.clear();
        for (String floor : obj.keySet()) {
            if (skipUnderscore && floor.startsWith("_")) continue;
            entry(() -> {
                Map<String, double[]> floorMap = new HashMap<>();
                JsonObject entries = obj.getAsJsonObject(floor);
                for (String name : entries.keySet()) entry(() -> {
                    var arr = entries.getAsJsonArray(name);
                    floorMap.put(name, new double[]{arr.get(0).getAsDouble(), arr.get(1).getAsDouble()});
                });
                target.put(floor, floorMap);
            });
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
                ErrorReport.send("E103", label + " Save", e);
            }
        });
    }

    public static void writeAtomic(Path file, String text) throws IOException {
        Files.createDirectories(file.getParent());
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        Files.writeString(tmp, text);
        for (int attempt = 0; ; attempt++) {
            try {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                return;
            } catch (java.nio.file.NoSuchFileException e) {
                throw e;
            } catch (java.nio.file.FileSystemException e) {
                if (attempt >= MOVE_RETRIES) throw e;
                LOG.warn("Save of {} blocked ({}), retry {} of {}", file.getFileName(), e.getClass().getSimpleName(), attempt + 1, MOVE_RETRIES);
                try {
                    Thread.sleep(MOVE_RETRY_BASE_MS << attempt);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw e;
                }
            }
        }
    }

    private static final int MOVE_RETRIES = 5;
    private static final long MOVE_RETRY_BASE_MS = 25L;

    public static void quarantine(Path file, Exception cause) {
        Path bak = file.resolveSibling(file.getFileName() + ".bak-" + System.currentTimeMillis());
        ErrorReport.send("E102", file.getFileName().toString(), cause);
        try {
            Files.move(file, bak);
            LOG.error("Could not read {}; moved it to {}", file.getFileName(), bak.getFileName());
        } catch (IOException e) {
            LOG.error("Could not read {} and could not back it up", file.getFileName(), e);
            ErrorReport.send("E1802", file.getFileName() + " Backup", e);
        }
    }

    public static void saveSettings() {
        writeAsync(SETTINGS_FILE, SETTINGS_GSON.toJson(settings), "Settings");
        writeAsync(SETTINGS_BACKUP, GSON.toJson(settings), "Settings Backup");
    }

    public static void saveSplits() {
        writeAsync(SPLITS_FILE, GSON.toJson(bySplitOrder(splitAverages, DataStore::avgRow)), "Splits");
    }

    public static void saveSplitLag() {
        writeAsync(SPLIT_LAG_FILE, GSON.toJson(bySplitOrder(splitLagAverages, DataStore::avgRow)), "Split Lag");
    }

    public static void saveFloorXp() {
        writeAsync(FLOOR_XP_FILE, GSON.toJson(bySplitOrder(floorXpAverages, DataStore::avgRow)), "Floor XP");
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
        JsonObject hud = new JsonObject();
        for (HudPos p : HUDS) hud.add(p.key, posJson(p));
        o.add("hud", hud);
        JsonObject ab = new JsonObject();
        for (HudPos p : actionbarPos.values()) ab.add(p.key, posJson(p));
        o.add("actionbar", ab);
        o.addProperty("chatFiltersDeleted", chatFiltersDeleted);
        o.addProperty("splitsPbReset", true);
        o.addProperty("lagAveragesCleaned", true);
        o.addProperty("bossPiecesSplit", bossPiecesSplit);
        o.addProperty("potionsSold", potionsSold);
        o.addProperty("potionCoins", potionCoins);
        o.addProperty("lastVersion", lastVersion);
        o.addProperty("hudsSpread", hudsSpread);
        if (hudsCentered) o.addProperty("hudsCentered", true);
        JsonObject keys = new JsonObject();
        keybinds.forEach(keys::addProperty);
        o.add("keybinds", keys);
        writeAsync(DATA_FILE, GSON.toJson(o), "Data");
    }

    private static float round2(float v) {
        return Float.isFinite(v) ? Math.round(v * 100) / 100f : 0f;
    }

    private static JsonObject posJson(HudPos p) {
        JsonObject o = new JsonObject();
        o.addProperty("x", round2(p.x));
        o.addProperty("y", round2(p.y));
        o.addProperty("scale", round2(p.scale));
        return o;
    }

    private static void readPos(JsonObject o, HudPos p) {
        if (o.has("x"))     p.x     = o.get("x").getAsFloat();
        if (o.has("y"))     p.y     = o.get("y").getAsFloat();
        if (o.has("scale")) p.scale = o.get("scale").getAsFloat();
    }

    private static void loadPbs(JsonObject json) {
        entry(() -> { if (json.has("blazePB"))        blazePB        = json.get("blazePB").getAsLong(); });
        entry(() -> { if (json.has("ticTacToePB"))    ticTacToePB    = json.get("ticTacToePB").getAsLong(); });
        entry(() -> { if (json.has("exploShotPbF7"))  exploShotPbF7  = json.get("exploShotPbF7").getAsLong(); });
        entry(() -> { if (json.has("exploShotPbM7"))  exploShotPbM7  = json.get("exploShotPbM7").getAsLong(); });
        entry(() -> { if (json.has("stormDeathPbF7")) stormDeathPbF7 = json.get("stormDeathPbF7").getAsLong(); });
        entry(() -> { if (json.has("stormDeathPbM7")) stormDeathPbM7 = json.get("stormDeathPbM7").getAsLong(); });
        entry(() -> { if (json.has("simonSaysPB"))    simonSaysPB    = json.get("simonSaysPB").getAsLong(); });
    }

    public static void savePbs() {
        JsonObject o = new JsonObject();
        o.addProperty("blazePB", blazePB);
        o.addProperty("ticTacToePB", ticTacToePB);
        o.addProperty("exploShotPbF7", exploShotPbF7);
        o.addProperty("exploShotPbM7", exploShotPbM7);
        o.addProperty("stormDeathPbF7", stormDeathPbF7);
        o.addProperty("stormDeathPbM7", stormDeathPbM7);
        o.addProperty("simonSaysPB", simonSaysPB);
        writeAsync(PBS_FILE, GSON.toJson(o), "Personal Bests");
    }

    public static void saveComposter() {
        JsonObject o = new JsonObject();
        o.addProperty("composterFueledAt", composterFueledAt);
        o.addProperty("composterFuelAt", composterFuelAt);
        o.addProperty("composterSpeedTier", composterSpeedTier);
        o.addProperty("composterCostTier", composterCostTier);
        o.addProperty("composterUpgradesScanned", composterUpgradesScanned);
        o.addProperty("composterOmMax", composterOmMax);
        o.addProperty("composterFuelMax", composterFuelMax);
        writeAsync(COMPOSTER_FILE, GSON.toJson(o), "Composter Data");
    }

    public static void saveDaily() {
        JsonObject o = new JsonObject();
        daily.forEach((k, v) -> {
            JsonArray a = new JsonArray();
            for (long x : v) a.add(x);
            o.add(k, a);
        });
        writeAsync(DAILY_FILE, GSON.toJson(o), "Daily Reminders");
    }

    public static void saveButtons() {
        writeAsync(BUTTONS_FILE, GSON.toJson(InventoryButtons.write()), "Inventory Buttons");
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

    public static void addSubSplitAverage(String floor, String topSplit, String subSplit, long ms) {
        if (floor == null || (!floor.equals("F7") && !floor.equals("M7") && !floor.equals("F4") && !floor.equals("M4"))) return;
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
        for (String floor : obj.keySet()) entry(() -> {
            var topMap = new HashMap<String, Map<String, double[]>>();
            JsonObject topObj = obj.getAsJsonObject(floor);
            for (String topSplit : topObj.keySet()) entry(() -> {
                JsonObject subObj = topObj.getAsJsonObject(topSplit);
                if ("Terminals".equals(topSplit)) {
                    var termMap = terminalAverages.computeIfAbsent(floor, k -> new HashMap<>());
                    for (String subName : subObj.keySet()) entry(() -> {
                        var arr = subObj.getAsJsonArray(subName);
                        if (arr.size() >= 3) {
                            termMap.put(subName, new double[]{
                                arr.get(0).getAsDouble(),
                                arr.get(1).getAsDouble(),
                                arr.get(2).getAsDouble()
                            });
                        }
                    });
                } else {
                    var subMap = new HashMap<String, double[]>();
                    for (String subName : subObj.keySet()) entry(() -> {
                        var arr = subObj.getAsJsonArray(subName);
                        subMap.put(subName, new double[]{arr.get(0).getAsDouble(), arr.get(1).getAsDouble()});
                    });
                    topMap.put(topSplit, subMap);
                }
            });
            var maxorSubs = topMap.get("Maxor");
            if (maxorSubs != null && maxorSubs.containsKey("p3") && !maxorSubs.containsKey("maxorEnd")) {
                maxorSubs.put("maxorEnd", maxorSubs.remove("p3"));
            }
            var dragonsSubs = topMap.get("Dragons");
            if (dragonsSubs != null) dragonsSubs.remove("dragon5");
            if (dragonsSubs != null && dragonsSubs.containsKey("firstTwoDragons")) topMap.remove("Dragons");
            if (!topMap.isEmpty()) subSplitAverages.put(floor, topMap);
        });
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
        writeAsync(SUB_SPLITS_FILE, GSON.toJson(root), "Sub-Splits");
    }

    private static final Map<String, Long> SPLIT_MIN_MS = Map.ofEntries(
            Map.entry("Blood Open",   8_000L),
            Map.entry("Blood Clear", 15_000L),
            Map.entry("Portal",       1_000L),
            Map.entry("Boss Entry",  30_000L),
            Map.entry("300 Score",   30_000L),
            Map.entry("First Kill",     1_000L),
            Map.entry("Second Kill",    1_000L),
            Map.entry("Undeads",        1_000L),
            Map.entry("Scarf",          1_000L),
            Map.entry("Guardians",      1_000L),
            Map.entry("Phase 1",        1_000L),
            Map.entry("Phase 2",        1_000L),
            Map.entry("Dialogue",       1_000L),
            Map.entry("Thorn Kill",     1_000L),
            Map.entry("Livid Kill",     1_000L),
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

    public static boolean updateSplitPB(String floor, String splitName, long realMs, long tickMs) {
        if (floor == null || splitName == null) return false;
        if (realMs > 0 && tickMs > realMs + 1000) tickMs = 0;
        long min = splitMinMs(splitName);
        if (realMs > 0 && realMs < min) {
            LOG.warn("Rejected impossible {} split on {}: {}ms", splitName, floor, realMs);
            realMs = 0;
        }
        if (tickMs > 0 && tickMs < min) tickMs = 0;
        if (realMs <= 0 && tickMs <= 0) return false;
        var floorMap = splitPBs.computeIfAbsent(floor, k -> new HashMap<>());
        long[] cur = floorMap.computeIfAbsent(splitName, k -> new long[]{0, 0});
        boolean changed = false;
        if (realMs > 0 && (cur[0] == 0 || realMs < cur[0])) { cur[0] = realMs; changed = true; }
        if (tickMs > 0 && (cur[1] == 0 || tickMs < cur[1])) { cur[1] = tickMs; changed = true; }
        return changed;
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

    public static void clearAllSplitData() {
        clearSplitPBs();
        splitAverages.clear();
        splitLagAverages.clear();
        subSplitAverages.clear();
        terminalAverages.clear();
        saveSplits();
        saveSplitLag();
        saveSubSplits();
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
        for (String floor : obj.keySet()) entry(() -> {
            Map<String, long[]> floorMap = new HashMap<>();
            JsonObject splits = obj.getAsJsonObject(floor);
            for (String name : splits.keySet()) entry(() -> {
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
            });
            splitPBs.put(floor, floorMap);
        });
    }

    public static void saveSplitPBs() {
        writeAsync(SPLITS_PB_FILE, GSON.toJson(bySplitOrder(splitPBs, DataStore::pbRow)), "Split Personal Bests");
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
        for (String name : obj.keySet()) entry(() -> {
            var arr = obj.getAsJsonArray(name);
            long real = arr.size() > 0 ? arr.get(0).getAsLong() : 0;
            long tick = arr.size() > 1 ? arr.get(1).getAsLong() : 0;
            if (real > 0 && tick > real + 1000) tick = 0;
            if (real > 0) roomSecretPBs.put(name, new long[]{real, tick});
        });
    }

    public static void saveRoomSecretPBs() {
        JsonObject root = new JsonObject();
        for (var e : new TreeMap<>(roomSecretPBs).entrySet()) root.add(e.getKey(), pbRow(e.getValue()));
        writeAsync(ROOM_SECRETS_PB_FILE, GSON.toJson(root), "Room Secrets Personal Bests");
    }

    private static final Pattern HMS =
            Pattern.compile("(?:(\\d{1,6})h)?\\s*(?:(\\d{1,6})m)?\\s*(?:(\\d{1,6})s)?");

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

    public static boolean beatsScoreBest(String key, String time) {
        if (key == null || time == null) return false;
        long cur = timeToSeconds(time);
        String best = scoreBestTimes.get(key);
        return cur >= 0 && cur < (best != null ? timeToSeconds(best) : Long.MAX_VALUE);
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
            try { scoreBestTimes.put(key, obj.get(key).getAsString()); } catch (Exception e) { ErrorReport.send("E1803", "Score Times", e); }
        }
        if (dropped) saveScoreBestTimes();
    }

    public static void saveScoreBestTimes() {
        JsonObject obj = new JsonObject();
        var floors = new ArrayList<>(scoreBestTimes.keySet());
        Collections.sort(floors);
        for (String f : floors) obj.addProperty(f, scoreBestTimes.get(f));
        writeAsync(SCORE_BEST_FILE, GSON.toJson(obj), "Score Personal Bests");
    }

    public static void saveCroesus() {
        JsonObject o = new JsonObject();
        o.addProperty("runs", croesusRuns);
        o.addProperty("kismets", croesusKismets);
        o.add("loot", GSON.toJsonTree(croesusLoot));
        writeAsync(CROESUS_FILE, GSON.toJson(o), "Croesus Loot");
    }
}
