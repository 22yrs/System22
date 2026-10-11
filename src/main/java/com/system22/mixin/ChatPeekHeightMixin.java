package com.system22.mixin;

import com.system22.auth.CoreLoader;
import com.system22.feature.general.ChatPeek;
import com.system22.util.ErrorReport;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChatComponent.class)
public class ChatPeekHeightMixin {

    @Inject(method = "getHeight()I", at = @At("HEAD"), cancellable = true)
    private void system22$peekHeight(CallbackInfoReturnable<Integer> cir) {
        if (!CoreLoader.isLoaded()) return;
        try {
            if (!ChatPeek.active()) return;
            cir.setReturnValue(ChatComponent.getHeight(
                Minecraft.getInstance().options.chatHeightFocused().get()));
        } catch (Throwable t) {
            ErrorReport.send("E1903", "Chat Peek Height", t);
        }
    }
}
