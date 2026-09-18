package com.system22.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import java.util.HashMap;
import java.util.Map;

public class GuiUtil {

    public static final float MIN_SCALE = 0.5f;
    public static final float MAX_SCALE = 20.0f;

    public static void drawScaled(GuiGraphicsExtractor g, Minecraft mc, String text,
                                  float x, float y, float scale,
                                  int color, boolean centered) {
        float s = clampScale(scale);
        int xOff = centered ? -mc.font.width(text) / 2 : 0;
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(s, s);
        g.text(mc.font, text, xOff, 0, color, true);
        pose.popMatrix();
    }

    public static void drawScaledComponent(GuiGraphicsExtractor g, Minecraft mc, Component text,
                                           float x, float y, float scale, boolean centered) {
        float s = clampScale(scale);
        int xOff = centered ? -mc.font.width(text) / 2 : 0;
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(s, s);
        g.text(mc.font, text, xOff, 0, 0xFFFFFFFF, true);
        pose.popMatrix();
    }

    public static void fillRounded(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int r, int color) {
        fillRoundedCorners(g, x1, y1, x2, y2, r, r, r, r, color);
    }

    public static void fillRoundedTop(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int r, int color) {
        fillRoundedCorners(g, x1, y1, x2, y2, r, r, 0, 0, color);
    }

    public static void fillRoundedBottom(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int r, int color) {
        fillRoundedCorners(g, x1, y1, x2, y2, 0, 0, r, r, color);
    }

    public static void fillRoundedCorners(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2,
                                          int rTL, int rTR, int rBR, int rBL, int color) {
        int w = x2 - x1, h = y2 - y1;
        int maxH = h / 2, maxW = w / 2;
        rTL = Math.min(rTL, Math.min(maxW, maxH));
        rTR = Math.min(rTR, Math.min(maxW, maxH));
        rBR = Math.min(rBR, Math.min(maxW, maxH));
        rBL = Math.min(rBL, Math.min(maxW, maxH));

        int topInset = Math.max(rTL, rTR);
        int botInset = Math.max(rBL, rBR);

        if (y1 + topInset < y2 - botInset) {
            g.fill(x1, y1 + topInset, x2, y2 - botInset, color);
        }
        if (topInset > 0) {
            g.fill(x1 + rTL, y1, x2 - rTR, y1 + topInset, color);
            if (rTL < topInset) g.fill(x1, y1 + rTL, x1 + rTL, y1 + topInset, color);
            if (rTR < topInset) g.fill(x2 - rTR, y1 + rTR, x2, y1 + topInset, color);
        }
        if (botInset > 0) {
            g.fill(x1 + rBL, y2 - botInset, x2 - rBR, y2, color);
            if (rBL < botInset) g.fill(x1, y2 - botInset, x1 + rBL, y2 - rBL, color);
            if (rBR < botInset) g.fill(x2 - rBR, y2 - botInset, x2, y2 - rBR, color);
        }

        if (rTL > 0) drawCornerAA(g, x1, y1, x1 + rTL, y1 + rTL, x1 + rTL, y1 + rTL, rTL, color);
        if (rTR > 0) drawCornerAA(g, x2 - rTR, y1, x2, y1 + rTR, x2 - rTR, y1 + rTR, rTR, color);
        if (rBR > 0) drawCornerAA(g, x2 - rBR, y2 - rBR, x2, y2, x2 - rBR, y2 - rBR, rBR, color);
        if (rBL > 0) drawCornerAA(g, x1, y2 - rBL, x1 + rBL, y2, x1 + rBL, y2 - rBL, rBL, color);
    }

    public static int scrollSteps(double sy) {
        if (sy > 0) return (int) Math.ceil(sy);
        if (sy < 0) return (int) Math.floor(sy);
        return 0;
    }

    public static void drawCircle(GuiGraphicsExtractor g, int cx, int cy, int color) {
        g.fill(cx - 2, cy - 1, cx + 3, cy + 2, color);
        g.fill(cx - 1, cy - 2, cx + 2, cy + 3, color);
    }

    public static void drawTrafficLights(GuiGraphicsExtractor g, int px, int dy) {
        drawCircle(g, px + 12, dy, 0xFFFF5F56);
        drawCircle(g, px + 26, dy, 0xFFFFBD2E);
        drawCircle(g, px + 40, dy, 0xFF27C93F);
    }

    public static void drawPanelChrome(GuiGraphicsExtractor g, int px, int py, int w, int panelH, int titleH,
                                       int borderColor, int bgColor, int titlebarColor) {
        fillRounded(g, px - 1, py - 1, px + w + 1, py + panelH + 1, 11, borderColor);
        fillRounded(g, px, py, px + w, py + panelH, 10, bgColor);
        fillRoundedTop(g, px, py, px + w, py + titleH, 10, titlebarColor);
        drawTrafficLights(g, px, py + titleH / 2);
    }

    public static void drawButton(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h, String txt,
                                  int mx, int my, int accentColor, int borderColor, int textColor) {
        boolean hov = mx >= x && mx < x + w && my >= y && my < y + h;
        g.fill(x, y, x + w, y + h, hov ? 0xFF1A1A1A : 0xFF111111);
        g.outline(x, y, w, h, hov ? accentColor : borderColor);
        int tw = font.width(txt);
        g.text(font, txt, x + (w - tw) / 2, y + (h - 8) / 2, hov ? accentColor : textColor, false);
    }

    public static void drawCheckerboard(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        int s = 2;
        g.fill(x, y, x + w, y + h, 0xFF303030);
        for (int yy = 0; yy < h; yy += s) {
            for (int xx = 0; xx < w; xx += s) {
                if (((xx / s + yy / s) & 1) != 0) continue;
                g.fill(x + xx, y + yy, Math.min(x + xx + s, x + w), Math.min(y + yy + s, y + h), 0xFF505050);
            }
        }
    }

    public static double clamp(double v, double lo, double hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    public static float clamp(float v, float lo, float hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    public static int clamp(int v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    public static double clamp01(double v) {
        return clamp(v, 0, 1);
    }

    public static float clampScale(float scale) {
        return clamp(scale, MIN_SCALE, MAX_SCALE);
    }

    private static final Map<Integer, int[]> CORNER_MASKS = new HashMap<>();

    private static int[] cornerMask(int r) {
        int[] mask = CORNER_MASKS.get(r);
        if (mask != null) return mask;

        mask = new int[r * r];
        float feather = 1.25f;
        float rIn  = r - feather * 0.5f;
        float rOut = r + feather * 0.5f;
        for (int i = 0; i < r; i++) {
            float fx = i + 0.5f;
            for (int j = 0; j < r; j++) {
                float fy = j + 0.5f;
                float d = (float) Math.sqrt(fx * fx + fy * fy);
                float cov;
                if (d <= rIn) cov = 1f;
                else if (d >= rOut) cov = 0f;
                else {
                    float t = (rOut - d) / (rOut - rIn);
                    cov = t * t * (3f - 2f * t);
                }
                mask[i * r + j] = Math.round(cov * 255f);
            }
        }
        CORNER_MASKS.put(r, mask);
        return mask;
    }

    private static void drawCornerAA(GuiGraphicsExtractor g, int bx, int by, int ex, int ey,
                                     int cx, int cy, int r, int color) {
        if (r <= 0) return;
        int baseA = (color >>> 24) & 0xFF;
        int rgb = color & 0x00FFFFFF;
        int[] mask = cornerMask(r);
        boolean xFromLeft = cx <= bx;
        boolean yFromTop  = cy <= by;

        for (int py = by; py < ey; py++) {
            int j = yFromTop ? (py - by) : (ey - py - 1);
            if (j < 0) j = 0;
            if (j >= r) j = r - 1;
            int runStart = bx;
            int runColor = 0;
            for (int px = bx; px < ex; px++) {
                int i = xFromLeft ? (px - bx) : (ex - px - 1);
                if (i < 0) i = 0;
                if (i >= r) i = r - 1;
                int cov = mask[i * r + j];
                int col;
                if (cov <= 0) col = 0;
                else if (cov >= 255) col = color;
                else {
                    int a = (baseA * cov + 127) / 255;
                    col = a <= 0 ? 0 : ((a << 24) | rgb);
                }
                if (col != runColor) {
                    if (runColor != 0) g.fill(runStart, py, px, py + 1, runColor);
                    runStart = px;
                    runColor = col;
                }
            }
            if (runColor != 0) g.fill(runStart, py, ex, py + 1, runColor);
        }
    }
}
