package com.system22.util;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;

public final class SmoothShapes {

    private SmoothShapes() {}

    private static final float TAU = (float) (Math.PI * 2);
    private static final float[] FULL_FROM = {0f};
    private static final float[] FULL_TO = {TAU};

    public static void rect(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1, float r, int color) {
        rect(g, x0, y0, x1, y1, r, r, r, r, color, color, false, 0f);
    }

    public static void gradient(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1, float r,
                                int from, int to, boolean horizontal) {
        rect(g, x0, y0, x1, y1, r, r, r, r, from, to, horizontal, 0f);
    }

    public static void glow(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1, float r, int color, float spread) {
        float s = spread / 2f;
        rect(g, x0 - s, y0 - s, x1 + s, y1 + s, r + s, r + s, r + s, r + s, color, color, false, spread);
    }

    public static void rect(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1,
                            float rTL, float rTR, float rBR, float rBL,
                            int from, int to, boolean horizontal, float feather) {
        if (x1 <= x0 || y1 <= y0) return;
        Matrix3x2f pose = new Matrix3x2f(g.pose());
        float px = pixel(pose);
        float f = Math.max(px, feather);
        float max = Math.min(x1 - x0, y1 - y0) / 2f;
        ScreenRectangle scissor = g.scissorStack.peek();
        ScreenRectangle bounds = bounds(x0 - f, y0 - f, x1 + f, y1 + f, pose, scissor);
        if (bounds == null) return;
        g.guiRenderState.addGuiElement(new RoundRect(pose, x0, y0, x1, y1,
                corner(rTL, max, f), corner(rTR, max, f), corner(rBR, max, f), corner(rBL, max, f),
                from, to, horizontal, f, px, scissor, bounds));
    }

    public static void disc(GuiGraphicsExtractor g, float cx, float cy, float r, int color) {
        annulus(g, cx, cy, 0f, r, FULL_FROM, FULL_TO, null, color);
    }

    public static void ring(GuiGraphicsExtractor g, float cx, float cy, float r0, float r1, int color) {
        annulus(g, cx, cy, r0, r1, FULL_FROM, FULL_TO, null, color);
    }

    public static void ring(GuiGraphicsExtractor g, float cx, float cy, float r0, float r1,
                            float[] from, float[] to, int[] colors) {
        if (colors.length > 0) annulus(g, cx, cy, r0, r1, from, to, colors, 0);
    }

    private static void annulus(GuiGraphicsExtractor g, float cx, float cy, float r0, float r1,
                                float[] from, float[] to, int[] colors, int color) {
        if (r1 <= r0) return;
        Matrix3x2f pose = new Matrix3x2f(g.pose());
        float px = pixel(pose);
        ScreenRectangle scissor = g.scissorStack.peek();
        float e = r1 + px;
        ScreenRectangle bounds = bounds(cx - e, cy - e, cx + e, cy + e, pose, scissor);
        if (bounds == null) return;
        g.guiRenderState.addGuiElement(new Annulus(pose, cx, cy, r0, r1, from, to, colors, color, px, scissor, bounds));
    }

    private static float corner(float r, float max, float f) {
        if (r <= 0f) return 0f;
        return Math.max(Math.min(r, max), f / 2f);
    }

    private static float pixel(Matrix3x2f pose) {
        float s = (float) Math.sqrt(pose.m00() * pose.m00() + pose.m01() * pose.m01());
        return 1f / Math.max(1e-3f, s * Minecraft.getInstance().getWindow().getGuiScale());
    }

    private static ScreenRectangle bounds(float x0, float y0, float x1, float y1, Matrix3x2f pose, ScreenRectangle scissor) {
        int ix = (int) Math.floor(x0), iy = (int) Math.floor(y0);
        ScreenRectangle b = new ScreenRectangle(ix, iy, (int) Math.ceil(x1) - ix, (int) Math.ceil(y1) - iy).transformMaxBounds(pose);
        return scissor == null ? b : scissor.intersection(b);
    }

    private static int lerp(int a, int b, float t) {
        if (a == b) return a;
        int aa = a >>> 24, ar = a >> 16 & 0xFF, ag = a >> 8 & 0xFF, ab = a & 0xFF;
        int ba = b >>> 24, br = b >> 16 & 0xFF, bg = b >> 8 & 0xFF, bb = b & 0xFF;
        return Math.round(aa + (ba - aa) * t) << 24 | Math.round(ar + (br - ar) * t) << 16
                | Math.round(ag + (bg - ag) * t) << 8 | Math.round(ab + (bb - ab) * t);
    }

    private static int fade(int color, float alpha) {
        return Math.round((color >>> 24) * alpha) << 24 | (color & 0xFFFFFF);
    }

    private record RoundRect(Matrix3x2f pose, float x0, float y0, float x1, float y1,
                             float rTL, float rTR, float rBR, float rBL,
                             int from, int to, boolean horizontal, float feather, float px,
                             ScreenRectangle scissorArea, ScreenRectangle bounds) implements GuiElementRenderState {

        private int color(float x, float y) {
            if (from == to) return from;
            float t = horizontal ? (x - x0) / (x1 - x0) : (y - y0) / (y1 - y0);
            return lerp(from, to, t < 0f ? 0f : Math.min(t, 1f));
        }

        @Override
        public void buildVertices(VertexConsumer vc) {
            float mx = (x0 + x1) / 2f, my = (y0 + y1) / 2f;
            int mc = color(mx, my);
            float fx = 0, fy = 0, fnx = 0, fny = 0, lx = 0, ly = 0, lnx = 0, lny = 0;
            boolean first = true;
            for (int c = 0; c < 4; c++) {
                float r = c == 0 ? rTL : c == 1 ? rTR : c == 2 ? rBR : rBL;
                float sx = c == 0 || c == 3 ? -1f : 1f, sy = c < 2 ? -1f : 1f;
                float ex = sx < 0 ? x0 : x1, ey = sy < 0 ? y0 : y1;
                int n = r > 0f ? Math.min(24, Math.max(1, (int) Math.ceil(r / px * 0.63f))) : 0;
                double start = Math.PI * (c + 2) / 2.0;
                for (int j = 0; j <= n; j++) {
                    float x, y, nx, ny;
                    if (n == 0) {
                        x = ex;
                        y = ey;
                        nx = sx;
                        ny = sy;
                    } else {
                        double a = start + (Math.PI / 2.0) * j / n;
                        nx = (float) Math.cos(a);
                        ny = (float) Math.sin(a);
                        x = ex - sx * r + nx * r;
                        y = ey - sy * r + ny * r;
                    }
                    if (first) {
                        fx = x; fy = y; fnx = nx; fny = ny;
                        first = false;
                    } else {
                        edge(vc, mx, my, mc, lx, ly, lnx, lny, x, y, nx, ny);
                    }
                    lx = x; ly = y; lnx = nx; lny = ny;
                }
            }
            edge(vc, mx, my, mc, lx, ly, lnx, lny, fx, fy, fnx, fny);
        }

        private void edge(VertexConsumer vc, float mx, float my, int mc,
                          float ax, float ay, float anx, float any, float bx, float by, float bnx, float bny) {
            float h = feather / 2f;
            float aix = ax - anx * h, aiy = ay - any * h, aox = ax + anx * h, aoy = ay + any * h;
            float bix = bx - bnx * h, biy = by - bny * h, box = bx + bnx * h, boy = by + bny * h;
            int ai = color(aix, aiy), bi = color(bix, biy);
            vc.addVertexWith2DPose(pose, mx, my).setColor(mc);
            vc.addVertexWith2DPose(pose, bix, biy).setColor(bi);
            vc.addVertexWith2DPose(pose, aix, aiy).setColor(ai);
            vc.addVertexWith2DPose(pose, mx, my).setColor(mc);
            vc.addVertexWith2DPose(pose, aox, aoy).setColor(fade(color(aox, aoy), 0f));
            vc.addVertexWith2DPose(pose, aix, aiy).setColor(ai);
            vc.addVertexWith2DPose(pose, bix, biy).setColor(bi);
            vc.addVertexWith2DPose(pose, box, boy).setColor(fade(color(box, boy), 0f));
        }

        @Override public RenderPipeline pipeline()   { return RenderPipelines.GUI; }
        @Override public TextureSetup textureSetup() { return TextureSetup.noTexture(); }
    }

    private record Annulus(Matrix3x2f pose, float cx, float cy, float r0, float r1,
                           float[] from, float[] to, int[] colors, int color, float px,
                           ScreenRectangle scissorArea, ScreenRectangle bounds) implements GuiElementRenderState {

        private float radius(int k) {
            float h = px / 2f;
            return switch (k) {
                case 0  -> Math.max(0f, r0 - h);
                case 1  -> r0 > 0f ? r0 + h : 0f;
                case 2  -> Math.max(r1 - h, r0 > 0f ? r0 + h : 0f);
                default -> r1 + h;
            };
        }

        private static float angle(int j, float a, float b, float rho, float h, boolean full) {
            if (full) return j <= 1 ? a : b;
            float d = rho > 0f ? Math.min(h / rho, (b - a) / 2f) : 0f;
            return switch (j) {
                case 0  -> a - d;
                case 1  -> a + d;
                case 2  -> b - d;
                default -> b + d;
            };
        }

        @Override
        public void buildVertices(VertexConsumer vc) {
            float h = px / 2f;
            int count = colors == null ? 1 : colors.length;
            for (int i = 0; i < count; i++) {
                float a = from[i], b = to[i];
                if (b <= a) continue;
                boolean full = b - a >= TAU - 1e-3f;
                int color = colors == null ? this.color : colors[i];
                for (int band = r0 > 0f ? 0 : 1; band < 3; band++) {
                    float rLo = radius(band), rHi = radius(band + 1);
                    float aLo = band == 0 ? 0f : 1f, aHi = band == 2 ? 0f : 1f;
                    for (int j = full ? 1 : 0; j < (full ? 2 : 3); j++) {
                        int steps = j == 1 ? Math.max(1, (int) Math.ceil((b - a) * r1 / px / 3f)) : 1;
                        float tLo = j == 0 ? 0f : 1f, tHi = j == 2 ? 0f : 1f;
                        for (int s = 0; s < steps; s++) {
                            float u0 = (float) s / steps, u1 = (float) (s + 1) / steps;
                            vertex(vc, rHi, aHi, j, u0, a, b, h, full, tLo, tHi, color);
                            vertex(vc, rLo, aLo, j, u0, a, b, h, full, tLo, tHi, color);
                            vertex(vc, rLo, aLo, j, u1, a, b, h, full, tLo, tHi, color);
                            vertex(vc, rHi, aHi, j, u1, a, b, h, full, tLo, tHi, color);
                        }
                    }
                }
            }
        }

        private void vertex(VertexConsumer vc, float rho, float radial, int j, float u, float a, float b, float h,
                            boolean full, float tLo, float tHi, int color) {
            float t0 = angle(j, a, b, rho, h, full), t1 = angle(j + 1, a, b, rho, h, full);
            float t = t0 + (t1 - t0) * u;
            float alpha = radial * (tLo + (tHi - tLo) * u);
            vc.addVertexWith2DPose(pose, cx + rho * (float) Math.cos(t), cy + rho * (float) Math.sin(t))
                    .setColor(alpha >= 1f ? color : fade(color, alpha));
        }

        @Override public RenderPipeline pipeline()   { return RenderPipelines.GUI; }
        @Override public TextureSetup textureSetup() { return TextureSetup.noTexture(); }
    }
}
