package com.system22.feature.dungeon;

import com.google.gson.JsonParser;
import com.system22.data.DataStore;
import com.system22.feature.misc.partycommands.PartyTracker;
import com.system22.util.Background;
import com.system22.util.ChatUtil;
import net.minecraft.client.Minecraft;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

public class AutoKick {

    private static final Pattern JOIN_PATTERN = Pattern.compile("Party Finder > (\\w+) joined the dungeon group!");

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    private static final java.util.concurrent.ConcurrentHashMap<String, UuidCacheEntry> UUID_CACHE
        = new java.util.concurrent.ConcurrentHashMap<>();
    private static final long CACHE_TTL_MS = 10 * 60 * 1000L;

    private record UuidCacheEntry(String uuid, long timestamp) {}

    public static void onChatMessage(String raw) {
        if (!DataStore.settings.autoKick) return;
        var m = JOIN_PATTERN.matcher(ChatUtil.stripColor(raw));
        if (!m.find()) return;
        String name = m.group(1);

        Background.SCHEDULER.execute(() -> {
            String uuid = fetchUuidFromMojang(name);
            if (uuid == null) return;
            if (!DataStore.settings.kickList.containsKey(uuid)) return;
            boolean leader = PartyTracker.isLeader();
            long delayMs = leader ? 0L : ThreadLocalRandom.current().nextLong(150, 501);
            Background.SCHEDULER.schedule(() ->
                Minecraft.getInstance().execute(() -> {
                    var conn = Minecraft.getInstance().getConnection();
                    if (conn == null) return;
                    if (leader) conn.sendCommand("p kick " + name);
                    else        conn.sendCommand("pc !kick " + name);
                }),
            delayMs, TimeUnit.MILLISECONDS);
        });
    }

    public static void addPlayer(String ign) {
        Background.SCHEDULER.execute(() -> {
            String uuid = fetchUuidFromMojang(ign);
            if (uuid == null) {
                Minecraft.getInstance().execute(() ->
                    ChatUtil.msg("§cCould not find player §e" + ign + "§c. Check the name and try again."));
                return;
            }
            if (DataStore.settings.kickList.containsKey(uuid)) {
                Minecraft.getInstance().execute(() ->
                    ChatUtil.msg("§e" + ign + " §cis already in the auto-kick list."));
                return;
            }
            DataStore.settings.kickList.put(uuid, ign);
            DataStore.saveSettings();
            Minecraft.getInstance().execute(() ->
                ChatUtil.msg("Added §e" + ign + " §ato the auto kick list."));
        });
    }

    public static void removePlayer(String ign) {
        Background.SCHEDULER.execute(() -> {
            String uuid = null;
            String storedName = null;
            for (var entry : DataStore.settings.kickList.entrySet()) {
                if (entry.getValue().equalsIgnoreCase(ign)) {
                    uuid       = entry.getKey();
                    storedName = entry.getValue();
                    break;
                }
            }
            final String finalStored = storedName;
            final String finalUuid   = uuid;
            if (finalUuid == null) {
                Minecraft.getInstance().execute(() ->
                    ChatUtil.msg("§e" + ign + " §cwas not in the auto-kick list."));
                return;
            }
            DataStore.settings.kickList.remove(finalUuid);
            DataStore.saveSettings();
            Minecraft.getInstance().execute(() ->
                ChatUtil.msg("§aRemoved §e" + finalStored + " §afrom auto-kick list."));
        });
    }

    public static void listPlayers() {
        com.system22.command.OpenGuiCommand.openAutoKick();
    }

    public static void migrateKickList() {
        boolean needsMigration = DataStore.settings.kickList.values().stream()
                .anyMatch(String::isEmpty);
        if (!needsMigration) return;
        Background.SCHEDULER.execute(() -> {
            var list = DataStore.settings.kickList;
            var oldEntries = new ArrayList<>(list.entrySet());
            boolean changed = false;
            for (var entry : oldEntries) {
                if (!entry.getValue().isEmpty()) continue;
                String name = entry.getKey();
                String uuid = fetchUuidFromMojang(name);
                list.remove(name);
                if (uuid != null) {
                    list.put(uuid, name);
                } else {
                    list.put(name, name);
                }
                changed = true;
            }
            if (changed) DataStore.saveSettings();
        });
    }

    public static void scheduleDailySync() {
        ZonedDateTime now      = ZonedDateTime.now();
        ZonedDateTime nextNoon = now.toLocalDate().atTime(12, 0).atZone(now.getZone());
        if (!now.isBefore(nextNoon)) nextNoon = nextNoon.plusDays(1);
        long initialDelay = Duration.between(now, nextNoon).getSeconds();
        Background.SCHEDULER.scheduleAtFixedRate(AutoKick::syncNames, initialDelay, 86400L, TimeUnit.SECONDS);
    }

    private static void syncNames() {
        var list = DataStore.settings.kickList;
        if (list.isEmpty()) return;
        boolean changed = false;
        for (String uuid : new ArrayList<>(list.keySet())) {
            String current = fetchNameFromMojang(uuid);
            if (current != null && !current.equals(list.get(uuid))) {
                list.put(uuid, current);
                changed = true;
            }
        }
        if (changed) DataStore.saveSettings();
    }

    private static String fetchUuidFromMojang(String name) {
        String key = name.toLowerCase();
        UuidCacheEntry cached = UUID_CACHE.get(key);
        if (cached != null && System.currentTimeMillis() - cached.timestamp() < CACHE_TTL_MS)
            return cached.uuid();
        try {
            var req  = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.mojang.com/users/profiles/minecraft/" + name))
                    .timeout(Duration.ofSeconds(5))
                    .build();
            var resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200) return null;
            String uuid = JsonParser.parseString(resp.body()).getAsJsonObject()
                    .get("id").getAsString();
            UUID_CACHE.put(key, new UuidCacheEntry(uuid, System.currentTimeMillis()));
            return uuid;
        } catch (Exception e) {
            return null;
        }
    }

    private static String fetchNameFromMojang(String uuid) {
        try {
            String formatted = uuid.replaceAll(
                "(\\w{8})(\\w{4})(\\w{4})(\\w{4})(\\w{12})", "$1-$2-$3-$4-$5");
            var req  = HttpRequest.newBuilder()
                    .uri(URI.create("https://sessionserver.mojang.com/session/minecraft/profile/" + formatted))
                    .timeout(Duration.ofSeconds(5))
                    .build();
            var resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200) return null;
            return JsonParser.parseString(resp.body()).getAsJsonObject()
                    .get("name").getAsString();
        } catch (Exception e) {
            return null;
        }
    }
}
