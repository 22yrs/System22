package com.system22.feature.dungeon.puzzles;

import com.system22.data.DataStore;
import com.system22.feature.dungeon.map.MapColors;
import com.system22.feature.dungeon.map.Room;
import com.system22.feature.dungeon.map.RoomData;
import com.system22.feature.dungeon.map.Scan;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

public class PuzzleOverlay {

    public static final int PREVIEW_LINES_COUNT = 5;

    private static final List<Component> FAKE_LINES = List.of(
        Component.literal("Puzzles: ").withStyle(s -> s.withColor(0x55FFFF).withBold(true))
            .append(Component.literal("(4)").withStyle(s -> s.withColor(0xFFFFFF).withBold(false))),
        puzzleLine("Ice Path: ", "✦", 0xFFAA00, false),
        puzzleLine("???: ",      "✦", 0xFFAA00, false),
        puzzleLine("???: ",      "✦", 0xFFAA00, false),
        puzzleLine("Boulder: ",  "✔", 0x55FF55, true)
    );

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

    private static final List<Component> puzzleLines = new ArrayList<>();
    /** Last live puzzle set, frozen when the boss clears {@link #puzzleLines}, for the HUD-Insight boss hold. */
    private static final List<Component> bossHoldLines = new ArrayList<>();
    private static String  lastTabHash    = "";
    private static boolean puzzleStopped  = false;
    private static boolean dungeonStarted = false;
    private static int     tick           = 0;

    public static void onChatMessage(String raw) {
        String plain = STRIP.matcher(raw).replaceAll("");
        if (plain.contains(MORT_SNIPPET)) {
            dungeonStarted = true;
            scanTab(Minecraft.getInstance());
            return;
        }
        if (!plain.startsWith("[BOSS]")) return;
        if (BOSS_PATTERN.matcher(plain).matches()) {
            bossHoldLines.clear();
            bossHoldLines.addAll(puzzleLines);
            puzzleLines.clear();
            lastTabHash   = "";
            puzzleStopped = true;
        }
    }

    public static void onDisconnect() { onWorldLoad(); }

    public static void onWorldLoad() {
        puzzleLines.clear();
        bossHoldLines.clear();
        lastTabHash    = "";
        puzzleStopped  = false;
        dungeonStarted = false;
    }

    public static int baseHeight(Minecraft mc) {
        return PREVIEW_LINES_COUNT * (mc.font.lineHeight + 2);
    }

    public static int baseWidth(Minecraft mc) {
        List<Component> lines = puzzleLines.isEmpty() ? FAKE_LINES : reveal(puzzleLines);
        int max = 0;
        for (Component c : lines) max = Math.max(max, mc.font.width(c));
        return max;
    }

    public static void renderForEdit(GuiGraphics gfx, Minecraft mc) {
        renderLines(gfx, mc, puzzleLines.isEmpty() ? FAKE_LINES : reveal(puzzleLines));
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            boolean either = DataStore.settings.puzzleOverlay || DataStore.settings.puzzleOverlayAfterMort
                || DataStore.settings.puzzleOverlayBeforeMort;
            if (!either || puzzleStopped) return;
            if (++tick % 15 != 0) return;
            scanTab(Minecraft.getInstance());
        });

        HudRenderCallback.EVENT.register((gfx, delta) -> {
            if (!DataStore.settings.puzzleOverlay && !DataStore.settings.puzzleOverlayAfterMort
                && !DataStore.settings.puzzleOverlayBeforeMort) return;
            if (DataStore.settings.puzzleOverlayAfterMort && !dungeonStarted) return;
            if (DataStore.settings.puzzleOverlayBeforeMort && dungeonStarted) return;

            List<Component> active = puzzleLines;
            if (active.isEmpty()) {
                if (!DataStore.settings.puzzleOverlayBossHold || !MapColors.peeking() || bossHoldLines.isEmpty()) return;
                active = bossHoldLines;
            }
            renderLines(gfx, Minecraft.getInstance(), reveal(active));
        });
    }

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

        if (header == null && found.isEmpty()) {
            if (!puzzleLines.isEmpty()) { puzzleLines.clear(); lastTabHash = ""; }
            return;
        }

        if (header != null) found.addFirst(header);

        String hash = buildHash(found);
        if (hash.equals(lastTabHash)) return;
        lastTabHash = hash;

        puzzleLines.clear();
        puzzleLines.addAll(found);
    }

    private static void renderLines(GuiGraphics gfx, Minecraft mc, List<Component> lines) {
        if (lines.isEmpty()) return;

        float scale = Math.max(0.5f, Math.min(20.0f, DataStore.puzzleScale));
        int   lh    = mc.font.lineHeight + 2;

        var pose = gfx.pose();
        pose.pushMatrix();
        pose.translate(DataStore.puzzleX, DataStore.puzzleY);
        pose.scale(scale, scale);
        for (int i = 0; i < lines.size(); i++)
            gfx.drawString(mc.font, lines.get(i), 0, i * lh, 0xFFFFFFFF);
        pose.popMatrix();
    }

    /**
     * Cheater/peek reveal. In Legit Mode with the Map HUD Insight / peek key <b>not</b> held, nothing
     * changes. Two reveal styles, picked so a line never jumps:
     * <ul>
     *   <li><b>Cheater map</b> (Legit Mode off): re-order to the stable cheater scan order so a slot
     *       never moves when tab later discovers/reorders that puzzle.</li>
     *   <li><b>Legit Mode + peek</b> (holding the key): keep tab's order untouched and only swap each
     *       "???" for its red name in place, so pressing/releasing the key never shifts a line.</li>
     * </ul>
     */
    private static List<Component> reveal(List<Component> lines) {
        if (lines.isEmpty() || MapColors.legit()) return lines;
        return DataStore.settings.mapLegitMode ? revealInPlace(lines) : revealCheaterOrder(lines);
    }

    /** Legit Mode + peek: keep tab order, swap each "???" for a scanned name (red) in place. */
    private static List<Component> revealInPlace(List<Component> lines) {
        Set<String> shown = new HashSet<>();
        for (Component c : lines) {
            String t = c.getString().stripLeading();
            if (t.toLowerCase().contains("puzzles:") || t.startsWith("???")) continue;
            int colon = t.indexOf(':');
            if (colon > 0) shown.add(normalize(t.substring(0, colon)));
        }
        Deque<String> candidates = new ArrayDeque<>();
        Set<String> added = new HashSet<>();
        for (Room r : new ArrayList<>(Scan.puzzles)) {
            RoomData d = r.getData();
            if (d == null || d.getName() == null) continue;
            String key = normalize(d.getName());
            if (shown.contains(key) || !added.add(key)) continue;
            candidates.add(d.getName());
        }
        if (candidates.isEmpty()) return lines;

        List<Component> out = new ArrayList<>(lines.size());
        for (Component c : lines) {
            if (c.getString().stripLeading().startsWith("???") && !candidates.isEmpty()) {
                out.add(redReveal(candidates.poll()));
            } else {
                out.add(c);
            }
        }
        return out;
    }

    /** Cheater map: rebuild the list in the stable scan order (see {@link #reveal}). */
    private static List<Component> revealCheaterOrder(List<Component> lines) {
        List<String> cheaterOrder = new ArrayList<>();
        for (Room r : new ArrayList<>(Scan.puzzles)) {
            RoomData d = r.getData();
            if (d == null || d.getName() == null) continue;
            if (!cheaterOrder.contains(d.getName())) cheaterOrder.add(d.getName());
        }
        if (cheaterOrder.isEmpty()) return lines;

        Component header = null;
        int puzzleCount = 0;
        Map<String, Component> discovered = new LinkedHashMap<>();
        for (Component c : lines) {
            String t = c.getString().stripLeading();
            if (t.toLowerCase().contains("puzzles:")) { header = c; continue; }
            puzzleCount++;
            if (t.startsWith("???")) continue;
            int colon = t.indexOf(':');
            if (colon > 0) discovered.put(normalize(t.substring(0, colon)), c);
        }
        if (puzzleCount == 0) return lines;

        List<Component> out = new ArrayList<>();
        if (header != null) out.add(header);
        int placed = 0;
        Set<String> placedKeys = new HashSet<>();

        for (String name : cheaterOrder) {
            if (placed >= puzzleCount) break;
            String key = normalize(name);
            Component tabLine = discovered.get(key);
            out.add(tabLine != null ? tabLine : redReveal(name));
            placedKeys.add(key);
            placed++;
        }
        for (Map.Entry<String, Component> e : discovered.entrySet()) {
            if (placed >= puzzleCount) break;
            if (placedKeys.add(e.getKey())) { out.add(e.getValue()); placed++; }
        }
        for (Component c : lines) {
            if (placed >= puzzleCount) break;
            String t = c.getString().stripLeading();
            if (t.toLowerCase().contains("puzzles:") || !t.startsWith("???")) continue;
            out.add(c);
            placed++;
        }
        return out;
    }

    private static String normalize(String s) {
        return s.toLowerCase().replaceAll("[^a-z0-9]", "");
    }

    /** A scanned-but-undiscovered puzzle: " &lt;name&gt;: [✦]" with the name in red. */
    private static MutableComponent redReveal(String name) {
        return Component.literal(" " + name + ": ").withStyle(s -> s.withColor(0xFF5555))
            .append(Component.literal("[").withStyle(s -> s.withColor(0xAAAAAA)))
            .append(Component.literal("✦").withStyle(s -> s.withColor(0xFFAA00)))
            .append(Component.literal("]").withStyle(s -> s.withColor(0xAAAAAA)));
    }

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
