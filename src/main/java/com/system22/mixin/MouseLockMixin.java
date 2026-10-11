package com.system22.mixin;

import com.system22.auth.CoreLoader;
import com.system22.feature.general.MouseLock;
import com.system22.util.ErrorReport;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public class MouseLockMixin {

    @Inject(method = "turnPlayer", at = @At("HEAD"), cancellable = true)
    private void system22$lockTurn(double mousea, CallbackInfo ci) {
        if (!CoreLoader.isLoaded()) return;
        try {
            if (MouseLock.isLocked()) ci.cancel();
        } catch (Throwable t) {
            ErrorReport.send("E1908", "Mouse Lock Turn", t);
        }
    }
}
