package com.system22.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.system22.auth.CoreLoader;
import com.system22.feature.dev.streamchat.ChatEmoteRenderer;
import com.system22.feature.dev.streamchat.StreamChat;
import com.system22.util.ErrorReport;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.minecraft.client.gui.components.ChatComponent$DrawingBackgroundGraphicsAccess")
public class ChatEmoteBackgroundMixin {

    @Shadow @Final private GuiGraphicsExtractor graphics;

    @ModifyReturnValue(method = "handleMessage", at = @At("TAIL"))
    private boolean system22$drawEmotes(boolean original, int textTop, float opacity,
                                        FormattedCharSequence message) {
        if (!StreamChat.hasEmotes()) return original;
        if (!CoreLoader.isLoaded()) return original;
        try {
            ChatEmoteRenderer.draw(this.graphics, Minecraft.getInstance().font, textTop, opacity, message);
        } catch (Throwable t) {
            ErrorReport.send("E501", "Chat Emotes", t);
        }
        return original;
    }
}
