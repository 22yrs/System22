package com.system22.feature.dungeon.map;

import com.system22.data.DataStore;
import com.system22.util.ChatUtil;
import com.system22.util.GuiUtil;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/**
 * 270/300 dungeon score announcements: party-chat messages + on-screen titles + a shared title sound.
 *
 * Master-gated by {@code mapScoreMessages}; each piece (270/300 chat, 270/300 title, sound) has its own
 * toggle. The {@code <time>} placeholder in any text is replaced with the dungeon run time captured by
 * {@link DungeonScore#elapsedTime} (e.g. "2m 34s"). Chat is sent plain (color codes stripped, since
 * Hypixel party chat doesn't render them); titles convert {@code &} codes to legacy formatting.
 *
 * Title rendering/positioning mirrors {@link com.system22.feature.general.PetSwapTitle} — a fade-out
 * HUD title that's movable in the HUD editor (element 9) and uses a configurable sound.
 */
public final class ScoreMessages {

    private ScoreMessages() {}

    private static final long FADE_MS     = 200L;
    private static final long DURATION_MS = 1500L;

    private static boolean sent270 = false;
    private static boolean sent300 = false;

    private static String currentText    = null;
    private static long   displayUntilMs = 0L;
    private static long   fadeStartMs    = 0L;

    public static final String[] SOUND_OPTIONS = {
        "minecraft:entity.player.levelup",
        "minecraft:block.note_block.pling",
        "minecraft:block.note_block.bell",
        "minecraft:entity.experience_orb.pickup",
        "minecraft:ui.toast.challenge_complete"
    };

    public static void register() {
        HudRenderCallback.EVENT.register((g, delta) -> {
            if (!DataStore.settings.mapScoreMessages) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.options.hideGui || currentText == null) return;
            long now = System.currentTimeMillis();
            if (now >= displayUntilMs) { currentText = null; return; }
            float alpha = (now >= fadeStartMs)
                    ? Math.max(0f, 1f - (now - fadeStartMs) / (float) FADE_MS)
                    : 1f;
            renderAt(g, mc, resolvedX(mc), resolvedY(mc), DataStore.scoreTitleScale, currentText, alpha);
        });
    }

    /** Reset per-run announce state + clear any active title (world change / new dungeon). */
    public static void reset() {
        sent270 = false;
        sent300 = false;
        currentText = null;
    }

    /** Called every dungeon tick with the live score; fires each chat/title once per run when crossed. */
    public static void update(Minecraft mc, int score) {
        if (!DataStore.settings.mapScoreMessages) return;
        String time = DungeonScore.elapsedTime;
        if (score >= 270 && !sent270) {
            sent270 = true;
            if (DataStore.settings.mapScore270MessageEnabled)
                sendPartyChat(mc, chatText(DataStore.settings.mapScore270Message, time));
            if (DataStore.settings.mapScore270Title)
                showTitle(titleText(DataStore.settings.mapScore270TitleText, time));
            if (DataStore.settings.mapScore270ClientEnabled)
                sendClientMessage(DataStore.settings.mapScore270ClientMessage, time, false);
        }
        if (score >= 300 && !sent300) {
            sent300 = true;
            if (DataStore.settings.mapScore300MessageEnabled)
                sendPartyChat(mc, chatText(DataStore.settings.mapScore300Message, time));
            if (DataStore.settings.mapScore300Title)
                showTitle(titleText(DataStore.settings.mapScore300TitleText, time));
            if (DataStore.settings.mapScore300ClientEnabled)
                sendClientMessage(DataStore.settings.mapScore300ClientMessage, time, true);
        }
    }

    /** Floor key for PB storage, e.g. {@code "F7"} / {@code "M4"}; null when the floor is undetectable. */
    private static String floorKey() {
        int f = DungeonState.floorNumber();
        if (f < 0) return null;
        return (DungeonState.isMasterMode() ? "M" : "F") + f;
    }

    /**
     * Client-side score message with a {@code Personal Best: <time>} hover. When {@code updatePb} is set
     * (300 score = run completion), a faster run replaces the floor PB and the line is tagged {@code (PB)}.
     * Keeps {@code &} color codes ({@code <time>} is the live run time).
     */
    private static void sendClientMessage(String raw, String time, boolean updatePb) {
        String key = floorKey();
        boolean newBest = updatePb && key != null && DataStore.updateScoreBest(key, time);
        String best = key != null ? DataStore.getScoreBest(key) : null;

        String msg = (raw == null ? "" : raw).replace("<time>", time).replace('&', '§');
        if (newBest) msg += " §d§l(PB)";
        String hover = best != null ? "§bPersonal Best: §a" + best : "§7No PB yet";
        ChatUtil.msgHover(msg, hover);
    }

    /** Replace {@code <time>}, then strip color codes (party chat renders them literally). */
    private static String chatText(String raw, String time) {
        String s = (raw == null ? "" : raw).replace("<time>", time);
        return s.replaceAll("(?i)[&§][0-9a-fk-or]", "");
    }

    /** Replace {@code <time>}; titles render legacy formatting, so convert {@code &} -> {@code §}. */
    private static String titleText(String raw, String time) {
        String s = (raw == null ? "" : raw).replace("<time>", time);
        return s.replace('&', '§');
    }

    private static void sendPartyChat(Minecraft mc, String msg) {
        if (mc.player != null && mc.player.connection != null && msg != null && !msg.isBlank()) {
            mc.player.connection.sendCommand("pc " + msg);
        }
    }

    private static void showTitle(String text) {
        if (text == null || text.isBlank()) return;
        currentText = text;
        if (DataStore.settings.mapScoreTitleSound) playConfiguredSound();
        long now = System.currentTimeMillis();
        displayUntilMs = now + DURATION_MS;
        fadeStartMs    = displayUntilMs - Math.min(FADE_MS, DURATION_MS);
    }

    /** HUD-edit preview (always renders so the element is positionable). 270 + 300 titles share this
     *  one HUD position, so the preview shows the user's actual 300 title text (with &-codes applied)
     *  rather than a placeholder. */
    public static void renderForEdit(GuiGraphics g, Minecraft mc) {
        renderAt(g, mc, resolvedX(mc), resolvedY(mc), DataStore.scoreTitleScale, previewText(), 1f);
    }

    /** The 300 title string with &-codes converted and a sample {@code <time>}, for the editor/preview. */
    private static String previewText() {
        String raw = DataStore.settings.mapScore300TitleText;
        if (raw == null || raw.isBlank()) raw = "300 Score";
        return raw.replace("<time>", "12m 34s").replace('&', '§');
    }

    private static void renderAt(GuiGraphics g, Minecraft mc, float x, float y, float scale, String text, float alpha) {
        int argb = ((int) (alpha * 255f) << 24) | 0x00FFFFFF;
        GuiUtil.drawScaled(g, mc, text, x, y, scale, argb, true);
    }

    public static int previewWidth(Minecraft mc) {
        return mc.font.width(previewText());
    }

    public static float resolvedX(Minecraft mc) {
        return DataStore.scoreTitleX < 0 ? mc.getWindow().getGuiScaledWidth() / 2f : DataStore.scoreTitleX;
    }

    public static float resolvedY(Minecraft mc) {
        return DataStore.scoreTitleY < 0 ? mc.getWindow().getGuiScaledHeight() / 3f - 12f : DataStore.scoreTitleY;
    }

    public static void playConfiguredSound() {
        Minecraft mc = Minecraft.getInstance();
        SoundEvent sound = resolveSound(DataStore.settings.mapScoreTitleSoundId);
        if (sound == null) sound = SoundEvents.PLAYER_LEVELUP;
        float vol   = Math.max(0f, Math.min(1f, DataStore.settings.mapScoreTitleVolume));
        float pitch = Math.max(0.5f, Math.min(2.0f, DataStore.settings.mapScoreTitlePitch));
        mc.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, vol));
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
