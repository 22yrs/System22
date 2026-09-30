package com.system22.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.system22.util.ErrorReport;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MouseHandler.class)
public class ScreenMouseGuardMixin {

    @WrapOperation(method = "onButton", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;mouseClicked(Lnet/minecraft/client/input/MouseButtonEvent;Z)Z"))
    private boolean system22$guardClick(Screen s, MouseButtonEvent e, boolean dbl, Operation<Boolean> op) {
        if (!ErrorReport.ours(s)) return op.call(s, e, dbl);
        try { return op.call(s, e, dbl); } catch (Throwable t) { ErrorReport.screen("E1102", s, t); return true; }
    }

    @WrapOperation(method = "onButton", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;mouseReleased(Lnet/minecraft/client/input/MouseButtonEvent;)Z"))
    private boolean system22$guardRelease(Screen s, MouseButtonEvent e, Operation<Boolean> op) {
        if (!ErrorReport.ours(s)) return op.call(s, e);
        try { return op.call(s, e); } catch (Throwable t) { ErrorReport.screen("E1102", s, t); return true; }
    }

    @WrapOperation(method = "onScroll", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;mouseScrolled(DDDD)Z"))
    private boolean system22$guardScroll(Screen s, double x, double y, double h, double v, Operation<Boolean> op) {
        if (!ErrorReport.ours(s)) return op.call(s, x, y, h, v);
        try { return op.call(s, x, y, h, v); } catch (Throwable t) { ErrorReport.screen("E1102", s, t); return true; }
    }

    @WrapOperation(method = "handleAccumulatedMovement", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;mouseMoved(DD)V"))
    private void system22$guardMove(Screen s, double x, double y, Operation<Void> op) {
        if (!ErrorReport.ours(s)) { op.call(s, x, y); return; }
        try { op.call(s, x, y); } catch (Throwable t) { ErrorReport.screen("E1102", s, t); }
    }

    @WrapOperation(method = "handleAccumulatedMovement", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;mouseDragged(Lnet/minecraft/client/input/MouseButtonEvent;DD)Z"))
    private boolean system22$guardDrag(Screen s, MouseButtonEvent e, double dx, double dy, Operation<Boolean> op) {
        if (!ErrorReport.ours(s)) return op.call(s, e, dx, dy);
        try { return op.call(s, e, dx, dy); } catch (Throwable t) { ErrorReport.screen("E1102", s, t); return true; }
    }
}
