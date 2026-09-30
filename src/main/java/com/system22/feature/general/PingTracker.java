package com.system22.feature.general;

import com.system22.util.ErrorReport;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.ping.ServerboundPingRequestPacket;
import net.minecraft.util.Util;

public final class PingTracker {

    private static final int    SAMPLES = 20;
    private static final int[]  samples = new int[SAMPLES];
    private static int          head    = 0;
    private static int          count   = 0;
    private static volatile int currentPing = -1;

    public static final long BURST_MS = 1_200L;
    private static final long SEND_INTERVAL_MS = 200L;

    private static volatile long burstUntilMs = 0;
    private static long lastSendMs = 0;

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E734", "Ping Tracker", mc -> {
            if (mc.getConnection() == null || mc.player == null) return;
            long now = Util.getMillis();
            if (now >= burstUntilMs) return;
            if (now - lastSendMs < SEND_INTERVAL_MS) return;
            lastSendMs = now;
            mc.getConnection().send(new ServerboundPingRequestPacket(now));
        }));
    }

    public static void request() {
        long now = Util.getMillis();
        if (now >= burstUntilMs) {
            head = 0;
            count = 0;
            currentPing = -1;
            lastSendMs = 0;
        }
        burstUntilMs = now + BURST_MS;
    }

    public static void onPong(long sentTime) {
        long delta = Util.getMillis() - sentTime;
        if (delta < 0 || delta > 60_000) return;
        int rtt = (int) delta;
        Minecraft.getInstance().execute(() -> record(rtt));
    }

    private static void record(int rtt) {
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
