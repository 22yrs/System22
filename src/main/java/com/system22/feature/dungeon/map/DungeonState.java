package com.system22.feature.dungeon.map;

import com.system22.util.ColorUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lightweight facade over System22's existing dungeon detection so the map subsystem
 * doesn't need to port Legitcat's 94KB {@code Scoreboard.java}/{@code Location.java}.
 *
 * Sidebar floor detection mirrors {@code DungeonSplits.detectFloorFromSidebar()}.
 * In/boss/seen-start detection and the tab roster are filled in during later milestones.
 */
public final class DungeonState {

    private DungeonState() {}

    private static final Pattern SIDEBAR_FLOOR = Pattern.compile("The Catacombs \\(([FM])(\\d)\\)");
    private static final Pattern ENTERED_FLOOR = Pattern.compile("entered The Catacombs, Floor (\\w+)!");

    private static int chatFloor = -1;

    private static boolean inBoss = false;
    private static boolean seenDungeonStart = false;
    private static boolean dungeonEnded = false;

    private static final String[] BOSS_ENTRY = {
        "[BOSS] Bonzo: Alright, maybe I'm just weak after all..",
        "[BOSS] Scarf: This is where the journey ends for you, Adventurers.",
        "[BOSS] The Professor: I was burdened with terrible news recently...",
        "[BOSS] Thorn: Welcome Adventurers! I am Thorn, the Spirit! And host of the Vegan Trials!",
        "[BOSS] Livid: Welcome, you've arrived right on time. I am Livid, the Master of Shadows.",
        "[BOSS] Sadan: So you made it all the way here... Now you wish to defy me? Sadan?!",
        "[BOSS] Maxor: WELL! WELL! WELL! LOOK WHO'S HERE!"
    };
    private static final String DUNGEON_START = "[NPC] Mort: Here, I found this map when I first entered the dungeon.";
    private static final java.util.Set<String> DUNGEON_END = java.util.Set.of(
        "                        The Catacombs - Entrance",
        "                         The Catacombs - Floor I",
        "                         The Catacombs - Floor II",
        "                        The Catacombs - Floor III",
        "                        The Catacombs - Floor IV",
        "                         The Catacombs - Floor V",
        "                        The Catacombs - Floor VI",
        "                        The Catacombs - Floor VII",
        "                 Master Mode The Catacombs - Floor I",
        "                Master Mode The Catacombs - Floor II",
        "                Master Mode The Catacombs - Floor III",
        "                Master Mode The Catacombs - Floor IV",
        "                 Master Mode The Catacombs - Floor V",
        "                Master Mode The Catacombs - Floor VI",
        "                Master Mode The Catacombs - Floor VII"
    );

    public static boolean isInBoss()         { return inBoss; }
    public static boolean seenDungeonStart() { return seenDungeonStart; }
    public static boolean dungeonEnded()     { return dungeonEnded; }

    /** Chat hook (wired from System22), takes the raw §-formatted message. */
    public static void onChatMessage(String msg) {
        if (msg == null) return;
        Matcher fm = ENTERED_FLOOR.matcher(msg);
        if (fm.find()) {
            int f = parseRomanFloor(fm.group(1));
            if (f >= 0) {
                chatFloor = f;
            }
        }
        for (String b : BOSS_ENTRY) if (msg.equals(b)) { inBoss = true; return; }
        if (DUNGEON_END.contains(msg)) { dungeonEnded = true; return; }
        if (msg.equals(DUNGEON_START)) { seenDungeonStart = true; }
    }

    private static int parseRomanFloor(String s) {
        if (s == null) return -1;
        s = s.trim();
        if (s.equalsIgnoreCase("Entrance")) return 0;
        return switch (s.toUpperCase()) {
            case "I" -> 1; case "II" -> 2; case "III" -> 3; case "IV" -> 4;
            case "V" -> 5; case "VI" -> 6; case "VII" -> 7;
            default -> { try { yield Integer.parseInt(s); } catch (Exception e) { yield -1; } }
        };
    }

    /** Reset on world change / disconnect / new dungeon. */
    public static void reset() {
        inBoss = false;
        seenDungeonStart = false;
        dungeonEnded = false;
        chatFloor = -1;
    }

    /**
     * True when the player is inside The Catacombs. Detected via the tab list
     * ("Dungeon: Catacombs"), the same robust method System22's other dungeon features use,
     * with the sidebar floor line as a fallback.
     */
    public static boolean isInDungeon() {
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.player.connection == null) return false;
            for (PlayerInfo info : mc.player.connection.getOnlinePlayers()) {
                String display = info.getTabListDisplayName() != null
                        ? info.getTabListDisplayName().getString()
                        : info.getProfile().name();
                if (ColorUtil.stripColors(display).contains("Dungeon: Catacombs")) return true;
            }
        } catch (Exception ignored) {}
        return sidebarFloorNumber() >= 0;
    }

    /**
     * Catacombs floor number: 0 = Entrance, 1..7 = F1..F7 / M1..M7.
     * Returns -1 when not detectable. Reads the sidebar; mirrors the score-entry parsing
     * used by DungeonSplits (owner string is the fallback when no team prefix/suffix).
     */
    public static int floorNumber() {
        if (chatFloor >= 0) return chatFloor;
        return sidebarFloorNumber();
    }

    /** Floor number from the in-dungeon SIDEBAR only (present only once physically inside). -1 if absent. */
    private static int sidebarFloorNumber() {
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) return -1;
            Scoreboard sb = mc.level.getScoreboard();
            Objective sidebar = sb.getDisplayObjective(DisplaySlot.SIDEBAR);
            if (sidebar == null) return -1;
            for (PlayerScoreEntry entry : sb.listPlayerScores(sidebar)) {
                String owner = entry.owner();
                PlayerTeam team = sb.getPlayersTeam(owner);
                String raw = team != null
                        ? team.getPlayerPrefix().getString() + team.getPlayerSuffix().getString()
                        : owner;
                String line = ColorUtil.stripColors(raw);
                Matcher m = SIDEBAR_FLOOR.matcher(line);
                if (m.find()) {
                    String f = m.group(2);
                    if ("E".equals(f)) return 0;
                    try { return Integer.parseInt(f); } catch (NumberFormatException e) { return 1; }
                }
            }
            return -1;
        } catch (Exception e) {
            return -1;
        }
    }

    /** Whether the current dungeon is Master Mode (M1..M7). */
    public static boolean isMasterMode() {
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) return false;
            Scoreboard sb = mc.level.getScoreboard();
            Objective sidebar = sb.getDisplayObjective(DisplaySlot.SIDEBAR);
            if (sidebar == null) return false;
            for (PlayerScoreEntry entry : sb.listPlayerScores(sidebar)) {
                PlayerTeam team = sb.getPlayersTeam(entry.owner());
                if (team == null) continue;
                String line = ColorUtil.stripColors(Component.empty()
                        .append(team.getPlayerPrefix())
                        .append(team.getPlayerSuffix())
                        .getString());
                Matcher m = SIDEBAR_FLOOR.matcher(line);
                if (m.find()) return "M".equals(m.group(1));
            }
            return false;
        } catch (Exception e) {
            return false;
        }
    }
}
