package com.system22.feature.general.tablist;

import com.system22.data.DataStore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;

public final class CompactTabList {

    private CompactTabList() {}

    private static final long REPARSE_INTERVAL_MS = 100L;

    private static List<RenderColumn> columns;
    private static long lastParseMs;

    public static boolean render(GuiGraphicsExtractor g, Component header, Component footer) {
        if (!DataStore.settings.compactTabList) return false;

        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() == null || !onHypixel(mc)) return false;

        long now = System.currentTimeMillis();
        if (columns == null || now - lastParseMs >= REPARSE_INTERVAL_MS) {
            columns = TabListParser.parse(mc, footer);
            lastParseMs = now;
        }
        if (columns == null || columns.isEmpty()) return false;

        TabListRenderer.render(g, mc, columns, header, footer);
        return true;
    }

    public static void reset() {
        columns = null;
        lastParseMs = 0L;
        lastIp = null;
        lastIpHypixel = false;
    }

    private static String lastIp = null;
    private static boolean lastIpHypixel = false;

    private static boolean onHypixel(Minecraft mc) {
        ServerData server = mc.getCurrentServer();
        String ip = server == null ? null : server.ip;
        if (ip == null) return false;
        if (!ip.equals(lastIp)) {
            lastIp = ip;
            lastIpHypixel = ip.toLowerCase(Locale.ROOT).contains("hypixel");
        }
        return lastIpHypixel;
    }
}
