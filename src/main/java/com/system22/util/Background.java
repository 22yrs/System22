package com.system22.util;

import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public final class Background {

    public static final ScheduledExecutorService SCHEDULER =
        new ScheduledThreadPoolExecutor(2, r -> {
            Thread t = new Thread(r, "System22-Background");
            t.setDaemon(true);
            return t;
        }) {
            @Override
            protected void afterExecute(Runnable r, Throwable t) {
                try {
                    report("E950", "Background Task", r, t);
                } catch (Throwable ignored) {
                }
            }
        };

    public static final ExecutorService IO =
        new ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS, new LinkedBlockingQueue<>(), r -> {
            Thread t = new Thread(r, "System22-IO");
            t.setDaemon(true);
            return t;
        }) {
            @Override
            protected void afterExecute(Runnable r, Throwable t) {
                try {
                    report("E951", "Background Save", r, t);
                } catch (Throwable ignored) {
                }
            }
        };

    static {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            IO.shutdown();
            try { IO.awaitTermination(5, TimeUnit.SECONDS); } catch (InterruptedException ignored) {}
        }, "System22-IO-flush"));
    }

    private Background() {}

    private static void report(String code, String feature, Runnable r, Throwable t) {
        if (t == null && r instanceof Future<?> f && f.isDone()) {
            try { f.get(); }
            catch (ExecutionException e) { t = e.getCause(); }
            catch (CancellationException | InterruptedException ignored) {}
        }
        if (t != null) ErrorReport.send(code, feature, t);
    }
}
