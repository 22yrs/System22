package com.system22.util;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class Warn {

    private static final Logger LOG = LoggerFactory.getLogger("System22");
    private static final Set<String> SEEN = ConcurrentHashMap.newKeySet();

    private Warn() {}

    public static void once(String site, Throwable t) {
        if (!SEEN.add(site)) return;
        LOG.warn("{} failed: {}", site, String.valueOf(t));
    }
}
