package com.system22.mixin;

import com.system22.auth.CoreLoader;
import com.system22.feature.general.ChatPeek;
import com.system22.util.ErrorReport;
import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(Gui.class)
public class ChatPeekGuiMixin {

    @ModifyArg(
        method = "extractChat",
        at = @At(value = "INVOKE",
                 target = "Lnet/minecraft/client/gui/components/ChatComponent;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;IIILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V"),
        index = 2)
    private int system22$peekNoFade(int tickCount) {
        if (!CoreLoader.isLoaded()) return tickCount;
        try {
            return ChatPeek.active() ? 0 : tickCount;
        } catch (Throwable t) {
            ErrorReport.send("E1902", "Chat Peek", t);
            return tickCount;
        }
    }
}
