package com.system22.feature.dungeon.map;

import com.system22.data.DataStore;
import com.system22.util.ErrorReport;

import java.util.ArrayList;
import java.util.List;

final class RoomFit {

    private static final int[][] LINE2 = { {0, 0, 1, 0}, {0, 0, 0, 1} };
    private static final int[][] LINE3 = { {0, 0, 1, 0, 2, 0}, {0, 0, 0, 1, 0, 2} };
    private static final int[][] LINE4 = { {0, 0, 1, 0, 2, 0, 3, 0}, {0, 0, 0, 1, 0, 2, 0, 3} };
    private static final int[][] BOX = { {0, 0, 1, 0, 0, 1, 1, 1} };
    private static final int[][] ELL = {
        {1, 0, 0, 1, 1, 1}, {0, 0, 0, 1, 1, 1}, {0, 0, 1, 0, 1, 1}, {0, 0, 1, 0, 0, 1}
    };

    private RoomFit() {}

    static Room ghost(Room room) {
        try {
            if (DataStore.settings.mapLegitMode) return null;
            RoomData data = room.getData();
            if (data == null) return null;
            Room.Shape shape = data.getShape();
            List<Room.Tile> tiles = room.getTiles();
            if (shape == null || tiles.isEmpty() || tiles.size() >= shape.tileCount) return null;
            int[][] sets = placements(shape);
            if (sets == null) return null;
            MapVec2i ms = DungeonMap.getMapSize();
            if (ms == null) return null;
            int key = key(room, ms);
            if (room.fitKey == key) return room.fitGhost;
            room.fitKey = key;
            room.fitGhost = null;
            int[] cells = solve(room, sets, ms);
            if (cells != null) room.fitGhost = room.makeGhost(cells);
            return room.fitGhost;
        } catch (Throwable t) {
            ErrorReport.send("E1248", "Dungeon Map Partly Scanned Rooms", t);
            return null;
        }
    }

    private static int[][] placements(Room.Shape shape) {
        return switch (shape) {
            case S2x1 -> LINE2;
            case S3x1 -> LINE3;
            case S4x1 -> LINE4;
            case S2x2 -> BOX;
            case SL -> ELL;
            default -> null;
        };
    }

    private static int key(Room room, MapVec2i ms) {
        int h = 17;
        for (int i = 0; i < 36; i++) {
            Room o = Scan.roomsList[i].getOwner();
            h = h * 31 + (o == null ? 0 : System.identityHashCode(o) * 3 + (o.getData() == null ? 1 : 2));
        }
        h = h * 31 + ms.getX() * 7 + ms.getZ();
        return h * 31 + room.getTiles().size();
    }

    private static int cell(Room.Tile t) {
        return (t.getPos().getX() + 185) / 32 * 6 + (t.getPos().getZ() + 185) / 32;
    }

    private static int[] solve(Room room, int[][] sets, MapVec2i ms) {
        int sx = ms.getX(), sz = ms.getZ();
        List<Integer> known = new ArrayList<>();
        for (Room.Tile t : room.getTiles()) known.add(cell(t));
        int[] found = null;
        int count = 0;
        for (int[] set : sets) {
            int n = set.length / 2;
            for (int x = 0; x < sx; x++) {
                for (int z = 0; z < sz; z++) {
                    int[] cells = new int[n];
                    boolean ok = true;
                    for (int i = 0; i < n && ok; i++) {
                        int cx = x + set[2 * i], cz = z + set[2 * i + 1];
                        if (cx >= sx || cz >= sz) { ok = false; break; }
                        cells[i] = cx * 6 + cz;
                        Room owner = Scan.roomsList[cells[i]].getOwner();
                        if (owner != null && owner != room && owner.getData() != null) ok = false;
                    }
                    if (!ok) continue;
                    for (int k : known) {
                        boolean in = false;
                        for (int c : cells) if (c == k) { in = true; break; }
                        if (!in) { ok = false; break; }
                    }
                    if (!ok) continue;
                    if (++count > 1) return null;
                    found = cells;
                }
            }
        }
        if (count != 1) return null;
        for (int c : found) {
            Room owner = Scan.roomsList[c].getOwner();
            if (owner != null && owner != room) return null;
        }
        return found;
    }
}
