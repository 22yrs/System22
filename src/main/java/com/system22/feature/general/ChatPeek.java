package com.system22.feature.general;

import com.system22.client.ModKeybinds;
import com.system22.data.DataStore;
import com.system22.util.ErrorReport;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

public final class ChatPeek {

    private static boolean wasDown = false;

    private ChatPeek() {
    }

    public static boolean active() {
        if (!DataStore.settings.chatPeek) return false;
        var k = ModKeybinds.CHAT_PEEK;
        Minecraft mc = Minecraft.getInstance();
        if (k == null) {
            if (mc.player != null) ErrorReport.alert("E1510", "Chat Peek", "keybind was never registered, Chat Peek can't turn on");
            return false;
        }
        if (!k.isDown()) return false;
        return mc.gui.screen() == null && mc.player != null;
    }

    public static void tick() {
        boolean down = active();
        if (wasDown && !down) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.gui != null) mc.gui.hud.getChat().resetChatScroll();
        }
        wasDown = down;
    }

    public static boolean onScroll(double amount) {
        if (!active()) return false;
        double lines = Mth.clamp(amount, -1.0, 1.0);
        if (!Minecraft.getInstance().hasShiftDown()) lines *= 7.0;
        Minecraft.getInstance().gui.hud.getChat().scrollChat((int) lines);
        return true;
    }
}
