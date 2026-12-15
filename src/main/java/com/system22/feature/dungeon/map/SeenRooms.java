package com.system22.feature.dungeon.map;

import com.system22.data.DataStore;
import com.system22.util.ErrorReport;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public final class SeenRooms {

    private SeenRooms() {}

    private static final int W = 64, H = 36;
    private static final double REACH = 128;
    private static final Set<String> SEE_THROUGH_IDS = Set.of("iron_bars", "barrier", "water", "lava", "ice", "slime_block", "light");
    private static final Set<Block> SEE_THROUGH = BuiltInRegistries.BLOCK.stream().filter(b -> {
        String id = BuiltInRegistries.BLOCK.getKey(b).getPath();
        return id.contains("glass") || SEE_THROUGH_IDS.contains(id);
    }).collect(Collectors.toUnmodifiableSet());

    private static final Map<Room, LongOpenHashSet> hits = new IdentityHashMap<>();
    private static final Int2IntOpenHashMap doorRays = new Int2IntOpenHashMap();
    private static final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
    private static boolean secondHalf;
    private static Room inside;
    private static Vec3 eye, forward, right, up;

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E1240", "Seen Rooms", SeenRooms::tick));
    }

    private static void tick(Minecraft mc) {
        var s = DataStore.settings;
        if (!s.mapSeenRooms || !s.mapEnabled || !s.mapLegitMode || mc.player == null || mc.level == null
                || !DungeonState.hasStarted() || DungeonState.hasEnded() || DungeonState.isInBoss() || !DungeonState.isInDungeon()
                || !mc.options.getCameraType().isFirstPerson()) {
            secondHalf = false;
            return;
        }
        if (!secondHalf) {
            Room.Tile tile = DungeonMap.roomIn(mc.player.getBlockX() - 1, mc.player.getBlockZ() - 1);
            if (tile == null || Scan.rooms.stream().noneMatch(Room::canBeSighted) && Scan.doors.stream().noneMatch(Door::canBeSighted)) return;
            inside = tile.getOwner();
            hits.clear();
            doorRays.clear();
            float yaw = mc.player.getYRot(), pitch = mc.player.getXRot();
            double tan = Math.tan(Math.toRadians(mc.gameRenderer.mainCamera().getFov() / 2));
            eye = mc.player.getEyePosition();
            forward = Vec3.directionFromRotation(pitch, yaw);
            Vec3 above = Vec3.directionFromRotation(pitch - 90, yaw);
            right = forward.cross(above).scale(tan * mc.getWindow().getWidth() / mc.getWindow().getHeight());
            up = above.scale(tan);
        }
        int from = secondHalf ? H / 2 : 0;
        for (int j = from; j < from + H / 2; j++) {
            double b = 1 - (j + 0.5) / H * 2;
            for (int i = 0; i < W; i++) {
                double a = (i + 0.5) / W * 2 - 1;
                cast(mc.level, forward.x + right.x * a + up.x * b, forward.y + right.y * a + up.y * b, forward.z + right.z * a + up.z * b);
            }
        }
        if (secondHalf) {
            hits.forEach(Room::look);
            for (Door door : Scan.doors) {
                if (doorRays.get(doorKey(door.getPos().getX(), door.getPos().getZ())) >= 4 && door.canBeSighted()) door.sight();
            }
        }
        secondHalf = !secondHalf;
    }

    private static void cast(ClientLevel level, double dx, double dy, double dz) {
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        dx /= len; dy /= len; dz /= len;
        int x = (int) Math.floor(eye.x), y = (int) Math.floor(eye.y), z = (int) Math.floor(eye.z);
        int sx = dx > 0 ? 1 : -1, sy = dy > 0 ? 1 : -1, sz = dz > 0 ? 1 : -1;
        double ix = Math.abs(1 / dx), iy = Math.abs(1 / dy), iz = Math.abs(1 / dz);
        double tx = (dx > 0 ? x + 1 - eye.x : eye.x - x) * ix;
        double ty = (dy > 0 ? y + 1 - eye.y : eye.y - y) * iy;
        double tz = (dz > 0 ? z + 1 - eye.z : eye.z - z) * iz;
        double t = 0;
        int lastDoor = 0;
        ChunkAccess chunk = null;
        while (t < REACH) {
            if (chunk == null || chunk.getPos().x() != x >> 4 || chunk.getPos().z() != z >> 4) {
                chunk = level.getChunkSource().getChunk(x >> 4, z >> 4, ChunkStatus.FULL, false);
                if (chunk == null) return;
            }
            if (y >= 69 && y <= 72 && inDoorway(x, z)) {
                int door = doorKey(x, z);
                if (door != lastDoor) doorRays.addTo(door, 1);
                lastDoor = door;
            }
            BlockState state = chunk.getBlockState(cursor.set(x, y, z));
            if (!state.isAir() && blocks(level, state, dx, dy, dz, t)) {
                hit(x, y, z);
                return;
            }
            if (tx < ty && tx < tz) { x += sx; t = tx; tx += ix; }
            else if (ty < tz) { y += sy; t = ty; ty += iy; }
            else { z += sz; t = tz; tz += iz; }
        }
    }

    private static boolean inDoorway(int x, int z) {
        int inX = x + 200 & 31, inZ = z + 200 & 31;
        return inX == 31 && inZ >= 14 && inZ <= 16 || inZ == 31 && inX >= 14 && inX <= 16;
    }

    private static int doorKey(int x, int z) { return (x + 192 >> 4) * 100 + (z + 192 >> 4); }

    private static boolean blocks(ClientLevel level, BlockState state, double dx, double dy, double dz, double t) {
        if (SEE_THROUGH.contains(state.getBlock())) return false;
        if (state.isSolidRender()) return t > 0;
        var shape = state.getShape(level, cursor);
        return !shape.isEmpty() && shape.clip(eye, eye.add(dx * REACH, dy * REACH, dz * REACH), cursor) != null;
    }

    private static void hit(int x, int y, int z) {
        int inX = x + 200 & 31, inZ = z + 200 & 31;
        if (inX < 2 || inX > 28 || inZ < 2 || inZ > 28) return;
        Room.Tile tile = DungeonMap.roomIn(x, z);
        Room room = tile == null ? null : tile.getOwner();
        if (room == null || room == inside || !room.canBeSighted()) return;
        hits.computeIfAbsent(room, r -> new LongOpenHashSet()).add(BlockPos.asLong(x, y, z));
    }
}
