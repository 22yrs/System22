package com.system22.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.system22.auth.CoreLoader;
import com.system22.feature.general.ChatTabs;
import com.system22.feature.misc.IrcChat;
import com.system22.util.ErrorReport;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChatScreen.class)
public class ChatTabsScreenMixin {

    @Inject(method = "init", at = @At("TAIL"))
    private void system22$chatTabsOpen(CallbackInfo ci) {
        if (!CoreLoader.isLoaded()) return;
        try {
            ChatTabs.onOpen();
        } catch (Throwable t) {
            ErrorReport.send("E1912", "Chat Tabs Open", t);
        }
    }

    @Inject(method = "removed", at = @At("HEAD"))
    private void system22$chatTabsClose(CallbackInfo ci) {
        if (!CoreLoader.isLoaded()) return;
        try {
            ChatTabs.onClose();
        } catch (Throwable t) {
            ErrorReport.send("E1912", "Chat Tabs Close", t);
        }
    }

    @Inject(method = "extractRenderState",
            at = @At(value = "INVOKE",
                     target = "Lnet/minecraft/client/gui/components/ChatComponent;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;IIILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V",
                     shift = At.Shift.AFTER))
    private void system22$chatTabsDraw(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial, CallbackInfo ci) {
        if (!CoreLoader.isLoaded()) return;
        try {
            ChatTabs.draw(g);
        } catch (Throwable t) {
            ErrorReport.send("E1909", "Chat Tabs Draw", t);
        }
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void system22$chatTabsClick(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        if (!CoreLoader.isLoaded()) return;
        try {
            if (ChatTabs.click(event.x(), event.y(), event.button())) cir.setReturnValue(true);
        } catch (Throwable t) {
            ErrorReport.send("E1910", "Chat Tabs Click", t);
        }
    }

    @WrapOperation(method = "handleChatInput",
                   at = @At(value = "INVOKE",
                            target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;sendChat(Ljava/lang/String;)V"))
    private void system22$ircTabSend(ClientPacketListener connection, String msg, Operation<Void> original) {
        boolean channel = false;
        boolean irc = false;
        try {
            if (CoreLoader.isLoaded()) {
                channel = IrcChat.channelOn();
                irc = channel || ChatTabs.ircTyping();
            }
            if (irc) IrcChat.send(msg);
        } catch (Throwable t) {
            if (channel) ErrorReport.send("E1923", "IRC Channel Send", t);
            else ErrorReport.send("E1920", "IRC Tab Send", t);
        }
        if (!irc) original.call(connection, msg);
    }
}
