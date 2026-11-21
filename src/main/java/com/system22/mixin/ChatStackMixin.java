package com.system22.mixin;

import com.system22.util.ErrorReport;
import com.system22.auth.CoreLoader;
import com.system22.data.DataStore;
import com.system22.feature.general.ChatTabs;
import com.system22.feature.misc.IrcMedia;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.IdentityHashMap;
import java.util.List;

@Mixin(ChatComponent.class)
public class ChatStackMixin {

    @Unique private static final int WINDOW_TICKS = 60 * 20;

    @Shadow @Final private Minecraft minecraft;
    @Shadow @Final private List<GuiMessage> allMessages;
    @Shadow @Final private List<GuiMessage.Line> trimmedMessages;

    @ModifyVariable(
        method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/multiplayer/chat/GuiMessageSource;Lnet/minecraft/client/multiplayer/chat/GuiMessageTag;)V",
        at = @At("HEAD"), argsOnly = true)
    private Component system22$stack(Component msg) {
        if (!CoreLoader.isLoaded() || !DataStore.settings.chatStacking) return msg;
        try {
            return system22$stackInner(msg);
        } catch (Throwable t) {
            ErrorReport.send("E905", "Chat Stacking", t);
            return msg;
        }
    }

    @Unique
    private Component system22$stackInner(Component msg) {
        String key = msg.getString();
        if (system22$separator(key) || IrcMedia.hasMedia(msg)) return msg;
        int now = minecraft.gui.hud.getGuiTicks();
        IdentityHashMap<GuiMessage, String> cache = system22$textCache;
        if (cache == null) cache = system22$textCache = new IdentityHashMap<>();
        cache.keySet().removeIf(g -> now - g.addedTime() > WINDOW_TICKS);
        for (int i = 0; i < allMessages.size(); i++) {
            GuiMessage old = allMessages.get(i);
            if (now - old.addedTime() > WINDOW_TICKS) break;
            int n = system22$count(old, cache.computeIfAbsent(old, g -> g.content().getString()), key);
            if (n == 0) continue;
            allMessages.remove(i);
            trimmedMessages.removeIf(l -> l.parent() == old);
            ChatTabs.forget(old);
            return Component.empty().append(msg)
                .append(Component.literal(" (" + (n + 1) + ")").withStyle(ChatFormatting.GRAY));
        }
        return msg;
    }

    @Unique
    private static int system22$count(GuiMessage g, String old, String key) {
        if (old.equals(key)) return 1;
        List<Component> sib = g.content().getSiblings();
        if (sib.size() != 2 || !sib.get(0).getString().equals(key)) return 0;
        String tail = sib.get(1).getString();
        if (tail.length() < 4 || tail.length() > 12 || !tail.startsWith(" (") || !tail.endsWith(")")) return 0;
        try {
            return Integer.parseInt(tail.substring(2, tail.length() - 1));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    @Unique
    private static boolean system22$separator(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c <= ' ' || c == '-' || c == '=' || c == '▬') continue;
            return false;
        }
        return true;
    }

    @Unique
    private static IdentityHashMap<GuiMessage, String> system22$textCache;
}
