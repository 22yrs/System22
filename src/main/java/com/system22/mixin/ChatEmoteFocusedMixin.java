package com.system22.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.system22.auth.CoreLoader;
import com.system22.feature.dev.streamchat.ChatEmoteRenderer;
import com.system22.feature.dev.streamchat.StreamChat;
import com.system22.util.ErrorReport;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.minecraft.client.gui.components.ChatComponent$DrawingFocusedGraphicsAccess")
public class ChatEmoteFocusedMixin {

    @Shadow @Final private GuiGraphicsExtractor graphics;
    @Shadow @Final private Font font;

    @ModifyReturnValue(method = "handleMessage", at = @At("TAIL"))
    private boolean system22$drawEmotes(boolean original, int textTop, float opacity,
                                        FormattedCharSequence message) {
        if (!StreamChat.hasEmotes()) return original;
        if (!CoreLoader.isLoaded()) return original;
        try {
            ChatEmoteRenderer.draw(this.graphics, this.font, textTop, opacity, message);
        } catch (Throwable t) {
            ErrorReport.send("E502", "Chat Emotes", t);
        }
        return original;
    }
}
