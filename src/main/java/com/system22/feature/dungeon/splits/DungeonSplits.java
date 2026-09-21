package com.system22.feature.dungeon.splits;

import com.system22.data.DataStore;
import com.system22.feature.dungeon.map.DungeonState;
import com.system22.feature.dungeon.tracker.TrackerSplits;
import com.system22.util.ChatUtil;
import com.system22.util.GuiUtil;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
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
    private static final int      SUB_NAME_COLOR = 0xFF00AA00;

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

    private static final Set<Identifier> WITHER_DEATH_SOUNDS = Set.of(
            Identifier.fromNamespaceAndPath("minecraft", "entity.wither.death"),
            Identifier.fromNamespaceAndPath("minecraft", "mob.wither.death")
    );

    public static boolean isWitherDeath(Identifier id) {
        return WITHER_DEATH_SOUNDS.contains(id);
    }

    private static final String  WATCHER_CLEAR_KEY = "You have proven yourself";
    private static final Pattern RUN_END_PATTERN   =
            Pattern.compile("Defeated .+ in (\\d[\\dhms ]+)", Pattern.MULTILINE);

    private static final Map<String, String> BLOOD_OPEN_KEY = Map.of(
            "1", "Ah, you've finally arrived",
            "2", "Ah, we meet again",
            "3", "So you made it this far... interesting",
            "4", "You've managed to scratch and claw your way here",
            "5", "I'm starting to get tired of seeing you",
            "6", "Oh.. hello?",
            "7", "Things feel a little more roomy now, eh?"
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

    public static List<String> splitNames(String floor) {
        List<String> out = new ArrayList<>();
        for (Split sp : buildSplits(floor)) out.add(sp.name());
        return out;
    }

    private static List<Split> buildSplits(String floor) {
        String n = floor.substring(1);
        List<Split> s = new ArrayList<>();
        s.add(new Split("Blood Open",  BLOOD_OPEN_KEY.get(n)));
        s.add(new Split("Blood Clear", WATCHER_CLEAR_KEY));
        s.add(new Split("Portal",      DungeonState.BOSS_ENTRY_SNIPPET.get(n)));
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
                .computeIfAbsent(floor, k -> new HashMap<>())
                .computeIfAbsent(topSplit, k -> new HashMap<>())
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
    private static volatile boolean runActive = false;
    private static boolean     runFinished    = false;

    private static final AtomicInteger globalTicks =
            new AtomicInteger();
    private static int          splitStartTick = 0;

    private static String[] currentSubs       = null;
    private static int      subIdx            = -1;
    private static long     subStartMs        = 0;
    private static long[]   completedSubTimes = null;
    private static int         maxorCrystalCount = 0;
    private static int         dragonRelicCount  = 0;
    private static int         dragonKillCount   = 0;

    private static final long   TOTAL_ANNOUNCE_DELAY_MS = 1000;
    private static long         pendingTotalAt   = 0;
    private static String       pendingTotalLine = null;
    private static String       pendingLagLine   = null;

    public static void register() {
        HudElementRegistry.attachElementBefore(VanillaHudElements.SLEEP, Identifier.fromNamespaceAndPath("system22", "dungeon_splits"), (g, delta) -> {
            if (!DataStore.settings.dungeonSplits) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.options.hideGui) return;
            render(g, mc, DataStore.dungeonSplitsHud.x, DataStore.dungeonSplitsHud.y, DataStore.dungeonSplitsHud.scale, false);
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (pendingTotalAt == 0 || System.currentTimeMillis() < pendingTotalAt) return;
            pendingTotalAt = 0;
            if (pendingTotalLine != null) ChatUtil.msg(pendingTotalLine);
            if (pendingLagLine   != null) ChatUtil.msg(pendingLagLine);
            pendingTotalLine = null;
            pendingLagLine   = null;
        });
    }

    public static void onServerTick() {
        if (runActive) globalTicks.incrementAndGet();
    }

    public static void onChatMessage(String raw) {
        if (!DataStore.settings.dungeonSplits) return;
        String msg = raw.trim();

        if (msg.contains("The Catacombs, Floor")) {
            pendingFloor = DungeonState.parseFloorKey(msg);
            LOG.info("[DungeonSplits] Floor entrance → pendingFloor={}", pendingFloor);
            return;
        }

        if (msg.contains(DungeonState.MORT_KEY)) {
            if (runActive) LOG.info("[DungeonSplits] Ignored a second Mort line mid-run");
            else startRun();
            return;
        }

        if (!runActive) return;

        Matcher rem = RUN_END_PATTERN.matcher(msg);
        if (rem.find()) {
            LOG.info("[DungeonSplits] Run end: {}", msg.trim());
            if (splitIdx >= 0 && splitIdx < activeSplits.size()) {
                endCurrentSubSplitIfOpen(activeSplits.get(splitIdx).name());
            }
            endSplit();
            endRun(DataStore.timeToSeconds(rem.group(1).trim()));
            return;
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
                splitStartTick = globalTicks.get();
                beginSubSplits(splitIdx < activeSplits.size() ? activeSplits.get(splitIdx).name() : null);
            }
        }
    }

    private static void announceSplit(String name, int idx) {
        boolean announce = DataStore.settings.splitsAnnounceChat;
        boolean pbOnly   = DataStore.settings.splitsAnnouncePb;
        if (!announce && !pbOnly) return;
        if (completedTimes == null || idx < 0 || idx >= completedTimes.length) return;
        long realMs = completedTimes[idx];
        long tickMs = completedTickMs != null ? completedTickMs[idx] : 0;

        long[] pb     = currentFloor != null ? DataStore.getSplitPB(currentFloor, name) : null;
        long   pbMs   = pb != null ? pb[0] : 0;
        long   pbTick = pb != null ? pb[1] : 0;
        boolean isPb = realMs > 0 && pbMs > 0 && realMs < pbMs;

        if (!announce && !(pbOnly && isPb)) return;

        long tickCand = (realMs > 0 && tickMs > realMs + 1000) ? 0 : tickMs;
        boolean isPbTick = tickCand > 0 && pbTick > 0 && tickCand < pbTick;

        StringBuilder sb = new StringBuilder(chatColorFor(name) + name + (isPb ? " §d" : " §a") + TrackerSplits.fmtTime(realMs));
        if (DataStore.settings.splitsShowSecond) {
            boolean secPb = isPbTick && DataStore.settings.splitsTickType == 0;
            sb.append(secPb ? " §d" : " §7").append(TrackerSplits.secondStr(realMs, tickMs));
        }
        if (pbOnly && isPb) sb.append(" §d§lPB!");

        long bestReal = (pbMs   <= 0 || (realMs   > 0 && realMs   < pbMs))   ? realMs   : pbMs;
        long bestTick = (pbTick <= 0 || (tickCand > 0 && tickCand < pbTick)) ? tickCand : pbTick;

        StringBuilder h = new StringBuilder();
        if (bestReal > 0) {
            h.append("§bPersonal Best §a").append(TrackerSplits.fmtTime(bestReal));
            if (bestTick > 0) h.append(" §7").append(TrackerSplits.fmtTime(bestTick));
        } else {
            h.append("§7No PB yet");
        }
        if (isPb) {
            h.append("\n§7Previous §c").append(TrackerSplits.fmtTime(pbMs));
            if (pbTick > 0) h.append(" §8").append(TrackerSplits.fmtTime(pbTick));
            h.append(" §8(").append(TrackerSplits.fmtDiff(realMs - pbMs)).append(")");
        }
        ChatUtil.msgHover(sb.toString(), h.toString());
    }

    public static void onWitherDeath() {
        if (!runActive || activeSplits == null || splitIdx < 0 || splitIdx >= activeSplits.size()) return;
        if (!"Dragons".equals(activeSplits.get(splitIdx).name())) return;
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
        Arrays.fill(completedSubTimes, -1);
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
            default -> { }
        }
    }

    private static void advanceSubSplit(String topSplitName) {
        if (currentSubs == null || subIdx < 0 || subIdx >= currentSubs.length) return;
        long now      = System.currentTimeMillis();
        long elapsed  = now - subStartMs;
        String name   = currentSubs[subIdx];
        completedSubTimes[subIdx] = elapsed;
        DataStore.addSubSplitAverage(currentFloor, topSplitName, name, elapsed);
        subSplitsDirty = true;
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
        subSplitsDirty = true;
        LOG.info("[DungeonSplits] Sub-split (final): {}/{} in {}ms", topSplitName, name, elapsed);
        subIdx = currentSubs.length;
    }

    private static void startRun() {
        if (pendingFloor != null) {
            currentFloor = pendingFloor;
            pendingFloor = null;
        } else {
            String sidebar = DungeonState.sidebarFloorKey();
            currentFloor = sidebar != null ? sidebar : "F1";
        }
        activeSplits    = buildSplits(currentFloor);
        completedTimes  = new long[activeSplits.size()];
        completedTickMs = new long[activeSplits.size()];
        Arrays.fill(completedTimes, -1);
        Arrays.fill(completedTickMs, -1);
        splitIdx       = 0;
        splitStartMs   = System.currentTimeMillis();
        globalTicks.set(0);
        splitStartTick = 0;
        runActive      = true;
        runFinished    = false;
        pendingTotalAt = 0;
        beginSubSplits(activeSplits.get(0).name());
        LOG.info("[DungeonSplits] Run started: floor={} splits={}", currentFloor, activeSplits.size());
    }

    private static void endSplit() {
        if (splitIdx >= 0 && splitIdx < completedTimes.length) {
            completedTimes[splitIdx]  = System.currentTimeMillis() - splitStartMs;
            completedTickMs[splitIdx] = (long) Math.max(0, globalTicks.get() - splitStartTick) * TICK_MS;
        }
    }

    private static void queueTotalAnnounce(long totalReal, long totalTick) {
        if (!DataStore.settings.splitsAnnounceTotal || totalReal <= 0) return;
        pendingTotalLine = "§bRun Time §a" + TrackerSplits.fmtTime(totalReal) + " §7" + TrackerSplits.fmtTime(totalTick);
        pendingLagLine   = "§bLag §c"   + TrackerSplits.fmtTime(Math.max(0, totalReal - totalTick));
        pendingTotalAt   = System.currentTimeMillis() + TOTAL_ANNOUNCE_DELAY_MS;
    }

    private static final long RUN_SHORTFALL_MS = 60_000L;
    private static final long RUN_OVERRUN_MS   = 5_000L;

    private static boolean runIsSane(long totalReal, long hypixelSecs) {
        for (int i = 0; i < completedTimes.length; i++) {
            if (completedTimes[i] <= 0) {
                LOG.warn("[DungeonSplits] Discarding run: split '{}' never completed",
                        activeSplits.get(i).name());
                return false;
            }
        }
        if (hypixelSecs <= 0) return true;

        long hypixelMs = hypixelSecs * 1000L;
        long floorMs   = Math.max(hypixelMs / 2, hypixelMs - RUN_SHORTFALL_MS);
        if (totalReal > hypixelMs + RUN_OVERRUN_MS || totalReal < floorMs) {
            LOG.warn("[DungeonSplits] Discarding run: splits total {}ms vs Hypixel's {}ms",
                    totalReal, hypixelMs);
            return false;
        }
        return true;
    }

    private static boolean subSplitsDirty = false;

    private static void flushSubSplits() {
        if (!subSplitsDirty) return;
        subSplitsDirty = false;
        DataStore.saveSubSplits();
    }

    private static void endRun(long hypixelSecs) {
        if (currentFloor != null && activeSplits != null) {
            long lagMs = 0;
            long totalReal = 0, totalTick = 0;
            for (int i = 0; i < activeSplits.size(); i++) {
                long real = completedTimes[i]  > 0 ? completedTimes[i]  : 0;
                long tick = completedTickMs[i] > 0 ? completedTickMs[i] : 0;
                totalReal += real;
                totalTick += tick;
                if (real > 0) lagMs += Math.max(0, real - tick);
            }

            boolean keep = runIsSane(totalReal, hypixelSecs);
            if (keep) {
                for (int i = 0; i < activeSplits.size(); i++) {
                    String name = activeSplits.get(i).name();
                    long real = completedTimes[i]  > 0 ? completedTimes[i]  : 0;
                    long tick = completedTickMs[i] > 0 ? completedTickMs[i] : 0;
                    if (real > 0) {
                        DataStore.addSplitAverage(currentFloor, name, real);
                        if (!"Terminals".equals(name))
                            DataStore.addSplitLagAverage(currentFloor, name, Math.max(0, real - tick), real);
                    }
                    if (real > 0 || tick > 0)
                        DataStore.updateSplitPB(currentFloor, name, real, tick);
                }
                DataStore.addLagAverage(currentFloor, lagMs, totalReal);
                LOG.info("[DungeonSplits] Lag computed: {}ms floor={}", lagMs, currentFloor);
            }
            if (hypixelSecs > 0) queueTotalAnnounce(totalReal, totalTick);

            long beReal = 0, beTick = 0;
            boolean beComplete = keep && activeSplits.size() >= 3;
            for (int i = 0; i < 3 && i < activeSplits.size(); i++) {
                if (completedTimes[i] <= 0) { beComplete = false; break; }
                beReal += completedTimes[i];
                beTick += completedTickMs[i] > 0 ? completedTickMs[i] : 0;
            }
            if (beComplete && beReal > 0) {
                DataStore.addSplitAverage(currentFloor, "Boss Entry", beReal);
                DataStore.updateSplitPB(currentFloor, "Boss Entry", beReal, beTick);
            }
            if (keep) {
                DataStore.saveSplits();
                DataStore.saveSplitPBs();
                DataStore.saveSplitLag();
            }
            DataStore.lastRunFloor = currentFloor;
            DataStore.saveData();
        }
        LOG.info("[DungeonSplits] Run saved: floor={}", currentFloor);
        flushSubSplits();
        runActive   = false;
        runFinished = true;
    }

    public static void renderForEdit(GuiGraphicsExtractor g, Minecraft mc) {
        render(g, mc, DataStore.dungeonSplitsHud.x, DataStore.dungeonSplitsHud.y, DataStore.dungeonSplitsHud.scale, true);
    }

    public static int previewWidth()  { return HUD_W; }
    public static int previewHeight() {
        int rows = DataStore.settings.splitsShowTermSections ? 13 : 9;
        if (DataStore.settings.splitsShowTotal) rows++;
        if (DataStore.settings.splitsShowEst)   rows++;
        return rows * LINE_H;
    }

    private static int rowState(boolean completed, boolean ongoing) {
        return completed ? 0 : ongoing ? 1 : 2;
    }

    private static void render(GuiGraphicsExtractor g, Minecraft mc, float x, float y, float scale, boolean edit) {
        boolean showRun = (runActive || runFinished) && activeSplits != null;
        if (!edit && !showRun) return;

        float sc = GuiUtil.clampScale(scale);
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(sc, sc);

        int[] row = {0};
        if (edit) {
            renderSample(g, mc, row);
        } else {
            renderLive(g, mc, row);
        }

        pose.popMatrix();
    }

    private static void renderLive(GuiGraphicsExtractor g, Minecraft mc, int[] row) {
        var s = DataStore.settings;
        long totalReal = 0, totalTick = 0;

        for (int i = 0; i < activeSplits.size(); i++) {
            String name = activeSplits.get(i).name();
            boolean completed = completedTimes[i] >= 0;
            boolean ongoing   = runActive && i == splitIdx && !completed;

            long realMs, tickMs;
            if (completed) {
                realMs = completedTimes[i];
                tickMs = completedTickMs[i] > 0 ? completedTickMs[i] : 0;
            } else if (ongoing) {
                realMs = System.currentTimeMillis() - splitStartMs;
                tickMs = (long) Math.max(0, globalTicks.get() - splitStartTick) * TICK_MS;
            } else {
                realMs = 0; tickMs = 0;
            }
            totalReal += realMs;
            totalTick += tickMs;

            int state = rowState(completed, ongoing);
            if (!(s.splitsOnlyActive && state == 2)) {
                boolean pb     = completed && beatsPb(currentFloor, name, realMs);
                boolean pbTick = completed && beatsPbTick(currentFloor, name, realMs, tickMs);
                drawRow(g, mc, row, name, false, realMs, tickMs, state, pb, pbTick, false);
            }

            if (i == 2) renderBossEntryLive(g, mc, row);

            if ("Terminals".equals(name)) renderTerminalSubsLive(g, mc, row, state);
        }

        if (s.splitsShowTotal)
            drawRow(g, mc, row, "Run Time", false, totalReal, totalTick, 0, false, true);
        if (s.splitsShowEst) {
            if (!runActive) {
                drawRow(g, mc, row, "Est Run", false, totalReal, totalTick, 0, false, true);
            } else {
                ensureEstimates(mc);
                drawRow(g, mc, row, "Est Run", false, Math.max(0, estCachedReal), estCachedTick, 0, false, true);
            }
        }
    }

    private static void renderBossEntryLive(GuiGraphicsExtractor g, Minecraft mc, int[] row) {
        long beReal = 0, beTick = 0;
        for (int i = 0; i < 3 && i < activeSplits.size(); i++) {
            if (completedTimes[i] >= 0) {
                beReal += completedTimes[i];
                beTick += completedTickMs[i] > 0 ? completedTickMs[i] : 0;
            } else if (runActive && i == splitIdx) {
                beReal += System.currentTimeMillis() - splitStartMs;
                beTick += (long) Math.max(0, globalTicks.get() - splitStartTick) * TICK_MS;
            }
        }
        boolean done = completedTimes.length > 2 && completedTimes[2] >= 0;
        boolean pb     = done && beatsPb(currentFloor, "Boss Entry", beReal);
        boolean pbTick = done && beatsPbTick(currentFloor, "Boss Entry", beReal, beTick);
        drawRow(g, mc, row, "Boss Entry", false, beReal, beTick, done ? 0 : 1, pb, pbTick, false);
    }

    private static void renderTerminalSubsLive(GuiGraphicsExtractor g, Minecraft mc, int[] row, int termState) {
        var s = DataStore.settings;
        if (!s.splitsShowTermSections) return;
        int cur = TerminalSplits.getCurrentSection();
        for (int i = 0; i < 4; i++) {
            boolean started = TerminalSplits.isSectionStarted(i);
            boolean done    = TerminalSplits.isSectionDone(i);
            boolean ongoing = runActive && started && !done && cur == i;

            if (s.splitsTerminalMode == 0 && !started) continue;
            if (s.splitsOnlyActive && !started) continue;

            boolean timed = started && (done || runActive);
            long realMs = timed ? Math.max(0, TerminalSplits.getSectionElapsedMs(i)) : 0;
            long tickMs = timed ? Math.max(0, TerminalSplits.getSectionTickMs(i))    : 0;
            int state = rowState(done, ongoing);
            drawRow(g, mc, row, TERM_SECS[i], true, realMs, tickMs, state, false, false);
        }
    }

    private static void renderSample(GuiGraphicsExtractor g, Minecraft mc, int[] row) {
        var s = DataStore.settings;
        drawRow(g, mc, row, "Blood Open",  false, 24810,  24000, 0, false, false);
        drawRow(g, mc, row, "Blood Clear", false, 57300,  56100, 0, false, false);
        drawRow(g, mc, row, "Portal",      false,  3940,   3900, 0, false, false);
        drawRow(g, mc, row, "Boss Entry",  false, 86050,  84000, 0, false, false);
        drawRow(g, mc, row, "Maxor",       false, 26100,  25400, 0, false, false);
        drawRow(g, mc, row, "Storm",       false, 48550,  47100, 0, false, false);
        drawRow(g, mc, row, "Terminals",   false, 32500,  31300, 1, false, false);
        if (s.splitsShowTermSections) {
            drawRow(g, mc, row, "S1", true, 12500, 11900, 0, false, false);
            drawRow(g, mc, row, "S2", true,  9800,  9400, 0, true,  false);
            drawRow(g, mc, row, "S3", true, 10200, 10000, 1, false, false);
            drawRow(g, mc, row, "S4", true,     0,     0, 2, false, false);
        }
        drawRow(g, mc, row, "Goldor",      false,     0,     0, 2, false, false);
        drawRow(g, mc, row, "Necron",      false,     0,     0, 2, false, false);
        if (s.splitsShowTotal) drawRow(g, mc, row, "Run Time",  false, 215400, 209200, 0, false, true);
        if (s.splitsShowEst)   drawRow(g, mc, row, "Est Run", false, 323600, 312100, 0, false, true);
    }

    private static void drawRow(GuiGraphicsExtractor g, Minecraft mc, int[] row, String name, boolean sub,
                                long realMs, long tickMs, int state, boolean pb, boolean labelRow) {
        drawRow(g, mc, row, name, sub, realMs, tickMs, state, pb, false, labelRow);
    }

    private static final int ROW_CACHE = 32;
    private static final long[]   rcReal    = new long[ROW_CACHE];
    private static final long[]   rcTick    = new long[ROW_CACHE];
    private static final int[]    rcFlags   = new int[ROW_CACHE];
    private static final String[] rcRealStr = new String[ROW_CACHE];
    private static final String[] rcSecStr  = new String[ROW_CACHE];
    private static final int[]    rcRealW   = new int[ROW_CACHE];
    private static final int[]    rcSecW    = new int[ROW_CACHE];

    private static void drawRow(GuiGraphicsExtractor g, Minecraft mc, int[] row, String name, boolean sub,
                                long realMs, long tickMs, int state, boolean pb, boolean pbTick, boolean labelRow) {
        var s = DataStore.settings;
        int idx = row[0];
        int y = idx * LINE_H;
        row[0]++;

        boolean inactive = state == 2;
        int nameColor = labelRow ? s.splitsLabelColor
                : (sub ? SUB_NAME_COLOR : splitNameColor(name));
        g.text(mc.font, name, 0, y, nameColor, true);

        boolean showSecond = s.splitsShowSecond;
        int flags = (inactive ? 1 : 0) | (showSecond ? 2 : 0) | (s.splitsTickType << 2);

        String realStr;
        String secStr = null;
        int realW;
        int secW = 0;

        if (idx < ROW_CACHE) {
            if (rcRealStr[idx] == null || rcReal[idx] != realMs || rcTick[idx] != tickMs || rcFlags[idx] != flags) {
                rcReal[idx]  = realMs;
                rcTick[idx]  = tickMs;
                rcFlags[idx] = flags;
                rcRealStr[idx] = inactive ? "0.00" : TrackerSplits.fmtTime(realMs);
                rcRealW[idx]   = mc.font.width(rcRealStr[idx]);
                if (showSecond) {
                    rcSecStr[idx] = inactive ? "0.00" : TrackerSplits.secondStr(realMs, tickMs);
                    rcSecW[idx]   = mc.font.width(rcSecStr[idx]);
                }
            }
            realStr = rcRealStr[idx];
            realW   = rcRealW[idx];
            if (showSecond) {
                secStr = rcSecStr[idx];
                secW   = rcSecW[idx];
            }
        } else {
            realStr = inactive ? "0.00" : TrackerSplits.fmtTime(realMs);
            realW   = mc.font.width(realStr);
            if (showSecond) {
                secStr = inactive ? "0.00" : TrackerSplits.secondStr(realMs, tickMs);
                secW   = mc.font.width(secStr);
            }
        }

        int realColor  = pb ? s.splitsPbColor
                : state == 0 ? s.splitsRealCompleted
                : state == 1 ? s.splitsRealOngoing
                : s.splitsRealInactive;

        if (showSecond) {
            int secColor  = (pbTick && s.splitsTickType == 0) ? s.splitsPbColor
                    : state == 0 ? s.splitsTickCompleted
                    : state == 1 ? s.splitsTickOngoing
                    : s.splitsTickInactive;
            int secX = HUD_W - secW;
            g.text(mc.font, secStr, secX, y, secColor, true);
            int realRight = secX - 6;
            g.text(mc.font, realStr, realRight - realW, y, realColor, true);
        } else {
            g.text(mc.font, realStr, HUD_W - realW, y, realColor, true);
        }
    }

    public static String chatColorFor(String name) {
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

    private static int splitNameColor(String name) {
        Integer rgb = ChatFormatting.getByCode(chatColorFor(name).charAt(1)).getColor();
        return 0xFF000000 | (rgb == null ? 0 : rgb);
    }

    private static boolean beatsPbTick(String floor, String name, long realMs, long tickMs) {
        if (tickMs <= 0) return false;
        if (realMs > 0 && tickMs > realMs + 1000) return false;
        long[] pb = DataStore.getSplitPB(floor, name);
        return pb != null && pb[1] > 0 && tickMs <= pb[1];
    }

    private static boolean beatsPb(String floor, String name, long realMs) {
        if (realMs <= 0) return false;
        long[] pb = DataStore.getSplitPB(floor, name);
        return pb != null && pb[0] > 0 && realMs <= pb[0];
    }

    private static int  estTick = Integer.MIN_VALUE;
    private static long estCachedReal = 0;
    private static long estCachedTick = 0;

    private static void ensureEstimates(Minecraft mc) {
        int tick = mc.gui == null ? 0 : mc.gui.getGuiTicks();
        if (tick == estTick) return;
        estTick = tick;
        estCachedReal = estimateTotal();
        estCachedTick = estimateTickTotal(estCachedReal);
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

    private static long estimateTickTotal(long estReal) {
        if (activeSplits == null || currentFloor == null) return Math.max(0, estReal);

        long total = 0;
        for (int i = 0; i < activeSplits.size(); i++) {
            String name = activeSplits.get(i).name();
            if (completedTimes[i] >= 0) {
                total += Math.max(0, completedTickMs[i]);
                continue;
            }
            long real = (i == splitIdx) ? estimateActiveSplit(name) : estimateFutureSplit(name);
            if (real > 0) total += Math.max(0, real - estimateSplitLag(name, real));
        }
        return total;
    }

    private static long estimateSplitLag(String name, long realEstimate) {
        long avg;
        if ("Terminals".equals(name)) {
            avg = 0;
            for (String sec : TERM_SECS) avg += Math.max(0, DataStore.getTerminalAverageLagMs(currentFloor, sec));
        } else {
            avg = DataStore.getSplitLagAverageMs(currentFloor, name);
            if (avg < 0) avg = fallbackSplitLag(name);
        }
        return (avg > 0 && avg <= realEstimate * DataStore.MAX_LAG_FRACTION) ? avg : 0;
    }

    private static long fallbackSplitLag(String name) {
        long floorLagAvg = DataStore.getSplitAverage(currentFloor, "Lag");
        long splitAvg     = DataStore.getSplitAverage(currentFloor, name);
        if (floorLagAvg <= 0 || splitAvg <= 0) return 0;

        long floorRealAvg = 0;
        for (Split sp : activeSplits) {
            long a = DataStore.getSplitAverage(currentFloor, sp.name());
            if (a > 0) floorRealAvg += a;
        }
        if (floorRealAvg <= 0) return 0;
        return Math.round(floorLagAvg * (splitAvg / (double) floorRealAvg));
    }

    private static long estimateActiveSplit(String name) {
        long topLevelElapsed = Math.max(0, System.currentTimeMillis() - splitStartMs);
        long topLevelAvg     = DataStore.getSplitAverage(currentFloor, name);
        long fallback        = topLevelAvg > 0 ? topLevelAvg : topLevelElapsed;

        if ("Terminals".equals(name)) {
            long est = estimateTerminalsActive();
            return est < 0 ? fallback : est;
        }

        if (currentSubs == null) return fallback;

        long sum = 0;
        boolean haveAny = false;
        for (int i = 0; i < subIdx && i < completedSubTimes.length; i++) {
            if (completedSubTimes[i] > 0) { sum += completedSubTimes[i]; haveAny = true; }
        }
        if (subIdx >= 0 && subIdx < currentSubs.length) {
            long subAvg = DataStore.getSubSplitAverage(currentFloor, name, currentSubs[subIdx]);
            sum += subAvg > 0 ? subAvg : Math.max(0, System.currentTimeMillis() - subStartMs);
            haveAny = true;
            for (int i = subIdx + 1; i < currentSubs.length; i++) {
                long avg = DataStore.getSubSplitAverage(currentFloor, name, currentSubs[i]);
                if (avg > 0) sum += avg;
            }
        }
        return haveAny ? sum : fallback;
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

    private static final String[] TERM_LABELS = { "S1", "S2", "S3", "S4" };

    private static long estimateTerminalsActive() {
        int cur = TerminalSplits.getCurrentSection();
        long sum = 0;
        boolean haveAny = false;
        for (int i = 0; i < 4; i++) {
            long done = TerminalSplits.getCompletedSectionMs(i);
            if (done > 0) { sum += done; haveAny = true; continue; }
            if (i == cur) {
                long elapsed = TerminalSplits.getSectionElapsedMs(i);
                long avg     = DataStore.getTerminalAverageRealMs(currentFloor, TERM_LABELS[i]);
                if (elapsed < 0) elapsed = 0;
                sum += avg > 0 ? avg : elapsed;
                haveAny = true;
            } else if (i > cur) {
                long avg = DataStore.getTerminalAverageRealMs(currentFloor, TERM_LABELS[i]);
                if (avg > 0) sum += avg;
            }
        }
        return haveAny ? sum : -1;
    }

    public static void onDisconnect() { onWorldLoad(); }

    public static void onWorldLoad() {
        if (runActive) endRun(0);
        flushSubSplits();
        runActive    = false;
        runFinished  = false;
        currentFloor = null;
        activeSplits = null;
        splitIdx     = -1;
        globalTicks.set(0);
        splitStartTick = 0;
        currentSubs       = null;
        completedSubTimes = null;
        subIdx            = -1;
        maxorCrystalCount = 0;
        dragonRelicCount  = 0;
        dragonKillCount   = 0;
    }
}
