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
    private static final int HUD_WIDTH   = 161; // fallback if Blade reflection unavailable

    // ── Split descriptor ─────────────────────────────────────────────────────

    private record Split(String name, String key) {
        boolean matches(String msg) { return key != null && msg.contains(key); }
    }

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
    public static String getCurrentFloor() { return currentFloor; }
    private static String      pendingFloor   = null;
    private static List<Split> activeSplits   = null;
    private static int         splitIdx       = -1;
    private static long        splitStartMs   = 0;
    private static long[]      completedTimes = null;
    private static boolean     runActive      = false;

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
            endSplit(); endRun(); return;
        }

        if (splitIdx < activeSplits.size()) {
            Split cur = activeSplits.get(splitIdx);
            if (cur.matches(msg)) {
                long elapsed = System.currentTimeMillis() - splitStartMs;
                LOG.info("[DungeonSplits] Split: {} in {}ms", cur.name(), elapsed);
                endSplit();
                splitIdx++;
                splitStartMs = System.currentTimeMillis();
                if (ensureBlade()) updateCache();
            }
        }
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
            long t = completedTimes[i] >= 0
                    ? completedTimes[i]
                    : DataStore.getSplitAverage(currentFloor, activeSplits.get(i).name());
            if (t > 0) total += t;
        }
        return total;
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
    }
}
