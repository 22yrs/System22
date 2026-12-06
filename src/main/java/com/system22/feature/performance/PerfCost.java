package com.system22.feature.performance;

import com.system22.util.ErrorReport;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

public final class PerfCost {

    public static final int TICK = 0, FRAME = 1, OTHER = 2;
    private static final String[] UNIT = {"ms/tick", "ms/frame", "ms/s"};
    private static final int TOP = 5;

    private static final ConcurrentHashMap<String, Hook> HOOKS = new ConcurrentHashMap<>();

    private record Hook(String name, int kind, LongAdder ns) {}
    private record Cost(String name, int kind, double perSecond, double perUnit) {}

    private PerfCost() {}

    public static void add(String code, String feature, int kind, long start) {
        long d = System.nanoTime() - start;
        try {
            Hook h = HOOKS.get(code);
            if (h == null) {
                Hook fresh = new Hook(code + " " + feature, kind, new LongAdder());
                h = HOOKS.putIfAbsent(code, fresh);
                if (h == null) h = fresh;
            }
            h.ns.add(d);
        } catch (Throwable t) {
            ErrorReport.logOnce("E2004", "Per-Feature Cost Readout", String.valueOf(t));
        }
    }

    static String[] publish(long windowNs, int frames, int ticks, StringBuilder csvCell) {
        double secs = windowNs / 1e9;
        List<Cost> all = new ArrayList<>();
        for (Hook h : HOOKS.values()) {
            long ns = h.ns.sumThenReset();
            if (ns == 0) continue;
            double perSecond = ns / 1e6 / secs;
            int per = h.kind == TICK ? ticks : h.kind == FRAME ? frames : 0;
            all.add(new Cost(h.name, h.kind, perSecond, per > 0 ? ns / 1e6 / per : perSecond));
        }
        all.sort((a, b) -> Double.compare(b.perSecond, a.perSecond));
        double total = 0;
        for (Cost c : all) total += c.perSecond;
        int shown = Math.min(TOP, all.size());
        String[] out = new String[shown + 1];
        out[0] = String.format(Locale.US, "System22 hooks %.2f ms/s (%d active)", total, all.size());
        for (int i = 0; i < shown; i++) {
            Cost c = all.get(i);
            out[i + 1] = String.format(Locale.US, "  %s %.3f %s", c.name, c.perUnit, UNIT[c.kind]);
        }
        if (csvCell != null) {
            csvCell.append(String.format(Locale.US, "%.3f,\"", total));
            for (int i = 0; i < all.size(); i++) {
                Cost c = all.get(i);
                if (i > 0) csvCell.append(';');
                csvCell.append(c.name.replace("\"", "'").replace(';', ' ').replace(',', ' ')).append(String.format(Locale.US, "=%.3f", c.perSecond));
            }
            csvCell.append('"');
        }
        return out;
    }

    static void clear() {
        HOOKS.clear();
    }
}
