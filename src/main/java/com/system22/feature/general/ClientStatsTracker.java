package com.system22.feature.general;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;

/**
 * Samples FPS and ping once per second and maintains a 5-second rolling
 * average of each.  Call {@link #register()} once during mod init.
 */
public class ClientStatsTracker {

    private static final int SAMPLES = 5;

    private static final int[] fpsSamples  = new int[SAMPLES];
    private static int fpsHead  = 0, fpsCount  = 0;

    private static final int[] pingSamples = new int[SAMPLES];
    private static int pingHead = 0, pingCount = 0;

    private static long lastSampleMs = 0;

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            long now = System.currentTimeMillis();
            if (now - lastSampleMs < 1_000) return;
            lastSampleMs = now;

            // FPS
            fpsSamples[fpsHead % SAMPLES] = mc.getFps();
            fpsHead++;
            if (fpsCount < SAMPLES) fpsCount++;

            // Ping
            int ping = rawPing(mc);
            if (ping >= 0) {
                pingSamples[pingHead % SAMPLES] = ping;
                pingHead++;
                if (pingCount < SAMPLES) pingCount++;
            }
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

    // ── Ping ─────────────────────────────────────────────────────────────────

    public static int getCurrentPing() {
        return rawPing(Minecraft.getInstance());
    }

    public static int getAvgPing() {
        if (pingCount == 0) return getCurrentPing();
        int sum = 0;
        for (int i = 0; i < pingCount; i++)
            sum += pingSamples[(pingHead - 1 - i + SAMPLES * 2) % SAMPLES];
        return sum / pingCount;
    }

    // ─────────────────────────────────────────────────────────────────────────

    private static int rawPing(Minecraft mc) {
        if (mc.getConnection() == null || mc.player == null) return -1;
        PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
        return info == null ? -1 : info.getLatency();
    }
}
