package com.system22.feature.dungeon.map;

import com.system22.util.ColorUtil;
import com.system22.util.Roman;
import com.system22.util.ErrorReport;
import com.system22.util.PacketClock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class DungeonState {

    private DungeonState() {}

    private static final Pattern SIDEBAR_FLOOR = Pattern.compile("The Catacombs \\(([FM]?)([\\dE])\\)");
    private static final Pattern ENTERED_FLOOR = Pattern.compile("entered .*?The Catacombs, Floor (\\w+)!");

    private static int chatFloor = -1;

    private static final Logger LOG = LoggerFactory.getLogger("System22/Map");

    private static boolean inBoss = false;
    private static boolean started = false;
    private static boolean ended = false;
    private static long startedAt = 0;

    public static final Pattern RUN_END = Pattern.compile("Defeated .+ in (\\d[\\dhms ]+)", Pattern.MULTILINE);

    public static final Map<String, String> BOSS_ENTRY_SNIPPET = Map.of(
        "1", "I'm basically unbeatable",
        "2", "This is where the journey ends",
        "3", "I was burdened with terrible news",
        "4", "I am Thorn, the Spirit",
        "5", "I am Livid, the Master of Shadows",
        "6", "Now you wish to defy me",
        "7", "WELL! WELL! WELL!"
    );

    public static boolean isBossEntry(String plain) {
        if (!plain.startsWith("[BOSS] ")) return false;
        for (String snippet : BOSS_ENTRY_SNIPPET.values()) if (plain.contains(snippet)) return true;
        return false;
    }

    public static final String MORT_KEY = "found this map when I first entered";
    public static final String ALPHA_BLOOD_OPEN = "As I foresaw";

    public static final Pattern TABLIST =
            Pattern.compile("^\\[(\\d+)] (?:\\[\\w+] )*(\\w+) .*?\\((\\w+)(?: (\\w+))*\\)$");

    public static String normalizeFloor(String input) {
        if (input == null) return null;
        String s = input.trim().toUpperCase(Locale.ROOT);
        if (s.equals("E") || s.equals("ENTRANCE")) return ENTRANCE;
        if (s.length() == 1 && Character.isDigit(s.charAt(0))) s = "F" + s;
        if (s.length() != 2) return null;
        char t = s.charAt(0), n = s.charAt(1);
        if ((t != 'F' && t != 'M') || n < '1' || n > '7') return null;
        return s;
    }

    private static volatile int     cacheTick    = Integer.MIN_VALUE;
    private static volatile boolean cachedInCata = false;
    private static volatile int     cachedFloor  = -1;
    private static volatile boolean cachedMaster = false;

    public static boolean isInBoss() { return inBoss; }
    public static boolean hasStarted() { return started; }
    public static boolean hasEnded() { return ended; }
    public static long startedAt() { return startedAt; }

    public static boolean onAlpha() {
        ServerData server = Minecraft.getInstance().getCurrentServer();
        return server != null && server.ip != null && server.ip.toLowerCase(Locale.ROOT).startsWith("alpha.");
    }

    public static boolean onHypixel() {
        ServerData server = Minecraft.getInstance().getCurrentServer();
        if (server == null || server.ip == null) return false;
        String host = server.ip.strip().toLowerCase(Locale.ROOT);
        int port = host.lastIndexOf(':');
        if (port >= 0) host = host.substring(0, port);
        if (host.endsWith(".")) host = host.substring(0, host.length() - 1);
        return host.equals("hypixel.net") || host.endsWith(".hypixel.net") || host.equals("hypixel.io") || host.endsWith(".hypixel.io");
    }

    public static boolean noSave() {
        return onAlpha() || !onHypixel();
    }

    public static void onChatMessage(String msg) {
        if (msg == null) return;
        if (msg.indexOf("entered") < 0 && msg.indexOf("[BOSS]") < 0 && msg.indexOf("Defeated") < 0) return;
        Matcher fm = ENTERED_FLOOR.matcher(msg);
        if (fm.find()) {
            int f = parseRomanFloor(fm.group(1));
            if (f >= 0) {
                chatFloor = f;
            } else {
                ErrorReport.alert("E1212", "Floor Detection", "floor=" + fm.group(1) + " not understood in line=" + msg);
            }
        }
        String plain = ColorUtil.stripColors(msg);
        if (plain.contains(MORT_KEY) && !started) {
            started = true;
            startedAt = PacketClock.ms();
            if (!isInDungeon() && !onAlpha())
                ErrorReport.alert("E1220", "Dungeon Detection", "Mort's line came but neither the sidebar nor the tab list says Catacombs, dungeon features stay off | line " + plain.trim());
        }
        if (!inBoss && (started ? isBossEntry(plain)
                    : isInDungeon() && plain.startsWith("[BOSS] ") && !plain.startsWith("[BOSS] The Watcher"))) {
            inBoss = true;
            LOG.info("[DungeonMap] Boss flag set (started={}) by: {}", started, plain);
        }
        if (!ended && isInDungeon() && RUN_END.matcher(plain).find()) {
            ended = true;
            if (!inBoss && floorNumber() != 0)
                ErrorReport.alert("E1218", "Dungeon Map", "run ended with no boss flag | floor " + floorNumber()
                        + " | started " + started + " | line " + plain.trim());
        }
    }

    private static int parseRomanFloor(String s) {
        if (s == null) return -1;
        s = s.trim();
        if (s.equalsIgnoreCase("Entrance")) return 0;
        int roman = Roman.toInt(s);
        if (roman >= 1 && roman <= 7) return roman;
        try { int n = Integer.parseInt(s); return n >= 0 && n <= 7 ? n : -1; } catch (Exception e) { return -1; }
    }

    public static void reset() {
        inBoss = false;
        started = false;
        ended = false;
        chatFloor = -1;
        cacheTick    = Integer.MIN_VALUE;
        cachedInCata = false;
        cachedFloor  = -1;
        cachedMaster = false;
    }

    public static boolean isInDungeon() {
        refresh();
        return cachedInCata;
    }

    public static int floorNumber() {
        if (chatFloor >= 0) return chatFloor;
        refresh();
        return cachedFloor;
    }

    public static boolean isMasterMode() {
        refresh();
        return cachedMaster;
    }

    public static final String ENTRANCE = "Entrance";

    public static String parseFloorKey(String msg) {
        if (msg.contains("The Catacombs, Entrance")) return ENTRANCE;
        String prefix = (msg.contains("Master Mode") || msg.contains("MM The Catacombs")) ? "M" : "F";
        if (msg.contains("Floor VII")) return prefix + "7";
        if (msg.contains("Floor VI"))  return prefix + "6";
        if (msg.contains("Floor V"))   return prefix + "5";
        if (msg.contains("Floor IV"))  return prefix + "4";
        if (msg.contains("Floor III")) return prefix + "3";
        if (msg.contains("Floor II"))  return prefix + "2";
        if (msg.contains("Floor I"))   return prefix + "1";
        return null;
    }

    public static String sidebarFloorKey() {
        refresh();
        int f = cachedFloor;
        if (f == 0) return ENTRANCE;
        if (f < 1 || f > 7) return null;
        return (cachedMaster ? "M" : "F") + f;
    }

    private static void refresh() {
        Minecraft mc = Minecraft.getInstance();
        int tick = mc.gui == null ? 0 : mc.gui.hud.getGuiTicks();
        if (tick == cacheTick) return;
        cacheTick = tick;
        scanSidebar();
        cachedInCata = cachedFloor >= 0 || tabListSaysCatacombs();
    }

    private static String plain(String s) {
        return s.indexOf('\u00A7') < 0 ? s : ColorUtil.stripColors(s);
    }

    private static boolean tabListSaysCatacombs() {
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.player.connection == null) return false;
            for (PlayerInfo info : mc.player.connection.getOnlinePlayers()) {
                Component name = info.getTabListDisplayName();
                String display = name != null ? name.getString() : info.getProfile().name();
                if (display.indexOf("Catacombs") < 0) continue;
                if (plain(display).contains("Dungeon: Catacombs")) return true;
            }
        } catch (Exception t) {
            ErrorReport.send("E203", "Dungeon Detection", t);
        }
        return false;
    }

    private static void scanSidebar() {
        int floor = -1;
        boolean master = false;
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null) {
                Scoreboard sb = mc.level.getScoreboard();
                Objective sidebar = sb.getDisplayObjective(DisplaySlot.SIDEBAR);
                if (sidebar != null) {
                    for (PlayerScoreEntry entry : sb.listPlayerScores(sidebar)) {
                        String owner = entry.owner();
                        PlayerTeam team = sb.getPlayersTeam(owner);
                        String raw = team != null
                                ? team.getPlayerPrefix().getString() + team.getPlayerSuffix().getString()
                                : owner;
                        Matcher m = SIDEBAR_FLOOR.matcher(plain(raw));
                        if (m.find()) {
                            String f = m.group(2);
                            if ("E".equals(f)) {
                                floor = 0;
                            } else {
                                try { floor = Integer.parseInt(f); } catch (NumberFormatException e) { floor = 1; }
                            }
                            master = "M".equals(m.group(1));
                            break;
                        }
                    }
                }
            }
        } catch (Exception t) {
            ErrorReport.send("E204", "Floor Detection", t);
        }
        cachedFloor  = floor;
        cachedMaster = master;
    }
}
