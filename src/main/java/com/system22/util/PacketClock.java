package com.system22.util;

public final class PacketClock {

    private PacketClock() {}

    private static final long BASE = System.nanoTime();
    private static long arrival = -1;
    private static volatile int serverTicks = 0;
    private static int arrivalTicks = -1;

    private static volatile java.util.function.LongSupplier source;

    public static long nanos() {
        java.util.function.LongSupplier s = source;
        return (s == null ? System.nanoTime() : s.getAsLong()) - BASE;
    }

    public static long nowMs() { return nanos() / 1_000_000L; }

    public static long ms() { return arrival >= 0 ? arrival / 1_000_000L : nowMs(); }

    public static void serverTick() { serverTicks++; }

    public static int ticksNow() { return serverTicks; }

    public static int ticks() { return arrivalTicks >= 0 ? arrivalTicks : serverTicks; }

    public static void begin(long nanos, int ticks) { arrival = nanos; arrivalTicks = ticks; }

    public static void end() { arrival = -1; arrivalTicks = -1; }
}
