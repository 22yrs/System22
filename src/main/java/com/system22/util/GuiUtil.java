package com.system22.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

public class GuiUtil {

    private static final int SAMPLES = 8;

    public static void drawScaled(GuiGraphics g, Minecraft mc, String text,
                                  float x, float y, float scale,
                                  int color, boolean centered) {
        float s = Math.max(0.5f, Math.min(20.0f, scale));
        int xOff = centered ? -mc.font.width(text) / 2 : 0;
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(s, s);
        g.drawString(mc.font, text, xOff, 0, color, true);
        pose.popMatrix();
    }

    /** Same as {@link #drawScaled} but for a pre-built {@link Component} (supports &amp;#RRGGBB colours). */
    public static void drawScaledComponent(GuiGraphics g, Minecraft mc, Component text,
                                           float x, float y, float scale, boolean centered) {
        float s = Math.max(0.5f, Math.min(20.0f, scale));
        int xOff = centered ? -mc.font.width(text) / 2 : 0;
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(s, s);
        g.drawString(mc.font, text, xOff, 0, 0xFFFFFFFF, true);
        pose.popMatrix();
    }

    public static void fillRounded(GuiGraphics g, int x1, int y1, int x2, int y2, int r, int color) {
        fillRoundedCorners(g, x1, y1, x2, y2, r, r, r, r, color);
    }

    public static void fillRoundedTop(GuiGraphics g, int x1, int y1, int x2, int y2, int r, int color) {
        fillRoundedCorners(g, x1, y1, x2, y2, r, r, 0, 0, color);
    }

    public static void fillRoundedBottom(GuiGraphics g, int x1, int y1, int x2, int y2, int r, int color) {
        fillRoundedCorners(g, x1, y1, x2, y2, 0, 0, r, r, color);
    }

    public static void fillRoundedCorners(GuiGraphics g, int x1, int y1, int x2, int y2,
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

    private static void drawCornerAA(GuiGraphics g, int bx, int by, int ex, int ey,
                                     int cx, int cy, int r, int color) {
        int baseA = (color >>> 24) & 0xFF;
        int rgb = color & 0x00FFFFFF;
        float feather = 1.25f;
        float rIn  = r - feather * 0.5f;
        float rOut = r + feather * 0.5f;

        for (int py = by; py < ey; py++) {
            for (int px = bx; px < ex; px++) {
                float fx = (px + 0.5f) - cx;
                float fy = (py + 0.5f) - cy;
                float d = (float) Math.sqrt(fx * fx + fy * fy);
                float cov;
                if (d <= rIn) cov = 1f;
                else if (d >= rOut) cov = 0f;
                else {
                    float t = (rOut - d) / (rOut - rIn);
                    cov = t * t * (3f - 2f * t);
                }
                if (cov <= 0f) continue;
                if (cov >= 1f) {
                    g.fill(px, py, px + 1, py + 1, color);
                } else {
                    int a = Math.round(baseA * cov);
                    if (a <= 0) continue;
                    g.fill(px, py, px + 1, py + 1, (a << 24) | rgb);
                }
            }
        }
    }
}
