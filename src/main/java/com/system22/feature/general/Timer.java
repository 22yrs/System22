package com.system22.feature.general;

import com.system22.data.DataStore;
import com.system22.util.ErrorReport;
import com.system22.util.GuiUtil;
import com.system22.util.SoundUtil;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;

import java.util.Locale;

public class Timer {

    private static final long FADE_MS = 200L;

    private static long endAtMs   = 0L;

    private static long displayUntilMs = 0L;
    private static long fadeStartMs    = 0L;
    private static boolean popupActive = false;

    private static long cachedSecondBucket = Long.MIN_VALUE;
    private static String cachedText = "";

    public static void register() {
        HudElementRegistry.attachElementBefore(VanillaHudElements.SLEEP, Identifier.fromNamespaceAndPath("system22", "timer_hud"), ErrorReport.hud("E769", "Timer HUD", (g, delta) -> {
            if (!DataStore.settings.timerDisplay || endAtMs <= 0) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.options.hideGui) return;
            renderAt(g, mc, DataStore.timerHud.x, DataStore.timerHud.y, DataStore.timerHud.scale, currentText());
        }));

        HudElementRegistry.attachElementBefore(VanillaHudElements.SLEEP, Identifier.fromNamespaceAndPath("system22", "timer_popup"), ErrorReport.hud("E770", "Timer Popup HUD", (g, delta) -> {
            if (!DataStore.settings.timerDisplay || !popupActive) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.options.hideGui) return;

            long now = System.currentTimeMillis();
            if (now >= displayUntilMs) { popupActive = false; return; }
            float alpha = (now >= fadeStartMs)
                    ? Math.max(0f, 1f - (now - fadeStartMs) / (float) FADE_MS)
                    : 1f;
            renderPopupAt(g, mc, resolvedPopupX(mc), resolvedPopupY(mc), DataStore.timerPopupHud.scale, alpha);
        }));

        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E735", "Timer", client -> {
            if (endAtMs > 0 && System.currentTimeMillis() >= endAtMs) fire();
        }));
    }

    public static void start(long durationMs) {
        endAtMs  = System.currentTimeMillis() + Math.max(0, durationMs);
        popupActive = false;
    }

    public static void stop() {
        endAtMs  = 0L;
        popupActive = false;
    }

    public static long remainingMs() {
        return endAtMs <= 0 ? 0 : Math.max(0, endAtMs - System.currentTimeMillis());
    }

    public static boolean isRunning() {
        return endAtMs > 0;
    }

    private static void fire() {
        endAtMs = 0L;

        if (!DataStore.settings.timerDisplay) ErrorReport.alert("E1506", "Timer", "timer finished with Timer turned off in /22, no popup shown");
        if (DataStore.settings.timerPopupSound) playConfiguredSound();

        popupActive = true;
        float seconds  = Math.max(0.1f, Math.min(10.0f, DataStore.settings.timerPopupTime));
        long durationMs = (long) (seconds * 1000f);
        long fadeMs     = Math.min(FADE_MS, durationMs);
        long now        = System.currentTimeMillis();
        displayUntilMs  = now + durationMs;
        fadeStartMs     = displayUntilMs - fadeMs;
    }

    private static String currentText() {
        long remaining = endAtMs > 0 ? remainingMs() : 0;
        long totalSec = remaining / 1000;
        if (totalSec == cachedSecondBucket) return cachedText;

        long hr  = totalSec / 3600;
        long min = (totalSec % 3600) / 60;
        long sec = totalSec % 60;
        cachedText = (hr >= 1)
                ? String.format(Locale.US, "Timer: %dh %dm", hr, min)
                : String.format(Locale.US, "Timer: %dm %ds", min, sec);
        cachedSecondBucket = totalSec;
        return cachedText;
    }

    private static void renderAt(GuiGraphicsExtractor g, Minecraft mc, float x, float y, float scale, String text) {
        GuiUtil.drawScaled(g, mc, text, x, y, scale, DataStore.settings.timerColor, false);
    }

    private static void renderPopupAt(GuiGraphicsExtractor g, Minecraft mc, float x, float y, float scale, float alpha) {
        int argb = ((int) (alpha * 255f) << 24) | (DataStore.settings.timerPopupColor & 0x00FFFFFF);
        GuiUtil.drawScaled(g, mc, popupText(), x, y, scale, argb, true);
    }

    private static String popupText() {
        String t = DataStore.settings.timerPopupText;
        return (t == null || t.isBlank()) ? "Timer Done" : t;
    }

    private static final String PREVIEW_TEXT = "Timer: 5m 0s";

    public static void renderForEdit(GuiGraphicsExtractor g, Minecraft mc) {
        renderAt(g, mc, DataStore.timerHud.x, DataStore.timerHud.y, DataStore.timerHud.scale, PREVIEW_TEXT);
    }

    public static void renderPopupForEdit(GuiGraphicsExtractor g, Minecraft mc) {
        renderPopupAt(g, mc, resolvedPopupX(mc), resolvedPopupY(mc), DataStore.timerPopupHud.scale, 1f);
    }

    public static int previewWidth(Minecraft mc) {
        return mc.font.width(PREVIEW_TEXT);
    }

    public static int popupPreviewWidth(Minecraft mc) {
        return mc.font.width(popupText());
    }

    public static float resolvedPopupX(Minecraft mc) {
        return DataStore.timerPopupHud.x < 0 ? mc.getWindow().getGuiScaledWidth()  / 2f : DataStore.timerPopupHud.x;
    }

    public static float resolvedPopupY(Minecraft mc) {
        return DataStore.timerPopupHud.y < 0 ? mc.getWindow().getGuiScaledHeight() / 3f : DataStore.timerPopupHud.y;
    }

    public static void playConfiguredSound() {
        SoundUtil.play(DataStore.settings.timerPopupSoundId, DataStore.settings.timerPopupVolume,
                DataStore.settings.timerPopupPitch, SoundEvents.PLAYER_LEVELUP);
    }
}
