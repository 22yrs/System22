package com.system22.feature.dungeon.puzzles;

import com.system22.data.DataStore;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public class PuzzleOverlay {

    // ── Preview constants ──────────────────────────────────────────────────
    public static final int PREVIEW_W           = 120;
    public static final int PREVIEW_LINES_COUNT = 5;

    private static final List<Component> FAKE_LINES = List.of(
        Component.literal("Puzzles: ").withStyle(s -> s.withColor(0x55FFFF).withBold(true))
            .append(Component.literal("(4)").withStyle(s -> s.withColor(0xFFFFFF).withBold(false))),
        puzzleLine("Ice Path: ", "✦", 0xFFAA00, false),
        puzzleLine("???: ",      "✦", 0xFFAA00, false),
        puzzleLine("???: ",      "✦", 0xFFAA00, false),
        puzzleLine("Boulder: ",  "✔", 0x55FF55, true)
    );

    // Single combined pattern — one Matcher instead of seven
    private static final Pattern BOSS_PATTERN = Pattern.compile(
        "^\\[BOSS] (?:" +
        "Bonzo: Gratz for making it this far, but I'm basically unbeatable\\." +
        "|Scarf: This is where the journey ends for you, Adventurers\\." +
        "|The Professor: I was burdened with terrible news recently\\.\\.\\." +
        "|Thorn: Welcome Adventurers! I am Thorn, the Spirit! And host of the Vegan Trials!" +
        "|Livid: Welcome, you've arrived right on time\\. I am Livid, the Master of Shadows\\." +
        "|Sadan: So you made it all the way here\\.\\.\\. Now you wish to defy me\\? Sadan\\?!" +
        "|Maxor: WELL! WELL! WELL! LOOK WHO'S HERE!" +
        ")$"
    );

    private static final String MORT_SNIPPET =
        "Mort: Here, I found this map when I first entered the dungeon.";

    private static final Pattern STRIP = Pattern.compile("§[0-9a-fk-orA-FK-OR]");

    // ── State ──────────────────────────────────────────────────────────────
    private static final List<Component> puzzleLines = new ArrayList<>();
    private static String  lastTabHash    = "";
    private static boolean puzzleStopped  = false;
    private static boolean dungeonStarted = false;
    private static int     tick           = 0;

    // ── Public API ─────────────────────────────────────────────────────────

    public static void onChatMessage(String raw) {
        String plain = STRIP.matcher(raw).replaceAll("");
        if (plain.contains(MORT_SNIPPET)) {
            dungeonStarted = true;
            scanTab(Minecraft.getInstance()); // immediate scan — don't wait for next tick
            return;
        }
        if (!plain.startsWith("[BOSS]")) return;
        if (BOSS_PATTERN.matcher(plain).matches()) {
            puzzleLines.clear();
            lastTabHash   = "";
            puzzleStopped = true;
        }
    }

    public static void onDisconnect() { onWorldLoad(); }

    public static void onWorldLoad() {
        puzzleLines.clear();
        lastTabHash    = "";
        puzzleStopped  = false;
        dungeonStarted = false;
    }

    public static int baseHeight(Minecraft mc) {
        return PREVIEW_LINES_COUNT * (mc.font.lineHeight + 2);
    }

    public static void renderForEdit(GuiGraphics gfx, Minecraft mc) {
        renderLines(gfx, mc, puzzleLines.isEmpty() ? FAKE_LINES : puzzleLines);
    }

    // ── Lifecycle ──────────────────────────────────────────────────────────

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            boolean either = DataStore.settings.puzzleOverlay || DataStore.settings.puzzleOverlayAfterMort;
            if (!either || puzzleStopped) return;
            if (++tick % 15 != 0) return;
            scanTab(Minecraft.getInstance());
        });

        //noinspection deprecation
        HudRenderCallback.EVENT.register((gfx, delta) -> {
            if (puzzleLines.isEmpty()) return;
            if (!DataStore.settings.puzzleOverlay && !DataStore.settings.puzzleOverlayAfterMort) return;
            // AfterMort toggle always gates on dungeonStarted, overrides the normal toggle
            if (DataStore.settings.puzzleOverlayAfterMort && !dungeonStarted) return;
            renderLines(gfx, Minecraft.getInstance(), puzzleLines);
        });
    }

    // ── Tab scan ───────────────────────────────────────────────────────────

    private static void scanTab(Minecraft mc) {
        if (mc.getConnection() == null) return;

        Component header = null;
        List<Component> found = new ArrayList<>();

        for (PlayerInfo entry : mc.getConnection().getListedOnlinePlayers()) {
            Component comp = entry.getTabListDisplayName();
            if (comp == null) continue;
            String text = comp.getString();
            if (header == null && text.toLowerCase().contains("puzzles:")) { header = comp; continue; }
            if (text.contains("[✦]") || text.contains("[✔]") || text.contains("[✖]") || text.contains("???")) found.add(comp);
        }

        // Not in a dungeon (or tab hasn't loaded yet)
        if (header == null && found.isEmpty()) {
            if (!puzzleLines.isEmpty()) { puzzleLines.clear(); lastTabHash = ""; }
            return;
        }

        if (header != null) found.addFirst(header);

        // Skip update if tab data hasn't changed
        String hash = buildHash(found);
        if (hash.equals(lastTabHash)) return;
        lastTabHash = hash;

        puzzleLines.clear();
        puzzleLines.addAll(found);
    }

    // ── Render ─────────────────────────────────────────────────────────────

    private static void renderLines(GuiGraphics gfx, Minecraft mc, List<Component> lines) {
        if (lines.isEmpty()) return;

        float scale = Math.max(0.5f, Math.min(3.0f, DataStore.puzzleScale));
        int   lh    = mc.font.lineHeight + 2;

        var pose = gfx.pose();
        pose.pushMatrix();
        pose.translate(DataStore.puzzleX, DataStore.puzzleY);
        pose.scale(scale, scale);
        for (int i = 0; i < lines.size(); i++)
            gfx.drawString(mc.font, lines.get(i), 0, i * lh, 0xFFFFFFFF);
        pose.popMatrix();
    }

    // ── Helpers ────────────────────────────────────────────────────────────

    private static MutableComponent puzzleLine(String label, String symbol, int color, boolean bold) {
        return Component.literal(label).withStyle(s -> s.withColor(0xFFFFFF))
            .append(Component.literal("[").withStyle(s -> s.withColor(0xAAAAAA)))
            .append(Component.literal(symbol).withStyle(s -> s.withColor(color).withBold(bold)))
            .append(Component.literal("]").withStyle(s -> s.withColor(0xAAAAAA)));
    }

    private static String buildHash(List<Component> lines) {
        if (lines.isEmpty()) return "";
        StringBuilder sb = new StringBuilder(lines.getFirst().getString());
        for (int i = 1; i < lines.size(); i++) sb.append('|').append(lines.get(i).getString());
        return sb.toString();
    }
}
