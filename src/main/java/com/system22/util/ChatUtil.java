package com.system22.util;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public class ChatUtil {

    private static final String PREFIX = "§f22 §b> §r";

    public static void msg(String message) {
        Minecraft mc = Minecraft.getInstance();
        Component line = Component.literal(PREFIX + message);
        if (mc.player != null) {
            mc.player.displayClientMessage(line, false);
        }
    }
}