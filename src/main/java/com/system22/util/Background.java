package com.system22.util;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;

public final class Background {

    public static final ScheduledExecutorService SCHEDULER =
        Executors.newScheduledThreadPool(2, r -> {
            Thread t = new Thread(r, "System22-Background");
            t.setDaemon(true);
            return t;
        });

    private Background() {}
}
