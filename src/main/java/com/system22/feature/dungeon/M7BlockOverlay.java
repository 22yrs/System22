package com.system22.feature.dungeon;

import com.mojang.blaze3d.vertex.PoseStack;
import com.system22.data.DataStore;
import com.system22.feature.dungeon.map.DungeonState;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public final class M7BlockOverlay {

    private static final int OVERRIDE_Y = 63;

    private static final List<BlockPos> POSITIONS = List.of(
            new BlockPos(53, OVERRIDE_Y, 113), new BlockPos(53, OVERRIDE_Y, 114), new BlockPos(53, OVERRIDE_Y, 115),
            new BlockPos(54, OVERRIDE_Y, 113), new BlockPos(54, OVERRIDE_Y, 114), new BlockPos(54, OVERRIDE_Y, 115),
            new BlockPos(55, OVERRIDE_Y, 113), new BlockPos(55, OVERRIDE_Y, 114), new BlockPos(55, OVERRIDE_Y, 115)
    );

    public static final String[] DEFAULT_BLOCK_IDS = {
            "minecraft:polished_blackstone_bricks", "minecraft:polished_blackstone_bricks", "minecraft:polished_blackstone_bricks",
            "minecraft:polished_blackstone_bricks", "minecraft:gilded_blackstone",           "minecraft:polished_blackstone_bricks",
            "minecraft:polished_blackstone_bricks", "minecraft:polished_blackstone_bricks", "minecraft:polished_blackstone_bricks"
    };

    private static final BlockState[]            states  = new BlockState[9];
    private static final BlockModelRenderState[] models  = new BlockModelRenderState[9];
    private static final BlockState[]            sources = new BlockState[9];

    private M7BlockOverlay() {}

    public static void register() {
        rebuildOverrides();
        LevelRenderEvents.COLLECT_SUBMITS.register(M7BlockOverlay::render);
    }

    public static Block resolveBlockId(String id) {
        if (id == null || id.isBlank()) return null;
        try {
            Identifier loc = Identifier.tryParse(id.trim());
            if (loc == null) return null;
            return BuiltInRegistries.BLOCK.getOptional(loc).orElse(null);
        } catch (Throwable t) {
            return null;
        }
    }

    public static void onBlocksChanged() {
        rebuildOverrides();
    }

    private static void rebuildOverrides() {
        String[] configured = DataStore.settings.m7BlockIds;
        for (int i = 0; i < 9; i++) {
            String id = (configured != null && i < configured.length) ? configured[i] : null;
            Block block = resolveBlockId(id);
            if (block == null) block = resolveBlockId(DEFAULT_BLOCK_IDS[i]);
            states[i] = block == null ? null : block.defaultBlockState();
        }
    }

    private static void render(LevelRenderContext ctx) {
        if (!DataStore.settings.m7BlockOverlay) return;
        if (DungeonState.floorNumber() != 7) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        PoseStack ps = ctx.poseStack();
        BlockDisplayContext displayContext = null;

        for (int i = 0; i < 9; i++) {
            BlockState state = states[i];
            if (state == null || state.isAir()) continue;

            BlockModelRenderState model = models[i];
            if (model == null) model = models[i] = new BlockModelRenderState();
            if (sources[i] != state) {
                if (displayContext == null) displayContext = BlockDisplayContext.create();
                mc.blockModelResolver.update(model, state, displayContext);
                sources[i] = state;
            }

            BlockPos pos = POSITIONS.get(i);
            ps.pushPose();
            ps.translate(pos.getX() - cam.x, pos.getY() - cam.y, pos.getZ() - cam.z);
            model.submit(ps, ctx.submitNodeCollector(), 15728880, OverlayTexture.NO_OVERLAY, 0);
            ps.popPose();
        }
    }
}
