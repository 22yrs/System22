package com.system22.feature.dungeon.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

public final class M7BlockOverlay {

    private static final Map<BlockPos, BlockState> OVERLAY = new HashMap<>();

    static {
        BlockState pbb = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
        BlockState gild = Blocks.GILDED_BLACKSTONE.defaultBlockState();
        OVERLAY.put(new BlockPos(55, 63, 113), pbb);
        OVERLAY.put(new BlockPos(55, 63, 114), pbb);
        OVERLAY.put(new BlockPos(55, 63, 115), pbb);
        OVERLAY.put(new BlockPos(53, 63, 113), pbb);
        OVERLAY.put(new BlockPos(53, 63, 114), pbb);
        OVERLAY.put(new BlockPos(53, 63, 115), pbb);
        OVERLAY.put(new BlockPos(54, 63, 115), pbb);
        OVERLAY.put(new BlockPos(54, 63, 114), gild);
        OVERLAY.put(new BlockPos(54, 63, 113), pbb);
    }

    private M7BlockOverlay() {}

    public static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(M7BlockOverlay::render);
    }

    public static void onWorldLoad() {}

    private static void render(WorldRenderContext ctx) {
        if (!(ctx.consumers() instanceof MultiBufferSource.BufferSource buffers)) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        BlockRenderDispatcher dispatcher = mc.getBlockRenderer();
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        PoseStack ps = ctx.matrices();

        for (Map.Entry<BlockPos, BlockState> e : OVERLAY.entrySet()) {
            BlockPos pos = e.getKey();
            // Only draw where there's a real block — overlay it. Air → unrender.
            if (mc.level.getBlockState(pos).isAir()) continue;
            BlockState state = e.getValue();
            ps.pushPose();
            // Inflate by 0.002 around the block center so we beat z-fighting
            // against the real block underneath.
            ps.translate(pos.getX() - cam.x - 0.0125, pos.getY() - cam.y - 0.0125, pos.getZ() - cam.z - 0.0125);
            ps.scale(1.025f, 1.025f, 1.025f);
            dispatcher.renderSingleBlock(state, ps, buffers, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            ps.popPose();
        }
    }
}
