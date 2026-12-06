package com.system22.feature.performance;

import com.system22.data.DataStore;
import com.system22.feature.dungeon.map.Door;
import com.system22.feature.dungeon.map.DungeonPlayers;
import com.system22.feature.dungeon.map.DungeonState;
import com.system22.feature.dungeon.map.MapVec2i;
import com.system22.feature.dungeon.map.Room;
import com.system22.feature.dungeon.map.Scan;
import com.system22.mixin.SectionOcclusionGraphAccessor;
import com.system22.util.Location;
import net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.Map;

public final class RoomCulling {

    private static final int GRID = 6, SPAN = 32, MIN = -201, MAX = MIN + GRID * SPAN - 1, SEC_MIN = -13, SEC_N = 13;
    private static final double MARGIN = 0.12, NEAR = 1.5, DOOR_HALF = 2.5, KEEP_NEAR_SQ = 16, TWO_PI = 2 * Math.PI;
    private static final long HOLD_NS = 500_000_000L;
    private static final boolean SODIUM = FabricLoader.getInstance().isModLoaded("sodium");

    public static volatile boolean active;

    private static final boolean[] tileCulled = new boolean[GRID * GRID], nextTiles = new boolean[GRID * GRID];
    private static final boolean[] sectionCulled = new boolean[SEC_N * SEC_N], nextSections = new boolean[SEC_N * SEC_N];
    private static final boolean[] openWall = new boolean[GRID * GRID * 2];
    private static final boolean[] roomSeen = new boolean[GRID * GRID];
    private static final long[] seenUntil = new long[GRID * GRID];
    private static final int[] queue = new int[GRID * GRID];
    private static final Room[] byId = new Room[GRID * GRID];
    private static final Map<Room, Integer> roomIds = new IdentityHashMap<>();

    private static Object roomsList;
    private static boolean dirty = true;
    private static long key, signature, nextExpiry;
    private static int roomCount;
    private static double camX, camZ, fwd, half;
    private static boolean fullView;

    private RoomCulling() {}

    public static void markDirty() {
        dirty = true;
    }

    public static void frame(Camera camera) {
        if (Scan.roomsList != roomsList) {
            roomsList = Scan.roomsList;
            Arrays.fill(openWall, false);
            Arrays.fill(seenUntil, 0);
            dirty = true;
        }
        Room room = null;
        Vec3 pos = camera.position();
        if (DataStore.settings.roomCulling && Location.inDungeon() && !DungeonState.isInBoss() && Scan.loadedAllRooms) {
            int idx = MapVec2i.index((int) Math.floor(pos.x), (int) Math.floor(pos.z));
            room = idx < 0 ? null : Scan.roomsList[idx].getOwner();
            Integer roof = room != null ? room.getHeight() : null;
            if (roof == null || pos.y > roof + 1) room = null;
        }
        if (room == null) {
            if (active) {
                active = false;
                PerfReadout.roomsDrawn = PerfReadout.roomsTotal = PerfReadout.sectionsCulled = 0;
                refresh();
            }
            return;
        }
        long sig = signature();
        long now = System.nanoTime();
        long k = (long) Math.floor(pos.x * 2) * 73856093L ^ (long) Math.floor(pos.z * 2) * 19349663L
            ^ (long) Math.floor(camera.yRot()) * 83492791L ^ (long) Math.floor(camera.xRot() / 3) * 2654435761L
            ^ (DataStore.settings.roomCullingSightline ? 1L : 0L) ^ (long) Minecraft.getInstance().options.fov().get() << 40;
        if (active && !dirty && k == key && sig == signature && now < nextExpiry) return;
        key = k;
        signature = sig;
        dirty = false;
        camX = pos.x;
        camZ = pos.z;
        compute(room, camera, now);
    }

    private static void compute(Room start, Camera camera, long now) {
        roomIds.clear();
        roomCount = 0;
        for (Room r : Scan.rooms) {
            if (roomCount == byId.length) break;
            roomIds.put(r, roomCount);
            byId[roomCount++] = r;
        }
        Arrays.fill(roomSeen, false);
        Integer s = roomIds.get(start);
        if (s != null) {
            roomSeen[s] = true;
            if (DataStore.settings.roomCullingSightline) {
                frustum(camera);
                sight(s, 0, 0, 0, true, 0, 1L << s);
            } else {
                flood(s);
            }
        }

        nextExpiry = Long.MAX_VALUE;
        int drawn = 0;
        for (int i = 0; i < roomCount; i++) {
            boolean seen = roomSeen[i];
            for (Room.Tile t : byId[i].getTiles()) {
                int idx = MapVec2i.index(t.getPos().getX(), t.getPos().getZ());
                if (idx < 0) continue;
                if (roomSeen[i]) seenUntil[idx] = Long.MAX_VALUE;
                else {
                    if (seenUntil[idx] == Long.MAX_VALUE) seenUntil[idx] = now + HOLD_NS;
                    if (seenUntil[idx] <= now) continue;
                    seen = true;
                    nextExpiry = Math.min(nextExpiry, seenUntil[idx]);
                }
            }
            roomSeen[i] = seen;
            if (seen) drawn++;
        }

        for (int idx = 0; idx < nextTiles.length; idx++) {
            Room owner = Scan.roomsList[idx].getOwner();
            Integer id = owner != null ? roomIds.get(owner) : null;
            nextTiles[idx] = id != null && !roomSeen[id];
        }
        for (int sx = 0; sx < SEC_N; sx++)
            for (int sz = 0; sz < SEC_N; sz++)
                nextSections[sx * SEC_N + sz] = sectionInCulledTiles((sx + SEC_MIN) << 4, (sz + SEC_MIN) << 4);

        PerfReadout.roomsDrawn = drawn;
        PerfReadout.roomsTotal = roomCount;
        boolean changed = !active || !Arrays.equals(nextSections, sectionCulled);
        System.arraycopy(nextTiles, 0, tileCulled, 0, nextTiles.length);
        System.arraycopy(nextSections, 0, sectionCulled, 0, nextSections.length);
        active = true;
        if (changed) refresh();
    }

    private static boolean sectionInCulledTiles(int x0, int z0) {
        int xa = Math.max(x0, MIN), xb = Math.min(x0 + 15, MAX), za = Math.max(z0, MIN), zb = Math.min(z0 + 15, MAX);
        if (xa > xb || za > zb) return false;
        for (int c = (xa - MIN) / SPAN; c <= (xb - MIN) / SPAN; c++)
            for (int r = (za - MIN) / SPAN; r <= (zb - MIN) / SPAN; r++)
                if (!nextTiles[c * GRID + r]) return false;
        return true;
    }

    private static void flood(int start) {
        int head = 0, tail = 0;
        queue[tail++] = start;
        while (head < tail) {
            int r = queue[head++];
            for (Door d : byId[r].getDoors()) {
                int o = other(d, r);
                if (o >= 0 && !d.getLocked() && !roomSeen[o]) { roomSeen[o] = true; queue[tail++] = o; }
            }
            for (Room.Tile t : byId[r].getTiles()) {
                int idx = MapVec2i.index(t.getPos().getX(), t.getPos().getZ());
                for (int dir = 0; idx >= 0 && dir < 4; dir++) {
                    int o = wallNeighbour(idx, dir, r);
                    if (o >= 0 && !roomSeen[o]) { roomSeen[o] = true; queue[tail++] = o; }
                }
            }
        }
    }

    private static void sight(int room, double ref, double lo, double hi, boolean first, int depth, long path) {
        if (depth > 8) return;
        for (Door d : byId[room].getDoors()) {
            int o = other(d, room);
            if (o < 0 || d.getLocked() || (path & (1L << o)) != 0) continue;
            MapVec2i p = d.getPos();
            if (Math.floorMod(p.getX() - MIN, SPAN) != 0)
                through(o, p.getX() - DOOR_HALF, p.getZ() + 0.5, p.getX() + 1 + DOOR_HALF, p.getZ() + 0.5, ref, lo, hi, first, depth, path);
            else
                through(o, p.getX() + 0.5, p.getZ() - DOOR_HALF, p.getX() + 0.5, p.getZ() + 1 + DOOR_HALF, ref, lo, hi, first, depth, path);
        }
        for (Room.Tile t : byId[room].getTiles()) {
            int idx = MapVec2i.index(t.getPos().getX(), t.getPos().getZ());
            if (idx < 0) continue;
            double x0 = MIN + (idx / GRID) * SPAN, z0 = MIN + (idx % GRID) * SPAN;
            for (int dir = 0; dir < 4; dir++) {
                int o = wallNeighbour(idx, dir, room);
                if (o < 0 || (path & (1L << o)) != 0) continue;
                if (dir < 2) {
                    double x = dir == 0 ? x0 + SPAN : x0;
                    through(o, x, z0, x, z0 + SPAN, ref, lo, hi, first, depth, path);
                } else {
                    double z = dir == 2 ? z0 + SPAN : z0;
                    through(o, x0, z, x0 + SPAN, z, ref, lo, hi, first, depth, path);
                }
            }
        }
    }

    private static void through(int o, double ax, double az, double bx, double bz, double ref, double lo, double hi, boolean first, int depth, long path) {
        if (first && segmentDistance(ax, az, bx, bz) < NEAR) {
            roomSeen[o] = true;
            sight(o, 0, 0, 0, true, depth + 1, path | (1L << o));
            return;
        }
        double r = ref, l = lo, h = hi;
        if (first) {
            r = Math.atan2((az + bz) / 2 - camZ, (ax + bx) / 2 - camX);
            double d = wrap(fwd - r);
            l = fullView ? -Math.PI : d - half;
            h = fullView ? Math.PI : d + half;
        }
        double a = wrap(Math.atan2(az - camZ, ax - camX) - r), b = wrap(Math.atan2(bz - camZ, bx - camX) - r);
        if (a > b) { double t = a; a = b; b = t; }
        if (b - a > Math.PI) { a = l; b = h; }
        a -= MARGIN;
        b += MARGIN;
        double nl = Double.MAX_VALUE, nh = -Double.MAX_VALUE;
        for (int k = -1; k <= 1; k++) {
            double ll = Math.max(a, l + k * TWO_PI), hh = Math.min(b, h + k * TWO_PI);
            if (ll <= hh) { nl = Math.min(nl, ll); nh = Math.max(nh, hh); }
        }
        if (nl > nh) return;
        roomSeen[o] = true;
        sight(o, r, nl, nh, false, depth + 1, path | (1L << o));
    }

    private static void frustum(Camera camera) {
        Minecraft mc = Minecraft.getInstance();
        double v = Math.toRadians(Math.min(170, mc.options.fov().get() * 1.25)) / 2;
        int w = mc.getWindow().getWidth(), hgt = mc.getWindow().getHeight();
        double tanV = Math.tan(v), tanH = tanV * (hgt == 0 ? 1 : w / (double) hgt);
        double p = Math.toRadians(Math.abs(camera.xRot()));
        double denom = Math.cos(p) - tanV * Math.sin(p);
        double yaw = Math.toRadians(camera.yRot());
        fwd = Math.atan2(Math.cos(yaw), -Math.sin(yaw));
        half = denom <= 0.05 ? Math.PI : Math.atan(tanH / denom) + MARGIN;
        fullView = half >= Math.PI;
    }

    private static double segmentDistance(double ax, double az, double bx, double bz) {
        double dx = bx - ax, dz = bz - az;
        double len = dx * dx + dz * dz;
        double t = len == 0 ? 0 : Math.max(0, Math.min(1, ((camX - ax) * dx + (camZ - az) * dz) / len));
        double px = ax + t * dx - camX, pz = az + t * dz - camZ;
        return Math.sqrt(px * px + pz * pz);
    }

    private static double wrap(double a) {
        while (a > Math.PI) a -= TWO_PI;
        while (a <= -Math.PI) a += TWO_PI;
        return a;
    }

    private static int other(Door d, int room) {
        for (Room.Tile t : d.getRooms()) {
            Room owner = t.getOwner();
            Integer id = owner != null ? roomIds.get(owner) : null;
            if (id != null && id != room) return id;
        }
        return -1;
    }

    private static int wallNeighbour(int idx, int dir, int room) {
        int tx = idx / GRID, tz = idx % GRID;
        int nx = tx + (dir == 0 ? 1 : dir == 1 ? -1 : 0), nz = tz + (dir == 2 ? 1 : dir == 3 ? -1 : 0);
        if (nx < 0 || nz < 0 || nx >= GRID || nz >= GRID) return -1;
        int n = nx * GRID + nz;
        boolean open = switch (dir) {
            case 0 -> openWall[idx * 2];
            case 1 -> openWall[n * 2];
            case 2 -> openWall[idx * 2 + 1];
            default -> openWall[n * 2 + 1];
        };
        if (!open) return -1;
        Room owner = Scan.roomsList[n].getOwner();
        Integer id = owner != null ? roomIds.get(owner) : null;
        return id == null || id == room ? -1 : id;
    }

    private static long signature() {
        long sig = Scan.doors.size() * 1_000_003L + Scan.rooms.size();
        int i = 0;
        for (Door d : Scan.doors) {
            i++;
            if (d.getLocked()) sig ^= 0x9E3779B97F4A7C15L * i;
        }
        return sig;
    }

    public static void off() {
        active = false;
        refresh();
    }

    private static void refresh() {
        Minecraft mc = Minecraft.getInstance();
        if (SODIUM) SodiumRefresh.run();
        else if (mc.levelRenderer != null) ((SectionOcclusionGraphAccessor) mc.levelRenderer.sectionOcclusionGraph()).system22$needsFrustumUpdate().set(true);
    }

    public static boolean cullSection(int sx, int sz) {
        int x = sx - SEC_MIN, z = sz - SEC_MIN;
        if (x < 0 || z < 0 || x >= SEC_N || z >= SEC_N || !sectionCulled[x * SEC_N + z]) return false;
        if (PerfReadout.on) PerfReadout.sectionCulled();
        return true;
    }

    public static boolean cullEntity(Entity e) {
        int idx = MapVec2i.index(e.getBlockX(), e.getBlockZ());
        if (idx < 0 || !tileCulled[idx]) return false;
        double dx = e.getX() - camX, dz = e.getZ() - camZ;
        if (dx * dx + dz * dz < KEEP_NEAR_SQ) return false;
        if (Minecraft.getInstance().shouldEntityAppearGlowing(e) || DungeonPlayers.isTeammate(e)) return false;
        PerfReadout.counters[PerfReadout.ENTITIES_CULLED]++;
        return true;
    }

    public static void blockChanged(BlockPos pos) {
        int x = pos.getX(), z = pos.getZ();
        int idx = MapVec2i.index(x, z);
        if (idx < 0) return;
        int lx = Math.floorMod(x - MIN, SPAN), lz = Math.floorMod(z - MIN, SPAN);
        int tx = idx / GRID, tz = idx % GRID;
        boolean hit = false;
        if (lx >= SPAN - 3 && tx + 1 < GRID) hit |= open(idx * 2);
        if (lx <= 2 && tx > 0) hit |= open(((tx - 1) * GRID + tz) * 2);
        if (lz >= SPAN - 3 && tz + 1 < GRID) hit |= open(idx * 2 + 1);
        if (lz <= 2 && tz > 0) hit |= open((tx * GRID + tz - 1) * 2 + 1);
        if (hit) dirty = true;
    }

    private static boolean open(int link) {
        if (openWall[link]) return false;
        openWall[link] = true;
        return true;
    }

    private static final class SodiumRefresh {
        static void run() {
            SodiumWorldRenderer r = SodiumWorldRenderer.instanceNullable();
            if (r != null) r.scheduleTerrainUpdate();
        }
    }
}
