package com.system22.feature.dungeon.map;

import java.util.ArrayList;
import java.util.List;

public final class Prince {

    private Prince() {}

    private static boolean legitPrince = true;
    private static boolean cheaterPrince = true;

    public static boolean getLegitPrince()   { return legitPrince; }
    public static boolean getCheaterPrince() { return cheaterPrince; }

    public static void reset() {
        legitPrince = true;
        cheaterPrince = true;
    }

    public static void updatePrince() {
        List<Room> princeRooms = new ArrayList<>();
        for (Room r : Scan.rooms) {
            RoomData d = r.getData();
            if (d != null && d.getPrince()) princeRooms.add(r);
        }

        if (princeRooms.isEmpty() && Scan.loadedAllRooms) {
            cheaterPrince = false;
        }

        int revealed = 0;
        for (Room r : princeRooms) {
            if (r.getState() != Room.State.UNDISCOVERED && r.getState() != Room.State.UNOPENED) revealed++;
        }
        if (revealed > 0) return;

        int notVisible = 0;
        for (Room r : Scan.rooms) {
            if (r.getType() != Room.Type.BLOOD
                    && (r.getState() == Room.State.UNDISCOVERED || r.getState() == Room.State.UNOPENED)) {
                notVisible++;
            }
        }
        if (Scan.loadedAllRooms && notVisible == 0) {
            legitPrince = false;
        }
    }
}
