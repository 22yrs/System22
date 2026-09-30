package com.system22.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.system22.util.ErrorReport;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(KeyboardHandler.class)
public class ScreenKeyGuardMixin {

    @WrapOperation(method = "keyPress", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;keyPressed(Lnet/minecraft/client/input/KeyEvent;)Z"))
    private boolean system22$guardKey(Screen s, KeyEvent e, Operation<Boolean> op) {
        if (!ErrorReport.ours(s)) return op.call(s, e);
        try { return op.call(s, e); } catch (Throwable t) { ErrorReport.screen("E1103", s, t); return true; }
    }

    @WrapOperation(method = "keyPress", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;keyReleased(Lnet/minecraft/client/input/KeyEvent;)Z"))
    private boolean system22$guardKeyUp(Screen s, KeyEvent e, Operation<Boolean> op) {
        if (!ErrorReport.ours(s)) return op.call(s, e);
        try { return op.call(s, e); } catch (Throwable t) { ErrorReport.screen("E1103", s, t); return true; }
    }

    @WrapOperation(method = "charTyped", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;charTyped(Lnet/minecraft/client/input/CharacterEvent;)Z"))
    private boolean system22$guardChar(Screen s, CharacterEvent e, Operation<Boolean> op) {
        if (!ErrorReport.ours(s)) return op.call(s, e);
        try { return op.call(s, e); } catch (Throwable t) { ErrorReport.screen("E1103", s, t); return true; }
    }
}
