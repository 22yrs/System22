package com.system22.feature.dev.streamchat;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.system22.util.Http;
import com.system22.util.ErrorReport;
import com.system22.util.Warn;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.IntConsumer;
import java.util.regex.Pattern;

public final class EmoteStore {

    private EmoteStore() {}

    public record Emote(String key, String name, String url) {}

    private static final class Loaded {
        volatile Identifier[] frames;
        int[] endMs;
        int totalMs;
        int width, height;
        volatile boolean failed;
        final List<Identifier> registered = new ArrayList<>();
    }

    private static final Path CACHE_DIR = FabricLoader.getInstance().getConfigDir()
            .resolve("System22").resolve("emote_cache");

    private static final long CACHE_MAX_AGE_MS = 14L * 24 * 60 * 60 * 1000;

    private static final Pattern FILE_UNSAFE = Pattern.compile("[^A-Za-z0-9._-]");
    private static final Pattern ID_UNSAFE = Pattern.compile("[^a-z0-9._/-]");

    private static final ExecutorService POOL = new ThreadPoolExecutor(
            0, 3, 30L, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), r -> {
        Thread t = new Thread(r, "System22-EmoteLoader");
        t.setDaemon(true);
        return t;
    });

    private static final Map<String, Emote> INDEX  = new ConcurrentHashMap<>();
    private static final Map<String, Loaded> LOADED = new ConcurrentHashMap<>();

    private static volatile int setsLoaded = 0;

    public static int indexedCount() { return INDEX.size(); }
    public static int setCount()     { return setsLoaded; }

    public static Emote resolve(String word) {
        Emote e = INDEX.get(word);
        if (e != null) return e;
        return INDEX.get(word.toLowerCase(Locale.ROOT));
    }

    public static Emote adhoc(String key, String name, String url) {
        return new Emote(key, name, url);
    }

    public static void clearSets() {
        INDEX.clear();
        setsLoaded = 0;
        List<Loaded> dropped = new ArrayList<>(LOADED.values());
        LOADED.clear();
        Minecraft.getInstance().execute(() -> {
            var textures = Minecraft.getInstance().getTextureManager();
            for (Loaded l : dropped) {
                for (Identifier id : l.registered) {
                    try {
                        textures.release(id);
                    } catch (Exception t) {
                        ErrorReport.send("E515", "Emote Cleanup", t);
                    }
                }
                l.registered.clear();
            }
        });
        POOL.execute(EmoteStore::pruneCache);
    }

    private static void pruneCache() {
        long cutoff = System.currentTimeMillis() - CACHE_MAX_AGE_MS;
        try (var files = Files.list(CACHE_DIR)) {
            files.forEach(f -> {
                try {
                    if (Files.getLastModifiedTime(f).toMillis() < cutoff) Files.delete(f);
                } catch (Exception t) {
                    Warn.once("EmoteStore", t);
                }
            });
        } catch (Exception t) {
            Warn.once("EmoteStore#2", t);
        }
    }

    public static void loadTwitchSets(String login, String roomId, IntConsumer onDone) {
        StreamChatConfig cfg = StreamChatConfig.get();
        POOL.execute(() -> {
            if (cfg.use7tv) {
                load7tvSet("https://7tv.io/v3/emote-sets/global");
                if (roomId != null && !roomId.isEmpty()) load7tvUser(roomId);
            }
            if (cfg.useBttv) {
                JsonArray global = getJsonArray("https://api.betterttv.net/3/cached/emotes/global");
                putBttvArray(global);
                if (roomId != null && !roomId.isEmpty()) loadBttvUser(roomId);
            }
            if (cfg.useFfz) {
                loadFfz("https://api.frankerfacez.com/v1/set/global");
                if (login != null && !login.isEmpty()) {
                    loadFfz("https://api.frankerfacez.com/v1/room/" + login.toLowerCase(Locale.ROOT));
                }
            }
            if (onDone != null) onDone.accept(INDEX.size());
        });
    }

    private static void load7tvSet(String url) {
        JsonObject root = getJsonObject(url);
        if (root == null) return;
        put7tvArray(root.getAsJsonArray("emotes"));
    }

    private static void load7tvUser(String twitchId) {
        JsonObject root = getJsonObject("https://7tv.io/v3/users/twitch/" + twitchId);
        if (root == null) return;
        JsonObject set = root.getAsJsonObject("emote_set");
        if (set == null) return;
        put7tvArray(set.getAsJsonArray("emotes"));
    }

    private static void put7tvArray(JsonArray arr) {
        if (arr == null) return;
        int added = 0;
        for (JsonElement el : arr) {
            try {
                JsonObject o = el.getAsJsonObject();
                String name = o.get("name").getAsString();
                String id   = o.get("id").getAsString();
                boolean animated = false;
                JsonObject data = o.getAsJsonObject("data");
                if (data != null && data.has("animated")) animated = data.get("animated").getAsBoolean();
                String url = "https://cdn.7tv.app/emote/" + id + "/2x." + (animated ? "gif" : "png");
                INDEX.put(name, new Emote("7tv_" + id, name, url));
                added++;
            } catch (Exception t) {
                Warn.once("EmoteStore#3", t);
            }
        }
        if (added > 0) setsLoaded++;
    }

    private static void loadBttvUser(String twitchId) {
        JsonObject root = getJsonObject("https://api.betterttv.net/3/cached/users/twitch/" + twitchId);
        if (root == null) return;
        putBttvArray(root.getAsJsonArray("channelEmotes"));
        putBttvArray(root.getAsJsonArray("sharedEmotes"));
    }

    private static void putBttvArray(JsonArray arr) {
        if (arr == null) return;
        int added = 0;
        for (JsonElement el : arr) {
            try {
                JsonObject o = el.getAsJsonObject();
                String name = o.get("code").getAsString();
                String id   = o.get("id").getAsString();
                String type = o.has("imageType") ? o.get("imageType").getAsString() : "png";
                if (type.equals("webp")) type = "gif";
                String url = "https://cdn.betterttv.net/emote/" + id + "/2x." + type;
                INDEX.put(name, new Emote("bttv_" + id, name, url));
                added++;
            } catch (Exception t) {
                Warn.once("EmoteStore#4", t);
            }
        }
        if (added > 0) setsLoaded++;
    }

    private static void loadFfz(String url) {
        JsonObject root = getJsonObject(url);
        if (root == null) return;
        JsonObject sets = root.getAsJsonObject("sets");
        if (sets == null) return;
        int added = 0;
        for (String k : sets.keySet()) {
            JsonArray emotes = sets.getAsJsonObject(k).getAsJsonArray("emoticons");
            if (emotes == null) continue;
            for (JsonElement el : emotes) {
                try {
                    JsonObject o = el.getAsJsonObject();
                    String name = o.get("name").getAsString();
                    String id   = o.get("id").getAsString();
                    boolean animated = o.has("animated") && o.get("animated").isJsonObject();
                    String u = animated
                            ? "https://cdn.frankerfacez.com/emote/" + id + "/animated/2.gif"
                            : "https://cdn.frankerfacez.com/emote/" + id + "/2";
                    INDEX.put(name, new Emote("ffz_" + id, name, u));
                    added++;
                } catch (Exception t) {
                    Warn.once("EmoteStore#5", t);
                }
            }
        }
        if (added > 0) setsLoaded++;
    }

    public static Identifier frameFor(Emote e) {
        Loaded l = LOADED.get(e.key());
        if (l == null) {
            request(e);
            return null;
        }
        Identifier[] frames = l.frames;
        if (l.failed || frames == null || frames.length == 0) return null;
        if (frames.length == 1 || !StreamChatConfig.get().animateEmotes || l.totalMs <= 0) return frames[0];
        int t = (int) (System.currentTimeMillis() % l.totalMs);
        for (int i = 0; i < l.endMs.length; i++) {
            if (t < l.endMs[i]) return frames[i];
        }
        return frames[frames.length - 1];
    }

    public static boolean isFailed(Emote e) {
        Loaded l = LOADED.get(e.key());
        return l != null && l.failed;
    }

    public static int widthAt(Emote e, int height) {
        Loaded l = LOADED.get(e.key());
        if (l == null || l.failed || l.frames == null || l.height <= 0) return -1;
        return Math.max(1, Math.round(height * (l.width / (float) l.height)));
    }

    public static void request(Emote e) {
        if (LOADED.containsKey(e.key())) return;
        Loaded l = new Loaded();
        if (LOADED.putIfAbsent(e.key(), l) != null) return;
        POOL.execute(() -> {
            try {
                byte[] bytes = fetchCached(e);
                if (bytes == null) { l.failed = true; return; }
                boolean gif = bytes.length > 3 && bytes[0] == 'G' && bytes[1] == 'I' && bytes[2] == 'F';
                if (gif) decodeGif(e, l, bytes);
                else     decodeStill(e, l, bytes);
            } catch (Throwable t) {
                l.failed = true;
            }
        });
    }

    private static byte[] fetchCached(Emote e) {
        if (e.url().startsWith("/assets/")) {
            try (var in = EmoteStore.class.getResourceAsStream(e.url())) {
                return in == null ? null : in.readAllBytes();
            } catch (Exception t) {
                ErrorReport.send("E512", "Stream Chat Platform Logo", t);
                return null;
            }
        }
        String safe = FILE_UNSAFE.matcher(e.key()).replaceAll("_");
        Path file = CACHE_DIR.resolve(safe);
        try {
            if (Files.exists(file)) {
                byte[] b = Files.readAllBytes(file);
                if (b.length > 0) {
                    Files.setLastModifiedTime(file, FileTime.fromMillis(System.currentTimeMillis()));
                    return b;
                }
            }
        } catch (Exception t) {
            Warn.once("EmoteStore#6", t);
        }
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(e.url()))
                    .timeout(Duration.ofSeconds(10))
                    .header("User-Agent", Http.USER_AGENT)
                    .GET().build();
            HttpResponse<byte[]> res = Http.CLIENT.send(req, HttpResponse.BodyHandlers.ofByteArray());
            if (res.statusCode() != 200 || res.body().length == 0) return null;
            try {
                Files.createDirectories(CACHE_DIR);
                Files.write(file, res.body());
            } catch (Exception t) {
                Warn.once("EmoteStore#7", t);
            }
            return res.body();
        } catch (Exception ex) {
            return null;
        }
    }

    private static void decodeStill(Emote e, Loaded l, byte[] bytes) throws Exception {
        NativeImage img = NativeImage.read(new ByteArrayInputStream(bytes));
        l.width  = img.getWidth();
        l.height = img.getHeight();
        Identifier id = upload(e.key(), 0, img, l);
        l.endMs   = new int[]{ 1 };
        l.totalMs = 1;
        publish(e.key(), l, new Identifier[]{ id });
    }

    private static void decodeGif(Emote e, Loaded l, byte[] bytes) throws Exception {
        GifDecoder.Result r = GifDecoder.decode(bytes);
        if (r == null || r.frames().isEmpty()) { l.failed = true; return; }
        l.width  = r.width();
        l.height = r.height();
        int n = r.frames().size();
        Identifier[] ids = new Identifier[n];
        int[] ends = new int[n];
        int acc = 0;
        for (int i = 0; i < n; i++) {
            ids[i] = upload(e.key(), i, r.frames().get(i), l);
            acc += Math.max(20, r.delaysMs().get(i));
            ends[i] = acc;
        }
        l.endMs   = ends;
        l.totalMs = acc;
        publish(e.key(), l, ids);
    }

    private static void publish(String key, Loaded l, Identifier[] ids) {
        Minecraft.getInstance().execute(() -> {
            try {
                if (LOADED.get(key) == l) l.frames = ids;
            } catch (Exception t) {
                ErrorReport.send("E514", "Emote Ready", t);
            }
        });
    }

    private static Identifier upload(String key, int frame, NativeImage img, Loaded owner) {
        String safe = ID_UNSAFE.matcher(key.toLowerCase(Locale.ROOT)).replaceAll("_");
        Identifier id = Identifier.fromNamespaceAndPath("system22", "emote/" + safe + "_" + frame);
        Minecraft.getInstance().execute(() -> {
            if (LOADED.get(key) != owner) {
                img.close();
                return;
            }
            DynamicTexture tex = null;
            try {
                tex = new DynamicTexture(id::toString, img);
                Minecraft.getInstance().getTextureManager().register(id, tex);
                owner.registered.add(id);
            } catch (Exception t) {
                try {
                    if (tex != null) tex.close();
                    else img.close();
                } catch (Throwable ignored) {
                }
                ErrorReport.send("E504", "Emote Loading", t);
            }
        });
        return id;
    }

    private static String getString(String url) {
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(10))
                    .header("User-Agent", Http.USER_AGENT)
                    .GET().build();
            HttpResponse<String> res = Http.CLIENT.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() != 200) return null;
            return res.body();
        } catch (Exception e) {
            return null;
        }
    }

    private static JsonObject getJsonObject(String url) {
        String s = getString(url);
        if (s == null) return null;
        try { return JsonParser.parseString(s).getAsJsonObject(); } catch (Exception e) {
            ErrorReport.send("E1703", "Stream Chat Emote List", e);
            return null;
        }
    }

    private static JsonArray getJsonArray(String url) {
        String s = getString(url);
        if (s == null) return null;
        try { return JsonParser.parseString(s).getAsJsonArray(); } catch (Exception e) {
            ErrorReport.send("E1704", "Stream Chat Emote Set", e);
            return null;
        }
    }
}
