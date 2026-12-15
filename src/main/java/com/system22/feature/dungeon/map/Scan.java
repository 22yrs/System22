package com.system22.feature.dungeon.map;

import com.system22.data.DataStore;
import com.system22.util.ErrorReport;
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
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class Scan {

    private Scan() {}

    public static final MapVec2i topLeftRoom = new MapVec2i(-185, -185);

    private static final int EMPTY_COLUMN_HASH = "129".hashCode();

    public static Room.Tile[] roomsList = newRoomsList();

    public static final Set<Room> rooms = new LinkedHashSet<>();
    public static final List<Door> doors = new ArrayList<>();
    private static final Set<MapVec2i> doorPositions = new HashSet<>();

    public static void addDoor(Door door) {
        doors.add(door);
        doorPositions.add(door.getPos());
    }

    public static boolean hasDoorAt(MapVec2i pos) {
        return doorPositions.contains(pos);
    }

    public static boolean loadedAllRooms = false;
    public static Room blood = null;
    public static int allSecrets = 0;
    public static List<Room> puzzles = new ArrayList<>();
    public static BlockPos mimicChest = null;

    private static boolean shouldScan = false;
    private static final Map<Integer, String> unknownTiles = new HashMap<>();

    private static final Block[] BLACKLISTED = { Blocks.CHEST, Blocks.TRAPPED_CHEST };

    public static void setBlood(Room r) { blood = r; }

    static void requestScan() { shouldScan = true; }

    public static void register() {
        ClientChunkEvents.CHUNK_LOAD.register((world, chunk) -> ErrorReport.run("E1201", "Dungeon Room Scan", () -> {
            if (DungeonMap.anyFeatureEnabled() && DungeonState.isInDungeon()) shouldScan = true;
        }));
        ClientTickEvents.END_LEVEL_TICK.register(world -> {
            if (shouldScan) {
                shouldScan = false;
                try {
                    scan(world);
                } catch (Throwable t) {
                    ErrorReport.send("E202", "Dungeon Room Scan", t);
                }
            }
            ErrorReport.run("E209", "Dungeon Map Check", DungeonMap::checkHealth);
            ErrorReport.run("E1202", "Dungeon Map", () -> {
                if (!DungeonState.hasStarted() && DataStore.settings.mapEnabled && !rooms.isEmpty()) {
                    Room.Tile t = DungeonMap.roomPlayerIn();
                    if (t != null && t.getOwner() != null) t.getOwner().setPrevisited(true);
                }
            });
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

    public static void reset() {
        unknownTiles.forEach((i, detail) -> {
            Room owner = roomsList[i].getOwner();
            if (owner != null && owner.getData() == null)
                ErrorReport.textMissed("E1005", "Dungeon Room Scan", detail + ", still unnamed on the map at the run end");
        });
        rooms.clear();
        doors.clear();
        doorPositions.clear();
        roomsList = newRoomsList();
        loadedAllRooms = false;
        blood = null;
        allSecrets = 0;
        puzzles = new ArrayList<>();
        mimicChest = null;
        shouldScan = false;
        unknownTiles.clear();
    }

    public static void scan(Level world) {
        if (!DungeonState.isInDungeon() || DungeonState.hasEnded()) return;
        if (!DungeonMap.anyFeatureEnabled()) return;
        if (!RoomData.isLoaded()) RoomData.loadRoomData();

        if (loadedAllRooms) {
            scanWorldDoors(world);
            recomputeSecrets();
            return;
        }

        scanRooms(world);

        List<Room> puz = new ArrayList<>();
        for (Room r : rooms) if (r.getType() == Room.Type.PUZZLE) puz.add(r);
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
                    Room.Tile t = roomsList[MapVec2i.roomListIndex(x, z)];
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
        for (Room r : rooms) {
            RoomData d = r.getData();
            if (d != null) total += d.getSecrets();
        }
        allSecrets = total;
    }

    private static int getTopY(ChunkAccess chunk, MapVec2i pos, BlockPos.MutableBlockPos cursor) {
        for (int y = 160; y > 10; y--) {
            Block block = chunk.getBlockState(cursor.set(pos.getX() & 0xF, y, pos.getZ() & 0xF)).getBlock();
            if (block == Blocks.VOID_AIR) return -1;
            if (block == Blocks.AIR) continue;
            return y;
        }
        return -1;
    }

    private static final Map<Block, Character> BLOCK_INITIAL = new ConcurrentHashMap<>();

    private static char blockInitial(Block block) {
        Character c = BLOCK_INITIAL.get(block);
        if (c == null) {
            String path = BuiltInRegistries.BLOCK.getKey(block).getPath();
            c = path.isEmpty() ? '\0' : Character.toLowerCase(path.charAt(0));
            BLOCK_INITIAL.put(block, c);
        }
        return c;
    }

    private static int[] calculateCore(ChunkAccess chunk, MapVec2i pos, BlockPos.MutableBlockPos cursor) {
        StringBuilder sb = new StringBuilder(150);
        int height = getTopY(chunk, pos, cursor);
        if (height < 0) return null;
        int scanHeight = Math.max(11, Math.min(140, height));
        sb.append(140 - scanHeight);
        int bedrock = 0;
        for (int y = scanHeight; y > 11; y--) {
            Block block = chunk.getBlockState(cursor.set(pos.getX() & 0xF, y, pos.getZ() & 0xF)).getBlock();
            if (bedrock >= 2 && block == Blocks.AIR) {
                int n = y - 11;
                char[] arr = new char[n];
                Arrays.fill(arr, 'a');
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
            char initial = blockInitial(block);
            if (initial == '\0') continue;
            sb.append(initial);
        }
        return new int[]{ sb.toString().hashCode(), height };
    }

    private static void scanRooms(Level world) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = 0; x < 6; x++) {
            for (int z = 0; z < 6; z++) {
                MapVec2i place = new MapVec2i(x, z);
                MapVec2i curr = topLeftRoom.add(x * 32, z * 32);

                ChunkAccess chunk = world.getChunkSource()
                        .getChunk(curr.getX() >> 4, curr.getZ() >> 4, ChunkStatus.FULL, false);
                if (chunk == null) continue;

                int[] core = calculateCore(chunk, curr, cursor);
                if (core == null) continue;
                int coreHash = core[0];
                int height = core[1];
                if (coreHash == EMPTY_COLUMN_HASH) continue;

                RoomData rd = RoomData.getRoomData(coreHash);
                if (rd == null) {
                    Room known = roomsList[place.roomListIndex()].getOwner();
                    if (known == null || known.getData() == null)
                        unknownTiles.putIfAbsent(place.roomListIndex(), "unknown room core " + coreHash
                                + " at x=" + curr.getX() + " z=" + curr.getZ() + " (changed room layout, add it to rooms.json)");
                    continue;
                }

                Room found = null;
                for (Room r : rooms) {
                    RoomData d = r.getData();
                    if (d != null && rd.getName().equals(d.getName())) { found = r; break; }
                }
                if (found != null) {
                    boolean already = false;
                    for (Room.Tile t : found.getTiles()) if (t.getPos().equals(curr)) { already = true; break; }
                    if (already) continue;
                }

                Room mapItemRoom = roomsList[place.roomListIndex()].getOwner();
                if (mapItemRoom != null) {
                    if (mapItemRoom == found) continue;
                    if (found != null && mapItemRoom.getTiles().size() == 1) {
                        rooms.remove(mapItemRoom);
                        found.getDoors().addAll(mapItemRoom.getDoors());
                        found.addLooks(mapItemRoom);
                        Room.Tile tile = found.roomTile(curr);
                        final Room old = mapItemRoom;
                        for (Door door : doors) {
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
                    continue;
                }

                if (found == null) {
                    found = new Room(rd, height);
                    rooms.add(found);
                }
                found.roomTile(curr);
            }
        }
    }

    private static void scanWorldDoors(Level world) {
        for (int a = 0; a < 6; a++) {
            for (int b = 0; b < 5; b++) {
                MapVec2i goingRight = new MapVec2i(topLeftRoom.getX() + a * 32, topLeftRoom.getZ() + 16 + 32 * b);
                handleWorldDoor(world, goingRight,
                        roomsList[MapVec2i.roomListIndex(a, b)],
                        roomsList[MapVec2i.roomListIndex(a, b + 1)]);

                MapVec2i goingDown = new MapVec2i(goingRight.getZ(), goingRight.getX());
                handleWorldDoor(world, goingDown,
                        roomsList[MapVec2i.roomListIndex(b, a)],
                        roomsList[MapVec2i.roomListIndex(b + 1, a)]);
            }
        }
    }

    private static void handleWorldDoor(Level world, MapVec2i pos, Room.Tile t1, Room.Tile t2) {
        Room r1 = t1 != null ? t1.getOwner() : null;
        Room r2 = t2 != null ? t2.getOwner() : null;
        if (r1 == null || r2 == null) return;

        if (hasDoorAt(pos)) return;

        ChunkAccess chunk = world.getChunkSource()
                .getChunk(pos.getX() >> 4, pos.getZ() >> 4, ChunkStatus.FULL, false);
        if (chunk == null) return;
        int height = getTopY(chunk, pos, new BlockPos.MutableBlockPos());
        if (height < 0) return;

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
            } else if (block == Blocks.DYED_TERRACOTTA.red()) {
                type = Door.Type.BLOOD;
            } else {
                type = Door.Type.NORMAL;
            }
            addDoor(new Door(pos, type, tiles));
        } else if (height > 73 && (r1.getType() == Room.Type.ENTRANCE || r2.getType() == Room.Type.ENTRANCE)) {
            addDoor(new Door(pos, Door.Type.NORMAL, tiles));
        }
    }

    private static void scanRoomRotations(Level level) {
        for (Room room : rooms) {
            if (room.getData() == null) continue;
            if (room.getRotation() != Room.Rotation.NONE) continue;
            updateRotation(level, room);
        }
    }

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
            int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
            for (Room.Tile t : room.getTiles()) {
                minX = Math.min(minX, t.getPos().getX());
                minZ = Math.min(minZ, t.getPos().getZ());
            }
            boolean cornerTile = false;
            for (Room.Tile t : room.getTiles()) if (t.getPos().getX() == minX && t.getPos().getZ() == minZ) cornerTile = true;
            if (!cornerTile) {
                room.setClayPos(new BlockPos(topLeft.getPos().getX() - 15, 0, topLeft.getPos().getZ() + 15));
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

    private static boolean updateRotation(Level level, Room room) {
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
                if (level.getBlockState(bp).getBlock() != Blocks.DYED_TERRACOTTA.blue()) continue;
                if (room.getTiles().size() == 1) { clay = bp; break; }
                boolean ok = true;
                for (Direction facing : Direction.Plane.HORIZONTAL) {
                    int dx = facing.getAxis() == Direction.Axis.X ? facing.getStepX() : 0;
                    int dz = facing.getAxis() == Direction.Axis.Z ? facing.getStepZ() : 0;
                    Block nb = level.getBlockState(bp.offset(dx, 0, dz)).getBlock();
                    if (nb != Blocks.AIR && nb != Blocks.DYED_TERRACOTTA.blue()) { ok = false; break; }
                }
                if (ok) { clay = bp; break; }
            }
            if (clay != null) {
                room.setClayPos(clay);
                room.setRotation(rotation);
                return true;
            }
        }
        return false;
    }
}
