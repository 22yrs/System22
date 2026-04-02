package com.system22.feature.dungeon;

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
    private static final int COLOR_VALUE = 0xFFFFFFFF;
    private static final int HUD_WIDTH   = 161;

    // ── Split descriptor ─────────────────────────────────────────────────────

    private record Split(String name, String key) {
        boolean matches(String msg) { return key != null && msg.contains(key); }
    }

    // ── Blade Addons reflection (lazy-initialized) ───────────────────────────

    private static Boolean bladeLoaded;
    private static Object  bladeComponent;
    private static Method  bladeGetX, bladeGetY, bladeGetScale;
    private static Field   phaseSplits;
    private static Field   bladeOnlyActiveField;
    private static Method  splitStarted, splitEnded;
    private static int     lineH           = 10;
    private static int     bladeLinesCache = 0;
    private static boolean lastOnlyActive  = true;

    private static String cachedFmt = null;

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

            phaseSplits = phase.getDeclaredField("currentSplits"); phaseSplits.setAccessible(true);

            try { bladeOnlyActiveField = phase.getDeclaredField("onlyShowActivatedSplits"); bladeOnlyActiveField.setAccessible(true); } catch (Exception ignored) {}

            Class<?> split = Class.forName("blade.addon.utils.dungeon.Split");
            splitStarted = split.getMethod("started");
            splitEnded   = split.getMethod("ended");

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
        cachedFmt = null;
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
            DataStore.saveSplits();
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
        try {
            float sx    = ((Number) bladeGetX.invoke(bladeComponent)).floatValue();
            float sy    = ((Number) bladeGetY.invoke(bladeComponent)).floatValue();
            float scale = ((Number) bladeGetScale.invoke(bladeComponent)).floatValue();
            var pose = g.pose();
            pose.pushMatrix();
            pose.translate(sx, sy + bladeLinesCache * lineH * scale);
            pose.scale(scale, scale);
            int timeW = mc.font.width(cachedFmt);
            g.drawString(mc.font, "Est Run",  0,              0, COLOR_LABEL, true);
            g.drawString(mc.font, cachedFmt,  HUD_WIDTH - timeW, 0, COLOR_VALUE, true);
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

    public static void onWorldLoad() {
        LOG.info("[DungeonSplits] onWorldLoad: runActive={} pendingFloor={}", runActive, pendingFloor);
        if (runActive) endRun();
        runActive    = false;
        currentFloor = null;
        activeSplits = null;
        splitIdx     = -1;
    }
}
