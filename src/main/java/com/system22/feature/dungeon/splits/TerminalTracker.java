package com.system22.feature.dungeon.splits;

import com.system22.data.DataStore;
import com.system22.feature.dev.P3Sim;
import com.system22.util.ErrorReport;
import com.system22.util.ColorUtil;
import com.system22.util.GuiUtil;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class TerminalTracker {

    public  static boolean inGoldorPhase = false;
    private static int     curProgress   = 0;
    private static int     maxProgress   = 7;
    private static String  displayText   = "";
    private static boolean active        = false;
    private static long    phaseDoneAt   = -1L;

    public static void register() {
        HudElementRegistry.attachElementBefore(VanillaHudElements.SLEEP, Identifier.fromNamespaceAndPath("system22", "terminal_tracker"), ErrorReport.hud("E762", "Terminal Tracker HUD", (g, delta) -> {
            if (!DataStore.settings.terminalTracker) return;
            if (!active) return;
            if (phaseDoneAt > 0 && System.currentTimeMillis() - phaseDoneAt > 3000) {
                active = false;
                phaseDoneAt = -1L;
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            if (mc.options.hideGui) return;
            renderAt(g, mc, displayText, DataStore.terminalTrackerHud.x, DataStore.terminalTrackerHud.y, DataStore.terminalTrackerHud.scale);
        }));
    }

    public static void renderForEdit(GuiGraphicsExtractor g, Minecraft mc) {
        String preview = displayText.isEmpty()
                ? formatLabel("Terminal", 5, 7)
                : displayText;
        renderAt(g, mc, preview, DataStore.terminalTrackerHud.x, DataStore.terminalTrackerHud.y, DataStore.terminalTrackerHud.scale);
    }

    private static void renderAt(GuiGraphicsExtractor g, Minecraft mc, String text, float x, float y, float scale) {
        if (text.isEmpty()) return;
        GuiUtil.drawScaled(g, mc, text, x, y, scale, 0xFFFFFFFF, true);
    }

    public static void onChatMessage(String raw) {
        if (!DataStore.settings.terminalTracker) return;
        if (!inGoldorPhase && raw.indexOf("[BOSS]") < 0 && raw.indexOf("entrance") < 0) return;
        String msg = ColorUtil.stripColors(raw);
        if (msg.contains("[BOSS] Storm: I should have known that I stood no chance")
         || (msg.contains(TerminalSplits.GOLDOR_LINE) && P3Sim.isActive())) {
            inGoldorPhase = true;
            resetState();
            return;
        }

        if (msg.contains("The Core entrance is opening")) {
            inGoldorPhase = false;
            displayText   = "\u00a7a\u00a7lPhase Done!";
            active        = true;
            phaseDoneAt   = System.currentTimeMillis();
            playPling();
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
                displayText  = labelColor("Break Gate") + "Break Gate";
                active       = true;
                phaseDoneAt  = -1L;
            }
            return;
        }
        if (text.contains("The gate has been destroyed")) {
            if (curProgress >= maxProgress) {
                displayText = "\u00a7a\u00a7lPhase Done!";
                phaseDoneAt = System.currentTimeMillis();
                playPling();
            } else {
                displayText = formatLabel("Gate Destroyed", curProgress, maxProgress);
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
        curProgress   = 0;
        maxProgress   = 7;
        active        = false;
        displayText   = "";
        phaseDoneAt   = -1L;
    }

    private static void resetState() {
        curProgress  = 0;
        maxProgress  = 7;
        active       = false;
        displayText  = "";
        phaseDoneAt  = -1L;
    }

    private static final Pattern[] PROGRESS_PATS  = { TerminalPatterns.TERMINAL_PAT, TerminalPatterns.DEVICE_PAT, TerminalPatterns.LEVER_PAT };
    private static final String[]  PROGRESS_LABELS = { "Terminal", "Device", "Lever" };

    private static void handleProgressLine(String text) {
        for (int i = 0; i < PROGRESS_PATS.length; i++) {
            Matcher m = PROGRESS_PATS[i].matcher(text);
            if (!m.find()) continue;
            int cur = Integer.parseInt(m.group(1));
            int max = Integer.parseInt(m.group(2));
            if (cur > max || max <= 0) ErrorReport.alert("E1313", "Terminal Tracker", "impossible progress " + cur + "/" + max + " in line=" + text);
            curProgress  = cur;
            maxProgress  = max;
            if (cur >= max) {
                displayText = "\u00a7a\u00a7lPhase Done!";
                phaseDoneAt = System.currentTimeMillis();
                playPling();
            } else {
                displayText = formatLabel(PROGRESS_LABELS[i], cur, max);
                phaseDoneAt = -1L;
            }
            active = true;
            return;
        }
    }

    private static void playPling() {
        if (!DataStore.settings.terminalTracker) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 1.0f, 2.0f);
        }
    }

    private static String labelColor(String label) {
        return switch (label) {
            case "Terminal"       -> "\u00a7b";
            case "Device"         -> "\u00a7f";
            case "Lever"          -> "\u00a7c";
            case "Gate Destroyed" -> "\u00a7c";
            case "Break Gate"     -> "\u00a75\u00a7l";
            default               -> "\u00a7f";
        };
    }

    private static String numberColor(int cur, int max) {
        if (cur >= max)              return "\u00a76\u00a7l";
        if (cur == 7 && max == 8)   return "\u00a7a";
        if (cur == 6)                return "\u00a7a";
        if (cur >= 3)                return "\u00a7e";
        if (cur >= 1)                return "\u00a7c";
        return "\u00a7f";
    }

    private static String formatLabel(String label, int cur, int max) {
        String lc = labelColor(label);
        if (cur >= max)
            return lc + label + " \u00a7f(\u00a76\u00a7l" + cur + "/" + max + "\u00a7f)";
        String nc = numberColor(cur, max);
        return lc + label + " \u00a7f(" + nc + cur + "\u00a7f/\u00a7a" + max + "\u00a7f)";
    }
}
