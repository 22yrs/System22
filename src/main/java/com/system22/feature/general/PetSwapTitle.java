package com.system22.feature.general;

import com.system22.data.DataStore;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pet Swap Title — brief on-screen title shown when the player swaps pets.
 *
 * <p>Listens for Hypixel's autopet/summon chat messages, extracts the pet name and
 * (optionally) its rarity color from the message's styled components, and renders
 * the name centered on the HUD for a configurable duration with a short fade-out.
 * Optionally plays a configurable sound on every swap.
 */
public class PetSwapTitle {

    // ── Detection patterns (mirrors LegitCatMod) ────────────────────────────
    // "Autopet equipped your [Lvl 100] Tiger!"  → group(2) = pet name
    // "You summoned your Tiger!"                → group(1) = pet name
    private static final Pattern AUTOPET_PATTERN = Pattern.compile("Autopet equipped your \\[Lvl (.+)] (.+)!");
    private static final Pattern SWAP_PATTERN    = Pattern.compile("You summoned your (.+)!");

    // ── Render state ────────────────────────────────────────────────────────
    private static final long FADE_MS = 200L;

    private static String currentName    = null;
    private static int    currentColor   = 0xFFFFFFFF;
    private static long   displayUntilMs = 0L;
    private static long   fadeStartMs    = 0L;

    /** Minimal fallback list if the sound registry can't be enumerated. */
    public static final String[] SOUND_OPTIONS = {
        "minecraft:block.note_block.bit",
        "minecraft:block.note_block.pling",
        "minecraft:block.note_block.bell",
        "minecraft:block.note_block.chime",
        "minecraft:entity.experience_orb.pickup",
        "minecraft:entity.player.levelup"
    };

    // ── Lifecycle ───────────────────────────────────────────────────────────

    public static void register() {
        HudRenderCallback.EVENT.register((g, delta) -> {
            if (!DataStore.settings.petSwapTitle) return;
            Minecraft mc = Minecraft.getInstance();
            // Lazy-init position on first render so the title spawns centered.
            if (DataStore.petSwapX < 0)
                DataStore.petSwapX = mc.getWindow().getGuiScaledWidth() / 2f;
            if (DataStore.petSwapY < 0)
                DataStore.petSwapY = mc.getWindow().getGuiScaledHeight() / 3f;
            if (mc.options.hideGui || currentName == null) return;

            long now = System.currentTimeMillis();
            if (now >= displayUntilMs) { currentName = null; return; }
            float alpha = (now >= fadeStartMs)
                    ? Math.max(0f, 1f - (now - fadeStartMs) / (float) FADE_MS)
                    : 1f;
            renderAt(g, mc, resolvedX(mc), resolvedY(mc), DataStore.petSwapScale,
                     currentName, currentColor, alpha);
        });
    }

    // ── Chat handling ───────────────────────────────────────────────────────

    public static void onChatMessage(Component message) {
        if (!DataStore.settings.petSwapTitle) return;
        // Strip embedded § codes so the regex matches regardless of how Hypixel
        // formats the message (single literal vs. styled siblings).
        String plain = ChatFormatting.stripFormatting(message.getString());
        if (plain == null) return;

        String petName;
        Matcher autopet = AUTOPET_PATTERN.matcher(plain);
        Matcher swap    = SWAP_PATTERN.matcher(plain);
        if (autopet.find())   petName = autopet.group(2).trim();
        else if (swap.find()) petName = swap.group(1).trim();
        else return;

        int color = DataStore.settings.petSwapTitleColor;
        if (DataStore.settings.petSwapTitleUseRarity) {
            try {
                int c = extractColor(message, petName);
                if (c != 0) color = c;
            } catch (Throwable ignored) { /* keep custom-color fallback */ }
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

    // ── Color extraction ────────────────────────────────────────────────────

    /**
     * Build a §-coded legacy string from the component tree (handles both styled
     * siblings and pre-formatted single literals with embedded § codes), then scan
     * backwards from the pet name for the nearest § color code.
     */
    private static int extractColor(Component root, String petName) {
        StringBuilder legacy = new StringBuilder();
        root.visit((style, text) -> {
            TextColor c = style.getColor();
            if (c != null) {
                char code = legacyCode(c.getValue() & 0xFFFFFF);
                if (code != 0) legacy.append('§').append(code);
            }
            if (text != null) legacy.append(text);
            return Optional.empty();
        }, Style.EMPTY);

        String s = legacy.toString();
        int idx = s.indexOf(petName);
        // Fallback: pets with skins ("Black Cat ✦") split the marker into its own
        // styled sibling, breaking the full-name match. Retry on the alphanumeric core.
        if (idx < 0) {
            String core = petName.replaceAll("[^A-Za-z0-9 ]", "").trim();
            if (!core.isEmpty()) idx = s.indexOf(core);
        }
        if (idx < 0) return 0;
        for (int i = idx - 2; i >= 0; i--) {
            if (s.charAt(i) == '§') return argbFromCode(s.charAt(i + 1));
        }
        return 0;
    }

    private static char legacyCode(int rgb) {
        return switch (rgb) {
            case 0x000000 -> '0'; case 0x0000AA -> '1'; case 0x00AA00 -> '2'; case 0x00AAAA -> '3';
            case 0xAA0000 -> '4'; case 0xAA00AA -> '5'; case 0xFFAA00 -> '6'; case 0xAAAAAA -> '7';
            case 0x555555 -> '8'; case 0x5555FF -> '9'; case 0x55FF55 -> 'a'; case 0x55FFFF -> 'b';
            case 0xFF5555 -> 'c'; case 0xFF55FF -> 'd'; case 0xFFFF55 -> 'e'; case 0xFFFFFF -> 'f';
            default -> 0;
        };
    }

    private static int argbFromCode(char code) {
        return switch (Character.toLowerCase(code)) {
            case '0' -> 0xFF000000; case '1' -> 0xFF0000AA; case '2' -> 0xFF00AA00; case '3' -> 0xFF00AAAA;
            case '4' -> 0xFFAA0000; case '5' -> 0xFFAA00AA; case '6' -> 0xFFFFAA00; case '7' -> 0xFFAAAAAA;
            case '8' -> 0xFF555555; case '9' -> 0xFF5555FF; case 'a' -> 0xFF55FF55; case 'b' -> 0xFF55FFFF;
            case 'c' -> 0xFFFF5555; case 'd' -> 0xFFFF55FF; case 'e' -> 0xFFFFFF55; case 'f' -> 0xFFFFFFFF;
            default -> 0;
        };
    }

    // ── Rendering ───────────────────────────────────────────────────────────

    public static void renderForEdit(GuiGraphics g, Minecraft mc) {
        String preview = currentName != null ? currentName : "Golden Dragon";
        int    color   = currentName != null ? currentColor : 0xFFFFAA00;
        renderAt(g, mc, resolvedX(mc), resolvedY(mc), DataStore.petSwapScale, preview, color, 1f);
    }

    private static void renderAt(GuiGraphics g, Minecraft mc, float x, float y, float scale,
                                  String name, int color, float alpha) {
        float s = Math.max(0.5f, Math.min(3.0f, scale));
        int textW = mc.font.width(name);
        int argb  = ((int) (alpha * 255f) << 24) | (color & 0x00FFFFFF);
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(s, s);
        g.drawString(mc.font, name, -textW / 2, 0, argb, true);
        pose.popMatrix();
    }

    public static int previewWidth(Minecraft mc) {
        return mc.font.width(currentName != null ? currentName : "Golden Dragon");
    }

    public static float resolvedX(Minecraft mc) {
        return DataStore.petSwapX < 0 ? mc.getWindow().getGuiScaledWidth()  / 2f : DataStore.petSwapX;
    }

    public static float resolvedY(Minecraft mc) {
        return DataStore.petSwapY < 0 ? mc.getWindow().getGuiScaledHeight() / 3f : DataStore.petSwapY;
    }

    // ── Sound ───────────────────────────────────────────────────────────────

    public static void playConfiguredSound() {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        SoundEvent sound = resolveSound(DataStore.settings.petSwapTitleSoundId);
        if (sound == null) sound = SoundEvents.NOTE_BLOCK_BIT.value();
        float vol   = Math.max(0f, Math.min(1f, DataStore.settings.petSwapTitleVolume));
        float pitch = Math.max(0f, Math.min(1f, DataStore.settings.petSwapTitlePitch));
        // Minecraft mutes very low pitches — clamp so the test button isn't silent.
        if (pitch < 0.1f) pitch = 0.1f;
        player.playSound(sound, vol, pitch);
    }

    private static SoundEvent resolveSound(String id) {
        try {
            Identifier loc = Identifier.tryParse(id);
            if (loc == null) return null;
            return BuiltInRegistries.SOUND_EVENT.getOptional(loc).orElse(null);
        } catch (Throwable t) {
            return null;
        }
    }
}
