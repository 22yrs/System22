package com.system22.mixin;

import com.system22.auth.CoreLoader;
import com.system22.data.DataStore;
import com.system22.feature.misc.IrcChat;
import com.system22.util.ErrorReport;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Style;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChatScreen.class)
public class IrcReplyClickMixin {

    @Inject(method = "handleComponentClicked", at = @At("HEAD"), cancellable = true)
    private void system22$ircReplyClick(Style style, boolean insert, CallbackInfoReturnable<Boolean> cir) {
        if (!CoreLoader.isLoaded()) return;
        if (!(style.getClickEvent() instanceof ClickEvent.SuggestCommand s) || !s.command().startsWith(IrcChat.REPLY_CLICK)) return;
        cir.setReturnValue(true);
        if (!DataStore.settings.ircChat) return;
        try {
            String fill = IrcChat.reply(s.command());
            if (fill != null) ((ChatScreen) (Object) this).insertText(fill, true);
        } catch (Throwable t) {
            ErrorReport.send("E1934", "IRC Reply Click", t);
        }
    }
}
