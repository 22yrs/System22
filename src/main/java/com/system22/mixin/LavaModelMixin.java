package com.system22.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.system22.auth.CoreLoader;
import com.system22.data.DataStore;
import com.system22.feature.misc.LavaAsWater;
import com.system22.util.ErrorReport;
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
public class LavaModelMixin {

    @Inject(method = "bake", at = @At("RETURN"))
    private static void system22$bakeLava(MaterialBaker baker, CallbackInfoReturnable<Map<Fluid, FluidModel>> cir) {
        if (!CoreLoader.isLoaded()) return;
        try {
            LavaAsWater.bake(baker);
        } catch (Throwable t) {
            ErrorReport.send("E915", "Lava as Water", t);
        }
    }

    @ModifyReturnValue(method = "get", at = @At("RETURN"))
    private FluidModel system22$lavaAsWater(FluidModel original, FluidState state) {
        if (!CoreLoader.isLoaded() || !DataStore.settings.lavaAsWater) return original;
        FluidModel m = LavaAsWater.model;
        return m != null && state.getType().isSame(Fluids.LAVA) ? m : original;
    }
}
