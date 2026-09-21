package com.system22.feature.dungeon.map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.system22.data.DataStore;
import com.system22.feature.dev.WaypointTest;
import com.system22.util.RenderUtil;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix4f;

public final class MimicEsp {

    private MimicEsp() {}

    public static void register() {
        LevelRenderEvents.BEFORE_GIZMOS.register(MimicEsp::renderHighlight);
        LevelRenderEvents.END_MAIN.register(MimicEsp::renderEsp);
    }

    private static AABB box(Minecraft mc, boolean esp) {
        var s = DataStore.settings;
        if (!s.mimicEsp || s.mimicEspThroughWalls != esp || (!s.mimicEspOutline && !s.mimicEspFill)) return null;
        BlockPos pos = Scan.mimicChest;
        if (pos == null || mc.level == null || !DungeonState.isInDungeon()) return null;
        BlockState state = mc.level.getBlockState(pos);
        if (!state.is(Blocks.TRAPPED_CHEST)) return null;
        VoxelShape shape = state.getShape(mc.level, pos);
        return shape.isEmpty() ? null : shape.bounds().move(pos).inflate(0.002);
    }

    private static void renderHighlight(LevelRenderContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        AABB box = box(mc, false);
        if (box == null) return;
        var s = DataStore.settings;
        if (s.mimicEspFill) Gizmos.cuboid(box, GizmoStyle.fill(s.mimicEspFillColor));
        if (s.mimicEspOutline) Gizmos.cuboid(box, GizmoStyle.stroke(s.mimicEspOutlineColor));
    }

    private static void renderEsp(LevelRenderContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        AABB box = box(mc, true);
        if (box == null) return;
        if (!(ctx.bufferSource() instanceof MultiBufferSource.BufferSource buffers)) return;
        var s = DataStore.settings;
        int c = s.mimicEspOutlineColor;

        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        PoseStack ps = ctx.poseStack();
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f m = ps.last().pose();

        if (s.mimicEspFill) RenderUtil.fillBox(buffers.getBuffer(WaypointTest.ESP_FILL), m, box, s.mimicEspFillColor);
        if (s.mimicEspOutline) WaypointTest.outlineBox(buffers.getBuffer(WaypointTest.ESP_OUTLINE), m, box,
                ARGB.redFloat(c), ARGB.greenFloat(c), ARGB.blueFloat(c), ARGB.alphaFloat(c));

        buffers.endBatch(WaypointTest.ESP_FILL);
        buffers.endBatch(WaypointTest.ESP_OUTLINE);
        ps.popPose();
    }
}
