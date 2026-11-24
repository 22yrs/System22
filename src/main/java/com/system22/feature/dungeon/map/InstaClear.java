package com.system22.feature.dungeon.map;

import com.system22.data.DataStore;
import com.system22.util.ChatUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.IdentityHashMap;
import java.util.Map;

public final class InstaClear {

    private InstaClear() {}

    static final long WINDOW_MS = 0;

    private static final class Seen {
        Room.State state;
        long openedAt;
        boolean told;
    }

    private static final Map<Room, Seen> SEEN = new IdentityHashMap<>();

    public static void reset() {
        SEEN.clear();
    }

    static void onMap(long now) {
        if (!DataStore.settings.instaClearNotify) return;
        for (Room room : Scan.rooms) {
            Room.State st = room.getState();
            Seen s = SEEN.computeIfAbsent(room, k -> new Seen());
            Room.State before = s.state;
            s.state = st;
            if (before == null || before == st) continue;
            boolean wasClosed = before == Room.State.UNOPENED || before == Room.State.UNDISCOVERED;
            if (wasClosed && st == Room.State.DISCOVERED) {
                s.openedAt = now;
                continue;
            }
            boolean done = st == Room.State.CLEARED || st == Room.State.GREEN;
            if (!done || s.told || !counts(room)) continue;
            boolean insta = before == Room.State.UNOPENED || (before == Room.State.DISCOVERED && s.openedAt > 0 && now - s.openedAt <= WINDOW_MS);
            if (!insta) continue;
            s.told = true;
            tell(room);
        }
    }

    private static boolean counts(Room room) {
        Room.Type t = room.getType();
        return t == Room.Type.NORMAL || t == Room.Type.CHAMPION || t == Room.Type.RARE;
    }

    private static void tell(Room room) {
        String name = room.getData() != null ? room.getData().getName() : "A room";
        boolean rush = room.getRushRoom();
        ChatUtil.msg("§e" + name + " §7was insta-cleared" + (rush ? " §c(on the Blood Rush, its key may not spawn)" : ""));
        Minecraft mc = Minecraft.getInstance();
        mc.gui.hud.setTimes(5, 40, 10);
        mc.gui.hud.setTitle(Component.literal(""));
        mc.gui.hud.setSubtitle(Component.literal("§e" + name + " §7insta-cleared" + (rush ? " §c- Blood Rush" : "")));
        if (DataStore.settings.instaClearParty) {
            ChatUtil.partyChat(name + " was insta-cleared" + (rush ? " (Blood Rush room, its key may not spawn)" : ""));
        }
    }
}
