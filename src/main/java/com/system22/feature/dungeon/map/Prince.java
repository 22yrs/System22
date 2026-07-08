package com.system22.feature.dungeon.map;

import java.util.ArrayList;
import java.util.List;

/**
 * Tracks whether a Prince room could still be present, used by the score's max-bonus estimate
 * and the map's prince-crown render gating.
 *
 * Ported from Legitcat's {@code Prince}. {@code legitPrince}/{@code cheaterPrince} start true and
 * get cleared once the scan proves no (visible) prince room remains. Recomputed whenever rooms
 * load/update; call {@link #updatePrince()} from {@link Scan} after a scan pass.
 */
public final class Prince {

    private Prince() {}

    private static boolean legitPrince = true;
    private static boolean cheaterPrince = true;
    private static boolean indicatorLatched = false;

    public static boolean getLegitPrince()   { return legitPrince; }
    public static boolean getCheaterPrince() { return cheaterPrince; }

    /**
     * Whether the info-line "P:" indicator should show. Latches once a prince ROOM is actually
     * detected in the scan — the same condition the map crown uses (Room.render) — so the indicator
     * and the crown stay consistent, and a death/respawn re-scan can't transiently drop P for the
     * rest of the run. Unlike {@link #getLegitPrince()}/{@link #getCheaterPrince()} (a "true until
     * proven otherwise" estimate that drives the SCORE math), this only turns on with real evidence
     * and never flickers off mid-run. Cleared by {@link #reset()}.
     */
    public static boolean princeIndicatorShown() {
        if (!indicatorLatched) {
            for (Room r : new ArrayList<>(Scan.rooms)) {
                RoomData d = r.getData();
                if (d != null && d.getPrince()) { indicatorLatched = true; break; }
            }
        }
        return indicatorLatched;
    }

    public static void reset() {
        legitPrince = true;
        cheaterPrince = true;
        indicatorLatched = false;
    }

    public static void updatePrince() {
        List<Room> princeRooms = new ArrayList<>();
        for (Room r : new ArrayList<>(Scan.rooms)) {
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
        for (Room r : new ArrayList<>(Scan.rooms)) {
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
