package com.system22.feature.general;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.network.protocol.ping.ServerboundPingRequestPacket;
import net.minecraft.util.Util;

/**
 * Measures real round-trip ping by sending a {@code ServerboundPingRequestPacket}
 * once per second and recording the elapsed time when the matching
 * {@code ClientboundPongResponsePacket} returns.
 *
 * <p>Hypixel always reports {@code 1ms} via the player-info tab latency, so we
 * can't use that — this packet pair (inspired by Odin's PerformanceHUD) gives
 * an accurate value.</p>
 */
public final class PingTracker {

    private static final int    SAMPLES = 20;
    private static final int[]  samples = new int[SAMPLES];
    private static int          head    = 0;
    private static int          count   = 0;
    private static volatile int currentPing = 0;

    private static long lastSendMs = 0;

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.getConnection() == null || mc.player == null) return;
            long now = Util.getMillis();
            if (now - lastSendMs < 1_000) return;
            lastSendMs = now;
            mc.getConnection().send(new ServerboundPingRequestPacket(now));
        });
    }

    /** Called from {@code ServerTickMixin} when a {@code ClientboundPongResponsePacket} arrives. */
    public static void onPong(long sentTime) {
        long delta = Util.getMillis() - sentTime;
        if (delta < 0 || delta > 60_000) return; // stale or from before this session
        int rtt = (int) delta;
        currentPing = rtt;
        samples[head % SAMPLES] = rtt;
        head++;
        if (count < SAMPLES) count++;
    }

    public static int getCurrentPing() {
        return currentPing;
    }

    public static int getAvgPing() {
        if (count == 0) return currentPing;
        int sum = 0;
        for (int i = 0; i < count; i++)
            sum += samples[(head - 1 - i + SAMPLES * 2) % SAMPLES];
        return sum / count;
    }
}
