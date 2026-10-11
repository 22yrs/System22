package com.system22.feature.general;

import com.system22.data.DataStore;
import com.system22.util.ErrorReport;
import com.system22.util.GuiUtil;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public class ClockOverlay {

    private static final DateTimeFormatter FMT_12 = DateTimeFormatter.ofPattern("h:mm:ss a");
    private static final DateTimeFormatter FMT_24 = DateTimeFormatter.ofPattern("HH:mm:ss");

    public static void register() {
        HudElementRegistry.attachElementBefore(VanillaHudElements.SLEEP, Identifier.fromNamespaceAndPath("system22", "clock_overlay"), ErrorReport.hud("E765", "Clock Overlay HUD", (g, delta) -> {
            if (!DataStore.settings.clockDisplay) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.options.hideGui) return;
            if (DataStore.clockHud.x >= g.guiWidth() || DataStore.clockHud.y >= g.guiHeight())
                ErrorReport.alert("E1507", "Clock Overlay", "drawn off screen at " + DataStore.clockHud.x + ", " + DataStore.clockHud.y
                        + " on a " + g.guiWidth() + " x " + g.guiHeight() + " screen, move it in /22 hud");
            renderAt(g, mc, DataStore.clockHud.x, DataStore.clockHud.y, DataStore.clockHud.scale);
        }));
    }

    public static void renderForEdit(GuiGraphicsExtractor g, Minecraft mc) {
        renderAt(g, mc, DataStore.clockHud.x, DataStore.clockHud.y, DataStore.clockHud.scale);
    }

    private static void renderAt(GuiGraphicsExtractor g, Minecraft mc, float x, float y, float scale) {
        GuiUtil.drawScaled(g, mc, timeStr(), x, y, scale, DataStore.settings.clockColor, false);
    }

    private static String cachedTime = "";
    private static long cachedSecond = -1;
    private static boolean cached24;

    private static String timeStr() {
        long second = System.currentTimeMillis() / 1000L;
        boolean h24 = DataStore.settings.clock24Hour;
        if (second != cachedSecond || h24 != cached24) {
            cachedSecond = second;
            cached24 = h24;
            cachedTime = LocalTime.now().format(h24 ? FMT_24 : FMT_12);
        }
        return cachedTime;
    }

    public static int baseWidth(Minecraft mc) {
        return mc.font.width(DataStore.settings.clock24Hour ? "00:00:00" : "12:00:00 PM");
    }

    public static int baseHeight(Minecraft mc) {
        return mc.font.lineHeight;
    }
}
