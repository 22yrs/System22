package com.system22.feature.dungeon.map;

import com.system22.data.DataStore;
import com.system22.feature.dungeon.puzzles.Blaze;
import com.system22.feature.dungeon.map.predict.MapGuess;
import com.system22.feature.dungeon.puzzles.TicTacToe;
import com.system22.mixin.MapStateAccessor;
import com.system22.util.ErrorReport;
import com.system22.util.PacketClock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.protocol.game.ClientboundMapItemDataPacket;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class DungeonMap {

    private static final String WATERMARK = "System22 map by 22yrs, s22-map-22yrs-0b7e";

    private DungeonMap() {}

    private static MapId mapId;
    private static MapVec2i mapCenter;
    private static MapVec2i startCoords;
    private static MapVec2i mapSize;
    private static Integer roomSize;

    private static final Logger LOG = LoggerFactory.getLogger("System22/Map");
    private static final long CHECK_AFTER_MS = 15_000;
    private static boolean checked;
    private static int packets;
    private static int otherIdPackets;

    public static MapVec2i getMapSize() { return mapSize; }
    public static MapVec2i getMapCenter() { return mapCenter; }
    public static Integer getRoomSize() { return roomSize; }

    public static boolean anyFeatureEnabled() {
        var s = DataStore.settings;
        return s.mapEnabled || Boolean.TRUE.equals(s.mapInfoEnabled)
            || s.mapScoreMessages || s.secretDisplay || s.doorEsp
            || s.puzzleOverlay || s.roomSecretsTimer || s.partialSecretsMsg
            || s.puzzleSolver || s.blazeNoRender || s.tracker || s.mimicEsp || s.dungeonSplits || s.bloodRushSplits || (s.keyBroken && s.keyBrokenSend) || s.roomCulling || s.seeThroughDoors;
    }

    private static final MapVec2i[] FLOOR_SIZES = {
        new MapVec2i(4, 4), new MapVec2i(4, 5), new MapVec2i(5, 5), new MapVec2i(5, 5),
        new MapVec2i(6, 5), new MapVec2i(6, 6), new MapVec2i(6, 6), new MapVec2i(6, 6)
    };

    public static MapVec2i calculateMapSize() {
        if (mapSize != null) return mapSize;
        int floor = DungeonState.floorNumber();
        return floor >= 0 && floor < FLOOR_SIZES.length ? FLOOR_SIZES[floor] : FLOOR_SIZES[7];
    }

    public static Room.Tile roomPlayerIn() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return null;
        int idx = MapVec2i.index(mc.player.getBlockX(), mc.player.getBlockZ());
        if (idx < 0 || idx >= Scan.roomsList.length) return null;
        return Scan.roomsList[idx];
    }

    // Idea from Devonian (Synnerz/devonian, DungeonScanner.kt): show the room you stand in as opened before Hypixel's map does
    static void walkInto(int worldX, int worldZ) { walkInto(worldX, worldZ, 0); }

    static void walkInto(int worldX, int worldZ, int margin) {
        int x = worldX + 200, z = worldZ + 200;
        if (x < 0 || z < 0 || x >= 192 || z >= 192) return;
        int tx = x >> 5, tz = z >> 5, inX = x & 31, inZ = z & 31;
        Room room = ownerAt(tx, tz);
        if (room == null
                || inX >= 30 - margin && ownerAt(tx + 1, tz) != room || inX <= margin && ownerAt(tx - 1, tz) != room
                || inZ >= 30 - margin && ownerAt(tx, tz + 1) != room || inZ <= margin && ownerAt(tx, tz - 1) != room) return;
        room.walk();
    }

    private static Room ownerAt(int tx, int tz) {
        if (tx < 0 || tz < 0 || tx > 5 || tz > 5) return null;
        return Scan.roomsList[tx * 6 + tz].getOwner();
    }

    public static Room.Tile roomIn(int worldX, int worldZ) {
        int idx = MapVec2i.index(worldX, worldZ);
        if (idx < 0 || idx >= Scan.roomsList.length) return null;
        return Scan.roomsList[idx];
    }

    public static void onMapPacket(ClientboundMapItemDataPacket packet) {
        try {
            rescanMapItem(packet);
        } catch (Throwable t) {
            ErrorReport.send("E201", "Dungeon Map", t);
        }
    }

    public static void reset() {
        mapId = null;
        mapCenter = null;
        startCoords = null;
        mapSize = null;
        roomSize = null;
        checked = false;
        packets = 0;
        otherIdPackets = 0;
        Scan.reset();
        SpecialColumn.reset();
        Prince.reset();
        InstaClear.reset();
        PartialSecrets.reset();
        KeyBroken.reset();
        DungeonState.reset();
        DungeonPlayers.reset();
        DungeonScore.reset();
        DoorEsp.reset();
        BloodRushSplits.reset();
        Blaze.reset();
        TicTacToe.reset();
        MapGuess.reset();
    }

    public static void checkHealth() {
        if (checked || !DungeonState.hasStarted()) return;
        if (PacketClock.ms() - DungeonState.startedAt() < CHECK_AFTER_MS) return;
        checked = true;
        if (!DataStore.settings.mapEnabled) return;
        if (DungeonState.isInDungeon() && DungeonPlayers.none())
            ErrorReport.alert("E1214", "Dungeon Players", "no players found in the tab list " + CHECK_AFTER_MS / 1000 + "s after the run started");
        if (DungeonState.isInDungeon() && DungeonState.isInBoss() && com.system22.feature.dungeon.map.DungeonState.onDungeonSim()) return;
        String why = !DungeonState.isInDungeon() ? "Not detected as in a dungeon"
                : DungeonState.isInBoss() ? "Boss flag set before boss"
                : packets == 0 ? "No map packet received"
                : startCoords == null ? "Map data never initialized"
                : null;
        if (why == null) return;
        String state = why + " | floor " + DungeonState.floorNumber() + " | map " + (mapId == null ? "-" : mapId.id())
                + " | packets " + packets + " | other id " + otherIdPackets + " | rooms " + Scan.rooms.size();
        LOG.warn("[DungeonMap] Not drawing {}s after start: {}", CHECK_AFTER_MS / 1000, state);
        ErrorReport.send("E208", "Dungeon Map", new IllegalStateException(state));
    }

    private static void rescanMapItem(ClientboundMapItemDataPacket packet) {
        if (!DungeonState.isInDungeon() || DungeonState.hasEnded()) return;
        if (!anyFeatureEnabled()) return;

        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;

        packets++;
        if (mapId != null && mapId.id() != packet.mapId().id()) { otherIdPackets++; return; }

        MapItemSavedData state = level.getMapData(packet.mapId());
        if (state == null) return;
        byte[] colors = state.colors;
        if (colors == null || colors.length == 0) return;

        if (startCoords == null) {
            if (!initializeSizes(colors)) return;
            mapId = packet.mapId();
            LOG.info("[DungeonMap] Map data ready: id={} roomSize={} size={}x{} floor={}",
                    mapId.id(), roomSize, mapSize.getX(), mapSize.getZ(), DungeonState.floorNumber());
        }

        DungeonPlayers.updateDecorations(((MapStateAccessor) state).getDecorations());
        if (!Scan.loadedAllRooms) {
            updateRoomTiles(colors);
        }
        updateRoomState(colors);
        scanDoors(colors);

        Door bloodDoor = null;
        for (Door d : Scan.doors) {
            if (d.getType() == Door.Type.BLOOD) { bloodDoor = d; break; }
        }
        if (bloodDoor != null) {
            boolean hasBloodRoom = false;
            for (Room.Tile t : bloodDoor.getRooms()) {
                Room r = t.getOwner();
                if (r != null && r.getType() == Room.Type.BLOOD) { hasBloodRoom = true; break; }
            }
            if (!hasBloodRoom) {
                for (Room.Tile t : bloodDoor.getRooms()) {
                    Room r = t.getOwner();
                    if (r != null && r.getDoors().size() == 1 && !r.getRushRoom()
                            && r.getShape() == Room.Shape.S1x1) {
                        r.setType(Room.Type.BLOOD);
                        break;
                    }
                }
            }
        }

        SpecialColumn.updateSpecialColumn();
        Prince.updatePrince();
        ErrorReport.run("E781", "Blood Rush Splits", BloodRushSplits::onMap);
        MapGuess.onMap();
    }

    private static boolean initializeSizes(byte[] colors) {
        int start = -1, length = 0;
        int greenStart = -1, greenLength = 0;
        for (int i = 0; i < colors.length; i++) {
            if (colors[i] == 30) {
                if (length++ == 0) start = i;
            } else {
                if (length >= 16) { greenStart = start; greenLength = length; break; }
                length = 0;
            }
        }
        if (greenStart == -1) { greenStart = start; greenLength = length; }

        if (greenLength != 16 && greenLength != 18) return false;

        int floor = DungeonState.floorNumber();
        MapVec2i sc, center, size;
        switch (floor) {
            case 0 -> { sc = new MapVec2i(22, 22);  center = new MapVec2i(-137, -137); size = new MapVec2i(4, 4); }
            case 1 -> { sc = new MapVec2i(22, 11);  center = new MapVec2i(-137, -121); size = new MapVec2i(4, 5); }
            default -> {
                MapVec2i s = new MapVec2i((greenStart & 0x7F) % (greenLength + 4),
                                          (greenStart >> 7) % (greenLength + 4));
                MapVec2i extra = new MapVec2i(s.getX() == 5 ? 1 : 0, s.getZ() == 5 ? 1 : 0);
                size = new MapVec2i(5, 5).add(extra);
                center = new MapVec2i(-121, -121).add(new MapVec2i(extra.getX() * 16, extra.getZ() * 16));
                sc = s;
            }
        }
        roomSize = greenLength;
        startCoords = sc;
        mapCenter = center;
        mapSize = size;

        if (((floor == 6 || floor == 5) && size.getX() == 6 && size.getZ() == 6)
                || (floor == 4 && size.getX() == 6 && size.getZ() == 5)) {
            SpecialColumn.setColumn(5);
        }
        return true;
    }

    private static void merge(int[][] grid, int x, int z, int to) {
        int from = grid[x][z];
        if (from == -1 || to == -1) {
            grid[x][z] = to;
            return;
        }
        for (int[] row : grid) for (int k = 0; k < row.length; k++) if (row[k] == from) row[k] = to;
    }

    private static void updateRoomTiles(byte[] colors) {
        int rs = roomSize;
        MapVec2i sc = startCoords;
        MapVec2i ms = mapSize;

        int[][] grid = new int[ms.getX()][ms.getZ()];
        for (int[] row : grid) Arrays.fill(row, -1);

        int roomIndex = 0;
        for (int i = 0; i < ms.getX(); i++) {
            for (int j = 0; j < ms.getZ(); j++) {
                int idx = MapVec2i.mapIndex(i * (rs + 4) + sc.getX(), j * (rs + 4) + sc.getZ());
                if (colors.length <= idx || colors[idx] == 0) continue;
                grid[i][j] = roomIndex++;
            }
        }

        boolean changed;
        int passes = 0;
        do {
            changed = false;
            for (int a = 0; a < 5; a++) {
                for (int b = 0; b < 6; b++) {
                    int door = rs + 1 + a * (rs + 4);
                    int midRoom = b * (rs + 4) + 1;
                    int next = a + 1;
                    int doorIndex = MapVec2i.mapIndex(sc.getX() + door, sc.getZ() + midRoom);
                    if (colors.length > doorIndex && grid.length > next && grid[next].length > b
                            && grid[next][b] != grid[a][b] && colors[doorIndex] != 0) {
                        merge(grid, next, b, grid[a][b]);
                        changed = true;
                    }
                    int doorIndex2 = MapVec2i.mapIndex(sc.getX() + midRoom, sc.getZ() + door);
                    if (colors.length > doorIndex2 && grid.length > b && grid[b].length > next
                            && grid[b][next] != grid[b][a] && colors[doorIndex2] != 0) {
                        merge(grid, b, next, grid[b][a]);
                        changed = true;
                    }
                }
            }
            if (changed && ++passes >= 64) {
                ErrorReport.alert("E1221", "Dungeon Map Rooms", "room tiles still merging after 64 passes, map size " + ms.getX() + "x" + ms.getZ());
                break;
            }
        } while (changed);

        List<Unique> uniques = new ArrayList<>();
        for (int i = 0; i < grid.length; i++) {
            for (int j = 0; j < grid[i].length; j++) {
                int id = grid[i][j];
                if (id == -1) continue;
                Unique u = null;
                for (Unique cand : uniques) if (cand.id == id) { u = cand; break; }
                if (u == null) { u = new Unique(id); uniques.add(u); }
                u.tiles.add(new MapVec2i(i, j));
            }
        }

        for (Unique u : uniques) {
            MapVec2i coords = u.tiles.get(0);
            int idx = MapVec2i.mapIndex(coords.getX() * (rs + 4) + sc.getX(), coords.getZ() * (rs + 4) + sc.getZ());
            if (colors.length <= idx) continue;
            byte color = colors[idx];

            Room.Type type = switch (color) {
                case 18 -> Room.Type.BLOOD;
                case 30 -> Room.Type.ENTRANCE;
                case 85 -> Room.Type.UNKNOWN;
                case 63 -> Room.Type.NORMAL;
                case 62 -> Room.Type.TRAP;
                case 66 -> Room.Type.PUZZLE;
                case 74 -> Room.Type.CHAMPION;
                case 82 -> Room.Type.FAIRY;
                default -> null;
            };
            if (type == null) continue;

            Room.Shape shape;
            if (type == Room.Type.UNKNOWN) {
                shape = Room.Shape.UNKNOWN;
            } else {
                shape = switch (u.tiles.size()) {
                    case 1 -> Room.Shape.S1x1;
                    case 2 -> Room.Shape.S2x1;
                    case 3 -> collinear(u.tiles) ? Room.Shape.S3x1 : Room.Shape.SL;
                    case 4 -> collinear(u.tiles) ? Room.Shape.S4x1 : Room.Shape.S2x2;
                    default -> {
                        ErrorReport.alert("E1203", "Dungeon Map", "tiles=" + u.tiles.size() + " color=" + color
                                + " floor=" + DungeonState.floorNumber() + " roomSize=" + rs + " start=" + sc.getX() + "," + sc.getZ());
                        yield Room.Shape.UNKNOWN;
                    }
                };
            }

            Room found = null;
            for (MapVec2i tile : u.tiles) {
                Room.Tile existing = Scan.roomsList[tile.roomListIndex()];
                if (existing.getOwner() != null) { found = existing.getOwner(); break; }
            }
            if (found != null) {
                if ((type != Room.Type.UNKNOWN && found.getType() == Room.Type.UNKNOWN)
                        || (shape != Room.Shape.UNKNOWN && found.getShape() == Room.Shape.UNKNOWN)) {
                    found.setType(type);
                    found.setShape(shape);
                }
                Set<Room> strays = null;
                for (MapVec2i tile : u.tiles) {
                    Room owner = Scan.roomsList[tile.roomListIndex()].getOwner();
                    if (owner != null && owner != found) {
                        if (strays == null) strays = new LinkedHashSet<>();
                        strays.add(owner);
                    }
                }
                for (MapVec2i tile : u.tiles) {
                    found.roomTile(new MapVec2i(tile.getX() * 32 - 185, tile.getZ() * 32 - 185));
                }
                if (strays != null) absorbStrayRooms(found, strays);
                if (type != Room.Type.UNKNOWN) Scan.updateRotationOffShape(found);
            } else {
                Room room = new Room(type, shape, null, null);
                Scan.rooms.add(room);
                for (MapVec2i tile : u.tiles) {
                    room.roomTile(new MapVec2i(tile.getX() * 32 - 185, tile.getZ() * 32 - 185));
                }
                if (type != Room.Type.UNKNOWN) Scan.updateRotationOffShape(room);
            }
        }
    }

    private static boolean collinear(List<MapVec2i> tiles) {
        MapVec2i a = tiles.get(0), b = tiles.get(1), c = tiles.get(2);
        return (a.getX() == b.getX() && a.getX() == c.getX())
                || (a.getZ() == b.getZ() && a.getZ() == c.getZ());
    }

    private static void absorbStrayRooms(Room found, Set<Room> strays) {
        for (Room stray : strays) {
            Scan.rooms.remove(stray);
            found.getDoors().addAll(stray.getDoors());
        }
        for (Door door : new ArrayList<>(Scan.doors)) {
            boolean refers = false;
            for (Room.Tile dt : door.getRooms()) {
                if (strays.contains(dt.getOwner())) { refers = true; break; }
            }
            if (!refers) continue;
            List<Room.Tile> fixed = new ArrayList<>();
            for (Room.Tile dt : door.getRooms()) {
                if (!strays.contains(dt.getOwner())) { fixed.add(dt); continue; }
                Room.Tile repl = null;
                for (Room.Tile ft : found.getTiles()) {
                    if (ft.getPos().equals(dt.getPos())) { repl = ft; break; }
                }
                if (repl != null && !fixed.contains(repl)) fixed.add(repl);
            }
            door.getRooms().clear();
            door.getRooms().addAll(fixed);
        }
    }

    private static void updateRoomState(byte[] colors) {
        MapVec2i sc = startCoords.add(roomSize / 2, roomSize / 2);
        int tile = roomSize + 4;
        for (Room room : Scan.rooms) {
            if (room.getPlaces().isEmpty()) continue;
            MapVec2i topLeft = room.getPlaces().get(0);
            int bestKey = key(topLeft);
            for (MapVec2i p : room.getPlaces()) {
                int k = key(p);
                if (k < bestKey) { bestKey = k; topLeft = p; }
            }
            MapVec2i placement = topLeft;
            byte color = colorAt(colors, sc, tile, placement);
            if (color == 0) {
                for (MapVec2i p : room.getPlaces()) {
                    byte c2 = colorAt(colors, sc, tile, p);
                    if (c2 != 0) { placement = p; color = c2; break; }
                }
            }
            room.updateState(placement, color);
        }
    }

    private static byte colorAt(byte[] colors, MapVec2i sc, int tile, MapVec2i placement) {
        int idx = MapVec2i.mapIndex(sc.getX() + placement.getX() * tile, sc.getZ() + placement.getZ() * tile);
        if (colors.length <= idx) return 0;
        return colors[idx];
    }

    private static void scanDoors(byte[] colors) {
        int rs = roomSize;
        int hrs = rs / 2;
        MapVec2i sc = startCoords.add(hrs, hrs);
        for (int a = 0; a < 5; a++) {
            for (int b = 0; b < 6; b++) {
                int door = hrs + a * (rs + 4);
                int midRoom = b * (rs + 4);
                int coordsDoor = Scan.topLeftRoom.getX() + 16 + a * 32;
                int coordsMidRoom = Scan.topLeftRoom.getZ() + b * 32;

                int doorIndex = MapVec2i.mapIndex(sc.getX() + door, sc.getZ() + midRoom);
                int roomIndex = MapVec2i.mapIndex(sc.getX() + door, sc.getZ() + midRoom - hrs + 1);
                if (colors.length > doorIndex && roomIndex >= 0 && roomIndex < colors.length
                        && colors[roomIndex] == 0) {
                    handleDoor(new MapVec2i(coordsDoor, coordsMidRoom), new MapVec2i(a, b),
                            new MapVec2i(1, 0), colors[doorIndex]);
                }
                int doorIndex2 = MapVec2i.mapIndex(sc.getX() + midRoom, sc.getZ() + door);
                int roomIndex2 = MapVec2i.mapIndex(sc.getX() + midRoom - hrs + 1, sc.getZ() + door);
                if (colors.length > doorIndex2 && roomIndex2 >= 0 && roomIndex2 < colors.length
                        && colors[roomIndex2] == 0) {
                    handleDoor(new MapVec2i(coordsMidRoom, coordsDoor), new MapVec2i(b, a),
                            new MapVec2i(0, 1), colors[doorIndex2]);
                }
            }
        }
    }

    private static void handleDoor(MapVec2i pos, MapVec2i place, MapVec2i offset, byte color) {
        Door.Type type = switch (color) {
            case 82, 119 -> Door.Type.WITHER;
            case 62, 63, 66, 74, 85 -> Door.Type.NORMAL;
            case 18 -> Door.Type.BLOOD;
            default -> null;
        };
        if (type == null) return;

        Door door = null;
        for (Door d : Scan.doors) if (pos.equals(d.getPos())) { door = d; break; }
        if (door == null) {
            int i1 = place.roomListIndex();
            int i2 = place.add(offset).roomListIndex();
            List<Room.Tile> rooms = new ArrayList<>();
            if (i1 >= 0 && i1 < Scan.roomsList.length && Scan.roomsList[i1].getOwner() != null) rooms.add(Scan.roomsList[i1]);
            if (i2 >= 0 && i2 < Scan.roomsList.length && Scan.roomsList[i2].getOwner() != null) rooms.add(Scan.roomsList[i2]);
            door = new Door(pos, type, rooms);
            Scan.addDoor(door);
        }

        if (type == Door.Type.WITHER && door.getType() != Door.Type.WITHER) {
            door.setType(Door.Type.WITHER);
            door.setLocked(true);
        }
        if (type == Door.Type.WITHER || type == Door.Type.BLOOD) {
            for (Room.Tile t : door.getRooms()) {
                Room r = t.getOwner();
                if (r != null) r.setRushRoom(true);
            }
        }
        if (type == Door.Type.NORMAL || color == 82) door.setLocked(false);
        if (color == 18) door.setLocked(!DoorEsp.bloodOpened);
    }

    private static int key(MapVec2i p) { return p.getX() * 1000 + p.getZ(); }

    private static final class Unique {
        final int id;
        final List<MapVec2i> tiles = new ArrayList<>();
        Unique(int id) { this.id = id; }
    }
}
