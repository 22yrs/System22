package com.system22.feature.general;

import com.system22.data.DataStore;
import com.system22.util.ErrorReport;
import com.system22.util.Location;
import com.system22.util.GuiUtil;
import com.system22.util.SoundUtil;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;

import java.util.Locale;
import java.util.regex.Pattern;

public class PestTimer {

    public static final Pattern SPAWN_PATTERN = Pattern.compile(
            "^\\w+! (?:A|\\d+) .*?Pests? ha(?:s appeared|ve spawned) in (?:Plot - .+|The Barn)!$");
    private static final Pattern SPAWN_HEAD = Pattern.compile(
            "^\\w+! (?:A|\\d+) .*?Pests? ha(?:s appeared|ve spawned) in ");

    private static final long FADE_MS = 200L;

    private static long    spawnAtMs      = 0L;
    private static boolean warned         = false;
    private static long    displayUntilMs = 0L;
    private static long    fadeStartMs    = 0L;

    private static long   cachedSecond   = Long.MIN_VALUE;
    private static String cachedTemplate = null;
    private static String cachedText     = "";

    public static void register() {
        HudElementRegistry.attachElementBefore(VanillaHudElements.SLEEP, Identifier.fromNamespaceAndPath("system22", "pest_timer_title"), ErrorReport.hud("E767", "Pest Timer Title HUD", (g, delta) -> {
            if (displayUntilMs == 0L || !DataStore.settings.pestTimer) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.gui.hud.isHidden()) return;
            long now = System.currentTimeMillis();
            if (now >= displayUntilMs) { displayUntilMs = 0L; return; }
            float alpha = now >= fadeStartMs ? Math.max(0f, 1f - (now - fadeStartMs) / (float) FADE_MS) : 1f;
            renderAt(g, mc, text(now), alpha);
        }));
        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E733", "Pest Timer", client -> tick()));
    }

    public static void onChatMessage(String msg) {
        if (!DataStore.settings.pestTimer) return;
        String plain = ChatFormatting.stripFormatting(msg);
        if (!plain.contains("Pest")) return;
        if (!SPAWN_PATTERN.matcher(plain).matches()) {
            if (SPAWN_HEAD.matcher(plain).lookingAt())
                ErrorReport.alert("E1505", "Pest Timer", "spawn line not understood: " + plain);
            return;
        }
        spawnAtMs      = System.currentTimeMillis() + Math.max(1, DataStore.settings.pestTimerCooldown) * 1000L;
        warned         = false;
        displayUntilMs = 0L;
    }

    private static void tick() {
        if (spawnAtMs == 0L) return;
        if (!DataStore.settings.pestTimer || !Location.inGarden()) {
            spawnAtMs      = 0L;
            displayUntilMs = 0L;
            return;
        }
        long now = System.currentTimeMillis();
        if (!warned && now >= spawnAtMs - DataStore.settings.pestTimerWarning * 1000L) {
            warned = true;
            showTitle();
            if (DataStore.settings.pestTimerSound) playConfiguredSound();
        }
        if (now >= spawnAtMs && now >= displayUntilMs) spawnAtMs = 0L;
    }

    public static void testTitle() {
        showTitle();
    }

    private static void showTitle() {
        float seconds  = Math.max(0.5f, Math.min(10.0f, DataStore.settings.pestTimerTime));
        displayUntilMs = System.currentTimeMillis() + (long) (seconds * 1000f);
        fadeStartMs    = displayUntilMs - FADE_MS;
    }

    private static String text(long now) {
        long remaining = spawnAtMs > 0L ? Math.max(0L, spawnAtMs - now) : DataStore.settings.pestTimerWarning * 1000L;
        long sec = (remaining + 999L) / 1000L;
        String template = DataStore.settings.pestTimerText == null ? "" : DataStore.settings.pestTimerText;
        if (sec == cachedSecond && template.equals(cachedTemplate)) return cachedText;
        cachedSecond   = sec;
        cachedTemplate = template;
        cachedText     = template.replace("<time>", String.format(Locale.US, "%d:%02d", sec / 60, sec % 60));
        return cachedText;
    }

    private static void renderAt(GuiGraphicsExtractor g, Minecraft mc, String text, float alpha) {
        int argb = ((int) (alpha * 255f) << 24) | (DataStore.settings.pestTimerColor & 0x00FFFFFF);
        GuiUtil.drawScaled(g, mc, text, resolvedX(mc), resolvedY(mc), DataStore.pestTimerHud.scale, argb, true);
    }

    public static void renderForEdit(GuiGraphicsExtractor g, Minecraft mc) {
        renderAt(g, mc, text(System.currentTimeMillis()), 1f);
    }

    public static int previewWidth(Minecraft mc) {
        return mc.font.width(text(System.currentTimeMillis()));
    }

    public static float resolvedX(Minecraft mc) {
        return DataStore.pestTimerHud.x < 0 ? mc.getWindow().getGuiScaledWidth()  / 2f : DataStore.pestTimerHud.x;
    }

    public static float resolvedY(Minecraft mc) {
        return DataStore.pestTimerHud.y < 0 ? mc.getWindow().getGuiScaledHeight() / 3f : DataStore.pestTimerHud.y;
    }

    public static void playConfiguredSound() {
        String id   = DataStore.settings.pestTimerSoundId;
        float  vol  = DataStore.settings.pestTimerVolume;
        float  pit  = DataStore.settings.pestTimerPitch;
        int    reps = Math.max(1, Math.min(10, DataStore.settings.pestTimerRepeats));
        long   gap  = (long) (Math.max(0.05f, Math.min(2.0f, DataStore.settings.pestTimerRepeatDelay)) * 1000f);

        SoundUtil.playRepeated(id, vol, pit, reps, gap, SoundEvents.NOTE_BLOCK_PLING.value());
    }
}
