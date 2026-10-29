package com.system22.feature.dungeon.tracker;

import com.system22.data.DataStore;
import com.system22.feature.dungeon.map.DungeonState;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public final class TrackerSplits {

    private TrackerSplits() {}

    public static final String SS          = "SS";
    public static final String BLOOD_RUSH  = "Blood Rush";
    public static final String CAMP        = "Camp";
    public static final String TERMS       = "Terms";
    public static final String RUN         = "Run";
    public static final String BLOOD_CLEAR = "Blood Clear";
    public static final String PORTAL      = "Portal";
    public static final String BOSS        = "Boss";
    public static final String TERRACOTTAS = "Terracottas";
    public static final String GIANTS      = "Giants";
    public static final String SADAN       = "Sadan";
    public static final String SCORE_300   = "300 score";
    public static final String STORM_KILL  = "Storm Kill";
    public static final String LAG         = "Lag";

    private static final String[] BOSS_ROWS = { "Bonzo", "Scarf", "The Professor", "Thorn", "Livid" };

    private static final String[] SEVENS =
        { BLOOD_RUSH, CAMP, SCORE_300, STORM_KILL, SS, TERMS, RUN };
    private static final String[] SIXES  =
        { BLOOD_RUSH, CAMP, BLOOD_CLEAR, SCORE_300, TERRACOTTAS, GIANTS, SADAN, RUN };
    private static final String[][] LOWER = new String[BOSS_ROWS.length][];
    private static final String[] ENTRANCE =
        { BLOOD_CLEAR, SCORE_300, RUN };

    static {
        for (int i = 0; i < LOWER.length; i++)
            LOWER[i] = new String[]{ BLOOD_RUSH, CAMP, BLOOD_CLEAR, SCORE_300, PORTAL, BOSS_ROWS[i], RUN };
    }

    public static String[] splitsFor(String floor) {
        if (floor == null || floor.length() < 2) return SEVENS;
        if (DungeonState.ENTRANCE.equals(floor)) return ENTRANCE;
        char n = floor.charAt(1);
        if (n == '7') return SEVENS;
        if (n == '6') return SIXES;
        int i = n - '1';
        return LOWER[i >= 0 && i < LOWER.length ? i : 0];
    }

    public static String bossRow(String floor) {
        if (floor == null || floor.length() != 2) return null;
        int i = floor.charAt(1) - '1';
        return i >= 0 && i < BOSS_ROWS.length ? BOSS_ROWS[i] : null;
    }

    private static String rowKey(String split) {
        for (String b : BOSS_ROWS) if (b.equals(split)) return BOSS;
        return split;
    }

    public static boolean isPartyWide(String split) {
        return !SS.equals(split) && !BLOOD_RUSH.equals(split)
            && !CAMP.equals(split) && !BLOOD_CLEAR.equals(split)
            && !STORM_KILL.equals(split);
    }

    public static boolean isTickOnly(String split) {
        return STORM_KILL.equals(split);
    }

    private static final Map<String, Long> MIN_MS = Map.ofEntries(
        Map.entry(SS,           5_000L),
        Map.entry(BLOOD_RUSH,   5_000L),
        Map.entry(CAMP,        30_000L),
        Map.entry(TERMS,       20_000L),
        Map.entry(RUN,         30_000L),
        Map.entry(BLOOD_CLEAR, 15_000L),
        Map.entry(PORTAL,       1_000L),
        Map.entry(BOSS,         5_000L),
        Map.entry(TERRACOTTAS, 15_000L),
        Map.entry(GIANTS,       5_000L),
        Map.entry(SADAN,        5_000L),
        Map.entry(SCORE_300,   30_000L),
        Map.entry(STORM_KILL,   5_000L)
    );

    public static long minMs(String split) {
        Long v = split == null ? null : MIN_MS.get(rowKey(split));
        return v == null ? 0L : v;
    }

    public static boolean plausible(String split, long ms) {
        return ms > 0 && ms >= minMs(split);
    }

    public static final int MAX_SPLITS = Math.max(SEVENS.length, SIXES.length);

    private static final long[] RUSH_SEVENS = { 25_000, 32_000, 20_000, 25_000 };
    private static final long[] CAMP_SEVENS = { 51_000, 53_000, 48_000, 51_000 };

    private static final Map<String, long[]> RUSH_BANDS = Map.ofEntries(
        Map.entry("F7", RUSH_SEVENS),
        Map.entry("M7", RUSH_SEVENS),
        Map.entry("M6", new long[]{ 39_000,  51_000,  32_000,  39_000 }),
        Map.entry("F6", new long[]{ 42_000,  57_000,  32_000,  42_000 }),
        Map.entry("M5", new long[]{ 29_000,  39_000,  23_000,  29_000 }),
        Map.entry("F5", new long[]{ 43_000,  57_000,  33_000,  43_000 }),
        Map.entry("M4", new long[]{ 23_000,  30_000,  19_000,  23_000 }),
        Map.entry("M3", new long[]{ 35_000,  45_000,  28_000,  35_000 }),
        Map.entry("M2", new long[]{ 26_000,  33_000,  22_000,  26_000 })
    );

    private static final Map<String, long[]> CAMP_BANDS = Map.ofEntries(
        Map.entry("F7", CAMP_SEVENS),
        Map.entry("M7", CAMP_SEVENS),
        Map.entry("M5", new long[]{ 48_000,  52_000,  45_000,  48_000 })
    );

    private static final Map<String, long[]> BANDS = Map.ofEntries(
        Map.entry(SS,          new long[]{ 13_000,  14_000,  12_000,  13_000 }),
        Map.entry(TERMS,       new long[]{ 45_000,  51_000,  40_000,  45_000 }),
        Map.entry(RUN,         new long[]{330_000, 360_000, 310_000, 330_000 }),
        Map.entry(BLOOD_CLEAR, new long[]{ 70_000,  85_000,  62_000,  70_000 }),
        Map.entry(PORTAL,      new long[]{  5_000,   8_000,   4_000,   5_000 }),
        Map.entry(BOSS,        new long[]{ 35_000,  45_000,  30_000,  35_000 }),
        Map.entry(TERRACOTTAS, new long[]{ 42_000,  50_000,  36_000,  42_000 }),
        Map.entry(GIANTS,      new long[]{ 13_000,  17_000,  11_000,  13_000 }),
        Map.entry(SADAN,       new long[]{ 14_000,  18_000,  12_000,  14_000 }),
        Map.entry(SCORE_300,   new long[]{300_000, 340_000, 280_000, 300_000 }),
        Map.entry(STORM_KILL,  new long[]{ 35_505,  35_995,  35_505,  35_995 }),
        Map.entry(LAG,         new long[]{  5_000,  10_000,   3_000,   5_000 })
    );

    private static final Map<String, long[]> SCALED_BANDS = new HashMap<>();

    public static long[] bands(String floor, String split) {
        if (BLOOD_RUSH.equals(split)) return floor == null ? null : RUSH_BANDS.get(floor);
        if (CAMP.equals(split))       return floor == null ? null : CAMP_BANDS.get(floor);
        long[] b = BANDS.get(rowKey(split));
        if (b == null) return null;
        if (!RUN.equals(split) && !SCORE_300.equals(split) && !LAG.equals(split)) return b;
        String key = floor + '/' + split;
        long[] cached = SCALED_BANDS.get(key);
        if (cached != null) return cached;
        double s = runScale(floor);
        long[] scaled = { (long) (b[0] * s), (long) (b[1] * s), (long) (b[2] * s), (long) (b[3] * s) };
        SCALED_BANDS.put(key, scaled);
        return scaled;
    }

    private static double runScale(String floor) {
        if (floor == null || floor.length() < 2) return 1.0;
        if (DungeonState.ENTRANCE.equals(floor)) return 0.2;
        double base = switch (floor.charAt(1)) {
            case '1', '2', '3' -> 0.35;
            case '4', '5'      -> 0.50;
            case '6'           -> 0.80;
            default            -> 1.00;
        };
        return floor.charAt(0) == 'M' ? base * 1.15 : base;
    }

    private static final Map<Long, String> FMT_CACHE = new HashMap<>();

    public static String fmt(long ms) {
        if (ms <= 0) return "-";
        String hit = FMT_CACHE.get(ms);
        if (hit != null) return hit;
        String out = fmtTime(ms);
        if (FMT_CACHE.size() >= 512) FMT_CACHE.clear();
        FMT_CACHE.put(ms, out);
        return out;
    }

    public static String secondStr(long realMs, long tickMs) {
        if (DataStore.settings.splitsTickType == 1) return fmtDiff(realMs - tickMs);
        return fmtTime(tickMs);
    }

    public static String fmtDiff(long ms) {
        return String.format(Locale.US, "%+.2f", ms / 1000.0);
    }

    public static String fmtTime(long ms) {
        long cs = (ms + 5) / 10;
        long min = cs / 6000;
        long sec = (cs / 100) % 60;
        long rem = cs % 100;
        if (min == 0) return sec + "." + (rem < 10 ? "0" : "") + rem;
        return min + ":" + (sec < 10 ? "0" : "") + sec + "." + (rem < 10 ? "0" : "") + rem;
    }

    public static String ago(long ts) {
        if (ts <= 0) return "never";
        long s = (System.currentTimeMillis() - ts) / 1000L;
        if (s < 3600) return Math.max(1, s / 60) + "m ago";
        if (s < 86400) return s / 3600 + "h ago";
        return s / 86400 + "d ago";
    }

    public static String fmtLong(long secs) {
        if (secs <= 0) return "0m";
        long h = secs / 3600, m = (secs % 3600) / 60;
        return h > 0 ? h + "h " + m + "m" : m + "m";
    }

    public static final String[] FLOORS = {
        "F1", "F2", "F3", "F4", "F5", "F6", "F7",
        "M1", "M2", "M3", "M4", "M5", "M6", "M7", DungeonState.ENTRANCE
    };
}
