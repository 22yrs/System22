package com.system22.feature.dungeon.map;

import com.google.gson.stream.JsonWriter;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.tree.CommandNode;
import com.system22.System22;
import com.system22.util.Background;
import com.system22.util.ChatUtil;
import com.system22.util.DevMode;
import com.system22.util.ErrorReport;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.chunk.EmptyLevelChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedOutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.GZIPOutputStream;

public final class RoomScan {

    private RoomScan() {}

    private static final Logger LOG = LoggerFactory.getLogger("System22/RoomScan");
    private static final String FEATURE = "Room Scan";
    private static final int MAX_MARGIN = 16;
    private static final int MAX_SIDE = 256;
    private static final long BUDGET_NS = 3_000_000L;
    private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
    private static final String USAGE = "/22 scanroom [y=<min>..<max>] [margin=<0-16>] [name=<room>] [box <x0> <y0> <z0> <x1> <y1> <z1>]";

    private static boolean tickRegistered;
    private static Job job;

    public static Path dir() {
        return FabricLoader.getInstance().getConfigDir().resolve("System22").resolve("room-scans");
    }

    public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        for (String alias : new String[]{"22", "s22", "system22"}) {
            CommandNode<FabricClientCommandSource> root = dispatcher.register(ClientCommands.literal(alias)
                .then(ClientCommands.literal("scanroom").requires(src -> DevMode.isActive())
                    .executes(ctx -> start(""))
                    .then(ClientCommands.argument("options", StringArgumentType.greedyString())
                        .executes(ctx -> start(StringArgumentType.getString(ctx, "options"))))));
            CommandNode<FabricClientCommandSource> node = root.getChild("scanroom");
            if (node != null) ErrorReport.command("E1223", "Room Scan Command", node);
        }
    }

    private static void fail(String code, String why) {
        LOG.warn("[{}] {} failed: {}", code, FEATURE, why);
        ChatUtil.msg("§cRoom Scan Failed§7 | " + why + " | Error " + code.substring(1));
    }

    private static int start(String options) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (player == null || level == null) return 0;
        if (job != null) {
            fail("E1234", "A scan is still running");
            return 0;
        }

        Integer ya = null, yb = null, margin = null;
        String name = null;
        int[] box = null;
        List<String> tokens;
        try {
            tokens = tokenize(options);
        } catch (IllegalArgumentException e) {
            fail("E1231", "A quote is not closed | " + USAGE);
            return 0;
        }
        try {
            for (int i = 0; i < tokens.size(); i++) {
                String t = tokens.get(i);
                String lower = t.toLowerCase(Locale.ROOT);
                if (lower.equals("box")) {
                    if (i + 6 >= tokens.size()) throw new IllegalArgumentException("box needs 6 numbers");
                    box = new int[6];
                    int[] base = { player.getBlockX(), player.getBlockY(), player.getBlockZ() };
                    for (int k = 0; k < 6; k++) box[k] = coord(tokens.get(i + 1 + k), base[k % 3]);
                    i += 6;
                } else if (lower.startsWith("y=")) {
                    String v = t.substring(2);
                    int sep = v.indexOf("..");
                    int len = 2;
                    if (sep < 0) { sep = v.indexOf(':'); len = 1; }
                    if (sep <= 0) throw new IllegalArgumentException("y needs <min>..<max>");
                    int a = Integer.parseInt(v.substring(0, sep).trim());
                    int b = Integer.parseInt(v.substring(sep + len).trim());
                    ya = Math.min(a, b);
                    yb = Math.max(a, b);
                } else if (lower.startsWith("margin=")) {
                    margin = Integer.parseInt(t.substring(7).trim());
                    if (margin < 0 || margin > MAX_MARGIN) throw new IllegalArgumentException("margin must be 0 to " + MAX_MARGIN);
                } else if (lower.startsWith("name=")) {
                    name = t.substring(5).replace('_', ' ').trim();
                    if (name.isEmpty()) throw new IllegalArgumentException("name is empty");
                } else {
                    throw new IllegalArgumentException("unknown option " + t);
                }
            }
        } catch (NumberFormatException e) {
            fail("E1231", "Not a number: " + e.getMessage() + " | " + USAGE);
            return 0;
        } catch (IllegalArgumentException e) {
            String why = e.getMessage();
            fail("E1231", Character.toUpperCase(why.charAt(0)) + why.substring(1) + " | " + USAGE);
            return 0;
        }

        Meta meta = new Meta();
        int x0, z0, x1, z1;
        boolean[] mask;
        int minY = level.getMinY();
        int maxY = level.getMaxY();
        if (box != null) {
            x0 = Math.min(box[0], box[3]); x1 = Math.max(box[0], box[3]);
            z0 = Math.min(box[2], box[5]); z1 = Math.max(box[2], box[5]);
            if (ya == null) { ya = Math.min(box[1], box[4]); yb = Math.max(box[1], box[4]); }
            if (margin != null && margin > 0) { x0 -= margin; z0 -= margin; x1 += margin; z1 += margin; }
            meta.name = name != null ? name : "manual";
            meta.type = Room.Type.UNKNOWN.name();
            meta.shape = Room.Shape.UNKNOWN.str;
            meta.rotation = Room.Rotation.NONE.name();
            meta.tiles = new int[0][];
            meta.height = null;
            meta.source = "manual";
            mask = null;
        } else {
            if (!DungeonState.isInDungeon()) {
                fail("E1226", "Not in a dungeon | Use box <x0> <y0> <z0> <x1> <y1> <z1> for other places");
                return 0;
            }
            Room.Tile tile = DungeonMap.roomPlayerIn();
            Room room = tile != null ? tile.getOwner() : null;
            if (room == null || room.getTiles().isEmpty()) {
                fail("E1227", "The map has no room where you stand | Use box <x0> <y0> <z0> <x1> <y1> <z1> for boss rooms");
                return 0;
            }
            RoomData data = room.getData();
            String mapName = data != null ? data.getName() : null;
            if (name == null && mapName == null) {
                fail("E1228", "The map hasn't named this room yet | Add name=<room>");
                return 0;
            }
            meta.name = name != null ? name : mapName;
            meta.type = room.getType() != null ? room.getType().name() : Room.Type.UNKNOWN.name();
            meta.shape = room.getShape() != null ? room.getShape().str : Room.Shape.UNKNOWN.str;
            meta.rotation = room.getRotation().name();
            meta.height = room.getHeight();
            meta.source = "map";
            int m = margin != null ? margin : 0;
            int tx0 = Integer.MAX_VALUE, tz0 = Integer.MAX_VALUE, tx1 = Integer.MIN_VALUE, tz1 = Integer.MIN_VALUE;
            Set<Long> cells = new LinkedHashSet<>();
            List<int[]> places = new ArrayList<>();
            for (Room.Tile t : room.getTiles()) {
                int px = t.getPos().getX(), pz = t.getPos().getZ();
                tx0 = Math.min(tx0, px - 15); tz0 = Math.min(tz0, pz - 15);
                tx1 = Math.max(tx1, px + 15); tz1 = Math.max(tz1, pz + 15);
                int cx = Math.floorDiv(px + 200, 32), cz = Math.floorDiv(pz + 200, 32);
                cells.add(cellKey(cx, cz));
                places.add(new int[]{ cx, cz });
            }
            meta.tiles = places.toArray(new int[0][]);
            x0 = tx0 - m; z0 = tz0 - m; x1 = tx1 + m; z1 = tz1 + m;
            mask = roomMask(x0, z0, x1 - x0 + 1, z1 - z0 + 1, cells, m);
        }

        if (x1 - x0 + 1 > MAX_SIDE || z1 - z0 + 1 > MAX_SIDE) {
            fail("E1232", "Box is " + (x1 - x0 + 1) + " x " + (z1 - z0 + 1) + " | Largest is " + MAX_SIDE + " x " + MAX_SIDE);
            return 0;
        }
        boolean fixedY = ya != null;
        int sy0 = fixedY ? Math.max(minY, ya) : minY;
        int sy1 = fixedY ? Math.min(maxY, yb) : maxY;
        if (sy0 > sy1) {
            fail("E1231", "y range is outside the world (" + minY + " to " + maxY + ")");
            return 0;
        }

        Job j = new Job();
        j.level = level;
        j.meta = meta;
        j.x0 = x0; j.z0 = z0; j.w = x1 - x0 + 1; j.d = z1 - z0 + 1;
        j.y0 = sy0; j.y1 = sy1; j.fixedY = fixedY;
        j.mask = mask;
        j.player = new double[]{ player.getX(), player.getY(), player.getZ() };
        j.yaw = player.getYRot();
        j.pitch = player.getXRot();
        ServerData server = mc.getCurrentServer();
        j.server = server != null ? server.ip : "singleplayer";
        job = j;
        if (!tickRegistered) {
            tickRegistered = true;
            ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E1224", "Room Scan Copy", RoomScan::tick));
        }
        return 1;
    }

    private static long cellKey(int cx, int cz) {
        return ((long) cx << 32) | (cz & 0xFFFFFFFFL);
    }

    private static boolean inCells(int x, int z, Set<Long> cells) {
        int cx = Math.floorDiv(x + 200, 32), cz = Math.floorDiv(z + 200, 32);
        int ox = Math.floorMod(x + 200, 32), oz = Math.floorMod(z + 200, 32);
        boolean gx = ox == 31, gz = oz == 31;
        if (!cells.contains(cellKey(cx, cz))) return false;
        if (gx && !cells.contains(cellKey(cx + 1, cz))) return false;
        if (gz && !cells.contains(cellKey(cx, cz + 1))) return false;
        return !(gx && gz) || cells.contains(cellKey(cx + 1, cz + 1));
    }

    private static boolean[] roomMask(int x0, int z0, int w, int d, Set<Long> cells, int margin) {
        boolean[] base = new boolean[w * d];
        for (int i = 0; i < w; i++)
            for (int k = 0; k < d; k++)
                base[i * d + k] = inCells(x0 + i, z0 + k, cells);
        if (margin == 0) return base;
        boolean[] rows = new boolean[w * d];
        for (int i = 0; i < w; i++)
            for (int k = 0; k < d; k++) {
                boolean on = false;
                for (int a = Math.max(0, i - margin); a <= Math.min(w - 1, i + margin) && !on; a++) on = base[a * d + k];
                rows[i * d + k] = on;
            }
        boolean[] out = new boolean[w * d];
        for (int i = 0; i < w; i++)
            for (int k = 0; k < d; k++) {
                boolean on = false;
                for (int b = Math.max(0, k - margin); b <= Math.min(d - 1, k + margin) && !on; b++) on = rows[i * d + b];
                out[i * d + k] = on;
            }
        return out;
    }

    private static int coord(String s, int base) {
        if (s.startsWith("~")) return base + (s.length() == 1 ? 0 : Integer.parseInt(s.substring(1)));
        return Integer.parseInt(s);
    }

    private static List<String> tokenize(String s) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean quoted = false, any = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"') { quoted = !quoted; any = true; continue; }
            if (!quoted && Character.isWhitespace(c)) {
                if (any) { out.add(cur.toString()); cur.setLength(0); any = false; }
                continue;
            }
            cur.append(c);
            any = true;
        }
        if (quoted) throw new IllegalArgumentException("a quote is not closed");
        if (any) out.add(cur.toString());
        return out;
    }

    private static void tick(Minecraft mc) {
        Job j = job;
        if (j == null) return;
        if (mc.level != j.level || mc.player == null) {
            job = null;
            fail("E1233", "You left the world before the scan finished");
            return;
        }
        long deadline = System.nanoTime() + BUDGET_NS;
        long started = System.nanoTime();
        j.ticks++;
        int total = j.w * j.d;
        while (j.col < total) {
            int c = j.col++;
            if (j.mask != null && !j.mask[c]) continue;
            copyColumn(j, j.x0 + c / j.d, j.z0 + c % j.d);
            if ((c & 15) == 0 && System.nanoTime() > deadline) { j.copyNs += System.nanoTime() - started; return; }
        }
        j.copyNs += System.nanoTime() - started;
        job = null;
        LOG.info("{} copied {} blocks in {} ticks, {} ms on the client thread ({} chunks not loaded)",
                FEATURE, j.count, j.ticks, j.copyNs / 1_000_000, j.unloaded.size());
        if (j.count == 0) {
            if (!j.unloaded.isEmpty()) fail("E1230", "None of the " + j.unloaded.size() + " chunks are loaded | Walk closer");
            else fail("E1230", "No blocks found in the box");
            return;
        }
        Snapshot snap = new Snapshot(j);
        Background.IO.execute(() -> write(snap));
    }

    private static void copyColumn(Job j, int x, int z) {
        int cx = x >> 4, cz = z >> 4;
        if (j.chunk == null || j.cx != cx || j.cz != cz) {
            j.cx = cx; j.cz = cz;
            LevelChunk ch = j.level.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, false);
            j.chunk = ch instanceof EmptyLevelChunk ? null : ch;
            if (j.chunk == null) j.unloaded.add(cellKey(cx, cz));
        }
        LevelChunk chunk = j.chunk;
        if (chunk == null) return;
        LevelChunkSection[] sections = chunk.getSections();
        int baseY = chunk.getMinY();
        int lx = x & 15, lz = z & 15;
        int first = Math.max(0, (j.y0 - baseY) >> 4);
        int last = Math.min(sections.length - 1, (j.y1 - baseY) >> 4);
        for (int si = first; si <= last; si++) {
            LevelChunkSection sec = sections[si];
            if (sec == null || sec.hasOnlyAir()) continue;
            int secY = baseY + (si << 4);
            int ya = Math.max(j.y0, secY), yb = Math.min(j.y1, secY + 15);
            for (int y = ya; y <= yb; y++) {
                BlockState st = sec.getBlockState(lx, y - secY, lz);
                if (st.isAir()) continue;
                j.add(x, y, z, st);
            }
        }
    }

    private static String stateString(BlockState st) {
        String id = BuiltInRegistries.BLOCK.getKey(st.getBlock()).toString();
        if (st.getProperties().isEmpty()) return id;
        List<Property<?>> props = new ArrayList<>(st.getProperties());
        props.sort(Comparator.comparing(Property::getName));
        StringBuilder sb = new StringBuilder(id).append('[');
        for (int i = 0; i < props.size(); i++) {
            if (i > 0) sb.append(',');
            Property<?> p = props.get(i);
            sb.append(p.getName()).append('=').append(valueName(st, p));
        }
        return sb.append(']').toString();
    }

    private static <T extends Comparable<T>> String valueName(BlockState st, Property<T> p) {
        return p.getName(st.getValue(p));
    }

    private static String safeName(String name) {
        String s = name.replaceAll("[^A-Za-z0-9-]+", "_").replaceAll("^_+|_+$", "");
        return s.isEmpty() ? "room" : s;
    }

    private static void write(Snapshot s) {
        Path file = null;
        Path tmp = null;
        try {
            Path dir = dir();
            Files.createDirectories(dir);
            String base = safeName(s.meta.name) + "_" + s.fileTime;
            file = dir.resolve(base + ".json.gz");
            for (int n = 2; Files.exists(file); n++) file = dir.resolve(base + "-" + n + ".json.gz");
            tmp = dir.resolve(file.getFileName() + ".part");
            try (Writer out = new OutputStreamWriter(new GZIPOutputStream(new BufferedOutputStream(Files.newOutputStream(tmp), 1 << 16), 1 << 16), StandardCharsets.UTF_8);
                 JsonWriter w = new JsonWriter(out)) {
                writeJson(w, s);
            }
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            String fileName = file.getFileName().toString();
            String path = file.toString();
            LOG.info("{} wrote {} ({} blocks, {} palette entries)", FEATURE, path, s.count, s.palette.length);
            Minecraft.getInstance().execute(() -> {
                ChatUtil.msgHover("Room Scan | " + s.meta.name + " | " + String.format(Locale.ROOT, "%,d", s.count)
                        + (s.count == 1 ? " block | " : " blocks | ") + fileName, path);
                if (s.unloaded.length > 0) {
                    String code = "E1229";
                    LOG.warn("[{}] {} skipped {} unloaded chunks", code, FEATURE, s.unloaded.length);
                    ChatUtil.msg("§eRoom Scan§7 | " + s.unloaded.length + (s.unloaded.length == 1 ? " chunk wasn't" : " chunks weren't")
                            + " loaded and got skipped | Error " + code.substring(1));
                }
            });
        } catch (Throwable t) {
            try { if (tmp != null) Files.deleteIfExists(tmp); } catch (Throwable ignored) {}
            Minecraft.getInstance().execute(() -> {
                ErrorReport.send("E1225", "Room Scan Save", t);
                ChatUtil.msg("§cRoom Scan Failed§7 | The file couldn't be saved | Error 1225");
            });
        }
    }

    private static void writeJson(JsonWriter w, Snapshot s) throws java.io.IOException {
        w.beginObject();
        w.name("format").value("system22-room-scan");
        w.name("version").value(1);
        w.name("minecraft").value(System22.MC_VERSION);
        w.name("data_version").value(SharedConstants.getCurrentVersion().dataVersion().version());
        w.name("mod_version").value(System22.MOD_VERSION);
        w.name("scanned_at").value(s.scannedAt);
        w.name("server").value(s.server);
        w.name("room").beginObject();
        w.name("name").value(s.meta.name);
        w.name("type").value(s.meta.type);
        w.name("shape").value(s.meta.shape);
        w.name("rotation").value(s.meta.rotation);
        w.name("tiles").beginArray();
        for (int[] t : s.meta.tiles) w.beginArray().value(t[0]).value(t[1]).endArray();
        w.endArray();
        w.name("height");
        if (s.meta.height == null) w.nullValue(); else w.value(s.meta.height);
        w.name("source").value(s.meta.source);
        w.endObject();
        w.name("box").beginArray();
        for (int v : s.box) w.value(v);
        w.endArray();
        w.name("player").beginObject();
        w.name("x").value(s.player[0]);
        w.name("y").value(s.player[1]);
        w.name("z").value(s.player[2]);
        w.name("yaw").value((Number) Float.valueOf(s.yaw));
        w.name("pitch").value((Number) Float.valueOf(s.pitch));
        w.endObject();
        w.name("palette").beginArray();
        for (BlockState st : s.palette) w.value(stateString(st));
        w.endArray();
        w.name("blocks").beginArray();
        int[] b = s.blocks;
        for (int i = 0; i < s.count; i++) {
            int o = i * 4;
            w.beginArray().value(b[o]).value(b[o + 1]).value(b[o + 2]).value(b[o + 3]).endArray();
        }
        w.endArray();
        w.name("unloaded_chunks").beginArray();
        for (long k : s.unloaded) w.beginArray().value((int) (k >> 32)).value((int) k).endArray();
        w.endArray();
        w.endObject();
    }

    private static final class Meta {
        String name, type, shape, rotation, source;
        int[][] tiles;
        Integer height;
    }

    private static final class Job {
        ClientLevel level;
        Meta meta;
        int x0, z0, w, d, y0, y1;
        boolean fixedY;
        boolean[] mask;
        double[] player;
        float yaw, pitch;
        String server;
        int col;
        int cx, cz;
        LevelChunk chunk;
        final Set<Long> unloaded = new LinkedHashSet<>();
        final Map<BlockState, Integer> paletteIndex = new IdentityHashMap<>();
        final List<BlockState> palette = new ArrayList<>();
        int[] blocks = new int[4096];
        int count;
        int minFound = Integer.MAX_VALUE, maxFound = Integer.MIN_VALUE;
        int ticks;
        long copyNs;
        final String fileTime = LocalDateTime.now().format(FILE_TIME);
        final String scannedAt = OffsetDateTime.now().truncatedTo(ChronoUnit.SECONDS).toString();

        void add(int x, int y, int z, BlockState st) {
            Integer idx = paletteIndex.get(st);
            if (idx == null) {
                idx = palette.size();
                paletteIndex.put(st, idx);
                palette.add(st);
            }
            int o = count * 4;
            if (o + 4 > blocks.length) blocks = Arrays.copyOf(blocks, blocks.length * 2);
            blocks[o] = x; blocks[o + 1] = y; blocks[o + 2] = z; blocks[o + 3] = idx;
            count++;
            if (y < minFound) minFound = y;
            if (y > maxFound) maxFound = y;
        }
    }

    private static final class Snapshot {
        final Meta meta;
        final int[] box;
        final double[] player;
        final float yaw, pitch;
        final String server, fileTime, scannedAt;
        final BlockState[] palette;
        final int[] blocks;
        final int count;
        final long[] unloaded;

        Snapshot(Job j) {
            meta = j.meta;
            int y0 = j.fixedY ? j.y0 : j.minFound;
            int y1 = j.fixedY ? j.y1 : j.maxFound;
            box = new int[]{ j.x0, y0, j.z0, j.x0 + j.w - 1, y1, j.z0 + j.d - 1 };
            player = j.player;
            yaw = j.yaw;
            pitch = j.pitch;
            server = j.server;
            fileTime = j.fileTime;
            scannedAt = j.scannedAt;
            palette = j.palette.toArray(new BlockState[0]);
            blocks = j.blocks;
            count = j.count;
            unloaded = new long[j.unloaded.size()];
            int i = 0;
            for (long k : j.unloaded) unloaded[i++] = k;
        }
    }
}
