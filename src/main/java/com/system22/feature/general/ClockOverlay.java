package com.system22.feature.general;

import com.system22.data.DataStore;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public class ClockOverlay {

    private static final DateTimeFormatter FMT_12 = DateTimeFormatter.ofPattern("h:mm:ss a");
    private static final DateTimeFormatter FMT_24 = DateTimeFormatter.ofPattern("HH:mm:ss");

    @SuppressWarnings("deprecation")
    public static void register() {
        HudRenderCallback.EVENT.register((g, delta) -> {
            if (!DataStore.settings.clockDisplay) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.options.hideGui) return;
            renderAt(g, mc, DataStore.clockX, DataStore.clockY, DataStore.clockScale);
        });
    }

    public static void renderForEdit(GuiGraphics g, Minecraft mc) {
        renderAt(g, mc, DataStore.clockX, DataStore.clockY, DataStore.clockScale);
    }

    private static void renderAt(GuiGraphics g, Minecraft mc, float x, float y, float scale) {
        float s = Math.max(0.5f, Math.min(3.0f, scale));
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(s, s);
        g.drawString(mc.font, timeStr(), 0, 0, DataStore.settings.clockColor, true);
        pose.popMatrix();
    }

    private static String timeStr() {
        return LocalTime.now().format(DataStore.settings.clock24Hour ? FMT_24 : FMT_12);
    }

    public static int baseWidth(Minecraft mc) {
        return mc.font.width(DataStore.settings.clock24Hour ? "00:00:00" : "12:00:00 PM");
    }

    public static int baseHeight(Minecraft mc) {
        return mc.font.lineHeight;
    }
}
