package com.system22.feature.dungeon.map;

import com.system22.data.DataStore;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class Room {

    private static final String WATERMARK = "System22 map by 22yrs, s22-map-22yrs-0b7e";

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
    private boolean previsited;
    private boolean sighted;
    private boolean walked;
    private final LongOpenHashSet seenBlocks = new LongOpenHashSet();
    private int looks;
    private Room fitOf;
    int fitKey = Integer.MIN_VALUE;
    Room fitGhost;

    private int[] guessCache;
    private int guessVersion = Integer.MIN_VALUE;
    private int[] guessColors;
    private int guessColorsKey = -1, guessCode = -1, guessFallback;
    private boolean guessEven;
    private String splitSource;
    private String[] splitName;
    private MapVec2i textPlacementCache;
    private int textPlacementKey = Integer.MIN_VALUE;
    private final int[] singleColor = new int[1];
    private MapVec2i boundsTopLeft;
    private MapVec2i boundsBottomRight;
    private int boundsTileCount = -1;

    public Room(Type type, Shape shape, RoomData data, Integer height) {
        this.type = type;
        this.shape = shape;
        this.data = data;
        this.height = height;
    }

    public Room(RoomData data, int height) {
        this(data.getType(), data.getShape(), data, height);
    }

    public Type getType() { return type; }
    public void setType(Type t) { this.type = t; }
    public Shape getShape() { return shape; }
    public void setShape(Shape s) { this.shape = s; }
    public RoomData getData() { return data; }
    public void setData(RoomData d) { this.data = d; }
    public Integer getHeight() { return height; }
    public void setHeight(Integer h) { this.height = h; }
    public List<Tile> getTiles() { return tiles; }
    public List<MapVec2i> getPlaces() { return places; }
    public State getState() { return state; }
    public void setClayPos(BlockPos p) { this.clayPos = p; }
    public Rotation getRotation() { return rotation; }
    public void setRotation(Rotation r) { this.rotation = r; }
    public Set<Door> getDoors() { return doors; }
    public MapVec2i getEntryTile() { return entryTile; }
    public boolean isKnown1x1() { return known1x1; }
    public void setKnown1x1(boolean b) { this.known1x1 = b; }
    public boolean getSpecialTile() { return specialTile; }
    public boolean getRushRoom() { return rushRoom; }
    public void setRushRoom(boolean b) { this.rushRoom = b; }
    public void setMimic(boolean b) { this.mimic = b; }
    public boolean isPrevisited() { return previsited; }
    public void setPrevisited(boolean b) { this.previsited = b; }

    void walk() { walked = true; }
    private State shown() { return walked && (state == State.UNOPENED || state == State.UNDISCOVERED) ? State.DISCOVERED : state; }
    private boolean unopened() { State s = shown(); return s == State.UNOPENED || s == State.UNDISCOVERED; }
    public boolean shownOpened() { return !unopened(); }
    public boolean known() { return previsited || (sighted && DataStore.settings.mapSeenRooms); }
    boolean canBeSighted() { return !sighted && unopened(); }

    boolean isDrawnAt(Tile tile) {
        if (known() || walked) return true;
        return state == State.UNOPENED && entryTile != null
                && entryTile.getX() * 20 == tile.getPlacement().getX() && entryTile.getZ() * 20 == tile.getPlacement().getZ();
    }

    void look(LongOpenHashSet blocks) {
        seenBlocks.addAll(blocks);
        if (blocks.size() >= 8) looks++;
        int n = seenBlocks.size();
        int needed = n < 60 ? Integer.MAX_VALUE : n < 100 ? 5 : n < 150 ? 4 : n < 200 ? 3 : 2;
        if (data != null && looks >= needed) sighted = true;
    }

    void addLooks(Room other) {
        sighted |= other.sighted;
        walked |= other.walked;
        seenBlocks.addAll(other.seenBlocks);
        looks = Math.max(looks, other.looks);
    }

    public void updateState(MapVec2i placement, int color) {
        if (state == State.GREEN && data != null && "Golden Oasis".equals(data.getName())) {
            return;
        }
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
    }

    private int[] color() {
        boolean legit = MapColors.legit();
        float dm = DataStore.settings.mapDarkenMultiplier;
        var s = DataStore.settings;

        boolean mimicPeek = mimic && s.mapMimicOnInsight && MapColors.peeking()
                && !s.mapInsightLegit;

        if (legit && shown() == State.UNOPENED && !mimicPeek && !known()) {
            if (known1x1) {
                int seen = 0;
                for (Door d : doors) if (d.getSeen()) seen++;
                if (seen == 1) {
                    guessCode = -1;
                    guessEven = false;
                    if (s.mapGuessSpecial && entryTile != null) {
                        int code = GuessColors.held(entryTile.getZ() * 6 + entryTile.getX());
                        if (code >= 0) {
                            int key = ((code * 31 + SpecialColumn.guessVersion()) * 31 + s.mapRareRoomColor) * 31 + s.mapUnopenedRoomColor;
                            if (key != guessColorsKey) { guessColors = code == 0 ? null : GuessColors.colors(code); guessColorsKey = key; }
                            guessCode = code;
                            return guessColors == null ? single(s.mapUnopenedRoomColor) : guessColors;
                        }
                    }
                    int version = SpecialColumn.guessVersion();
                    if (guessCache == null || guessVersion != version) {
                        int[] kinds = SpecialColumn.roomKindGuess(this);
                        int fallback = 0;
                        for (int i = kinds.length - 1; i >= 0; i--) fallback = fallback * 16 + kinds[i] + 1;
                        guessFallback = fallback;
                        guessCache = GuessColors.colors(fallback);
                        guessVersion = version;
                    }
                    guessCode = guessFallback;
                    guessEven = true;
                    return guessCache;
                }
            }
            if (type == Type.BLOOD) return single(MapColors.darker(s.mapBloodRoomColor, dm));
            return single(s.mapUnopenedRoomColor);
        }

        int base;
        if (mimic && ((s.mapRoomAdditionsMimic && !legit) || mimicPeek)) {
            base = s.mapMimicRoomColor;
        } else if (type == Type.UNKNOWN) {
            return single(s.mapUnopenedRoomColor);
        } else {
            base = MapColors.roomColor(type);
        }
        if (!unopened()) return single(base);
        return single(MapColors.darker(base, dm));
    }

    private int[] single(int color) {
        singleColor[0] = color;
        return singleColor;
    }

    private void updateBounds() {
        if (boundsTileCount == tiles.size()) return;
        boundsTileCount = tiles.size();
        MapVec2i topLeft = tiles.get(0).getPlacement();
        MapVec2i bottomRight = topLeft;
        int minKey = key(topLeft), maxKey = minKey;
        for (Tile t : tiles) {
            int k = key(t.getPlacement());
            if (k < minKey) { minKey = k; topLeft = t.getPlacement(); }
            if (k > maxKey) { maxKey = k; bottomRight = t.getPlacement(); }
        }
        boundsTopLeft = topLeft;
        boundsBottomRight = bottomRight;
    }

    Room makeGhost(int[] cells) {
        Room g = new Room(type, shape, data, height);
        g.fitOf = this;
        for (int c : cells) {
            Tile t = new Tile(g, new MapVec2i(c / 6 * 32 - 185, c % 6 * 32 - 185));
            g.tiles.add(t);
            g.places.add(t.getPos().add(new MapVec2i(185, 185)).divide(32));
        }
        Scan.updateRotationOffShape(g);
        return g;
    }

    private Room ghost() {
        if (fitOf != null) return null;
        Room g = RoomFit.ghost(this);
        if (g == null) return null;
        g.state = state;
        g.walked = walked;
        g.previsited = previsited;
        g.sighted = sighted;
        g.mimic = mimic;
        g.entryTile = entryTile;
        g.specialTile = specialTile;
        return g;
    }

    public void render(GuiGraphicsExtractor context) {
        Room whole = ghost();
        if (whole != null) { whole.render(context); return; }
        boolean legit = MapColors.legit();
        State shown = shown();
        if (legit && shown == State.UNDISCOVERED && !known()) return;

        var matrices = context.pose();

        if (legit && shown == State.UNOPENED && !known()) {
            if (entryTile == null) return;
            MapVec2i e = entryTile;
            matrices.pushMatrix();
            matrices.translate(e.getX() * 20f, e.getZ() * 20f);
            guessCode = -1;
            int[] c = color();
            if (guessCode > 0) GuessColors.special(context, e.getZ() * 6 + e.getX(), guessCode, guessEven);
            else switch (c.length) {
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
        updateBounds();
        MapVec2i topLeft = boundsTopLeft;
        MapVec2i bottomRight = boundsBottomRight;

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
                && !DungeonScore.princeKilled && !(legit && unopened() && !previsited)) {
            matrices.pushMatrix();
            matrices.translate(bottomRight.getX() + 9f, bottomRight.getZ() + 10f);
            matrices.scale(0.7f);
            context.blit(RenderPipelines.GUI_TEXTURED, MapTextures.PRINCE_CROWN, 0, 0, 0f, 0f, 10, 10, 10, 10, -1);
            matrices.popMatrix();
        }
    }

    public void renderName(GuiGraphicsExtractor context) {
        Room whole = ghost();
        if (whole != null) { whole.renderName(context); return; }
        Minecraft mc = Minecraft.getInstance();
        var matrices = context.pose();
        int fontHeight = mc.font.lineHeight;
        boolean legit = MapColors.legit();
        State shown = shown();

        boolean showName = !(legit && !known() && unopened()
                || type == Type.FAIRY
                || data == null
                || data.getName() == null);

        if (showName) {
            String name = data.getName();
            if (splitName == null || splitSource != name) {
                splitSource = name;
                splitName = name.split(" ");
            }
            int mode = DataStore.settings.mapRoomText;
            int names = mode == 1 ? 0 : splitName.length;
            int found = mode == 0 ? -2 : secretsFound();
            int lines = names + (found == -2 ? 0 : 1);
            if (lines == 0) return;
            double gui = mc.getWindow().getGuiScale();
            float unit = matrices.m00();
            float nameScale = DataStore.settings.mapTextScaling * (2f / 3f);
            if (DataStore.settings.mapCrispText) nameScale = (float) (Math.max(1, Math.ceil(gui * unit * nameScale - 0.501)) / (gui * unit));
            float textFactor = 1.0f / Math.max(0.01f, nameScale);
            float defaultHeight = 8f - (float) fontHeight / (2f * textFactor)
                    - (int) ((lines - 1) / 2.0 * (fontHeight / textFactor));
            MapVec2i placement = textPlacement();
            int nameColor = switch (shown) {
                case GREEN -> 0xFF00FF00;
                case CLEARED -> 0xFFFFFFFF;
                case DISCOVERED -> 0xFF646464;
                case FAILED -> 0xFFFF0000;
                default -> previsited ? 0xFF555555 : 0xFFFFFFFF;
            };
            for (int index = 0; index < lines; index++) {
                boolean count = index >= names;
                String text = count ? (found < 0 ? "?" : found) + "/" + data.getSecrets() : splitName[index];
                int color = !count ? nameColor : found < 0 || found == 0 ? 0xFFAAAAAA : found >= data.getSecrets() ? 0xFF55FF55 : 0xFFFFFF55;
                float half = (mc.font.width(text) / 2) * nameScale;
                float lineX = snap(placement.getX() + 8f - half, unit, matrices.m20(), gui) + half;
                float lineY = snap(placement.getZ() + index * (fontHeight / textFactor) + defaultHeight, matrices.m11(), matrices.m21(), gui);
                int left = -(mc.font.width(text) / 2);
                if (DataStore.settings.mapNameOutline) {
                    float px = (float) (1.0 / (gui * unit));
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            if (dx == 0 && dz == 0) continue;
                            matrices.pushMatrix();
                            matrices.translate(lineX + dx * px, lineY + dz * px);
                            matrices.scale(nameScale);
                            context.text(mc.font, text, left, 0, 0xFF000000, false);
                            matrices.popMatrix();
                        }
                    }
                }
                matrices.pushMatrix();
                matrices.translate(lineX, lineY);
                matrices.scale(nameScale);
                context.text(mc.font, text, left, 0, color, !DataStore.settings.mapNameOutline);
                matrices.popMatrix();
            }
            return;
        }

        var resource = switch (shown) {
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
        if ((resource == MapTextures.GREEN_CHECK || resource == MapTextures.WHITE_CHECK) && !DataStore.settings.mapCheckmarks) return;

        int px, pz;
        if (shown == State.UNOPENED) {
            if (entryTile == null) return;
            px = entryTile.getX() * 20;
            pz = entryTile.getZ() * 20;
        } else {
            MapVec2i placement = textPlacement();
            px = placement.getX();
            pz = placement.getZ();
        }
        context.blit(RenderPipelines.GUI_TEXTURED, resource,
                px + 2, pz + 2, 0f, 0f, 12, 12, 12, 12, -1);
    }

    private int secretsFound() {
        if (data == null || data.getSecrets() <= 0 || type == Type.PUZZLE || type == Type.ENTRANCE || type == Type.BLOOD || type == Type.FAIRY) return -2;
        return shown() == State.GREEN ? data.getSecrets() : RoomSecretCounts.found(data);
    }

    static void renderChance(GuiGraphicsExtractor context, int percent) {
        if (percent < 0 || DataStore.settings.mapTextScaling <= 0) return;
        Minecraft mc = Minecraft.getInstance();
        var matrices = context.pose();
        String text = percent + "%";
        double gui = mc.getWindow().getGuiScale();
        float unit = matrices.m00();
        int pixels = Math.max(1, (int) Math.floor(gui * unit * DataStore.settings.mapTextScaling + 0.01));
        float scale = (float) (pixels / (gui * unit));
        float x = snap(8f - (mc.font.width(text) - 1) * scale / 2f, unit, matrices.m20(), gui);
        float y = snap(8f - 7 * scale / 2f, matrices.m11(), matrices.m21(), gui);
        matrices.pushMatrix();
        matrices.translate(x, y);
        matrices.scale(scale);
        context.text(mc.font, text, 0, 0, 0xFFFFFFFF);
        matrices.popMatrix();
    }

    private static float snap(float v, float scale, float offset, double gui) {
        return (float) ((Math.round((v * scale + offset) * gui) / gui - offset) / scale);
    }

    public Tile roomTile(MapVec2i pos) {
        for (Tile t : tiles) if (pos.equals(t.getPos())) return null;
        Tile tile = new Tile(this, pos);
        tiles.add(tile);
        places.add(pos.add(new MapVec2i(185, 185)).divide(32));
        Scan.roomsList[(pos.getX() + 185) / 32 * 6 + (pos.getZ() + 185) / 32] = tile;
        return tile;
    }

    private Tile minKeyTile() {
        Tile best = tiles.get(0);
        int bestKey = key(best.getPos());
        for (Tile t : tiles) {
            int k = key(t.getPos());
            if (k < bestKey) { bestKey = k; best = t; }
        }
        return best;
    }

    public MapVec2i topLeftTilePlacement() {
        return minKeyTile().getPlacement();
    }

    public MapVec2i textPlacement() {
        int key = rotation.ordinal() * 1000 + tiles.size() * 2 + (DataStore.settings.mapTextCenter ? 1 : 0);
        if (textPlacementCache != null && textPlacementKey == key) return textPlacementCache;
        MapVec2i placement = computeTextPlacement();
        textPlacementCache = placement;
        textPlacementKey = key;
        return placement;
    }

    private MapVec2i computeTextPlacement() {
        if (rotation == Rotation.NONE || !DataStore.settings.mapTextCenter) {
            return topLeftTilePlacement();
        }
        if (shape == Shape.SL && tiles.size() > 2) {
            MapVec2i topLeft = minKeyTile().getPlacement();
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

    public BlockPos offset(BlockPos blockPos) {
        BlockPos.MutableBlockPos out = offset(blockPos, new BlockPos.MutableBlockPos());
        return out == null ? null : out.immutable();
    }

    public BlockPos.MutableBlockPos offset(BlockPos p, BlockPos.MutableBlockPos out) {
        if (clayPos == null) return null;
        int x = p.getX(), z = p.getZ();
        return switch (rotation) {
            case NORTH -> out.set(clayPos.getX() - x, p.getY(), clayPos.getZ() - z);
            case WEST  -> out.set(clayPos.getX() - z, p.getY(), clayPos.getZ() + x);
            case EAST  -> out.set(clayPos.getX() + z, p.getY(), clayPos.getZ() - x);
            default    -> out.set(clayPos.getX() + x, p.getY(), clayPos.getZ() + z);
        };
    }

    public BlockPos getOffset(BlockPos worldPos) {
        if (clayPos == null) return null;
        BlockPos relative = worldPos.offset(-clayPos.getX(), 0, -clayPos.getZ());
        return rotateAroundNorth(relative, inverseRotation(rotation));
    }

    static BlockPos rotateAroundNorth(BlockPos p, Rotation rot) {
        return switch (rot) {
            case NORTH -> new BlockPos(-p.getX(), p.getY(), -p.getZ());
            case WEST  -> new BlockPos(-p.getZ(), p.getY(),  p.getX());
            case SOUTH -> new BlockPos( p.getX(), p.getY(),  p.getZ());
            case EAST  -> new BlockPos( p.getZ(), p.getY(), -p.getX());
            default    -> p;
        };
    }

    private static Rotation inverseRotation(Rotation rot) {
        return switch (rot) {
            case WEST -> Rotation.EAST;
            case EAST -> Rotation.WEST;
            default   -> rot;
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
    }
}
