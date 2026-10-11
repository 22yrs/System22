package com.system22.feature.general;

public class TpsTracker {

    private static final int    CAP        = 120;
    private static final long[] TIMESTAMPS = new long[CAP];
    private static volatile int head       = 0;
    private static volatile int count      = 0;

    public static void onServerTick() {
        int h = head;
        TIMESTAMPS[h % CAP] = System.currentTimeMillis();
        head  = h + 1;
        if (count < CAP) count++;
    }

    public static boolean none() {
        return count == 0;
    }

    public static double getCurrentTps() {
        return tpsForWindow(1_000);
    }

    public static double getAvgTps() {
        return tpsForWindow(5_000);
    }

    private static double tpsForWindow(long windowMs) {
        int h = head, n = count;
        if (n == 0) return 20.0;

        long cutoff = System.currentTimeMillis() - windowMs;
        int inWindow = 0;
        for (int i = 0; i < n; i++) {
            if (TIMESTAMPS[(h - 1 - i + CAP * 2) % CAP] >= cutoff) inWindow++;
            else break;
        }
        return Math.min(20.0, inWindow * 1000.0 / windowMs);
    }
}
