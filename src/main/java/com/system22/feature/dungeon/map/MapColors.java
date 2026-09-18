package com.system22.feature.dungeon.map;

import com.system22.client.ModKeybinds;
import com.system22.data.DataStore;

public final class MapColors {

    private MapColors() {}

    public static int darker(int argb, float mult) {
        int a = (argb >>> 24) & 0xFF;
        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;
        r = Math.max((int) (r * mult), 0);
        g = Math.max((int) (g * mult), 0);
        b = Math.max((int) (b * mult), 0);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    public static boolean legit() {
        return DataStore.settings.mapLegitMode
                && (!peeking() || DataStore.settings.mapInsightLegit);
    }

    public static boolean peeking() {
        var k = ModKeybinds.MAP_INSIGHT;
        return k != null && k.isDown();
    }

    static int roomColor(Room.Type type) {
        var s = DataStore.settings;
        return switch (type) {
            case BLOOD    -> s.mapBloodRoomColor;
            case NORMAL   -> s.mapNormalRoomColor;
            case PUZZLE   -> s.mapPuzzleRoomColor;
            case CHAMPION -> s.mapChampionRoomColor;
            case TRAP     -> s.mapTrapRoomColor;
            case ENTRANCE -> s.mapEntranceRoomColor;
            case FAIRY    -> s.mapFairyRoomColor;
            case RARE     -> s.mapRareRoomColor;
            case UNKNOWN  -> s.mapUnopenedRoomColor;
        };
    }
}
