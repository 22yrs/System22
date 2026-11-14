package com.system22.mixin;

import com.system22.auth.CoreLoader;
import com.system22.data.DataStore;
import com.system22.feature.misc.ClearSwampWater;
import com.system22.util.ErrorReport;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = FogRenderer.class, priority = 500)
public class ClearSwampWaterMixin {

    @Inject(method = "setupFog", at = @At("RETURN"))
    private void system22$clearSwampWater(Camera camera, int renderDistance, DeltaTracker delta, float partialTick, ClientLevel level, CallbackInfoReturnable<FogData> cir) {
        if (!CoreLoader.isLoaded()) return;
        if (!DataStore.settings.clearSwampWater) return;
        try {
            ClearSwampWater.apply(cir.getReturnValue(), camera, level);
        } catch (Throwable t) {
            ErrorReport.send("E925", "Clear Swamp Water", t);
        }
    }
}
