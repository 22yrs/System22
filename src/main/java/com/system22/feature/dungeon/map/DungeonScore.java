package com.system22.feature.dungeon.map;

import com.system22.data.DataStore;
import com.system22.data.Settings;
import com.system22.feature.dev.P3Sim;
import com.system22.feature.dungeon.splits.DungeonSplits;
import com.system22.util.ErrorReport;
import com.system22.util.ColorUtil;
import com.system22.util.GuiUtil;
import com.system22.util.Location;
import com.system22.util.PacketClock;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
    public static final Set<String> batKillers = new HashSet<>();
    public static String elapsedTime = "0s";
    private static String timeLine = "";
    private static boolean timeSeen = false;
    private static final long TIME_SLACK_S = 10L;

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
    private static final Pattern BAT_SLAIN    = Pattern.compile("^A Bat has been slain\\.(?: \\+1 Bonus Score)?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern BAT_PARTY    = Pattern.compile("\\bbat (?:killed|dead|slain|down)!?");
    private static final Pattern PARTY_SENDER = Pattern.compile("^Party > (?:\\[[^]]+] )?(\\w+): ");
    private static final int MAX_BATS = 5;
    private static final String WATCHER_DONE = "[BOSS] The Watcher: You have proven yourself. You may pass.";
    private static final long BLOOD_DONE_DELAY_MS = 5_500L;
    private static long watcherDoneAt = 0;

    private static final int TICK_INTERVAL = 4;
    private static int tickCounter = 0;
    private static int parsedTab  = -1;
    private static int parsedSide = -1;
    private static int rosterTab  = -1;

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E715", "Dungeon Score", mc -> tick(mc)));
    }

    private static boolean scoreNeeded(Settings st) {
        return st.mapEnabled || Boolean.TRUE.equals(st.mapInfoEnabled)
                || st.mapScoreMessages || st.tracker || st.dungeonSplits;
    }

    private static void tick(Minecraft mc) {
        if (mc.player == null) return;
        if (++tickCounter < TICK_INTERVAL) return;
        tickCounter = 0;
        if (!DungeonState.isInDungeon()) return;
        var st = DataStore.settings;
        int tab = Location.tabChanges();
        if (!scoreNeeded(st)) {
            if (st.roomSecretsTimer || st.bloodRushSplits || st.roomCulling || st.stormPad || st.venomousStacks) roster(mc, tab);
            return;
        }

        int side = Location.sidebarChanges();
        if (tab != parsedTab || side != parsedSide) {
            parsedTab = tab;
            parsedSide = side;
            parseTab(mc);
            parseSidebar(mc);
        }
        roster(mc, tab);
        score = calculateScore();
        if (!timeSeen && DungeonState.hasStarted() && PacketClock.ms() - DungeonState.startedAt() > 30_000L
                && !DungeonState.onAlpha() && !P3Sim.onSimServer())
            ErrorReport.alert("E1219", "Dungeon Score", "no Time Elapsed line in the tab list 30s into the run, score, 300 Score and score messages can't work");

        ScoreMessages.update(score);
        ErrorReport.run("E747", "Dungeon Splits 300 Score", () -> DungeonSplits.onScore(score));

        long now = System.currentTimeMillis();
        if (DataStore.settings.mapScorePaul == 0 && now - lastPaulCheck > 5 * 60_000L) {
            lastPaulCheck = now;
            MapWeb.hasBonusPaulScore(v -> { if (v != null) Minecraft.getInstance().execute(() -> paul = v); });
        }
    }

    private static void roster(Minecraft mc, int tab) {
        if (tab == rosterTab) {
            DungeonPlayers.relink(mc);
            return;
        }
        rosterTab = tab;
        DungeonPlayers.updateRoster(mc);
    }

    public static void reset() {
        parsedTab = -1;
        parsedSide = -1;
        rosterTab = -1;
        secretsFound = 0; secretsPercent = 0; crypts = 0; completedRooms = 0;
        deaths = 0; percentCleared = 0; puzzleCount = 0; puzzlesCompleted = 0;
        mimicKilled = false; princeKilled = false; batKillers.clear();
        elapsedTime = "0s";
        timeLine = "";
        timeSeen = false;
        watcherDoneAt = 0;
        score = 0;
        ScoreMessages.reset();
    }

    public static String runTime() {
        if (!DungeonState.hasStarted()) return elapsedTime;
        long clock = Math.max(0L, (PacketClock.ms() - DungeonState.startedAt()) / 1000L);
        long tab = DataStore.timeToSeconds(elapsedTime);
        if (tab >= 0 && Math.abs(tab - clock) <= TIME_SLACK_S) return elapsedTime;
        ErrorReport.textMissed("E1336", "Score Messages", "tab time " + elapsedTime + " is not the run clock " + clock
                + "s, used the clock | tab line " + (timeLine.isEmpty() ? "none" : timeLine));
        return clockTime(clock);
    }

    private static String clockTime(long s) {
        if (s < 60) return s + "s";
        if (s < 3600) return String.format(Locale.US, "%02dm %02ds", s / 60, s % 60);
        return String.format(Locale.US, "%02dh %02dm %02ds", s / 3600, s / 60 % 60, s % 60);
    }

    public static void onChatMessage(String msg) {
        if (msg == null) return;
        if (watcherDoneAt == 0 && msg.indexOf("proven yourself") >= 0
                && WATCHER_DONE.equals(ColorUtil.stripColors(msg).trim())) watcherDoneAt = PacketClock.ms();
        var st = DataStore.settings;
        if (!scoreNeeded(st)) return;
        if (msg.indexOf("rince") < 0 && msg.indexOf("imic") < 0
                && msg.indexOf("at") < 0 && msg.indexOf("AT") < 0) return;
        if (!DungeonState.isInDungeon()) return;
        String clean = ColorUtil.stripColors(msg);
        String lower = clean.toLowerCase(Locale.ROOT);
        if (PRINCE_FALLS.matcher(clean).matches()) princeKilled = true;
        if (lower.contains("prince killed") || lower.contains("prince dead")) princeKilled = true;
        if (BAT_SLAIN.matcher(clean).matches()) {
            var player = Minecraft.getInstance().player;
            batKillers.add(player != null ? player.getName().getString() : "");
        } else if (BAT_PARTY.matcher(lower).find()) {
            Matcher m = PARTY_SENDER.matcher(clean);
            batKillers.add(m.find() ? m.group(1) : "");
        }
        if (lower.contains("mimic dead") || lower.contains("mimic killed")) {
            mimicKilled = true;
        }
    }

    public static void onDeathEvent(Entity entity) {
        if (mimicKilled || !(entity instanceof Zombie z) || !z.isBaby()) return;
        if (DungeonState.floorNumber() < 6 || DungeonState.isInBoss() || !DungeonState.isInDungeon()) return;
        mimicKilled = true;
    }

    public static int bats() {
        return Math.min(batKillers.size(), MAX_BATS);
    }

    private static void parseTab(Minecraft mc) {
        ClientPacketListener conn = mc.getConnection();
        if (conn == null) return;
        int completedPuzzles = 0;
        for (PlayerInfo info : conn.getOnlinePlayers()) {
            Component disp = info.getTabListDisplayName();
            if (disp == null) continue;
            String raw = disp.getString();
            if (!interesting(raw)) continue;
            String line = ColorUtil.stripColors(raw);

            Matcher m;
            if ((m = SECRET_PERCENT.matcher(line)).matches())  { try { secretsPercent = Float.parseFloat(m.group(1)); } catch (Exception e) { ErrorReport.alert("E1210", "Dungeon Score", "secrets percent not read from line=" + line); } }
            else if ((m = SECRET_COUNT.matcher(line)).matches())  { secretsFound = parseInt(m.group(1), secretsFound); }
            else if ((m = COMPLETED_ROOMS.matcher(line)).matches()) { completedRooms = parseInt(m.group(1), completedRooms); }
            else if ((m = CRYPTS.matcher(line)).matches())          { crypts = parseInt(m.group(1), crypts); }
            else if ((m = DEATHS.matcher(line)).matches())           { deaths = parseInt(m.group(1), deaths); }
            else if ((m = PUZZLE_COUNT.matcher(line)).matches())     { puzzleCount = parseInt(m.group(1), puzzleCount); }
            else if ((m = CLEARED.matcher(line)).matches())          { percentCleared = parseInt(m.group(1), percentCleared); }
            else if ((m = RUN_TIME.matcher(line)).matches())         { elapsedTime = m.group(1); timeLine = line; timeSeen = true; }
            else if ((m = PUZZLE_LINE.matcher(line)).find() && "✔".equals(m.group(1))) { completedPuzzles++; }
        }
        puzzlesCompleted = completedPuzzles;
    }

    private static boolean interesting(String raw) {
        return raw.indexOf("Secrets") >= 0
            || raw.indexOf("Completed") >= 0
            || raw.indexOf("Crypts") >= 0
            || raw.indexOf("Deaths") >= 0
            || raw.indexOf("Puzzles") >= 0
            || raw.indexOf("Cleared") >= 0
            || raw.indexOf("Time") >= 0
            || raw.indexOf('✖') >= 0
            || raw.indexOf('✔') >= 0
            || raw.indexOf('✦') >= 0;
    }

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
            if (raw.indexOf("Cleared") < 0) continue;
            String line = ColorUtil.stripColors(raw);
            Matcher m = CLEARED.matcher(line);
            if (m.find()) { percentCleared = parseInt(m.group(1), percentCleared); }
        }
    }

    private static int parseInt(String s, int fallback) {
        try { return Integer.parseInt(s); } catch (Exception e) {
            ErrorReport.alert("E1211", "Dungeon Score", "tab number not read value=" + s + " kept=" + fallback);
            return fallback;
        }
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
        if (watcherDoneAt > 0 && PacketClock.ms() - watcherDoneAt >= BLOOD_DONE_DELAY_MS) return true;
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
        return 5 + 1 + (prince ? 1 : 0) + (DungeonState.floorNumber() >= 6 ? 2 : 0);
    }

    public static int calculatePaulScore() {
        int mode = DataStore.settings.mapScorePaul;
        boolean active = (mode == 0 && paul) || mode == 1;
        return active ? 10 : 0;
    }

    public static int calculateBonusScoreNoPaul() {
        return (mimicKilled ? 2 : 0) + (princeKilled ? 1 : 0) + bats() + Math.min(crypts, 5);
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
                (int) GuiUtil.clamp((float) Math.floor(secretsPercent / secretFactor() / 100f * 40f), 0, 40)
              + (int) GuiUtil.clamp((float) Math.floor((float) completed / total * 60f), 0, 60);
        int skillRooms = (int) GuiUtil.clamp((float) Math.floor((float) completed / total * 80f), 0, 80);
        int puzzlePenalty = Math.max(0, puzzleCount - puzzlesCompleted) * 10;

        int skill = GuiUtil.clamp(20 + skillRooms - puzzlePenalty - Math.max(deaths * 2 - 1, 0), 20, 100);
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
}
