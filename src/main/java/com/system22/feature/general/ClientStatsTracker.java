package com.system22.feature.general;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;

/**
 * Samples FPS once per second and maintains a 5-second rolling average.
 * Ping is delegated to {@link PingTracker}, which uses the
 * {@code ServerboundPingRequestPacket} / {@code ClientboundPongResponsePacket}
 * pair to measure real RTT (Hypixel reports a bogus 1ms via player-info).
 */
public class ClientStatsTracker {

    private static final int SAMPLES = 5;

    private static final int[] fpsSamples  = new int[SAMPLES];
    private static int fpsHead  = 0, fpsCount  = 0;

    private static long lastSampleMs = 0;

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            long now = System.currentTimeMillis();
            if (now - lastSampleMs < 1_000) return;
            lastSampleMs = now;

            fpsSamples[fpsHead % SAMPLES] = mc.getFps();
            fpsHead++;
            if (fpsCount < SAMPLES) fpsCount++;
        });
    }

    // ── FPS ──────────────────────────────────────────────────────────────────

    public static int getCurrentFps() {
        return Minecraft.getInstance().getFps();
    }

    public static int getAvgFps() {
        if (fpsCount == 0) return getCurrentFps();
        int sum = 0;
        for (int i = 0; i < fpsCount; i++)
            sum += fpsSamples[(fpsHead - 1 - i + SAMPLES * 2) % SAMPLES];
        return sum / fpsCount;
    }

    // ── Ping (delegates to PingTracker) ──────────────────────────────────────

    public static int getCurrentPing() { return PingTracker.getCurrentPing(); }
    public static int getAvgPing()     { return PingTracker.getAvgPing();     }
}
