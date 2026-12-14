package com.system22.feature.dungeon.map;

import com.system22.data.DataStore;
import com.system22.data.Settings;
import com.system22.util.ChatUtil;
import com.system22.util.ErrorReport;
import com.system22.util.PacketClock;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

public final class InstaClear {

    private InstaClear() {}

    private static final long ENTER_MS = 1000;
    private static final long SPAWN_MS = 3000;
    private static final long OLD_MS = 500;

    private static final Map<Room, Room.State> PREV = new IdentityHashMap<>();
    private static final Set<Room> TOLD = Collections.newSetFromMap(new IdentityHashMap<>());
    private static final Int2LongOpenHashMap SPAWNED = new Int2LongOpenHashMap();
    private static Room cand;
    private static long clearedAt;
    private static boolean entered;
    private static Int2LongOpenHashMap seen = new Int2LongOpenHashMap();
    private static Int2LongOpenHashMap next = new Int2LongOpenHashMap();

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E1222", "Instaclear Notifier", InstaClear::tick));
    }

    public static void reset() {
        PREV.clear();
        TOLD.clear();
        seen.clear();
        SPAWNED.clear();
        cand = null;
    }

    private static void tick(Minecraft mc) {
        if (!DataStore.settings.instaClearNotify || mc.level == null || !DungeonState.isInDungeon() || DungeonState.isInBoss()) {
            PREV.clear();
            seen.clear();
            SPAWNED.clear();
            cand = null;
            return;
        }
        long now = PacketClock.nowMs();
        track(mc, now);
        for (Room r : Scan.rooms) {
            Room.State st = r.getState();
            Room.State prev = PREV.put(r, st);
            if (prev == null || prev == st || !done(st) || done(prev)) continue;
            if (!counts(r) || TOLD.contains(r) || hadMobs(r, now) || hasMobs(mc, r, now)) continue;
            cand = r;
            clearedAt = now;
            entered = false;
        }
        if (cand == null) return;
        if (now - clearedAt > SPAWN_MS) {
            cand = null;
            return;
        }
        Room.Tile tile = DungeonMap.roomPlayerIn();
        if (tile != null && tile.getOwner() == cand && now - clearedAt <= ENTER_MS) entered = true;
        if (!entered || !hasMobs(mc, cand, -1)) return;
        Room r = cand;
        cand = null;
        TOLD.add(r);
        tell(mc, r);
    }

    static boolean counts(Room room) {
        Room.Type t = room.getType();
        return t == Room.Type.NORMAL || t == Room.Type.CHAMPION || t == Room.Type.RARE;
    }

    private static boolean done(Room.State st) {
        return st == Room.State.CLEARED || st == Room.State.GREEN;
    }

    private static void track(Minecraft mc, long now) {
        next.clear();
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof Enemy || fake(mc, e)) || !e.isAlive()) continue;
            if (!seen.containsKey(e.getId())) SPAWNED.putIfAbsent(MapVec2i.index(e.getBlockX(), e.getBlockZ()), now);
            next.put(e.getId(), seen.getOrDefault(e.getId(), now));
        }
        Int2LongOpenHashMap t = seen;
        seen = next;
        next = t;
    }

    private static boolean hadMobs(Room room, long now) {
        for (Room.Tile t : room.getTiles()) {
            long at = SPAWNED.getOrDefault(MapVec2i.index(t.getPos().getX(), t.getPos().getZ()), now);
            if (now - at >= OLD_MS) return true;
        }
        return false;
    }

    private static boolean hasMobs(Minecraft mc, Room room, long oldAt) {
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof Enemy || fake(mc, e)) || !e.isAlive()) continue;
            if (oldAt >= 0 && oldAt - seen.getOrDefault(e.getId(), oldAt) < OLD_MS) continue;
            Room.Tile t = DungeonMap.roomIn(e.getBlockX(), e.getBlockZ());
            if (t != null && t.getOwner() == room) return true;
        }
        return false;
    }

    private static boolean fake(Minecraft mc, Entity e) {
        return e instanceof Player p && p != mc.player && p.getUUID().version() == 2 && !"Skeletor Prime".equals(p.getGameProfile().name());
    }

    private static String fill(String raw, String room) {
        return (raw == null ? "" : raw).replace("<room>", room).replace('&', '§');
    }

    private static void tell(Minecraft mc, Room room) {
        Settings s = DataStore.settings;
        String name = room.getData() != null ? room.getData().getName() : "A room";
        boolean rush = room.getRushRoom();
        String chat = fill(s.instaClearChatText, name);
        if (s.instaClearChat && !chat.isBlank()) {
            MutableComponent line = Component.literal(ChatUtil.prefix()).append(Component.literal(chat).withColor(s.instaClearChatColor & 0xFFFFFF));
            if (rush) line.append(Component.literal(" §c(on the Blood Rush, its key may not spawn)"));
            ChatUtil.send(line);
        }
        String title = fill(s.instaClearTitleText, name);
        if (s.instaClearTitle && !title.isBlank()) {
            mc.gui.hud.setTimes(5, Math.max(1, Math.round(s.instaClearTitleTime * 20)), 10);
            mc.gui.hud.setSubtitle(Component.literal(rush ? "§cBlood Rush" : ""));
            mc.gui.hud.setTitle(Component.literal(title).withColor(s.instaClearTitleColor & 0xFFFFFF));
        }
        if (s.instaClearParty) {
            ChatUtil.partyChat(name + " was instacleared" + (rush ? " (Blood Rush room, its key may not spawn)" : ""));
        }
    }
}
