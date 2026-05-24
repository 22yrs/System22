package com.system22.feature.dungeon.splits;

import com.system22.data.DataStore;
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

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class DungeonSplits {

    private static final Logger LOG = LoggerFactory.getLogger("System22/Splits");

    // Render constants
    private static final int COLOR_LABEL = 0xFF55FFFF;

    // ── Split descriptor ─────────────────────────────────────────────────────

    private record Split(String name, String key) {
        boolean matches(String msg) { return key != null && msg.contains(key); }
    }

    // ── Sub-split definitions (F7/M7 only) ───────────────────────────────────
    // Order matters — used to estimate remaining time within an active top-level split.
    // "Terminals" uses TerminalSplits' S1-S4 timings directly (not stored here).
    private static final String[] MAXOR_SUBS   = {"crystals", "maxorEnd"};
    private static final String[] STORM_SUBS   = {"preEnrage", "postEnrage"};
    private static final String[] DRAGONS_SUBS = {"relics", "firstTwoDragons", "dragon3", "dragon4", "p5end"};

    private static String[] subsFor(String topSplitName) {
        return switch (topSplitName) {
            case "Maxor"   -> MAXOR_SUBS;
            case "Storm"   -> STORM_SUBS;
            case "Dragons" -> DRAGONS_SUBS;
            default        -> null;
        };
    }

    // Wither King lines that fire on each dragon kill (3 random lines spoken across all 5 dragons)
    private static final String[] DRAGON_KILL_KEYS = {
            "Oh, this one hurts!",
            "I have more of those.",
            "My soul is disposable."
    };

    // Sound IDs accepted as wither/relic death (covers ViaVersion + native 1.21 variants)
    private static final java.util.Set<String> WITHER_DEATH_SOUNDS = java.util.Set.of(
            "minecraft:entity.wither.death",
            "entity.wither.death",
            "minecraft:mob.wither.death",
            "mob.wither.death"
    );

    // ── Blade Addons reflection (lazy-initialized) ───────────────────────────

    private static Boolean bladeLoaded;
    private static Object  bladeComponent;
    private static Method  bladeGetX, bladeGetY, bladeGetScale, bladeGetWidth;
    private static Field   phaseSplits;
    private static Field   bladeOnlyActiveField;
    private static Field   bladeIncludesTotalTimeField;
    private static Field   bladeParenColorField;
    private static Field   bladeServerColorField;
    private static Field   bladeRealTimeColorField;
    private static Field   splitStartTimeField;
    private static Field   splitEndTimeField;
    private static Field   splitTickField;
    private static Method  splitStarted, splitEnded;
    private static int     lineH                  = 10;
    private static int     bladeLinesCache        = 0;
    private static boolean lastOnlyActive         = true;
    private static boolean bladeIncludesTotalTime = true;
    private static int     parenColor             = 0xFF555555; // Blade default; updated via reflection
    private static int     serverTimeColor        = 0xFFAAAAAA; // Blade default; updated via reflection
    private static int     realTimeColor          = 0xFF55FF55; // Blade default; updated via reflection

    private static String cachedFmt    = null;
    private static String cachedLagFmt = null;

    private static boolean ensureBlade() {
        if (bladeLoaded != null) return bladeLoaded;
        try {
            Class<?> phase = Class.forName("blade.addon.utils.dungeon.Phase");
            Field f = phase.getDeclaredField("splitTimer"); f.setAccessible(true);
            bladeComponent = f.get(null);

            Class<?> hud = bladeComponent.getClass();
            bladeGetX     = hud.getMethod("getScaledX");
            bladeGetY     = hud.getMethod("getScaledY");
            bladeGetScale = hud.getMethod("getScale");
            bladeGetWidth = hud.getMethod("getWidth");

            phaseSplits = phase.getDeclaredField("currentSplits"); phaseSplits.setAccessible(true);

            try { bladeOnlyActiveField = phase.getDeclaredField("onlyShowActivatedSplits"); bladeOnlyActiveField.setAccessible(true); } catch (Exception ignored) {}
            try { bladeIncludesTotalTimeField = phase.getDeclaredField("includeTotalTime"); bladeIncludesTotalTimeField.setAccessible(true); } catch (Exception ignored) {}

            Class<?> split = Class.forName("blade.addon.utils.dungeon.Split");
            splitStarted = split.getMethod("started");
            splitEnded   = split.getMethod("ended");

            // Timing fields on Split: startTime/endTime (epoch ms), tick (server ticks @ 20TPS)
            // lag per split = (endTime - startTime) - tick * 50
            try { splitStartTimeField = split.getDeclaredField("startTime"); splitStartTimeField.setAccessible(true); } catch (Exception ignored) {}
            try { splitEndTimeField   = split.getDeclaredField("endTime");   splitEndTimeField.setAccessible(true);   } catch (Exception ignored) {}
            try { splitTickField      = split.getDeclaredField("tick");      splitTickField.setAccessible(true);      } catch (Exception ignored) {}
            if (splitStartTimeField == null || splitEndTimeField == null || splitTickField == null)
                LOG.warn("[DungeonSplits] Could not find Split timing fields — lag computation unavailable");

            try {
                bladeParenColorField = split.getDeclaredField("parenthesesColorOngoing");
                bladeParenColorField.setAccessible(true);
            } catch (Exception ignored) {}
            try {
                bladeServerColorField = split.getDeclaredField("serverTimeColorOngoing");
                bladeServerColorField.setAccessible(true);
            } catch (Exception ignored) {}
            try {
                bladeRealTimeColorField = split.getDeclaredField("realTimeColorOngoing");
                bladeRealTimeColorField.setAccessible(true);
            } catch (Exception ignored) {}

            try {
                Class<?> cnst = Class.forName("blade.addon.utils.Constants");
                Field th = cnst.getDeclaredField("TEXT_HEIGHT"); th.setAccessible(true);
                lineH = th.getInt(null);
            } catch (Exception ignored) {}

            bladeLoaded = true;
        } catch (Exception e) {
            bladeLoaded = false;
        }
        return bladeLoaded;
    }

    /** Invalidate estimate text and recompute Blade line count. Called on split events and run start. */
    private static void updateCache() {
        cachedFmt    = null;
        cachedLagFmt = null;
        try {
            List<?> splits = (List<?>) phaseSplits.get(null);
            if (splits == null) { bladeLinesCache = 0; return; }
            lastOnlyActive = bladeOnlyActiveField == null || (boolean) bladeOnlyActiveField.get(null);
            if (lastOnlyActive) {
                int active = 0;
                for (Object s : splits)
                    if ((boolean) splitStarted.invoke(s) || (boolean) splitEnded.invoke(s)) active++;
                bladeLinesCache = active;
            } else {
                bladeLinesCache = splits.size();
            }
        } catch (Exception ignored) {}
    }

    /** Per-frame: only rescans if the onlyActive toggle changed since the last split event. */
    private static void refreshLineCount() {
        try {
            boolean onlyActive = bladeOnlyActiveField == null || (boolean) bladeOnlyActiveField.get(null);
            if (onlyActive == lastOnlyActive) return; // no change — skip scan
            lastOnlyActive = onlyActive;
            List<?> splits = (List<?>) phaseSplits.get(null);
            if (splits == null) { bladeLinesCache = 0; return; }
            if (onlyActive) {
                int active = 0;
                for (Object s : splits)
                    if ((boolean) splitStarted.invoke(s) || (boolean) splitEnded.invoke(s)) active++;
                bladeLinesCache = active;
            } else {
                bladeLinesCache = splits.size();
            }
        } catch (Exception ignored) {}
    }

    // ── Chat triggers ────────────────────────────────────────────────────────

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

    // ── Split definitions ─────────────────────────────────────────────────────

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

    // ── Seed averages ─────────────────────────────────────────────────────────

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

        // Lag seeds — 2s per 90s of estimated run time (formula: totalSecs * 2 / 90)
        // F1/M1: 113s → 2.51s  F2/M2: 137s → 3.04s  F3/M3: 147s → 3.27s
        // F4/M4: 174s → 3.87s  F5/M5: 129s → 2.87s  F6/M6: 159s → 3.53s
        // F7: 248.5s → 5.52s   M7: 305.5s → 6.79s
        for (String f : new String[]{"F1", "M1"}) seed(f, "Lag", 2511);
        for (String f : new String[]{"F2", "M2"}) seed(f, "Lag", 3044);
        for (String f : new String[]{"F3", "M3"}) seed(f, "Lag", 3267);
        for (String f : new String[]{"F4", "M4"}) seed(f, "Lag", 3867);
        for (String f : new String[]{"F5", "M5"}) seed(f, "Lag", 2867);
        for (String f : new String[]{"F6", "M6"}) seed(f, "Lag", 3533);
        seed("F7", "Lag", 5522);
        seed("M7", "Lag", 6789);

        // Sub-split seed defaults — approximate; refine as runs accumulate.
        // Splits must roughly sum to their parent top-level avg.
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

    // ── Run state ────────────────────────────────────────────────────────────

    private static String      currentFloor   = null;
    private static String      pendingFloor   = null;
    private static List<Split> activeSplits   = null;
    private static int         splitIdx       = -1;
    private static long        splitStartMs   = 0;
    private static long[]      completedTimes = null;
    private static boolean     runActive      = false;

    // Sub-split state — only set when the current top-level split has sub-splits defined.
    private static String[]    currentSubs       = null;
    private static int         subIdx            = -1;
    private static long        subStartMs        = 0;
    private static long[]      completedSubTimes = null;
    // Per-split counters used to decide when to advance the sub-index.
    private static int         maxorCrystalCount = 0;
    private static int         dragonRelicCount  = 0;
    private static int         dragonKillCount   = 0;

    // ── Registration ─────────────────────────────────────────────────────────

    @SuppressWarnings("deprecation")
    public static void register() {
        HudRenderCallback.EVENT.register((g, delta) -> {
            if (!DataStore.settings.dungeonSplits || !runActive) return;
            if (!ensureBlade()) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.options.hideGui) return;
            render(g, mc);
        });
    }

    // ── Chat handler ─────────────────────────────────────────────────────────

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
            // Close out the final sub-split (e.g. dragon5) before the run ends.
            if (splitIdx >= 0 && splitIdx < activeSplits.size()) {
                endCurrentSubSplitIfOpen(activeSplits.get(splitIdx).name());
            }
            endSplit(); endRun(); return;
        }

        if (splitIdx < activeSplits.size()) {
            Split cur = activeSplits.get(splitIdx);

            // Sub-split tracking for the currently active top-level split (F7/M7 only).
            handleSubSplitChat(cur.name(), msg);

            if (cur.matches(msg)) {
                long elapsed = System.currentTimeMillis() - splitStartMs;
                LOG.info("[DungeonSplits] Split: {} in {}ms", cur.name(), elapsed);
                // Close out any remaining open sub-split for this top-level split.
                endCurrentSubSplitIfOpen(cur.name());
                endSplit();
                splitIdx++;
                splitStartMs = System.currentTimeMillis();
                beginSubSplits(splitIdx < activeSplits.size() ? activeSplits.get(splitIdx).name() : null);
                if (ensureBlade()) updateCache();
                cachedFmt = null;
                cachedLagFmt = null;
            }
        }
    }

    /** Called by ServerTickMixin for every incoming sound packet — gated to dragons phase. */
    public static void onSound(String soundId) {
        if (!runActive || activeSplits == null || splitIdx < 0 || splitIdx >= activeSplits.size()) return;
        if (!"Dragons".equals(activeSplits.get(splitIdx).name())) return;
        if (!WITHER_DEATH_SOUNDS.contains(soundId)) return;
        if (dragonRelicCount >= 5) return; // only the first 5 wither deaths count as relics
        dragonRelicCount++;
        if (dragonRelicCount == 5 && "relics".equals(currentSubName())) {
            advanceSubSplit("Dragons");
        }
    }

    // ── Sub-split handling ───────────────────────────────────────────────────

    private static String currentSubName() {
        if (currentSubs == null || subIdx < 0 || subIdx >= currentSubs.length) return null;
        return currentSubs[subIdx];
    }

    /** Initialise sub-split tracking when a new top-level split begins. */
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
        // Dragons only exists on M7.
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
                    // After the 2nd crystal charge, end "crystals" and start "p3".
                    if (maxorCrystalCount == 2 && "crystals".equals(currentSubName())) {
                        advanceSubSplit("Maxor");
                    }
                }
            }
            case "Storm" -> {
                if (msg.contains("⚠ Storm is enraged! ⚠")) {
                    // First enrage: end "preEnrage", begin "postEnrage".
                    // Subsequent enrages: restart "postEnrage" timer (most recent enrage wins for averaging).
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
                        // True Splits parity: segment after each kill from the 2nd onward.
                        if (dragonKillCount == 2 && "firstTwoDragons".equals(currentSubName())) {
                            advanceSubSplit("Dragons");
                        } else if (dragonKillCount == 3 && "dragon3".equals(currentSubName())) {
                            advanceSubSplit("Dragons");
                        } else if (dragonKillCount == 4 && "dragon4".equals(currentSubName())) {
                            advanceSubSplit("Dragons");
                        }
                        // dragon5 ends when the top-level Dragons split ends (run end).
                        return;
                    }
                }
            }
            default -> { /* no chat-driven sub-splits */ }
        }
    }

    private static void advanceSubSplit(String topSplitName) {
        if (currentSubs == null || subIdx < 0 || subIdx >= currentSubs.length) return;
        long now      = System.currentTimeMillis();
        long elapsed  = now - subStartMs;
        String name   = currentSubs[subIdx];
        completedSubTimes[subIdx] = elapsed;
        DataStore.addSubSplitAverage(currentFloor, topSplitName, name, elapsed);
        DataStore.saveSubSplits(); // user requested save after each sub-split
        LOG.info("[DungeonSplits] Sub-split: {}/{} in {}ms", topSplitName, name, elapsed);
        subIdx++;
        subStartMs   = now;
        cachedFmt    = null;
        cachedLagFmt = null;
    }

    private static void endCurrentSubSplitIfOpen(String topSplitName) {
        if (currentSubs == null || subIdx < 0 || subIdx >= currentSubs.length) return;
        long elapsed = System.currentTimeMillis() - subStartMs;
        String name  = currentSubs[subIdx];
        completedSubTimes[subIdx] = elapsed;
        DataStore.addSubSplitAverage(currentFloor, topSplitName, name, elapsed);
        DataStore.saveSubSplits();
        LOG.info("[DungeonSplits] Sub-split (final): {}/{} in {}ms", topSplitName, name, elapsed);
        subIdx = currentSubs.length; // mark all consumed
    }

    private static void startRun() {
        if (pendingFloor != null) {
            currentFloor = pendingFloor;
            pendingFloor = null;
        } else {
            String sidebar = detectFloorFromSidebar();
            currentFloor = sidebar != null ? sidebar : "F1";
        }
        activeSplits   = buildSplits(currentFloor);
        completedTimes = new long[activeSplits.size()];
        Arrays.fill(completedTimes, -1);
        splitIdx     = 0;
        splitStartMs = System.currentTimeMillis();
        runActive    = true;
        beginSubSplits(activeSplits.get(0).name());
        if (ensureBlade()) updateCache();
        LOG.info("[DungeonSplits] Run started: floor={} splits={}", currentFloor, activeSplits.size());
    }

    private static void endSplit() {
        if (splitIdx >= 0 && splitIdx < completedTimes.length)
            completedTimes[splitIdx] = System.currentTimeMillis() - splitStartMs;
    }

    private static void endRun() {
        if (currentFloor != null && activeSplits != null) {
            for (int i = 0; i < activeSplits.size(); i++) {
                if (completedTimes[i] > 0)
                    DataStore.addSplitAverage(currentFloor, activeSplits.get(i).name(), completedTimes[i]);
            }
            // Compute lag = sum((endTime-startTime) - tick*50ms) across all ended Blade splits
            // tick is server ticks at 20 TPS, so serverMs = tick * 50
            if (phaseSplits != null && splitStartTimeField != null && splitEndTimeField != null && splitTickField != null) {
                try {
                    List<?> bladeSplits = (List<?>) phaseSplits.get(null);
                    if (bladeSplits != null) {
                        long lagMs = 0;
                        for (Object s : bladeSplits) {
                            if (!(boolean) splitEnded.invoke(s)) continue;
                            long start    = splitStartTimeField.getLong(s);
                            long end      = splitEndTimeField.getLong(s);
                            long ticks    = splitTickField.getInt(s);
                            long realMs   = end - start;
                            long serverMs = ticks * 50L;
                            lagMs += Math.max(0, realMs - serverMs);
                        }
                        LOG.info("[DungeonSplits] Lag computed: {}ms floor={}", lagMs, currentFloor);
                        if (lagMs > 0) DataStore.addSplitAverage(currentFloor, "Lag", lagMs);
                    }
                } catch (Exception e) {
                    LOG.warn("[DungeonSplits] Failed to compute lag: {}", e.getMessage());
                }
            }
            DataStore.saveSplits();
            cachedLagFmt = null;
        }
        LOG.info("[DungeonSplits] Run saved: floor={}", currentFloor);
        runActive = false;
    }

    // ── Floor detection ──────────────────────────────────────────────────────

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

    // ── Render ───────────────────────────────────────────────────────────────

    private static void render(GuiGraphics g, Minecraft mc) {
        refreshLineCount(); // cheap per-frame toggle check; full scan only if toggle changed
        if (cachedFmt == null) {
            long est = estimateTotal();
            cachedFmt = est > 0 ? fmt(est) : "";
        }
        if (cachedFmt.isEmpty()) return;
        if (cachedLagFmt == null) {
            long est = estimateTotal();
            long lag = DataStore.getSplitAverage(currentFloor, "Lag");
            // Inner time only — brackets rendered separately in different color, raw seconds like Blade
            cachedLagFmt = (est > 0 && lag > 0) ? fmtSeconds(Math.max(0, est - lag)) : "";
        }
        try {
            float sx    = ((Number) bladeGetX.invoke(bladeComponent)).floatValue();
            float sy    = ((Number) bladeGetY.invoke(bladeComponent)).floatValue();
            float scale = ((Number) bladeGetScale.invoke(bladeComponent)).floatValue();
            var pose = g.pose();
            pose.pushMatrix();
            if (bladeIncludesTotalTimeField != null)
                try { bladeIncludesTotalTime = (boolean) bladeIncludesTotalTimeField.get(null); } catch (Exception ignored) {}
            int totalLines = bladeLinesCache - (bladeIncludesTotalTime ? 0 : 1);
            pose.translate(sx, sy + totalLines * lineH * scale);
            pose.scale(scale, scale);
            // Sync live colors from Blade config (ongoing state — Est Run is always active)
            if (bladeParenColorField    != null) try { parenColor      = 0xFF000000 | bladeParenColorField.getInt(null);    } catch (Exception ignored) {}
            if (bladeServerColorField   != null) try { serverTimeColor = 0xFF000000 | bladeServerColorField.getInt(null);   } catch (Exception ignored) {}
            if (bladeRealTimeColorField != null) try { realTimeColor   = 0xFF000000 | bladeRealTimeColorField.getInt(null); } catch (Exception ignored) {}

            int hudW = ((Number) bladeGetWidth.invoke(bladeComponent)).intValue();

            int tW  = mc.font.width(cachedFmt);
            int oW  = mc.font.width("(");
            int iW  = cachedLagFmt.isEmpty() ? 0 : mc.font.width(cachedLagFmt);
            int cW  = mc.font.width(")");

            // Right-align ) at hudW edge, build left from there
            int closeX = hudW - cW;
            int innerX = closeX - iW;
            int openX  = innerX - oW;
            int timeX  = openX - 4 - tW; // 4px gap between main time and (

            g.drawString(mc.font, "Est Run",    0,      0, COLOR_LABEL,   true);
            g.drawString(mc.font, cachedFmt,    timeX,  0, realTimeColor, true);
            if (!cachedLagFmt.isEmpty()) {
                g.drawString(mc.font, "(",          openX,  0, parenColor,     true);
                g.drawString(mc.font, cachedLagFmt, innerX, 0, serverTimeColor, true);
                g.drawString(mc.font, ")",          closeX, 0, parenColor,     true);
            }
            pose.popMatrix();
        } catch (Exception ignored) {}
    }

    private static long estimateTotal() {
        if (activeSplits == null || currentFloor == null) return -1;
        long total = 0;
        for (int i = 0; i < activeSplits.size(); i++) {
            String name = activeSplits.get(i).name();
            long t;
            if (completedTimes[i] >= 0) {
                t = completedTimes[i]; // finished split — actual time
            } else if (i == splitIdx) {
                t = estimateActiveSplit(name); // currently in progress — use sub-splits where available
            } else {
                t = estimateFutureSplit(name); // not yet started — prefer sub-avg sum, else top-level avg
            }
            if (t > 0) total += t;
        }
        return total;
    }

    /** Estimate time for the currently active top-level split using sub-split data. */
    private static long estimateActiveSplit(String name) {
        long topLevelElapsed = System.currentTimeMillis() - splitStartMs;
        long topLevelAvg     = DataStore.getSplitAverage(currentFloor, name);

        // Terminals: use TerminalSplits' live S1-S4 state.
        if ("Terminals".equals(name)) {
            long est = estimateTerminalsActive();
            if (est < 0) return Math.max(topLevelElapsed, topLevelAvg);
            return Math.max(topLevelElapsed, est);
        }

        if (currentSubs == null) {
            // No sub-splits for this top-level split — keep old behaviour.
            return Math.max(topLevelElapsed, topLevelAvg);
        }

        long sum = 0;
        boolean haveAny = false;
        // Completed sub-splits this run
        for (int i = 0; i < subIdx && i < completedSubTimes.length; i++) {
            if (completedSubTimes[i] > 0) { sum += completedSubTimes[i]; haveAny = true; }
        }
        // Active sub-split: max(elapsed, avg)
        if (subIdx >= 0 && subIdx < currentSubs.length) {
            long subElapsed = System.currentTimeMillis() - subStartMs;
            long subAvg     = DataStore.getSubSplitAverage(currentFloor, name, currentSubs[subIdx]);
            sum += subAvg > 0 ? Math.max(subElapsed, subAvg) : subElapsed;
            haveAny = true;
            // Remaining sub-splits: their averages
            for (int i = subIdx + 1; i < currentSubs.length; i++) {
                long avg = DataStore.getSubSplitAverage(currentFloor, name, currentSubs[i]);
                if (avg > 0) sum += avg;
            }
        }
        if (!haveAny) return Math.max(topLevelElapsed, topLevelAvg);
        return Math.max(topLevelElapsed, sum);
    }

    /** Estimate time for a not-yet-started top-level split. Prefers sub-split sum if all known. */
    private static long estimateFutureSplit(String name) {
        if ("Terminals".equals(name)) {
            long sum = 0;
            boolean all = true;
            for (String sec : new String[]{"S1", "S2", "S3", "S4"}) {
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
        for (String s : subs) {
            long avg = DataStore.getSubSplitAverage(currentFloor, name, s);
            if (avg <= 0) { all = false; break; }
            sum += avg;
        }
        return all ? sum : DataStore.getSplitAverage(currentFloor, name);
    }

    /** Use TerminalSplits' live section state to estimate the Terminals top-level split. */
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

    private static String fmt(long ms) {
        long totalSec = ms / 1000;
        long min      = totalSec / 60;
        long sec      = totalSec % 60;
        long cs       = (ms % 1000) / 10;
        return min + "m " + sec + "." + (cs < 10 ? "0" : "") + cs + "s";
    }

    private static String fmtSeconds(long ms) {
        return String.format("%.2fs", ms / 1000.0);
    }

    public static void onDisconnect() { onWorldLoad(); }

    public static void onWorldLoad() {
        if (runActive) endRun();
        runActive    = false;
        currentFloor = null;
        activeSplits = null;
        splitIdx     = -1;
        currentSubs       = null;
        completedSubTimes = null;
        subIdx            = -1;
        maxorCrystalCount = 0;
        dragonRelicCount  = 0;
        dragonKillCount   = 0;
    }
}
