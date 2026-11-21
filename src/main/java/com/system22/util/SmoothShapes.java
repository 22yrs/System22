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

    public static void gradient(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1, float r,
                                int from, int to, boolean horizontal, float reach) {
        rect(g, x0, y0, x1, y1, r, r, r, r, from, to, horizontal, 0f, reach);
    }

    public static void glow(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1, float r, int color, float spread) {
        float s = spread / 2f;
        rect(g, x0 - s, y0 - s, x1 + s, y1 + s, r + s, r + s, r + s, r + s, color, color, false, spread);
    }

    public static void rect(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1,
                            float rTL, float rTR, float rBR, float rBL,
                            int from, int to, boolean horizontal, float feather) {
        rect(g, x0, y0, x1, y1, rTL, rTR, rBR, rBL, from, to, horizontal, feather, 1f);
    }

    private static void rect(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1,
                             float rTL, float rTR, float rBR, float rBL,
                             int from, int to, boolean horizontal, float feather, float reach) {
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
                from, to, horizontal, reach, f, px, scissor, bounds));
    }

    public static void stroke(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1, float r, float w, int color) {
        stroke(g, x0, y0, x1, y1, r, w, color, color, 0f);
    }

    public static void stroke(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1, float r, float w,
                              int top, int bottom, float reach) {
        int color = reach > 0f ? 0xFFFFFFFF : top;
        if (x1 <= x0 || y1 <= y0 || w <= 0f) return;
        Matrix3x2f pose = new Matrix3x2f(g.pose());
        float px = pixel(pose), h = px / 2f;
        int clear = fade(color, 0f);
        float rr = r <= 0f ? 0f : Math.max(r, w + h);
        float[] offs;
        int[] cols;
        if (w >= px) {
            offs = new float[]{-w - h, -w + h, -h, h};
            cols = new int[]{clear, color, color, clear};
        } else {
            offs = new float[]{-w - h, -w / 2f, h};
            cols = new int[]{clear, fade(color, w / px), clear};
        }
        band(g, pose, x0, y0, x1, y1, rr, offs, cols, px, h, top, bottom, reach);
    }

    public static void halo(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1, float r, float spread, int color) {
        if (x1 <= x0 || y1 <= y0 || spread <= 0f) return;
        Matrix3x2f pose = new Matrix3x2f(g.pose());
        band(g, pose, x0, y0, x1, y1, r, new float[]{0f, spread}, new int[]{color, fade(color, 0f)}, pixel(pose), spread, 0, 0, 0f);
    }

    private static void band(GuiGraphicsExtractor g, Matrix3x2f pose, float x0, float y0, float x1, float y1, float r,
                             float[] offs, int[] cols, float px, float reach, int top, int bottom, float fade) {
        ScreenRectangle scissor = g.scissorStack.peek();
        ScreenRectangle bounds = bounds(x0 - reach, y0 - reach, x1 + reach, y1 + reach, pose, scissor);
        if (bounds == null) return;
        g.guiRenderState.addGuiElement(new RoundBand(pose, x0, y0, x1, y1, r, offs, cols, px, top, bottom, fade, scissor, bounds));
    }

    public static void radial(GuiGraphicsExtractor g, float cx, float cy, float rx, float ry, int color) {
        if (rx <= 0f || ry <= 0f || color >>> 24 == 0) return;
        Matrix3x2f pose = new Matrix3x2f(g.pose());
        ScreenRectangle scissor = g.scissorStack.peek();
        ScreenRectangle bounds = bounds(cx - rx, cy - ry, cx + rx, cy + ry, pose, scissor);
        if (bounds == null) return;
        g.guiRenderState.addGuiElement(new Radial(pose, cx, cy, rx, ry, color, scissor, bounds));
    }

    public static void line(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1, float w, int color) {
        float dx = x1 - x0, dy = y1 - y0;
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len <= 0f) return;
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x0, y0);
        pose.rotate((float) Math.atan2(dy, dx));
        rect(g, -w / 2f, -w / 2f, len + w / 2f, w / 2f, w / 2f, color);
        pose.popMatrix();
    }

    public static void triangle(GuiGraphicsExtractor g, float ax, float ay, float bx, float by, float cx, float cy, int color) {
        Matrix3x2f pose = new Matrix3x2f(g.pose());
        float px = pixel(pose);
        ScreenRectangle scissor = g.scissorStack.peek();
        ScreenRectangle bounds = bounds(Math.min(ax, Math.min(bx, cx)) - px, Math.min(ay, Math.min(by, cy)) - px,
                Math.max(ax, Math.max(bx, cx)) + px, Math.max(ay, Math.max(by, cy)) + px, pose, scissor);
        if (bounds == null) return;
        boolean flip = (bx - ax) * (cy - ay) - (by - ay) * (cx - ax) > 0f;
        g.guiRenderState.addGuiElement(flip
                ? new Tri(pose, ax, ay, cx, cy, bx, by, color, px, scissor, bounds)
                : new Tri(pose, ax, ay, bx, by, cx, cy, color, px, scissor, bounds));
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

    public static void conic(GuiGraphicsExtractor g, float cx, float cy, float r, int[] stops) {
        if (r <= 0f || stops.length < 2) return;
        Matrix3x2f pose = new Matrix3x2f(g.pose());
        float px = pixel(pose);
        ScreenRectangle scissor = g.scissorStack.peek();
        float e = r + px;
        ScreenRectangle bounds = bounds(cx - e, cy - e, cx + e, cy + e, pose, scissor);
        if (bounds == null) return;
        g.guiRenderState.addGuiElement(new Conic(pose, cx, cy, r, stops, px, scissor, bounds));
    }

    public static void crescent(GuiGraphicsExtractor g, float cx, float cy, float r0, float ix, float iy, float r1, int color) {
        if (r0 <= 0f || r1 <= 0f || (ix == cx && iy == cy)) return;
        Matrix3x2f pose = new Matrix3x2f(g.pose());
        float px = pixel(pose);
        ScreenRectangle scissor = g.scissorStack.peek();
        float e = r0 + px;
        ScreenRectangle bounds = bounds(cx - e, cy - e, cx + e, cy + e, pose, scissor);
        if (bounds == null) return;
        g.guiRenderState.addGuiElement(new Crescent(pose, cx, cy, r0, ix, iy, r1, color, px, scissor, bounds));
    }

    public static void shoulder(GuiGraphicsExtractor g, float x, float y, float w, float h, int dir, int color) {
        if (w <= 0f || h <= 0f || color >>> 24 == 0) return;
        Matrix3x2f pose = new Matrix3x2f(g.pose());
        float px = pixel(pose);
        ScreenRectangle scissor = g.scissorStack.peek();
        float x0 = Math.min(x, x + dir * w) - px, x1 = Math.max(x, x + dir * w) + px;
        ScreenRectangle bounds = bounds(x0, y - px, x1, y + h + px, pose, scissor);
        if (bounds == null) return;
        g.guiRenderState.addGuiElement(new Shoulder(pose, x, y, w, h, dir, color, px, scissor, bounds));
    }

    public static void poly(GuiGraphicsExtractor g, float[] xs, float[] ys, int n, float cx, float cy, int color) {
        if (n < 3 || color >>> 24 == 0) return;
        Matrix3x2f pose = new Matrix3x2f(g.pose());
        float px = pixel(pose);
        ScreenRectangle bounds = polyBounds(xs, ys, n, px, pose, g.scissorStack.peek());
        if (bounds == null) return;
        float[] x = java.util.Arrays.copyOf(xs, n), y = java.util.Arrays.copyOf(ys, n);
        g.guiRenderState.addGuiElement(new Poly(pose, x, y, normals(x, y), cx, cy, color, px, g.scissorStack.peek(), bounds));
    }

    public static void polyStroke(GuiGraphicsExtractor g, float[] xs, float[] ys, int[] colors, int n, boolean closed, float w) {
        if (n < 3 || w <= 0f) return;
        Matrix3x2f pose = new Matrix3x2f(g.pose());
        float px = pixel(pose);
        ScreenRectangle bounds = polyBounds(xs, ys, n, px, pose, g.scissorStack.peek());
        if (bounds == null) return;
        float[] x = java.util.Arrays.copyOf(xs, n), y = java.util.Arrays.copyOf(ys, n);
        g.guiRenderState.addGuiElement(new PolyStroke(pose, x, y, normals(x, y), java.util.Arrays.copyOf(colors, n), closed, w, px, g.scissorStack.peek(), bounds));
    }

    private static ScreenRectangle polyBounds(float[] xs, float[] ys, int n, float px, Matrix3x2f pose, ScreenRectangle scissor) {
        float x0 = Float.MAX_VALUE, y0 = Float.MAX_VALUE, x1 = -Float.MAX_VALUE, y1 = -Float.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            x0 = Math.min(x0, xs[i]); x1 = Math.max(x1, xs[i]);
            y0 = Math.min(y0, ys[i]); y1 = Math.max(y1, ys[i]);
        }
        return bounds(x0 - px, y0 - px, x1 + px, y1 + px, pose, scissor);
    }

    private static int[] earClip(float[] x, float[] y) {
        int n = x.length;
        if (n < 3) return null;
        double area = 0;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            area += (double) x[i] * y[j] - (double) x[j] * y[i];
        }
        if (Math.abs(area) < 1e-6) return null;
        float s = area > 0 ? 1f : -1f;
        int[] idx = new int[n];
        for (int i = 0; i < n; i++) idx[i] = i;
        int m = n, out = 0, guard = 0;
        int[] tris = new int[(n - 2) * 3];
        while (m > 3) {
            boolean clipped = false;
            for (int k = 0; k < m; k++) {
                int a = idx[(k + m - 1) % m], b = idx[k], c = idx[(k + 1) % m];
                float cross = (x[b] - x[a]) * (y[c] - y[a]) - (y[b] - y[a]) * (x[c] - x[a]);
                if (cross * s <= 1e-7f) continue;
                boolean inside = false;
                for (int q = 0; q < m && !inside; q++) {
                    int p = idx[q];
                    if (p == a || p == b || p == c) continue;
                    inside = inTri(x[p], y[p], x[a], y[a], x[b], y[b], x[c], y[c], s);
                }
                if (inside) continue;
                tris[out++] = a; tris[out++] = b; tris[out++] = c;
                System.arraycopy(idx, k + 1, idx, k, m - k - 1);
                m--;
                clipped = true;
                break;
            }
            if (!clipped) {
                if (++guard > 2) return null;
                int k = 0;
                int a = idx[(k + m - 1) % m], b = idx[k], c = idx[(k + 1) % m];
                tris[out++] = a; tris[out++] = b; tris[out++] = c;
                System.arraycopy(idx, k + 1, idx, k, m - k - 1);
                m--;
            }
        }
        tris[out++] = idx[0]; tris[out++] = idx[1]; tris[out++] = idx[2];
        return out == tris.length ? tris : java.util.Arrays.copyOf(tris, out);
    }

    private static boolean inTri(float px, float py, float ax, float ay, float bx, float by, float cx, float cy, float s) {
        float d1 = ((bx - ax) * (py - ay) - (by - ay) * (px - ax)) * s;
        float d2 = ((cx - bx) * (py - by) - (cy - by) * (px - bx)) * s;
        float d3 = ((ax - cx) * (py - cy) - (ay - cy) * (px - cx)) * s;
        return d1 > 1e-6f && d2 > 1e-6f && d3 > 1e-6f;
    }

    private static float[] normals(float[] x, float[] y) {
        int n = x.length;
        float[] out = new float[n * 2];
        for (int i = 0; i < n; i++) {
            int p = (i + n - 1) % n, q = (i + 1) % n;
            float ax = y[i] - y[p], ay = x[p] - x[i], al = (float) Math.sqrt(ax * ax + ay * ay);
            float bx = y[q] - y[i], by = x[i] - x[q], bl = (float) Math.sqrt(bx * bx + by * by);
            if (al > 0f) { ax /= al; ay /= al; }
            if (bl > 0f) { bx /= bl; by /= bl; }
            float mx = ax + bx, my = ay + by, d = 1f + ax * bx + ay * by;
            float k = d > 0.25f ? 1f / d : 4f;
            out[i * 2] = mx * k;
            out[i * 2 + 1] = my * k;
        }
        return out;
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
                             int from, int to, boolean horizontal, float reach, float feather, float px,
                             ScreenRectangle scissorArea, ScreenRectangle bounds) implements GuiElementRenderState {

        private int color(float x, float y) {
            if (from == to) return from;
            float t = horizontal ? (x - x0) / ((x1 - x0) * reach) : (y - y0) / ((y1 - y0) * reach);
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

    private record RoundBand(Matrix3x2f pose, float x0, float y0, float x1, float y1, float r,
                             float[] offs, int[] cols, float px, int top, int bottom, float fade,
                             ScreenRectangle scissorArea, ScreenRectangle bounds) implements GuiElementRenderState {

        private int color(int c, float y) {
            if (fade <= 0f) return c;
            float t = (y - y0) / ((y1 - y0) * fade);
            return SmoothShapes.fade(lerp(top, bottom, t < 0f ? 0f : Math.min(t, 1f)), (c >>> 24) / 255f);
        }

        @Override
        public void buildVertices(VertexConsumer vc) {
            float fx = 0, fy = 0, fnx = 0, fny = 0, lx = 0, ly = 0, lnx = 0, lny = 0;
            boolean first = true;
            for (int c = 0; c < 4; c++) {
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
                        segment(vc, lx, ly, lnx, lny, x, y, nx, ny);
                    }
                    lx = x; ly = y; lnx = nx; lny = ny;
                }
            }
            segment(vc, lx, ly, lnx, lny, fx, fy, fnx, fny);
        }

        private void segment(VertexConsumer vc, float ax, float ay, float anx, float any,
                             float bx, float by, float bnx, float bny) {
            for (int k = 0; k + 1 < offs.length; k++) {
                float di = offs[k], dO = offs[k + 1];
                vc.addVertexWith2DPose(pose, ax + anx * dO, ay + any * dO).setColor(color(cols[k + 1], ay + any * dO));
                vc.addVertexWith2DPose(pose, ax + anx * di, ay + any * di).setColor(color(cols[k], ay + any * di));
                vc.addVertexWith2DPose(pose, bx + bnx * di, by + bny * di).setColor(color(cols[k], by + bny * di));
                vc.addVertexWith2DPose(pose, bx + bnx * dO, by + bny * dO).setColor(color(cols[k + 1], by + bny * dO));
            }
        }

        @Override public RenderPipeline pipeline()   { return RenderPipelines.GUI; }
        @Override public TextureSetup textureSetup() { return TextureSetup.noTexture(); }
    }

    private record Radial(Matrix3x2f pose, float cx, float cy, float rx, float ry, int color,
                          ScreenRectangle scissorArea, ScreenRectangle bounds) implements GuiElementRenderState {

        private static final int STEPS = 72;

        @Override
        public void buildVertices(VertexConsumer vc) {
            int rim = fade(color, 0f);
            float ax = cx + rx, ay = cy;
            for (int i = 1; i <= STEPS; i++) {
                double a = TAU * i / (double) STEPS;
                float bx = cx + rx * (float) Math.cos(a), by = cy + ry * (float) Math.sin(a);
                vc.addVertexWith2DPose(pose, cx, cy).setColor(color);
                vc.addVertexWith2DPose(pose, bx, by).setColor(rim);
                vc.addVertexWith2DPose(pose, ax, ay).setColor(rim);
                vc.addVertexWith2DPose(pose, cx, cy).setColor(color);
                ax = bx;
                ay = by;
            }
        }

        @Override public RenderPipeline pipeline()   { return RenderPipelines.GUI; }
        @Override public TextureSetup textureSetup() { return TextureSetup.noTexture(); }
    }

    private record Conic(Matrix3x2f pose, float cx, float cy, float r, int[] stops, float px,
                         ScreenRectangle scissorArea, ScreenRectangle bounds) implements GuiElementRenderState {

        private int at(float t) {
            float st = t * (stops.length - 1);
            int i = Math.min(stops.length - 2, (int) st);
            return lerp(stops[i], stops[i + 1], st - i);
        }

        @Override
        public void buildVertices(VertexConsumer vc) {
            int n = Math.min(256, Math.max(48, (int) Math.ceil(TAU * r / px / 2f)));
            float h = px / 2f, rIn = Math.max(0f, r - h), rOut = r + h;
            for (int i = 0; i < n; i++) {
                float t0 = (float) i / n, t1 = (float) (i + 1) / n;
                double a0 = t0 * TAU - Math.PI / 2, a1 = t1 * TAU - Math.PI / 2;
                float x0 = (float) Math.cos(a0), y0 = (float) Math.sin(a0), x1 = (float) Math.cos(a1), y1 = (float) Math.sin(a1);
                int c0 = at(t0), c1 = at(t1);
                vc.addVertexWith2DPose(pose, cx, cy).setColor(at((t0 + t1) / 2f));
                vc.addVertexWith2DPose(pose, cx + x1 * rIn, cy + y1 * rIn).setColor(c1);
                vc.addVertexWith2DPose(pose, cx + x0 * rIn, cy + y0 * rIn).setColor(c0);
                vc.addVertexWith2DPose(pose, cx, cy).setColor(at((t0 + t1) / 2f));
                vc.addVertexWith2DPose(pose, cx + x0 * rOut, cy + y0 * rOut).setColor(fade(c0, 0f));
                vc.addVertexWith2DPose(pose, cx + x0 * rIn, cy + y0 * rIn).setColor(c0);
                vc.addVertexWith2DPose(pose, cx + x1 * rIn, cy + y1 * rIn).setColor(c1);
                vc.addVertexWith2DPose(pose, cx + x1 * rOut, cy + y1 * rOut).setColor(fade(c1, 0f));
            }
        }

        @Override public RenderPipeline pipeline()   { return RenderPipelines.GUI; }
        @Override public TextureSetup textureSetup() { return TextureSetup.noTexture(); }
    }

    private record Crescent(Matrix3x2f pose, float cx, float cy, float r0, float ix, float iy, float r1, int color, float px,
                            ScreenRectangle scissorArea, ScreenRectangle bounds) implements GuiElementRenderState {

        @Override
        public void buildVertices(VertexConsumer vc) {
            float dx = ix - cx, dy = iy - cy, d = (float) Math.sqrt(dx * dx + dy * dy);
            float a = (r0 * r0 - r1 * r1 + d * d) / (2f * d);
            float ao = (float) Math.acos(Math.max(-1f, Math.min(1f, -a / r0)));
            float ai = (float) Math.acos(Math.max(-1f, Math.min(1f, (d - a) / r1)));
            float back = (float) Math.atan2(dy, dx) + (float) Math.PI, h = px / 2f;
            int clear = fade(color, 0f);
            int n = Math.min(96, Math.max(16, (int) Math.ceil(2f * ao * r0 / px)));
            for (int i = 0; i < n; i++) {
                float t0 = -1f + 2f * i / n, t1 = -1f + 2f * (i + 1) / n;
                double o0 = back + t0 * ao, o1 = back + t1 * ao, i0 = back + t0 * ai, i1 = back + t1 * ai;
                float g0 = gap(o0, i0), g1 = gap(o1, i1), h0 = Math.min(h, g0 - h), h1 = Math.min(h, g1 - h);
                int e0 = fade(color, Math.min(1f, g0 / px)), e1 = fade(color, Math.min(1f, g1 / px));
                quad(vc, cx, cy, o0, r0 - h0, e0, o1, r0 - h1, e1, ix, iy, i1, r1 + h1, e1, i0, r1 + h0, e0);
                quad(vc, cx, cy, o0, r0 + h, clear, o0, r0 - h0, e0, cx, cy, o1, r0 - h1, e1, o1, r0 + h, clear);
                quad(vc, ix, iy, i0, r1 + h0, e0, i0, r1 - h, clear, ix, iy, i1, r1 - h, clear, i1, r1 + h1, e1);
            }
        }

        private float gap(double o, double i) {
            float dx = cx + r0 * (float) Math.cos(o) - ix - r1 * (float) Math.cos(i);
            float dy = cy + r0 * (float) Math.sin(o) - iy - r1 * (float) Math.sin(i);
            return (float) Math.sqrt(dx * dx + dy * dy);
        }

        private void quad(VertexConsumer vc, float ax, float ay, double a0, float ra0, int c0, double a1, float ra1, int c1,
                          float bx, float by, double a2, float ra2, int c2, double a3, float ra3, int c3) {
            SmoothShapes.quad(vc, pose,
                    new float[]{ax + ra0 * (float) Math.cos(a0), ax + ra1 * (float) Math.cos(a1), bx + ra2 * (float) Math.cos(a2), bx + ra3 * (float) Math.cos(a3)},
                    new float[]{ay + ra0 * (float) Math.sin(a0), ay + ra1 * (float) Math.sin(a1), by + ra2 * (float) Math.sin(a2), by + ra3 * (float) Math.sin(a3)},
                    new int[]{c0, c1, c2, c3});
        }

        @Override public RenderPipeline pipeline()   { return RenderPipelines.GUI; }
        @Override public TextureSetup textureSetup() { return TextureSetup.noTexture(); }
    }

    private record Shoulder(Matrix3x2f pose, float x, float y, float w, float h, int dir, int color, float px,
                            ScreenRectangle scissorArea, ScreenRectangle bounds) implements GuiElementRenderState {

        private static final float HANDLE = 0.62f;

        @Override
        public void buildVertices(VertexConsumer vc) {
            int clear = fade(color, 0f);
            float ix = x - dir * px;
            SmoothShapes.quad(vc, pose, new float[]{ix, x, x, ix}, new float[]{y, y, y + h, y + h}, new int[]{color, color, color, color});
            float p0x = x + dir * w, p0y = y, p1x = x + dir * w * (1 - HANDLE), p1y = y;
            float p2x = x, p2y = y + h * (1 - HANDLE), p3x = x, p3y = y + h;
            int n = Math.min(48, Math.max(10, (int) Math.ceil((w + h) / px * 0.5f)));
            float ax = p0x, ay = p0y;
            for (int i = 1; i <= n; i++) {
                float t = (float) i / n, u = 1 - t;
                float bx = u * u * u * p0x + 3 * u * u * t * p1x + 3 * u * t * t * p2x + t * t * t * p3x;
                float by = u * u * u * p0y + 3 * u * u * t * p1y + 3 * u * t * t * p2y + t * t * t * p3y;
                boolean flip = (ax - x) * (by - y) - (ay - y) * (bx - x) > 0f;
                vc.addVertexWith2DPose(pose, x, y).setColor(color);
                vc.addVertexWith2DPose(pose, flip ? bx : ax, flip ? by : ay).setColor(color);
                vc.addVertexWith2DPose(pose, flip ? ax : bx, flip ? ay : by).setColor(color);
                vc.addVertexWith2DPose(pose, x, y).setColor(color);
                float sx = bx - ax, sy = by - ay, len = (float) Math.sqrt(sx * sx + sy * sy);
                if (len > 0f) {
                    float nx = sy / len * px, ny = -sx / len * px;
                    if (nx * ((ax + bx) / 2f - x) + ny * ((ay + by) / 2f - y) < 0f) { nx = -nx; ny = -ny; }
                    SmoothShapes.quad(vc, pose, new float[]{ax, bx, bx + nx, ax + nx}, new float[]{ay, by, by + ny, ay + ny}, new int[]{color, color, clear, clear});
                }
                ax = bx;
                ay = by;
            }
        }

        @Override public RenderPipeline pipeline()   { return RenderPipelines.GUI; }
        @Override public TextureSetup textureSetup() { return TextureSetup.noTexture(); }
    }

    private record Poly(Matrix3x2f pose, float[] x, float[] y, float[] nm, float cx, float cy, int color, float px,
                        ScreenRectangle scissorArea, ScreenRectangle bounds) implements GuiElementRenderState {

        @Override
        public void buildVertices(VertexConsumer vc) {
            int n = x.length, clear = fade(color, 0f);
            int[] tris = earClip(x, y);
            if (tris == null) {
                for (int i = 0; i < n; i++) {
                    int j = (i + 1) % n;
                    boolean flip = (x[i] - cx) * (y[j] - cy) - (y[i] - cy) * (x[j] - cx) > 0f;
                    vc.addVertexWith2DPose(pose, cx, cy).setColor(color);
                    vc.addVertexWith2DPose(pose, flip ? x[j] : x[i], flip ? y[j] : y[i]).setColor(color);
                    vc.addVertexWith2DPose(pose, flip ? x[i] : x[j], flip ? y[i] : y[j]).setColor(color);
                    vc.addVertexWith2DPose(pose, cx, cy).setColor(color);
                }
            } else {
                for (int t = 0; t < tris.length; t += 3) {
                    int a = tris[t], b = tris[t + 1], c = tris[t + 2];
                    boolean flip = (x[b] - x[a]) * (y[c] - y[a]) - (y[b] - y[a]) * (x[c] - x[a]) > 0f;
                    vc.addVertexWith2DPose(pose, x[a], y[a]).setColor(color);
                    vc.addVertexWith2DPose(pose, flip ? x[c] : x[b], flip ? y[c] : y[b]).setColor(color);
                    vc.addVertexWith2DPose(pose, flip ? x[b] : x[c], flip ? y[b] : y[c]).setColor(color);
                    vc.addVertexWith2DPose(pose, x[a], y[a]).setColor(color);
                }
            }
            for (int i = 0; i < n; i++) {
                int j = (i + 1) % n;
                SmoothShapes.quad(vc, pose,
                        new float[]{x[i], x[j], x[j] + nm[j * 2] * px, x[i] + nm[i * 2] * px},
                        new float[]{y[i], y[j], y[j] + nm[j * 2 + 1] * px, y[i] + nm[i * 2 + 1] * px},
                        new int[]{color, color, clear, clear});
            }
        }

        @Override public RenderPipeline pipeline()   { return RenderPipelines.GUI; }
        @Override public TextureSetup textureSetup() { return TextureSetup.noTexture(); }
    }

    private record PolyStroke(Matrix3x2f pose, float[] x, float[] y, float[] nm, int[] c, boolean closed, float w, float px,
                              ScreenRectangle scissorArea, ScreenRectangle bounds) implements GuiElementRenderState {

        @Override
        public void buildVertices(VertexConsumer vc) {
            int n = x.length;
            for (int i = 0; i < (closed ? n : n - 1); i++) {
                int j = (i + 1) % n;
                float ix = nm[i * 2], iy = nm[i * 2 + 1], jx = nm[j * 2], jy = nm[j * 2 + 1];
                int ci = c[i], cj = c[j], ki = fade(ci, 0f), kj = fade(cj, 0f);
                float[] o = {0f, w, w + px};
                SmoothShapes.quad(vc, pose,
                        new float[]{x[i] + ix * px, x[j] + jx * px, x[j], x[i]},
                        new float[]{y[i] + iy * px, y[j] + jy * px, y[j], y[i]},
                        new int[]{ki, kj, cj, ci});
                SmoothShapes.quad(vc, pose,
                        new float[]{x[i], x[j], x[j] - jx * o[1], x[i] - ix * o[1]},
                        new float[]{y[i], y[j], y[j] - jy * o[1], y[i] - iy * o[1]},
                        new int[]{ci, cj, cj, ci});
                SmoothShapes.quad(vc, pose,
                        new float[]{x[i] - ix * o[1], x[j] - jx * o[1], x[j] - jx * o[2], x[i] - ix * o[2]},
                        new float[]{y[i] - iy * o[1], y[j] - jy * o[1], y[j] - jy * o[2], y[i] - iy * o[2]},
                        new int[]{ci, cj, kj, ki});
            }
        }

        @Override public RenderPipeline pipeline()   { return RenderPipelines.GUI; }
        @Override public TextureSetup textureSetup() { return TextureSetup.noTexture(); }
    }

    private static void quad(VertexConsumer vc, Matrix3x2f pose, float[] x, float[] y, int[] c) {
        float a = (x[1] - x[0]) * (y[2] - y[0]) - (y[1] - y[0]) * (x[2] - x[0]);
        float b = (x[2] - x[0]) * (y[3] - y[0]) - (y[2] - y[0]) * (x[3] - x[0]);
        int s = (a > 0f) != (b > 0f) ? 1 : 0;
        boolean flip = (s == 0 ? a : (x[2] - x[1]) * (y[3] - y[1]) - (y[2] - y[1]) * (x[3] - x[1])) > 0f;
        for (int k = 0; k < 4; k++) {
            int j = ((flip ? 3 - k : k) + s) & 3;
            vc.addVertexWith2DPose(pose, x[j], y[j]).setColor(c[j]);
        }
    }

    private record Tri(Matrix3x2f pose, float ax, float ay, float bx, float by, float cx, float cy, int color, float px,
                       ScreenRectangle scissorArea, ScreenRectangle bounds) implements GuiElementRenderState {

        @Override
        public void buildVertices(VertexConsumer vc) {
            vc.addVertexWith2DPose(pose, ax, ay).setColor(color);
            vc.addVertexWith2DPose(pose, bx, by).setColor(color);
            vc.addVertexWith2DPose(pose, cx, cy).setColor(color);
            vc.addVertexWith2DPose(pose, ax, ay).setColor(color);
            edge(vc, ax, ay, bx, by, cx, cy);
            edge(vc, bx, by, cx, cy, ax, ay);
            edge(vc, cx, cy, ax, ay, bx, by);
        }

        private void edge(VertexConsumer vc, float x0, float y0, float x1, float y1, float ox, float oy) {
            float dx = x1 - x0, dy = y1 - y0, len = (float) Math.sqrt(dx * dx + dy * dy);
            if (len <= 0f) return;
            float nx = dy / len * px, ny = -dx / len * px;
            if (nx * (ox - x0) + ny * (oy - y0) > 0f) { nx = -nx; ny = -ny; }
            int clear = fade(color, 0f);
            quad(vc, pose, new float[]{x0, x1, x1 + nx, x0 + nx}, new float[]{y0, y1, y1 + ny, y0 + ny}, new int[]{color, color, clear, clear});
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
