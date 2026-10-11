package com.system22.mixin;

import com.system22.auth.CoreLoader;
import com.system22.feature.general.ChatPeek;
import com.system22.util.ErrorReport;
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
        try {
            if (ChatPeek.onScroll(yOffset)) ci.cancel();
        } catch (Throwable t) {
            ErrorReport.send("E1904", "Chat Peek Scroll", t);
        }
    }
}
