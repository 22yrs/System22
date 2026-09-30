package com.system22.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.system22.util.ErrorReport;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Minecraft.class)
public class ScreenLifecycleGuardMixin {

    @WrapOperation(method = "setScreen", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;init(II)V"))
    private void system22$guardInit(Screen s, int w, int h, Operation<Void> op) {
        if (!ErrorReport.ours(s)) { op.call(s, w, h); return; }
        try {
            op.call(s, w, h);
        } catch (Throwable t) {
            ErrorReport.screen("E1104", s, t);
            Minecraft mc = (Minecraft) (Object) this;
            mc.execute(() -> { if (mc.screen == s) mc.setScreen(null); });
        }
    }

    @WrapOperation(method = "setScreen", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;added()V"))
    private void system22$guardAdded(Screen s, Operation<Void> op) {
        if (!ErrorReport.ours(s)) { op.call(s); return; }
        try { op.call(s); } catch (Throwable t) { ErrorReport.screen("E1104", s, t); }
    }

    @WrapOperation(method = "setScreen", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;removed()V"))
    private void system22$guardRemoved(Screen s, Operation<Void> op) {
        if (!ErrorReport.ours(s)) { op.call(s); return; }
        try { op.call(s); } catch (Throwable t) { ErrorReport.screen("E1107", s, t); }
    }

    @WrapOperation(method = "resizeGui", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;resize(II)V"))
    private void system22$guardResize(Screen s, int w, int h, Operation<Void> op) {
        if (!ErrorReport.ours(s)) { op.call(s, w, h); return; }
        try { op.call(s, w, h); } catch (Throwable t) { ErrorReport.screen("E1105", s, t); }
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;tick()V"))
    private void system22$guardTick(Screen s, Operation<Void> op) {
        if (!ErrorReport.ours(s)) { op.call(s); return; }
        try { op.call(s); } catch (Throwable t) { ErrorReport.screen("E1106", s, t); }
    }
}
