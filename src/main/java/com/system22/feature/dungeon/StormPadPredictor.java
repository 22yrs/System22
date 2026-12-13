package com.system22.feature.dungeon;

import com.mojang.blaze3d.vertex.PoseStack;
import com.system22.data.DataStore;
import com.system22.feature.dev.LegitToggle;
import com.system22.feature.dev.TrapperEsp;
import com.system22.feature.dev.WaypointTest;
import com.system22.feature.dungeon.map.DungeonPlayers;
import com.system22.feature.dungeon.map.DungeonState;
import com.system22.util.ChatUtil;
import com.system22.util.ErrorReport;
import com.system22.util.PacketClock;
import com.system22.util.RenderUtil;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Collections;
import java.util.Comparator;
import java.util.List;

// Storm's chase speed, pad checks, pillar push and crush rule: adm by undonecoffee (P2Storm.kt)
public final class StormPadPredictor {

    private StormPadPredictor() {}

    private static final Vec3 PARK = new Vec3(102.375, 183.0, 52.375);
    private static final Vec3 USUAL = new Vec3(88.3, 166.0, 90.3);
    private static final Vec3 USUAL_OLD_STORM = new Vec3(94.5, 165.0, 95.3);
    private static final AABB BOX_A = new AABB(85.5, 164, 85.5, 90.5, 168, 91.5);
    private static final AABB BOX_B = new AABB(92, 164, 92, 97, 167, 97);
    private static final double BAIT_RANGE = 55;
    private static final Vec3 FLIGHT = new Vec3(46, 172.8, 65);
    private static final Vec3 USUAL_YELLOW = new Vec3(33.7, 169.0, 65.5);
    private static final double UP_FEET = 173.5;
    private static final double REACH = 2.0;
    private static final double GREEN_STOP = 6.5;

    private static final int CHECK = 20;
    private static final int FIRST_CHECK = 11;
    private static final int LEAVE = 97;
    private static final int FRESH = 60;
    private static final int HORIZON = 40;
    private static final int HORIZON_PINNED = 160;
    private static final int PIN = 20;
    private static final int STALE_POS = 5;

    private record Sync(long prevTick, long prevAt, long tick, long at) {}
    private static volatile Sync sync;

    private static final Pillar PURPLE = new Pillar(97, 62), YELLOW = new Pillar(43, 62), GREEN = new Pillar(43, 38);
    private static final Pillar[] PILLARS = {PURPLE, YELLOW, GREEN};

    private static volatile boolean active;
    private static int     crushes;
    private static Pillar  pad = PURPLE;
    private static long    enragedAt = -1;
    private static boolean flying;
    private static long    markAt;
    private static int     markShift;
    private static double  check;
    private static int     stormId = -1;
    private static Vec3    seen, pos;
    private static long    seenTick, posTick;
    private static Vec3    spot, lastSpot;

    static final class Pillar {
        private static final int FLOOR = 169, Y0 = FLOOR, Y1 = 195, ARMED = 186;
        final int minX, minZ;
        private int solid;
        int  bottom, target;
        long lastStep;

        Pillar(int minX, int minZ) { this.minX = minX; this.minZ = minZ; }

        boolean centre(BlockPos p) {
            return p.getX() == minX + 3 && p.getZ() == minZ + 3 && p.getY() >= Y0 && p.getY() <= Y1;
        }

        void load(ClientLevel level) {
            solid = 0;
            for (int y = Y0; y <= Y1; y++) if (isSolid(level.getBlockState(new BlockPos(minX + 3, y, minZ + 3)))) solid |= 1 << (y - Y0);
            bottom = target = lowest();
            lastStep = Long.MIN_VALUE / 2;
        }

        void update(int y, boolean on, long tick) {
            solid = on ? solid | 1 << (y - Y0) : solid & ~(1 << (y - Y0));
            int b = lowest();
            if (b == bottom) return;
            if (b < bottom) {
                if (tick - lastStep > 6 || bottom <= target) target = bottom > ARMED ? ARMED : read(bottom);
                lastStep = tick;
                target = Math.min(target, b);
            } else {
                target = b;
            }
            bottom = b;
        }

        void settle(long now) { if (now - lastStep > 6) target = bottom; }

        private int lowest() { return solid == 0 ? ARMED : Y0 + Integer.numberOfTrailingZeros(solid); }

        static int read(int bottom) { return Math.max(FLOOR, bottom - 5); }

        static boolean isSolid(BlockState s) {
            return !s.isAir() && !s.is(Blocks.PISTON) && !s.is(Blocks.STICKY_PISTON) && !s.is(Blocks.PISTON_HEAD) && !s.is(Blocks.MOVING_PISTON);
        }

        boolean zone(Vec3 p) { return p.x >= minX && p.x <= minX + 6 && p.z >= minZ && p.z <= minZ + 6; }

        Vec3 under(Vec3 p) {
            double x = Math.clamp(p.x - minX - 3.5, -3, 3), z = Math.clamp(p.z - minZ - 3.5, -3, 3);
            double over = Math.max(0, Math.abs(x) + Math.abs(z) - 5) / 2;
            return new Vec3(minX + 3.5 + x - Math.signum(x) * over, Math.max(FLOOR, p.y), minZ + 3.5 + z - Math.signum(z) * over);
        }

        Vec3 push(Vec3 p, int b) {
            if (p.x + REACH <= minX || p.x - REACH >= minX + 7 || p.z + 0.45 <= minZ || p.z - 0.45 >= minZ + 7) return p;
            if (p.y >= b + 1 || p.y + 3.5 <= b) return p;
            return new Vec3(p.x, Math.min(p.y, Math.max(FLOOR, b - 3.5)), p.z);
        }
    }

    public static void register() {
        ClientTickEvents.END_LEVEL_TICK.register(ErrorReport.levelTick("E1424", "Storm Pad Predictor", StormPadPredictor::tick));
        LevelRenderEvents.BEFORE_GIZMOS.register(ErrorReport.beforeGizmos("E1425", "Storm Pad Predictor Highlight", StormPadPredictor::renderHighlight));
        LevelRenderEvents.COLLECT_SUBMITS.register(ErrorReport.collectSubmits("E1426", "Storm Pad Predictor Render", StormPadPredictor::renderEsp));
    }

    private static boolean on() { return DataStore.settings.stormPad && !LegitToggle.on(); }

    public static void onChatMessage(String raw) {
        if (!active && !on() || raw == null || !raw.contains("Storm")) return;
        String msg = ChatUtil.stripColor(raw);
        if (active && crushes == 1 && enragedAt < 0 && msg.contains("⚠ Storm is enraged! ⚠")) {
            enragedAt = Math.round(tickAt(PacketClock.ms()));
            flying = pad == YELLOW;
            return;
        }
        if (!msg.contains("[BOSS] Storm: ")) return;
        if (msg.contains("Pathetic Maxor") || msg.contains("I should have known that I stood no chance")) {
            reset();
        } else if (msg.contains("ENERGY HEED MY CALL!") || msg.contains("THUNDER LET ME BE YOUR CATALYST!")) {
            ClientLevel level = Minecraft.getInstance().level;
            if (active || crushes > 0 || sync == null || level == null || DungeonState.floorNumber() != 7) return;
            mark(FIRST_CHECK);
            for (Pillar p : PILLARS) p.load(level);
            active = true;
        } else if (active && (msg.endsWith("Storm: Oof") || msg.contains("Ouch, that hurt!"))) {
            mark(0);
            active = ++crushes == 1;
            pad = pos != null && nearest(pos) == YELLOW ? GREEN : YELLOW;
            flying = false;
            spot = lastSpot = null;
        }
    }

    public static void onGameTime(long tick) {
        if (!active && !DataStore.settings.stormPad) return;
        Sync s = sync;
        long at = PacketClock.nowMs();
        sync = s == null ? new Sync(tick, at, tick, at) : new Sync(s.tick, s.at, tick, at);
    }

    public static void onBlockPacket(Packet<?> packet) {
        if (!active) return;
        if (packet instanceof ClientboundBlockUpdatePacket p) step(p.getPos(), p.getBlockState());
        else if (packet instanceof ClientboundSectionBlocksUpdatePacket p) p.runUpdates(StormPadPredictor::step);
    }

    private static void step(BlockPos p, BlockState state) {
        for (Pillar pillar : PILLARS) {
            if (!pillar.centre(p)) continue;
            int y = p.getY();
            boolean on = Pillar.isSolid(state);
            long tick = now();
            Minecraft.getInstance().execute(() -> ErrorReport.run("E1423", "Storm Pad Predictor Pillar", () -> pillar.update(y, on, tick)));
        }
    }

    private static double tickAt(long ms) {
        Sync s = sync;
        return s.tick + Math.min(20.0, (ms - s.at) / 50.0);
    }

    private static long now() { return Math.round(tickAt(PacketClock.nowMs())); }

    private static void mark(int shift) {
        markAt = PacketClock.ms();
        markShift = shift;
        check = tickAt(markAt) + shift;
    }

    private static void tick(ClientLevel level) {
        if (!active) return;
        Vec3 last = spot;
        spot = null;
        if (!on()) return;

        Sync s = sync;
        if (s.prevAt < s.at && markAt >= s.prevAt && markAt <= s.at)
            check = s.prevTick + (double) (s.tick - s.prevTick) * (markAt - s.prevAt) / (s.at - s.prevAt) + markShift;
        long grid = Math.round(check);
        long now = now();
        long leave = crushes == 0 ? grid - FIRST_CHECK + LEAVE : enragedAt >= 0 ? enragedAt + 1 : Math.max(now, grid + PIN) + 1;

        if (stormId == -1) stormId = findStorm(level);
        if (stormId == -1) return;
        Entity storm = level.getEntity(stormId);
        if (storm != null) {
            Vec3 base = storm.getPositionCodec().getBase();
            if (!base.equals(seen)) seenTick = now;
            if (seenTick == now || !flying && now - seenTick > STALE_POS) {
                pos = base;
                posTick = (long) tickAt(PacketClock.nowMs()) + 1;
            }
            seen = base;
            if (base.distanceTo(PARK) < 1) {
                pos = PARK;
                posTick = now;
                if (now > leave + STALE_POS) leave = now;
            }
        }

        if (crushes == 0) {
            Pillar near = nearest(pos);
            if (near != pad) last = null;
            pad = near;
        }
        if (flying && flat(pos, FLIGHT) <= 2.4) flying = false;
        Vec3 bait = bait(pos);
        double pace = pace();
        while (posTick < now - (crushes == 0 ? STALE_POS : 3)) {
            if (++posTick > leave) pos = move(pos, bait, flying, pace);
            if (crushes > 0 && posTick == pad.lastStep) pos = pad.push(pos, pad.bottom);
        }
        pad.settle(now);
        spot = predict(now, pos, posTick, leave, grid, pad, bait, flying || crushes == 1 && pad == YELLOW && enragedAt < 0, pace);
        lastSpot = last == null ? spot : last;
    }

    private static int findStorm(ClientLevel level) {
        for (Entity e : level.entitiesForRendering())
            if (e instanceof WitherBoss && e.getPositionCodec().getBase().distanceTo(PARK) < 1) return e.getId();
        return -1;
    }

    private static Pillar nearest(Vec3 p) {
        return Collections.min(List.of(PILLARS), Comparator.comparingDouble(c -> Math.hypot(c.minX + 3.5 - p.x, c.minZ + 3.5 - p.z)));
    }

    private static double pace() { return crushes == 0 ? 0 : pad == YELLOW ? 0.4 : 1; }

    private static double flat(Vec3 a, Vec3 b) { return Math.hypot(a.x - b.x, a.z - b.z); }

    private static Vec3 bait(Vec3 storm) {
        List<Player> mages = DungeonPlayers.alive("Mage");
        boolean inbound = pad == YELLOW && crushes == 1 && (flying || enragedAt < 0);
        if (inbound) mages.removeIf(p -> flat(p.position(), FLIGHT) > 20);
        if (mages.isEmpty() && pad != GREEN) return pad == PURPLE ? USUAL : USUAL_YELLOW;
        List<Player> boxed = pad != PURPLE ? List.of() : mages.stream().filter(p -> BOX_A.contains(p.position()) || BOX_B.contains(p.position())).toList();
        Player mage = boxed.size() == 1 ? boxed.get(0) : mages.stream().min(Comparator.comparingDouble(
                p -> pad == GREEN ? p.position().distanceTo(storm) : pad == YELLOW ? p.position().distanceTo(USUAL_YELLOW)
                        : Math.min(p.position().distanceTo(USUAL), p.position().distanceTo(USUAL_OLD_STORM)))).orElse(null);
        if (mage == null || !inbound && mage.position().distanceTo(storm) > BAIT_RANGE)
            mage = DungeonPlayers.alive(null).stream().min(Comparator.comparingDouble(p -> p.position().distanceTo(storm))).orElse(null);
        return mage == null ? storm : mage.position();
    }

    private static Vec3 move(Vec3 p, Vec3 bait, boolean fly, double pace) {
        if (fly && flat(p, FLIGHT) > 0.6) {
            Vec3 to = FLIGHT.subtract(p);
            double speed = Math.min(0.7157, 0.36 + 0.0134 * flat(p, FLIGHT)) * (p.x > 82 ? 0.98 : p.x > 70 ? 0.93 : 1);
            return p.add(to.scale(speed / to.length()));
        }
        if (pace == 0) return chase(p, bait);
        double d = flat(p, bait);
        if (d <= (pace == 1 ? GREEN_STOP : 3)) return p;
        double speed = pace * (0.145 + 0.0205 * d) / d;
        return p.add((bait.x - p.x) * speed, Math.clamp(bait.y + 3 - p.y, -0.05, 0.05), (bait.z - p.z) * speed);
    }

    private static Vec3 chase(Vec3 p, Vec3 bait) {
        Vec3 to = bait.add(0, 3, 0).subtract(p);
        if (to.horizontalDistance() <= 3) return p;
        double d = to.length();
        return p.add(to.scale(Math.min(0.9, 0.2 + 0.023 * d) / d));
    }

    private static Vec3 afterRead(long reads, Vec3 p, int bottom, boolean down) {
        for (; reads > 0 && bottom > Pillar.FLOOR; reads--) {
            int next = Pillar.read(bottom);
            double y = !down || p.y >= bottom ? p.y : Math.min(p.y, Math.max(Pillar.FLOOR, next - 3.5));
            if (y + 2.975 >= next) return new Vec3(p.x, y, p.z);
            if (p.y + 2.975 >= next) return p;
            bottom = next;
        }
        return null;
    }

    static Vec3 predict(long now, Vec3 pos, long posTick, long leave, long grid, Pillar pillar, Vec3 bait, boolean fly, double pace) {
        int bottom = pillar.bottom;
        long step = pillar.lastStep;
        boolean flew = fly;
        long end = Math.max(now, Math.max(posTick, leave)) + (pace > 0 ? HORIZON_PINNED : HORIZON);
        Vec3 first = null;
        for (long t = posTick; ; t++) {
            fly = fly && flat(pos, FLIGHT) > 0.6;
            if (t > leave && t >= now - 2 && Math.floorMod(t - grid, CHECK) == 0) {
                if (first == null && !fly) first = pos;
                if (pillar.zone(pos)) {
                    boolean due = bottom > pillar.target && t + 2 >= step + 4;
                    int b = due ? bottom - 1 : bottom;
                    Vec3 at = due ? pillar.push(pos, b) : pos, up = new Vec3(pos.x, Math.max(pos.y, UP_FEET), pos.z);
                    if (flew && b == 176 && at.y > 172) at = up;
                    if (at.y + 2.975 >= b && (due || t - step <= FRESH)) return pillar.under(at);
                    Vec3 read = afterRead(Math.floorDiv(t - 16 - now, CHECK) + 1, flew && pillar.target == 181 ? up : pos, pillar.target, pillar.minX != PURPLE.minX);
                    if (read != null) return pillar.under(read);
                }
            }
            if (t >= end) {
                Vec3 miss = first == null ? pos : first, read = afterRead(HORIZON_PINNED / CHECK, miss, pillar.target, pillar.minX != PURPLE.minX);
                return pillar.under(read == null ? miss : read);
            }
            if (bottom > pillar.target && t + 1 >= step + 4) {
                bottom--;
                step = t + 1;
                pos = pillar.push(pos, bottom);
            }
            if (t + 1 > leave) pos = move(pos, bait, fly, pace);
            if (pace > 0 && t + 1 == pillar.lastStep) pos = pillar.push(pos, pillar.bottom);
        }
    }

    private static boolean classOn(Minecraft mc) {
        var s = DataStore.settings;
        String c = mc.player == null ? null : DungeonPlayers.classOf(mc.player.getGameProfile().name());
        return switch (c == null ? "" : c) {
            case "Archer" -> s.stormPadArcher;
            case "Berserk" -> s.stormPadBerserk;
            case "Healer" -> s.stormPadHealer;
            case "Mage" -> s.stormPadMage;
            case "Tank" -> s.stormPadTank;
            default -> true;
        };
    }

    private static AABB box(boolean walls) {
        Vec3 to = spot, from = lastSpot;
        var s = DataStore.settings;
        if (to == null || s.stormPadThroughWalls != walls || !(pad == PURPLE ? s.stormPadPurple : pad == YELLOW ? s.stormPadYellow : s.stormPadGreen)) return null;
        Minecraft mc = Minecraft.getInstance();
        if (!classOn(mc)) return null;
        Vec3 p = from.lerp(to, mc.getDeltaTracker().getGameTimeDeltaPartialTick(true));
        return new AABB(p.x - 0.45, p.y, p.z - 0.45, p.x + 0.45, p.y + 3.5, p.z + 0.45);
    }

    private static int outlineColor() {
        var s = DataStore.settings;
        return pad == PURPLE ? s.stormPadPurpleColor : pad == YELLOW ? s.stormPadYellowColor : s.stormPadGreenColor;
    }

    private static int fillColor() {
        var s = DataStore.settings;
        return pad == PURPLE ? s.stormPadPurpleFillColor : pad == YELLOW ? s.stormPadYellowFillColor : s.stormPadGreenFillColor;
    }

    private static Vec3 lineFrom() {
        Minecraft mc = Minecraft.getInstance();
        Entity storm = pad == PURPLE || !DataStore.settings.stormPadLine || mc.level == null ? null : mc.level.getEntity(stormId);
        return storm == null ? null : storm.getPosition(mc.getDeltaTracker().getGameTimeDeltaPartialTick(true)).add(0, 1.75, 0);
    }

    private static void renderHighlight(LevelRenderContext ctx) {
        AABB box = box(false);
        if (box == null) return;
        var s = DataStore.settings;
        if (s.stormPadFill) Gizmos.cuboid(box, GizmoStyle.fill(fillColor()));
        if (s.stormPadOutline) Gizmos.cuboid(box, GizmoStyle.stroke(outlineColor()));
        Vec3 from = lineFrom();
        if (from != null) Gizmos.line(from, box.getCenter(), s.stormPadLineColor);
    }

    private static void renderEsp(LevelRenderContext ctx) {
        AABB box = box(true);
        if (box == null) return;
        SubmitNodeCollector out = ctx.submitNodeCollector();
        if (out == null) return;
        var s = DataStore.settings;
        Vec3 cam = Minecraft.getInstance().gameRenderer.mainCamera().position();
        PoseStack ps = ctx.poseStack();
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);
        int fill = fillColor(), c = outlineColor();
        if (s.stormPadFill)
            RenderUtil.submit(out, ps, WaypointTest.ESP_FILL, "E1426", "Storm Pad Predictor Render",
                    (pose, vc) -> RenderUtil.fillBox(vc, pose.pose(), box, fill));
        if (s.stormPadOutline)
            RenderUtil.submit(out, ps, WaypointTest.ESP_OUTLINE, "E1426", "Storm Pad Predictor Render",
                    (pose, vc) -> WaypointTest.outlineBox(vc, pose.pose(), box, ARGB.redFloat(c), ARGB.greenFloat(c), ARGB.blueFloat(c), ARGB.alphaFloat(c)));
        Vec3 from = lineFrom();
        if (from != null)
            RenderUtil.submit(out, ps, TrapperEsp.LINE, "E1426", "Storm Pad Predictor Render",
                    (pose, vc) -> TrapperEsp.drawLine(vc, pose, from, box.getCenter(), s.stormPadLineColor));
        ps.popPose();
    }

    public static void reset() {
        active = false;
        crushes = 0;
        pad = PURPLE;
        enragedAt = -1;
        flying = false;
        stormId = -1;
        seen = pos = spot = lastSpot = null;
    }
}
