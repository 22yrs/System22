package com.system22.feature.dungeon.splits;

import com.system22.util.WallClock;
import com.system22.data.DataStore;
import com.system22.feature.dev.P3Sim;
import com.system22.feature.dungeon.CoreTimes;
import com.system22.util.ErrorReport;
import com.system22.util.ColorUtil;
import com.system22.util.GuiUtil;
import com.system22.util.SoundUtil;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class TerminalTracker {

    public  static boolean   inGoldorPhase = false;
    private static int       curProgress   = 0;
    private static int       maxProgress   = 7;
    private static Component display       = null;
    private static boolean   active        = false;
    private static long      phaseDoneAt   = -1L;
    private static boolean   coreOpen      = false;

    private static final int TERMINAL = 0, DEVICE = 1, LEVER = 2, GATE = 3, BREAK_GATE = 4, PHASE_DONE = 5, CORE = 6;
    private static final String  DEFAULT_COUNT = "(<current>/<max>)";
    private static final Pattern COUNT_TAGS    = Pattern.compile("<current>|<max>");

    public static void register() {
        HudElementRegistry.attachElementBefore(VanillaHudElements.SLEEP, Identifier.fromNamespaceAndPath("system22", "terminal_tracker"), ErrorReport.hud("E762", "Terminal Tracker HUD", (g, delta) -> {
            if (!DataStore.settings.terminalTracker) return;
            if (!active) return;
            if (phaseDoneAt > 0 && WallClock.ms() - phaseDoneAt > 3000) {
                active = false;
                phaseDoneAt = -1L;
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            if (coreOpen && mc.player != null && CoreTimes.inCore(mc.player)) {
                active   = false;
                coreOpen = false;
                return;
            }
            if (mc.gui.hud.isHidden()) return;
            renderAt(g, mc, display, DataStore.terminalTrackerHud.x, DataStore.terminalTrackerHud.y, DataStore.terminalTrackerHud.scale * (coreOpen ? 2 : 1));
        }));
    }

    public static void renderForEdit(GuiGraphicsExtractor g, Minecraft mc) {
        renderAt(g, mc, preview(), DataStore.terminalTrackerHud.x, DataStore.terminalTrackerHud.y, DataStore.terminalTrackerHud.scale);
    }

    public static int previewWidth(Minecraft mc) {
        return mc.font.width(preview());
    }

    private static Component preview() {
        return display != null ? display : progress(TERMINAL, 5, 7);
    }

    private static void renderAt(GuiGraphicsExtractor g, Minecraft mc, Component text, float x, float y, float scale) {
        if (text == null) return;
        GuiUtil.drawScaledComponent(g, mc, text, x, y, scale, true);
    }

    public static void onChatMessage(String raw) {
        if (!DataStore.settings.terminalTracker) return;
        boolean sim = P3Sim.isActive();
        if (!inGoldorPhase && !sim && raw.indexOf("[BOSS]") < 0 && raw.indexOf("entrance") < 0) return;
        String msg = ColorUtil.stripColors(raw);
        if (msg.contains("[BOSS] Storm: I should have known that I stood no chance")
         || (sim && (msg.contains(TerminalSplits.GOLDOR_LINE) || msg.startsWith("Starting S")))) {
            inGoldorPhase = true;
            resetState();
            return;
        }

        if (msg.contains("The Core entrance is opening") || (sim && msg.startsWith("P3 Complete"))) {
            if (sim && !inGoldorPhase) ErrorReport.check("E1330", "Terminal Tracker", "P3 sim core line with no Starting S line before it, line=" + msg);
            inGoldorPhase = false;
            phaseDoneAt   = -1L;
            var p = Minecraft.getInstance().player;
            if (p != null && CoreTimes.inCore(p)) {
                active   = false;
                coreOpen = false;
                return;
            }
            display       = label(CORE);
            active        = true;
            coreOpen      = true;
            if (DataStore.settings.terminalTrackerCoreSound) playCoreSound();
            return;
        }

        if (coreOpen && msg.contains("[BOSS] Goldor: ....")) {
            var p = Minecraft.getInstance().player;
            ErrorReport.check("E1329", "Terminal Tracker", "Core Open! still showing at Goldor's death, you were never seen in the core box"
                    + (p == null ? "" : String.format(Locale.US, " at %.1f %.1f %.1f", p.getX(), p.getY(), p.getZ())));
            active   = false;
            coreOpen = false;
            return;
        }

        if (!inGoldorPhase) return;

        handleProgressLine(msg);
    }

    public static void onSubtitle(String raw) {
        if (!DataStore.settings.terminalTracker) return;
        if (!inGoldorPhase) return;
        String text = ColorUtil.stripColors(raw);
        if (text.contains("The gate will open in")) {
            if (curProgress >= maxProgress) {
                display      = label(BREAK_GATE);
                active       = true;
                phaseDoneAt  = -1L;
            }
            return;
        }
        if (text.contains("The gate has been destroyed")) {
            if (curProgress >= maxProgress) {
                phaseDone();
            } else {
                display     = progress(GATE, curProgress, maxProgress);
                phaseDoneAt = -1L;
            }
            active = true;
            return;
        }
        handleProgressLine(text);
    }

    public static void onDisconnect() { onWorldLoad(); }

    public static void onWorldLoad() {
        inGoldorPhase = false;
        resetState();
    }

    private static void resetState() {
        curProgress  = 0;
        maxProgress  = 7;
        active       = false;
        display      = null;
        phaseDoneAt  = -1L;
        coreOpen     = false;
    }

    private static final Pattern[] PROGRESS_PATS = { TerminalPatterns.TERMINAL_PAT, TerminalPatterns.DEVICE_PAT, TerminalPatterns.LEVER_PAT };

    private static void handleProgressLine(String text) {
        if (text.indexOf('/') < 0) return;
        for (int i = 0; i < PROGRESS_PATS.length; i++) {
            Matcher m = PROGRESS_PATS[i].matcher(text);
            if (!m.find()) continue;
            int cur = Integer.parseInt(m.group(1));
            int max = Integer.parseInt(m.group(2));
            if (cur == curProgress && max == maxProgress) return;
            if (cur > max || max <= 0) ErrorReport.alert("E1313", "Terminal Tracker", "impossible progress " + cur + "/" + max + " in line=" + text);
            curProgress  = cur;
            maxProgress  = max;
            if (cur >= max) {
                phaseDone();
            } else {
                display     = progress(i, cur, max);
                phaseDoneAt = -1L;
            }
            active = true;
            return;
        }
    }

    private static void phaseDone() {
        display     = label(PHASE_DONE);
        phaseDoneAt = WallClock.ms();
        if (DataStore.settings.terminalTrackerPhaseDoneSound) playPhaseDoneSound();
    }

    public static void playPhaseDoneSound() {
        var s = DataStore.settings;
        ErrorReport.run("E788", "Terminal Tracker Phase Done Sound", () -> SoundUtil.play(s.terminalTrackerPhaseDoneSoundId,
                s.terminalTrackerPhaseDoneVolume, s.terminalTrackerPhaseDonePitch, SoundEvents.NOTE_BLOCK_PLING.value()));
    }

    public static void playCoreSound() {
        var s = DataStore.settings;
        int reps  = Math.max(1, Math.min(10, s.terminalTrackerCoreRepeats));
        float gap = Math.max(0.05f, Math.min(2.0f, s.terminalTrackerCoreRepeatDelay));
        ErrorReport.run("E786", "Terminal Tracker Core Sound", () -> SoundUtil.playRepeated(s.terminalTrackerCoreSoundId,
                s.terminalTrackerCoreVolume, s.terminalTrackerCorePitch, reps, (long) (gap * 1000f), SoundEvents.NOTE_BLOCK_BIT.value()));
    }

    private static MutableComponent label(int k) {
        var s = DataStore.settings;
        return switch (k) {
            case TERMINAL   -> styled(or(s.terminalTrackerTerminalText,  "Terminal"),       s.terminalTrackerTerminalColor,  false);
            case DEVICE     -> styled(or(s.terminalTrackerDeviceText,    "Device"),         s.terminalTrackerDeviceColor,    false);
            case LEVER      -> styled(or(s.terminalTrackerLeverText,     "Lever"),          s.terminalTrackerLeverColor,     false);
            case GATE       -> styled(or(s.terminalTrackerGateText,      "Gate Destroyed"), s.terminalTrackerGateColor,      false);
            case BREAK_GATE -> styled(or(s.terminalTrackerBreakGateText, "Break Gate"),     s.terminalTrackerBreakGateColor, true);
            case PHASE_DONE -> styled(or(s.terminalTrackerPhaseDoneText, "Phase Done!"),    s.terminalTrackerPhaseDoneColor, true);
            default         -> styled(or(s.terminalTrackerCoreText,      "Core Open!"),     s.terminalTrackerCoreColor,      true);
        };
    }

    private static Component progress(int k, int cur, int max) {
        var s = DataStore.settings;
        String f = or(s.terminalTrackerCountText, DEFAULT_COUNT);
        int base = s.terminalTrackerCountColor;
        boolean prog = s.terminalTrackerCountProgressColors;
        boolean done = cur >= max;
        MutableComponent out = label(k).append(styled(" ", base, false));
        Matcher m = COUNT_TAGS.matcher(f);
        int last = 0;
        while (m.find()) {
            if (m.start() > last) out.append(styled(f.substring(last, m.start()), base, false));
            boolean isCur = m.group().equals("<current>");
            int color = !prog ? base : done ? 0xFFAA00 : isCur ? numberColor(cur, max) : 0x55FF55;
            out.append(styled(Integer.toString(isCur ? cur : max), color, prog && done));
            last = m.end();
        }
        if (last == 0) ErrorReport.logOnce("E1331", "Terminal Tracker", "count format has no <current> or <max>, format=" + f);
        if (last < f.length()) out.append(styled(f.substring(last), base, false));
        return out;
    }

    private static int numberColor(int cur, int max) {
        if (cur == 6 || (cur == 7 && max == 8)) return 0x55FF55;
        if (cur >= 3) return 0xFFFF55;
        if (cur >= 1) return 0xFF5555;
        return 0xFFFFFF;
    }

    private static MutableComponent styled(String t, int color, boolean bold) {
        return Component.literal(t).withStyle(st -> st.withColor(color & 0xFFFFFF).withBold(bold));
    }

    private static String or(String t, String fallback) {
        return t == null || t.isEmpty() ? fallback : t;
    }
}
