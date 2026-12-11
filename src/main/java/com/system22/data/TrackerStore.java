package com.system22.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import com.system22.util.Background;
import com.system22.util.ErrorReport;
import com.system22.util.Http;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

public final class TrackerStore {

    private TrackerStore() {}

    private static final Gson GSON = new GsonBuilder().create();

    private static final Path DIR          = FabricLoader.getInstance().getConfigDir()
                                               .resolve("System22").resolve("tracker");
    private static final Path PLAYERS_FILE = DIR.resolve("players.json");
    private static final Path FLOORS_FILE  = DIR.resolve("floors.json");
    private static final Path BEST_FILE    = DIR.resolve("best_runs.json");
    public  static final Path SESSIONS_DIR = DIR.resolve("sessions");

    private static final long FLUSH_DELAY_MS = 2000L;
    private static final long NAME_LOOKUP_GAP_MS = 300L;
    private static boolean namesQueued = false;

    public static final Map<String, TrackerPlayer> players = new LinkedHashMap<>();

    public static final Map<String, Map<String, FloorAgg>> floors = new LinkedHashMap<>();

    public static final class FloorAgg {
        public int    runs;
        public long   fastest;
        public long   slowest;
        public double avgSecs;
        public double avgScore;
        public int    scoreN;

        void add(long secs, int score) {
            if (secs <= 0) return;
            if (fastest == 0 || secs < fastest) fastest = secs;
            if (secs > slowest) slowest = secs;
            avgSecs = avgSecs * runs / (runs + 1.0) + secs / (runs + 1.0);
            runs++;
            addScore(score);
        }

        void addScore(int score) {
            if (score <= 0) return;
            avgScore = avgScore * scoreN / (scoreN + 1.0) + score / (scoreN + 1.0);
            scoreN++;
        }
    }

    public static final Map<String, BestRun> bestRuns = new LinkedHashMap<>();

    public static final class BestRun {
        public long     at;
        public int      score;
        public long     real;
        public long     tick;
        public String[] names;
        public long[]   reals;
        public long[]   ticks;
        public long     score300Real;
        public long     score300Tick;
        public Map<String, String> party = new LinkedHashMap<>();
    }

    public static int floorsVersion = 0;

    private static boolean dirtyPlayers = false;
    private static boolean dirtyFloors  = false;
    private static boolean dirtyBest    = false;
    private static ScheduledFuture<?> pending    = null;

    private record Loaded(Map<String, TrackerPlayer> players, Map<String, Map<String, FloorAgg>> floors,
                          Map<String, BestRun> best) {}

    public static void load() {
        apply(read());
        fillDisplayNames();
    }

    private static Loaded read() {
        try {
            Files.createDirectories(DIR);
            Files.createDirectories(SESSIONS_DIR);
        } catch (IOException e) {
            ErrorReport.send("E104", "Tracker Folder", e);
            return null;
        }

        Map<String, TrackerPlayer> loadedPlayers = null;
        String playersRaw = raw(PLAYERS_FILE);
        if (playersRaw != null) {
            try (Reader r = new StringReader(playersRaw)) {
                loadedPlayers = readEach(PLAYERS_FILE, r, TrackerPlayer.class);
                for (Map.Entry<String, TrackerPlayer> e : loadedPlayers.entrySet()) {
                    TrackerPlayer p = e.getValue();
                    if (p.name == null) p.name = e.getKey();
                    p.normalize();
                }
            } catch (Exception e) {
                DataStore.quarantine(PLAYERS_FILE, e);
            }
        }

        Map<String, Map<String, FloorAgg>> loadedFloors = null;
        String floorsRaw = raw(FLOORS_FILE);
        if (floorsRaw != null) {
            try (Reader r = new StringReader(floorsRaw)) {
                loadedFloors = readEach(FLOORS_FILE, r, new TypeToken<Map<String, FloorAgg>>(){}.getType());
            } catch (Exception e) {
                DataStore.quarantine(FLOORS_FILE, e);
            }
        }

        Map<String, BestRun> loadedBest = null;
        String bestRaw = raw(BEST_FILE);
        if (bestRaw != null) {
            try (Reader r = new StringReader(bestRaw)) {
                loadedBest = readEach(BEST_FILE, r, BestRun.class);
            } catch (Exception e) {
                DataStore.quarantine(BEST_FILE, e);
            }
        }

        return new Loaded(loadedPlayers, loadedFloors, loadedBest);
    }

    private static String raw(Path file) {
        try {
            return DataStore.readText(file);
        } catch (Exception e) {
            DataStore.quarantine(file, e);
            return null;
        }
    }

    private static <V> Map<String, V> readEach(Path file, Reader r, Type valueType) {
        Map<String, V> out = new LinkedHashMap<>();
        int bad = 0;
        RuntimeException first = null;
        var root = JsonParser.parseReader(r);
        if (!root.isJsonObject()) return out;
        for (var e : root.getAsJsonObject().entrySet()) {
            try {
                V v = GSON.fromJson(e.getValue(), valueType);
                if (v != null) out.put(e.getKey(), v);
            } catch (RuntimeException ex) {
                bad++;
                if (first == null) first = ex;
            }
        }
        if (bad > 0) DataStore.keepBadCopy(file, bad, first);
        return out;
    }

    private static void apply(Loaded loaded) {
        if (loaded == null) return;
        if (loaded.players() != null) {
            players.clear();
            players.putAll(loaded.players());
        }
        if (loaded.floors() != null) {
            floors.clear();
            floors.putAll(loaded.floors());
            floorsVersion++;
        }
        if (loaded.best() != null) {
            bestRuns.clear();
            for (Map.Entry<String, BestRun> e : loaded.best().entrySet()) {
                BestRun b = e.getValue();
                if (b == null || b.names == null || b.reals == null || b.ticks == null
                        || b.reals.length != b.names.length || b.ticks.length != b.names.length) continue;
                if (b.party == null) b.party = new LinkedHashMap<>();
                String k = e.getKey();
                bestRuns.put(k.indexOf('/') < 0 ? bestKey(k, b.party.size()) : k, b);
            }
        }
        evictStale();
    }

    private static void evictStale() {
        int days = DataStore.settings.trackerKeepDays;
        if (days <= 0) return;
        long cutoff = System.currentTimeMillis() - days * 86_400_000L;
        List<String> gone = new ArrayList<>();
        for (Map.Entry<String, TrackerPlayer> e : players.entrySet()) {
            TrackerPlayer p = e.getValue();
            if (p.lastRun > 0 && p.lastRun < cutoff && (p.note == null || p.note.isBlank())) {
                gone.add(e.getKey());
            }
        }
        for (String k : gone) players.remove(k);
        if (!gone.isEmpty()) markPlayersDirty();
    }

    private static void fillDisplayNames() {
        if (namesQueued) return;
        List<String> todo = new ArrayList<>();
        for (TrackerPlayer p : players.values()) {
            if (p.display == null && p.name != null && p.name.matches("\\w{1,16}")) todo.add(p.name);
        }
        if (todo.isEmpty()) return;
        namesQueued = true;
        Thread.ofVirtual().name("System22-Names").start(() -> {
            for (String n : todo) {
                String cased;
                try {
                    cased = Http.mojangCasedName(n);
                } catch (InterruptedException e) {
                    break;
                } catch (Exception e) {
                    continue;
                }
                String shown = cased != null && cased.equalsIgnoreCase(n) ? cased : n;
                Minecraft.getInstance().execute(() -> {
                    TrackerPlayer p = players.get(n);
                    if (p == null || p.display != null) return;
                    p.display = shown;
                    markPlayersDirty();
                });
                try { Thread.sleep(NAME_LOOKUP_GAP_MS); } catch (InterruptedException e) { break; }
            }
            Minecraft.getInstance().execute(() -> namesQueued = false);
        });
    }

    public static TrackerPlayer get(String name) {
        return name == null ? null : players.get(name.toLowerCase(Locale.ROOT));
    }

    public static void rename(String from, String to) {
        if (from == null || to == null || from.equalsIgnoreCase(to)) return;
        TrackerPlayer old = get(from), cur = get(to);
        if (old == null) return;
        if (cur == null) {
            players.remove(from.toLowerCase(Locale.ROOT));
            old.name = to.toLowerCase(Locale.ROOT);
            old.display = to;
            players.put(old.name, old);
        } else if (cur.note == null && old.note != null) {
            cur.note = old.note;
        } else {
            return;
        }
        markPlayersDirty();
    }

    public static TrackerPlayer getOrCreate(String name) {
        if (name == null || name.isBlank()) return null;
        return players.computeIfAbsent(name.toLowerCase(Locale.ROOT), TrackerPlayer::new);
    }

    public static List<TrackerPlayer> roster(String floor) {
        List<TrackerPlayer> out = new ArrayList<>(players.values());
        out.sort(Comparator.comparingInt((TrackerPlayer p) -> p.runsOn(floor))
                .thenComparingInt(p -> p.runs)
                .thenComparingLong(p -> p.lastRun)
                .reversed());
        return out;
    }

    public static void recordFloorRun(String floor, int partySize, long secs, int score) {
        if (floor == null || secs <= 0) return;
        String key = String.valueOf(Math.max(1, partySize));
        floors.computeIfAbsent(floor, k -> new LinkedHashMap<>())
              .computeIfAbsent(key, k -> new FloorAgg())
              .add(secs, score);
        markFloorsDirty();
    }

    public static void recordFloorScore(String floor, int partySize, int score) {
        if (floor == null || score <= 0) return;
        FloorAgg a = floorAgg(floor, Math.max(1, partySize));
        if (a == null) return;
        a.addScore(score);
        markFloorsDirty();
    }

    public static boolean offerBestRun(String floor, int partySize, long real, long tick, String[] names, long[] reals,
                                       long[] ticks, long score300Real, long score300Tick, Map<String, String> party, int score) {
        if (floor == null || real <= 0) return false;
        String key = bestKey(floor, partySize);
        BestRun cur = bestRuns.get(key);
        if (cur != null && cur.real <= real) return false;
        BestRun b = new BestRun();
        b.at    = System.currentTimeMillis();
        b.score = Math.max(0, score);
        b.real  = real;
        b.tick  = tick;
        b.names = names;
        b.reals = reals;
        b.ticks = ticks;
        b.score300Real = score300Real;
        b.score300Tick = score300Tick;
        b.party = new LinkedHashMap<>(party);
        bestRuns.put(key, b);
        markBestDirty();
        return true;
    }

    public static String bestKey(String floor, int partySize) { return floor + "/" + partySize; }

    public static BestRun bestRun(String floor, int partySize) { return bestRuns.get(bestKey(floor, partySize)); }

    public static void setBestRunScore(String floor, int partySize, int score) {
        BestRun b = bestRun(floor, partySize);
        if (b == null || score <= 0 || b.score > 0) return;
        b.score = score;
        markBestDirty();
    }

    public static FloorAgg floorAgg(String floor, int partySize) {
        Map<String, FloorAgg> f = floors.get(floor);
        return f == null ? null : f.get(String.valueOf(partySize));
    }

    public static void markPlayersDirty() { dirtyPlayers = true; schedule(); }
    public static void markFloorsDirty()  { dirtyFloors  = true; floorsVersion++; schedule(); }
    public static void markBestDirty()    { dirtyBest    = true; floorsVersion++; schedule(); }

    private static synchronized void schedule() {
        if (pending != null && !pending.isDone()) return;
        pending = Background.SCHEDULER.schedule(
            () -> Minecraft.getInstance().execute(TrackerStore::flush), FLUSH_DELAY_MS, TimeUnit.MILLISECONDS);
    }

    public static void flush() {
        boolean wp = dirtyPlayers, wf = dirtyFloors, wb = dirtyBest;
        dirtyPlayers = false;
        dirtyFloors  = false;
        dirtyBest    = false;
        if (wp) write(PLAYERS_FILE, GSON.toJson(players),  "players.json");
        if (wf) write(FLOORS_FILE,  GSON.toJson(floors),   "floors.json");
        if (wb) write(BEST_FILE,    GSON.toJson(bestRuns), "best_runs.json");
    }

    public static void flushNow() {
        flush();
    }

    private static void write(Path file, String json, String label) {
        Background.IO.execute(() -> {
            try {
                DataStore.writeAtomic(file, json);
            } catch (Exception e) {
                ErrorReport.send("E105", label + " Save", e);
            }
        });
    }

    public static void saveSessionFileAsync(Object data, String filename) {
        write(SESSIONS_DIR.resolve(filename), GSON.toJson(data), filename);
    }

    public static void replaceSessionFileAsync(Object data, String filename, String oldFilename) {
        String json = GSON.toJson(data);
        Background.IO.execute(() -> {
            try {
                DataStore.writeAtomic(SESSIONS_DIR.resolve(filename), json);
                Files.deleteIfExists(SESSIONS_DIR.resolve(oldFilename));
            } catch (Exception e) {
                ErrorReport.send("E1815", "Tracker Session Merge", e);
            }
        });
    }

    public static <T> T copy(T data, Class<T> type) {
        return GSON.fromJson(GSON.toJson(data), type);
    }

    public static void splitSessionFileAsync(Object older, String olderFilename, Object newer, String newerFilename) {
        String olderJson = GSON.toJson(older), newerJson = newer == null ? null : GSON.toJson(newer);
        Background.IO.execute(() -> {
            try {
                if (newerJson != null) DataStore.writeAtomic(SESSIONS_DIR.resolve(newerFilename), newerJson);
                DataStore.writeAtomic(SESSIONS_DIR.resolve(olderFilename), olderJson);
            } catch (Exception e) {
                ErrorReport.send("E1816", "Tracker Session Merge Undo", e);
            }
        });
    }

    public static List<Path> listSessionFiles() {
        try (var s = Files.list(SESSIONS_DIR)) {
            return s.map(p -> p.getFileName().toString().endsWith(".json.tmp") ? p.resolveSibling(p.getFileName().toString().replace(".json.tmp", ".json")) : p)
                    .filter(p -> p.getFileName().toString().endsWith(".json"))
                    .distinct()
                    .sorted(Comparator.reverseOrder())
                    .toList();
        } catch (Exception e) {
            ErrorReport.send("E1804", "Tracker Sessions", e);
            return List.of();
        }
    }

    public static <T> List<T> loadSessions(Class<T> type, int limit) {
        List<T> out = new ArrayList<>();
        for (Path p : listSessionFiles()) {
            if (out.size() >= limit) break;
            try {
                String raw = DataStore.readText(p);
                T d = raw == null ? null : GSON.fromJson(raw, type);
                if (d != null) out.add(d);
            } catch (Exception e) {
                ErrorReport.send("E1805", "Tracker Session File", e);
            }
        }
        return out;
    }
}
