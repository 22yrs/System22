package com.system22.feature.dungeon;

import com.system22.data.DataStore;
import com.system22.util.ChatUtil;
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

    /** Set to true to print detection events to chat — flip to false once tracking is confirmed. */
    public static boolean DEBUG = true;

    // ── Chat trigger keys ─────────────────────────────────────────────────────
    /** Maxor's first line — marks the start of the boss phase for display-mode purposes. */
    private static final String MAXOR_LINE = "[BOSS] Maxor: WELL! WELL! WELL! LOOK WHO'S HERE!";
    /** Core entrance line — ends S4 and saves averages. */
    private static final String CORE_LINE  = "The Core entrance is opening";

    // Mirrors TerminalTracker's patterns exactly — no prefix requirement, case-insensitive,
    // so they work regardless of rank prefix (e.g. "[MVP+] Name activated a terminal! (1/5)").
    private static final Pattern TERMINAL_PAT = Pattern.compile(
        "activated a terminal.*\\((\\d+)/(\\d+)\\)", Pattern.CASE_INSENSITIVE);
    private static final Pattern DEVICE_PAT   = Pattern.compile(
        "completed a device.*\\((\\d+)/(\\d+)\\)",   Pattern.CASE_INSENSITIVE);
    private static final Pattern LEVER_PAT    = Pattern.compile(
        "activated a lever.*\\((\\d+)/(\\d+)\\)",    Pattern.CASE_INSENSITIVE);

    // ── Run state ─────────────────────────────────────────────────────────────
    private static String  pendingFloor      = null;
    private static String  currentFloor      = null;

    /** True once Maxor's line fires for F7/M7 — stays true until world load. */
    private static boolean bossActive        = false;
    /** True once the Goldor / terminal phase starts — stays true until world load. */
    private static boolean terminalPhaseStarted = false;
    /** True once "Core entrance is opening" fires — prevents double-end. */
    private static boolean terminalsEnded    = false;

    /**
     * Server-tick counter — incremented by {@link com.system22.mixin.ServerTickMixin} each time
     * a {@code ClientboundPingPacket} arrives (one per Hypixel server tick).
     * Only ticks up while the boss phase is active.
     */
    private static volatile int globalTick   = 0;

    /** Currently active section index (0–3). -1 = no section started yet. */
    private static int     currentSection    = -1;

    /** Last terminal/device/lever count seen — tracked per-section for debug only. */
    private static int lastCompleted = 0;
    private static int lastTotal     = 0;

    // Per-section timing arrays (index 0–3 → S1–S4)
    private static final long[]    secStartMs   = new long[4];
    private static final long[]    secEndMs     = new long[4];
    private static final int[]     secStartTick = new int[4];
    private static final int[]     secEndTick   = new int[4];
    private static final boolean[] secDone      = new boolean[4];
    private static final boolean[] secStarted   = new boolean[4];

    // ── Gate state ────────────────────────────────────────────────────────────
    /** True when c>=t has been reached but the gate subtitle hasn't fired yet. */
    private static boolean awaitingGate   = false;
    /** True when the gate subtitle fired before c>=t — wait for c>=t to advance. */
    private static boolean gateFiredEarly = false;

    // ── Est Term cache ────────────────────────────────────────────────────────
    // Snapshot computed once per section boundary in startSection().
    // Completed sections → actual times; active + remaining → stored averages.
    // Never recalculated mid-section, so the number is static between boundaries.
    private static long    cachedEstRealMs = 0;
    private static int     cachedEstTicks  = 0;
    private static boolean cachedEstValid  = false;

    // ── Registration ──────────────────────────────────────────────────────────

    public static void register() {
        // Server-tick counting is handled by ServerTickMixin — no Fabric event needed here.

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
            case 0 -> bossActive;                          // Entire Boss
            case 1 -> terminalPhaseStarted;                // Terminals Only (from Goldor phase start)
            case 2 -> currentSection >= 0;                 // Terminals to End (from first terminal)
            default -> false;
        };
    }

    // ── Chat handler ─────────────────────────────────────────────────────────

    public static void onChatMessage(String raw) {
        if (!DataStore.settings.terminalSplits) return;
        String msg = raw.trim();

        // ── Floor entrance (F7/M7 only) ───────────────────────────────────────
        if (msg.contains("The Catacombs, Floor")) {
            pendingFloor = parseFloor(msg);
            return;
        }

        // ── Boss start: Maxor's first line ────────────────────────────────────
        if (msg.contains(MAXOR_LINE)) {
            if ("F7".equals(pendingFloor) || "M7".equals(pendingFloor)) {
                currentFloor = pendingFloor;
                pendingFloor = null;
                startBoss();
            }
            return;
        }

        if (!bossActive) return;

        // ── Goldor phase start + S1 begin ────────────────────────────────────
        // Goldor's entrance line starts both the HUD visibility and the S1 clock.
        if (msg.contains("[BOSS] Goldor: Who dares trespass into my domain?")) {
            terminalPhaseStarted = true;
            if (currentSection == -1) startSection(0);
            if (DEBUG) ChatUtil.msg("§8[TS] §7Goldor entered — S1 started");
            return;
        }

        // ── Core entrance: S4 ends + averages saved ───────────────────────────
        if (msg.contains(CORE_LINE)) {
            if (!terminalsEnded) {
                String sLabel = currentSection >= 0 ? "S" + (currentSection + 1) : "?";
                if (currentSection >= 0 && !secDone[currentSection]) {
                    endSection(currentSection);
                }
                terminalsEnded = true;
                saveAverages();
                if (DEBUG) ChatUtil.msg("§8[TS] §cCore open §7— " + sLabel + " ended, averages saved");
            }
            return;
        }

        // ── Terminal / device / lever progress ────────────────────────────────
        // Gated on terminalPhaseStarted (Goldor's entrance line).
        if (!terminalPhaseStarted || terminalsEnded) return;

        // Try each pattern in the same order as TerminalTracker, tracking type for debug
        String type = null;
        int c = -1, t = -1;
        Matcher m;

        m = TERMINAL_PAT.matcher(msg);
        if (m.find()) { type = "Terminal"; c = Integer.parseInt(m.group(1)); t = Integer.parseInt(m.group(2)); }

        if (type == null) {
            m = DEVICE_PAT.matcher(msg);
            if (m.find()) { type = "Device"; c = Integer.parseInt(m.group(1)); t = Integer.parseInt(m.group(2)); }
        }

        if (type == null) {
            m = LEVER_PAT.matcher(msg);
            if (m.find()) { type = "Lever"; c = Integer.parseInt(m.group(1)); t = Integer.parseInt(m.group(2)); }
        }

        if (type == null) return; // no match

        // ── Section boundary detection ────────────────────────────────────────
        if (currentSection == -1) {
            // Safety fallback — Goldor's line should have started S1 already
            startSection(0);
            if (DEBUG) ChatUtil.msg("§8[TS] §aS1 started via first terminal");
        } else if (!secDone[currentSection] && c >= t && currentSection < 3) {
            // All tasks in this section complete — advance only once both conditions met:
            // (a) c >= t  AND  (b) gate subtitle has fired
            if (gateFiredEarly) {
                // Gate already blew before max count — advance immediately
                if (DEBUG) ChatUtil.msg("§8[TS] §a" + c + "/" + t
                        + " reached, gate was early — advancing");
                advanceSection();
            } else if (!awaitingGate) {
                // Gate hasn't fired yet — wait for the subtitle
                awaitingGate = true;
                if (DEBUG) ChatUtil.msg("§8[TS] §e" + c + "/" + t
                        + " — waiting for gate");
            }
        }

        // ── Debug: show what was detected and the current progress ────────────
        if (DEBUG) {
            String sLabel = "S" + (currentSection + 1);
            String color  = type.equals("Terminal") ? "§b"
                          : type.equals("Device")   ? "§f"
                          :                           "§c"; // Lever
            String line   = "§8[TS] " + color + type + " §7" + c + "/" + t + " §8(" + sLabel + ")";
            if (c >= t && currentSection < 3) line += " §e— waiting for gate";
            ChatUtil.msg(line);
        }

        lastCompleted = c;
        lastTotal     = t;
    }

    // ── Subtitle handler ──────────────────────────────────────────────────────
    // Called by GuiTitleMixin.onSetSubtitle when a subtitle fires during the terminal phase.

    public static void onSubtitle(String text) {
        if (!terminalPhaseStarted || terminalsEnded) return;
        if (currentSection < 0 || currentSection >= 3) return; // S4 has no gate
        if (!text.contains("The gate has been destroyed")) return;
        if (DEBUG) ChatUtil.msg("§8[TS] §dGate subtitle — awaiting=" + awaitingGate);
        if (awaitingGate) {
            // Max count already reached — advance now
            advanceSection();
        } else {
            // Max count not reached yet — remember gate fired early
            gateFiredEarly = true;
            if (DEBUG) ChatUtil.msg("§8[TS] §dGate early — waiting for max count");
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
        globalTick             = 0;
        bossActive             = true;
        terminalPhaseStarted   = false;
        terminalsEnded         = false;
        currentSection         = -1;
        lastCompleted          = 0;
        lastTotal              = 0;
        awaitingGate           = false;
        gateFiredEarly         = false;
        cachedEstValid         = false;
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

    /** Ends the current section and starts the next. Resets gate flags. */
    private static void advanceSection() {
        if (currentSection < 0 || currentSection >= 3) return;
        int from = currentSection;
        if (!secDone[from]) endSection(from);
        awaitingGate   = false;
        gateFiredEarly = false;
        startSection(from + 1);
        lastCompleted  = 0;
        lastTotal      = 0;
        if (DEBUG) ChatUtil.msg("§8[TS] §aS" + (from + 1) + " → S" + (from + 2));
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

    /**
     * Recomputes the Est Term snapshot at the start of each section.
     * Completed sections contribute their actual times; all other sections
     * contribute their stored averages (or nothing if no average exists yet).
     * Called from startSection() — never recomputed mid-section.
     */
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

    public static void onWorldLoad() {
        bossActive           = false;
        terminalPhaseStarted = false;
        terminalsEnded       = false;
        currentSection       = -1;
        globalTick           = 0;
        lastCompleted        = 0;
        lastTotal            = 0;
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

    /**
     * Called by {@link com.system22.mixin.ServerTickMixin} on every
     * {@code ClientboundPingPacket} (= one Hypixel server tick).
     * Increments the global tick counter while the boss phase is active.
     *
     * <p>Called from the Netty IO thread — counter is {@code volatile} to ensure
     * the game thread always reads the latest value.</p>
     */
    public static void onServerTick() {
        if (bossActive) globalTick++;
    }

    // ── Edit preview ──────────────────────────────────────────────────────────

    public static void renderForEdit(GuiGraphics g, Minecraft mc) {
        renderAt(g, mc, DataStore.termSplitX, DataStore.termSplitY, DataStore.termSplitScale, true);
    }

    public static int previewWidth()  { return HUD_W; }
    public static int previewHeight() { return 6 * LINE_H; } // S1–S4 + Terminal Time + Est Term

    // ── Rendering ─────────────────────────────────────────────────────────────

    private static void renderAt(GuiGraphics g, Minecraft mc,
                                  float x, float y, float scale, boolean editMode) {
        float s = Math.max(0.5f, Math.min(3.0f, scale));
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(s, s);

        // Fake data for the edit-mode preview
        long[] fakeRealMs = {12_500, 9_800, 10_200, 11_100};
        int[]  fakeTicks  = {  238,    196,    204,    222 };

        int row = 0;

        // ── S1–S4 rows ───────────────────────────────────────────────────────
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

        // ── Terminal Time — running total of all started/done sections ────────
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
                        break; // only sum up to (and including) the active section
                    }
                }
            }

            g.drawString(mc.font, "Terminal Time", 0, row * LINE_H, COLOR_LABEL, true);
            if (editMode) {
                drawTime(g, mc, 43_600, 860, HUD_W, row * LINE_H, false);
            } else if (anyData) {
                drawTime(g, mc, sumRealMs, (int) sumTicks, HUD_W, row * LINE_H, liveSum);
            }
            row++;
        }

        // ── Est Terminal Time — static snapshot from section boundaries ───────
        // Hidden once the run is finished — Terminal Time already shows the final total.
        boolean runFinished = !editMode && terminalsEnded;
        if (!runFinished) {
            g.drawString(mc.font, "Est Term", 0, row * LINE_H, COLOR_LABEL, true);
            if (editMode) {
                drawTime(g, mc, 46_000, 900, HUD_W, row * LINE_H, false);
            } else if (cachedEstValid) {
                drawTime(g, mc, cachedEstRealMs, cachedEstTicks, HUD_W, row * LINE_H, false);
            }
        }

        pose.popMatrix();
    }

    /**
     * Draws a time right-aligned within {@code rightEdge} pixels.
     * Format: {@code 12.50s (11.80s)} — real time then tick time in parens.
     */
    private static void drawTime(GuiGraphics g, Minecraft mc,
                                  long realMs, int ticks,
                                  int rightEdge, int y, boolean live) {
        String realStr = String.format("%.2fs", realMs / 1000.0);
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
