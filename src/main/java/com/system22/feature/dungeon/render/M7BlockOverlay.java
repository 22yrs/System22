package com.system22.feature.dungeon.render;

import com.system22.data.DataStore;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.Map;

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

    public static void onToggle() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.levelRenderer != null) mc.levelRenderer.allChanged();
    }
}
