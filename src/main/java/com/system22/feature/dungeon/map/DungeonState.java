package com.system22.feature.dungeon.map;

import com.system22.util.ColorUtil;
import com.system22.util.Roman;
import com.system22.util.ErrorReport;
import com.system22.util.Location;
import com.system22.util.PacketClock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class DungeonState {

    private DungeonState() {}

    private static final Pattern ENTERED_FLOOR = Pattern.compile("entered .*?The Catacombs, Floor (\\w+)!");

    private static int chatFloor = -1;

    private static final Logger LOG = LoggerFactory.getLogger("System22/Map");

    private static volatile boolean inBoss = false;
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

    public static boolean onDungeonSim() {
        ServerData server = Minecraft.getInstance().getCurrentServer();
        if (server == null || server.ip == null) return false;
        String host = server.ip.strip().toLowerCase(Locale.ROOT);
        return host.startsWith("mc.a18jc.com") || host.startsWith("hypixelp3sim.zapto.org");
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
    }

    public static boolean isInDungeon() {
        return Location.inDungeon();
    }

    public static int floorNumber() {
        return chatFloor >= 0 ? chatFloor : Location.floor();
    }

    public static boolean isMasterMode() {
        return Location.masterMode();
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
        int f = Location.floor();
        if (f == 0) return ENTRANCE;
        if (f < 1 || f > 7) return null;
        return (Location.masterMode() ? "M" : "F") + f;
    }
}
