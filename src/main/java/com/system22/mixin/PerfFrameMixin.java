package com.system22.mixin;

import com.system22.auth.CoreLoader;
import com.system22.feature.performance.PerfReadout;
import com.system22.util.ErrorReport;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public class PerfFrameMixin {

    @Inject(method = "runTick", at = @At("HEAD"))
    private void system22$frame(boolean advance, CallbackInfo ci) {
        if (!CoreLoader.isLoaded()) return;
        try {
            PerfReadout.frameStart();
        } catch (Throwable t) {
            ErrorReport.send("E2001", "Performance Readout Frame", t);
        }
    }

    @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/PacketProcessor;processQueuedPackets()V"))
    private void system22$tickStart(boolean advance, CallbackInfo ci) {
        if (PerfReadout.on) PerfReadout.begin(PerfReadout.TICK);
    }

    @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;renderFrame(Z)V"))
    private void system22$tickEnd(boolean advance, CallbackInfo ci) {
        if (PerfReadout.on) PerfReadout.end(PerfReadout.TICK);
    }

    @Inject(method = "renderFrame", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;submit()V"))
    private void system22$presentStart(boolean advance, CallbackInfo ci) {
        if (PerfReadout.on) PerfReadout.begin(PerfReadout.PRESENT);
    }

    @Inject(method = "renderFrame", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/device/GpuSurface;present()V", shift = At.Shift.AFTER))
    private void system22$presentEnd(boolean advance, CallbackInfo ci) {
        if (PerfReadout.on) PerfReadout.end(PerfReadout.PRESENT);
    }

    @Inject(method = "renderFrame", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/FramerateLimiter;limitDisplayFPS(I)V"))
    private void system22$limitStart(boolean advance, CallbackInfo ci) {
        if (PerfReadout.on) PerfReadout.begin(PerfReadout.LIMITER);
    }

    @Inject(method = "renderFrame", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/FramerateLimiter;limitDisplayFPS(I)V", shift = At.Shift.AFTER))
    private void system22$limitEnd(boolean advance, CallbackInfo ci) {
        if (PerfReadout.on) PerfReadout.end(PerfReadout.LIMITER);
    }
}
