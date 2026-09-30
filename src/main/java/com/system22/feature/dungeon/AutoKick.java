package com.system22.feature.dungeon;

import com.system22.data.DataStore;
import com.system22.data.TrackerPlayer;
import com.system22.data.TrackerStore;
import com.system22.feature.general.PartyFinderJoinMessage;
import com.system22.feature.general.PartyFinderJoinSound;
import com.system22.feature.misc.partycommands.PartyTracker;
import com.system22.util.Background;
import com.system22.util.ChatUtil;
import com.system22.util.Http;
import com.system22.util.Warn;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;

import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

public class AutoKick {

    public static void onChatMessage(String raw) {
        if (raw == null || !raw.contains("joined the dungeon group")) return;
        String plain = ChatUtil.stripColor(raw);
        String name = PartyTracker.partyFinderJoiner(plain);
        if (name == null || name.equalsIgnoreCase(PartyTracker.selfName())) return;
        if (isListed(name)) {
            Minecraft.getInstance().schedule(() -> onListedJoin(name));
            return;
        }
        if (DataStore.settings.kickList.isEmpty()) {
            PartyFinderJoinMessage.onUnlistedJoin(plain);
            return;
        }
        Background.SCHEDULER.execute(() -> {
            String uuid = fetchUuidFromMojang(name);
            Minecraft.getInstance().execute(() -> {
                var list = DataStore.settings.kickList;
                if (uuid == null || !list.containsKey(uuid)) {
                    PartyFinderJoinMessage.onUnlistedJoin(plain);
                    return;
                }
                TrackerStore.rename(list.put(uuid, name), name);
                DataStore.saveSettings();
                onListedJoin(name);
            });
        });
    }

    private static void onListedJoin(String name) {
        var s = DataStore.settings;
        if (s.autoKickSound) PartyFinderJoinSound.playKicklistSound();
        TrackerPlayer p = TrackerStore.get(name);
        String note = p == null || p.note == null || p.note.isBlank() ? null : p.note.trim();
        String reason = s.autoKickClientReason && note != null ? " §8| §f" + note : "";
        boolean leader = PartyTracker.isLeader();
        if (!s.autoKick) {
            Component button = Component.literal("§e§l[KICK]").withStyle(st -> st
                    .withClickEvent(new ClickEvent.RunCommand(leader ? "/p kick " + name : "/pc !kick " + name))
                    .withHoverEvent(new HoverEvent.ShowText(Component.literal("§eKick " + name))));
            ChatUtil.send(Component.literal(ChatUtil.prefix() + "§b" + name + " §cis on your kicklist" + reason + " ")
                    .append(button));
            return;
        }
        if (s.autoKickClientMessage) ChatUtil.msg("§cKicking §b" + name + reason);
        String say = s.autoKickPartyMessage ? "Kicking " + name + (note != null ? ": " + note : "") : null;
        if (leader) {
            if (say != null) ChatUtil.partyChat(say);
            ChatUtil.sendCommandLater("p kick " + name, say != null ? 600 : 0);
        } else {
            ChatUtil.partyChat(say != null ? say + "\n!kick " + name : "!kick " + name);
        }
    }

    public static void addPlayer(String ign, Consumer<String> report) {
        Background.SCHEDULER.execute(() -> {
            String looked = null, cased = null;
            boolean failed = false;
            try {
                looked = Http.mojangUuid(ign);
                cased = Http.mojangCasedName(ign);
            } catch (Exception e) {
                failed = true;
            }
            final String uuid = looked;
            final String shown = cased == null ? ign : cased;
            final boolean lookupFailed = failed;
            Minecraft.getInstance().execute(() -> {
                if (lookupFailed) {
                    report.accept("§cMojang lookup failed for §e" + ign + " §8| §cTry again in a moment");
                    return;
                }
                if (uuid == null) {
                    report.accept("§cCould not find player §e" + ign + " §8| §cCheck the name and try again");
                    return;
                }
                if (DataStore.settings.kickList.containsKey(uuid)) {
                    report.accept("§e" + shown + " §cis already on your kicklist");
                    return;
                }
                DataStore.settings.kickList.put(uuid, shown);
                DataStore.settings.kickListAdded.put(uuid, System.currentTimeMillis());
                DataStore.saveSettings();
                report.accept("§aAdded §e" + shown + " §ato your kicklist");
            });
        });
    }

    public static boolean isListed(String ign) {
        return uuidOf(ign) != null;
    }

    public static String uuidOf(String ign) {
        if (ign == null || ign.isBlank()) return null;
        for (var e : DataStore.settings.kickList.entrySet()) {
            if (e.getValue().equalsIgnoreCase(ign)) return e.getKey();
        }
        return null;
    }

    public static long addedAt(String uuid) {
        Long v = uuid == null ? null : DataStore.settings.kickListAdded.get(uuid);
        return v == null ? 0L : v;
    }

    public static boolean remove(String uuid) {
        if (uuid == null || DataStore.settings.kickList.remove(uuid) == null) return false;
        DataStore.settings.kickListAdded.remove(uuid);
        DataStore.saveSettings();
        return true;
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
                        TrackerStore.rename(list.put(e.getKey(), e.getValue()), e.getValue());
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
