package com.system22.util;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Location {

    private static final Pattern SIDEBAR_FLOOR = Pattern.compile("The Catacombs \\(([FM]?)([\\dE])\\)");

    private static volatile boolean tabDirty     = true;
    private static volatile boolean sidebarDirty = true;
    private static volatile int     tabChanges     = 0;
    private static volatile int     sidebarChanges = 0;

    private static volatile String  island     = "";
    private static volatile boolean areaLine   = false;
    private static volatile boolean catacombs  = false;
    private static volatile boolean serverLine = false;
    private static volatile int     floor      = -1;
    private static volatile boolean master     = false;

    private Location() {}

    public static void register() {
        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((client, world) -> reset());
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> reset());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> reset());
    }

    public static void onTabChanged() {
        tabDirty = true;
        tabChanges++;
    }

    public static void onSidebarChanged() {
        sidebarDirty = true;
        sidebarChanges++;
    }

    public static int tabChanges() {
        return tabChanges;
    }

    public static int sidebarChanges() {
        return sidebarChanges;
    }

    private static void reset() {
        floor = -1;
        master = false;
        onTabChanged();
        onSidebarChanged();
    }

    public static String island() {
        refreshTab();
        return island;
    }

    public static boolean skyBlockTab() {
        refreshTab();
        return serverLine;
    }

    public static boolean inGarden() {
        refreshTab();
        return areaLine && island.startsWith("Garden");
    }

    public static boolean inDungeon() {
        refreshSidebar();
        return floor >= 0 || catacombs;
    }

    public static int floor() {
        refreshSidebar();
        return floor;
    }

    public static boolean masterMode() {
        refreshSidebar();
        return master;
    }

    private static void refreshTab() {
        if (!tabDirty) return;
        tabDirty = false;
        String area = null;
        String dungeon = null;
        boolean server = false;
        try {
            ClientPacketListener conn = Minecraft.getInstance().getConnection();
            if (conn != null) {
                for (PlayerInfo info : conn.getListedOnlinePlayers()) {
                    Component name = info.getTabListDisplayName();
                    if (name == null) continue;
                    String s = name.getString();
                    if (s.indexOf('§') >= 0) s = ColorUtil.stripColors(s);
                    if (s.indexOf(": ") < 0) continue;
                    int i;
                    if (!server && s.contains("Server: ")) server = true;
                    if (area == null && (i = s.indexOf("Area: ")) >= 0) area = s.substring(i + 6).strip();
                    else if (dungeon == null && (i = s.indexOf("Dungeon: ")) >= 0) dungeon = s.substring(i + 9).strip();
                    if (server && (area != null || dungeon != null)) break;
                }
            }
        } catch (Exception e) {
            ErrorReport.send("E213", "Location Detection", e);
        }
        island     = area != null ? area : dungeon != null ? dungeon : "";
        areaLine   = area != null;
        catacombs  = dungeon != null && dungeon.startsWith("Catacombs");
        serverLine = server;
    }

    private static void refreshSidebar() {
        refreshTab();
        if (!sidebarDirty || floor >= 0 || areaLine) return;
        sidebarDirty = false;
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) return;
            Scoreboard sb = mc.level.getScoreboard();
            Objective sidebar = sb.getDisplayObjective(DisplaySlot.SIDEBAR);
            if (sidebar == null) return;
            for (PlayerScoreEntry entry : sb.listPlayerScores(sidebar)) {
                String owner = entry.owner();
                PlayerTeam team = sb.getPlayersTeam(owner);
                String raw = team != null
                        ? team.getPlayerPrefix().getString() + team.getPlayerSuffix().getString()
                        : owner;
                if (raw.indexOf('§') >= 0) raw = ColorUtil.stripColors(raw);
                if (raw.indexOf("Catacombs") < 0) continue;
                Matcher m = SIDEBAR_FLOOR.matcher(raw);
                if (!m.find()) continue;
                String f = m.group(2);
                int n;
                if ("E".equals(f)) {
                    n = 0;
                } else {
                    try { n = Integer.parseInt(f); } catch (NumberFormatException e) { n = 1; }
                }
                master = "M".equals(m.group(1));
                floor = n;
                return;
            }
        } catch (Exception e) {
            ErrorReport.send("E214", "Floor Detection", e);
        }
    }
}
