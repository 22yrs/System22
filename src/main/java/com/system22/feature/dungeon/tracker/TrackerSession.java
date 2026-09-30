package com.system22.feature.dungeon.tracker;

import com.google.gson.annotations.SerializedName;
import com.system22.data.TrackerStore;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class TrackerSession {

    public long startedAt = System.currentTimeMillis();
    @SerializedName("endedAt")
    public long lastRunAt = startedAt;

    public int  runs;
    public long totalRunSecs;
    public int  sPlus;
    public int  scored;
    public Map<String, Floor> floors = new LinkedHashMap<>();

    public String floor;
    public List<String> teammates;
    public Map<String, Long> xp;
    public Map<String, long[]> splits;

    private transient List<String> sorted;
    private transient String label;
    private transient int sortedRuns = -1;

    public static class Floor {
        public int  runs;
        public long totalRunSecs;
        public int  sPlus;
        public int  scored;
        public Map<String, Long>    xp        = new LinkedHashMap<>();
        public Map<String, long[]>  splits    = new LinkedHashMap<>();
        public Map<String, Integer> teammates = new LinkedHashMap<>();
        public Map<String, long[]>  mateRuns  = new LinkedHashMap<>();
    }

    public void endRun(long secs, int score, String runFloor,
                       Map<String, String> party, Map<String, Long> splitTimes) {
        if (secs <= 0 || runFloor == null) return;
        Floor f = floors.computeIfAbsent(runFloor, k -> new Floor());
        runs++;
        f.runs++;
        totalRunSecs += secs;
        f.totalRunSecs += secs;
        lastRunAt = System.currentTimeMillis();
        credit(f, score);
        Long runMs = splitTimes == null ? null : splitTimes.get(TrackerSplits.RUN);
        if (party != null) {
            for (String name : party.keySet()) {
                f.teammates.merge(name, 1, Integer::sum);
                if (runMs == null || runMs <= 0) continue;
                long[] a = f.mateRuns.computeIfAbsent(name, k -> new long[3]);
                a[0]++;
                a[1] += runMs;
                if (a[2] == 0 || runMs < a[2]) a[2] = runMs;
            }
        }
        if (splitTimes != null) {
            for (Map.Entry<String, Long> e : splitTimes.entrySet()) {
                Long v = e.getValue();
                if (v == null || v <= 0) continue;
                long[] a = f.splits.computeIfAbsent(e.getKey(), k -> new long[4]);
                a[0]++;
                a[1] += v;
                if (a[2] == 0 || v < a[2]) a[2] = v;
                if (v > a[3]) a[3] = v;
            }
        }
    }

    public void applyScore(String runFloor, int score) {
        credit(floors.get(runFloor), score);
    }

    private void credit(Floor f, int score) {
        if (score <= 0) return;
        scored++;
        if (f != null) f.scored++;
        if (score < 300) return;
        sPlus++;
        if (f != null) f.sPlus++;
    }

    public void addXp(String runFloor, String clazz, long amount) {
        Floor f = floors.get(runFloor);
        if (f == null || clazz == null || amount <= 0) return;
        f.xp.merge(clazz, amount, Long::sum);
    }

    public long elapsedSecs() { return (System.currentTimeMillis() - startedAt) / 1000L; }
    public double sPlusRate() { return scored == 0 ? 0 : (double) sPlus / scored; }

    public List<String> sortedFloors() {
        if (sorted == null || sortedRuns != runs) {
            List<String> l = new ArrayList<>(floors.keySet());
            l.sort(Comparator.comparingInt((String k) -> floors.get(k).runs).reversed());
            sorted     = l;
            label      = l.isEmpty() ? "-" : String.join(" ", l);
            sortedRuns = runs;
        }
        return sorted;
    }

    public String floorsLabel() {
        sortedFloors();
        return label;
    }

    public void upgradeLegacy() {
        if (floors == null) floors = new LinkedHashMap<>();
        if (floor == null || !floors.isEmpty()) return;
        Floor f = new Floor();
        f.runs         = runs;
        f.totalRunSecs = totalRunSecs;
        f.sPlus        = sPlus;
        f.scored       = scored;
        if (xp != null)     f.xp     = xp;
        if (splits != null) f.splits = splits;
        if (teammates != null) {
            for (String t : teammates) f.teammates.put(t, 0);
        }
        floors.put(floor, f);
    }

    public String save() {
        if (runs == 0) return null;
        String filename = startedAt + ".json";
        TrackerStore.saveSessionFileAsync(this, filename);
        return filename;
    }

    public void saveAsync() {
        if (runs == 0) return;
        TrackerStore.saveSessionFileAsync(this, startedAt + ".json");
    }
}
