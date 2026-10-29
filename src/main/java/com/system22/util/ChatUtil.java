package com.system22.util;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;

import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

public class ChatUtil {

    private static final String PREFIX = "§f22 §b» §r";
    private static final int SPACE_W = 4;
    private static final int BOLD_SPACE_W = 5;

    /** Longest /pc body: the vanilla chat box caps at 256 including "/pc ". */
    public static final int MAX_PC = 252;

    private static final Pattern LINE_SPLIT = Pattern.compile("\\R");
    private static final Pattern COLOR_STRIP = Pattern.compile("§[0-9a-fk-orA-FK-OR]");

    public static String stripColor(String s) {
        if (s == null) return null;
        return COLOR_STRIP.matcher(s).replaceAll("");
    }

    private static final Pattern PLAYER_CHAT = Pattern.compile(
            "^(?:(?:Party|Guild|Officer|Co-op) > |(?:From|To) (?:\\[[^\\]]+] )?\\w{1,16}: |\\[\\d+] )");

    public static boolean isPlayerChat(String s) {
        return s != null && PLAYER_CHAT.matcher(stripColor(s)).find();
    }

    public static void msg(String message) {
        Minecraft mc = Minecraft.getInstance();
        Component line = Component.literal(PREFIX + message);
        if (mc.player != null) {
            mc.player.sendSystemMessage(line);
        }
    }

    public static void raw(String message) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.sendSystemMessage(Component.literal(message));
        }
    }

    public static String prefix() {
        return PREFIX;
    }

    public static int width(String s) {
        return Minecraft.getInstance().font.width(stripColor(s));
    }

    public static String filler(int px) {
        if (px < SPACE_W) return "";
        int n = px / SPACE_W;
        int bold = Math.min(px - n * SPACE_W, n * (BOLD_SPACE_W - SPACE_W));
        return "§l" + " ".repeat(bold) + "§r" + " ".repeat(n - bold);
    }

    public static void send(Component line) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.sendSystemMessage(line);
    }

    public static void sendCommandLater(String command, long delayMs) {
        String safe = net.minecraft.util.StringUtil.filterText(command);
        Background.SCHEDULER.schedule(() -> Minecraft.getInstance().execute(() -> {
            var conn = Minecraft.getInstance().getConnection();
            if (conn != null) conn.sendCommand(safe);
        }), delayMs, TimeUnit.MILLISECONDS);
    }

    public static void partyChat(String message) {
        if (message == null) return;
        long delayMs = ThreadLocalRandom.current().nextLong(50, 251);
        for (String line : LINE_SPLIT.split(message)) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) continue;
            if (trimmed.length() > MAX_PC) {
                ErrorReport.alert("E1810", "Party Chat Message", "cut from " + trimmed.length() + " to " + MAX_PC + " characters: " + trimmed);
                trimmed = trimmed.substring(0, MAX_PC);
            }
            sendCommandLater("pc " + trimmed, delayMs);
            delayMs += ThreadLocalRandom.current().nextLong(120, 261);
        }
    }

    public static void msgHover(String message, String hoverText) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        Component hover = Component.literal(hoverText);
        Component line = Component.literal(PREFIX + message)
                .withStyle(style -> style.withHoverEvent(new HoverEvent.ShowText(hover)));
        mc.player.sendSystemMessage(line);
    }
}
