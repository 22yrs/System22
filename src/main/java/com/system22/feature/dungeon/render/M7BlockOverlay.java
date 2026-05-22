package com.system22.feature.dungeon.render;

import com.system22.data.DataStore;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.Map;

/**
 * Replaces hardcoded M7 blocks via the LevelSlice mixin in
 * {@code com.system22.mixin.SodiumLevelSliceMixin}. The mixin reads
 * {@link #OVERRIDES} when {@link #isActive()} returns true.
 *
 * Toggle the setting → call {@link #onToggle()} to flush chunk meshes.
 */
public final class M7BlockOverlay {

    public static final Map<BlockPos, BlockState> OVERRIDES = new HashMap<>();

    static {
        BlockState pbb  = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
        BlockState gild = Blocks.GILDED_BLACKSTONE.defaultBlockState();
        OVERRIDES.put(new BlockPos(55, 63, 113), pbb);
        OVERRIDES.put(new BlockPos(55, 63, 114), pbb);
        OVERRIDES.put(new BlockPos(55, 63, 115), pbb);
        OVERRIDES.put(new BlockPos(53, 63, 113), pbb);
        OVERRIDES.put(new BlockPos(53, 63, 114), pbb);
        OVERRIDES.put(new BlockPos(53, 63, 115), pbb);
        OVERRIDES.put(new BlockPos(54, 63, 115), pbb);
        OVERRIDES.put(new BlockPos(54, 63, 114), gild);
        OVERRIDES.put(new BlockPos(54, 63, 113), pbb);
    }

    private M7BlockOverlay() {}

    public static boolean isActive() {
        return DataStore.settings.m7BlockOverlay;
    }

    public static void register() {}
    public static void onWorldLoad() {}
    public static void onDisconnect() {}

    /** Call after flipping the setting so Sodium re-meshes affected chunks. */
    public static void onToggle() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.levelRenderer != null) mc.levelRenderer.allChanged();
    }
}
