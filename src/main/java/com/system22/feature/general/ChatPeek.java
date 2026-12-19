package com.system22.feature.general;

import com.mojang.blaze3d.platform.InputConstants;
import com.system22.client.ModKeybinds;
import com.system22.data.DataStore;
import com.system22.util.ErrorReport;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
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
        if (mc.player == null) return false;
        Screen screen = mc.gui.screen();
        if (screen == null) return k.isDown();
        return DataStore.settings.chatPeekInGui && screen instanceof AbstractContainerScreen<?> && !typing(screen) && rawDown(k);
    }

    private static boolean typing(Screen screen) {
        return InventorySearch.typing() || screen.getFocused() instanceof EditBox box && box.isFocused() && box.visible;
    }

    private static boolean rawDown(KeyMapping k) {
        if (k.isUnbound()) return false;
        InputConstants.Key key = InputConstants.getKey(k.saveString());
        return key.getType() == InputConstants.Type.KEYBOARD && InputConstants.isKeyDown(key.getValue());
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
        if (Minecraft.getInstance().gui.screen() != null) return false;
        return scroll(amount);
    }

    public static boolean onScreenScroll(double amount) {
        return scroll(amount);
    }

    private static boolean scroll(double amount) {
        if (!active()) return false;
        double lines = Mth.clamp(amount, -1.0, 1.0);
        if (!Minecraft.getInstance().hasShiftDown()) lines *= 7.0;
        Minecraft.getInstance().gui.hud.getChat().scrollChat((int) lines);
        return true;
    }
}
