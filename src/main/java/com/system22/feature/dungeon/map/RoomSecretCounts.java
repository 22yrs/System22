package com.system22.feature.dungeon.map;

import com.system22.data.DataStore;
import com.system22.feature.dungeon.SecretsDisplay;
import com.system22.util.ErrorReport;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;

import java.util.HashMap;
import java.util.Map;

public final class RoomSecretCounts {

    private RoomSecretCounts() {}

    private static final Map<RoomData, Integer> found = new HashMap<>();
    private static RoomData here;
    private static long enteredMs;

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E1249", "Room Secret Counts", RoomSecretCounts::tick));
    }

    static int found(RoomData data) {
        Integer n = found.get(data);
        return n == null ? -1 : n;
    }

    private static void tick(Minecraft mc) {
        if (DataStore.settings.mapRoomText == 0 || !DungeonState.isInDungeon() || DungeonState.isInBoss()) {
            found.clear();
            return;
        }
        Room.Tile tile = DungeonMap.roomPlayerIn();
        Room room = tile != null ? tile.getOwner() : null;
        RoomData data = room != null ? room.getData() : null;
        if (data != here) {
            here = data;
            enteredMs = System.currentTimeMillis();
        }
        if (data == null || data.getSecrets() <= 0 || SecretsDisplay.lastSeenMs() <= enteredMs) return;
        int now = SecretsDisplay.getFoundThisRoom(room);
        if (now >= 0) found.merge(data, now, Math::max);
    }
}
