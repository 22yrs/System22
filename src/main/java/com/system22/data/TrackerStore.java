package com.system22.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.system22.util.Background;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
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

    private static final Logger LOG = LoggerFactory.getLogger("System22/Tracker");

    private static final Gson GSON = new GsonBuilder().create();

    private static final Path DIR          = FabricLoader.getInstance().getConfigDir()
                                               .resolve("System22").resolve("tracker");
    private static final Path PLAYERS_FILE = DIR.resolve("players.json");
    private static final Path FLOORS_FILE  = DIR.resolve("floors.json");
    public  static final Path SESSIONS_DIR = DIR.resolve("sessions");

    private static final long FLUSH_DELAY_MS = 2000L;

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

    public static int floorsVersion = 0;

    private static boolean dirtyPlayers = false;
    private static boolean dirtyFloors  = false;
    private static ScheduledFuture<?> pending    = null;

    private record Loaded(Map<String, TrackerPlayer> players, Map<String, Map<String, FloorAgg>> floors) {}

    public static void load() {
        apply(read());
    }

    public static void reload(Runnable onDone) {
        Background.IO.execute(() -> {
            Loaded loaded = read();
            Minecraft.getInstance().execute(() -> {
                apply(loaded);
                onDone.run();
            });
        });
    }

    private static Loaded read() {
        try {
            Files.createDirectories(DIR);
            Files.createDirectories(SESSIONS_DIR);
        } catch (IOException e) {
            LOG.warn("Could not create tracker dirs: {}", e.getMessage());
            return null;
        }

        Map<String, TrackerPlayer> loadedPlayers = null;
        if (Files.exists(PLAYERS_FILE)) {
            try (Reader r = Files.newBufferedReader(PLAYERS_FILE)) {
                Type t = new TypeToken<Map<String, TrackerPlayer>>(){}.getType();
                loadedPlayers = GSON.fromJson(r, t);
                if (loadedPlayers != null) {
                    for (Map.Entry<String, TrackerPlayer> e : loadedPlayers.entrySet()) {
                        TrackerPlayer p = e.getValue();
                        if (p.name == null) p.name = e.getKey();
                        p.normalize();
                    }
                }
            } catch (Exception e) {
                LOG.warn("Failed to load players.json: {}", e.getMessage());
            }
        }

        Map<String, Map<String, FloorAgg>> loadedFloors = null;
        if (Files.exists(FLOORS_FILE)) {
            try (Reader r = Files.newBufferedReader(FLOORS_FILE)) {
                Type t = new TypeToken<Map<String, Map<String, FloorAgg>>>(){}.getType();
                loadedFloors = GSON.fromJson(r, t);
            } catch (Exception e) {
                LOG.warn("Failed to load floors.json: {}", e.getMessage());
            }
        }

        return new Loaded(loadedPlayers, loadedFloors);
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

    public static TrackerPlayer get(String name) {
        return name == null ? null : players.get(name.toLowerCase(Locale.ROOT));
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

    public static FloorAgg floorAgg(String floor, int partySize) {
        Map<String, FloorAgg> f = floors.get(floor);
        return f == null ? null : f.get(String.valueOf(partySize));
    }

    public static void markPlayersDirty() { dirtyPlayers = true; schedule(); }
    public static void markFloorsDirty()  { dirtyFloors  = true; floorsVersion++; schedule(); }

    private static synchronized void schedule() {
        if (pending != null && !pending.isDone()) return;
        pending = Background.SCHEDULER.schedule(
            () -> Minecraft.getInstance().execute(TrackerStore::flush), FLUSH_DELAY_MS, TimeUnit.MILLISECONDS);
    }

    public static void flush() {
        boolean wp = dirtyPlayers, wf = dirtyFloors;
        dirtyPlayers = false;
        dirtyFloors  = false;
        if (wp) write(PLAYERS_FILE, GSON.toJson(players), "players.json");
        if (wf) write(FLOORS_FILE,  GSON.toJson(floors),  "floors.json");
    }

    public static void flushNow() {
        flush();
    }

    private static void write(Path file, String json, String label) {
        Background.IO.execute(() -> {
            try {
                DataStore.writeAtomic(file, json);
            } catch (Exception e) {
                LOG.warn("Failed to save {}: {}", label, e.getMessage());
            }
        });
    }

    public static void saveSessionFileAsync(Object data, String filename) {
        write(SESSIONS_DIR.resolve(filename), GSON.toJson(data), filename);
    }

    public static List<Path> listSessionFiles() {
        try (var s = Files.list(SESSIONS_DIR)) {
            return s.filter(p -> p.getFileName().toString().endsWith(".json"))
                    .sorted(Comparator.reverseOrder())
                    .toList();
        } catch (Exception e) {
            return List.of();
        }
    }

    public static <T> List<T> loadSessions(Class<T> type, int limit) {
        List<T> out = new ArrayList<>();
        for (Path p : listSessionFiles()) {
            if (out.size() >= limit) break;
            try (Reader r = Files.newBufferedReader(p)) {
                T d = GSON.fromJson(r, type);
                if (d != null) out.add(d);
            } catch (Exception ignored) {}
        }
        return out;
    }

    public static long playersFileSize() {
        try { return Files.exists(PLAYERS_FILE) ? Files.size(PLAYERS_FILE) : 0; }
        catch (IOException e) { return 0; }
    }
}
