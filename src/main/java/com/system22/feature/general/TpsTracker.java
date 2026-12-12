package com.system22.feature.general;

import net.minecraft.util.Util;

public class TpsTracker {

    private static final int    CAP        = 120;
    private static final long[] TIMESTAMPS = new long[CAP];
    private static volatile int head       = 0;
    private static volatile int count      = 0;

    public static void onServerTick() {
        int h = head;
        TIMESTAMPS[h % CAP] = Util.getMillis();
        head  = h + 1;
        if (count < CAP) count++;
    }

    public static void reset() {
        count = 0;
        head = 0;
    }

    public static boolean none() {
        return count == 0;
    }

    public static double getCurrentTps() {
        return tpsAt(Util.getMillis());
    }

    public static double tpsAt(long now) {
        return tpsForWindow(1_000, now);
    }

    public static double getAvgTps() {
        return tpsForWindow(5_000, Util.getMillis());
    }

    private static double tpsForWindow(long windowMs, long now) {
        int h = head, n = count;
        if (n == 0) return 20.0;

        long cutoff = now - windowMs;
        int inWindow = 0;
        long oldest = 0, newest = 0;
        boolean gap = false;
        for (int i = 0; i < n; i++) {
            long t = TIMESTAMPS[(h - 1 - i + CAP * 2) % CAP];
            if (t > now) continue;
            if (t < cutoff) { gap = true; break; }
            if (inWindow++ == 0) newest = t;
            oldest = t;
        }
        if (inWindow < 2 || gap && oldest - cutoff > 150) return Math.min(20.0, inWindow * 1000.0 / windowMs);
        long span = Math.max(newest, now - 50) - oldest;
        if (span <= 0) return 20.0;
        return Math.min(20.0, (inWindow - 1) * 1000.0 / span);
    }
}
