package com.system22.util;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public final class Background {

    public static final ScheduledExecutorService SCHEDULER =
        Executors.newScheduledThreadPool(2, r -> {
            Thread t = new Thread(r, "System22-Background");
            t.setDaemon(true);
            return t;
        });

    public static final ExecutorService IO =
        Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "System22-IO");
            t.setDaemon(true);
            return t;
        });

    static {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            IO.shutdown();
            try { IO.awaitTermination(5, TimeUnit.SECONDS); } catch (InterruptedException ignored) {}
        }, "System22-IO-flush"));
    }

    private Background() {}
}
