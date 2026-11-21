package com.system22.mixin;

import com.system22.auth.CoreLoader;
import com.system22.data.DataStore;
import com.system22.feature.misc.IrcMedia;
import com.system22.util.ErrorReport;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Style;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiGraphicsExtractor.class)
public class ChatMediaHoverMixin {

    @Inject(method = "componentHoverEffect", at = @At("HEAD"), cancellable = true)
    private void system22$ircMediaHover(Font font, Style style, int x, int y, CallbackInfo ci) {
        if (!CoreLoader.isLoaded()) return;
        if (!DataStore.settings.ircChat) return;
        try {
            if (IrcMedia.hover((GuiGraphicsExtractor) (Object) this, font, style, x, y)) ci.cancel();
        } catch (Throwable t) {
            ErrorReport.send("E1931", "IRC Media Hover", t);
        }
    }
}
