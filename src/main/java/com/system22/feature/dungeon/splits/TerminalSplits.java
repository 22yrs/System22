package com.system22.feature.dungeon.splits;

import com.system22.data.DataStore;
import com.system22.feature.dev.P3Sim;
import com.system22.feature.dungeon.map.DungeonState;
import com.system22.feature.dungeon.tracker.TrackerSplits;
import com.system22.util.ErrorReport;
import com.system22.util.ColorUtil;
import com.system22.util.GuiUtil;
import com.system22.util.PacketClock;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

import java.util.regex.Matcher;

public class TerminalSplits {

    private static final int TICK_MS  = 50;
    public  static final int HUD_W    = 160;
    private static final int LINE_H   = 10;


    private static final String[] SEC_NAMES = {"S1", "S2", "S3", "S4"};

    private static final String MAXOR_LINE = "[BOSS] Maxor: WELL! WELL! WELL! LOOK WHO'S HERE!";
    private static final String CORE_LINE  = "The Core entrance is opening";
    private static final String GATE_LINE  = "The gate has been destroyed";
    private static final long COPY_MS = 1000;
    public  static final String GOLDOR_LINE = "[BOSS] Goldor: Who dares trespass into my domain?";

    private static String  pendingFloor         = null;
    private static String  currentFloor         = null;

    private static volatile boolean bossActive = false;
    private static boolean terminalPhaseStarted = false;
    private static boolean terminalsEnded       = false;


    private static int currentSection           = -1;
    private static int lastMessageSection       = -1;

    private static final long[]    secStartMs   = new long[4];
    private static final long[]    secEndMs     = new long[4];
    private static final int[]     secStartTick = new int[4];
    private static final int[]     secEndTick   = new int[4];
    private static final boolean[] secDone      = new boolean[4];
    private static final boolean[] secStarted   = new boolean[4];

    private static boolean awaitingGate   = false;
    private static boolean gateFiredEarly = false;
    private static boolean simRun         = false;
    private static long    lastGateMs     = Long.MIN_VALUE / 2;
    private static long    lastDoneMs     = Long.MIN_VALUE / 2;
    private static int     chatDone, subDone, chatGates, subGates;

    private static long    cachedEstRealMs = 0;
    private static int     cachedEstTicks  = 0;
    private static long    cachedCurAvgMs  = 0;
    private static boolean cachedEstValid  = false;

    public static boolean isInPhase1() {
        return currentSection == 0;
    }

    public static int getCurrentSection() { return currentSection; }

    public static int lastMessageSection() { return lastMessageSection; }

    public static long getCompletedSectionMs(int idx) {
        if (idx < 0 || idx >= 4 || !secDone[idx]) return -1;
        return secEndMs[idx] - secStartMs[idx];
    }

    public static long getSectionElapsedMs(int idx) {
        if (idx < 0 || idx >= 4 || !secStarted[idx] || secStartMs[idx] < 0) return -1;
        if (secDone[idx]) return secEndMs[idx] - secStartMs[idx];
        return PacketClock.ms() - secStartMs[idx];
    }

    public static boolean isSectionStarted(int idx) { return idx >= 0 && idx < 4 && secStarted[idx]; }
    public static boolean isSectionDone(int idx)    { return idx >= 0 && idx < 4 && secDone[idx]; }

    public static long getSectionTickMs(int idx) {
        if (idx < 0 || idx >= 4 || !secStarted[idx] || secStartTick[idx] < 0) return -1;
        int ticks = secDone[idx] ? (secEndTick[idx] - secStartTick[idx]) : (PacketClock.ticks() - secStartTick[idx]);
        return Math.max(0, ticks) * (long) TICK_MS;
    }

    public static void register() {
        HudElementRegistry.attachElementBefore(VanillaHudElements.SLEEP, Identifier.fromNamespaceAndPath("system22", "terminal_splits"), ErrorReport.hud("E761", "Terminal Splits HUD", (g, delta) -> {
            if (!DataStore.settings.terminalSplits) return;
            if (!shouldDisplay()) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.gui.hud.isHidden()) return;
            renderAt(g, mc,
                DataStore.terminalSplitsHud.x, DataStore.terminalSplitsHud.y, DataStore.terminalSplitsHud.scale, false);
        }));
    }

    private static boolean shouldDisplay() {
        return switch (DataStore.settings.terminalSplitsMode) {
            case 0 -> bossActive;
            case 1 -> bossActive && !terminalsEnded;
            case 2 -> terminalPhaseStarted && !terminalsEnded;
            case 3 -> terminalPhaseStarted;
            default -> {
                ErrorReport.alert("E1305", "Terminal Splits", "terminalSplitsMode=" + DataStore.settings.terminalSplitsMode + " is not a display window 0-3, HUD hidden");
                yield false;
            }
        };
    }

    public static void onChatMessage(String raw) {
        if (!DataStore.settings.terminalSplits && !DataStore.settings.dungeonSplits
                && !DataStore.settings.simonSaysProgress && !DataStore.settings.simonSaysChatAnnounce
                && !DataStore.settings.positionalAlerts && !DataStore.settings.tracker) return;
        if (!bossActive && raw.indexOf("Catacombs") < 0 && raw.indexOf("[BOSS]") < 0) return;
        String msg = ColorUtil.stripColors(raw);

        if (msg.contains("The Catacombs, Floor")) {
            pendingFloor = DungeonState.parseFloorKey(msg);
            if (pendingFloor == null && msg.indexOf(": ") < 0 && !DungeonState.onAlpha())
                ErrorReport.alert("E1306", "Terminal Splits", "floor not read from line=" + msg);
            return;
        }

        if (msg.contains(MAXOR_LINE)) {
            String f = pendingFloor != null ? pendingFloor : DungeonState.sidebarFloorKey();
            if ("F7".equals(f) || "M7".equals(f)) {
                currentFloor = f;
                pendingFloor = null;
                startBoss();
            } else if (!P3Sim.onSimServer() && !DungeonState.onAlpha()) {
                ErrorReport.alert("E1332", "Terminal Splits", "Maxor's entry line came but the floor is " + f + " (entry line and sidebar), terminal sections not started");
            }
            return;
        }

        if (!bossActive && msg.contains(GOLDOR_LINE) && P3Sim.isActive()) {
            currentFloor = "F7";
            pendingFloor = null;
            startBoss();
            simRun = true;
        }

        if (!bossActive) return;

        if (msg.contains(GOLDOR_LINE)) {
            terminalPhaseStarted = true;
            if (currentSection == -1) startSection(0);
            return;
        }

        if (msg.contains(CORE_LINE)) {
            if (!terminalsEnded) {
                if (currentSection < 3)
                    ErrorReport.alert("E1322", "Terminal Splits", "terminals ended in " + (currentSection < 0 ? "no section" : SEC_NAMES[currentSection])
                            + " awaitingGate=" + awaitingGate + " gateFiredEarly=" + gateFiredEarly + " floor=" + currentFloor
                            + " doneLines chat=" + chatDone + " sub=" + subDone + " gates chat=" + chatGates + " sub=" + subGates);
                if (currentSection >= 0 && !secDone[currentSection]) endSection(currentSection);
                terminalsEnded = true;
                saveAverages();
            }
            return;
        }

        if (!terminalPhaseStarted || terminalsEnded) return;

        if (msg.contains(GATE_LINE)) onGate(true);
        else onProgress(msg, true);
    }

    public static void onSubtitle(String raw) {
        if (!DataStore.settings.terminalSplits && !DataStore.settings.dungeonSplits
                && !DataStore.settings.simonSaysProgress && !DataStore.settings.simonSaysChatAnnounce
                && !DataStore.settings.positionalAlerts && !DataStore.settings.tracker) return;
        if (!terminalPhaseStarted || terminalsEnded) return;
        String text = ColorUtil.stripColors(raw);
        if (text.contains(GATE_LINE)) onGate(false);
        else onProgress(text, false);
    }

    private static void onGate(boolean chat) {
        if (chat) chatGates++; else subGates++;
        if (currentSection < 0 || currentSection >= 3) return;
        long now = PacketClock.ms();
        if (now - lastGateMs < COPY_MS) return;
        lastGateMs = now;
        if (awaitingGate) advanceSection();
        else gateFiredEarly = true;
    }

    private static void onProgress(String msg, boolean chat) {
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

        if (c >= t) {
            if (chat) chatDone++; else subDone++;
            long now = PacketClock.ms();
            if (now - lastDoneMs < COPY_MS) return;
            lastDoneMs = now;
        }

        lastMessageSection = Math.max(0, currentSection);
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

    private static void startBoss() {
        bossActive           = true;
        terminalPhaseStarted = false;
        terminalsEnded       = false;
        currentSection       = -1;
        lastMessageSection   = -1;
        awaitingGate         = false;
        gateFiredEarly       = false;
        simRun               = false;
        cachedEstValid       = false;
        resetCopies();
        for (int i = 0; i < 4; i++) {
            secStartMs[i] = secEndMs[i] = -1;
            secStartTick[i] = secEndTick[i] = -1;
            secDone[i]    = false;
            secStarted[i] = false;
        }
    }

    private static void resetCopies() {
        lastGateMs = lastDoneMs = Long.MIN_VALUE / 2;
        chatDone = subDone = chatGates = subGates = 0;
    }

    private static void startSection(int idx) {
        if (idx < 0 || idx >= 4) return;
        currentSection    = idx;
        secStartMs[idx]   = PacketClock.ms();
        secStartTick[idx] = PacketClock.ticks();
        secDone[idx]      = false;
        secStarted[idx]   = true;
        updateEstCache();
    }

    private static void endSection(int idx) {
        if (idx < 0 || idx >= 4 || !secStarted[idx]) return;
        secEndMs[idx]   = PacketClock.ms();
        secEndTick[idx] = PacketClock.ticks();
        secDone[idx]    = true;
        if (DataStore.settings.terminalSplits || DataStore.settings.dungeonSplits)
            DungeonSplits.announce(currentFloor, SEC_NAMES[idx], secEndMs[idx] - secStartMs[idx],
                    (long) (secEndTick[idx] - secStartTick[idx]) * TICK_MS,
                    DataStore.settings.terminalSplitsAnnounce, DataStore.settings.terminalSplitsAnnouncePb);
        if (secEndMs[idx] < secStartMs[idx] || secEndTick[idx] < secStartTick[idx])
            ErrorReport.alert("E1307", "Terminal Splits", "section=" + SEC_NAMES[idx] + " clock went backwards startMs=" + secStartMs[idx]
                    + " endMs=" + secEndMs[idx] + " startTick=" + secStartTick[idx] + " endTick=" + secEndTick[idx]);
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
        if (simRun) return;
        if (currentFloor == null) return;
        var s = DataStore.settings;
        if (!s.terminalSplits && !s.dungeonSplits && !s.simonSaysProgress && !s.simonSaysChatAnnounce && !s.positionalAlerts) return;
        if (DungeonState.noSave()) {
            StringBuilder secs = new StringBuilder();
            for (int i = 0; i < 4; i++)
                if (secDone[i] && secStartTick[i] >= 0 && secEndTick[i] > secStartTick[i])
                    secs.append(secs.length() > 0 ? ", " : "").append(SEC_NAMES[i]).append(' ').append(secEndMs[i] - secStartMs[i]).append("ms");
            ErrorReport.alpha("E1016", "Terminal Splits", "section averages and personal bests not saved: floor=" + currentFloor + " " + secs);
            return;
        }
        for (int i = 0; i < 4; i++) {
            if (secDone[i] && secStartTick[i] >= 0 && secEndTick[i] > secStartTick[i]) {
                int  ticks  = secEndTick[i] - secStartTick[i];
                long realMs = secEndMs[i]   - secStartMs[i];
                DataStore.addTerminalAverage(currentFloor, SEC_NAMES[i], ticks, realMs);
                DataStore.updateSplitPB(currentFloor, SEC_NAMES[i], realMs, (long) ticks * TICK_MS);
            }
        }
        DataStore.saveSubSplits();
        DataStore.saveSplitPBs();
    }

    private static void updateEstCache() {
        if (currentFloor == null) { cachedEstValid = false; return; }
        long    estRealMs = 0;
        long    estTicks  = 0;
        long    curAvgMs  = 0;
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
                    if (i == currentSection) curAvgMs = avgRealMs;
                }
            }
        }
        cachedEstValid  = hasData;
        cachedEstRealMs = estRealMs;
        cachedEstTicks  = (int) estTicks;
        cachedCurAvgMs  = curAvgMs;
    }

    public static void onDisconnect() { onWorldLoad(); }

    public static void onWorldLoad() {
        bossActive           = false;
        terminalPhaseStarted = false;
        terminalsEnded       = false;
        currentSection       = -1;
        lastMessageSection   = -1;
        currentFloor         = null;
        awaitingGate         = false;
        gateFiredEarly       = false;
        simRun               = false;
        cachedEstValid       = false;
        resetCopies();
        for (int i = 0; i < 4; i++) {
            secStartMs[i] = secEndMs[i] = -1;
            secStartTick[i] = secEndTick[i] = -1;
            secDone[i]    = false;
            secStarted[i] = false;
        }
    }

    public static void renderForEdit(GuiGraphicsExtractor g, Minecraft mc) {
        renderAt(g, mc, DataStore.terminalSplitsHud.x, DataStore.terminalSplitsHud.y, DataStore.terminalSplitsHud.scale, true);
    }

    private static final long[] FAKE_REAL_MS = {12_500, 9_800, 10_200, 11_100};
    private static final long[] FAKE_TICK_MS = {11_900, 9_400,  9_900, 10_800};

    public static int previewWidth()  { return HUD_W; }
    public static int previewHeight() { return (DataStore.settings.terminalSplitsShowEst ? 6 : 5) * LINE_H; }

    private static void renderAt(GuiGraphicsExtractor g, Minecraft mc,
                                  float x, float y, float scale, boolean editMode) {
        float s = GuiUtil.clampScale(scale);
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(s, s);

        long[] fakeRealMs = FAKE_REAL_MS;
        long[] fakeTickMs = FAKE_TICK_MS;

        int row = 0;

        for (int i = 0; i < 4; i++) {
            boolean done    = editMode || secDone[i];
            boolean active  = !editMode && !secDone[i] && currentSection == i && secStarted[i];
            boolean started = editMode || secStarted[i];

            g.text(mc.font, SEC_NAMES[i], 0, row * LINE_H, DungeonSplits.splitNameColor(SEC_NAMES[i]), true);

            long realMs = 0, tickMs = 0;
            if (editMode) {
                realMs = fakeRealMs[i];
                tickMs = fakeTickMs[i];
            } else if (started) {
                if (done) {
                    realMs = secEndMs[i] - secStartMs[i];
                    tickMs = (long) (secEndTick[i] - secStartTick[i]) * TICK_MS;
                } else {
                    realMs = PacketClock.ms() - secStartMs[i];
                    tickMs = (long) Math.max(0, PacketClock.ticks() - secStartTick[i]) * TICK_MS;
                }
            }

            int state = !started ? 2 : active ? 1 : 0;
            drawTimes(g, mc, realMs, tickMs, row * LINE_H, state);
            row++;
        }

        long sumRealMs = 0;
        long sumTickMs = 0;
        boolean anyData = editMode;
        boolean liveSum = false;

        if (!editMode) {
            for (int i = 0; i < 4; i++) {
                if (!secStarted[i]) break;
                anyData = true;
                if (secDone[i]) {
                    sumRealMs += secEndMs[i] - secStartMs[i];
                    sumTickMs += (long) (secEndTick[i] - secStartTick[i]) * TICK_MS;
                } else {
                    sumRealMs += PacketClock.ms() - secStartMs[i];
                    sumTickMs += (long) Math.max(0, PacketClock.ticks() - secStartTick[i]) * TICK_MS;
                    liveSum   = true;
                    break;
                }
            }
        }

        g.text(mc.font, "Terminal Time", 0, row * LINE_H, DungeonSplits.splitNameColor("Terminal Time"), true);
        if (editMode) {
            drawTimes(g, mc, 43_600, 42_000, row * LINE_H, 0);
        } else if (anyData) {
            drawTimes(g, mc, sumRealMs, sumTickMs, row * LINE_H, liveSum ? 1 : 0);
        }
        row++;

        if ((editMode || !terminalsEnded) && DataStore.settings.terminalSplitsShowEst) {
            g.text(mc.font, "Pace", 0, row * LINE_H, DungeonSplits.splitNameColor("Estimated Terminal Time"), true);
            if (editMode) {
                drawTimes(g, mc, 46_000, 45_000, row * LINE_H, 0);
            } else if (cachedEstValid) {
                int  c    = currentSection;
                long over = c >= 0 && secStarted[c] && !secDone[c] ? Math.max(0, PacketClock.ms() - secStartMs[c] - cachedCurAvgMs) : 0;
                long pace = cachedEstRealMs + over;
                if (pace < sumRealMs)
                    ErrorReport.alert("E1319", "Terminal Splits", "pace=" + pace + "ms is under the live terminal time=" + sumRealMs + "ms section=" + c);
                drawTimes(g, mc, pace, (long) cachedEstTicks * TICK_MS + over, row * LINE_H, 0);
            }
        }

        pose.popMatrix();
    }

    private static final int ROW_CACHE = 8;
    private static final long[]   rcReal    = new long[ROW_CACHE];
    private static final long[]   rcTick    = new long[ROW_CACHE];
    private static final int[]    rcFlags   = new int[ROW_CACHE];
    private static final String[] rcRealStr = new String[ROW_CACHE];
    private static final String[] rcSecStr  = new String[ROW_CACHE];
    private static final int[]    rcRealW   = new int[ROW_CACHE];
    private static final int[]    rcSecW    = new int[ROW_CACHE];

    private static void drawTimes(GuiGraphicsExtractor g, Minecraft mc,
                                  long realMs, long tickMs, int y, int state) {
        var s = DataStore.settings;
        boolean inactive = state == 2;
        boolean showSecond = s.splitsShowSecond;
        int idx = Math.floorDiv(y, LINE_H);
        int flags = (inactive ? 1 : 0) | (showSecond ? 2 : 0) | (s.splitsTickType << 2);

        String realStr;
        String secStr = null;
        int realW;
        int secW = 0;

        if (idx >= 0 && idx < ROW_CACHE) {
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

        int realColor  = state == 0 ? s.splitsRealCompleted
                : state == 1 ? s.splitsRealOngoing
                : s.splitsRealInactive;

        if (showSecond) {
            int secColor  = state == 0 ? s.splitsTickCompleted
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
}
