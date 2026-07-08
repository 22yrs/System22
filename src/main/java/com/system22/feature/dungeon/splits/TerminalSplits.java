package com.system22.feature.dungeon.splits;

import com.system22.data.DataStore;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import java.util.regex.Matcher;

public class TerminalSplits {

    private static final int TICK_MS  = 50;
    public  static final int HUD_W    = 160;
    private static final int LINE_H   = 10;

    private static final int COLOR_SECTION  = 0xFFFFAA00;
    private static final int COLOR_REAL     = 0xFF55FF55;
    private static final int COLOR_LIVE     = 0xFFFFFF55;
    private static final int COLOR_PAREN    = 0xFF555555;
    private static final int COLOR_TICK     = 0xFFAAAAAA;
    private static final int COLOR_LABEL    = 0xFF55FFFF;
    private static final int COLOR_INACTIVE = 0xFF444444;

    private static final String[] SEC_NAMES = {"S1", "S2", "S3", "S4"};

    private static final String MAXOR_LINE = "[BOSS] Maxor: WELL! WELL! WELL! LOOK WHO'S HERE!";
    private static final String CORE_LINE  = "The Core entrance is opening";

    private static String  pendingFloor         = null;
    private static String  currentFloor         = null;

    private static boolean bossActive           = false;
    private static boolean terminalPhaseStarted = false;
    private static boolean terminalsEnded       = false;

    private static volatile int globalTick      = 0;

    private static int currentSection           = -1;

    private static final long[]    secStartMs   = new long[4];
    private static final long[]    secEndMs     = new long[4];
    private static final int[]     secStartTick = new int[4];
    private static final int[]     secEndTick   = new int[4];
    private static final boolean[] secDone      = new boolean[4];
    private static final boolean[] secStarted   = new boolean[4];

    private static boolean awaitingGate   = false;
    private static boolean gateFiredEarly = false;

    private static long    cachedEstRealMs = 0;
    private static int     cachedEstTicks  = 0;
    private static boolean cachedEstValid  = false;

    public static boolean isInPhase1() {
        return currentSection == 0;
    }

    public static int getCurrentSection() { return currentSection; }

    public static long getCompletedSectionMs(int idx) {
        if (idx < 0 || idx >= 4 || !secDone[idx]) return -1;
        return secEndMs[idx] - secStartMs[idx];
    }

    public static long getSectionElapsedMs(int idx) {
        if (idx < 0 || idx >= 4 || !secStarted[idx] || secStartMs[idx] < 0) return -1;
        if (secDone[idx]) return secEndMs[idx] - secStartMs[idx];
        return System.currentTimeMillis() - secStartMs[idx];
    }

    public static boolean isSectionStarted(int idx) { return idx >= 0 && idx < 4 && secStarted[idx]; }
    public static boolean isSectionDone(int idx)    { return idx >= 0 && idx < 4 && secDone[idx]; }

    /** Server-tick time (ms) for a section: completed length, live count-up, or -1 if not started. */
    public static long getSectionTickMs(int idx) {
        if (idx < 0 || idx >= 4 || !secStarted[idx] || secStartTick[idx] < 0) return -1;
        int ticks = secDone[idx] ? (secEndTick[idx] - secStartTick[idx]) : (globalTick - secStartTick[idx]);
        return Math.max(0, ticks) * (long) TICK_MS;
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

    private static boolean shouldDisplay() {
        return switch (DataStore.settings.terminalSplitsMode) {
            case 0 -> bossActive;
            case 1 -> terminalPhaseStarted;
            case 2 -> currentSection >= 0;
            default -> false;
        };
    }

    public static void onChatMessage(String raw) {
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

        int c = -1, t = -1;
        Matcher m = TerminalPatterns.TERMINAL_PAT.matcher(msg);
        if (m.find()) { c = Integer.parseInt(m.group(1)); t = Integer.parseInt(m.group(2)); }

        if (c < 0) {
            m = TerminalPatterns.DEVICE_PAT.matcher(msg);
            if (m.find()) { c = Integer.parseInt(m.group(1)); t = Integer.parseInt(m.group(2)); }
        }

        if (c < 0) {
            m = TerminalPatterns.LEVER_PAT.matcher(msg);
            if (m.find()) { c = Integer.parseInt(m.group(1)); t = Integer.parseInt(m.group(2)); }
        }

        if (c < 0) return;

        if (currentSection == -1) {
            startSection(0);
        } else if (!secDone[currentSection] && c >= t && currentSection < 3) {
            if (gateFiredEarly) {
                advanceSection();
            } else if (!awaitingGate) {
                awaitingGate = true;
            }
        }
    }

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

    public static void onServerTick() {
        if (bossActive) globalTick++;
    }

    public static void renderForEdit(GuiGraphics g, Minecraft mc) {
        renderAt(g, mc, DataStore.termSplitX, DataStore.termSplitY, DataStore.termSplitScale, true);
    }

    public static int previewWidth()  { return HUD_W; }
    public static int previewHeight() { return 6 * LINE_H; }

    private static void renderAt(GuiGraphics g, Minecraft mc,
                                  float x, float y, float scale, boolean editMode) {
        float s = Math.max(0.5f, Math.min(20.0f, scale));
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
