/* Bestiary HUD is from kittycat by TurtleOnFire2: https://github.com/TurtleOnFire2/kittycat (CC0 1.0) */
/* Bestiary tiers (bestiary.json) are from NotEnoughUpdates-REPO: https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO (MIT) */
package com.system22.feature.general;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.system22.data.DataStore;
import com.system22.gui.ui.Theme;
import com.system22.util.ColorUtil;
import com.system22.util.ErrorReport;
import com.system22.util.GuiUtil;
import com.system22.util.SmoothShapes;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.StreamSupport;

public final class BestiaryHud {

    private BestiaryHud() {}

    private static final Pattern LINE = Pattern.compile("(.+) (\\d+): ([\\d,]+)/([\\d,]+)");
    private static final Pattern MAXED = Pattern.compile("(.+) (?:\\d+|[XVI]+): MAX");
    private static final int SCAN_TICKS = 20;
    private static final int LEVEL_UP_TICKS = 60;

    private static final float MIN_W = 140, PAD = 5, R = 3, GAP = 6, SPACE = 12, TXT = 9, BAR = 1;

    private record Row(String name, String level, String pct, String count, String rate, String eta, float frac, boolean idle, boolean levelUp) {}

    private static final List<Row> EXAMPLE = List.of(new Row("Golden Goblin", "9", "97.0%", "97/100", "1,200/h", "2m", 0.97f, false, false));

    private static final class Bestiary {
        int level, levelUp;
        long progress, next, start, last, ticks, idle;
        boolean active;
    }

    private static final Map<String, Bestiary> bestiaries = new LinkedHashMap<>();
    private static Map<String, List<int[]>> tiers;
    private static List<Row> rows = List.of();
    private static int tick;

    public static void register() {
        HudElementRegistry.attachElementBefore(VanillaHudElements.SLEEP, Identifier.fromNamespaceAndPath("system22", "bestiary_hud"), ErrorReport.hud("E777", "Bestiary HUD", (g, delta) -> {
            if (!DataStore.settings.bestiaryHud || rows.isEmpty()) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.gui.hud.isHidden()) return;
            draw(g, mc, rows);
        }));
        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E778", "Bestiary HUD", BestiaryHud::tick));
        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((client, world) -> {
            if (!DataStore.settings.bestiaryHudResetOnWorld) return;
            bestiaries.clear();
            rows = List.of();
        });
    }

    private static void tick(Minecraft mc) {
        if (!DataStore.settings.bestiaryHud) return;
        long timeout = (long) (DataStore.settings.bestiaryHudTimeout * 1200);
        for (Bestiary b : bestiaries.values()) {
            if (b.active) b.ticks++;
            if (++b.idle > timeout) b.active = false;
            if (b.levelUp > 0) b.levelUp--;
        }
        if (tick++ % SCAN_TICKS != 0 || mc.getConnection() == null) return;
        for (PlayerInfo info : mc.getConnection().getListedOnlinePlayers()) {
            Component name = info.getTabListDisplayName();
            if (name == null) continue;
            String line = ColorUtil.stripColors(name.getString()).strip();
            if (line.endsWith(": MAX")) {
                maxed(line);
                continue;
            }
            Matcher m = LINE.matcher(line);
            if (m.find()) read(m);
        }
        rows = build();
    }

    private static void maxed(String line) {
        Matcher m = MAXED.matcher(line);
        if (m.matches() && bestiaries.remove(m.group(1)) != null)
            ErrorReport.logOnce("E1609", "Bestiary HUD", "\"" + line + "\" is maxed, its row was removed");
    }

    private static void read(Matcher m) {
        long progress, next;
        int level;
        try {
            level = Integer.parseInt(m.group(2));
            progress = Long.parseLong(m.group(3).replace(",", ""));
            next = Long.parseLong(m.group(4).replace(",", ""));
        } catch (NumberFormatException e) {
            ErrorReport.alert("E1608", "Bestiary HUD", "numbers in the tab line didn't parse: " + m.group());
            return;
        }
        String name = m.group(1).trim();
        Bestiary b = bestiaries.get(name);
        if (b == null) {
            b = new Bestiary();
            b.start = progress;
            bestiaries.put(name, b);
        } else if (progress != b.last) {
            b.active = true;
            b.idle = 0;
            if (b.ticks == 0) b.start = progress;
        }
        if (b.level > 0 && level > b.level) {
            b.levelUp = LEVEL_UP_TICKS;
            if (b.next > 0 && progress < b.last && b.ticks > 0) b.start -= b.next;
        }
        b.level = level;
        b.progress = progress;
        b.next = next;
        b.last = progress;
    }

    private static List<Row> build() {
        List<Row> out = new ArrayList<>();
        for (var en : bestiaries.entrySet()) {
            Bestiary b = en.getValue();
            if (!b.active && DataStore.settings.bestiaryHudActiveOnly) continue;
            int max = DataStore.settings.bestiaryHudMax ? max(en.getKey(), b) : 0;
            long goal = max > 0 ? max : b.next;
            double pct = goal > 0 ? b.progress * 100.0 / goal : 0;
            String count = String.format(Locale.US, "%,d/", b.progress) + (max >= 1000 && max % 1000 == 0 ? max / 1000 + "k" : String.format(Locale.US, "%,d", goal));
            long perHour = perHour(b);
            boolean rate = b.active && perHour > 0;
            String perH = rate ? String.format(Locale.US, "%,d/h", perHour) : "";
            String eta = !b.active ? "Idle" : rate ? eta((goal - b.progress) / (double) perHour) : "-";
            out.add(new Row(en.getKey(), String.valueOf(b.level), String.format(Locale.US, "%.1f%%", pct), count, perH, eta,
                    (float) Math.min(1, pct / 100), !b.active, b.levelUp > 0));
        }
        return out;
    }

    private static int max(String name, Bestiary b) {
        if (tiers == null) tiers = readTiers();
        int max = 0;
        for (int[] t : tiers.getOrDefault(name, List.of())) {
            if (b.level < t.length && t[b.level] == b.next && b.progress <= b.next && (b.level == 0 || b.progress >= t[b.level - 1])) max = t[t.length - 1];
        }
        if (max == 0) ErrorReport.logOnce("E1620", "Bestiary HUD " + name, "no max known for \"" + name + " " + b.level + ": " + b.progress + "/" + b.next + "\", showing the next tier");
        return max;
    }

    private static Map<String, List<int[]>> readTiers() {
        Map<String, List<int[]>> out = new HashMap<>();
        ErrorReport.run("E1619", "Bestiary HUD Tiers", () -> {
            try (Reader r = new InputStreamReader(BestiaryHud.class.getResourceAsStream("/assets/system22/bestiary.json"), StandardCharsets.UTF_8)) {
                JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
                for (JsonElement e : o.getAsJsonArray("mobs")) {
                    JsonArray m = e.getAsJsonArray();
                    int cap = m.get(2).getAsInt();
                    out.computeIfAbsent(m.get(0).getAsString(), k -> new ArrayList<>()).add(StreamSupport.stream(
                            o.getAsJsonObject("brackets").getAsJsonArray(m.get(1).getAsString()).spliterator(), false).mapToInt(JsonElement::getAsInt).filter(v -> v <= cap).toArray());
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
        return out;
    }

    private static long perHour(Bestiary b) {
        long gained = b.progress - b.start;
        if (b.ticks == 0 || gained <= 0) return 0;
        return (long) (gained * 72000.0 / b.ticks);
    }

    private static String eta(double h) {
        return h < 1 / 60.0 ? (int) (h * 3600) + "s" : h < 1 ? (int) (h * 60) + "m" : String.format(Locale.US, h < 100 ? "%.1fh" : "%,.0fh", h);
    }

    public static void resetSession() {
        for (Bestiary b : bestiaries.values()) {
            b.ticks = 0;
            b.idle = 0;
            b.active = false;
        }
        rows = build();
    }

    private static String top(Row r) {
        return DataStore.settings.bestiaryHudLevel ? r.name + " " + r.level : r.name;
    }

    private static String bottomLeft(Row r) {
        var s = DataStore.settings;
        String c = s.bestiaryHudCount ? r.count : "", h = s.bestiaryHudRate ? r.rate : "";
        return c.isEmpty() ? h : h.isEmpty() ? c : c + " | " + h;
    }

    private static boolean hasBottom(Row r) {
        return !bottomLeft(r).isEmpty() || DataStore.settings.bestiaryHudEta;
    }

    private static float rowHeight(Row r) {
        return TXT + 1 + BAR + (hasBottom(r) ? 2 + TXT - 1 : 0);
    }

    private static float width(Font font, List<Row> list) {
        var s = DataStore.settings;
        float w = MIN_W;
        for (Row r : list) {
            float top = font.width(top(r)) + (s.bestiaryHudPercent ? SPACE + font.width(r.pct) : 0);
            float bottom = font.width(bottomLeft(r)) + (s.bestiaryHudEta ? SPACE + font.width(r.eta) : 0);
            w = Math.max(w, Math.max(top, bottom) + PAD * 2);
        }
        return (float) Math.ceil(w);
    }

    private static float height(List<Row> list) {
        float h = PAD * 2 - GAP;
        for (Row r : list) h += rowHeight(r) + GAP;
        return h;
    }

    private static void draw(GuiGraphicsExtractor g, Minecraft mc, List<Row> list) {
        Theme T = Theme.current();
        Font font = mc.font;
        boolean shadow = T.glass == Theme.GLASS_LIQUID && !T.light;
        int accent = T.accent(0);
        float w = width(font, list), h = height(list);
        float s = GuiUtil.clampScale(DataStore.bestiaryHud.scale);
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(DataStore.bestiaryHud.x, DataStore.bestiaryHud.y);
        pose.scale(s, s);
        SmoothShapes.rect(g, 0, 0, w, h, R, T.main);
        SmoothShapes.stroke(g, 0, 0, w, h, R, 0.5f, T.border);
        float y = PAD;
        for (Row r : list) {
            row(g, font, T, r, w, y, accent, shadow);
            y += rowHeight(r) + GAP;
        }
        pose.popMatrix();
    }

    private static void row(GuiGraphicsExtractor g, Font font, Theme T, Row r, float w, float y, int accent, boolean shadow) {
        var s = DataStore.settings;
        float a = r.idle ? 0.45f : 1f;
        int text = Theme.alpha(T.text, a), muted = Theme.alpha(T.muted, a), acc = Theme.alpha(accent, a);
        float left = PAD, right = w - PAD;
        text(g, font, r.name, left, y, text, shadow);
        if (s.bestiaryHudLevel) text(g, font, r.level, left + font.width(r.name + " "), y, acc, shadow);
        if (s.bestiaryHudPercent) text(g, font, r.pct, right - font.width(r.pct), y, r.levelUp ? acc : text, shadow);
        float by = y + TXT + 1;
        float frac = r.levelUp ? 1f : r.frac;
        SmoothShapes.rect(g, left, by, right, by + BAR, 0, Theme.alpha(T.light ? 0x24000000 : 0x29FFFFFF, a));
        if (frac > 0) SmoothShapes.rect(g, left, by, left + (right - left) * frac, by + BAR, 0, acc);
        if (!hasBottom(r)) return;
        float ly = by + BAR + 2;
        String bl = bottomLeft(r);
        if (!bl.isEmpty()) text(g, font, bl, left, ly, muted, shadow);
        if (s.bestiaryHudEta) text(g, font, r.eta, right - font.width(r.eta), ly, muted, shadow);
    }

    private static void text(GuiGraphicsExtractor g, Font font, String s, float x, float y, int color, boolean shadow) {
        g.text(font, s, Math.round(x), Math.round(y), color, shadow);
    }

    private static List<Row> preview() {
        return rows.isEmpty() ? EXAMPLE : rows;
    }

    public static void renderForEdit(GuiGraphicsExtractor g, Minecraft mc) {
        ErrorReport.run("E779", "Bestiary HUD", () -> draw(g, mc, preview()));
    }

    public static int previewWidth(Minecraft mc) {
        return (int) width(mc.font, preview());
    }

    public static int previewHeight() {
        return (int) Math.ceil(height(preview()));
    }
}
