package com.system22.feature.dungeon.map;

/**
 * 2D integer vector used throughout the dungeon-map decode/render.
 * Ported from Legitcat's Kotlin {@code Vec2i}; the grid/index math that lived in Kotlin
 * extension functions ({@code RoomKt}/{@code Vec2i}) is folded directly into this class.
 */
public final class MapVec2i {

    public final int x;
    public final int z;

    public MapVec2i(int x, int z) {
        this.x = x;
        this.z = z;
    }

    public int getX() { return x; }
    public int getZ() { return z; }

    public MapVec2i add(MapVec2i o) { return new MapVec2i(x + o.x, z + o.z); }
    public MapVec2i add(int dx, int dz) { return new MapVec2i(x + dx, z + dz); }
    public MapVec2i multiply(int f) { return new MapVec2i(x * f, z * f); }
    public MapVec2i multiply(double f) { return new MapVec2i((int)(x * f), (int)(z * f)); }
    public MapVec2i divide(int f) { return new MapVec2i(x / f, z / f); }
    public MapVec2i divide(double f) { return new MapVec2i((int)(x / f), (int)(z / f)); }

    /** Index into the 128x128 map color array. */
    public int mapIndex() { return z * 128 + x; }

    /** Index into Scan.roomsList (6x6 tile grid). */
    public int roomListIndex() { return x * 6 + z; }

    /** Player-room index from world block coords. */
    public int index() { return (x + 201) / 32 * 6 + (z + 201) / 32; }

    /** World block coords -> 6x6 room-tile coords. */
    public MapVec2i roomTilePos() { return this.add(new MapVec2i(201, 201)).divide(32); }

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof MapVec2i v)) return false;
        return x == v.x && z == v.z;
    }

    @Override
    public int hashCode() {
        return Integer.hashCode(x) * 31 + Integer.hashCode(z);
    }

    @Override
    public String toString() {
        return "MapVec2i(" + x + ", " + z + ")";
    }
}
