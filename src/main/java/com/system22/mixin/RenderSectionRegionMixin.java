package com.system22.mixin;

import com.system22.feature.dev.M7BlockOverlay;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RenderSectionRegion.class)
public class RenderSectionRegionMixin {

    @Inject(method = "getBlockState", at = @At("RETURN"), cancellable = true)
    private void system22$replace(BlockPos pos, CallbackInfoReturnable<BlockState> cir) {
        if (!M7BlockOverlay.isActive()) return;
        if (pos.getY() != 63) return;
        BlockState original = cir.getReturnValue();
        if (original == null || original.isAir()) return;
        BlockState swap = M7BlockOverlay.OVERRIDES.get(pos);
        if (swap != null) cir.setReturnValue(swap);
    }
}
