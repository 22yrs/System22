package com.system22.feature.misc;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.system22.auth.CoreLoader;
import com.system22.data.DataStore;
import com.system22.data.Settings;
import com.system22.util.ErrorReport;
import com.system22.util.Background;
import com.system22.util.CosmeticStyle;
import com.system22.util.CosmeticTextReplacer;
import com.system22.util.Http;
import com.system22.util.NameFilter;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.net.URI;
import java.net.http.HttpRequest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

public final class CosmeticNameRegistry {

    private static final String NICKS_URL = "https://system22-auth.22yrs.workers.dev/installs/nicks";
    private static final long FIRST_FETCH_DELAY_MS = 6_000L;
    private static final long REFRESH_INTERVAL_MS  = 5 * 60_000L;
    private static final int REBUILD_INTERVAL_TICKS = 20;

    private static volatile Map<String, String> published = Map.of();
    private static volatile NeedleSet needles = null;
    private static volatile boolean fetchScheduled = false;
    private static volatile boolean forceRebuild = true;
    private static int tickCounter = 0;
    private static boolean lastGlobal = false;

    private static boolean lastLocalOn = false;
    private static String lastLocalText = null;
    private static boolean lastGlobalOn = false;
    private static Map<String, String> lastPublished = null;
    private static String lastSelfName = null;

    private CosmeticNameRegistry() {}

    public static void register() {
        ClientPlayConnectionEvents.JOIN.register((h, s, c) -> ErrorReport.run("E842", "Cosmetic Name Sync", () -> scheduleFetch(FIRST_FETCH_DELAY_MS)));
        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E736", "Cosmetic Name Sync", c -> onTick()));
    }

    public static NeedleSet needles() {
        return needles;
    }

    public static void invalidate() {
        forceRebuild = true;
    }

    static void accept(String body) {
        if (body == null || !body.contains("\"names\"")) return;
        Map<String, String> names = parse(body);
        if (names == null) return;
        if (names.equals(published)) return;
        published = names;
        invalidate();
    }

    private static void onTick() {
        if (!CoreLoader.isLoaded()) return;
        Settings s = DataStore.settings;

        if (s.cosmeticNameGlobal && !lastGlobal) scheduleFetch(FIRST_FETCH_DELAY_MS);
        lastGlobal = s.cosmeticNameGlobal;

        if (++tickCounter < REBUILD_INTERVAL_TICKS && !forceRebuild) return;
        tickCounter = 0;
        if (!inputsChanged(s) && !forceRebuild) return;
        forceRebuild = false;
        rebuild(s);
    }

    private static boolean inputsChanged(Settings s) {
        Minecraft mc = Minecraft.getInstance();
        String selfName = mc.player == null ? null : mc.player.getGameProfile().name();

        boolean changed = s.cosmeticName != lastLocalOn
                || s.cosmeticNameGlobal != lastGlobalOn
                || !Objects.equals(s.cosmeticNameText, lastLocalText)
                || !Objects.equals(selfName, lastSelfName)
                || !Objects.equals(published, lastPublished);

        lastLocalOn     = s.cosmeticName;
        lastGlobalOn    = s.cosmeticNameGlobal;
        lastLocalText   = s.cosmeticNameText;
        lastSelfName    = selfName;
        lastPublished   = published;
        return changed;
    }

    private static void rebuild(Settings s) {
        Minecraft mc = Minecraft.getInstance();
        Map<String, Component> out = new HashMap<>();
        Map<String, CosmeticStyle.Animated> anims = new HashMap<>();

        if (s.cosmeticName && mc.player != null) {
            String text = s.cosmeticNameText;
            if (text != null && !text.isEmpty() && NameFilter.isClean(text)) {
                put(out, anims, mc.player.getGameProfile().name(), text);
            }
        }

        if (s.cosmeticNameGlobal) {
            for (var e : published.entrySet()) if (!out.containsKey(e.getKey())) put(out, anims, e.getKey(), e.getValue());
        }

        needles = out.isEmpty() ? null : new NeedleSet(out, anims);
    }

    private static void put(Map<String, Component> out, Map<String, CosmeticStyle.Animated> anims, String name, String text) {
        if (!CosmeticStyle.visibleNow(text)) return;
        out.put(name, CosmeticTextReplacer.buildComponent(text));
        CosmeticStyle.Animated a = CosmeticStyle.animated(text);
        if (a != null) anims.put(name, a);
    }

    private static synchronized void scheduleFetch(long delayMs) {
        if (fetchScheduled) return;
        fetchScheduled = true;
        Background.SCHEDULER.schedule(CosmeticNameRegistry::fetch, delayMs, TimeUnit.MILLISECONDS);
    }

    private static void fetch() {
        fetchScheduled = false;
        if (LiveSocket.isOpen()) {
            scheduleFetch(REFRESH_INTERVAL_MS);
            return;
        }
        Settings s = DataStore.settings;
        if (!CoreLoader.isLoaded() || !s.cosmeticNameGlobal) {
            published = Map.of();
            return;
        }
        Http.sendWithToken(token -> HttpRequest.newBuilder(URI.create(NICKS_URL))
                .timeout(Duration.ofSeconds(8))
                .header("X-Auth-Token", token)
                .header("User-Agent", Http.USER_AGENT)
                .GET()
                .build())
            .thenAccept(resp -> {
                if (resp != null && resp.statusCode() == 200) {
                    if (!LiveSocket.isOpen()) accept(resp.body());
                    scheduleFetch(REFRESH_INTERVAL_MS);
                    return;
                }
                if (resp == null || resp.statusCode() != 403) scheduleFetch(REFRESH_INTERVAL_MS);
            })
            .exceptionally(e -> {
                scheduleFetch(REFRESH_INTERVAL_MS);
                return null;
            });
    }

    private static Map<String, String> parse(String body) {
        Map<String, String> out = new HashMap<>();
        try {
            JsonObject root = JsonParser.parseString(body).getAsJsonObject();
            if (!root.has("names")) return null;
            if (!root.get("names").isJsonObject()) {
                ErrorReport.alert("E1612", "Cosmetic Name Sync List", "names is not an object, kept " + published.size() + " names | " + root.get("names"));
                return null;
            }
            for (var e : root.getAsJsonObject("names").entrySet()) {
                JsonElement v = e.getValue();
                if (v == null || !v.isJsonPrimitive()) continue;
                String text = v.getAsString();
                if (text == null || text.isEmpty() || !NameFilter.isClean(text)) continue;
                out.put(e.getKey(), text);
            }
        } catch (Throwable t) {
            ErrorReport.send("E1602", "Cosmetic Name Sync Reply", t);
            return null;
        }
        return Map.copyOf(out);
    }

    public static final class NeedleSet {
        private final boolean[] has = new boolean[128];
        private final String[][] byFirst = new String[128][];
        private final Map<String, Component> rendered;
        private final Map<String, CosmeticStyle.Animated> animated;

        public record Match(int index, String name, Component text, CosmeticStyle.Animated anim) {}

        private NeedleSet(Map<String, Component> rendered, Map<String, CosmeticStyle.Animated> animated) {
            this.rendered = rendered;
            this.animated = animated;
            Map<Character, List<String>> buckets = new HashMap<>();
            for (String name : rendered.keySet()) {
                if (name.isEmpty()) continue;
                char c = name.charAt(0);
                if (c >= 128) continue;
                buckets.computeIfAbsent(c, k -> new ArrayList<>()).add(name);
            }
            for (var e : buckets.entrySet()) {
                List<String> names = e.getValue();
                names.sort((a, b) -> b.length() - a.length());
                int c = e.getKey();
                has[c] = true;
                byFirst[c] = names.toArray(new String[0]);
            }
        }

        public boolean couldStart(int cp) {
            return cp < 128 && has[cp];
        }

        public Match find(String hay, int from) {
            for (int i = from; i < hay.length(); i++) {
                char c = hay.charAt(i);
                if (c >= 128 || !has[c]) continue;
                if (i > 0 && isWordChar(hay.charAt(i - 1)) && !(i >= 2 && hay.charAt(i - 2) == '§')) continue;
                for (String name : byFirst[c]) {
                    int end = i + name.length();
                    if (hay.startsWith(name, i) && (end == hay.length() || !isWordChar(hay.charAt(end)))) {
                        return new Match(i, name, rendered.get(name), animated.get(name));
                    }
                }
            }
            return null;
        }

        private static boolean isWordChar(char c) {
            return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '_';
        }
    }
}
