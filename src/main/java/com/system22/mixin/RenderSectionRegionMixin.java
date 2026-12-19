package com.system22.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.system22.auth.CoreLoader;
import com.system22.feature.dungeon.M7BlockOverlay;
import com.system22.feature.dungeon.map.SeeThroughDoors;
import com.system22.util.ErrorReport;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(RenderSectionRegion.class)
public class RenderSectionRegionMixin {

    @ModifyReturnValue(method = "getBlockState", at = @At("RETURN"))
    private BlockState system22$replace(BlockState original, BlockPos pos) {
        if (!CoreLoader.isLoaded()) return original;
        try {
            if (SeeThroughDoors.hides(pos, original)) return SeeThroughDoors.AIR;
        } catch (Throwable t) {
            ErrorReport.send("E1244", "See-Through Doors", t);
        }
        try {
            if (!M7BlockOverlay.isActive()) return original;
            if (pos.getY() != M7BlockOverlay.OVERRIDE_Y) return original;
            if (original == null || original.isAir()) return original;
            BlockState swap = M7BlockOverlay.OVERRIDES.get(pos);
            return swap != null ? swap : original;
        } catch (Throwable t) {
            ErrorReport.send("E1907", "M7 Block Overlay", t);
            return original;
        }
    }
}
