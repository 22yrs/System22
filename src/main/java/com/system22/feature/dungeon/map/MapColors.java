package com.system22.feature.dungeon.map;

import com.system22.data.DataStore;

/**
 * Color helpers for the dungeon map. Colors are stored as ARGB ints in
 * {@link com.system22.data.Settings} (the source mod used java.awt.Color); this mirrors
 * Legitcat's {@code UtilsKt.darker} and the {@code CMap} color getters.
 */
public final class MapColors {

    private MapColors() {}

    /** Darken RGB by {@code mult} (0..1), keeping alpha. Mirrors UtilsKt.darker. */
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

    /**
     * "Legit mode" — in the source this also considered an active solo-clear; that feature
     * isn't ported, so it reduces to the user's Legit Mode toggle. Holding the HUD-Insight
     * keybind temporarily reveals the cheater map (mirrors Legitcat's "Hud Insight").
     */
    public static boolean legit() {
        return DataStore.settings.mapLegitMode
                && (!peeking() || DataStore.settings.mapInsightLegit);
    }

    /**
     * True while the "Map HUD Insight" keybind is held. Reveals the cheater map + player names,
     * and keeps the map on-screen during the boss (with names still hidden, like the source).
     */
    public static boolean peeking() {
        var k = com.system22.client.ModKeybinds.MAP_INSIGHT;
        return k != null && k.isDown();
    }

    public static float darkenMultiplier() {
        return DataStore.settings.mapDarkenMultiplier;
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
