package com.system22.feature.dungeon.map;

import com.system22.data.DataStore;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

public final class SpecialColumn {

    private SpecialColumn() {}

    private static int column = -1;
    private static int discoveredFullSpecialColumn = 0;
    private static int columnRoomCount = 0;
    private static int discovered1x1s = 0;
    private static Set<Room> opened1x1s = new LinkedHashSet<>();
    private static int updates = 0;

    public static int getColumn() { return column; }
    public static void setColumn(int c) { column = c; }

    public static void reset() {
        updates++;
        column = -1;
        discoveredFullSpecialColumn = 0;
        discovered1x1s = 0;
        columnRoomCount = 0;
        opened1x1s.clear();
    }

    public static int guessVersion() {
        var s = DataStore.settings;
        int v = updates * 31 + DungeonScore.puzzleCount;
        v = v * 31 + s.mapPuzzleRoomColor;
        v = v * 31 + s.mapTrapRoomColor;
        v = v * 31 + s.mapChampionRoomColor;
        v = v * 31 + Float.floatToIntBits(DataStore.settings.mapDarkenMultiplier);
        return v;
    }

    public static void updateSpecialColumn() {
        updates++;
        MapVec2i ms = DungeonMap.getMapSize();
        if (ms == null) return;

        for (int x = 0; x < ms.getX(); x++) {
            for (int z = 0; z < ms.getZ(); z++) {
                Room.Tile tile = Scan.roomsList[MapVec2i.roomListIndex(x, z)];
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

        if (discovered1x1s == DungeonScore.puzzleCount + 2) {
            discoveredFullSpecialColumn = ms.getZ();
        } else if (column != -1) {
            int discovered = ms.getZ();
            for (int z = 0; z < ms.getZ(); z++) {
                Room.Tile tile = Scan.roomsList[MapVec2i.roomListIndex(column - 1, z)];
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

    private static boolean checkRoom(int x, int z) {
        Room.Tile tile = Scan.roomsList[MapVec2i.roomListIndex(x, z)];
        Room owner = tile.getOwner();
        if (owner == null) return false;
        if (owner.getState() == Room.State.UNDISCOVERED) return false;
        return owner.getState() != Room.State.UNOPENED
                || new MapVec2i(x, z).equals(owner.getEntryTile());
    }

    public static int[] roomColorGuess(Room room) {
        int[] guess = guess(room);
        int floor = DungeonState.floorNumber();
        if (floor < 0 || floor > 2) return guess;
        var s = DataStore.settings;
        float dm = DataStore.settings.mapDarkenMultiplier;
        int trap = MapColors.darker(s.mapTrapRoomColor, dm);
        int n = 0;
        for (int c : guess) if (c != trap) guess[n++] = c;
        if (n == 0) return new int[]{ MapColors.darker(s.mapChampionRoomColor, dm), MapColors.darker(s.mapPuzzleRoomColor, dm) };
        return n == guess.length ? guess : Arrays.copyOf(guess, n);
    }

    private static int[] guess(Room room) {
        var s = DataStore.settings;
        float dm = DataStore.settings.mapDarkenMultiplier;
        int puzzle  = MapColors.darker(s.mapPuzzleRoomColor, dm);
        int trap    = MapColors.darker(s.mapTrapRoomColor, dm);
        int champ   = MapColors.darker(s.mapChampionRoomColor, dm);

        int specialColumnRoomCount = (column != -1 && columnRoomCount == 0) ? 1 : columnRoomCount;
        MapVec2i ms = DungeonMap.getMapSize();
        int mapSizeZ = ms != null ? ms.getZ() : 6;
        int pc = DungeonScore.puzzleCount;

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

    private static boolean anyOpened(Predicate<Room> p) {
        for (Room r : opened1x1s) if (p.test(r)) return true;
        return false;
    }
    private static boolean noneOpened(Predicate<Room> p) {
        return !anyOpened(p);
    }
    private static int countOpened(Predicate<Room> p) {
        int n = 0;
        for (Room r : opened1x1s) if (p.test(r)) n++;
        return n;
    }
}
