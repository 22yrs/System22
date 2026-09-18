package com.system22.mixin;

import com.system22.auth.CoreLoader;
import com.system22.feature.general.ChatPeek;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public class ChatPeekScrollMixin {

    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void system22$peekScroll(long window, double xOffset, double yOffset, CallbackInfo ci) {
        if (!CoreLoader.isLoaded()) return;
        if (yOffset == 0.0) return;
        if (ChatPeek.onScroll(yOffset)) ci.cancel();
    }
}
