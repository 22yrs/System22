package com.system22.feature.dungeon.combat;

import com.system22.data.DataStore;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ExplosiveShot {

    // ── State ──────────────────────────────────────────────────────────────
    private static boolean inPhase     = false;
    private static String  displayText = "";
    private static long    shownAt     = -1L;
    private static final long DISPLAY_MS = 3000L;

    // ── Pattern ────────────────────────────────────────────────────────────
    private static final Pattern PAT = Pattern.compile(
            "Your Explosive Shot hit (\\d+) enem(?:y|ies) for ([\\d,\\.]+) damage\\.");

    // ── Lifecycle ──────────────────────────────────────────────────────────

    public static void onDisconnect() { onWorldLoad(); }

    public static void onWorldLoad() {
        inPhase     = false;
        displayText = "";
        shownAt     = -1L;
    }

    @SuppressWarnings("deprecation")
    public static void register() {
        HudRenderCallback.EVENT.register((g, delta) -> {
            if (!DataStore.settings.explosiveShot) return;
            Minecraft mc = Minecraft.getInstance();
            // Lazy center-screen init on first render
            if (DataStore.exploShotX < 0)
                DataStore.exploShotX = mc.getWindow().getGuiScaledWidth() / 2f;
            if (DataStore.exploShotY < 0)
                DataStore.exploShotY = mc.getWindow().getGuiScaledHeight() / 3f;
            if (displayText.isEmpty()) return;
            if (shownAt > 0 && System.currentTimeMillis() - shownAt > DISPLAY_MS) {
                displayText = "";
                shownAt = -1L;
                return;
            }
            if (mc.options.hideGui) return;
            renderAt(g, mc, DataStore.exploShotX, DataStore.exploShotY, DataStore.exploShotScale);
        });
    }

    // ── Render ─────────────────────────────────────────────────────────────

    public static void renderForEdit(GuiGraphics g, Minecraft mc) {
        String preview = DataStore.settings.explosiveShotShowTotal
                ? "13,984,571,544 | 4 Enemies"
                : "721,654,186";
        String saved = displayText;
        displayText = preview;
        renderAt(g, mc, DataStore.exploShotX, DataStore.exploShotY, DataStore.exploShotScale);
        displayText = saved;
    }

    private static void renderAt(GuiGraphics g, Minecraft mc, float x, float y, float scale) {
        if (displayText.isEmpty()) return;
        float s = Math.max(0.5f, Math.min(3.0f, scale));
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(s, s);
        int textWidth = mc.font.width(Component.literal(displayText));
        g.drawString(mc.font, Component.literal(displayText), -textWidth / 2, 0, DataStore.settings.explosiveShotColor, true);
        pose.popMatrix();
    }

    // ── Event handler ──────────────────────────────────────────────────────

    public static void onChatMessage(String msg) {
        // Any Maxor dialogue starts the window
        if (msg.contains("[BOSS] Maxor:")) {
            inPhase = true;
            return;
        }
        // Storm's death ends it — same trigger TerminalTracker uses (confirmed working)
        if (msg.contains("[BOSS] Storm: I should have known that I stood no chance")) {
            inPhase = false;
            return;
        }

        if (!inPhase) return;
        if (!DataStore.settings.explosiveShot) return;

        Matcher m = PAT.matcher(msg);
        if (!m.find()) return;

        int enemies = Integer.parseInt(m.group(1));
        String rawStr = m.group(2).replaceAll(",", ""); // strip commas only — preserve decimal point
        long totalDmg;
        try { totalDmg = (long) Double.parseDouble(rawStr); } catch (NumberFormatException e) { return; }

        if (DataStore.settings.explosiveShotShowTotal) {
            displayText = formatCommas(totalDmg) + " | " + enemies + " Enemies";
        } else {
            long perEnemy = enemies > 0 ? totalDmg / enemies : totalDmg;
            displayText = formatCommas(perEnemy);
        }
        shownAt = System.currentTimeMillis();
    }

    // ── Formatting helpers ─────────────────────────────────────────────────

    private static String formatCommas(long n) {
        return String.format("%,d", n);
    }
}
