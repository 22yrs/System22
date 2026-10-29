package com.system22.data;

import com.system22.feature.dungeon.tracker.TrackerSplits;
import com.system22.util.ErrorReport;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

public class TrackerPlayer {

    public static final int RING = 8;

    public String name;
    public String display;
    public String clazz;
    public String note;
    public int    runs;
    public int    deaths;
    public int    pre4Hit;
    public int    pre4Total;
    public long   lastRun;
    public boolean runBestChecked;

    public Map<String, Map<String, Agg>> splits = new LinkedHashMap<>();
    public Map<String, Integer> runsByFloor = new LinkedHashMap<>();

    public TrackerPlayer() {}

    public TrackerPlayer(String name) {
        this.name = name;
        this.runBestChecked = true;
    }

    public String shown() {
        return display != null && !display.isBlank() ? display : name;
    }

    public static final class Agg {
        public int    n;
        public long   sum;
        public long   min;
        public int    head;
        public long[] ring = new long[RING];

        public int    tn;
        public long   tsum;
        public long   tmin;
        public int    thead;
        public long[] tring = new long[RING];

        public void add(long ms) { add(ms, 0); }

        public void add(long ms, long tickMs) {
            if (ms > 0) {
                n++;
                sum += ms;
                if (min == 0 || ms < min) min = ms;
                ring[Math.floorMod(head, RING)] = ms;
                head++;
            }
            if (tickMs > 0) {
                tn++;
                tsum += tickMs;
                if (tmin == 0 || tickMs < tmin) tmin = tickMs;
                tring[Math.floorMod(thead, RING)] = tickMs;
                thead++;
            }
        }

        private transient long medianCache;
        private transient int  medianHead = -1;
        private transient long tickMedianCache;
        private transient int  tickMedianHead = -1;

        private static long median(long[] ring, long sum, int count) {
            int c = 0;
            long[] tmp = new long[RING];
            for (long v : ring) if (v > 0) tmp[c++] = v;
            if (c == 0) return sum / count;
            long[] t = Arrays.copyOf(tmp, c);
            Arrays.sort(t);
            return t[t.length / 2];
        }

        public long median() {
            if (n <= 0) return 0;
            if (medianHead != head) {
                medianHead  = head;
                medianCache = median(ring, sum, n);
            }
            return medianCache;
        }

        public long pb() { return min; }

        public long tickMedian() {
            if (tn <= 0) return 0;
            if (tickMedianHead != thead) {
                tickMedianHead  = thead;
                tickMedianCache = median(tring, tsum, tn);
            }
            return tickMedianCache;
        }

        public long tickPb() { return tmin; }

        Agg absorb(Agg o) {
            n += o.n;
            sum += o.sum;
            if (o.min > 0 && (min == 0 || o.min < min)) min = o.min;
            tn += o.tn;
            tsum += o.tsum;
            if (o.tmin > 0 && (tmin == 0 || o.tmin < tmin)) tmin = o.tmin;
            for (long v : o.ring)  if (v > 0) ring[Math.floorMod(head++, RING)] = v;
            for (long v : o.tring) if (v > 0) tring[Math.floorMod(thead++, RING)] = v;
            return this;
        }

    }

    public void addSplit(String floor, String split, long ms, long tickMs) {
        if (floor == null || split == null || (ms <= 0 && tickMs <= 0)) return;
        splits.computeIfAbsent(floor, k -> new LinkedHashMap<>())
              .computeIfAbsent(split, k -> new Agg())
              .add(ms, tickMs);
    }

    public Agg agg(String floor, String split) {
        Map<String, Agg> f = splits.get(floor);
        return f == null ? null : f.get(split);
    }

    public int runsOn(String floor) {
        Integer v = runsByFloor.get(floor);
        return v == null ? 0 : v;
    }

    public void countRun(String floor) {
        runs++;
        lastRun = System.currentTimeMillis();
        if (floor != null) runsByFloor.merge(floor, 1, Integer::sum);
    }

    public void normalize() {
        if (splits      == null) splits      = new LinkedHashMap<>();
        if (runsByFloor == null) runsByFloor = new LinkedHashMap<>();
        for (Map<String, Agg> f : splits.values()) {
            for (Agg a : f.values()) {
                if (a.ring  == null || a.ring.length  != RING) a.ring  = new long[RING];
                if (a.tring == null || a.tring.length != RING) a.tring = new long[RING];
            }
            Agg run = runBestChecked ? null : f.get("Run");
            if (run != null && run.min > 0 && run.min % 1000 == 0) {
                run.min = 0;
                for (long v : run.ring) if (v > 0 && v % 1000 != 0 && (run.min == 0 || v < run.min)) run.min = v;
            }
        }
        runBestChecked = true;
        ErrorReport.run("E112", "Tracker Boss Rows", this::renameBossRows);
    }

    private void renameBossRows() {
        for (Map.Entry<String, Map<String, Agg>> e : splits.entrySet()) {
            String boss = TrackerSplits.bossRow(e.getKey());
            Agg old = boss == null || e.getValue() == null ? null : e.getValue().remove(TrackerSplits.BOSS);
            if (old != null) e.getValue().merge(boss, old, Agg::absorb);
        }
    }
}
