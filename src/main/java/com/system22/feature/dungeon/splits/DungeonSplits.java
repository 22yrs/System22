package com.system22.feature.dungeon.splits;

import com.system22.data.DataStore;
import com.system22.util.ChatUtil;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class DungeonSplits {

    private static final Logger LOG = LoggerFactory.getLogger("System22/Splits");

    private static final int   HUD_W  = 150;
    private static final int   LINE_H = 10;
    private static final long  TICK_MS = 50L;

    private record Split(String name, String key) {
        boolean matches(String msg) { return key != null && msg.contains(key); }
    }

    private static final String[] MAXOR_SUBS   = {"crystals", "maxorEnd"};
    private static final String[] STORM_SUBS   = {"preEnrage", "postEnrage"};
    private static final String[] DRAGONS_SUBS = {"relics", "firstTwoDragons", "dragon3", "dragon4", "p5end"};
    private static final String[] TERM_SECS    = {"S1", "S2", "S3", "S4"};

    private static String[] subsFor(String topSplitName) {
        return switch (topSplitName) {
            case "Maxor"   -> MAXOR_SUBS;
            case "Storm"   -> STORM_SUBS;
            case "Dragons" -> DRAGONS_SUBS;
            default        -> null;
        };
    }

    private static final String[] DRAGON_KILL_KEYS = {
            "Oh, this one hurts!",
            "I have more of those.",
            "My soul is disposable."
    };

    private static final java.util.Set<String> WITHER_DEATH_SOUNDS = java.util.Set.of(
            "minecraft:entity.wither.death",
            "entity.wither.death",
            "minecraft:mob.wither.death",
            "mob.wither.death"
    );

    private static final String  MORT_KEY          = "found this map when I first entered";
    private static final String  WATCHER_CLEAR_KEY = "You have proven yourself";
    private static final Pattern RUN_END_PATTERN   =
            Pattern.compile("Defeated .+ in \\d[\\dhms ]+", Pattern.MULTILINE);

    private static final Map<String, String> BLOOD_OPEN_KEY = Map.of(
            "1", "Ah, you've finally arrived",
            "2", "Ah, we meet again",
            "3", "So you made it this far... interesting",
            "4", "You've managed to scratch and claw your way here",
            "5", "I'm starting to get tired of seeing you",
            "6", "Oh.. hello?",
            "7", "Things feel a little more roomy now, eh?"
    );

    private static final Map<String, String> PORTAL_KEY = Map.of(
            "1", "I'm basically unbeatable",
            "2", "This is where the journey ends",
            "3", "I was burdened with terrible news",
            "4", "I am Thorn, the Spirit",
            "5", "I am Livid, the Master of Shadows",
            "6", "Now you wish to defy me",
            "7", "WELL! WELL! WELL!"
    );

    private static final Map<String, String> BOSS_NAME = Map.of(
            "1", "Bonzo", "2", "Scarf", "3", "Professor",
            "4", "Thorn", "5", "Livid", "6", "Sadan"
    );

    private static final String TERRACOTTAS_KEY = "ENOUGH!";
    private static final String GIANTS_KEY      = "you have earned my respect";

    private static final String STORM_KEY       = "Pathetic Maxor";
    private static final String GOLDOR_KEY      = "Who dares trespass";
    private static final String CORE_KEY        = "Core entrance is opening";
    private static final String NECRON_KEY      = "You went further than any human";
    private static final String NECRON_DONE_KEY = "All this, for nothing";

    private static List<Split> buildSplits(String floor) {
        String n = floor.substring(1);
        List<Split> s = new ArrayList<>();
        s.add(new Split("Blood Open",  BLOOD_OPEN_KEY.get(n)));
        s.add(new Split("Blood Clear", WATCHER_CLEAR_KEY));
        s.add(new Split("Portal",      PORTAL_KEY.get(n)));
        switch (n) {
            case "6" -> {
                s.add(new Split("Terracottas", TERRACOTTAS_KEY));
                s.add(new Split("Giants",      GIANTS_KEY));
                s.add(new Split("Sadan",       null));
            }
            case "7" -> {
                s.add(new Split("Maxor",     STORM_KEY));
                s.add(new Split("Storm",     GOLDOR_KEY));
                s.add(new Split("Terminals", CORE_KEY));
                s.add(new Split("Goldor",    NECRON_KEY));
                s.add(new Split("Necron",    floor.equals("M7") ? NECRON_DONE_KEY : null));
                if (floor.equals("M7")) s.add(new Split("Dragons", null));
            }
            default -> s.add(new Split(BOSS_NAME.get(n), null));
        }
        return s;
    }

    public static void seedDefaults() {
        seedFloor("1", 55000, 29000);
        seedFloor("2", 60000, 48000);
        seedFloor("3", 65000, 53000);
        seedFloor("4", 65000, 80000);
        seedFloor("5", 65000, 35000);

        for (String f : new String[]{"F6", "M6"}) {
            seed(f, "Blood Open",  25000); seed(f, "Blood Clear",  65000);
            seed(f, "Portal",       4000); seed(f, "Terracottas",  40000);
            seed(f, "Giants",      12000); seed(f, "Sadan",        13000);
        }

        for (String f : new String[]{"F7", "M7"}) {
            seed(f, "Blood Open",  25000); seed(f, "Blood Clear",  57000);
            seed(f, "Portal",       4000); seed(f, "Maxor",        26000);
            seed(f, "Storm",       48000); seed(f, "Terminals",    46500);
            seed(f, "Goldor",       9000); seed(f, "Necron",       33000);
        }
        seed("M7", "Dragons", 57000);

        for (String f : new String[]{"F1", "M1"}) seed(f, "Lag", 2511);
        for (String f : new String[]{"F2", "M2"}) seed(f, "Lag", 3044);
        for (String f : new String[]{"F3", "M3"}) seed(f, "Lag", 3267);
        for (String f : new String[]{"F4", "M4"}) seed(f, "Lag", 3867);
        for (String f : new String[]{"F5", "M5"}) seed(f, "Lag", 2867);
        for (String f : new String[]{"F6", "M6"}) seed(f, "Lag", 3533);
        seed("F7", "Lag", 5522);
        seed("M7", "Lag", 6789);

        for (String f : new String[]{"F7", "M7"}) {
            seedSub(f, "Maxor", "crystals",  16000);
            seedSub(f, "Maxor", "maxorEnd",  10000);
            seedSub(f, "Storm", "preEnrage", 30000);
            seedSub(f, "Storm", "postEnrage",18000);
        }
        seedSub("M7", "Dragons", "relics",          18000);
        seedSub("M7", "Dragons", "firstTwoDragons", 14000);
        seedSub("M7", "Dragons", "dragon3",          8500);
        seedSub("M7", "Dragons", "dragon4",          8500);
        seedSub("M7", "Dragons", "p5end",            8000);
    }

    private static void seedSub(String floor, String topSplit, String sub, long ms) {
        DataStore.subSplitAverages
                .computeIfAbsent(floor, k -> new java.util.HashMap<>())
                .computeIfAbsent(topSplit, k -> new java.util.HashMap<>())
                .computeIfAbsent(sub, k -> new double[]{ms / 1000.0, 1});
    }

    private static void seedFloor(String num, long bc, long boss) {
        String bossName = BOSS_NAME.get(num);
        for (String prefix : new String[]{"F", "M"}) {
            String f = prefix + num;
            seed(f, "Blood Open",  25000);
            seed(f, "Blood Clear", bc);
            seed(f, "Portal",       4000);
            seed(f, bossName,      boss);
        }
    }

    private static void seed(String floor, String split, long ms) {
        DataStore.splitAverages.computeIfAbsent(floor, k -> new HashMap<>())
                .computeIfAbsent(split, k -> new double[]{ms / 1000.0, 1});
    }

    private static String      currentFloor   = null;
    private static String      pendingFloor   = null;
    private static List<Split> activeSplits   = null;
    private static int         splitIdx       = -1;
    private static long        splitStartMs   = 0;
    private static long[]      completedTimes = null;
    private static long[]      completedTickMs = null;
    private static boolean     runActive      = false;

    private static volatile int globalTick    = 0;
    private static int          splitStartTick = 0;

    private static String[]    currentSubs       = null;
    private static int         subIdx            = -1;
    private static long        subStartMs        = 0;
    private static long[]      completedSubTimes = null;
    private static int         maxorCrystalCount = 0;
    private static int         dragonRelicCount  = 0;
    private static int         dragonKillCount   = 0;

    public static void register() {
        HudRenderCallback.EVENT.register((g, delta) -> {
            if (!DataStore.settings.dungeonSplits) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.options.hideGui) return;
            render(g, mc, DataStore.splitsX, DataStore.splitsY, DataStore.splitsScale, false);
        });
    }

    public static void onServerTick() {
        if (runActive) globalTick++;
    }

    public static void onChatMessage(String raw) {
        if (!DataStore.settings.dungeonSplits) return;
        String msg = raw.trim();

        if (msg.contains("The Catacombs, Floor")) {
            pendingFloor = parseFloor(msg);
            LOG.info("[DungeonSplits] Floor entrance → pendingFloor={}", pendingFloor);
            return;
        }

        if (msg.contains(MORT_KEY)) { startRun(); return; }

        if (!runActive) return;

        if (RUN_END_PATTERN.matcher(msg).find()) {
            LOG.info("[DungeonSplits] Run end: {}", msg.trim());
            if (splitIdx >= 0 && splitIdx < activeSplits.size()) {
                endCurrentSubSplitIfOpen(activeSplits.get(splitIdx).name());
            }
            endSplit(); endRun(); return;
        }

        if (splitIdx < activeSplits.size()) {
            Split cur = activeSplits.get(splitIdx);

            handleSubSplitChat(cur.name(), msg);

            if (cur.matches(msg)) {
                long elapsed = System.currentTimeMillis() - splitStartMs;
                LOG.info("[DungeonSplits] Split: {} in {}ms", cur.name(), elapsed);
                endCurrentSubSplitIfOpen(cur.name());
                endSplit();
                announceSplit(cur.name(), splitIdx);
                splitIdx++;
                splitStartMs   = System.currentTimeMillis();
                splitStartTick = globalTick;
                beginSubSplits(splitIdx < activeSplits.size() ? activeSplits.get(splitIdx).name() : null);
            }
        }
    }

    private static void announceSplit(String name, int idx) {
        if (!DataStore.settings.splitsAnnounceChat) return;
        if (completedTimes == null || idx < 0 || idx >= completedTimes.length) return;
        long realMs = completedTimes[idx];
        long tickMs = completedTickMs != null ? completedTickMs[idx] : 0;
        StringBuilder sb = new StringBuilder(chatColorFor(name) + name + " §a" + fmtTime(realMs));
        if (DataStore.settings.splitsShowSecond) {
            sb.append(" §7").append(secondStr(realMs, tickMs, false));
        }
        ChatUtil.msg(sb.toString());
    }

    public static void onSound(String soundId) {
        if (!runActive || activeSplits == null || splitIdx < 0 || splitIdx >= activeSplits.size()) return;
        if (!"Dragons".equals(activeSplits.get(splitIdx).name())) return;
        if (!WITHER_DEATH_SOUNDS.contains(soundId)) return;
        if (dragonRelicCount >= 5) return;
        dragonRelicCount++;
        if (dragonRelicCount == 5 && "relics".equals(currentSubName())) {
            advanceSubSplit("Dragons");
        }
    }

    private static String currentSubName() {
        if (currentSubs == null || subIdx < 0 || subIdx >= currentSubs.length) return null;
        return currentSubs[subIdx];
    }

    private static void beginSubSplits(String topSplitName) {
        currentSubs       = null;
        completedSubTimes = null;
        subIdx            = -1;
        subStartMs        = 0;
        maxorCrystalCount = 0;
        dragonRelicCount  = 0;
        dragonKillCount   = 0;
        if (topSplitName == null) return;
        if (currentFloor == null || (!currentFloor.equals("F7") && !currentFloor.equals("M7"))) return;
        if (topSplitName.equals("Dragons") && !currentFloor.equals("M7")) return;

        String[] subs = subsFor(topSplitName);
        if (subs == null) return;
        currentSubs       = subs;
        completedSubTimes = new long[subs.length];
        java.util.Arrays.fill(completedSubTimes, -1);
        subIdx            = 0;
        subStartMs        = System.currentTimeMillis();
    }

    private static void handleSubSplitChat(String topSplitName, String msg) {
        if (currentSubs == null || subIdx < 0 || subIdx >= currentSubs.length) return;

        switch (topSplitName) {
            case "Maxor" -> {
                if (msg.contains("The Energy Laser is charging up!")) {
                    maxorCrystalCount++;
                    if (maxorCrystalCount == 2 && "crystals".equals(currentSubName())) {
                        advanceSubSplit("Maxor");
                    }
                }
            }
            case "Storm" -> {
                if (msg.contains("⚠ Storm is enraged! ⚠")) {
                    if ("preEnrage".equals(currentSubName())) {
                        advanceSubSplit("Storm");
                    } else if ("postEnrage".equals(currentSubName())) {
                        subStartMs = System.currentTimeMillis();
                    }
                }
            }
            case "Dragons" -> {
                for (String key : DRAGON_KILL_KEYS) {
                    if (msg.contains(key)) {
                        dragonKillCount++;
                        if (dragonKillCount > 5) return;
                        if (dragonKillCount == 2 && "firstTwoDragons".equals(currentSubName())) {
                            advanceSubSplit("Dragons");
                        } else if (dragonKillCount == 3 && "dragon3".equals(currentSubName())) {
                            advanceSubSplit("Dragons");
                        } else if (dragonKillCount == 4 && "dragon4".equals(currentSubName())) {
                            advanceSubSplit("Dragons");
                        }
                        return;
                    }
                }
            }
            default -> {  }
        }
    }

    private static void advanceSubSplit(String topSplitName) {
        if (currentSubs == null || subIdx < 0 || subIdx >= currentSubs.length) return;
        long now      = System.currentTimeMillis();
        long elapsed  = now - subStartMs;
        String name   = currentSubs[subIdx];
        completedSubTimes[subIdx] = elapsed;
        DataStore.addSubSplitAverage(currentFloor, topSplitName, name, elapsed);
        DataStore.saveSubSplits();
        LOG.info("[DungeonSplits] Sub-split: {}/{} in {}ms", topSplitName, name, elapsed);
        subIdx++;
        subStartMs   = now;
    }

    private static void endCurrentSubSplitIfOpen(String topSplitName) {
        if (currentSubs == null || subIdx < 0 || subIdx >= currentSubs.length) return;
        long elapsed = System.currentTimeMillis() - subStartMs;
        String name  = currentSubs[subIdx];
        completedSubTimes[subIdx] = elapsed;
        DataStore.addSubSplitAverage(currentFloor, topSplitName, name, elapsed);
        DataStore.saveSubSplits();
        LOG.info("[DungeonSplits] Sub-split (final): {}/{} in {}ms", topSplitName, name, elapsed);
        subIdx = currentSubs.length;
    }

    private static void startRun() {
        if (pendingFloor != null) {
            currentFloor = pendingFloor;
            pendingFloor = null;
        } else {
            String sidebar = detectFloorFromSidebar();
            currentFloor = sidebar != null ? sidebar : "F1";
        }
        activeSplits    = buildSplits(currentFloor);
        completedTimes  = new long[activeSplits.size()];
        completedTickMs = new long[activeSplits.size()];
        Arrays.fill(completedTimes, -1);
        Arrays.fill(completedTickMs, -1);
        splitIdx       = 0;
        splitStartMs   = System.currentTimeMillis();
        globalTick     = 0;
        splitStartTick = 0;
        runActive      = true;
        beginSubSplits(activeSplits.get(0).name());
        LOG.info("[DungeonSplits] Run started: floor={} splits={}", currentFloor, activeSplits.size());
    }

    private static void endSplit() {
        if (splitIdx >= 0 && splitIdx < completedTimes.length) {
            completedTimes[splitIdx]  = System.currentTimeMillis() - splitStartMs;
            completedTickMs[splitIdx] = (long) Math.max(0, globalTick - splitStartTick) * TICK_MS;
        }
    }

    private static void endRun() {
        if (currentFloor != null && activeSplits != null) {
            long lagMs = 0;
            for (int i = 0; i < activeSplits.size(); i++) {
                if (completedTimes[i] > 0)
                    DataStore.addSplitAverage(currentFloor, activeSplits.get(i).name(), completedTimes[i]);
                long real = completedTimes[i]  > 0 ? completedTimes[i]  : 0;
                long tick = completedTickMs[i] > 0 ? completedTickMs[i] : 0;
                if (real > 0) lagMs += Math.max(0, real - tick);
                if (real > 0 || tick > 0)
                    DataStore.updateSplitPB(currentFloor, activeSplits.get(i).name(), real, tick);
            }
            if (lagMs > 0) DataStore.addSplitAverage(currentFloor, "Lag", lagMs);
            LOG.info("[DungeonSplits] Lag computed: {}ms floor={}", lagMs, currentFloor);

            long beReal = 0, beTick = 0;
            boolean beComplete = activeSplits.size() >= 3;
            for (int i = 0; i < 3 && i < activeSplits.size(); i++) {
                if (completedTimes[i] <= 0) { beComplete = false; break; }
                beReal += completedTimes[i];
                beTick += completedTickMs[i] > 0 ? completedTickMs[i] : 0;
            }
            if (beComplete && beReal > 0) {
                DataStore.addSplitAverage(currentFloor, "Boss Entry", beReal);
                DataStore.updateSplitPB(currentFloor, "Boss Entry", beReal, beTick);
            }
            DataStore.saveSplits();
            DataStore.saveSplitPBs();
            DataStore.lastRunFloor = currentFloor;
            DataStore.saveData();
        }
        LOG.info("[DungeonSplits] Run saved: floor={}", currentFloor);
        runActive = false;
    }

    private static final Pattern SIDEBAR_FLOOR = Pattern.compile("The Catacombs \\(([FM])(\\d)\\)");

    private static String detectFloorFromSidebar() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return null;
        Scoreboard sb = mc.level.getScoreboard();
        Objective sidebar = sb.getDisplayObjective(DisplaySlot.SIDEBAR);
        if (sidebar == null) return null;
        for (PlayerScoreEntry entry : sb.listPlayerScores(sidebar)) {
            String owner = entry.owner();
            PlayerTeam team = sb.getPlayersTeam(owner);
            String line = team != null
                    ? team.getPlayerPrefix().getString() + team.getPlayerSuffix().getString()
                    : owner;
            Matcher m = SIDEBAR_FLOOR.matcher(line);
            if (m.find()) return m.group(1) + m.group(2);
        }
        return null;
    }

    private static String parseFloor(String msg) {
        boolean master = msg.contains("Master Mode") || msg.contains("MM ");
        String prefix = master ? "M" : "F";
        if (msg.contains("Floor VII")) return prefix + "7";
        if (msg.contains("Floor VI"))  return prefix + "6";
        if (msg.contains("Floor V"))   return prefix + "5";
        if (msg.contains("Floor IV"))  return prefix + "4";
        if (msg.contains("Floor III")) return prefix + "3";
        if (msg.contains("Floor II"))  return prefix + "2";
        if (msg.contains("Floor I"))   return prefix + "1";
        return null;
    }

    public static void renderForEdit(GuiGraphics g, Minecraft mc) {
        render(g, mc, DataStore.splitsX, DataStore.splitsY, DataStore.splitsScale, true);
    }

    public static int previewWidth()  { return HUD_W; }
    public static int previewHeight() {
        int rows = 14;
        if (DataStore.settings.splitsShowTotal) rows++;
        if (DataStore.settings.splitsShowEst)   rows++;
        return rows * LINE_H;
    }

    private static int rowState(boolean completed, boolean ongoing) {
        return completed ? 0 : ongoing ? 1 : 2;
    }

    private static void render(GuiGraphics g, Minecraft mc, float x, float y, float scale, boolean edit) {
        String idleFloor = null;
        if (!edit && !(runActive && activeSplits != null)) {
            idleFloor = detectFloorFromSidebar();
            if (idleFloor == null) return;
        }

        float sc = Math.max(0.5f, Math.min(20.0f, scale));
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(sc, sc);

        int[] row = {0};
        if (edit) {
            renderSample(g, mc, row);
        } else if (runActive && activeSplits != null) {
            renderLive(g, mc, row);
        } else {
            renderIdle(g, mc, row, idleFloor);
        }

        pose.popMatrix();
    }

    private static void renderLive(GuiGraphics g, Minecraft mc, int[] row) {
        var s = DataStore.settings;
        long totalReal = 0, totalTick = 0;

        for (int i = 0; i < activeSplits.size(); i++) {
            String name = activeSplits.get(i).name();
            boolean completed = completedTimes[i] >= 0;
            boolean ongoing   = i == splitIdx && !completed;

            long realMs, tickMs;
            if (completed) {
                realMs = completedTimes[i];
                tickMs = completedTickMs[i] > 0 ? completedTickMs[i] : 0;
            } else if (ongoing) {
                realMs = System.currentTimeMillis() - splitStartMs;
                tickMs = (long) Math.max(0, globalTick - splitStartTick) * TICK_MS;
            } else {
                realMs = 0; tickMs = 0;
            }
            totalReal += realMs;
            totalTick += tickMs;

            int state = rowState(completed, ongoing);
            if (!(s.splitsOnlyActive && state == 2)) {
                boolean pb = completed && beatsPb(currentFloor, name, realMs);
                drawRow(g, mc, row, name, false, realMs, tickMs, state, pb, false);
            }

            if (i == 2) renderBossEntryLive(g, mc, row);

            if ("Terminals".equals(name)) renderTerminalSubsLive(g, mc, row, state);
        }

        if (s.splitsShowTotal)
            drawRow(g, mc, row, "Total", false, totalReal, totalTick, 0, false, true);
        if (s.splitsShowEst) {
            long estReal = estimateTotal();
            long lag     = DataStore.getSplitAverage(currentFloor, "Lag");
            long estTick = (estReal > 0 && lag > 0) ? Math.max(0, estReal - lag) : estReal;
            drawRow(g, mc, row, "Est Run", false, Math.max(0, estReal), estTick, 0, false, true);
        }
    }

    private static void renderBossEntryLive(GuiGraphics g, Minecraft mc, int[] row) {
        long beReal = 0, beTick = 0;
        for (int i = 0; i < 3 && i < activeSplits.size(); i++) {
            if (completedTimes[i] >= 0) {
                beReal += completedTimes[i];
                beTick += completedTickMs[i] > 0 ? completedTickMs[i] : 0;
            } else if (i == splitIdx) {
                beReal += System.currentTimeMillis() - splitStartMs;
                beTick += (long) Math.max(0, globalTick - splitStartTick) * TICK_MS;
            }
        }
        boolean done = completedTimes.length > 2 && completedTimes[2] >= 0;
        boolean pb = done && beatsPb(currentFloor, "Boss Entry", beReal);
        drawRow(g, mc, row, "Boss Entry", false, beReal, beTick, done ? 0 : 1, pb, false);
    }

    private static void renderTerminalSubsLive(GuiGraphics g, Minecraft mc, int[] row, int termState) {
        var s = DataStore.settings;
        int cur = TerminalSplits.getCurrentSection();
        for (int i = 0; i < 4; i++) {
            boolean started = TerminalSplits.isSectionStarted(i);
            boolean done    = TerminalSplits.isSectionDone(i);
            boolean ongoing = started && !done && cur == i;

            if (s.splitsTerminalMode == 0 && !started) continue;
            if (s.splitsOnlyActive && !started) continue;

            long realMs = started ? Math.max(0, TerminalSplits.getSectionElapsedMs(i)) : 0;
            long tickMs = started ? Math.max(0, TerminalSplits.getSectionTickMs(i))    : 0;
            int state = rowState(done, ongoing);
            drawRow(g, mc, row, TERM_SECS[i], true, realMs, tickMs, state, false, false);
        }
    }

    private static void renderIdle(GuiGraphics g, Minecraft mc, int[] row, String floor) {
        var s = DataStore.settings;
        if (floor == null) return;

        List<Split> splits = buildSplits(floor);
        long totalReal = 0, totalTick = 0;

        for (int idx = 0; idx < splits.size(); idx++) {
            String name = splits.get(idx).name();
            long[] pb = DataStore.getSplitPB(floor, name);
            long realMs = pb != null ? pb[0] : 0;
            long tickMs = pb != null ? pb[1] : 0;
            totalReal += realMs;
            totalTick += tickMs;
            if (!(s.splitsOnlyActive && realMs <= 0))
                drawRow(g, mc, row, name, false, realMs, tickMs, 0, false, false);

            if (idx == 2) {
                long[] bePb = DataStore.getSplitPB(floor, "Boss Entry");
                long beReal = bePb != null ? bePb[0] : 0;
                long beTick = bePb != null ? bePb[1] : 0;
                if (!(s.splitsOnlyActive && beReal <= 0))
                    drawRow(g, mc, row, "Boss Entry", false, beReal, beTick, 0, false, false);
            }

            if ("Terminals".equals(name)) {
                for (int i = 0; i < 4; i++) {
                    long secReal = DataStore.getTerminalAverageRealMs(floor, TERM_SECS[i]);
                    if (secReal <= 0) { if (s.splitsTerminalMode == 0 || s.splitsOnlyActive) continue; secReal = 0; }
                    long secLag  = DataStore.getTerminalAverageLagMs(floor, TERM_SECS[i]);
                    long secTick = Math.max(0, secReal - secLag);
                    drawRow(g, mc, row, TERM_SECS[i], true, Math.max(0, secReal), secTick, 0, false, false);
                }
            }
        }

        if (s.splitsShowTotal)
            drawRow(g, mc, row, "Total", false, totalReal, totalTick, 0, false, true);
        if (s.splitsShowEst)
            drawRow(g, mc, row, "Est Run", false, totalReal, totalTick, 0, false, true);
    }

    private static void renderSample(GuiGraphics g, Minecraft mc, int[] row) {
        var s = DataStore.settings;
        drawRow(g, mc, row, "Blood Open",  false, 24810,  24000, 0, false, false);
        drawRow(g, mc, row, "Blood Clear", false, 57300,  56100, 0, false, false);
        drawRow(g, mc, row, "Portal",      false,  3940,   3900, 0, false, false);
        drawRow(g, mc, row, "Boss Entry",  false, 86050,  84000, 0, false, false);
        drawRow(g, mc, row, "Maxor",       false, 26100,  25400, 0, false, false);
        drawRow(g, mc, row, "Storm",       false, 48550,  47100, 0, false, false);
        drawRow(g, mc, row, "Terminals",   false, 32500,  31300, 1, false, false);
        drawRow(g, mc, row, "S1", true, 12500, 11900, 0, false, false);
        drawRow(g, mc, row, "S2", true,  9800,  9400, 0, true,  false);
        drawRow(g, mc, row, "S3", true, 10200, 10000, 1, false, false);
        drawRow(g, mc, row, "S4", true,     0,     0, 2, false, false);
        drawRow(g, mc, row, "Goldor",      false,     0,     0, 2, false, false);
        drawRow(g, mc, row, "Necron",      false,     0,     0, 2, false, false);
        if (s.splitsShowTotal) drawRow(g, mc, row, "Total",  false, 215400, 209200, 0, false, true);
        if (s.splitsShowEst)   drawRow(g, mc, row, "Est Run", false, 323600, 312100, 0, false, true);
    }

    private static void drawRow(GuiGraphics g, Minecraft mc, int[] row, String name, boolean sub,
                                long realMs, long tickMs, int state, boolean pb, boolean labelRow) {
        var s = DataStore.settings;
        int y = row[0] * LINE_H;
        row[0]++;

        boolean inactive = state == 2;
        int nameColor = labelRow ? s.splitsLabelColor
                : (sub ? 0xFF999999 : splitNameColor(name));
        g.drawString(mc.font, name, 0, y, nameColor, true);

        String realStr = inactive ? "0.00" : fmtTime(realMs);
        int realColor  = pb ? s.splitsPbColor
                : state == 0 ? s.splitsRealCompleted
                : state == 1 ? s.splitsRealOngoing
                : s.splitsRealInactive;

        if (s.splitsShowSecond) {
            String secStr = inactive ? "0.00" : secondStr(realMs, tickMs, true);
            int secColor  = state == 0 ? s.splitsTickCompleted
                    : state == 1 ? s.splitsTickOngoing
                    : s.splitsTickInactive;
            int secX = HUD_W - mc.font.width(secStr);
            g.drawString(mc.font, secStr, secX, y, secColor, true);
            int realRight = secX - 6;
            g.drawString(mc.font, realStr, realRight - mc.font.width(realStr), y, realColor, true);
        } else {
            g.drawString(mc.font, realStr, HUD_W - mc.font.width(realStr), y, realColor, true);
        }
    }

    /** Second column string: tick time or signed difference, depending on settings. */
    private static String secondStr(long realMs, long tickMs, boolean live) {
        if (DataStore.settings.splitsTickType == 1) {
            return fmtDiff(realMs - tickMs);
        }
        return fmtTime(tickMs);
    }

    /** Vanilla §-code per split name (for chat announce), matching the HUD/splits.json colors. */
    private static String chatColorFor(String name) {
        return switch (name) {
            case "Blood Open", "Dragons"    -> "§4";
            case "Blood Clear", "Necron"    -> "§c";
            case "Boss Entry"               -> "§9";
            case "Portal"                   -> "§d";
            case "Terracottas", "Terminals" -> "§e";
            case "Giants", "Goldor"         -> "§6";
            case "Maxor"                    -> "§5";
            default                         -> "§3";
        };
    }

    /** Per-split name color, matching Blade's splits.json colors (same mapping as /splitspb). */
    private static int splitNameColor(String name) {
        return switch (name) {
            case "Blood Open", "Dragons"    -> 0xFFAA0000;
            case "Blood Clear", "Necron"    -> 0xFFFF5555;
            case "Boss Entry"               -> 0xFF5555FF;
            case "Portal"                   -> 0xFFFF55FF;
            case "Terracottas", "Terminals" -> 0xFFFFFF55;
            case "Giants", "Goldor"         -> 0xFFFFAA00;
            case "Maxor"                    -> 0xFFAA00AA;
            default                         -> 0xFF00AAAA;
        };
    }

    private static boolean beatsPb(String floor, String name, long realMs) {
        if (realMs <= 0) return false;
        long[] pb = DataStore.getSplitPB(floor, name);
        return pb != null && pb[0] > 0 && realMs <= pb[0];
    }

    private static String fmtTime(long ms) {
        double sec = ms / 1000.0;
        if (sec < 60) return String.format("%.2f", sec);
        long min = (long) (sec / 60);
        return min + ":" + String.format("%05.2f", sec - min * 60);
    }

    private static String fmtDiff(long ms) {
        return String.format("%+.2f", ms / 1000.0);
    }

    private static long estimateTotal() {
        if (activeSplits == null || currentFloor == null) return -1;
        long total = 0;
        for (int i = 0; i < activeSplits.size(); i++) {
            String name = activeSplits.get(i).name();
            long t;
            if (completedTimes[i] >= 0) {
                t = completedTimes[i];
            } else if (i == splitIdx) {
                t = estimateActiveSplit(name);
            } else {
                t = estimateFutureSplit(name);
            }
            if (t > 0) total += t;
        }
        return total;
    }

    private static long estimateActiveSplit(String name) {
        long topLevelElapsed = System.currentTimeMillis() - splitStartMs;
        long topLevelAvg     = DataStore.getSplitAverage(currentFloor, name);

        if ("Terminals".equals(name)) {
            long est = estimateTerminalsActive();
            if (est < 0) return Math.max(topLevelElapsed, topLevelAvg);
            return Math.max(topLevelElapsed, est);
        }

        if (currentSubs == null) {
            return Math.max(topLevelElapsed, topLevelAvg);
        }

        long sum = 0;
        boolean haveAny = false;
        for (int i = 0; i < subIdx && i < completedSubTimes.length; i++) {
            if (completedSubTimes[i] > 0) { sum += completedSubTimes[i]; haveAny = true; }
        }
        if (subIdx >= 0 && subIdx < currentSubs.length) {
            long subElapsed = System.currentTimeMillis() - subStartMs;
            long subAvg     = DataStore.getSubSplitAverage(currentFloor, name, currentSubs[subIdx]);
            sum += subAvg > 0 ? Math.max(subElapsed, subAvg) : subElapsed;
            haveAny = true;
            for (int i = subIdx + 1; i < currentSubs.length; i++) {
                long avg = DataStore.getSubSplitAverage(currentFloor, name, currentSubs[i]);
                if (avg > 0) sum += avg;
            }
        }
        if (!haveAny) return Math.max(topLevelElapsed, topLevelAvg);
        return Math.max(topLevelElapsed, sum);
    }

    private static long estimateFutureSplit(String name) {
        if ("Terminals".equals(name)) {
            long sum = 0;
            boolean all = true;
            for (String sec : TERM_SECS) {
                long avg = DataStore.getTerminalAverageRealMs(currentFloor, sec);
                if (avg <= 0) { all = false; break; }
                sum += avg;
            }
            return all ? sum : DataStore.getSplitAverage(currentFloor, name);
        }
        String[] subs = subsFor(name);
        if (subs == null) return DataStore.getSplitAverage(currentFloor, name);
        long sum = 0;
        boolean all = true;
        for (String sub : subs) {
            long avg = DataStore.getSubSplitAverage(currentFloor, name, sub);
            if (avg <= 0) { all = false; break; }
            sum += avg;
        }
        return all ? sum : DataStore.getSplitAverage(currentFloor, name);
    }

    private static long estimateTerminalsActive() {
        int cur = TerminalSplits.getCurrentSection();
        long sum = 0;
        boolean haveAny = false;
        for (int i = 0; i < 4; i++) {
            long done = TerminalSplits.getCompletedSectionMs(i);
            if (done > 0) { sum += done; haveAny = true; continue; }
            if (i == cur) {
                long elapsed = TerminalSplits.getSectionElapsedMs(i);
                long avg     = DataStore.getTerminalAverageRealMs(currentFloor, "S" + (i + 1));
                if (elapsed < 0) elapsed = 0;
                sum += avg > 0 ? Math.max(elapsed, avg) : elapsed;
                haveAny = true;
            } else if (i > cur) {
                long avg = DataStore.getTerminalAverageRealMs(currentFloor, "S" + (i + 1));
                if (avg > 0) sum += avg;
            }
        }
        return haveAny ? sum : -1;
    }

    public static void onDisconnect() { onWorldLoad(); }

    public static void onWorldLoad() {
        if (runActive) endRun();
        runActive    = false;
        currentFloor = null;
        activeSplits = null;
        splitIdx     = -1;
        globalTick   = 0;
        splitStartTick = 0;
        currentSubs       = null;
        completedSubTimes = null;
        subIdx            = -1;
        maxorCrystalCount = 0;
        dragonRelicCount  = 0;
        dragonKillCount   = 0;
    }
}
