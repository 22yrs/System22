package com.system22.util;

public final class PacketClock {

    private PacketClock() {}

    private static final long BASE = System.nanoTime();
    private static long arrival = -1;
    private static volatile int serverTicks = 0;
    private static int arrivalTicks = -1;

    public static long nanos() { return System.nanoTime() - BASE; }

    public static long nowMs() { return nanos() / 1_000_000L; }

    public static long ms() { return arrival >= 0 ? arrival / 1_000_000L : nowMs(); }

    // netty thread, once per non-inventory ping
    public static void serverTick() { serverTicks++; }

    public static int ticksNow() { return serverTicks; }

    // server ticks counted when the packet being handled arrived, so a later ping can't slip in first
    public static int ticks() { return arrivalTicks >= 0 ? arrivalTicks : serverTicks; }

    public static void begin(long nanos, int ticks) { arrival = nanos; arrivalTicks = ticks; }

    public static void end() { arrival = -1; arrivalTicks = -1; }
}
