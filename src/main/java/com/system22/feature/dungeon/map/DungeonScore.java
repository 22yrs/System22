package com.system22.feature.dungeon.map;

import com.system22.data.DataStore;
import com.system22.util.ChatUtil;
import com.system22.util.ColorUtil;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Dungeon score model + 270/300 computation. Combines the live {@link TabData} stats (parsed from
 * the tab list) with the world-scan secrets ({@link Scan#allSecrets}) and the async Hypixel
 * election (Paul/EZPZ) bonus.
 *
 * Ported from Legitcat's {@code Scoreboard.TabData} + {@code Score}. The floor number / master mode
 * come from {@link DungeonState}; "solo clearing" and the Skytils-specific bonuses are not ported
 * (legit mode reduces to the user toggle, matching the rest of the map subsystem).
 */
public final class DungeonScore {

    private DungeonScore() {}

    public static int secretsFound;
    public static float secretsPercent;
    public static int crypts;
    public static int completedRooms;
    public static int deaths;
    public static int percentCleared;
    public static int puzzleCount;
    public static int puzzlesCompleted;
    public static boolean mimicKilled;
    public static boolean princeKilled;
    public static String elapsedTime = "0s";

    public static int score;
    public static boolean paul;
    private static long lastPaulCheck = 0;

    private static final Pattern SECRET_PERCENT  = Pattern.compile("^ ?Secrets Found: ([\\d.]+)%$");
    private static final Pattern SECRET_COUNT    = Pattern.compile("^ ?Secrets Found: (\\d+)$");
    private static final Pattern COMPLETED_ROOMS = Pattern.compile("^ ?Completed Rooms: (\\d+)$");
    private static final Pattern CRYPTS          = Pattern.compile("^ ?Crypts: (\\d+)$");
    private static final Pattern DEATHS          = Pattern.compile("^ ?Team Deaths: (\\d+)$");
    private static final Pattern PUZZLE_COUNT    = Pattern.compile("^ ?Puzzles: \\((\\d+)\\)$");
    private static final Pattern CLEARED         = Pattern.compile("^ ?Cleared: (\\d+)% ?\\(\\d+\\)$");
    private static final Pattern RUN_TIME        = Pattern.compile("^ ?Time: ((?:\\d+h ?)?(?:\\d+m ?)?\\d+s)$");
    private static final Pattern PUZZLE_LINE     = Pattern.compile("^ ?(?:\\w+(?: \\w+)*|\\?\\?\\?): \\[([✖✔✦])]");

    private static final Pattern PRINCE_FALLS = Pattern.compile("^A Prince falls\\. \\+1 Bonus Score$");

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> tick(mc));
    }

    private static void tick(Minecraft mc) {
        if (mc.player == null) return;
        if (!DungeonState.isInDungeon()) return;
        var st = DataStore.settings;
        if (!(st.mapEnabled || Boolean.TRUE.equals(st.mapInfoEnabled) || st.mapScoreMessages)) return;

        parseTab(mc);
        parseSidebar(mc);
        DungeonPlayers.updateRoster(mc);
        score = calculateScore();

        ScoreMessages.update(mc, score);

        long now = System.currentTimeMillis();
        if (DataStore.settings.mapScorePaul == 0 && now - lastPaulCheck > 5 * 60_000L) {
            lastPaulCheck = now;
            MapWeb.hasBonusPaulScore(v -> Minecraft.getInstance().execute(() -> paul = v));
        }
    }

    /** Reset on world change / disconnect / new dungeon. */
    public static void reset() {
        secretsFound = 0; secretsPercent = 0; crypts = 0; completedRooms = 0;
        deaths = 0; percentCleared = 0; puzzleCount = 0; puzzlesCompleted = 0;
        mimicKilled = false; princeKilled = false;
        elapsedTime = "0s";
        score = 0;
        ScoreMessages.reset();
    }

    /** Chat hook (wired from System22). Sets prince/mimic flags from boss/secret messages. */
    public static void onChatMessage(String msg) {
        if (msg == null) return;
        String clean = ColorUtil.stripColors(msg);
        if (PRINCE_FALLS.matcher(clean).matches()) princeKilled = true;
        String lower = clean.toLowerCase();
        if (lower.contains("prince killed")) princeKilled = true;
        if (lower.contains("mimic dead") || lower.contains("mimic killed")) {
            mimicKilled = true;
        }
    }

    private static void parseTab(Minecraft mc) {
        ClientPacketListener conn = mc.getConnection();
        if (conn == null) return;
        int completedPuzzles = 0;
        for (PlayerInfo info : conn.getOnlinePlayers()) {
            Component disp = info.getTabListDisplayName();
            if (disp == null) continue;
            String line = ColorUtil.stripColors(disp.getString());

            Matcher m;
            if ((m = SECRET_PERCENT.matcher(line)).find())  { try { secretsPercent = Float.parseFloat(m.group(1)); } catch (Exception ignored) {} }
            else if ((m = SECRET_COUNT.matcher(line)).find())  { secretsFound = parseInt(m.group(1), secretsFound); }
            if ((m = COMPLETED_ROOMS.matcher(line)).find()) { completedRooms = parseInt(m.group(1), completedRooms); }
            if ((m = CRYPTS.matcher(line)).find())          { crypts = parseInt(m.group(1), crypts); }
            if ((m = DEATHS.matcher(line)).find())           { deaths = parseInt(m.group(1), deaths); }
            if ((m = PUZZLE_COUNT.matcher(line)).find())     { puzzleCount = parseInt(m.group(1), puzzleCount); }
            if ((m = CLEARED.matcher(line)).find())          { percentCleared = parseInt(m.group(1), percentCleared); }
            if ((m = RUN_TIME.matcher(line)).find())         { elapsedTime = m.group(1); }
            if ((m = PUZZLE_LINE.matcher(line)).find() && "✔".equals(m.group(1))) { completedPuzzles++; }
        }
        puzzlesCompleted = completedPuzzles;
    }

    /** "Cleared: X% (Y)" is a sidebar stat (scoreboard team prefix/suffix), not a tab-list stat. */
    private static void parseSidebar(Minecraft mc) {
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
            String line = ColorUtil.stripColors(raw);
            Matcher m = CLEARED.matcher(line);
            if (m.find()) { percentCleared = parseInt(m.group(1), percentCleared); }
        }
    }

    private static int parseInt(String s, int fallback) {
        try { return Integer.parseInt(s); } catch (Exception e) { return fallback; }
    }

    private static float secretFactor() {
        if (DungeonState.isMasterMode()) return 1.0f;
        return switch (DungeonState.floorNumber()) {
            case 0, 1 -> 0.3f;
            case 2 -> 0.4f;
            case 3 -> 0.5f;
            case 4 -> 0.6f;
            case 5 -> 0.7f;
            case 6 -> 0.85f;
            default -> 1.0f;
        };
    }

    public static boolean isBloodDone() {
        Room b = Scan.blood;
        return b != null && b.getState() == Room.State.GREEN;
    }

    public static int calculateTotalSecrets() {
        if (Scan.loadedAllRooms && !MapColors.legit()) return Scan.allSecrets;
        if (secretsFound == 0 || secretsPercent == 0f) return 0;
        return (int) Math.floor(100f / secretsPercent * secretsFound + 0.5);
    }

    public static int calculateTotalRooms() {
        if (completedRooms == 0 || percentCleared == 0) return 0;
        return (int) Math.floor(completedRooms / (percentCleared * 0.01) + 0.4);
    }

    public static int calculateMaxBonusScore() {
        boolean prince = DataStore.settings.mapLegitMode
                ? Prince.getLegitPrince() : Prince.getCheaterPrince();
        return 5 + (prince ? 1 : 0) + (DungeonState.floorNumber() >= 6 ? 2 : 0);
    }

    public static int calculatePaulScore() {
        int mode = DataStore.settings.mapScorePaul;
        boolean active = (mode == 0 && paul) || mode == 1;
        return active ? 10 : 0;
    }

    public static int calculateBonusScoreNoPaul() {
        return (mimicKilled ? 2 : 0) + (princeKilled ? 1 : 0) + Math.min(crypts, 5);
    }

    public static int calculateBonusScore() {
        return calculateBonusScoreNoPaul() + calculatePaulScore();
    }

    public static int calculateScore() {
        boolean inBoss = DungeonState.isInBoss();
        int totalRooms = calculateTotalRooms();
        int completed = completedRooms + (!isBloodDone() ? 1 : 0) + (!inBoss ? 1 : 0);
        int total = totalRooms != 0 ? totalRooms : 36;

        int exploration =
                (int) clamp((float) Math.floor(secretsPercent / secretFactor() / 100f * 40f), 0, 40)
              + (int) clamp((float) Math.floor((float) completed / total * 60f), 0, 60);
        int skillRooms = (int) clamp((float) Math.floor((float) completed / total * 80f), 0, 80);
        int puzzlePenalty = (puzzleCount - puzzlesCompleted) * 10;

        int skill = clampInt(20 + skillRooms - puzzlePenalty - Math.max(deaths * 2 - 1, 0), 20, 100);
        return exploration + skill + 100 + calculateBonusScore();
    }

    public static int calculateMinimumSecrets(boolean forceNoMaxBonus, boolean forceNeeded) {
        int bonus = (!forceNoMaxBonus && DataStore.settings.mapScoreMaxBonusMissing
                        ? calculateMaxBonusScore() : calculateBonusScoreNoPaul())
                + calculatePaulScore();
        int found = (!forceNeeded && DataStore.settings.mapScoreNeededInsteadOfMissing) ? 0 : secretsFound;
        int need = (int) Math.ceil(calculateTotalSecrets() * secretFactor()
                * (40 - bonus + Math.max(deaths * 2 - 1, 0)) / 40.0f) - found;
        return Math.max(need, 0);
    }

    private static float clamp(float v, float lo, float hi) { return Math.max(lo, Math.min(hi, v)); }
    private static int clampInt(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }
}
