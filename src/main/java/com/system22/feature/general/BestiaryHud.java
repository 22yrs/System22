/* Bestiary HUD is from kittycat by TurtleOnFire2: https://github.com/TurtleOnFire2/kittycat (CC0 1.0) */
package com.system22.feature.general;

import com.system22.data.DataStore;
import com.system22.gui.ui.Icons;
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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class BestiaryHud {

    private BestiaryHud() {}

    private static final Pattern LINE = Pattern.compile("(.+) (\\d+): ([\\d,]+)/([\\d,]+)");
    private static final Pattern MAXED = Pattern.compile("(.+) (?:\\d+|[XVI]+): MAX");
    private static final int SCAN_TICKS = 20;
    private static final int LEVEL_UP_TICKS = 60;

    private static final float MIN_W = 220, PAD = 6, R = 11, HEAD = 16, GAP = 5, ROW = 31, ROW_PAD = 8;
    private static final float RING = 10, RING_IN = 7.25f, RING_OUT = 9.75f, TILE_S = 13;
    private static final float TEXT_X = PAD + ROW_PAD + RING * 2 + 8;
    private static final float TAU = (float) (Math.PI * 2);
    private static final int[] TILE = {0xFF63D3FF, 0xFF1A8BE0};

    private record Row(String name, String level, String pct, String detail, String eta, float frac, boolean idle, boolean levelUp) {}

    private static final List<Row> EXAMPLE = List.of(new Row("Golden Goblin", "9", "97.0%", "97/100 | 1,200/h", "ETA 2m", 0.97f, false, false));

    private static final class Bestiary {
        int level, levelUp;
        long progress, next, start, last, ticks, idle;
        boolean active;
    }

    private static final Map<String, Bestiary> bestiaries = new LinkedHashMap<>();
    private static List<Row> rows = List.of();
    private static int active;
    private static int tick;

    public static void register() {
        HudElementRegistry.attachElementBefore(VanillaHudElements.SLEEP, Identifier.fromNamespaceAndPath("system22", "bestiary_hud"), ErrorReport.hud("E777", "Bestiary HUD", (g, delta) -> {
            if (!DataStore.settings.bestiaryHud || rows.isEmpty()) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.gui.hud.isHidden()) return;
            draw(g, mc, rows, active);
        }));
        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E778", "Bestiary HUD", BestiaryHud::tick));
        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((client, world) -> {
            if (!DataStore.settings.bestiaryHudResetOnWorld) return;
            bestiaries.clear();
            rows = List.of();
            active = 0;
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
        int on = 0;
        for (var en : bestiaries.entrySet()) {
            Bestiary b = en.getValue();
            if (b.active) on++;
            if (!b.active && DataStore.settings.bestiaryHudActiveOnly) continue;
            double pct = b.next > 0 ? b.progress * 100.0 / b.next : 0;
            String count = String.format(Locale.US, "%,d/%,d", b.progress, b.next);
            long perHour = perHour(b);
            boolean rate = b.active && perHour > 0;
            String detail = rate ? count + String.format(Locale.US, " | %,d/h", perHour) : count;
            String eta = !b.active ? "Idle" : rate ? "ETA " + eta((b.next - b.progress) / (double) perHour) : "-";
            out.add(new Row(en.getKey(), String.valueOf(b.level), String.format(Locale.US, "%.1f%%", pct), detail, eta,
                    (float) Math.min(1, pct / 100), !b.active, b.levelUp > 0));
        }
        active = on;
        return out;
    }

    private static long perHour(Bestiary b) {
        long gained = b.progress - b.start;
        if (b.ticks == 0 || gained <= 0) return 0;
        return (long) (gained * 72000.0 / b.ticks);
    }

    private static String eta(double h) {
        return h < 1 / 60.0 ? (int) (h * 3600) + "s" : h < 1 ? (int) (h * 60) + "m" : String.format(Locale.US, "%.1fh", h);
    }

    public static void resetSession() {
        for (Bestiary b : bestiaries.values()) {
            b.ticks = 0;
            b.idle = 0;
            b.active = false;
        }
        rows = build();
    }

    private static String levelText(Row r) {
        return "Level " + r.level;
    }

    private static float width(Font font, List<Row> list) {
        float w = MIN_W;
        for (Row r : list) {
            float top = font.width(r.name) + 10 + (r.levelUp ? font.width(levelText(r)) + 8 : font.width(r.pct));
            float bottom = font.width(r.detail) + 10 + font.width(r.eta);
            w = Math.max(w, TEXT_X + Math.max(top, bottom) + ROW_PAD + PAD);
        }
        return (float) Math.ceil(w);
    }

    private static float height(int n) {
        return PAD + HEAD + GAP + n * ROW + PAD;
    }

    private static void draw(GuiGraphicsExtractor g, Minecraft mc, List<Row> list, int on) {
        Theme T = Theme.current();
        Font font = mc.font;
        boolean liquid = T.glass == Theme.GLASS_LIQUID;
        boolean shadow = liquid && !T.light;
        int accent = T.light ? 0xFF128EB6 : 0xFF8BE9FD;
        float w = width(font, list), h = height(list.size());
        float s = GuiUtil.clampScale(DataStore.bestiaryHud.scale);
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(DataStore.bestiaryHud.x, DataStore.bestiaryHud.y);
        pose.scale(s, s);
        glass(g, T, liquid, w, h);
        float hy = PAD + HEAD / 2f;
        Icons.tile(g, PAD + 3 + TILE_S / 2f, hy, TILE_S, TILE, "book");
        text(g, font, "Bestiary", PAD + 3 + TILE_S + 6, hy - 4, T.text, shadow);
        String count = on + " Active";
        text(g, font, count, w - PAD - 3 - font.width(count), hy - 4, T.muted, shadow);
        float gy = PAD + HEAD + GAP;
        group(g, T, liquid, PAD, gy, w - PAD, gy + list.size() * ROW);
        for (int i = 0; i < list.size(); i++) row(g, font, T, list.get(i), i, w, gy + i * ROW, accent, shadow);
        pose.popMatrix();
    }

    public static void glass(GuiGraphicsExtractor g, Theme T, boolean liquid, float w, float h) {
        SmoothShapes.halo(g, 0, 3, w, h + 3, R, 10, T.light ? 0x1A000000 : 0x40000000);
        SmoothShapes.halo(g, 0, 0, w, h, R, 0.75f, T.light ? 0x14000000 : 0x33000000);
        SmoothShapes.rect(g, 0, 0, w, h, R, liquid ? (T.light ? 0xBDF6F6F9 : 0x940A0A0E) : T.main);
        if (liquid) {
            int sheen = T.light ? 0x40FFFFFF : 0x1FFFFFFF;
            SmoothShapes.gradient(g, 0, 0, w, h, R, sheen, sheen & 0xFFFFFF, false, 0.42f);
            SmoothShapes.gradient(g, 0, 0, w, h, R, Theme.alpha(sheen, 0.45f), sheen & 0xFFFFFF, true, 0.4f);
        }
        int top = liquid ? (T.light ? 0xF2FFFFFF : 0x80FFFFFF) : T.borderTop;
        int side = liquid ? (T.light ? 0xB3FFFFFF : 0x4DFFFFFF) : T.border;
        SmoothShapes.stroke(g, 0, 0, w, h, R, 0.5f, top, side, 0.5f);
    }

    public static void group(GuiGraphicsExtractor g, Theme T, boolean liquid, float x0, float y0, float x1, float y1) {
        SmoothShapes.rect(g, x0, y0, x1, y1, 8, liquid ? (T.light ? 0x73FFFFFF : 0x4D000000) : T.group);
        if (!liquid) return;
        int hi = T.light ? 0xB3FFFFFF : 0x1AFFFFFF;
        SmoothShapes.stroke(g, x0, y0, x1, y1, 8, 0.5f, hi, hi & 0xFFFFFF, 0.3f);
    }

    private static void row(GuiGraphicsExtractor g, Font font, Theme T, Row r, int i, float w, float y, int accent, boolean shadow) {
        float a = r.idle ? 0.45f : 1f;
        int text = Theme.alpha(T.text, a), muted = Theme.alpha(T.muted, a), acc = Theme.alpha(accent, a);
        float right = w - PAD - ROW_PAD;
        if (i > 0) SmoothShapes.rect(g, TEXT_X, y, right, y + 0.5f, 0, T.sep);

        float cx = PAD + ROW_PAD + RING + 0.5f, cy = y + ROW / 2f;
        float frac = r.levelUp ? 1f : r.frac;
        if (r.levelUp || frac >= 0.95f) SmoothShapes.radial(g, cx, cy, RING + 5, RING + 5, Theme.alpha(accent, 0.35f * a));
        SmoothShapes.ring(g, cx, cy, RING_IN, RING_OUT, Theme.alpha(T.light ? 0x1F000000 : 0x24FFFFFF, a));
        if (frac > 0) {
            float a0 = -TAU / 4, a1 = a0 + TAU * frac;
            SmoothShapes.ring(g, cx, cy, RING_IN, RING_OUT, new float[]{a0}, new float[]{a1}, new int[]{acc});
            if (frac < 1 && !r.idle) {
                float mid = (RING_IN + RING_OUT) / 2f, cap = (RING_OUT - RING_IN) / 2f;
                SmoothShapes.disc(g, cx + mid * (float) Math.cos(a0), cy + mid * (float) Math.sin(a0), cap, acc);
                SmoothShapes.disc(g, cx + mid * (float) Math.cos(a1), cy + mid * (float) Math.sin(a1), cap, acc);
            }
        }
        text(g, font, r.level, cx - (font.width(r.level) - 1) / 2f, cy - 4, text, shadow);

        float ty = y + 7;
        text(g, font, r.name, TEXT_X, ty, text, shadow);
        text(g, font, r.detail, TEXT_X, ty + 11, muted, shadow);
        if (r.levelUp) {
            String lv = levelText(r);
            float pw = font.width(lv) + 8;
            SmoothShapes.rect(g, right - pw, ty - 2, right, ty + 9, 5.5f, acc);
            text(g, font, lv, right - pw + 4, ty, T.onAccent, false);
        } else {
            text(g, font, r.pct, right - font.width(r.pct), ty, text, shadow);
        }
        text(g, font, r.eta, right - font.width(r.eta), ty + 11, muted, shadow);
    }

    public static void text(GuiGraphicsExtractor g, Font font, String s, float x, float y, int color, boolean shadow) {
        g.text(font, s, Math.round(x), Math.round(y), color, shadow);
    }

    private static List<Row> preview() {
        return rows.isEmpty() ? EXAMPLE : rows;
    }

    private static int previewActive() {
        return rows.isEmpty() ? 1 : active;
    }

    public static void renderForEdit(GuiGraphicsExtractor g, Minecraft mc) {
        ErrorReport.run("E779", "Bestiary HUD", () -> draw(g, mc, preview(), previewActive()));
    }

    public static int previewWidth(Minecraft mc) {
        return (int) width(mc.font, preview());
    }

    public static int previewHeight() {
        return (int) height(preview().size());
    }
}
