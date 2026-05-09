package com.system22.feature.general;

/**
 * Tracks server TPS by recording the wall-clock timestamp of every
 * {@code ClientboundPingPacket} — Hypixel sends exactly one per server tick.
 *
 * <p>Call {@link #onServerTick()} from {@code ServerTickMixin} each time a
 * ping packet arrives.  Then call {@link #getCurrentTps()} / {@link #getAvgTps()}
 * from anywhere on the main thread (or with the lock — the buffer is written
 * from Netty's IO thread but reads are lock-free for display purposes).</p>
 */
public class TpsTracker {

    // 120 slots ≈ 6 s at 20 TPS — more than enough for a 5-second window
    private static final int    CAP        = 120;
    private static final long[] TIMESTAMPS = new long[CAP];
    private static volatile int head       = 0;   // next write index (mod CAP)
    private static volatile int count      = 0;   // how many valid entries (≤ CAP)

    /** Called from ServerTickMixin on every ClientboundPingPacket. */
    public static void onServerTick() {
        int h = head;
        TIMESTAMPS[h % CAP] = System.currentTimeMillis();
        head  = h + 1;
        if (count < CAP) count++;
    }

    /** TPS over the last 1 000 ms, capped at 20.0. */
    public static double getCurrentTps() {
        return tpsForWindow(1_000);
    }

    /** Average TPS over the last 5 000 ms, capped at 20.0. */
    public static double getAvgTps() {
        return tpsForWindow(5_000);
    }

    /** Count of pings in [now-windowMs, now] divided by (windowMs / 1000). */
    private static double tpsForWindow(long windowMs) {
        int h = head, n = count;
        if (n == 0) return 20.0;

        long cutoff = System.currentTimeMillis() - windowMs;
        int inWindow = 0;
        for (int i = 0; i < n; i++) {
            if (TIMESTAMPS[(h - 1 - i + CAP * 2) % CAP] >= cutoff) inWindow++;
            else break; // entries are stored newest-first when walking backwards
        }
        return Math.min(20.0, inWindow * 1000.0 / windowMs);
    }
}
