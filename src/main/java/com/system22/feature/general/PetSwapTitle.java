package com.system22.feature.general;

import com.system22.data.DataStore;
import com.system22.util.GuiUtil;
import com.system22.util.SoundUtil;
import com.system22.util.ErrorReport;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class PetSwapTitle {

    private static final Pattern AUTOPET_PATTERN = Pattern.compile("^Autopet equipped your \\[Lvl (.+)] (.+)!");
    private static final Pattern SWAP_PATTERN    = Pattern.compile("^You summoned your (?:\\[Lvl \\d+] )?(?:\\[\\d+\\S*] )?(.+)!");

    private static final long FADE_MS = 200L;

    private static String currentName    = null;
    private static int    currentColor   = 0xFFFFFFFF;
    private static long   displayUntilMs = 0L;
    private static long   fadeStartMs    = 0L;

    private static String lastTriggerPlain = null;
    private static long   lastTriggerMs    = 0L;

    public static void register() {
        HudElementRegistry.attachElementBefore(VanillaHudElements.SLEEP, Identifier.fromNamespaceAndPath("system22", "pet_swap_title"), ErrorReport.hud("E768", "Pet Swap Title HUD", (g, delta) -> {
            if (!DataStore.settings.petSwapTitle) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.gui.hud.isHidden() || currentName == null) return;

            long now = System.currentTimeMillis();
            if (now >= displayUntilMs) { currentName = null; return; }
            float alpha = (now >= fadeStartMs)
                    ? Math.max(0f, 1f - (now - fadeStartMs) / (float) FADE_MS)
                    : 1f;
            renderAt(g, mc, resolvedX(mc), resolvedY(mc), DataStore.petSwapTitleHud.scale,
                     currentName, currentColor, alpha);
        }));
    }

    public static void onChatMessage(Component message) {
        if (!DataStore.settings.petSwapTitle) return;
        String plain = ChatFormatting.stripFormatting(message.getString());
        if (plain == null) return;
        if (!plain.startsWith("Autopet") && !plain.startsWith("You summoned")) return;

        String petName;
        Matcher autopet = AUTOPET_PATTERN.matcher(plain);
        Matcher swap    = SWAP_PATTERN.matcher(plain);
        if (autopet.find())   petName = autopet.group(2).trim();
        else if (swap.find()) petName = swap.group(1).trim();
        else return;

        long triggerNow = System.currentTimeMillis();
        if (plain.equals(lastTriggerPlain) && triggerNow - lastTriggerMs < 200L) return;
        lastTriggerPlain = plain;
        lastTriggerMs    = triggerNow;

        int color = DataStore.settings.petSwapTitleColor;
        if (DataStore.settings.petSwapTitleUseRarity) {
            try {
                int c = extractColor(message, petName);
                if (c != 0) color = c;
                else ErrorReport.alert("E1501", "Pet Swap Title", "rarity color not found for " + petName);
            } catch (Throwable t) {
                ErrorReport.send("E404", "Pet Swap Title", t);
            }
        }

        currentName  = petName;
        currentColor = color;

        if (DataStore.settings.petSwapTitleSound) playConfiguredSound();

        float seconds = Math.max(0.1f, Math.min(2.0f, DataStore.settings.petSwapTitleTime));
        long durationMs = (long) (seconds * 1000f);
        long fadeMs     = Math.min(FADE_MS, durationMs);
        long now        = System.currentTimeMillis();
        displayUntilMs  = now + durationMs;
        fadeStartMs     = displayUntilMs - fadeMs;
    }

    private static int extractColor(Component root, String petName) {
        StringBuilder plain = new StringBuilder();
        int[] colors = new int[root.getString().length()];
        root.visit((style, text) -> {
            TextColor base = style.getColor();
            int baseColor = base == null ? 0 : 0xFF000000 | base.getValue();
            int color = baseColor;
            for (int i = 0; i < text.length(); i++) {
                char ch = text.charAt(i);
                if (ch == '§' && i + 1 < text.length()) {
                    ChatFormatting f = ChatFormatting.getByCode(text.charAt(++i));
                    if (f == ChatFormatting.RESET) color = baseColor;
                    else if (f != null && TextColor.fromLegacyFormat(f) != null) color = 0xFF000000 | TextColor.fromLegacyFormat(f).getValue();
                    continue;
                }
                colors[plain.length()] = color;
                plain.append(ch);
            }
            return Optional.empty();
        }, Style.EMPTY);

        int idx = plain.indexOf(petName);
        if (idx < 0) {
            String core = petName.replaceAll("[^A-Za-z0-9 ]", "").trim();
            if (!core.isEmpty()) idx = plain.indexOf(core);
        }
        for (int i = idx; i >= 0; i--) if (colors[i] != 0) return colors[i];
        return 0;
    }

    public static void renderForEdit(GuiGraphicsExtractor g, Minecraft mc) {
        String preview = currentName != null ? currentName : "Golden Dragon";
        int    color   = currentName != null ? currentColor : 0xFFFFAA00;
        renderAt(g, mc, resolvedX(mc), resolvedY(mc), DataStore.petSwapTitleHud.scale, preview, color, 1f);
    }

    private static void renderAt(GuiGraphicsExtractor g, Minecraft mc, float x, float y, float scale,
                                  String name, int color, float alpha) {
        int argb = ((int) (alpha * 255f) << 24) | (color & 0x00FFFFFF);
        GuiUtil.drawScaled(g, mc, name, x, y, scale, argb, true);
    }

    public static int previewWidth(Minecraft mc) {
        return mc.font.width(currentName != null ? currentName : "Golden Dragon");
    }

    public static float resolvedX(Minecraft mc) {
        return DataStore.petSwapTitleHud.x < 0 ? mc.getWindow().getGuiScaledWidth()  / 2f : DataStore.petSwapTitleHud.x;
    }

    public static float resolvedY(Minecraft mc) {
        return DataStore.petSwapTitleHud.y < 0 ? mc.getWindow().getGuiScaledHeight() / 3f : DataStore.petSwapTitleHud.y;
    }

    public static void playConfiguredSound() {
        SoundUtil.play(DataStore.settings.petSwapTitleSoundId, DataStore.settings.petSwapTitleVolume,
                DataStore.settings.petSwapTitlePitch, SoundEvents.NOTE_BLOCK_BIT.value());
    }
}
