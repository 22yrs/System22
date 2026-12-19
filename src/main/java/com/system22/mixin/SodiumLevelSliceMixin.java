package com.system22.mixin;

import com.system22.util.ErrorReport;
import com.system22.auth.CoreLoader;
import com.system22.feature.dungeon.M7BlockOverlay;
import com.system22.feature.dungeon.map.SeeThroughDoors;
import net.caffeinemc.mods.sodium.client.world.cloned.ChunkRenderContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.world.LevelSlice", remap = false)
public class SodiumLevelSliceMixin {

    @Shadow @Final private BlockState[][] blockArrays;
    @Shadow private int originBlockX;
    @Shadow private int originBlockY;
    @Shadow private int originBlockZ;
    @Shadow private BoundingBox volume;

    @Inject(method = "copyData", at = @At("TAIL"), require = 0)
    private void system22$applyOverrides(ChunkRenderContext ctx, CallbackInfo ci) {
        if (!CoreLoader.isLoaded()) return;
        try {
            if (!SeeThroughDoors.cells().isEmpty()) system22$applyDoors();
        } catch (Throwable t) {
            ErrorReport.send("E1245", "See-Through Doors With Sodium", t);
        }
        if (!M7BlockOverlay.isActive()) return;
        try {
            system22$apply();
        } catch (Throwable t) {
            ErrorReport.send("E911", "M7 Block Overlay With Sodium", t);
        }
    }

    @Unique
    private void system22$applyDoors() {
        for (Map.Entry<BlockPos, SeeThroughDoors.Cell> e : SeeThroughDoors.cells().entrySet()) {
            BlockPos pos = e.getKey();
            int bx = pos.getX(), by = pos.getY(), bz = pos.getZ();
            if (!volume.isInside(bx, by, bz)) continue;
            int relX = bx - originBlockX, relY = by - originBlockY, relZ = bz - originBlockZ;
            BlockState[] section = blockArrays[localSectionIndex(relX >> 4, relY >> 4, relZ >> 4)];
            int blockIdx = localBlockIndex(relX & 15, relY & 15, relZ & 15);
            BlockState existing = section[blockIdx];
            if (existing != null && existing.getBlock() == e.getValue().block()) section[blockIdx] = SeeThroughDoors.AIR;
        }
    }

    @Unique
    private void system22$apply() {
        for (Map.Entry<BlockPos, BlockState> e : M7BlockOverlay.OVERRIDES.entrySet()) {
            BlockPos pos = e.getKey();
            int bx = pos.getX(), by = pos.getY(), bz = pos.getZ();
            if (!volume.isInside(bx, by, bz)) continue;

            int relX = bx - originBlockX, relY = by - originBlockY, relZ = bz - originBlockZ;
            BlockState[] section = blockArrays[localSectionIndex(relX >> 4, relY >> 4, relZ >> 4)];
            int blockIdx = localBlockIndex(relX & 15, relY & 15, relZ & 15);

            BlockState existing = section[blockIdx];
            if (existing == null || existing.isAir()) continue;

            section[blockIdx] = e.getValue();
        }
    }

    private static int localBlockIndex(int x, int y, int z) {
        return (y << 8) | (z << 4) | x;
    }

    private static int localSectionIndex(int sx, int sy, int sz) {
        return (sy * 3 + sz) * 3 + sx;
    }
}
