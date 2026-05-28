package com.system22.util;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.regex.Pattern;

public class ChatUtil {

    private static final String PREFIX = "§f22 §b> §r";

    private static final Pattern COLOR_STRIP = Pattern.compile("§[0-9a-fk-orA-FK-OR]");

    public static String stripColor(String s) {
        if (s == null) return null;
        return COLOR_STRIP.matcher(s).replaceAll("");
    }

    public static void msg(String message) {
        Minecraft mc = Minecraft.getInstance();
        Component line = Component.literal(PREFIX + message);
        if (mc.player != null) {
            mc.player.displayClientMessage(line, false);
        }
    }
}
