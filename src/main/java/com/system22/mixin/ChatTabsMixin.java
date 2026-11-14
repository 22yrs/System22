package com.system22.mixin;

import com.system22.auth.CoreLoader;
import com.system22.feature.general.ChatTabs;
import com.system22.util.ErrorReport;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(ChatComponent.class)
public class ChatTabsMixin {

    @Shadow @Final private List<GuiMessage.Line> trimmedMessages;

    @Shadow
    private void addMessageToDisplayQueue(GuiMessage message) {
        throw new AssertionError();
    }

    @Inject(method = "addMessageToDisplayQueue", at = @At("HEAD"), cancellable = true)
    private void system22$chatTabsFilter(GuiMessage message, CallbackInfo ci) {
        if (!CoreLoader.isLoaded()) return;
        try {
            if (!ChatTabs.shows(message)) ci.cancel();
        } catch (Throwable t) {
            ErrorReport.send("E1911", "Chat Tabs Filter", t);
        }
    }

    @Inject(method = "addMessageToQueue", at = @At("HEAD"))
    private void system22$chatTabsRecord(GuiMessage message, CallbackInfo ci) {
        if (!CoreLoader.isLoaded()) return;
        try {
            ChatTabs.record(message);
        } catch (Throwable t) {
            ErrorReport.send("E1914", "Chat Tabs History", t);
        }
    }

    @Inject(method = "refreshTrimmedMessages", at = @At("HEAD"), cancellable = true)
    private void system22$chatTabsRebuild(CallbackInfo ci) {
        if (!CoreLoader.isLoaded()) return;
        try {
            List<GuiMessage> h = ChatTabs.history();
            if (h == null) return;
            trimmedMessages.clear();
            ChatTabs.rebuilding(true);
            try {
                for (int i = h.size() - 1; i >= 0; i--) addMessageToDisplayQueue(h.get(i));
            } finally {
                ChatTabs.rebuilding(false);
            }
            ci.cancel();
        } catch (Throwable t) {
            ErrorReport.send("E1915", "Chat Tabs Rebuild", t);
        }
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void system22$chatTabsTick(CallbackInfo ci) {
        if (!CoreLoader.isLoaded()) return;
        try {
            ChatTabs.tick();
        } catch (Throwable t) {
            ErrorReport.send("E1916", "Chat Tabs Tick", t);
        }
    }

    @Inject(method = "clearMessages", at = @At("HEAD"))
    private void system22$chatTabsClear(boolean history, CallbackInfo ci) {
        if (!CoreLoader.isLoaded()) return;
        try {
            ChatTabs.clear();
        } catch (Throwable t) {
            ErrorReport.send("E1916", "Chat Tabs Clear", t);
        }
    }
}
