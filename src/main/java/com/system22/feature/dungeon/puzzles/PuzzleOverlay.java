package com.system22.feature.dungeon.puzzles;

import com.system22.data.DataStore;
import com.system22.feature.dungeon.map.DungeonState;
import com.system22.feature.dungeon.map.MapColors;
import com.system22.feature.dungeon.map.MapHud;
import com.system22.feature.dungeon.map.Room;
import com.system22.feature.dungeon.map.RoomData;
import com.system22.feature.dungeon.map.Scan;
import com.system22.util.ErrorReport;
import com.system22.util.Location;
import com.system22.util.ChatUtil;
import com.system22.util.GuiUtil;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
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

    private static final List<Component> puzzleLines = new ArrayList<>();
    private static final List<Component> bossHoldLines = new ArrayList<>();
    private static String  lastTabHash    = "";
    private static boolean puzzleStopped  = false;
    private static boolean dungeonStarted = false;
    private static int     scannedTab     = -1;
    private static boolean countOff       = false;

    private static final Pattern COUNT = Pattern.compile("\\((\\d{1,2})\\)");

    public static void onChatMessage(String raw) {
        if (!DataStore.settings.puzzleOverlay) return;
        if (raw.indexOf("entered") < 0 && raw.indexOf("[BOSS]") < 0 && raw.indexOf("Defeated") < 0) return;
        String plain = ChatUtil.stripColor(raw);
        if (plain.contains(DungeonState.MORT_KEY)) {
            dungeonStarted = true;
            scanTab(Minecraft.getInstance());
            return;
        }
        if (DungeonState.isBossEntry(plain)) {
            bossHoldLines.clear();
            bossHoldLines.addAll(puzzleLines);
            puzzleLines.clear();
            lastTabHash   = "";
            puzzleStopped = true;
            return;
        }
        if (plain.contains("Defeated ") && plain.contains(" in ")) {
            if (bossHoldLines.isEmpty()) bossHoldLines.addAll(puzzleLines);
            puzzleLines.clear();
            lastTabHash   = "";
            puzzleStopped = true;
        }
    }

    public static final List<String> ANCHORS = List.of(
        "Above, left",     "Above, center",     "Above, right",
        "Left side, top",  "Left side, middle", "Left side, bottom",
        "Right side, top", "Right side, middle", "Right side, bottom",
        "Below, left",     "Below, center",     "Below, right"
    );

    public static float[] tiedPos(float w, float h) {
        float[] b   = MapHud.tiedBounds();
        float   gap = 3f * b[4];
        int     a   = Math.max(0, Math.min(ANCHORS.size() - 1, DataStore.settings.puzzleMapAnchor));
        float x, y;
        if (a < 3 || a > 8) {
            x = switch (a % 3) {
                case 0  -> b[0];
                case 1  -> b[0] + (b[2] - w) / 2f;
                default -> b[0] + b[2] - w;
            };
            y = a < 3 ? b[1] - h - gap : b[1] + b[3] + gap;
        } else {
            x = a < 6 ? b[0] - w - gap : b[0] + b[2] + gap;
            y = switch ((a - 3) % 3) {
                case 0  -> b[1];
                case 1  -> b[1] + (b[3] - h) / 2f;
                default -> b[1] + b[3] - h;
            };
        }
        return new float[]{ x, y };
    }

    public static void onDisconnect() { onWorldLoad(); }

    public static void onWorldLoad() {
        puzzleLines.clear();
        bossHoldLines.clear();
        lastTabHash    = "";
        scannedTab     = -1;
        puzzleStopped  = false;
        dungeonStarted = false;
        countOff       = false;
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

    public static void renderForEdit(GuiGraphicsExtractor gfx, Minecraft mc) {
        renderLines(gfx, mc, puzzleLines.isEmpty() ? FAKE_LINES : reveal(puzzleLines));
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E723", "Puzzle Overlay", client -> {
            if (!DataStore.settings.puzzleOverlay || puzzleStopped) return;
            if (!DungeonState.isInDungeon()) {
                scannedTab = -1;
                if (!puzzleLines.isEmpty()) { puzzleLines.clear(); lastTabHash = ""; }
                return;
            }
            int changes = Location.tabChanges();
            if (changes == scannedTab) return;
            scannedTab = changes;
            scanTab(Minecraft.getInstance());
        }));

        HudElementRegistry.attachElementBefore(VanillaHudElements.SLEEP, Identifier.fromNamespaceAndPath("system22", "puzzle_overlay"), ErrorReport.hud("E757", "Puzzle Overlay HUD", (gfx, delta) -> {
            if (!DataStore.settings.puzzleOverlay) return;
            if (!DungeonState.isInDungeon()) return;
            if (DataStore.settings.puzzleMapTied && !DataStore.settings.mapEnabled) return;
            if (DataStore.settings.puzzleOverlayAfterMort && !dungeonStarted) return;
            if (DataStore.settings.puzzleOverlayBeforeMort && dungeonStarted) return;

            List<Component> active = puzzleLines;
            if (active.isEmpty()) {
                if (bossHoldLines.isEmpty()) return;
                if (DataStore.settings.puzzleUnloadOnBoss
                        && (!DataStore.settings.puzzleOverlayBossHold || !MapColors.peeking())) return;
                active = bossHoldLines;
            }
            renderLines(gfx, Minecraft.getInstance(), reveal(active));
        }));
    }

    private static void scanTab(Minecraft mc) {
        if (mc.getConnection() == null) return;

        Component header = null;
        List<Component> found = new ArrayList<>();

        for (PlayerInfo entry : mc.getConnection().getListedOnlinePlayers()) {
            Component comp = entry.getTabListDisplayName();
            if (comp == null) continue;
            String text = comp.getString();
            if (header == null && text.toLowerCase(Locale.ROOT).contains("puzzles:")) { header = comp; continue; }
            if (text.contains("[✦]") || text.contains("[✔]") || text.contains("[✖]") || text.contains("???")) found.add(comp);
        }

        if (header == null) {
            if (!puzzleLines.isEmpty()) { puzzleLines.clear(); lastTabHash = ""; }
            return;
        }

        found.addFirst(header);

        Matcher count = COUNT.matcher(header.getString());
        boolean off = count.find() && Integer.parseInt(count.group(1)) != found.size() - 1;
        if (off && countOff)
            ErrorReport.alert("E1317", "Puzzle Overlay", "tab list says " + count.group(1) + " puzzles but " + (found.size() - 1) + " puzzle lines were found");
        countOff = off;

        String hash = buildHash(found);
        if (hash.equals(lastTabHash)) return;
        lastTabHash = hash;

        puzzleLines.clear();
        puzzleLines.addAll(found);
    }

    private static void renderLines(GuiGraphicsExtractor gfx, Minecraft mc, List<Component> lines) {
        if (lines.isEmpty()) return;

        float scale = GuiUtil.clampScale(DataStore.puzzleOverlayHud.scale);
        int   lh    = mc.font.lineHeight + 2;

        float x = DataStore.puzzleOverlayHud.x, y = DataStore.puzzleOverlayHud.y;
        if (DataStore.settings.puzzleMapTied) {
            int max = 0;
            for (Component c : lines) max = Math.max(max, mc.font.width(c));
            float[] p = tiedPos(max * scale, lines.size() * lh * scale);
            x = p[0]; y = p[1];
        }

        var pose = gfx.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(scale, scale);
        for (int i = 0; i < lines.size(); i++)
            gfx.text(mc.font, lines.get(i), 0, i * lh, 0xFFFFFFFF);
        pose.popMatrix();
    }

    private static List<Component> revealCache = null;
    private static List<Component> revealSrc   = null;
    private static String  revealHash      = null;
    private static int     revealStamp     = 0;
    private static boolean revealLegitMode = false;

    private static int puzzleStamp() {
        int stamp = Scan.puzzles.size();
        for (Room r : Scan.puzzles) {
            RoomData d = r.getData();
            String name = d == null ? null : d.getName();
            stamp = stamp * 31 + (name == null ? 0 : name.hashCode());
        }
        return stamp;
    }

    private static List<Component> reveal(List<Component> lines) {
        if (lines.isEmpty() || MapColors.legit()) return lines;
        boolean legitMode = DataStore.settings.mapLegitMode;
        int stamp = puzzleStamp();
        if (revealCache != null && revealSrc == lines && revealStamp == stamp
                && revealLegitMode == legitMode && lastTabHash.equals(revealHash)) {
            return revealCache;
        }
        List<Component> out = legitMode ? revealInPlace(lines) : revealCheaterOrder(lines);
        revealCache     = out;
        revealSrc       = lines;
        revealStamp     = stamp;
        revealLegitMode = legitMode;
        revealHash      = lastTabHash;
        return out;
    }

    private static List<Component> revealInPlace(List<Component> lines) {
        Set<String> shown = new HashSet<>();
        for (Component c : lines) {
            String t = c.getString().stripLeading();
            if (t.toLowerCase(Locale.ROOT).contains("puzzles:") || t.startsWith("???")) continue;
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
            if (t.toLowerCase(Locale.ROOT).contains("puzzles:")) { header = c; continue; }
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
            if (t.toLowerCase(Locale.ROOT).contains("puzzles:") || !t.startsWith("???")) continue;
            out.add(c);
            placed++;
        }
        return out;
    }

    private static final Pattern NON_ALNUM = Pattern.compile("[^a-z0-9]");

    private static String normalize(String s) {
        return NON_ALNUM.matcher(s.toLowerCase(Locale.ROOT)).replaceAll("");
    }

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
