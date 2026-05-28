package com.system22.feature.dungeon.splits;

import com.system22.data.DataStore;
import com.system22.util.GuiUtil;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.sounds.SoundEvents;

import java.util.regex.Matcher;

public class TerminalTracker {

    public  static boolean inGoldorPhase = false;
    private static int     phase         = 0;
    private static int     curProgress   = 0;
    private static int     maxProgress   = 7;
    private static boolean awaitingGate  = false;
    private static String  displayText   = "";
    private static boolean active        = false;
    private static long    phaseDoneAt   = -1L;

    public static boolean isInGoldorPhase() {
        return inGoldorPhase;
    }

    @SuppressWarnings("deprecation")
    public static void register() {
        HudRenderCallback.EVENT.register((g, delta) -> {
            if (!DataStore.settings.terminalTracker) return;
            if (!active) return;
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
        GuiUtil.drawScaled(g, mc, displayText, x, y, scale, 0xFFFFFFFF, true);
    }

    public static void onChatMessage(String msg) {
        if (msg.contains("[BOSS] Storm: I should have known that I stood no chance")) {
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

    public static void onSubtitle(String text) {
        if (!inGoldorPhase) return;
        if (text.contains("The gate will open in")) {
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
        phase         = 0;
        curProgress   = 0;
        maxProgress   = 7;
        awaitingGate  = false;
        active        = false;
        displayText   = "";
        phaseDoneAt   = -1L;
    }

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

        m = TerminalPatterns.TERMINAL_PAT.matcher(text);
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

        m = TerminalPatterns.DEVICE_PAT.matcher(text);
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

        m = TerminalPatterns.LEVER_PAT.matcher(text);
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
