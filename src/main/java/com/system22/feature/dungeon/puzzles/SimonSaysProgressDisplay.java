package com.system22.feature.dungeon.puzzles;

import com.system22.data.DataStore;
import com.system22.feature.dungeon.splits.TerminalSplits;
import com.system22.util.ErrorReport;
import com.system22.util.GuiUtil;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

public class SimonSaysProgressDisplay {

    public static void register() {
        HudElementRegistry.attachElementBefore(VanillaHudElements.SLEEP, Identifier.fromNamespaceAndPath("system22", "simon_says_progress"), ErrorReport.hud("E758", "Simon Says Progress HUD", (g, delta) -> {
            if (!DataStore.settings.simonSaysProgress) return;
            if (!TerminalSplits.isInPhase1()) return;
            if (SimonSaysTracker.isPlayerInSSRange()) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.options.hideGui) return;
            if (SimonSaysTracker.isCompletedDisplayActive()) {
                if (!DataStore.settings.ssProgressShowCompleted) return;
                renderAt(g, mc, formatCompleted(),
                    DataStore.simonSaysProgressHud.x, DataStore.simonSaysProgressHud.y, DataStore.simonSaysProgressHud.scale,
                    DataStore.settings.ssProgressCompletedColor);
                return;
            }
            if (SimonSaysTracker.isResetDisplayActive()) {
                if (!DataStore.settings.ssProgressShowReset) return;
                renderAt(g, mc, formatReset(),
                    DataStore.simonSaysProgressHud.x, DataStore.simonSaysProgressHud.y, DataStore.simonSaysProgressHud.scale,
                    DataStore.settings.ssProgressResetColor);
                return;
            }
            if (!DataStore.settings.ssProgressShowProgress) return;
            int total = SimonSaysTracker.getSolutionTotal();
            if (total <= 0) return;
            renderAt(g, mc, formatProgress(total),
                DataStore.simonSaysProgressHud.x, DataStore.simonSaysProgressHud.y, DataStore.simonSaysProgressHud.scale,
                DataStore.settings.ssProgressProgressColor);
        }));
    }

    public static void renderForEdit(GuiGraphicsExtractor g, Minecraft mc) {
        renderAt(g, mc, formatProgress(3),
            DataStore.simonSaysProgressHud.x, DataStore.simonSaysProgressHud.y, DataStore.simonSaysProgressHud.scale,
            DataStore.settings.ssProgressProgressColor);
    }

    public static int previewWidth(Minecraft mc) {
        return mc.font.width(formatProgress(3));
    }

    private static String progressCache = "";
    private static String progressTemplate;
    private static int progressNumber = Integer.MIN_VALUE;
    private static int progressRounds;

    private static String formatProgress(int n) {
        String t = DataStore.settings.ssProgressProgressText;
        if (t == null || t.isEmpty()) t = "SS at <progress>/5";
        if (n != progressNumber || !t.equals(progressTemplate) || progressRounds != SimonSaysTracker.rounds()) {
            progressRounds = SimonSaysTracker.rounds();
            progressNumber = n;
            progressTemplate = t;
            progressCache = SimonSaysTracker.outOf(t.replace("<progress>", Integer.toString(n)));
        }
        return progressCache;
    }

    private static String formatCompleted() {
        String t = DataStore.settings.ssProgressCompletedText;
        return (t == null || t.isEmpty()) ? "SS Completed" : t;
    }

    private static String formatReset() {
        String t = DataStore.settings.ssProgressResetText;
        return (t == null || t.isEmpty()) ? "SS RESET!" : t;
    }

    private static void renderAt(GuiGraphicsExtractor g, Minecraft mc, String text, float x, float y, float scale, int color) {
        GuiUtil.drawScaled(g, mc, text, x, y, scale, color, true);
    }
}
