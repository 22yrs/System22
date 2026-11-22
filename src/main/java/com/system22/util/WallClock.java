package com.system22.util;

import java.util.function.LongSupplier;

public final class WallClock {
    private WallClock() {}

    private static volatile LongSupplier source;

    public static long ms() {
        LongSupplier s = source;
        return s == null ? System.currentTimeMillis() : s.getAsLong();
    }
}
