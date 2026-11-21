package com.system22.gui.ui;

import com.system22.util.SmoothShapes;
import java.util.function.DoubleConsumer;
import java.util.function.Function;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public record Slider(double min, double max, double step, Function<Double, String> fmt, DoubleConsumer onChange) {
    public static final float INSET = 8f;
    public static final float HEIGHT = 18f;

    public double snap(double v) {
        double c = Math.max(min, Math.min(max, v));
        double k = Math.round((c - min) / step);
        return Math.max(min, Math.min(max, min + k * step));
    }

    public double frac(double v) {
        return max <= min ? 0 : Math.max(0, Math.min(1, (v - min) / (max - min)));
    }

    public double valueAt(float px, float x, float w) {
        float span = Math.max(1f, w - 2 * INSET);
        double f = Math.max(0, Math.min(1, (px - x - INSET) / span));
        return snap(min + f * (max - min));
    }

    public double stepped(double v, int dir) {
        double k = (v - min) / step;
        double n = dir > 0 ? Math.floor(k + 1e-6) + 1 : Math.ceil(k - 1e-6) - 1;
        return snap(min + n * step);
    }

    public void set(double v) { onChange.accept(snap(v)); }

    public void step(double v, int dir) { onChange.accept(stepped(v, dir)); }

    public String text(double v) { return fmt.apply(snap(v)); }

    public static float spring(float t) {
        float u = Math.max(0f, Math.min(1f, t)) - 1f;
        return 1f + 2.70158f * u * u * u + 1.70158f * u * u;
    }

    public void draw(GuiGraphicsExtractor g, Theme t, float x, float cy, float w, double v, float held) {
        float s = spring(held);
        float th = 4f + s, kw = 16f + 4f * s, kh = 9f + 3f * s;
        float kx = x + INSET + (float) frac(v) * Math.max(1f, w - 2 * INSET);
        SmoothShapes.rect(g, x, cy - th / 2f, x + w, cy + th / 2f, th / 2f, t.light ? 0x24000000 : 0x29FFFFFF);
        if (kx > x) SmoothShapes.rect(g, x, cy - th / 2f, kx, cy + th / 2f, th / 2f, t.text);
        float sx0 = kx - kw / 2f + 1.5f, sx1 = kx + kw / 2f - 1.5f, sy0 = cy - kh / 2f + 2.5f, sy1 = cy + kh / 2f - 0.5f;
        SmoothShapes.halo(g, sx0, sy0, sx1, sy1, (sy1 - sy0) / 2f, 4.5f, 0x48000000);
        SmoothShapes.rect(g, kx - kw / 2f, cy - kh / 2f, kx + kw / 2f, cy + kh / 2f, kh / 2f, t.text);
    }
}
