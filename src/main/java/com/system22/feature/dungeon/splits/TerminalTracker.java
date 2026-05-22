package com.system22.feature.dungeon.splits;

import com.system22.data.DataStore;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class TerminalTracker {

    // ── State (all static) ─────────────────────────────────────────────────
    public  static boolean inGoldorPhase = false;
    private static int     phase         = 0;
    private static int     curProgress   = 0;
    private static int     maxProgress   = 7;
    private static boolean awaitingGate  = false;
    private static String  displayText   = "";
    private static boolean active        = false;
    private static long    phaseDoneAt   = -1L;

    // ── Patterns ───────────────────────────────────────────────────────────
    private static final Pattern TERMINAL_PAT = Pattern.compile(
            "activated a terminal.*\\((\\d+)/(\\d+)\\)", Pattern.CASE_INSENSITIVE);
    private static final Pattern DEVICE_PAT   = Pattern.compile(
            "completed a device.*\\((\\d+)/(\\d+)\\)", Pattern.CASE_INSENSITIVE);
    private static final Pattern LEVER_PAT    = Pattern.compile(
            "activated a lever.*\\((\\d+)/(\\d+)\\)", Pattern.CASE_INSENSITIVE);

    // ── Public API ─────────────────────────────────────────────────────────

    public static boolean isInGoldorPhase() {
        return inGoldorPhase;
    }

    // ── Lifecycle ──────────────────────────────────────────────────────────

    @SuppressWarnings("deprecation")
    public static void register() {
        HudRenderCallback.EVENT.register((g, delta) -> {
            if (!DataStore.settings.terminalTracker) return;
            if (!active) return;
            // Auto-clear timed displays (Phase Done) after 3 seconds
            if (phaseDoneAt > 0 && System.currentTimeMillis() - phaseDoneAt > 3000) {
                active = false;
                phaseDoneAt = -1L;
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            if (mc.options.hideGui) return;
            renderAt(g, mc, DataStore.terminalX, DataStore.terminalY, DataStore.terminalScale);
        });
    }

    public static void renderForEdit(GuiGraphics g, Minecraft mc) {
        String preview = displayText.isEmpty()
                ? formatLabel("Terminal", 5, 7)
                : displayText;
        String saved = displayText;
        displayText = preview;
        renderAt(g, mc, DataStore.terminalX, DataStore.terminalY, DataStore.terminalScale);
        displayText = saved;
    }

    private static void renderAt(GuiGraphics g, Minecraft mc, float x, float y, float scale) {
        if (displayText.isEmpty()) return;
        float s = Math.max(0.5f, Math.min(3.0f, scale));
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(s, s);
        int textWidth = mc.font.width(Component.literal(displayText));
        g.drawString(mc.font, Component.literal(displayText), -textWidth / 2, 0, 0xFFFFFFFF, true);
        pose.popMatrix();
    }

    // ── Event handlers ─────────────────────────────────────────────────────

    public static void onChatMessage(String msg) {
        // Goldor phase start — triggered by Storm's death line (fires before terminals begin)
        if (msg.contains("[BOSS] Storm: I should have known that I stood no chance")) {
            inGoldorPhase = true;
            resetState();
            return;
        }

        // Phase done (core opening) — final phase, turn off title suppression
        if (msg.contains("The Core entrance is opening")) {
            inGoldorPhase = false;
            displayText   = "\u00a7a\u00a7lPhase Done!";
            active        = true;
            phaseDoneAt   = System.currentTimeMillis();
            playPling();
            return;
        }

        if (!inGoldorPhase) return;

        // Terminal / Device / Lever from chat
        handleProgressLine(msg);
    }

    public static void onSubtitle(String text) {
        if (!inGoldorPhase) return;
        // Gate messages arrive as subtitles (confirmed from Noam's implementation)
        if (text.contains("The gate will open in")) {
            // Only show Break Gate if phase is complete
            if (curProgress >= maxProgress) {
                awaitingGate = true;
                displayText  = labelColor("Break Gate") + "Break Gate";
                active       = true;
                phaseDoneAt  = -1L;
            }
            return;
        }
        if (text.contains("The gate has been destroyed")) {
            awaitingGate = false;
            if (curProgress >= maxProgress) {
                // Phase complete — treat gate destroyed as Phase Done
                displayText = "\u00a7a\u00a7lPhase Done!";
                phaseDoneAt = System.currentTimeMillis();
                playPling();
            } else {
                // Phase incomplete — show Gate Destroyed with progress
                displayText = formatLabel("Gate Destroyed", curProgress, maxProgress);
                phaseDoneAt = -1L;
            }
            active = true;
            return;
        }
        // Parse terminal/device/lever progress from subtitle text
        handleProgressLine(text);
    }

    public static void onDisconnect() { onWorldLoad(); }

    public static void onWorldLoad() {
        inGoldorPhase = false;
        phase         = 0;
        curProgress   = 0;
        maxProgress   = 7;
        awaitingGate  = false;
        active        = false;
        displayText   = "";
        phaseDoneAt   = -1L;
    }

    // ── Internal helpers ───────────────────────────────────────────────────

    private static void resetState() {
        phase        = 0;
        curProgress  = 0;
        maxProgress  = 7;
        awaitingGate = false;
        active       = false;
        displayText  = "";
        phaseDoneAt  = -1L;
    }

    private static void handleProgressLine(String text) {
        Matcher m;

        m = TERMINAL_PAT.matcher(text);
        if (m.find()) {
            int cur = Integer.parseInt(m.group(1));
            int max = Integer.parseInt(m.group(2));
            curProgress  = cur;
            maxProgress  = max;
            awaitingGate = false;
            if (cur >= max) {
                displayText = "\u00a7a\u00a7lPhase Done!";
                phaseDoneAt = System.currentTimeMillis();
                playPling();
            } else {
                displayText = formatLabel("Terminal", cur, max);
                phaseDoneAt = -1L;
            }
            active = true;
            return;
        }

        m = DEVICE_PAT.matcher(text);
        if (m.find()) {
            int cur = Integer.parseInt(m.group(1));
            int max = Integer.parseInt(m.group(2));
            curProgress  = cur;
            maxProgress  = max;
            awaitingGate = false;
            if (cur >= max) {
                displayText = "\u00a7a\u00a7lPhase Done!";
                phaseDoneAt = System.currentTimeMillis();
                playPling();
            } else {
                displayText = formatLabel("Device", cur, max);
                phaseDoneAt = -1L;
            }
            active = true;
            return;
        }

        m = LEVER_PAT.matcher(text);
        if (m.find()) {
            int cur = Integer.parseInt(m.group(1));
            int max = Integer.parseInt(m.group(2));
            curProgress  = cur;
            maxProgress  = max;
            awaitingGate = false;
            if (cur >= max) {
                displayText = "\u00a7a\u00a7lPhase Done!";
                phaseDoneAt = System.currentTimeMillis();
                playPling();
            } else {
                displayText = formatLabel("Lever", cur, max);
                phaseDoneAt = -1L;
            }
            active = true;
        }
    }

    private static void playPling() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 1.0f, 2.0f);
        }
    }

    // ── Color/format ───────────────────────────────────────────────────────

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
