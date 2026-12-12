package com.system22.feature.misc;

import com.system22.data.DataStore;
import com.system22.feature.dungeon.map.MapImageLoader;
import com.system22.util.CosmeticTextReplacer;
import com.system22.util.ErrorReport;
import com.system22.util.GuiUtil;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class ScreenOverlay {

    private static final float IMAGE_BASE = 100f;

    private static String textSrc;
    private static Component textComp = Component.empty();

    private ScreenOverlay() {}

    public static void register() {
        HudElementRegistry.attachElementBefore(VanillaHudElements.SLEEP, Identifier.fromNamespaceAndPath("system22", "screen_image"), ErrorReport.hud("E774", "Screen Image HUD", (g, delta) -> {
            if (!imageEnabled()) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.gui.hud.isHidden()) return;
            renderImageForEdit(g, mc);
        }));
        HudElementRegistry.attachElementBefore(VanillaHudElements.SLEEP, Identifier.fromNamespaceAndPath("system22", "screen_text"), ErrorReport.hud("E775", "Screen Text HUD", (g, delta) -> {
            if (!textEnabled()) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.gui.hud.isHidden()) return;
            renderTextForEdit(g, mc);
        }));
    }

    public static boolean imageEnabled() {
        String sel = DataStore.settings.screenImageSelection;
        return DataStore.settings.screenImage && sel != null && !sel.isEmpty() && !sel.equals(MapImageLoader.NO_IMAGE);
    }

    public static boolean textEnabled() {
        String raw = DataStore.settings.screenTextValue;
        return DataStore.settings.screenText && raw != null && !raw.isBlank();
    }

    public static void renderImageForEdit(GuiGraphicsExtractor g, Minecraft mc) {
        Identifier id = MapImageLoader.getImageId(DataStore.settings.screenImageSelection);
        if (id == null) return;
        float s = GuiUtil.clampScale(DataStore.screenImageHud.scale);
        int w = imageWidth(s), h = imageHeight(s);
        int alpha = Math.max(0, Math.min(255, DataStore.settings.screenImageAlpha));
        g.blit(RenderPipelines.GUI_TEXTURED, id, (int) DataStore.screenImageHud.x, (int) DataStore.screenImageHud.y,
                0f, 0f, w, h, w, h, (alpha << 24) | 0xFFFFFF);
    }

    public static int imageWidth(float scale)  { return imageSide(scale, true); }
    public static int imageHeight(float scale) { return imageSide(scale, false); }

    private static int imageSide(float scale, boolean width) {
        MapImageLoader.ImageData d = MapImageLoader.getImage(DataStore.settings.screenImageSelection);
        if (d == null) return Math.round(IMAGE_BASE * scale);
        return Math.max(1, Math.round((width ? d.w() : d.h()) * IMAGE_BASE * scale / Math.max(d.w(), d.h())));
    }

    public static void renderTextForEdit(GuiGraphicsExtractor g, Minecraft mc) {
        GuiUtil.drawScaledComponent(g, mc, text(), DataStore.screenTextHud.lineX(textWidth(mc)), DataStore.screenTextHud.y, DataStore.screenTextHud.scale, true);
    }

    public static int textWidth(Minecraft mc) {
        return mc.font.width(text());
    }

    private static Component text() {
        String raw = DataStore.settings.screenTextValue;
        if (raw == null) raw = "";
        if (!raw.equals(textSrc)) {
            textSrc = raw;
            textComp = CosmeticTextReplacer.buildComponent(raw);
        }
        return textComp;
    }
}
