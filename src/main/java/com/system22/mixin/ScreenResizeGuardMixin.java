package com.system22.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.system22.util.ErrorReport;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Minecraft.class)
public class ScreenResizeGuardMixin {

    @WrapOperation(method = "resizeGui", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;resize(II)V"))
    private void system22$guardResize(Screen s, int w, int h, Operation<Void> op) {
        if (!ErrorReport.ours(s)) { op.call(s, w, h); return; }
        try { op.call(s, w, h); } catch (Throwable t) { ErrorReport.screen("E1105", s, t); }
    }
}
