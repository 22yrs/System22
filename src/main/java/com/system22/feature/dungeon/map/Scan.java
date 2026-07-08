package com.system22.feature.dungeon.map;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * World block-scan for the dungeon map: computes each room's "core" hash from its block columns,
 * looks it up in {@link RoomData} (rooms.json) to attach name/secrets/shape, and detects room
 * rotation (geometric for multi-tile rooms; clay-block scan for 1x1 / Fairy).
 *
 * Ported from Legitcat's {@code Scan} (its Kotlin and the world {@code scanDoors} failed to
 * decompile cleanly). World door scanning is omitted — doors already come from the map packet in
 * {@link DungeonMap}; this scanner only enriches rooms with database data + rotation.
 *
 * Also holds the decoded map state (rooms, doors, 6x6 tile grid) shared with {@link DungeonMap}.
 */
public final class Scan {

    private Scan() {}

    /** Top-left world corner of the 6x6 room grid. */
    public static final MapVec2i topLeftRoom = new MapVec2i(-185, -185);

    /** Flat 6x6 grid of tiles (index = x*6 + z). Entries' owner is null until claimed. */
    public static Room.Tile[] roomsList = newRoomsList();

    public static final Set<Room> rooms = Collections.synchronizedSet(new LinkedHashSet<>());
    public static final List<Door> doors = Collections.synchronizedList(new ArrayList<>());

    public static boolean loadedAllRooms = false;
    public static Room blood = null;
    public static int allSecrets = 0;
    public static List<Room> puzzles = new ArrayList<>();
    /** World pos of the detected mimic trapped-chest (set by {@link Mimic}); null if none. */
    public static BlockPos chest = null;

    private static boolean shouldScan = false;

    /** Blocks excluded from the core hash (they vary run-to-run). */
    private static final Block[] BLACKLISTED = { Blocks.CHEST, Blocks.TRAPPED_CHEST };

    public static void setBlood(Room r) { blood = r; }
    public static void setShouldScan(boolean b) { shouldScan = b; }

    public static void register() {
        ClientChunkEvents.CHUNK_LOAD.register((world, chunk) -> {
            if (DungeonState.isInDungeon()) shouldScan = true;
        });
        ClientTickEvents.END_WORLD_TICK.register(world -> {
            if (shouldScan) {
                shouldScan = false;
                try {
                    scan(world);
                } catch (Throwable ignored) {}
            }
        });
    }

    private static Room.Tile[] newRoomsList() {
        Room.Tile[] arr = new Room.Tile[36];
        for (int i = 0; i < 36; i++) {
            int x = i / 6, z = i % 6;
            arr[i] = new Room.Tile(null, topLeftRoom.add(x * 32, z * 32));
        }
        return arr;
    }

    /** Clear all decoded state (world change / disconnect / new dungeon). */
    public static void reset() {
        rooms.clear();
        doors.clear();
        roomsList = newRoomsList();
        loadedAllRooms = false;
        blood = null;
        allSecrets = 0;
        puzzles = new ArrayList<>();
        chest = null;
        shouldScan = false;
    }


    public static void scan(Level world) {
        if (!DungeonState.isInDungeon()) return;
        if (!DungeonMap.anyFeatureEnabled()) return;
        if (!RoomData.isLoaded()) RoomData.loadRoomData();

        if (loadedAllRooms) {
            scanWorldDoors(world);
            recomputeSecrets();
            return;
        }

        scanRooms(world);

        List<Room> puz = new ArrayList<>();
        for (Room r : new ArrayList<>(rooms)) if (r.getType() == Room.Type.PUZZLE) puz.add(r);
        puzzles = puz;

        scanRoomRotations(world);
        scanWorldDoors(world);

        MapVec2i ms = DungeonMap.getMapSize();
        if (ms != null) {
            int zMax = SpecialColumn.getColumn() != -1 ? ms.getZ() - 1 : ms.getZ();
            boolean all = true;
            outer:
            for (int x = 0; x < ms.getX(); x++) {
                for (int z = 0; z < zMax; z++) {
                    Room.Tile t = roomsList[new MapVec2i(x, z).roomListIndex()];
                    Room owner = t.getOwner();
                    if (owner == null || owner.getData() == null || owner.getRotation() == Room.Rotation.NONE) {
                        all = false;
                        break outer;
                    }
                }
            }
            loadedAllRooms = all;
        }

        recomputeSecrets();
        Prince.updatePrince();
    }

    private static void recomputeSecrets() {
        int total = 0;
        for (Room r : new ArrayList<>(rooms)) {
            RoomData d = r.getData();
            if (d != null) total += d.getSecrets();
        }
        allSecrets = total;
    }


    /** First non-air, non-barrier block Y from the top of the column; null if barrier-capped. */
    private static Integer getTopY(ChunkAccess chunk, MapVec2i pos) {
        int height = 0;
        for (int y = 160; y > 10; y--) {
            Block block = chunk.getBlockState(new BlockPos(pos.getX() & 0xF, y, pos.getZ() & 0xF)).getBlock();
            if (block == Blocks.VOID_AIR) return null;
            if (block == Blocks.AIR) continue;
            height = y;
            break;
        }
        return height;
    }

    /** First non-barrier, non-air block Y from the bottom of the column; null if none. */
    private static Integer getBottomY(ChunkAccess chunk, MapVec2i pos) {
        for (int y = 0; y < 161; y++) {
            Block block = chunk.getBlockState(new BlockPos(pos.getX() & 0xF, y, pos.getZ() & 0xF)).getBlock();
            if (block == Blocks.VOID_AIR || block == Blocks.AIR) continue;
            return y;
        }
        return null;
    }

    /** Compute {coreHash, height} for the room column at {@code pos}, or null. */
    private static int[] calculateCore(ChunkAccess chunk, MapVec2i pos) {
        StringBuilder sb = new StringBuilder(150);
        Integer top = getTopY(chunk, pos);
        if (top == null) return null;
        int height = top;
        int scanHeight = Math.max(11, Math.min(140, height));
        sb.append(140 - scanHeight);
        int bedrock = 0;
        for (int y = scanHeight; y > 11; y--) {
            Block block = chunk.getBlockState(new BlockPos(pos.getX() & 0xF, y, pos.getZ() & 0xF)).getBlock();
            if (bedrock >= 2 && block == Blocks.AIR) {
                int n = y - 11;
                char[] arr = new char[n];
                java.util.Arrays.fill(arr, 'a');
                sb.append(arr);
            }
            if (block == Blocks.BEDROCK) {
                bedrock++;
            } else {
                bedrock = 0;
                boolean black = false;
                for (Block b : BLACKLISTED) if (b == block) { black = true; break; }
                if (black) continue;
            }
            String path = BuiltInRegistries.BLOCK.getKey(block).getPath();
            if (path.isEmpty()) continue;
            sb.append(Character.toLowerCase(path.charAt(0)));
        }
        return new int[]{ sb.toString().hashCode(), height };
    }


    private static void scanRooms(Level world) {
        for (int x = 0; x < 6; x++) {
            for (int z = 0; z < 6; z++) {
                MapVec2i place = new MapVec2i(x, z);
                MapVec2i curr = topLeftRoom.add(new MapVec2i(x, z).multiply(32));

                ChunkAccess chunk = world.getChunkSource()
                        .getChunk(curr.getX() >> 4, curr.getZ() >> 4, ChunkStatus.FULL, false);
                if (chunk == null) continue;

                int[] core = calculateCore(chunk, curr);
                if (core == null) continue;
                int coreHash = core[0];
                int height = core[1];
                if (coreHash == 48696) continue;

                RoomData rd = RoomData.getRoomData(coreHash);
                if (rd == null) continue;

                Room found = null;
                for (Room r : new ArrayList<>(rooms)) {
                    RoomData d = r.getData();
                    if (d != null && rd.getName().equals(d.getName())) { found = r; break; }
                }
                if (found != null) {
                    boolean already = false;
                    for (Room.Tile t : found.getTiles()) if (t.getPos().equals(curr)) { already = true; break; }
                    if (already) continue;
                }

                Integer bottom = getBottomY(chunk, curr);
                if (bottom == null) continue;
                int bottomY = bottom;

                Room mapItemRoom = roomsList[place.roomListIndex()].getOwner();
                if (mapItemRoom != null) {
                    if (mapItemRoom == found) continue;
                    if (found != null && mapItemRoom.getTiles().size() == 1) {
                        rooms.remove(mapItemRoom);
                        found.getDoors().addAll(mapItemRoom.getDoors());
                        Room.Tile tile = found.roomTile(curr);
                        final Room old = mapItemRoom;
                        for (Door door : new ArrayList<>(doors)) {
                            boolean refersOld = false;
                            for (Room.Tile dt : door.getRooms()) if (dt.getOwner() == old) { refersOld = true; break; }
                            if (!refersOld) continue;
                            door.getRooms().removeIf(dt -> dt.getOwner() == old);
                            if (tile != null) door.getRooms().add(tile);
                        }
                        continue;
                    }
                    mapItemRoom.setData(rd);
                    mapItemRoom.setType(rd.getType());
                    mapItemRoom.setShape(rd.getShape());
                    mapItemRoom.setHeight(height);
                    mapItemRoom.setFloorHeight(bottomY);
                    continue;
                }

                if (found == null) {
                    found = new Room(rd, height, bottomY);
                    rooms.add(found);
                }
                found.roomTile(curr);
            }
        }
    }


    /**
     * World block-scan for doors, ported from Legitcat's {@code Scan.scanDoors}. The map packet only
     * reveals doors for areas you've actually explored, so in cheater mode (and before discovery) the
     * doors to still-hidden rooms never appear. This reads the door block in-world to fill them in.
     *
     * Door positions match the packet decoder's convention exactly, so a world-scanned door and a
     * packet door at the same spot share one {@link Door} (the existing-door check dedupes them).
     */
    private static void scanWorldDoors(Level world) {
        for (int a = 0; a < 6; a++) {
            for (int b = 0; b < 5; b++) {
                MapVec2i goingRight = new MapVec2i(topLeftRoom.getX() + a * 32, topLeftRoom.getZ() + 16 + 32 * b);
                handleWorldDoor(world, goingRight,
                        roomsList[new MapVec2i(a, b).roomListIndex()],
                        roomsList[new MapVec2i(a, b + 1).roomListIndex()]);

                MapVec2i goingDown = new MapVec2i(goingRight.getZ(), goingRight.getX());
                handleWorldDoor(world, goingDown,
                        roomsList[new MapVec2i(b, a).roomListIndex()],
                        roomsList[new MapVec2i(b + 1, a).roomListIndex()]);
            }
        }
    }

    private static void handleWorldDoor(Level world, MapVec2i pos, Room.Tile t1, Room.Tile t2) {
        Room r1 = t1 != null ? t1.getOwner() : null;
        Room r2 = t2 != null ? t2.getOwner() : null;
        if (r1 == null || r2 == null) return;

        for (Door d : new ArrayList<>(doors)) if (pos.equals(d.getPos())) return;

        ChunkAccess chunk = world.getChunkSource()
                .getChunk(pos.getX() >> 4, pos.getZ() >> 4, ChunkStatus.FULL, false);
        if (chunk == null) return;
        Integer top = getTopY(chunk, pos);
        if (top == null) return;
        int height = top;

        List<Room.Tile> tiles = new ArrayList<>();
        tiles.add(t1);
        tiles.add(t2);

        if (height == 73 || height == 81) {
            Block block = world.getBlockState(new BlockPos(pos.getX(), 69, pos.getZ())).getBlock();
            Door.Type type;
            if (block == Blocks.COAL_BLOCK) {
                r1.setRushRoom(true);
                r2.setRushRoom(true);
                type = Door.Type.WITHER;
            } else if (block == Blocks.RED_TERRACOTTA) {
                type = Door.Type.BLOOD;
            } else {
                type = Door.Type.NORMAL;
            }
            doors.add(new Door(pos, type, tiles));
        } else if (height > 73 && (r1.getType() == Room.Type.ENTRANCE || r2.getType() == Room.Type.ENTRANCE)) {
            doors.add(new Door(pos, Door.Type.NORMAL, tiles));
        }
    }

    private static void scanRoomRotations(Level level) {
        for (Room room : new ArrayList<>(rooms)) {
            if (room.getData() == null) continue;
            if (room.getRotation() != Room.Rotation.NONE) continue;
            updateRotation(level, room);
        }
    }

    /** Geometric rotation from a multi-tile room's shape; sets clayPos + rotation. */
    public static boolean updateRotationOffShape(Room room) {
        if (room.getShape() == Room.Shape.S1x1
                || room.getTiles().size() != room.getShape().tileCount) {
            return false;
        }
        Room.Tile topLeft = null, bottomRight = null;
        int minKey = Integer.MAX_VALUE, maxKey = Integer.MIN_VALUE;
        for (Room.Tile t : room.getTiles()) {
            int k = t.getPos().getX() * 1000 + t.getPos().getZ();
            if (k < minKey) { minKey = k; topLeft = t; }
            if (k > maxKey) { maxKey = k; bottomRight = t; }
        }
        if (topLeft == null || bottomRight == null) return false;

        if (room.getShape() == Room.Shape.SL) {
            Room.Tile other = null;
            for (Room.Tile t : room.getTiles()) if (t != topLeft && t != bottomRight) { other = t; break; }
            if (other == null) return false;
            if (topLeft.getPos().getX() == bottomRight.getPos().getX()) {
                room.setClayPos(new BlockPos(other.getPos().getX() - 15, 0, topLeft.getPos().getZ() + 15));
                room.setRotation(Room.Rotation.EAST);
            } else if (topLeft.getPos().getZ() == bottomRight.getPos().getZ()) {
                room.setClayPos(new BlockPos(bottomRight.getPos().getX() + 15, 0, bottomRight.getPos().getZ() - 15));
                room.setRotation(Room.Rotation.WEST);
            } else if (other.getPos().getX() == topLeft.getPos().getX()) {
                room.setClayPos(new BlockPos(topLeft.getPos().getX() - 15, 0, topLeft.getPos().getZ() - 15));
                room.setRotation(Room.Rotation.SOUTH);
            } else {
                room.setClayPos(new BlockPos(bottomRight.getPos().getX() + 15, 0, bottomRight.getPos().getZ() + 15));
                room.setRotation(Room.Rotation.NORTH);
            }
        } else if (topLeft.getPos().getX() == bottomRight.getPos().getX()) {
            room.setClayPos(new BlockPos(topLeft.getPos().getX() + 15, 0, topLeft.getPos().getZ() - 15));
            room.setRotation(Room.Rotation.WEST);
        } else {
            room.setClayPos(new BlockPos(topLeft.getPos().getX() - 15, 0, topLeft.getPos().getZ() - 15));
            room.setRotation(Room.Rotation.SOUTH);
        }
        return true;
    }

    /** World rotation detection (1x1 / Fairy via clay-block scan); falls back to geometry. */
    private static boolean updateRotation(Level level, Room room) {
        if (room.getData() == null) return false;
        if (updateRotationOffShape(room)) return true;
        if (room.getHeight() == null) return false;

        if ("Fairy".equals(room.getData().getName())) {
            if (room.getTiles().isEmpty()) return false;
            Room.Tile tile = room.getTiles().get(0);
            room.setClayPos(new BlockPos(tile.getPos().getX() - 15, room.getHeight(), tile.getPos().getZ() - 15));
            room.setRotation(Room.Rotation.SOUTH);
            return true;
        }
        if (room.getShape() == Room.Shape.S4x1 && room.getTiles().size() != 4) return false;

        Room.Rotation[] candidates = { Room.Rotation.NORTH, Room.Rotation.SOUTH, Room.Rotation.WEST, Room.Rotation.EAST };
        for (Room.Rotation rotation : candidates) {
            BlockPos clay = null;
            for (Room.Tile tile : room.getTiles()) {
                BlockPos bp = new BlockPos(
                        tile.getPos().getX() + rotation.pos.getX(),
                        room.getHeight(),
                        tile.getPos().getZ() + rotation.pos.getZ());
                if (level.getBlockState(bp).getBlock() != Blocks.BLUE_TERRACOTTA) continue;
                if (room.getTiles().size() == 1) { clay = bp; break; }
                boolean ok = true;
                for (Direction facing : Direction.Plane.HORIZONTAL) {
                    int dx = facing.getAxis() == Direction.Axis.X ? facing.getStepX() : 0;
                    int dz = facing.getAxis() == Direction.Axis.Z ? facing.getStepZ() : 0;
                    Block nb = level.getBlockState(bp.offset(dx, 0, dz)).getBlock();
                    if (nb != Blocks.AIR && nb != Blocks.BLUE_TERRACOTTA) { ok = false; break; }
                }
                if (ok) { clay = bp; break; }
            }
            if (clay != null) {
                room.setClayPos(clay);
                room.setRotation(rotation);
                return true;
            }
        }
        room.setRotation(Room.Rotation.NONE);
        return false;
    }
}
