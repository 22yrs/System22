package com.system22.feature.dungeon.map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.system22.data.DataStore;
import com.system22.feature.dev.TrapperEsp;
import com.system22.feature.dev.WaypointTest;
import com.system22.util.ErrorReport;
import com.system22.util.RenderUtil;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix4f;
import org.joml.Vector3fc;

public final class MimicEsp {

    private MimicEsp() {}

    private static final int MOB_SCAN_TICKS = 10;
    private static Zombie mob;
    private static int tickCounter;

    public static void register() {
        LevelRenderEvents.BEFORE_GIZMOS.register(ErrorReport.beforeGizmos("E716", "Mimic Highlight", MimicEsp::renderHighlight));
        LevelRenderEvents.END_MAIN.register(ErrorReport.endMain("E717", "Mimic ESP Render", MimicEsp::renderEsp));
        ClientTickEvents.END_LEVEL_TICK.register(ErrorReport.levelTick("E718", "Mimic ESP", MimicEsp::tick));
    }

    private static void tick(ClientLevel level) {
        var s = DataStore.settings;
        if (!s.mimicEsp || !s.mimicEspMob || DungeonScore.mimicKilled || !DungeonState.isInDungeon()) {
            mob = null;
            return;
        }
        if (mob != null && mob.isAlive() && mob.level() == level) return;
        mob = null;
        if (++tickCounter < MOB_SCAN_TICKS) return;
        tickCounter = 0;
        int floor = DungeonState.floorNumber();
        if (floor != 6 && floor != 7) return;
        for (Entity e : level.entitiesForRendering()) {
            if (e instanceof Zombie z && z.isBaby() && z.isAlive()) {
                mob = z;
                return;
            }
        }
    }

    private static boolean drawing(boolean esp) {
        var s = DataStore.settings;
        return s.mimicEsp && s.mimicEspThroughWalls == esp && (s.mimicEspOutline || s.mimicEspFill || esp && (s.mimicEspLine || s.mimicEspMobLine));
    }

    private static AABB chestBox(Minecraft mc, boolean esp) {
        if (!drawing(esp)) return null;
        BlockPos pos = Scan.mimicChest;
        if (pos == null || mc.level == null || !DungeonState.isInDungeon()) return null;
        if (esp && !inRoomOf(pos)) return null;
        BlockState state = mc.level.getBlockState(pos);
        if (!state.is(Blocks.TRAPPED_CHEST)) return null;
        VoxelShape shape = state.getShape(mc.level, pos);
        return shape.isEmpty() ? null : shape.bounds().move(pos).inflate(0.002);
    }

    private static boolean inRoomOf(BlockPos pos) {
        Room.Tile here = DungeonMap.roomPlayerIn();
        Room.Tile there = DungeonMap.roomIn(pos.getX(), pos.getZ());
        return here != null && there != null && here.getOwner() != null && here.getOwner() == there.getOwner();
    }

    private static AABB mobBox(Minecraft mc, boolean esp) {
        Zombie z = mob;
        if (z == null || !drawing(esp)) return null;
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        return z.getBoundingBox().move(z.getPosition(partial).subtract(z.position()));
    }

    private static void renderHighlight(LevelRenderContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        highlight(chestBox(mc, false));
        highlight(mobBox(mc, false));
    }

    private static void highlight(AABB box) {
        if (box == null) return;
        var s = DataStore.settings;
        if (s.mimicEspFill) Gizmos.cuboid(box, GizmoStyle.fill(s.mimicEspFillColor));
        if (s.mimicEspOutline) Gizmos.cuboid(box, GizmoStyle.stroke(s.mimicEspOutlineColor));
    }

    private static void renderEsp(LevelRenderContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        AABB chest = chestBox(mc, true);
        AABB mobBox = mobBox(mc, true);
        if (chest == null && mobBox == null) return;
        if (!(ctx.bufferSource() instanceof MultiBufferSource.BufferSource buffers)) {
            ErrorReport.alert("E1216", "Mimic ESP", "render buffers are " + ctx.bufferSource());
            return;
        }
        var s = DataStore.settings;
        int c = s.mimicEspOutlineColor;

        Camera camera = mc.gameRenderer.getMainCamera();
        Vec3 cam = camera.position();
        PoseStack ps = ctx.poseStack();
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f m = ps.last().pose();

        if (s.mimicEspFill) {
            VertexConsumer fill = buffers.getBuffer(WaypointTest.ESP_FILL);
            if (chest != null) RenderUtil.fillBox(fill, m, chest, s.mimicEspFillColor);
            if (mobBox != null) RenderUtil.fillBox(fill, m, mobBox, s.mimicEspFillColor);
            buffers.endBatch(WaypointTest.ESP_FILL);
        }
        if (s.mimicEspOutline) {
            VertexConsumer outline = buffers.getBuffer(WaypointTest.ESP_OUTLINE);
            float r = ARGB.redFloat(c), g = ARGB.greenFloat(c), b = ARGB.blueFloat(c), a = ARGB.alphaFloat(c);
            if (chest != null) WaypointTest.outlineBox(outline, m, chest, r, g, b, a);
            if (mobBox != null) WaypointTest.outlineBox(outline, m, mobBox, r, g, b, a);
            buffers.endBatch(WaypointTest.ESP_OUTLINE);
        }
        boolean chestLine = chest != null && s.mimicEspLine;
        boolean mobLine = mobBox != null && s.mimicEspMobLine;
        if (chestLine || mobLine) {
            Vector3fc fwd = camera.forwardVector();
            Vec3 crosshair = cam.add(fwd.x(), fwd.y(), fwd.z());
            VertexConsumer line = buffers.getBuffer(TrapperEsp.LINE);
            if (chestLine) TrapperEsp.drawLine(line, ps.last(), crosshair, chest.getCenter(), s.mimicEspLineColor);
            if (mobLine) TrapperEsp.drawLine(line, ps.last(), crosshair, mobBox.getCenter(), s.mimicEspLineColor);
            buffers.endBatch(TrapperEsp.LINE);
        }
        ps.popPose();
    }
}
