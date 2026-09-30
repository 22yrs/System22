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

    private static final String[] SEVENS =
        { BLOOD_RUSH, CAMP, SCORE_300, STORM_KILL, SS, TERMS, RUN };
    private static final String[] SIXES  =
        { BLOOD_CLEAR, SCORE_300, TERRACOTTAS, GIANTS, SADAN, RUN };
    private static final String[] LOWER  =
        { BLOOD_CLEAR, SCORE_300, PORTAL, BOSS, RUN };
    private static final String[] ENTRANCE =
        { BLOOD_CLEAR, SCORE_300, RUN };

    public static String[] splitsFor(String floor) {
        if (floor == null || floor.length() < 2) return SEVENS;
        if (DungeonState.ENTRANCE.equals(floor)) return ENTRANCE;
        char n = floor.charAt(1);
        if (n == '7') return SEVENS;
        if (n == '6') return SIXES;
        return LOWER;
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
        Map.entry(BLOOD_RUSH,   8_000L),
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
        Long v = split == null ? null : MIN_MS.get(split);
        return v == null ? 0L : v;
    }

    public static boolean plausible(String split, long ms) {
        return ms > 0 && ms >= minMs(split);
    }

    public static final int MAX_SPLITS = SEVENS.length;

    private static final Map<String, long[]> BANDS = Map.ofEntries(
        Map.entry(SS,          new long[]{ 13_000,  14_000,  12_000,  13_000 }),
        Map.entry(BLOOD_RUSH,  new long[]{ 25_000,  32_000,  20_000,  25_000 }),
        Map.entry(CAMP,        new long[]{ 66_000,  70_000,  61_000,  65_000 }),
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
        long[] b = BANDS.get(split);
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
