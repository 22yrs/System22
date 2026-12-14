package com.system22.feature.dungeon.map;

import com.system22.data.DataStore;
import com.system22.feature.dungeon.SecretsDisplay;
import com.system22.util.ChatUtil;
import com.system22.util.ErrorReport;
import com.system22.util.PacketClock;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;

import java.util.LinkedHashMap;
import java.util.Map;

public final class PartialSecrets {

    private PartialSecrets() {}

    private static final long LEAVE_MS = 500L;
    private static final long SETTLE_MS = 1000L;

    private static final class Visit {
        final Room room;
        long leftMs = -1;
        int entry = -1;
        int last;
        boolean sent;

        Visit(Room room) { this.room = room; }
    }

    private static final Map<RoomData, Visit> visits = new LinkedHashMap<>();
    private static RoomData here;
    private static long readAt;
    private static String lastSent;

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E1239", "Partial Secrets Message", PartialSecrets::tick));
    }

    static void reset() {
        visits.clear();
        here = null;
    }

    private static void tick(Minecraft mc) {
        if (!DataStore.settings.partialSecretsMsg || !DungeonState.isInDungeon() || DungeonState.isInBoss() || DungeonState.hasEnded()) {
            reset();
            return;
        }
        long now = PacketClock.nowMs();
        Room.Tile tile = DungeonMap.roomPlayerIn();
        Room room = tile != null ? tile.getOwner() : null;
        RoomData data = room != null ? room.getData() : null;
        if (data != here) {
            Visit left = visits.get(here);
            if (left != null) left.leftMs = now;
            if (data != null) {
                Visit back = visits.get(data);
                if (back == null || back.sent) visits.put(data, new Visit(room));
                else back.leftMs = -1;
            }
            here = data;
        }
        long at = SecretsDisplay.lastSeenMs();
        if (at != readAt) {
            readAt = at;
            read(now);
        }
        visits.values().removeIf(v -> {
            if (v.leftMs < 0 || now - v.leftMs < LEAVE_MS) return false;
            if (!v.sent) send(v);
            v.sent = true;
            return now - v.leftMs >= SETTLE_MS;
        });
    }

    private static void read(long now) {
        Visit match = null;
        int count = 0;
        for (Visit v : visits.values()) {
            if (v.leftMs >= 0 && now - v.leftMs >= SETTLE_MS || v.room.getData().getSecrets() <= 0) continue;
            int found = SecretsDisplay.getFoundThisRoom(v.room);
            if (found < 0) continue;
            if (match != null) return;
            match = v;
            count = found;
        }
        if (match == null) return;
        if (match.entry < 0) match.entry = count;
        match.last = Math.max(match.last, count);
    }

    private static void send(Visit v) {
        RoomData data = v.room.getData();
        if (v.entry < 0 || v.last <= v.entry || v.last >= data.getSecrets()
                || !InstaClear.counts(v.room) || v.room.getState() == Room.State.GREEN) return;
        String line = data.getName() + ": " + v.last + "/" + data.getSecrets();
        if (line.equals(lastSent)) return;
        lastSent = line;
        ChatUtil.partyChat(line);
    }
}
