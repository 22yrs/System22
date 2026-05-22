package com.system22.mixin;

import com.system22.feature.dungeon.render.M7BlockOverlay;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Fallback for the vanilla mesher (no Sodium). Swaps block states inside the
 * per-section snapshot. With Sodium installed, this mixin attaches but never
 * fires — {@link SodiumLevelSliceMixin} handles meshing there.
 */
@Mixin(RenderSectionRegion.class)
public class RenderSectionRegionMixin {

    @Inject(method = "getBlockState", at = @At("RETURN"), cancellable = true)
    private void system22$replace(BlockPos pos, CallbackInfoReturnable<BlockState> cir) {
        if (!M7BlockOverlay.isActive()) return;
        BlockState original = cir.getReturnValue();
        if (original == null || original.isAir()) return;
        BlockState swap = M7BlockOverlay.OVERRIDES.get(pos);
        if (swap != null) cir.setReturnValue(swap);
    }
}
