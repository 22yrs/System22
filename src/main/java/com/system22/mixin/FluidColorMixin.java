package com.system22.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.system22.auth.CoreLoader;
import com.system22.data.DataStore;
import com.system22.util.ErrorReport;
import com.system22.data.Settings;
import com.system22.feature.misc.FluidColors;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.block.FluidStateModelSet;
import net.minecraft.client.resources.model.sprite.MaterialBaker;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;

@Mixin(FluidStateModelSet.class)
public class FluidColorMixin {

    @Inject(method = "bake", at = @At("RETURN"))
    private static void system22$bakeColors(MaterialBaker baker, CallbackInfoReturnable<Map<Fluid, FluidModel>> cir) {
        if (!CoreLoader.isLoaded()) return;
        try {
            FluidColors.bake(baker);
        } catch (Throwable t) {
            ErrorReport.send("E927", "Fluid Colors", t);
        }
    }

    @ModifyReturnValue(method = "get", at = @At("RETURN"))
    private FluidModel system22$fluidColors(FluidModel original, FluidState state) {
        if (!CoreLoader.isLoaded()) return original;
        Settings s = DataStore.settings;
        FluidModel m = s.lavaColor && state.getType().isSame(Fluids.LAVA) ? FluidColors.lava
                : s.waterColor && state.getType().isSame(Fluids.WATER) ? FluidColors.water
                : null;
        return m != null ? m : original;
    }
}
