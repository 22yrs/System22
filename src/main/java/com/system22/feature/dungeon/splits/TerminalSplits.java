package com.system22.feature.dungeon.splits;

import com.system22.data.DataStore;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Terminal Splits — tracks the 4 terminal gate sections (S1–S4) in F7/M7.
 * Completely independent of DungeonSplits; shares phase state with TerminalTracker.
 *
 * <p><b>Phase start:</b> Goldor's entrance line — starts both HUD visibility and S1 clock.</p>
 *
 * <p><b>Section boundaries:</b> S1–S3 each end when (a) all tasks reach max count AND
 * (b) "The gate has been destroyed" subtitle fires.  Either condition can arrive first;
 * the later one triggers the advance.  S4 ends on Core opening (no gate).</p>
 *
 * <p><b>Display modes</b> (terminalSplitsMode):
 * <ul>
 *   <li>0 — Entire Boss: visible from Maxor's first line until world load</li>
 *   <li>1 — Terminals Only: visible from Goldor phase start until world load</li>
 *   <li>2 — Terminals to End: visible from S1 start until world load</li>
 * </ul>
 * All modes stay visible until world load (not hidden on Core opening).</p>
 */
public class TerminalSplits {

    // ── Constants ─────────────────────────────────────────────────────────────
    private static final int TICK_MS  = 50;  // 20 TPS — 1 tick = 50 ms
    public  static final int HUD_W    = 160;
    private static final int LINE_H   = 10;

    // Colors matching Blade's defaults
    private static final int COLOR_SECTION  = 0xFFFFAA00; // orange  — S1/S2/S3/S4 label
    private static final int COLOR_REAL     = 0xFF55FF55; // green   — real time (done)
    private static final int COLOR_LIVE     = 0xFFFFFF55; // yellow  — real time (live/active)
    private static final int COLOR_PAREN    = 0xFF555555; // dark gray — parentheses
    private static final int COLOR_TICK     = 0xFFAAAAAA; // gray    — tick time
    private static final int COLOR_LABEL    = 0xFF55FFFF; // aqua    — Terminal Time / Est Term labels
    private static final int COLOR_INACTIVE = 0xFF444444; // dim     — not yet started

    private static final String[] SEC_NAMES = {"S1", "S2", "S3", "S4"};

    // ── Chat trigger keys ─────────────────────────────────────────────────────
    private static final String MAXOR_LINE = "[BOSS] Maxor: WELL! WELL! WELL! LOOK WHO'S HERE!";
    private static final String CORE_LINE  = "The Core entrance is opening";

    private static final Pattern TERMINAL_PAT = Pattern.compile(
        "activated a terminal.*\\((\\d+)/(\\d+)\\)", Pattern.CASE_INSENSITIVE);
    private static final Pattern DEVICE_PAT   = Pattern.compile(
        "completed a device.*\\((\\d+)/(\\d+)\\)",   Pattern.CASE_INSENSITIVE);
    private static final Pattern LEVER_PAT    = Pattern.compile(
        "activated a lever.*\\((\\d+)/(\\d+)\\)",    Pattern.CASE_INSENSITIVE);

    // ── Run state ─────────────────────────────────────────────────────────────
    private static String  pendingFloor         = null;
    private static String  currentFloor         = null;

    private static boolean bossActive           = false;
    private static boolean terminalPhaseStarted = false;
    private static boolean terminalsEnded       = false;

    /**
     * Server-tick counter — incremented by {@link com.system22.mixin.ServerTickMixin} each time
     * a {@code ClientboundPingPacket} arrives (one per Hypixel server tick).
     * Only ticks up while the boss phase is active.
     */
    private static volatile int globalTick      = 0;

    private static int currentSection           = -1;

    // Per-section timing arrays (index 0–3 → S1–S4)
    private static final long[]    secStartMs   = new long[4];
    private static final long[]    secEndMs     = new long[4];
    private static final int[]     secStartTick = new int[4];
    private static final int[]     secEndTick   = new int[4];
    private static final boolean[] secDone      = new boolean[4];
    private static final boolean[] secStarted   = new boolean[4];

    // ── Gate state ────────────────────────────────────────────────────────────
    private static boolean awaitingGate   = false;
    private static boolean gateFiredEarly = false;

    // ── Est Term cache ────────────────────────────────────────────────────────
    private static long    cachedEstRealMs = 0;
    private static int     cachedEstTicks  = 0;
    private static boolean cachedEstValid  = false;

    // ── Registration ──────────────────────────────────────────────────────────

    /** Dev-only: forces isInPhase1() to true for testing. Toggled by /simp1. */
    public static boolean simP1Override = false;

    /** True while the run is inside phase 1 (S1) — terminal/device tracking active, gate not yet broken. */
    public static boolean isInPhase1() {
        return simP1Override || currentSection == 0;
    }

    /** Current section index 0..3 (S1..S4), or -1 if not in terminals phase. */
    public static int getCurrentSection() { return currentSection; }

    /** Completed section real-time ms (0..3 → S1..S4), or -1 if not done. */
    public static long getCompletedSectionMs(int idx) {
        if (idx < 0 || idx >= 4 || !secDone[idx]) return -1;
        return secEndMs[idx] - secStartMs[idx];
    }

    /** Live elapsed ms for the current section (start → now), or -1 if not started. */
    public static long getSectionElapsedMs(int idx) {
        if (idx < 0 || idx >= 4 || !secStarted[idx] || secStartMs[idx] < 0) return -1;
        if (secDone[idx]) return secEndMs[idx] - secStartMs[idx];
        return System.currentTimeMillis() - secStartMs[idx];
    }

    public static void register() {
        HudRenderCallback.EVENT.register((g, delta) -> {
            if (!DataStore.settings.terminalSplits) return;
            if (!shouldDisplay()) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.options.hideGui) return;
            renderAt(g, mc,
                DataStore.termSplitX, DataStore.termSplitY, DataStore.termSplitScale, false);
        });
    }

    // ── Display visibility ────────────────────────────────────────────────────

    private static boolean shouldDisplay() {
        return switch (DataStore.settings.terminalSplitsMode) {
            case 0 -> bossActive;
            case 1 -> terminalPhaseStarted;
            case 2 -> currentSection >= 0;
            default -> false;
        };
    }

    // ── Chat handler ──────────────────────────────────────────────────────────

    public static void onChatMessage(String raw) {
        // Phase tracking runs regardless of the HUD setting — other features
        // (e.g. SimonSaysTracker) depend on isInPhase1(). The HUD render is
        // already gated by the setting in its own callback.
        String msg = raw.trim();

        if (msg.contains("The Catacombs, Floor")) {
            pendingFloor = parseFloor(msg);
            return;
        }

        if (msg.contains(MAXOR_LINE)) {
            if ("F7".equals(pendingFloor) || "M7".equals(pendingFloor)) {
                currentFloor = pendingFloor;
                pendingFloor = null;
                startBoss();
            }
            return;
        }

        if (!bossActive) return;

        if (msg.contains("[BOSS] Goldor: Who dares trespass into my domain?")) {
            terminalPhaseStarted = true;
            if (currentSection == -1) startSection(0);
            return;
        }

        if (msg.contains(CORE_LINE)) {
            if (!terminalsEnded) {
                if (currentSection >= 0 && !secDone[currentSection]) endSection(currentSection);
                terminalsEnded = true;
                saveAverages();
            }
            return;
        }

        if (!terminalPhaseStarted || terminalsEnded) return;

        // Match terminal / device / lever — first hit wins
        int c = -1, t = -1;
        Matcher m = TERMINAL_PAT.matcher(msg);
        if (m.find()) { c = Integer.parseInt(m.group(1)); t = Integer.parseInt(m.group(2)); }

        if (c < 0) {
            m = DEVICE_PAT.matcher(msg);
            if (m.find()) { c = Integer.parseInt(m.group(1)); t = Integer.parseInt(m.group(2)); }
        }

        if (c < 0) {
            m = LEVER_PAT.matcher(msg);
            if (m.find()) { c = Integer.parseInt(m.group(1)); t = Integer.parseInt(m.group(2)); }
        }

        if (c < 0) return;

        if (currentSection == -1) {
            startSection(0); // safety fallback — Goldor's line should have started S1
        } else if (!secDone[currentSection] && c >= t && currentSection < 3) {
            if (gateFiredEarly) {
                advanceSection();
            } else if (!awaitingGate) {
                awaitingGate = true;
            }
        }
    }

    // ── Subtitle handler ──────────────────────────────────────────────────────

    public static void onSubtitle(String text) {
        if (!terminalPhaseStarted || terminalsEnded) return;
        if (currentSection < 0 || currentSection >= 3) return;
        if (!text.contains("The gate has been destroyed")) return;
        if (awaitingGate) {
            advanceSection();
        } else {
            gateFiredEarly = true;
        }
    }

    // ── Floor parsing ─────────────────────────────────────────────────────────

    private static String parseFloor(String msg) {
        boolean master = msg.contains("Master Mode") || msg.contains("MM ");
        String p = master ? "M" : "F";
        if (msg.contains("Floor VII")) return p + "7";
        if (msg.contains("Floor VI"))  return p + "6";
        if (msg.contains("Floor V"))   return p + "5";
        if (msg.contains("Floor IV"))  return p + "4";
        if (msg.contains("Floor III")) return p + "3";
        if (msg.contains("Floor II"))  return p + "2";
        if (msg.contains("Floor I"))   return p + "1";
        return null;
    }

    // ── Section lifecycle ─────────────────────────────────────────────────────

    private static void startBoss() {
        globalTick           = 0;
        bossActive           = true;
        terminalPhaseStarted = false;
        terminalsEnded       = false;
        currentSection       = -1;
        awaitingGate         = false;
        gateFiredEarly       = false;
        cachedEstValid       = false;
        for (int i = 0; i < 4; i++) {
            secStartMs[i] = secEndMs[i] = -1;
            secStartTick[i] = secEndTick[i] = -1;
            secDone[i]    = false;
            secStarted[i] = false;
        }
    }

    private static void startSection(int idx) {
        if (idx < 0 || idx >= 4) return;
        currentSection    = idx;
        secStartMs[idx]   = System.currentTimeMillis();
        secStartTick[idx] = globalTick;
        secDone[idx]      = false;
        secStarted[idx]   = true;
        updateEstCache();
    }

    private static void endSection(int idx) {
        if (idx < 0 || idx >= 4 || !secStarted[idx]) return;
        secEndMs[idx]   = System.currentTimeMillis();
        secEndTick[idx] = globalTick;
        secDone[idx]    = true;
    }

    private static void advanceSection() {
        if (currentSection < 0 || currentSection >= 3) return;
        int from = currentSection;
        if (!secDone[from]) endSection(from);
        awaitingGate   = false;
        gateFiredEarly = false;
        startSection(from + 1);
    }

    private static void saveAverages() {
        if (currentFloor == null) return;
        for (int i = 0; i < 4; i++) {
            if (secDone[i] && secStartTick[i] >= 0 && secEndTick[i] > secStartTick[i]) {
                int  ticks  = secEndTick[i] - secStartTick[i];
                long realMs = secEndMs[i]   - secStartMs[i];
                DataStore.addTerminalAverage(currentFloor, SEC_NAMES[i], ticks, realMs);
            }
        }
        DataStore.saveTerminalSplits();
    }

    private static void updateEstCache() {
        if (currentFloor == null) { cachedEstValid = false; return; }
        long    estRealMs = 0;
        long    estTicks  = 0;
        boolean hasData   = false;
        for (int i = 0; i < 4; i++) {
            if (secDone[i]) {
                estRealMs += secEndMs[i]   - secStartMs[i];
                estTicks  += secEndTick[i] - secStartTick[i];
                hasData = true;
            } else {
                long avgRealMs = DataStore.getTerminalAverageRealMs(currentFloor, SEC_NAMES[i]);
                long avgLagMs  = DataStore.getTerminalAverageLagMs(currentFloor, SEC_NAMES[i]);
                if (avgRealMs > 0) {
                    estRealMs += avgRealMs;
                    estTicks  += (avgRealMs - avgLagMs) / TICK_MS;
                    hasData = true;
                }
            }
        }
        cachedEstValid  = hasData;
        cachedEstRealMs = estRealMs;
        cachedEstTicks  = (int) estTicks;
    }

    // ── World load reset ──────────────────────────────────────────────────────

    public static void onDisconnect() { onWorldLoad(); }

    public static void onWorldLoad() {
        bossActive           = false;
        terminalPhaseStarted = false;
        terminalsEnded       = false;
        currentSection       = -1;
        globalTick           = 0;
        currentFloor         = null;
        awaitingGate         = false;
        gateFiredEarly       = false;
        cachedEstValid       = false;
        for (int i = 0; i < 4; i++) {
            secStartMs[i] = secEndMs[i] = -1;
            secStartTick[i] = secEndTick[i] = -1;
            secDone[i]    = false;
            secStarted[i] = false;
        }
    }

    // ── Server tick ───────────────────────────────────────────────────────────

    public static void onServerTick() {
        if (bossActive) globalTick++;
    }

    // ── Edit preview ──────────────────────────────────────────────────────────

    public static void renderForEdit(GuiGraphics g, Minecraft mc) {
        renderAt(g, mc, DataStore.termSplitX, DataStore.termSplitY, DataStore.termSplitScale, true);
    }

    public static int previewWidth()  { return HUD_W; }
    public static int previewHeight() { return 6 * LINE_H; }

    // ── Rendering ─────────────────────────────────────────────────────────────

    private static void renderAt(GuiGraphics g, Minecraft mc,
                                  float x, float y, float scale, boolean editMode) {
        float s = Math.max(0.5f, Math.min(3.0f, scale));
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(s, s);

        long[] fakeRealMs = {12_500, 9_800, 10_200, 11_100};
        int[]  fakeTicks  = {  238,    196,    204,    222 };

        int row = 0;

        for (int i = 0; i < 4; i++) {
            boolean done    = editMode || secDone[i];
            boolean active  = !editMode && !secDone[i] && currentSection == i && secStarted[i];
            boolean started = editMode || secStarted[i];

            if (!started) {
                g.drawString(mc.font, SEC_NAMES[i], 0, row * LINE_H, COLOR_INACTIVE, true);
                g.drawString(mc.font, "--",
                    mc.font.width(SEC_NAMES[i]) + 4, row * LINE_H, COLOR_INACTIVE, true);
            } else {
                long realMs;
                int  ticks;
                if (editMode) {
                    realMs = fakeRealMs[i];
                    ticks  = fakeTicks[i];
                } else if (done) {
                    realMs = secEndMs[i]   - secStartMs[i];
                    ticks  = secEndTick[i] - secStartTick[i];
                } else {
                    realMs = System.currentTimeMillis() - secStartMs[i];
                    ticks  = globalTick - secStartTick[i];
                }
                g.drawString(mc.font, SEC_NAMES[i], 0, row * LINE_H, COLOR_SECTION, true);
                drawTime(g, mc, realMs, ticks, HUD_W, row * LINE_H, active);
            }
            row++;
        }

        // Terminal Time — running total of all started/done sections
        {
            long sumRealMs = 0;
            long sumTicks  = 0;
            boolean anyData = editMode;
            boolean liveSum = false;

            if (!editMode) {
                for (int i = 0; i < 4; i++) {
                    if (!secStarted[i]) break;
                    anyData = true;
                    if (secDone[i]) {
                        sumRealMs += secEndMs[i]   - secStartMs[i];
                        sumTicks  += secEndTick[i] - secStartTick[i];
                    } else {
                        sumRealMs += System.currentTimeMillis() - secStartMs[i];
                        sumTicks  += globalTick - secStartTick[i];
                        liveSum   = true;
                        break;
                    }
                }
            }

            g.drawString(mc.font, "Total", 0, row * LINE_H, COLOR_LABEL, true);
            if (editMode) {
                drawTime(g, mc, 43_600, 860, HUD_W, row * LINE_H, false);
            } else if (anyData) {
                drawTime(g, mc, sumRealMs, (int) sumTicks, HUD_W, row * LINE_H, liveSum);
            }
            row++;
        }

        // Est Terminal Time — hidden once the run finishes
        if ((editMode || !terminalsEnded) && DataStore.settings.terminalSplitsShowEst) {
            g.drawString(mc.font, "Est Time", 0, row * LINE_H, COLOR_LABEL, true);
            if (editMode) {
                drawTime(g, mc, 46_000, 900, HUD_W, row * LINE_H, false);
            } else if (cachedEstValid) {
                drawTime(g, mc, cachedEstRealMs, cachedEstTicks, HUD_W, row * LINE_H, false);
            }
        }

        pose.popMatrix();
    }

    private static String formatRealTime(long ms) {
        if (ms < 60_000) return String.format("%.2fs", ms / 1000.0);
        long min = ms / 60_000;
        long sec = (ms % 60_000) / 1000;
        long cs  = (ms % 1000) / 10;
        return min + "m " + sec + "." + (cs < 10 ? "0" : "") + cs + "s";
    }

    private static void drawTime(GuiGraphics g, Minecraft mc,
                                  long realMs, int ticks,
                                  int rightEdge, int y, boolean live) {
        String realStr = formatRealTime(realMs);
        String tickStr = String.format("%.2fs", ticks * (double) TICK_MS / 1000.0);

        int cW = mc.font.width(")");
        int tW = mc.font.width(tickStr);
        int oW = mc.font.width("(");
        int sW = mc.font.width(" ");
        int rW = mc.font.width(realStr);

        int cx = rightEdge - cW;
        int tx = cx - tW;
        int ox = tx - oW;
        int sx = ox - sW;
        int rx = sx - rW;

        g.drawString(mc.font, realStr, rx, y, live ? COLOR_LIVE : COLOR_REAL, true);
        g.drawString(mc.font, " ",     sx, y, COLOR_PAREN, true);
        g.drawString(mc.font, "(",     ox, y, COLOR_PAREN, true);
        g.drawString(mc.font, tickStr, tx, y, COLOR_TICK,  true);
        g.drawString(mc.font, ")",     cx, y, COLOR_PAREN, true);
    }
}
