package com.system22.gui.ui;

import com.system22.util.SmoothShapes;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class Icons {

    private static final float PI = (float) Math.PI;

    private Icons() {}

    private record P(GuiGraphicsExtractor g, float cx, float cy, float s, int c) {
        float x(float u) { return cx + (u - 6f) * s; }
        float y(float v) { return cy + (v - 6f) * s; }
        void line(float x0, float y0, float x1, float y1, float w) { SmoothShapes.line(g, x(x0), y(y0), x(x1), y(y1), w * s, c); }
        void disc(float u, float v, float r) { SmoothShapes.disc(g, x(u), y(v), r * s, c); }
        void ring(float u, float v, float r, float w) { SmoothShapes.ring(g, x(u), y(v), (r - w / 2f) * s, (r + w / 2f) * s, c); }
        void arc(float u, float v, float r, float w, float a0, float a1) {
            SmoothShapes.ring(g, x(u), y(v), (r - w / 2f) * s, (r + w / 2f) * s, new float[]{a0}, new float[]{a1}, new int[]{c});
        }
        void rect(float u0, float v0, float u1, float v1, float r) { SmoothShapes.rect(g, x(u0), y(v0), x(u1), y(v1), r * s, c); }
        void frame(float u0, float v0, float u1, float v1, float r, float w) { SmoothShapes.stroke(g, x(u0), y(v0), x(u1), y(v1), r * s, w * s, c); }
        void tri(float ax, float ay, float bx, float by, float qx, float qy) { SmoothShapes.triangle(g, x(ax), y(ay), x(bx), y(by), x(qx), y(qy), c); }
    }

    private static P p(GuiGraphicsExtractor g, float cx, float cy, float size, int color) {
        return new P(g, cx, cy, size / 12f, color);
    }

    public static void tile(GuiGraphicsExtractor g, float cx, float cy, float s, int[] grad, String icon) {
        float r = s * 0.28f;
        SmoothShapes.gradient(g, cx - s / 2, cy - s / 2, cx + s / 2, cy + s / 2, r, grad[0], grad[1], false);
        SmoothShapes.stroke(g, cx - s / 2, cy - s / 2, cx + s / 2, cy + s / 2, r, Math.max(0.5f, s / 36f), 0x59FFFFFF, 0x00FFFFFF, 0.28f);
        draw(icon, g, cx, cy, s * 0.66f, 0xFFFFFFFF);
    }

    public static void draw(String key, GuiGraphicsExtractor g, float cx, float cy, float size, int color) {
        switch (key) {
            case "general" -> gear(g, cx, cy, size, color);
            case "dungeon" -> gate(g, cx, cy, size, color);
            case "boss"    -> shield7(g, cx, cy, size, color);
            case "misc"    -> sparkles(g, cx, cy, size, color);
            case "dev"     -> brackets(g, cx, cy, size, color);
            case "look"    -> halfCircle(g, cx, cy, size, color);
            case "hud"     -> hud(g, cx, cy, size, color);
            case "idea"    -> bulb(g, cx, cy, size, color);
            case "update"  -> download(g, cx, cy, size, color);
            case "check"   -> check(g, cx, cy, size, color);
            case "cog"     -> cog(g, cx, cy, size, color);
            default        -> glyph(key, p(g, cx, cy, size, color));
        }
    }

    private static void glyph(String key, P p) {
        switch (key) {
            case "clock" -> { p.ring(6, 6, 4.6f, 1.2f); p.line(6, 6, 6, 3.3f, 1.2f); p.line(6, 6, 8.1f, 7.3f, 1.2f); }
            case "stopwatch" -> {
                p.ring(6, 6.9f, 3.9f, 1.2f);
                p.line(6, 6.9f, 6, 4.6f, 1.1f);
                p.rect(4.9f, 1f, 7.1f, 2.1f, 0.4f);
                p.line(6, 2f, 6, 3f, 1f);
                p.line(9.1f, 3.4f, 9.9f, 2.6f, 1f);
            }
            case "title" -> { p.line(2.4f, 2.6f, 9.6f, 2.6f, 1.5f); p.line(6, 2.6f, 6, 10f, 1.5f); }
            case "gauge" -> { p.arc(6, 8f, 4.8f, 1.2f, PI, 2 * PI); p.line(6, 8f, 8.6f, 4.6f, 1.2f); p.disc(6, 8f, 1.2f); }
            case "eye", "eyeSlash" -> {
                p.arc(6, 10.6f, 6.2f, 1.1f, 1.25f * PI, 1.75f * PI);
                p.arc(6, 1.4f, 6.2f, 1.1f, 0.25f * PI, 0.75f * PI);
                p.disc(6, 6, 1.6f);
                if (key.equals("eyeSlash")) p.line(2f, 2f, 10f, 10f, 1.2f);
            }
            case "list" -> {
                for (int i = 0; i < 3; i++) {
                    float v = 3.3f + i * 2.7f;
                    p.disc(2.6f, v, 0.85f);
                    p.line(4.6f, v, 10f, v, 1.2f);
                }
            }
            case "prompt" -> {
                p.frame(1.2f, 2f, 10.8f, 10f, 1.4f, 1.1f);
                p.line(3.4f, 4.7f, 5.2f, 6.1f, 1.1f);
                p.line(5.2f, 6.1f, 3.4f, 7.5f, 1.1f);
                p.line(6.2f, 7.7f, 8.7f, 7.7f, 1.1f);
            }
            case "star" -> {
                float[] xs = new float[10], ys = new float[10];
                for (int i = 0; i < 10; i++) {
                    float r = i % 2 == 0 ? 5.2f : 2.1f, an = -PI / 2f + i * PI / 5f;
                    xs[i] = 6 + (float) Math.cos(an) * r;
                    ys[i] = 6.4f + (float) Math.sin(an) * r;
                }
                for (int i = 0; i < 10; i++) p.tri(6, 6.4f, xs[i], ys[i], xs[(i + 1) % 10], ys[(i + 1) % 10]);
            }
            case "gem" -> {
                p.tri(3f, 2.5f, 9f, 2.5f, 6f, 4.8f);
                p.tri(3f, 2.5f, 1f, 4.8f, 6f, 4.8f);
                p.tri(9f, 2.5f, 11f, 4.8f, 6f, 4.8f);
                p.tri(1f, 4.8f, 11f, 4.8f, 6f, 10.6f);
            }
            case "map" -> {
                float w = 1.1f;
                p.line(1.5f, 3f, 4.5f, 2f, w); p.line(4.5f, 2f, 7.5f, 3f, w); p.line(7.5f, 3f, 10.5f, 2f, w);
                p.line(10.5f, 2f, 10.5f, 9f, w); p.line(10.5f, 9f, 7.5f, 10f, w); p.line(7.5f, 10f, 4.5f, 9f, w);
                p.line(4.5f, 9f, 1.5f, 10f, w); p.line(1.5f, 10f, 1.5f, 3f, w);
                p.line(4.5f, 2f, 4.5f, 9f, w); p.line(7.5f, 3f, 7.5f, 10f, w);
            }
            case "door" -> { p.frame(3f, 1.4f, 9f, 10.4f, 0.8f, 1.2f); p.disc(7.3f, 6.2f, 0.75f); p.line(1.5f, 10.6f, 10.5f, 10.6f, 1.1f); }
            case "key" -> { p.ring(3.9f, 6, 2.4f, 1.2f); p.line(6.3f, 6, 10.7f, 6, 1.2f); p.line(8.9f, 6, 8.9f, 8.1f, 1.2f); p.line(10.5f, 6, 10.5f, 7.6f, 1.2f); }
            case "grid" -> {
                for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) {
                    float u = 1.6f + i * 3.1f, v = 1.6f + j * 3.1f;
                    p.rect(u, v, u + 2.5f, v + 2.5f, 0.5f);
                }
            }
            case "flag" -> { p.line(2.8f, 1.4f, 2.8f, 10.8f, 1.2f); p.tri(3.3f, 1.8f, 10.2f, 4.3f, 3.3f, 6.8f); }
            case "party" -> {
                p.disc(4.2f, 3.9f, 1.9f);
                p.rect(0.9f, 6.9f, 7.5f, 10.4f, 2.8f);
                p.disc(8.4f, 4.6f, 1.6f);
                p.rect(8f, 7.4f, 11.4f, 10.4f, 1.6f);
            }
            case "chat", "bubble" -> { p.rect(1.3f, 1.8f, 10.7f, 8.4f, 2.4f); p.tri(3.2f, 7.6f, 6f, 7.6f, 2.6f, 10.8f); }
            case "bell" -> {
                p.disc(6, 5f, 3.3f);
                p.rect(2.7f, 5f, 9.3f, 8.4f, 0.3f);
                p.rect(1.6f, 8f, 10.4f, 9.1f, 0.5f);
                p.disc(6, 10.2f, 1f);
            }
            case "coins" -> {
                p.rect(2.3f, 7.7f, 9.7f, 9.6f, 0.95f);
                p.rect(2.3f, 5.1f, 9.7f, 7f, 0.95f);
                p.rect(2.3f, 2.5f, 9.7f, 4.4f, 0.95f);
            }
            case "flask" -> { p.disc(6, 7.7f, 3.3f); p.rect(5f, 1.8f, 7f, 5.2f, 0.3f); p.line(4.3f, 1.7f, 7.7f, 1.7f, 1.1f); }
            case "person", "personMinus" -> {
                boolean minus = key.equals("personMinus");
                float u = minus ? 4.8f : 6f;
                p.disc(u, 3.8f, 2.2f);
                p.rect(u - 4.1f, 7.1f, u + 4.1f, 11f, 3.4f);
                if (minus) p.line(8.6f, 4.3f, 11.2f, 4.3f, 1.2f);
            }
            case "target" -> {
                p.ring(6, 6, 4.3f, 1.1f);
                p.ring(6, 6, 1.9f, 1.1f);
                p.line(6, 0.8f, 6, 2.6f, 1.1f); p.line(6, 9.4f, 6, 11.2f, 1.1f);
                p.line(0.8f, 6, 2.6f, 6, 1.1f); p.line(9.4f, 6, 11.2f, 6, 1.1f);
            }
            case "bars" -> {
                p.rect(1.6f, 7f, 3.8f, 10.4f, 0.5f);
                p.rect(4.9f, 4.4f, 7.1f, 10.4f, 0.5f);
                p.rect(8.2f, 1.8f, 10.4f, 10.4f, 0.5f);
            }
            case "play" -> p.tri(3.6f, 2f, 3.6f, 10f, 10.2f, 6f);
            case "lock" -> {
                p.arc(6, 5.2f, 2.6f, 1.3f, PI, 2 * PI);
                p.line(3.4f, 5.2f, 3.4f, 6.2f, 1.3f);
                p.line(8.6f, 5.2f, 8.6f, 6.2f, 1.3f);
                p.rect(2f, 6f, 10f, 10.6f, 1.2f);
            }
            case "undo", "redo" -> {
                boolean redo = key.equals("redo");
                float m = redo ? 12f : 0f, d = redo ? -1f : 1f, w = 1.35f;
                p.line(m + d * 4.6f, 2f, m + d * 2f, 4.6f, w);
                p.line(m + d * 2f, 4.6f, m + d * 4.6f, 7.2f, w);
                p.line(m + d * 2f, 4.6f, m + d * 7.2f, 4.6f, w);
                p.arc(m + d * 7.2f, 7.3f, 2.7f, w, redo ? PI / 2f : -PI / 2f, redo ? 1.5f * PI : PI / 2f);
                p.line(m + d * 7.2f, 10f, m + d * 5.2f, 10f, w);
            }
            case "center" -> { p.line(6f, 1f, 6f, 11f, 1.35f); p.rect(2f, 3.6f, 10f, 8.4f, 1.1f); }
            case "reset" -> {
                p.arc(6f, 6.2f, 4f, 1.35f, -0.17f * PI, 1.5f * PI);
                p.disc(6f, 2.2f, 0.67f);
                p.line(9.9f, 1.5f, 9.6f, 4.2f, 1.35f);
                p.line(9.6f, 4.2f, 6.9f, 4f, 1.35f);
            }
            case "note" -> {
                p.disc(4f, 9f, 1.9f);
                p.line(5.4f, 9f, 5.4f, 1.9f, 1.2f);
                p.line(5.4f, 2f, 9.4f, 3.4f, 1.3f);
                p.line(5.4f, 3.6f, 9.4f, 5f, 1.3f);
            }
            case "drop" -> { p.disc(6, 7.6f, 3.2f); p.tri(6f, 1.2f, 3.2f, 6.6f, 8.8f, 6.6f); }
            case "funnel" -> { p.tri(1.4f, 2f, 10.6f, 2f, 6f, 7f); p.rect(5f, 6f, 7f, 10.6f, 0.4f); }
            case "book" -> { p.frame(2.2f, 1.4f, 9.8f, 10.6f, 1.1f, 1.2f); p.line(4.4f, 1.6f, 4.4f, 10.4f, 1.1f); p.line(4.4f, 8.4f, 9.6f, 8.4f, 1f); }
            default -> {}
        }
    }

    public static void gear(GuiGraphicsExtractor g, float cx, float cy, float size, int color) {
        P p = p(g, cx, cy, size, color);
        p.disc(6, 6, 1.1f);
        cog(g, cx, cy, size, color);
    }

    public static void cog(GuiGraphicsExtractor g, float cx, float cy, float size, int color) {
        P p = p(g, cx, cy, size, color);
        p.ring(6, 6, 3.1f, 1.6f);
        var pose = g.pose();
        for (int i = 0; i < 8; i++) {
            pose.pushMatrix();
            pose.translate(cx, cy);
            pose.rotate(i * PI / 4f);
            SmoothShapes.rect(g, -0.85f * p.s(), -5.3f * p.s(), 0.85f * p.s(), -3.1f * p.s(), 0.4f * p.s(), color);
            pose.popMatrix();
        }
    }

    public static void gate(GuiGraphicsExtractor g, float cx, float cy, float size, int color) {
        P p = p(g, cx, cy, size, color);
        p.arc(6, 5.6f, 3.4f, 1.4f, PI, 2 * PI);
        p.line(2.6f, 5.6f, 2.6f, 10.6f, 1.4f);
        p.line(9.4f, 5.6f, 9.4f, 10.6f, 1.4f);
        p.line(1.4f, 10.6f, 10.6f, 10.6f, 1.1f);
        p.line(4.6f, 5.4f, 4.6f, 10.6f, 1f);
        p.line(6f, 4.4f, 6f, 10.6f, 1f);
        p.line(7.4f, 5.4f, 7.4f, 10.6f, 1f);
        p.line(3.2f, 7.4f, 8.8f, 7.4f, 1f);
    }

    public static void shield7(GuiGraphicsExtractor g, float cx, float cy, float size, int color) {
        P p = p(g, cx, cy, size, color);
        float w = 1.3f;
        p.line(6f, 1.2f, 10.1f, 2.7f, w);
        p.line(6f, 1.2f, 1.9f, 2.7f, w);
        p.line(10.1f, 2.7f, 10.1f, 5.8f, w);
        p.line(1.9f, 2.7f, 1.9f, 5.8f, w);
        float lx = 10.1f, ly = 5.8f, rx = 1.9f, ry = 5.8f;
        for (int i = 1; i <= 6; i++) {
            float t = i / 6f;
            float nx = quad(10.1f, 9.6f, 6f, t), ny = quad(5.8f, 9.1f, 10.9f, t);
            float mx = quad(1.9f, 2.4f, 6f, t), my = quad(5.8f, 9.1f, 10.9f, t);
            p.line(lx, ly, nx, ny, w);
            p.line(rx, ry, mx, my, w);
            lx = nx; ly = ny; rx = mx; ry = my;
        }
        p.line(4.3f, 4.1f, 7.7f, 4.1f, 1.4f);
        p.line(7.7f, 4.1f, 5.7f, 8.3f, 1.4f);
    }

    private static float quad(float a, float b, float c, float t) {
        float u = 1f - t;
        return u * u * a + 2 * u * t * b + t * t * c;
    }

    public static void sparkles(GuiGraphicsExtractor g, float cx, float cy, float size, int color) {
        P p = p(g, cx, cy, size, color);
        star(p, 5f, 5.6f, 4f, 1f);
        star(p, 9.3f, 8.1f, 1.5f, 0.5f);
        p.disc(9.4f, 2.5f, 0.9f);
    }

    private static void star(P p, float ux, float vy, float outer, float inner) {
        float[][] pts = {
                {ux, vy - outer}, {ux + inner, vy - inner}, {ux + outer, vy}, {ux + inner, vy + inner},
                {ux, vy + outer}, {ux - inner, vy + inner}, {ux - outer, vy}, {ux - inner, vy - inner}};
        for (int i = 0; i < pts.length; i++) {
            float[] a = pts[i], b = pts[(i + 1) % pts.length];
            p.tri(ux, vy, a[0], a[1], b[0], b[1]);
        }
    }

    public static void brackets(GuiGraphicsExtractor g, float cx, float cy, float size, int color) {
        P p = p(g, cx, cy, size, color);
        p.line(4.4f, 3f, 1.8f, 6f, 1.4f);
        p.line(1.8f, 6f, 4.4f, 9f, 1.4f);
        p.line(7.6f, 3f, 10.2f, 6f, 1.4f);
        p.line(10.2f, 6f, 7.6f, 9f, 1.4f);
    }

    public static void halfCircle(GuiGraphicsExtractor g, float cx, float cy, float size, int color) {
        P p = p(g, cx, cy, size, color);
        p.ring(6, 6, 4.2f, 1.3f);
        SmoothShapes.ring(g, p.x(6), p.y(6), 0f, 4.2f * p.s(), new float[]{-PI / 2f}, new float[]{PI / 2f}, new int[]{color});
    }

    public static void hud(GuiGraphicsExtractor g, float cx, float cy, float size, int color) {
        P p = p(g, cx, cy, size, color);
        p.frame(1.4f, 2.2f, 10.6f, 9.8f, 1.4f, 1.2f);
        p.rect(2.9f, 3.7f, 5.9f, 5.4f, 0.4f);
        p.rect(6.2f, 6.6f, 9.2f, 8.3f, 0.4f);
    }

    public static void bulb(GuiGraphicsExtractor g, float cx, float cy, float size, int color) {
        P p = p(g, cx, cy, size, color);
        p.disc(6f, 4.5f, 3.2f);
        p.rect(4.1f, 5.6f, 7.9f, 8.4f, 0.5f);
        p.line(4.4f, 9.6f, 7.6f, 9.6f, 1f);
        p.line(4.9f, 10.9f, 7.1f, 10.9f, 1f);
    }

    public static void download(GuiGraphicsExtractor g, float cx, float cy, float size, int color) {
        P p = p(g, cx, cy, size, color);
        p.line(6f, 1.8f, 6f, 7.8f, 1.4f);
        p.line(3.4f, 5.4f, 6f, 8f, 1.4f);
        p.line(6f, 8f, 8.6f, 5.4f, 1.4f);
        p.line(2.6f, 10.2f, 9.4f, 10.2f, 1.4f);
    }

    public static void search(GuiGraphicsExtractor g, float cx, float cy, float size, int color) {
        P p = p(g, cx, cy, size, color);
        p.ring(5f, 5f, 3.3f, 1.4f);
        p.line(7.5f, 7.5f, 10.4f, 10.4f, 1.5f);
    }

    public static void chevron(GuiGraphicsExtractor g, float cx, float cy, float size, int color, int dir) {
        P p = p(g, cx, cy, size, color);
        float w = 1.5f;
        switch (dir) {
            case 0 -> { p.line(7.5f, 3f, 4.5f, 6f, w); p.line(4.5f, 6f, 7.5f, 9f, w); }
            case 1 -> { p.line(4.5f, 3f, 7.5f, 6f, w); p.line(7.5f, 6f, 4.5f, 9f, w); }
            case 2 -> { p.line(3f, 4.5f, 6f, 7.5f, w); p.line(6f, 7.5f, 9f, 4.5f, w); }
            default -> { p.line(3f, 7.5f, 6f, 4.5f, w); p.line(6f, 4.5f, 9f, 7.5f, w); }
        }
    }

    public static void upDown(GuiGraphicsExtractor g, float cx, float cy, float size, int color) {
        P p = p(g, cx, cy, size, color);
        p.line(3.6f, 4.8f, 6f, 2.6f, 1.3f);
        p.line(6f, 2.6f, 8.4f, 4.8f, 1.3f);
        p.line(3.6f, 7.2f, 6f, 9.4f, 1.3f);
        p.line(6f, 9.4f, 8.4f, 7.2f, 1.3f);
    }

    public static void check(GuiGraphicsExtractor g, float cx, float cy, float size, int color) {
        P p = p(g, cx, cy, size, color);
        p.line(2.5f, 6.3f, 5f, 8.8f, 1.6f);
        p.line(5f, 8.8f, 9.6f, 3.4f, 1.6f);
    }

    public static void cross(GuiGraphicsExtractor g, float cx, float cy, float size, int color, float w) {
        P p = p(g, cx, cy, size, color);
        p.line(3f, 3f, 9f, 9f, w);
        p.line(9f, 3f, 3f, 9f, w);
    }

    public static void minus(GuiGraphicsExtractor g, float cx, float cy, float size, int color, float w) {
        P p = p(g, cx, cy, size, color);
        p.line(2.8f, 6f, 9.2f, 6f, w);
    }

    public static void plus(GuiGraphicsExtractor g, float cx, float cy, float size, int color, float w) {
        P p = p(g, cx, cy, size, color);
        p.line(2.8f, 6f, 9.2f, 6f, w);
        p.line(6f, 2.8f, 6f, 9.2f, w);
    }

    public static void expand(GuiGraphicsExtractor g, float cx, float cy, float size, int color) {
        P p = p(g, cx, cy, size, color);
        p.tri(3f, 3f, 7.4f, 3f, 3f, 7.4f);
        p.tri(9f, 9f, 4.6f, 9f, 9f, 4.6f);
    }

    public static void info(GuiGraphicsExtractor g, float cx, float cy, float size, int color) {
        P p = p(g, cx, cy, size, color);
        p.ring(6, 6, 5f, 1f);
        p.disc(6f, 3.7f, 0.75f);
        p.line(6f, 5.6f, 6f, 8.8f, 1.2f);
    }

    public static void sun(GuiGraphicsExtractor g, float cx, float cy, float size, int color) {
        P p = p(g, cx, cy, size, color);
        p.disc(6, 6, 2.2f);
        for (int i = 0; i < 8; i++) {
            float a = i * PI / 4f;
            float x0 = 6 + (float) Math.cos(a) * 4f, y0 = 6 + (float) Math.sin(a) * 4f;
            float x1 = 6 + (float) Math.cos(a) * 5.3f, y1 = 6 + (float) Math.sin(a) * 5.3f;
            p.line(x0, y0, x1, y1, 1.4f);
        }
    }

    public static void moon(GuiGraphicsExtractor g, float cx, float cy, float size, int color) {
        P p = p(g, cx, cy, size, color);
        SmoothShapes.crescent(g, p.x(6), p.y(6), 4.6f * p.s(), p.x(8.4f), p.y(4f), 3.8f * p.s(), color);
    }

    public static void question(GuiGraphicsExtractor g, float cx, float cy, float size, int color) {
        P p = p(g, cx, cy, size, color);
        p.arc(6f, 4.6f, 2.2f, 1.3f, PI, 2.3f * PI);
        p.line(7.4f, 6.2f, 6f, 7.4f, 1.3f);
        p.line(6f, 7.4f, 6f, 8f, 1.3f);
        p.disc(6f, 10f, 0.8f);
    }
}
