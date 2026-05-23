package com.system22.feature.dungeon.puzzles;

import com.system22.data.DataStore;
import com.system22.feature.dungeon.splits.TerminalSplits;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

public class SimonSaysProgressDisplay {

    @SuppressWarnings("deprecation")
    public static void register() {
        HudRenderCallback.EVENT.register((g, delta) -> {
            if (!DataStore.settings.simonSaysProgress) return;
            if (!TerminalSplits.isInPhase1()) return; // only during S1
            if (SimonSaysTracker.isPlayerInSSRange()) return; // doing SS yourself — chat handles it
            Minecraft mc = Minecraft.getInstance();
            if (mc.options.hideGui) return;
            if (SimonSaysTracker.isCompletedDisplayActive()) {
                renderAt(g, mc, "SS Completed",
                    DataStore.simonProgressX, DataStore.simonProgressY, DataStore.simonProgressScale,
                    DataStore.settings.ssProgressCompletedColor);
                return;
            }
            if (SimonSaysTracker.isResetDisplayActive()) {
                renderAt(g, mc, "SS RESET!",
                    DataStore.simonProgressX, DataStore.simonProgressY, DataStore.simonProgressScale,
                    DataStore.settings.ssProgressResetColor);
                return;
            }
            int total = SimonSaysTracker.getSolutionTotal();
            if (total <= 0) return;
            renderAt(g, mc, "SS at " + total + "/5",
                DataStore.simonProgressX, DataStore.simonProgressY, DataStore.simonProgressScale,
                DataStore.settings.ssProgressProgressColor);
        });
    }

    public static void renderForEdit(GuiGraphics g, Minecraft mc) {
        renderAt(g, mc, "SS at 3/5",
            DataStore.simonProgressX, DataStore.simonProgressY, DataStore.simonProgressScale,
            DataStore.settings.ssProgressProgressColor);
    }

    public static int previewWidth(Minecraft mc) {
        return mc.font.width("SS at 3/5");
    }

    private static void renderAt(GuiGraphics g, Minecraft mc, String text, float x, float y, float scale, int color) {
        float s = Math.max(0.5f, Math.min(3.0f, scale));
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(s, s);
        g.drawString(mc.font, Component.literal(text), 0, 0, color, true);
        pose.popMatrix();
    }
}
