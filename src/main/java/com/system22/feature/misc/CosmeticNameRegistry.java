package com.system22.feature.misc;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.system22.auth.CoreLoader;
import com.system22.data.DataStore;
import com.system22.data.Settings;
import com.system22.util.Background;
import com.system22.util.CosmeticTextReplacer;
import com.system22.util.Http;
import com.system22.util.NameFilter;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;

import java.net.URI;
import java.net.http.HttpRequest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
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
    private static int lastPlayerCount = -1;
    private static String lastSelfName = null;

    private CosmeticNameRegistry() {}

    public static void register() {
        ClientPlayConnectionEvents.JOIN.register((h, s, c) -> scheduleFetch(FIRST_FETCH_DELAY_MS));
        ClientTickEvents.END_CLIENT_TICK.register(c -> onTick());
    }

    public static NeedleSet needles() {
        return needles;
    }

    public static void invalidate() {
        forceRebuild = true;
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
        int players = mc.getConnection() == null ? -1 : mc.getConnection().getOnlinePlayers().size();

        boolean changed = s.cosmeticName != lastLocalOn
                || s.cosmeticNameGlobal != lastGlobalOn
                || !Objects.equals(s.cosmeticNameText, lastLocalText)
                || !Objects.equals(selfName, lastSelfName)
                || published != lastPublished
                || players != lastPlayerCount;

        lastLocalOn     = s.cosmeticName;
        lastGlobalOn    = s.cosmeticNameGlobal;
        lastLocalText   = s.cosmeticNameText;
        lastSelfName    = selfName;
        lastPublished   = published;
        lastPlayerCount = players;
        return changed;
    }

    private static void rebuild(Settings s) {
        Minecraft mc = Minecraft.getInstance();
        Map<String, Component> out = new HashMap<>();

        if (s.cosmeticName && mc.player != null) {
            String text = s.cosmeticNameText;
            if (text != null && !text.isEmpty() && NameFilter.isClean(text)) {
                out.put(mc.player.getGameProfile().name(), CosmeticTextReplacer.buildComponent(text));
            }
        }

        if (s.cosmeticNameGlobal && mc.getConnection() != null && !published.isEmpty()) {
            for (PlayerInfo info : mc.getConnection().getOnlinePlayers()) {
                String ign = info.getProfile().name();
                if (ign == null || ign.isEmpty() || out.containsKey(ign)) continue;
                String text = published.get(ign.toLowerCase(Locale.ROOT));
                if (text == null || text.isEmpty() || !NameFilter.isClean(text)) continue;
                out.put(ign, CosmeticTextReplacer.buildComponent(text));
            }
        }

        needles = out.isEmpty() ? null : new NeedleSet(out);
    }

    private static synchronized void scheduleFetch(long delayMs) {
        if (fetchScheduled) return;
        fetchScheduled = true;
        Background.SCHEDULER.schedule(CosmeticNameRegistry::fetch, delayMs, TimeUnit.MILLISECONDS);
    }

    private static void fetch() {
        fetchScheduled = false;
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
                    published = parse(resp.body());
                    invalidate();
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
            if (!root.has("names") || !root.get("names").isJsonObject()) return Map.of();
            for (var e : root.getAsJsonObject("names").entrySet()) {
                JsonElement v = e.getValue();
                if (v == null || !v.isJsonPrimitive()) continue;
                String text = v.getAsString();
                if (text == null || text.isEmpty() || !NameFilter.isClean(text)) continue;
                out.put(e.getKey().toLowerCase(Locale.ROOT), text);
            }
        } catch (Throwable t) {
            return Map.of();
        }
        return Map.copyOf(out);
    }

    public static final class NeedleSet {
        private final boolean[] has = new boolean[128];
        private final String[][] byFirst = new String[128][];
        private final Map<String, Component> rendered;

        public record Match(int index, String name, Component text) {}

        private NeedleSet(Map<String, Component> rendered) {
            this.rendered = rendered;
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
                        return new Match(i, name, rendered.get(name));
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
