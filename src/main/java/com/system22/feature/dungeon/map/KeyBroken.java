package com.system22.feature.dungeon.map;

import com.system22.data.DataStore;
import com.system22.data.Settings;
import com.system22.util.ChatUtil;
import com.system22.util.ErrorReport;
import com.system22.util.PacketClock;
import it.unimi.dsi.fastutil.ints.Int2BooleanOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class KeyBroken {

    private KeyBroken() {}

    private static final int WAIT = 60, ENTER = 20, WINDOW = 60, NONE = Integer.MIN_VALUE / 2;
    private static final Pattern STARRED = Pattern.compile("^.*✯ .*\\d{1,3}(?:,\\d{3})*(?:\\.\\d+)?.?❤$");
    private static final Pattern RECEIVE = Pattern.compile("^Party > (?:\\[[^\\]]+] )?(\\w{1,16}): >>> (WITHER|BLOOD) KEY BROKEN in (.+) >>>$");

    private record Tag(int mob, Room room, int at) {}

    private static final class Log { int death = NONE, lost = NONE; }

    private static final class Pending {
        final Room room;
        final int at;
        boolean in;
        Pending(Room room, int at) { this.room = room; this.at = at; }
    }

    private static final Map<Room, Room.State> PREV = new IdentityHashMap<>();
    private static final Map<Room, Log> LOGS = new IdentityHashMap<>();
    private static final Set<Room> TOLD = Collections.newSetFromMap(new IdentityHashMap<>());
    private static final List<Pending> pending = new ArrayList<>();
    private static final List<Tag> tags = new ArrayList<>();
    private static final Int2BooleanOpenHashMap gone = new Int2BooleanOpenHashMap();
    private static final IntOpenHashSet killed = new IntOpenHashSet();
    private static int keyLine = NONE, keyStand = NONE, witherDoor = NONE, bloodDoor = NONE;
    private static boolean bloodOpen;

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E1235", "Key Broken Alert", KeyBroken::tick));
        ClientEntityEvents.ENTITY_UNLOAD.register((e, level) -> {
            if (!active()) return;
            try {
                onUnload(e);
            } catch (Throwable t) {
                ErrorReport.send("E1236", "Key Broken Alert", t);
            }
        });
    }

    public static void reset() {
        PREV.clear();
        LOGS.clear();
        TOLD.clear();
        pending.clear();
        tags.clear();
        gone.clear();
        killed.clear();
        keyLine = keyStand = witherDoor = bloodDoor = NONE;
        bloodOpen = false;
    }

    private static boolean active() {
        return DataStore.settings.keyBroken && DataStore.settings.keyBrokenSend && !bloodOpen && DungeonState.isInDungeon() && !DungeonState.isInBoss();
    }

    private static boolean isKey(String n) {
        return n.equals("Wither Key") || n.equals("Blood Key");
    }

    private static void onUnload(Entity e) {
        if (!(e instanceof LivingEntity l)) return;
        if (!(e instanceof ArmorStand)) {
            gone.put(e.getId(), l.isDeadOrDying());
            return;
        }
        Component cn = e.getCustomName();
        if (cn == null) return;
        String n = ChatUtil.stripColor(cn.getString());
        if (isKey(n)) {
            keyStand = PacketClock.ticks();
            return;
        }
        if (n.indexOf('✯') < 0 || !STARRED.matcher(n).matches()) return;
        Room.Tile t = DungeonMap.roomIn(e.getBlockX(), e.getBlockZ());
        if (t == null || t.getOwner() == null) return;
        tags.add(new Tag(e.getId() - (n.contains("Withermancer") ? 3 : 1), t.getOwner(), PacketClock.ticks()));
    }

    public static void onDeathEvent(Entity e) {
        if (e instanceof Player && active()) killed.add(e.getId());
    }

    private static void tick(Minecraft mc) {
        if (mc.level == null || !active()) {
            PREV.clear();
            pending.clear();
            tags.clear();
            gone.clear();
            killed.clear();
            return;
        }
        int now = PacketClock.ticksNow();
        for (Tag t : tags) {
            boolean dead;
            if (gone.containsKey(t.mob)) dead = gone.get(t.mob);
            else if (mc.level.getEntity(t.mob) instanceof LivingEntity m) {
                if (!m.isDeadOrDying() && !killed.contains(t.mob)) continue;
                dead = true;
            } else dead = false;
            if (killed.remove(t.mob)) dead = true;
            Log log = LOGS.computeIfAbsent(t.room, k -> new Log());
            if (dead) log.death = Math.max(log.death, t.at);
            else log.lost = Math.max(log.lost, t.at);
        }
        tags.clear();
        gone.clear();
        for (Room r : Scan.rooms) {
            Room.State st = r.getState();
            Room.State prev = PREV.put(r, st);
            if (prev == null || prev == st || !done(st) || done(prev) || !rush(r) || TOLD.contains(r)) continue;
            pending.add(new Pending(r, now));
        }
        for (Iterator<Pending> it = pending.iterator(); it.hasNext(); ) {
            Pending p = it.next();
            if (!p.in && now - p.at <= ENTER && near(p.room)) p.in = true;
            if (!p.in && now - p.at > ENTER) { it.remove(); continue; }
            if (now - p.at < WAIT) continue;
            it.remove();
            if (TOLD.contains(p.room)) continue;
            String type = type(p.room);
            if (quiet(mc, p, type)) continue;
            TOLD.add(p.room);
            tell(mc, p.room, type);
        }
    }

    private static boolean done(Room.State st) {
        return st == Room.State.CLEARED || st == Room.State.GREEN;
    }

    private static boolean rush(Room r) {
        Room.Type t = r.getType();
        return r.getRushRoom() && t != Room.Type.FAIRY && t != Room.Type.BLOOD && t != Room.Type.ENTRANCE;
    }

    private static boolean near(Room room) {
        Room.Tile t = DungeonMap.roomPlayerIn();
        Room cur = t == null ? null : t.getOwner();
        return cur == room || (cur != null && cur.getType() == Room.Type.FAIRY && BloodRushSplits.touches(cur, room));
    }

    private static String type(Room room) {
        for (Room b : Scan.rooms) {
            if (b.getType() != Room.Type.BLOOD) continue;
            if (BloodRushSplits.touches(room, b)) return "BLOOD";
            for (Room f : Scan.rooms)
                if (f.getType() == Room.Type.FAIRY && BloodRushSplits.touches(f, room) && BloodRushSplits.touches(f, b)) return "BLOOD";
        }
        return "WITHER";
    }

    private static boolean quiet(Minecraft mc, Pending p, String type) {
        int from = p.at - WINDOW;
        if (keyLine >= from || keyStand >= from) return true;
        if (("BLOOD".equals(type) ? bloodDoor : witherDoor) >= from) return true;
        Log log = LOGS.get(p.room);
        if (log == null || log.death < from || log.lost >= from) return true;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof ArmorStand && e.getCustomName() != null && isKey(ChatUtil.stripColor(e.getCustomName().getString()))) return true;
        }
        return false;
    }

    private static String name(Room room) {
        return room.getData() != null ? room.getData().getName() : "Unknown Room";
    }

    private static void tell(Minecraft mc, Room room, String type) {
        String name = name(room);
        ChatUtil.partyChat(">>> " + type + " KEY BROKEN in " + name + " >>>");
        if (DataStore.settings.keyBrokenTitle) title(mc, type, name);
    }

    private static void title(Minecraft mc, String type, String room) {
        Settings s = DataStore.settings;
        String raw = s.keyBrokenTitleText == null ? "" : s.keyBrokenTitleText;
        String text = raw.replace("<type>", type).replace("<room>", room).replace('&', '§');
        if (text.isBlank()) return;
        mc.gui.hud.setTimes(5, Math.max(1, Math.round(s.keyBrokenTitleTime * 20)), 10);
        mc.gui.hud.setSubtitle(Component.empty());
        mc.gui.hud.setTitle(Component.literal(text).withColor(s.keyBrokenTitleColor & 0xFFFFFF));
    }

    public static void onChatMessage(String msg) {
        if (msg == null || (msg.indexOf("Key") < 0 && msg.indexOf("door") < 0 && msg.indexOf("DOOR") < 0 && msg.indexOf("KEY BROKEN") < 0)) return;
        String s = ChatUtil.stripColor(msg);
        if (s.startsWith("Party > ")) {
            receive(s);
            return;
        }
        if (!DungeonState.isInDungeon()) return;
        int t = PacketClock.ticks();
        if (DoorEsp.WITHER_KEY_CLAIM.matcher(s).matches() || DoorEsp.BLOOD_KEY_CLAIM.matcher(s).matches()
                || s.equals("A Wither Key was picked up!") || s.equals("A Blood Key was picked up!")) {
            keyLine = t;
        } else if (s.equals("The BLOOD DOOR has been opened!")) {
            bloodDoor = t;
            bloodOpen = true;
        } else if (DoorEsp.WITHER_DOOR_OPEN.matcher(s).matches()) {
            witherDoor = t;
        }
    }

    private static void receive(String s) {
        if (!DataStore.settings.keyBroken || !DataStore.settings.keyBrokenRecvTitle || s.indexOf(" KEY BROKEN in ") < 0) return;
        Matcher m = RECEIVE.matcher(s);
        if (!m.matches()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && m.group(1).equalsIgnoreCase(mc.player.getGameProfile().name())) return;
        title(mc, m.group(2), m.group(3));
    }
}
