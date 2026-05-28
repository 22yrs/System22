package com.system22.feature.dungeon.puzzles;

import com.system22.data.DataStore;
import com.system22.feature.dungeon.splits.TerminalSplits;
import com.system22.util.GuiUtil;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

public class SimonSaysProgressDisplay {

    @SuppressWarnings("deprecation")
    public static void register() {
        HudRenderCallback.EVENT.register((g, delta) -> {
            if (!DataStore.settings.simonSaysProgress) return;
            if (!TerminalSplits.isInPhase1()) return;
            if (SimonSaysTracker.isPlayerInSSRange()) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.options.hideGui) return;
            if (SimonSaysTracker.isCompletedDisplayActive()) {
                if (!DataStore.settings.ssProgressShowCompleted) return;
                renderAt(g, mc, formatCompleted(),
                    DataStore.simonProgressX, DataStore.simonProgressY, DataStore.simonProgressScale,
                    DataStore.settings.ssProgressCompletedColor);
                return;
            }
            if (SimonSaysTracker.isResetDisplayActive()) {
                if (!DataStore.settings.ssProgressShowReset) return;
                renderAt(g, mc, formatReset(),
                    DataStore.simonProgressX, DataStore.simonProgressY, DataStore.simonProgressScale,
                    DataStore.settings.ssProgressResetColor);
                return;
            }
            if (!DataStore.settings.ssProgressShowProgress) return;
            int total = SimonSaysTracker.getSolutionTotal();
            if (total <= 0) return;
            renderAt(g, mc, formatProgress(total),
                DataStore.simonProgressX, DataStore.simonProgressY, DataStore.simonProgressScale,
                DataStore.settings.ssProgressProgressColor);
        });
    }

    public static void renderForEdit(GuiGraphics g, Minecraft mc) {
        renderAt(g, mc, formatProgress(3),
            DataStore.simonProgressX, DataStore.simonProgressY, DataStore.simonProgressScale,
            DataStore.settings.ssProgressProgressColor);
    }

    public static int previewWidth(Minecraft mc) {
        return mc.font.width(formatProgress(3));
    }

    private static String formatProgress(int n) {
        String t = DataStore.settings.ssProgressProgressText;
        if (t == null || t.isEmpty()) t = "SS at (n)/5";
        return t.replace("(n)", Integer.toString(n));
    }

    private static String formatCompleted() {
        String t = DataStore.settings.ssProgressCompletedText;
        return (t == null || t.isEmpty()) ? "SS Completed" : t;
    }

    private static String formatReset() {
        String t = DataStore.settings.ssProgressResetText;
        return (t == null || t.isEmpty()) ? "SS RESET!" : t;
    }

    private static void renderAt(GuiGraphics g, Minecraft mc, String text, float x, float y, float scale, int color) {
        GuiUtil.drawScaled(g, mc, text, x, y, scale, color, true);
    }
}
