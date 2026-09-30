package com.system22.feature.dungeon.map;

public record MapVec2i(int x, int z) {

    public int getX() { return x; }
    public int getZ() { return z; }

    public MapVec2i add(MapVec2i o) { return new MapVec2i(x + o.x, z + o.z); }
    public MapVec2i add(int dx, int dz) { return new MapVec2i(x + dx, z + dz); }
    public MapVec2i multiply(int f) { return new MapVec2i(x * f, z * f); }
    public MapVec2i divide(int f) { return new MapVec2i(x / f, z / f); }

    public int mapIndex() { return z * 128 + x; }

    public int roomListIndex() { return x * 6 + z; }

    public int index() { return (x + 201) / 32 * 6 + (z + 201) / 32; }

    public static int mapIndex(int x, int z) { return z * 128 + x; }

    public static int roomListIndex(int x, int z) { return x * 6 + z; }

    // Outside the 6x6 grid (boss, spawn edge) is -1; without the check z past the edge wraps into the next column's room.
    public static int index(int x, int z) {
        if (x < -201 || x > -10 || z < -201 || z > -10) return -1;
        return (x + 201) / 32 * 6 + (z + 201) / 32;
    }

    @Override
    public String toString() {
        return "MapVec2i(" + x + ", " + z + ")";
    }
}
