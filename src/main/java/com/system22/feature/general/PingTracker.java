package com.system22.feature.general;

import com.system22.util.ErrorReport;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.ping.ServerboundPingRequestPacket;
import net.minecraft.util.Util;

public final class PingTracker {

    private static final int    SAMPLES = 20;
    private static final int[]  samples = new int[SAMPLES];
    private static final long[] times   = new long[SAMPLES];
    private static int          head    = 0;
    private static int          count   = 0;
    private static volatile int currentPing = -1;

    public static final long BURST_MS = 1_200L;
    private static final long SEND_INTERVAL_MS = 250L;
    private static final long SINGLE_MS = 2_000L;

    private static volatile long burstUntilMs = 0;
    private static long lastSendMs = 0, lastPongMs = 0, lateMs = 0, stallFrom = 0, waitFrom = 0;
    private static int low = -1;

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E734", "Ping Tracker", mc -> {
            if (mc.getConnection() == null || mc.player == null) return;
            long now = Util.getMillis();
            if (now >= burstUntilMs) return;
            if (now - lastPongMs < SEND_INTERVAL_MS || now - lastSendMs < SEND_INTERVAL_MS) return;
            lastSendMs = now;
            mc.getConnection().send(new ServerboundPingRequestPacket(now));
        }));
    }

    public static void ping() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() == null || mc.player == null) return;
        long now = Util.getMillis();
        if (now < burstUntilMs || now - lastSendMs < SINGLE_MS || now - lastPongMs < SINGLE_MS) return;
        if (waitFrom <= lastPongMs) {
            if (now - lastPongMs > SINGLE_MS + 1000) {
                low = -1;
                lastPongMs = 0;
            }
            waitFrom = now;
        }
        lastSendMs = now;
        mc.getConnection().send(new ServerboundPingRequestPacket(now));
    }

    public static void request() {
        long now = Util.getMillis();
        if (now >= burstUntilMs) {
            head = 0;
            count = 0;
            currentPing = -1;
            lastSendMs = 0;
            low = -1;
            if (now - lastPongMs >= SEND_INTERVAL_MS) lastPongMs = 0;
        }
        burstUntilMs = now + BURST_MS;
    }

    public static void onPong(long sentTime) {
        long at = Util.getMillis();
        long delta = at - sentTime;
        if (delta < 0 || delta > 60_000) return;
        int rtt = (int) delta;
        Minecraft.getInstance().execute(() -> record(rtt, at));
    }

    private static void record(int rtt, long at) {
        if (low >= 0 && rtt > low + 250) {
            if (at - lateMs >= 250) stallFrom = lastPongMs;
            lateMs = at;
        }
        lastPongMs = at;
        currentPing = rtt;
        samples[head % SAMPLES] = rtt;
        times[head % SAMPLES] = at;
        head++;
        if (count < SAMPLES) count++;
    }

    public static int getCurrentPing() {
        return currentPing;
    }

    public static int getLowPing() {
        long now = Util.getMillis();
        int min = -1;
        for (int i = 0; i < count; i++) {
            int k = (head - 1 - i + SAMPLES * 2) % SAMPLES;
            if (now - times[k] > 1000) break;
            if (min < 0 || samples[k] < min) min = samples[k];
        }
        if (min >= 0) low = min;
        return min;
    }

    private static long quietFrom(long now) {
        long first = 0, last = 0;
        int k = 0;
        for (int i = 0; i < count; i++) {
            long t = times[(head - 1 - i + SAMPLES * 2) % SAMPLES];
            if (now - t > 1000) break;
            if (k++ == 0) last = t;
            first = t;
        }
        long limit = 500 + Math.max(low, 0);
        if (k >= 2) limit = Math.min(limit, Math.max(200, 4 * (last - first) / (k - 1)));
        long from = lastPongMs;
        long prev = times[(head - 2 + SAMPLES * 2) % SAMPLES];
        boolean stream = count >= 2 && prev >= burstUntilMs && lastPongMs - prev < 1000;
        if (now >= burstUntilMs && !stream) {
            if (waitFrom <= lastPongMs) return -1;
            from = waitFrom;
        }
        return lastPongMs > 0 && now - from > limit ? from : -1;
    }

    public static long heldSince() {
        long now = Util.getMillis();
        getLowPing();
        if (now - lateMs < 250) return stallFrom;
        if (quietFrom(now) >= 0) return lastPongMs;
        return -1;
    }

    public static int shownPing() {
        long now = Util.getMillis();
        int p = getLowPing();
        long q = quietFrom(now);
        return q >= 0 ? (int) (now - q) + Math.max(low, 0) : p;
    }

    public static int getAvgPing() {
        if (count == 0) return currentPing;
        int sum = 0;
        for (int i = 0; i < count; i++)
            sum += samples[(head - 1 - i + SAMPLES * 2) % SAMPLES];
        return sum / count;
    }
}
