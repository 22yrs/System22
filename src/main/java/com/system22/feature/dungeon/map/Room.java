package com.system22.feature.dungeon.map;

import com.system22.data.DataStore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * A dungeon room: one or more 1x1 tiles, a type/shape/state, and (after the world scan in
 * Milestone 3) an attached {@link RoomData} with its name/secrets.
 *
 * Ported from Legitcat's Kotlin {@code Room.kt}. Colors are ARGB ints (the source used
 * java.awt.Color). World-space helpers ({@code offset}/{@code inRoom}, {@code clayPos}) are
 * deferred to Milestone 3 (they're only needed by the world scan / door ESP).
 */
public final class Room {

    public enum Type { BLOOD, CHAMPION, ENTRANCE, FAIRY, NORMAL, PUZZLE, RARE, TRAP, UNKNOWN }

    public enum Shape {
        UNKNOWN("Unknown", 0), SL("L", 3), S1x1("1x1", 1), S2x1("1x2", 2),
        S3x1("1x3", 3), S4x1("1x4", 4), S2x2("2x2", 4);

        public final String str;
        public final int tileCount;
        Shape(String str, int tileCount) { this.str = str; this.tileCount = tileCount; }

        public static Shape fromStr(String s) {
            for (Shape sh : values()) if (sh.str.equals(s)) return sh;
            return null;
        }
    }

    public enum State { GREEN, CLEARED, FAILED, DISCOVERED, UNOPENED, UNDISCOVERED }

    public enum Rotation {
        NORTH(new MapVec2i(15, 15)), SOUTH(new MapVec2i(-15, -15)),
        WEST(new MapVec2i(15, -15)), EAST(new MapVec2i(-15, 15)), NONE(new MapVec2i(0, 0));

        public final MapVec2i pos;
        Rotation(MapVec2i pos) { this.pos = pos; }
    }

    private Type type;
    private Shape shape;
    private RoomData data;
    private Integer height;
    private Integer floorHeight;
    private List<Tile> tiles = new ArrayList<>();
    private List<MapVec2i> places = new ArrayList<>();
    private State state = State.UNDISCOVERED;
    private BlockPos clayPos;
    private Rotation rotation = Rotation.NONE;
    private final Set<Door> doors = new LinkedHashSet<>();
    private MapVec2i entryTile;
    private boolean known1x1;
    private boolean specialTile;
    private boolean rushRoom;
    private boolean mimic;

    public Room(Type type, Shape shape, RoomData data, Integer height, Integer floorHeight) {
        this.type = type;
        this.shape = shape;
        this.data = data;
        this.height = height;
        this.floorHeight = floorHeight;
    }

    public Room(RoomData data, int height, int floorHeight) {
        this(data.getType(), data.getShape(), data, height, floorHeight);
    }

    public Type getType() { return type; }
    public void setType(Type t) { this.type = t; }
    public Shape getShape() { return shape; }
    public void setShape(Shape s) { this.shape = s; }
    public RoomData getData() { return data; }
    public void setData(RoomData d) { this.data = d; }
    public Integer getHeight() { return height; }
    public void setHeight(Integer h) { this.height = h; }
    public Integer getFloorHeight() { return floorHeight; }
    public void setFloorHeight(Integer h) { this.floorHeight = h; }
    public List<Tile> getTiles() { return tiles; }
    public List<MapVec2i> getPlaces() { return places; }
    public State getState() { return state; }
    public void setState(State s) { this.state = s; }
    public BlockPos getClayPos() { return clayPos; }
    public void setClayPos(BlockPos p) { this.clayPos = p; }
    public Rotation getRotation() { return rotation; }
    public void setRotation(Rotation r) { this.rotation = r; }
    public Set<Door> getDoors() { return doors; }
    public MapVec2i getEntryTile() { return entryTile; }
    public void setEntryTile(MapVec2i t) { this.entryTile = t; }
    public boolean isKnown1x1() { return known1x1; }
    public void setKnown1x1(boolean b) { this.known1x1 = b; }
    public boolean getSpecialTile() { return specialTile; }
    public void setSpecialTile(boolean b) { this.specialTile = b; }
    public boolean getRushRoom() { return rushRoom; }
    public void setRushRoom(boolean b) { this.rushRoom = b; }
    public boolean getMimic() { return mimic; }
    public void setMimic(boolean b) { this.mimic = b; }

    public StateUpdated updateState(MapVec2i placement, int color) {
        if (state == State.GREEN && data != null && "Golden Oasis".equals(data.getName())) {
            return null;
        }
        State old = state;
        switch (color) {
            case 0 -> state = State.UNDISCOVERED;
            case 34 -> state = State.CLEARED;
            case 18 -> {
                if (type == Type.BLOOD) { Scan.setBlood(this); state = State.DISCOVERED; }
                else if (type == Type.PUZZLE) { state = State.FAILED; }
            }
            case 30 -> state = (type == Type.ENTRANCE) ? State.DISCOVERED : State.GREEN;
            case 85, 119 -> {
                entryTile = placement;
                specialTile = placement.getX() == SpecialColumn.getColumn();
                state = State.UNOPENED;
            }
            default -> state = State.DISCOVERED;
        }
        if (state == old) return null;
        return new StateUpdated(this, old, state);
    }

    /** Room fill color(s): 1 entry normally, up to 3 for the legit-mode unopened-tile preview. */
    private int[] color() {
        boolean legit = MapColors.legit();
        float dm = MapColors.darkenMultiplier();
        var s = DataStore.settings;

        boolean mimicPeek = mimic && s.mapMimicOnInsight && MapColors.peeking()
                && !s.mapInsightLegit;

        if (legit && state == State.UNOPENED && !mimicPeek) {
            if (known1x1) {
                int seen = 0;
                for (Door d : doors) if (d.getSeen()) seen++;
                if (seen == 1) return SpecialColumn.roomColorGuess(this);
            }
            if (type == Type.BLOOD) return new int[]{ MapColors.darker(s.mapBloodRoomColor, dm) };
            return new int[]{ s.mapUnopenedRoomColor };
        }

        int base;
        if (mimic && ((s.mapRoomAdditionsMimic && !legit) || mimicPeek)) {
            base = s.mapMimicRoomColor;
        } else if (type == Type.UNKNOWN) {
            return new int[]{ s.mapUnopenedRoomColor };
        } else {
            base = MapColors.roomColor(type);
        }
        if (state != State.UNDISCOVERED && state != State.UNOPENED) return new int[]{ base };
        return new int[]{ MapColors.darker(base, dm) };
    }

    public void render(GuiGraphics context) {
        boolean legit = MapColors.legit();
        if (legit && state == State.UNDISCOVERED) return;

        var matrices = context.pose();

        if (legit && state == State.UNOPENED) {
            if (entryTile == null) return;
            MapVec2i e = entryTile;
            matrices.pushMatrix();
            matrices.translate(e.getX() * 20f, e.getZ() * 20f);
            int[] c = color();
            switch (c.length) {
                case 1 -> context.fill(0, 0, 16, 16, c[0]);
                case 2 -> {
                    context.fill(0, 0, 16, 8, c[0]);
                    context.fill(0, 8, 16, 16, c[1]);
                }
                case 3 -> {
                    context.fill(0, 0, 16, 5, c[0]);
                    context.fill(0, 0, 5, 10, c[0]);
                    context.fill(10, 5, 16, 16, c[1]);
                    context.fill(0, 10, 16, 16, c[1]);
                    context.fill(5, 5, 11, 11, c[2]);
                }
            }
            matrices.popMatrix();
            return;
        }

        if (tiles.isEmpty()) return;
        MapVec2i topLeft = tiles.get(0).getPlacement();
        MapVec2i bottomRight = tiles.get(0).getPlacement();
        int minKey = key(topLeft), maxKey = key(bottomRight);
        for (Tile t : tiles) {
            int k = key(t.getPlacement());
            if (k < minKey) { minKey = k; topLeft = t.getPlacement(); }
            if (k > maxKey) { maxKey = k; bottomRight = t.getPlacement(); }
        }

        int[] c = color();
        int rgb = c[0];
        if (shape == Shape.SL && tiles.size() > 2) {
            switch (rotation) {
                case SOUTH -> {
                    context.fill(topLeft.getX(), topLeft.getZ(), topLeft.getX() + 16, bottomRight.getZ() + 16, rgb);
                    context.fill(topLeft.getX(), bottomRight.getZ(), bottomRight.getX() + 16, bottomRight.getZ() + 16, rgb);
                }
                case WEST -> {
                    context.fill(topLeft.getX(), topLeft.getZ(), topLeft.getX() + 36, topLeft.getZ() + 16, rgb);
                    context.fill(topLeft.getX(), topLeft.getZ(), topLeft.getX() + 16, topLeft.getZ() + 36, rgb);
                }
                case NORTH -> {
                    context.fill(topLeft.getX(), topLeft.getZ(), bottomRight.getX() + 16, topLeft.getZ() + 16, rgb);
                    context.fill(bottomRight.getX(), topLeft.getZ(), bottomRight.getX() + 16, bottomRight.getZ() + 16, rgb);
                }
                case EAST -> {
                    context.fill(topLeft.getX(), topLeft.getZ(), topLeft.getX() + 16, topLeft.getZ() + 36, rgb);
                    context.fill(topLeft.getX() - 20, bottomRight.getZ(), topLeft.getX() + 16, bottomRight.getZ() + 16, rgb);
                }
                default -> context.fill(topLeft.getX(), topLeft.getZ(), bottomRight.getX() + 16, bottomRight.getZ() + 16, rgb);
            }
        } else {
            context.fill(topLeft.getX(), topLeft.getZ(), bottomRight.getX() + 16, bottomRight.getZ() + 16, rgb);
        }

        if (DataStore.settings.mapRoomAdditionsPrince && data != null && data.getPrince()
                && !DungeonScore.princeKilled) {
            matrices.pushMatrix();
            matrices.translate(bottomRight.getX() + 9f, bottomRight.getZ() + 10f);
            matrices.scale(0.7f);
            context.blit(RenderPipelines.GUI_TEXTURED, MapTextures.PRINCE_CROWN, 0, 0, 0f, 0f, 10, 10, 10, 10, -1);
            matrices.popMatrix();
        }
    }

    public void renderName(GuiGraphics context, float textFactor) {
        Minecraft mc = Minecraft.getInstance();
        var matrices = context.pose();
        int fontHeight = mc.font.lineHeight;
        boolean legit = MapColors.legit();

        boolean showName = !(legit && (state == State.UNDISCOVERED || state == State.UNOPENED)
                || type == Type.FAIRY
                || data == null
                || data.getName() == null);

        if (showName) {
            String[] splitName = data.getName().split(" ");
            float defaultHeight = 8f - (float) fontHeight / (2f * textFactor)
                    - (int) ((splitName.length - 1) / 2.0 * (fontHeight / textFactor));
            MapVec2i placement = textPlacement();
            for (int index = 0; index < splitName.length; index++) {
                matrices.pushMatrix();
                matrices.translate(placement.getX() + 8f,
                        placement.getZ() + index * (fontHeight / textFactor) + defaultHeight);
                matrices.scale(DataStore.settings.mapTextScaling);
                int color = switch (state) {
                    case GREEN -> 0xFF00FF00;
                    case CLEARED -> 0xFFFFFFFF;
                    case DISCOVERED -> 0xFF646464;
                    case FAILED -> 0xFFFF0000;
                    default -> 0xFFFFFFFF;
                };
                context.drawCenteredString(mc.font, splitName[index], 0, 0, color);
                matrices.popMatrix();
            }
            return;
        }

        var resource = switch (state) {
            case GREEN -> MapTextures.GREEN_CHECK;
            case CLEARED -> MapTextures.WHITE_CHECK;
            case FAILED -> MapTextures.CROSS;
            case UNOPENED -> {
                if (!DataStore.settings.mapUglyQuestionMarks
                        || (known1x1 && doors.size() == 1)
                        || type == Type.BLOOD) yield null;
                yield MapTextures.QUESTION;
            }
            default -> null;
        };
        if (resource == null) return;
        if (resource != MapTextures.QUESTION && type == Type.FAIRY) return;

        MapVec2i placement;
        if (state == State.UNOPENED) {
            if (entryTile == null) return;
            placement = entryTile.multiply(20);
        } else {
            placement = textPlacement();
        }
        context.blit(RenderPipelines.GUI_TEXTURED, resource,
                placement.getX() + 2, placement.getZ() + 2, 0f, 0f, 12, 12, 12, 12, -1);
    }

    public Tile roomTile(MapVec2i pos) {
        for (Tile t : tiles) if (pos.equals(t.getPos())) return null;
        Tile tile = new Tile(this, pos);
        tiles.add(tile);
        places.add(pos.add(new MapVec2i(185, 185)).divide(32));
        Scan.roomsList[(pos.getX() + 185) / 32 * 6 + (pos.getZ() + 185) / 32] = tile;
        return tile;
    }

    public MapVec2i topLeftTilePlacement() {
        Tile best = tiles.get(0);
        int bestKey = best.getPos().getX() * 1000 + best.getPos().getZ();
        for (Tile t : tiles) {
            int k = t.getPos().getX() * 1000 + t.getPos().getZ();
            if (k < bestKey) { bestKey = k; best = t; }
        }
        return best.getPlacement();
    }

    public MapVec2i textPlacement() {
        if (rotation == Rotation.NONE || !DataStore.settings.mapTextCenter) {
            return topLeftTilePlacement();
        }
        if (shape == Shape.SL && tiles.size() > 2) {
            Tile best = tiles.get(0);
            int bestKey = best.getPos().getX() * 1000 + best.getPos().getZ();
            for (Tile t : tiles) {
                int k = t.getPos().getX() * 1000 + t.getPos().getZ();
                if (k < bestKey) { bestKey = k; best = t; }
            }
            MapVec2i topLeft = best.getPlacement();
            return switch (rotation) {
                case SOUTH, EAST -> topLeft.add(10, 20);
                default -> topLeft.add(10, 0);
            };
        }
        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE;
        int minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
        for (Tile t : tiles) {
            MapVec2i p = t.getPlacement();
            minX = Math.min(minX, p.getX());
            maxX = Math.max(maxX, p.getX());
            minZ = Math.min(minZ, p.getZ());
            maxZ = Math.max(maxZ, p.getZ());
        }
        return new MapVec2i((minX + maxX) / 2, (minZ + maxZ) / 2);
    }

    private static int key(MapVec2i p) { return p.getX() * 1000 + p.getZ(); }

    /**
     * Map a room-local block pos to world coords using this room's rotation + clayPos.
     * Used by Mimic to locate trapped-chest positions from {@code RoomData.secretDetails}.
     * Returns null if the room hasn't been rotation-resolved yet.
     */
    public BlockPos offset(BlockPos blockPos) {
        if (clayPos == null) return null;
        BlockPos rotated = rotateAroundNorth(blockPos, rotation);
        return rotated.offset(clayPos.getX(), 0, clayPos.getZ());
    }

    /** Rotate a block pos around the north axis by the given rotation (from RoomKt). */
    static BlockPos rotateAroundNorth(BlockPos p, Rotation rot) {
        return switch (rot) {
            case NORTH -> new BlockPos(-p.getX(), p.getY(), -p.getZ());
            case WEST  -> new BlockPos(-p.getZ(), p.getY(),  p.getX());
            case SOUTH -> new BlockPos( p.getX(), p.getY(),  p.getZ());
            case EAST  -> new BlockPos( p.getZ(), p.getY(), -p.getX());
            default    -> p;
        };
    }


    public static final class Tile {
        private final Room owner;
        private final MapVec2i pos;
        private final MapVec2i placement;

        public Tile(Room owner, MapVec2i pos) {
            this.owner = owner;
            this.pos = pos;
            int x = (pos.getX() + 185) >> 5;
            int z = (pos.getZ() + 185) >> 5;
            this.placement = new MapVec2i(x * 20, z * 20);
        }

        public Room getOwner() { return owner; }
        public MapVec2i getPos() { return pos; }
        public MapVec2i getPlacement() { return placement; }
        public int getListIndex() {
            return (pos.getX() + 185) / 32 * 6 + (pos.getZ() + 185) / 32;
        }
    }

    public static final class StateUpdated {
        public final Room room;
        public final State old;
        public final State neu;

        public StateUpdated(Room room, State old, State neu) {
            this.room = room;
            this.old = old;
            this.neu = neu;
        }

        public Room getRoom() { return room; }
        public State getOld() { return old; }
        public State getNew() { return neu; }
    }
}
