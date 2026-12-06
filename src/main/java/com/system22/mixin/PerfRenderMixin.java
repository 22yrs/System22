package com.system22.mixin;

import com.system22.feature.performance.PerfReadout;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public class PerfRenderMixin {

    @Inject(method = "extract", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/extract/LevelExtractor;extract(Lnet/minecraft/client/DeltaTracker;Lnet/minecraft/client/Camera;F)V"))
    private void system22$extractWorldStart(DeltaTracker delta, boolean render, CallbackInfo ci) {
        if (PerfReadout.on) PerfReadout.begin(PerfReadout.WORLD);
    }

    @Inject(method = "extract", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/extract/LevelExtractor;extract(Lnet/minecraft/client/DeltaTracker;Lnet/minecraft/client/Camera;F)V", shift = At.Shift.AFTER))
    private void system22$extractWorldEnd(DeltaTracker delta, boolean render, CallbackInfo ci) {
        if (PerfReadout.on) PerfReadout.end(PerfReadout.WORLD);
    }

    @Inject(method = "extract", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;extractRenderState(Lnet/minecraft/client/DeltaTracker;ZZ)V"))
    private void system22$extractGuiStart(DeltaTracker delta, boolean render, CallbackInfo ci) {
        if (PerfReadout.on) PerfReadout.begin(PerfReadout.GUI);
    }

    @Inject(method = "extract", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;extractRenderState(Lnet/minecraft/client/DeltaTracker;ZZ)V", shift = At.Shift.AFTER))
    private void system22$extractGuiEnd(DeltaTracker delta, boolean render, CallbackInfo ci) {
        if (PerfReadout.on) PerfReadout.end(PerfReadout.GUI);
    }

    @Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;renderLevel()V"))
    private void system22$renderWorldStart(CallbackInfo ci) {
        if (PerfReadout.on) PerfReadout.begin(PerfReadout.WORLD);
    }

    @Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;renderLevel()V", shift = At.Shift.AFTER))
    private void system22$renderWorldEnd(CallbackInfo ci) {
        if (PerfReadout.on) PerfReadout.end(PerfReadout.WORLD);
    }

    @Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/GuiRenderer;render()V"))
    private void system22$renderGuiStart(CallbackInfo ci) {
        if (PerfReadout.on) PerfReadout.begin(PerfReadout.GUI);
    }

    @Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/GuiRenderer;render()V", shift = At.Shift.AFTER))
    private void system22$renderGuiEnd(CallbackInfo ci) {
        if (PerfReadout.on) PerfReadout.end(PerfReadout.GUI);
    }
}
