package com.system22.feature.dungeon.map;

import com.system22.data.DataStore;
import com.system22.util.ErrorReport;
import com.system22.util.ChatUtil;
import com.system22.util.GuiUtil;
import com.system22.util.SoundUtil;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;

public final class ScoreMessages {

    private ScoreMessages() {}

    private static final long FADE_MS     = 200L;
    private static final long DURATION_MS = 1500L;

    private static boolean sent270 = false;
    private static boolean sent300 = false;

    private static boolean runActive    = false;
    private static String  runFloor     = null;
    private static String  pendingFloor = null;

    private static String currentText    = null;
    private static long   displayUntilMs = 0L;
    private static long   fadeStartMs    = 0L;

    public static void register() {
        HudElementRegistry.attachElementBefore(VanillaHudElements.SLEEP, Identifier.fromNamespaceAndPath("system22", "score_messages"), ErrorReport.hud("E755", "Score Messages HUD", (g, delta) -> {
            if (!DataStore.settings.mapScoreMessages) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.gui.hud.isHidden() || currentText == null) return;
            long now = System.currentTimeMillis();
            if (now >= displayUntilMs) { currentText = null; return; }
            float alpha = (now >= fadeStartMs)
                    ? Math.max(0f, 1f - (now - fadeStartMs) / (float) FADE_MS)
                    : 1f;
            renderAt(g, mc, resolvedX(mc), resolvedY(mc), DataStore.scoreTitleHud.scale, currentText, alpha);
        }));
    }

    public static void reset() {
        sent270 = false;
        sent300 = false;
        runActive    = false;
        runFloor     = null;
        pendingFloor = null;
        currentText = null;
    }

    public static void onChatMessage(String msg) {
        if (msg == null) return;
        if (msg.contains("The Catacombs, Floor")) {
            pendingFloor = DungeonState.parseFloorKey(msg);
            return;
        }
        if (msg.contains(DungeonState.MORT_KEY)) {
            runActive = true;
            runFloor  = pendingFloor != null ? pendingFloor : DungeonState.sidebarFloorKey();
            pendingFloor = null;
        }
    }

    public static void update(Minecraft mc, int score) {
        if (!DataStore.settings.mapScoreMessages) return;
        if (!runActive) return;
        if (score >= 270 && !sent270) {
            sent270 = true;
            String time = DungeonScore.runTime();
            if (DataStore.settings.mapScore270MessageEnabled)
                ChatUtil.partyChat(chatText(DataStore.settings.mapScore270Message, time));
            if (DataStore.settings.mapScore270Title)
                showTitle(titleText(DataStore.settings.mapScore270TitleText, time));
            if (DataStore.settings.mapScore270ClientEnabled)
                sendClientMessage(DataStore.settings.mapScore270ClientMessage, time, false);
        }
        if (score >= 300 && !sent300) {
            sent300 = true;
            String time = DungeonScore.runTime();
            if (DataStore.settings.mapScore300MessageEnabled)
                ChatUtil.partyChat(chatText(DataStore.settings.mapScore300Message, time));
            if (DataStore.settings.mapScore300Title)
                showTitle(titleText(DataStore.settings.mapScore300TitleText, time));
            if (DataStore.settings.mapScore300ClientEnabled)
                sendClientMessage(DataStore.settings.mapScore300ClientMessage, time, true);
        }
    }

    private static String pbKey(boolean is300) {
        return runFloor == null ? null : runFloor + (is300 ? "-300" : "-270");
    }

    private static void sendClientMessage(String raw, String time, boolean is300) {
        String  key     = pbKey(is300);
        if (key == null && !DungeonState.onAlpha()) ErrorReport.alert("E1213", "Score Messages", "floor unknown, " + (is300 ? "300" : "270") + " score time " + time + " not saved");
        String  prev    = key != null ? DataStore.getScoreBest(key) : null;
        boolean newBest = key != null && (DungeonState.noSave() ? DataStore.beatsScoreBest(key, time) : DataStore.updateScoreBest(key, time));
        if (key != null && DungeonState.noSave())
            ErrorReport.alpha("E1015", "Score Messages", key + " time " + time + " not saved" + (newBest ? " (personal best shown, saved: " + prev + ")" : ""));
        String  best    = newBest ? time : prev;

        String msg = (raw == null ? "" : raw).replace("<time>", time).replace('&', '§');
        if (newBest) msg += " §d§lPB!";

        StringBuilder hover = new StringBuilder();
        if (best != null) hover.append("§bPersonal Best §a").append(best);
        else              hover.append("§7No PB yet");
        if (newBest && prev != null) hover.append("\n§7Previous §c").append(prev);
        ChatUtil.msgHover(msg, hover.toString());
    }

    private static String chatText(String raw, String time) {
        String s = (raw == null ? "" : raw).replace("<time>", time);
        return s.replaceAll("(?i)[&§][0-9a-fk-or]", "");
    }

    private static String titleText(String raw, String time) {
        String s = (raw == null ? "" : raw).replace("<time>", time);
        return s.replace('&', '§');
    }

    private static void showTitle(String text) {
        if (text == null || text.isBlank()) return;
        currentText = text;
        if (DataStore.settings.mapScoreTitleSound) playConfiguredSound();
        long now = System.currentTimeMillis();
        displayUntilMs = now + DURATION_MS;
        fadeStartMs    = displayUntilMs - Math.min(FADE_MS, DURATION_MS);
    }

    public static void renderForEdit(GuiGraphicsExtractor g, Minecraft mc) {
        renderAt(g, mc, resolvedX(mc), resolvedY(mc), DataStore.scoreTitleHud.scale, previewText(), 1f);
    }

    private static String previewText() {
        String raw = DataStore.settings.mapScore300TitleText;
        if (raw == null || raw.isBlank()) raw = "300 Score";
        return raw.replace("<time>", "12m 34s").replace('&', '§');
    }

    private static void renderAt(GuiGraphicsExtractor g, Minecraft mc, float x, float y, float scale, String text, float alpha) {
        int argb = ((int) (alpha * 255f) << 24) | 0x00FFFFFF;
        GuiUtil.drawScaled(g, mc, text, x, y, scale, argb, true);
    }

    public static int previewWidth(Minecraft mc) {
        return mc.font.width(previewText());
    }

    public static float resolvedX(Minecraft mc) {
        return DataStore.scoreTitleHud.x < 0 ? mc.getWindow().getGuiScaledWidth() / 2f : DataStore.scoreTitleHud.x;
    }

    public static float resolvedY(Minecraft mc) {
        return DataStore.scoreTitleHud.y < 0 ? mc.getWindow().getGuiScaledHeight() / 3f - 12f : DataStore.scoreTitleHud.y;
    }

    public static void playConfiguredSound() {
        SoundUtil.play(DataStore.settings.mapScoreTitleSoundId, DataStore.settings.mapScoreTitleVolume,
                DataStore.settings.mapScoreTitlePitch, SoundEvents.PLAYER_LEVELUP);
    }
}
