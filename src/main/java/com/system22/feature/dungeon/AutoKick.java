package com.system22.feature.dungeon;

import com.system22.data.DataStore;
import com.system22.feature.misc.partycommands.PartyTracker;
import com.system22.util.Background;
import com.system22.util.ChatUtil;
import com.system22.util.Http;
import com.system22.util.Warn;
import net.minecraft.client.Minecraft;

import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

public class AutoKick {

    public static void onChatMessage(String raw) {
        if (!DataStore.settings.autoKick) return;
        String name = PartyTracker.partyFinderJoiner(ChatUtil.stripColor(raw));
        if (name == null) return;

        Background.SCHEDULER.execute(() -> {
            String uuid = fetchUuidFromMojang(name);
            if (uuid == null) return;
            Minecraft.getInstance().execute(() -> {
                if (!DataStore.settings.kickList.containsKey(uuid)) return;
                if (PartyTracker.isLeader()) ChatUtil.sendCommandLater("p kick " + name, 0);
                else                         ChatUtil.partyChat("!kick " + name);
            });
        });
    }

    public static void addPlayer(String ign) {
        Background.SCHEDULER.execute(() -> {
            String looked = null;
            boolean failed = false;
            try {
                looked = Http.mojangUuid(ign);
            } catch (Exception e) {
                failed = true;
            }
            final String uuid = looked;
            final boolean lookupFailed = failed;
            Minecraft.getInstance().execute(() -> {
                if (lookupFailed) {
                    ChatUtil.msg("§cMojang lookup failed for §e" + ign + "§c. Try again in a moment.");
                    return;
                }
                if (uuid == null) {
                    ChatUtil.msg("§cCould not find player §e" + ign + "§c. Check the name and try again.");
                    return;
                }
                if (DataStore.settings.kickList.containsKey(uuid)) {
                    ChatUtil.msg("§e" + ign + " §cis already in the auto-kick list.");
                    return;
                }
                DataStore.settings.kickList.put(uuid, ign);
                DataStore.saveSettings();
                ChatUtil.msg("Added §e" + ign + " §ato the auto kick list.");
            });
        });
    }

    public static boolean isListed(String ign) {
        if (ign == null || ign.isBlank()) return false;
        for (String v : DataStore.settings.kickList.values()) {
            if (v.equalsIgnoreCase(ign)) return true;
        }
        return false;
    }

    public static void removePlayer(String ign) {
        Minecraft.getInstance().execute(() -> {
            String uuid = null;
            String storedName = null;
            for (var entry : DataStore.settings.kickList.entrySet()) {
                if (entry.getValue().equalsIgnoreCase(ign)) {
                    uuid       = entry.getKey();
                    storedName = entry.getValue();
                    break;
                }
            }
            if (uuid == null) {
                ChatUtil.msg("§e" + ign + " §cwas not in the auto-kick list.");
                return;
            }
            DataStore.settings.kickList.remove(uuid);
            DataStore.saveSettings();
            ChatUtil.msg("§aRemoved §e" + storedName + " §afrom auto-kick list.");
        });
    }

    public static void migrateKickList() {
        List<String> legacy = new ArrayList<>();
        for (var e : DataStore.settings.kickList.entrySet()) {
            if (e.getValue().isEmpty()) legacy.add(e.getKey());
        }
        if (legacy.isEmpty()) return;
        Background.SCHEDULER.execute(() -> {
            Map<String, String> uuids = new HashMap<>();
            for (String name : legacy) {
                String uuid = fetchUuidFromMojang(name);
                uuids.put(name, uuid != null ? uuid : name);
            }
            Minecraft.getInstance().execute(() -> {
                var list = DataStore.settings.kickList;
                for (var e : uuids.entrySet()) {
                    list.remove(e.getKey());
                    list.put(e.getValue(), e.getKey());
                }
                DataStore.saveSettings();
            });
        });
    }

    public static void scheduleDailySync() {
        ZonedDateTime now      = ZonedDateTime.now();
        ZonedDateTime nextNoon = now.toLocalDate().atTime(12, 0).atZone(now.getZone());
        if (!now.isBefore(nextNoon)) nextNoon = nextNoon.plusDays(1);
        long initialDelay = Duration.between(now, nextNoon).getSeconds();
        Background.SCHEDULER.scheduleAtFixedRate(
            () -> Minecraft.getInstance().execute(AutoKick::syncNames), initialDelay, 86400L, TimeUnit.SECONDS);
    }

    private static void syncNames() {
        List<String> uuids = new ArrayList<>(DataStore.settings.kickList.keySet());
        if (uuids.isEmpty()) return;
        Background.SCHEDULER.execute(() -> {
            Map<String, String> names = new HashMap<>();
            for (String uuid : uuids) {
                try {
                    String current = Http.mojangName(uuid);
                    if (current != null) names.put(uuid, current);
                } catch (Exception e) {
                    Warn.once("AutoKick.syncNames", e);
                }
            }
            Minecraft.getInstance().execute(() -> {
                var list = DataStore.settings.kickList;
                boolean changed = false;
                for (var e : names.entrySet()) {
                    if (list.containsKey(e.getKey()) && !e.getValue().equals(list.get(e.getKey()))) {
                        list.put(e.getKey(), e.getValue());
                        changed = true;
                    }
                }
                if (changed) DataStore.saveSettings();
            });
        });
    }

    private static String fetchUuidFromMojang(String name) {
        try {
            return Http.mojangUuid(name);
        } catch (Exception e) {
            return null;
        }
    }
}
