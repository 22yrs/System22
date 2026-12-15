package com.system22.feature.dungeon.map;

import com.system22.data.DataStore;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.List;
import java.util.function.Predicate;

public final class Door {

    public enum Type { BLOOD, NORMAL, WITHER }

    private final MapVec2i pos;
    private Type type;
    private final List<Room.Tile> rooms;
    private boolean locked;
    private boolean sighted;

    public Door(MapVec2i pos, Type type, List<Room.Tile> rooms) {
        this.pos = pos;
        this.type = type;
        this.rooms = rooms;
        this.locked = (type == Type.WITHER || type == Type.BLOOD);
        for (Room.Tile t : rooms) {
            if (t.getOwner() != null) t.getOwner().getDoors().add(this);
        }
    }

    public MapVec2i getPos() { return pos; }
    public Type getType() { return type; }
    public void setType(Type t) { this.type = t; }
    public List<Room.Tile> getRooms() { return rooms; }
    public boolean getLocked() { return locked; }
    public void setLocked(boolean b) { this.locked = b; }

    public boolean getSeen() {
        for (Room.Tile t : rooms) {
            Room r = t.getOwner();
            if (r != null && r.getState() != Room.State.UNDISCOVERED && r.getState() != Room.State.UNOPENED) {
                return true;
            }
        }
        return false;
    }

    public boolean getPrevisited() {
        if (rooms.isEmpty()) return false;
        for (Room.Tile t : rooms) {
            Room r = t.getOwner();
            if (r == null || !r.isPrevisited()) return false;
        }
        return true;
    }

    boolean getSighted() { return sighted && DataStore.settings.mapSeenRooms; }
    void sight() { sighted = true; }

    boolean canBeSighted() {
        if (sighted || getSeen()) return false;
        for (Room.Tile t : rooms) {
            if (t.getOwner() != null && t.getOwner().getState() == Room.State.UNOPENED) return true;
        }
        return false;
    }

    private float geomThickness = Float.NaN;
    private float placeX, placeZ;
    private int sizeX, sizeZ;

    private void ensureGeometry() {
        float thickness = DataStore.settings.mapDoorThickness;
        if (thickness == geomThickness) return;
        geomThickness = thickness;

        int x = (pos.getX() + 185) >> 4;
        int z = (pos.getZ() + 185) >> 4;
        int xEven = x % 2, zEven = z % 2;
        float t = (16f - thickness) / 2f;
        placeX = (x >> 1) * 20f + xEven * 16f + (xEven ^ 1) * t;
        placeZ = (z >> 1) * 20f + zEven * 16f + (zEven ^ 1) * t;

        int it = (int) thickness;
        sizeX = (xEven ^ 1) * it + xEven * 4;
        sizeZ = (zEven ^ 1) * it + zEven * 4;
    }

    public void render(GuiGraphicsExtractor context) {
        ensureGeometry();
        if (sizeX == 0 && sizeZ == 0) return;
        var matrices = context.pose();
        matrices.pushMatrix();
        matrices.translate(placeX, placeZ);
        context.fill(0, 0, sizeX, sizeZ, color());
        matrices.popMatrix();
    }

    void renderRoomsBehind(GuiGraphicsExtractor context) {
        for (Room.Tile t : rooms) {
            if (t.getOwner() == null || t.getOwner().isDrawnAt(t)) continue;
            int x = t.getPlacement().getX(), z = t.getPlacement().getZ();
            context.fill(x, z, x + 16, z + 16, DataStore.settings.mapUnopenedRoomColor);
        }
    }

    private int color() {
        boolean noInfo = false;
        for (Room.Tile t : rooms) {
            Room r = t.getOwner();
            if (r != null && (r.getState() == Room.State.UNDISCOVERED || r.getState() == Room.State.UNOPENED)) {
                noInfo = true;
                break;
            }
        }
        boolean legit = MapColors.legit();
        float dm = DataStore.settings.mapDarkenMultiplier;
        var s = DataStore.settings;

        if (legit && noInfo) {
            return switch (type) {
                case BLOOD  -> locked ? MapColors.darker(s.mapBloodDoorColor, dm) : s.mapBloodDoorColor;
                case WITHER -> locked ? MapColors.darker(s.mapWitherDoorColor, dm) : s.mapWitherDoorColor;
                case NORMAL -> s.mapUnopenedDoorColor;
            };
        }
        int color = cheatingColor();
        return noInfo ? MapColors.darker(color, dm) : color;
    }

    private int cheatingColor() {
        var s = DataStore.settings;
        switch (type) {
            case BLOOD:
                return s.mapBloodDoorColor;
            case WITHER: {
                if (locked) return s.mapWitherDoorColor;
                Room.Type found = firstOwnerType(t -> t != Room.Type.NORMAL);
                return found == Room.Type.FAIRY ? s.mapFairyDoorColor : s.mapNormalDoorColor;
            }
            case NORMAL:
            default: {
                if (DataStore.settings.mapDoorGay) return s.mapNormalDoorColor;
                Room.Type t2 = firstOwnerType(t -> t != Room.Type.NORMAL && t != Room.Type.FAIRY);
                if (t2 == null) return s.mapNormalDoorColor;
                return switch (t2) {
                    case ENTRANCE -> s.mapEntranceDoorColor;
                    case BLOOD    -> s.mapBloodDoorColor;
                    case CHAMPION -> s.mapChampionDoorColor;
                    case FAIRY    -> s.mapFairyDoorColor;
                    case PUZZLE   -> s.mapPuzzleDoorColor;
                    case RARE     -> s.mapRareDoorColor;
                    case TRAP     -> s.mapTrapDoorColor;
                    case NORMAL, UNKNOWN -> s.mapNormalDoorColor;
                };
            }
        }
    }

    private Room.Type firstOwnerType(Predicate<Room.Type> pred) {
        for (Room.Tile t : rooms) {
            Room r = t.getOwner();
            if (r != null && pred.test(r.getType())) return r.getType();
        }
        return null;
    }
}
