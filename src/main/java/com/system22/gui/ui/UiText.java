package com.system22.gui.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import java.util.HashMap;
import java.util.Map;

public final class UiText {

    public enum Font {
        R9(1f, false), R10(1f, false), M10(1f, false), SB10(1f, true), SB12(1.2f, true), SB16(1.6f, true);

        final float target;
        final boolean bold;
        public int size = 9;
        public float scale = 1f;

        Font(float target, boolean bold) { this.target = target; this.bold = bold; }
    }

    private static float unit = -1f;
    private static final Map<String, Float> WIDTHS = new HashMap<>();

    private UiText() {}

    public static void setUnit(float u) {
        if (u == unit) return;
        unit = u;
        WIDTHS.clear();
        int body = Math.max(1, Math.round(u));
        for (Font f : Font.values()) {
            int px = Math.max(body, Math.round(f.target * u));
            if (f == Font.SB16) px = Math.max(px, body + 1);
            f.scale = px / u;
            f.size = Math.round(9 * f.scale);
        }
    }

    public static Component comp(String s, Font f) {
        return Component.literal(s);
    }

    private static boolean heavy(Font f) {
        return f.bold && f.scale * unit >= 2f;
    }

    public static float width(String s, Font f) {
        if (s.isEmpty()) return 0f;
        String k = f.name() + '\u0000' + s;
        Float w = WIDTHS.get(k);
        if (w == null) {
            if (WIDTHS.size() > 4096) WIDTHS.clear();
            w = Minecraft.getInstance().font.width(comp(s, f)) * f.scale + (heavy(f) ? 1f / unit : 0f);
            WIDTHS.put(k, w);
        }
        return w;
    }

    private static float snap(float v) { return unit > 0 ? Math.round(v * unit) / unit : v; }

    public static void draw(GuiGraphicsExtractor g, String s, float x, float y, int color, Font f) {
        if (s.isEmpty() || (color >>> 24) == 0) return;
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(snap(x), snap(y));
        pose.scale(f.scale, f.scale);
        Component c = comp(s, f);
        g.text(Minecraft.getInstance().font, c, 0, 0, color, false);
        if (heavy(f)) {
            pose.translate(1f / (unit * f.scale), 0);
            g.text(Minecraft.getInstance().font, c, 0, 0, color, false);
        }
        pose.popMatrix();
    }

    public static void drawMid(GuiGraphicsExtractor g, String s, float x, float cy, int color, Font f) {
        draw(g, s, x, cy - 4f * f.scale, color, f);
    }

    public static void drawMidCentered(GuiGraphicsExtractor g, String s, float cx, float cy, int color, Font f) {
        drawMid(g, s, cx - (width(s, f) - f.scale) / 2f, cy, color, f);
    }

    public static void drawMidRight(GuiGraphicsExtractor g, String s, float rx, float cy, int color, Font f) {
        drawMid(g, s, rx - width(s, f), cy, color, f);
    }

    public static String ellipsize(String s, float maxW, Font f) {
        if (width(s, f) <= maxW) return s;
        String dots = "...";
        float dw = width(dots, f);
        int lo = 0, hi = s.length();
        while (lo < hi) {
            int mid = (lo + hi + 1) / 2;
            if (width(s.substring(0, mid), f) + dw <= maxW) lo = mid;
            else hi = mid - 1;
        }
        return s.substring(0, lo).stripTrailing() + dots;
    }

    public static boolean searchMatch(String hay, String query) {
        String h = words(hay);
        for (String w : words(query).split(" ")) if (!w.isEmpty() && !h.contains(w)) return false;
        return true;
    }

    public static int soundRank(String id, String q) {
        if (id.equals(q) || id.equals("minecraft:" + q)) return 0;
        String last = id.substring(id.lastIndexOf('.') + 1);
        if (last.equals(q)) return 1;
        if (id.endsWith("." + q) || id.endsWith("_" + q) || id.endsWith(":" + q)) return 2;
        if (last.startsWith(q)) return 3;
        if (id.contains("." + q) || id.contains("_" + q) || id.contains(":" + q)) return 4;
        return wordStarts(id, q) ? 5 : 6;
    }

    private static boolean wordStarts(String hay, String query) {
        String h = " " + words(hay);
        for (String w : words(query).split(" ")) if (!w.isEmpty() && !h.contains(" " + w)) return false;
        return true;
    }

    private static String words(String s) {
        return s.toLowerCase(java.util.Locale.ROOT).replaceAll("[._:/\\s]+", " ").trim();
    }
}
