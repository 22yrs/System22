package com.system22.feature.dungeon.map;

import com.system22.data.DataStore;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Tracks the "special column" — the column of 1x1 rooms whose contents (puzzle/trap/champion) are
 * inferred from the surrounding layout on 6-wide floors, so hidden 1x1s can be color-guessed before
 * they're opened.
 *
 * Ported from Legitcat's {@code SpecialColumn}. Puzzle count comes from {@link DungeonScore}
 * (the tab-list stat), replacing the source's {@code Scoreboard.getStats().getPuzzleCount()}.
 */
public final class SpecialColumn {

    private SpecialColumn() {}

    private static int column = -1;
    private static int discoveredFullSpecialColumn = 0;
    private static int columnRoomCount = 0;
    private static int discovered1x1s = 0;
    private static Set<Room> opened1x1s = new LinkedHashSet<>();

    public static int getColumn() { return column; }
    public static void setColumn(int c) { column = c; }
    public static int getDiscoveredFullSpecialColumn() { return discoveredFullSpecialColumn; }
    public static int getDiscovered1x1s() { return discovered1x1s; }
    public static Set<Room> getOpened1x1s() { return opened1x1s; }

    public static void reset() {
        column = -1;
        discoveredFullSpecialColumn = 0;
        discovered1x1s = 0;
        columnRoomCount = 0;
        opened1x1s.clear();
    }

    private static int puzzleCount() { return DungeonScore.puzzleCount; }

    public static void updateSpecialColumn() {
        MapVec2i ms = DungeonMap.getMapSize();
        if (ms == null) return;

        for (int x = 0; x < ms.getX(); x++) {
            for (int z = 0; z < ms.getZ(); z++) {
                Room.Tile tile = Scan.roomsList[new MapVec2i(x, z).roomListIndex()];
                Room owner = tile.getOwner();
                if (owner == null || owner.getTiles().size() != 1
                        || owner.getType() == Room.Type.BLOOD || owner.getType() == Room.Type.ENTRANCE) {
                    continue;
                }
                if (owner.getState() == Room.State.UNOPENED) {
                    if (x == column) {
                        if (owner.isKnown1x1()) continue;
                        owner.setKnown1x1(true);
                        discovered1x1s++;
                        columnRoomCount++;
                        continue;
                    }
                    boolean horizOk =
                            ((x == ms.getX() - 1 || x + 1 == column || checkRoom(x + 1, z))
                             && (x == 0 || checkRoom(x - 1, z)));
                    boolean vertOk =
                            ((z == ms.getZ() - 1 || checkRoom(x, z + 1))
                             && (z == 0 || checkRoom(x, z - 1)));
                    if (!horizOk || !vertOk || owner.isKnown1x1()) continue;
                    owner.setKnown1x1(true);
                    discovered1x1s++;
                } else {
                    if (owner.getState() == Room.State.UNDISCOVERED) continue;
                    if (owner.getType() != Room.Type.CHAMPION && owner.getType() != Room.Type.TRAP
                            && owner.getType() != Room.Type.PUZZLE) continue;
                    opened1x1s.add(owner);
                }
            }
        }

        if (discovered1x1s == puzzleCount() + 2) {
            discoveredFullSpecialColumn = ms.getZ();
        } else if (column != -1) {
            int discovered = ms.getZ();
            for (int z = 0; z < ms.getZ(); z++) {
                Room.Tile tile = Scan.roomsList[new MapVec2i(column - 1, z).roomListIndex()];
                Room owner = tile.getOwner();
                if (owner == null || owner.isKnown1x1()) continue;
                boolean isHiddenColumnRoom =
                        ((owner.getState() == Room.State.UNOPENED && owner.getType() != Room.Type.BLOOD)
                         || owner.getState() == Room.State.UNDISCOVERED);
                if (!isHiddenColumnRoom) continue;
                discovered--;
            }
            discoveredFullSpecialColumn = discovered;
        }
    }

    /** A neighbor is "checked" if it's opened, or an unopened room whose entry tile is this cell. */
    private static boolean checkRoom(int x, int z) {
        Room.Tile tile = Scan.roomsList[new MapVec2i(x, z).roomListIndex()];
        Room owner = tile.getOwner();
        if (owner == null) return false;
        if (owner.getState() == Room.State.UNDISCOVERED) return false;
        return owner.getState() != Room.State.UNOPENED
                || new MapVec2i(x, z).equals(owner.getEntryTile());
    }

    /**
     * Guess the color(s) for an unopened known-1x1 in the special column, inferring puzzle/trap/
     * champion from what's already been revealed. Returns ARGB ints (darkened).
     */
    public static int[] roomColorGuess(Room room) {
        var s = DataStore.settings;
        float dm = MapColors.darkenMultiplier();
        int puzzle  = MapColors.darker(s.mapPuzzleRoomColor, dm);
        int trap    = MapColors.darker(s.mapTrapRoomColor, dm);
        int champ   = MapColors.darker(s.mapChampionRoomColor, dm);

        int specialColumnRoomCount = (column != -1 && columnRoomCount == 0) ? 1 : columnRoomCount;
        MapVec2i ms = DungeonMap.getMapSize();
        int mapSizeZ = ms != null ? ms.getZ() : 6;
        int pc = puzzleCount();

        if (room.getSpecialTile()) {
            int specialSize = mapSizeZ - discoveredFullSpecialColumn + specialColumnRoomCount;
            if (specialSize <= pc || discovered1x1s - specialColumnRoomCount >= 2) {
                return new int[]{ puzzle };
            }
            if (anyOpened(r -> r.getType() == Room.Type.TRAP && !r.getSpecialTile())) {
                return new int[]{ puzzle };
            }
            if (specialSize == pc + 1) return new int[]{ trap, puzzle };
            if (discovered1x1s - specialColumnRoomCount == 1) return new int[]{ trap, puzzle };
            if (anyOpened(r -> r.getType() == Room.Type.CHAMPION)) return new int[]{ champ, trap };
            return new int[]{ champ, trap, puzzle };
        }

        int nonspecialPuzzles = countOpened(r -> r.getType() == Room.Type.PUZZLE && !r.getSpecialTile());
        int totalPuzzles = specialColumnRoomCount + nonspecialPuzzles;
        if (totalPuzzles == pc) {
            if (anyOpened(r -> r.getType() == Room.Type.TRAP)) return new int[]{ champ };
            if (anyOpened(r -> r.getType() == Room.Type.CHAMPION)) return new int[]{ trap };
            return new int[]{ champ, trap };
        }
        if (!room.getSpecialTile() && specialColumnRoomCount == pc + 1) {
            return new int[]{ champ };
        }
        int champOrTrap = countOpened(r -> r.getType() == Room.Type.CHAMPION || r.getType() == Room.Type.TRAP);
        if (champOrTrap == 2) return new int[]{ puzzle };
        if (opened1x1s.size() == pc + 1) {
            if (noneOpened(r -> r.getType() == Room.Type.TRAP)) return new int[]{ trap };
            if (noneOpened(r -> r.getType() == Room.Type.CHAMPION)) return new int[]{ champ };
        }
        List<Integer> result = new ArrayList<>();
        result.add(puzzle);
        if (noneOpened(r -> r.getType() == Room.Type.TRAP)) result.add(trap);
        if (noneOpened(r -> r.getType() == Room.Type.CHAMPION)) result.add(champ);
        int[] arr = new int[result.size()];
        for (int i = 0; i < arr.length; i++) arr[i] = result.get(i);
        return arr;
    }

    private static boolean anyOpened(java.util.function.Predicate<Room> p) {
        for (Room r : opened1x1s) if (p.test(r)) return true;
        return false;
    }
    private static boolean noneOpened(java.util.function.Predicate<Room> p) {
        return !anyOpened(p);
    }
    private static int countOpened(java.util.function.Predicate<Room> p) {
        int n = 0;
        for (Room r : opened1x1s) if (p.test(r)) n++;
        return n;
    }
}
