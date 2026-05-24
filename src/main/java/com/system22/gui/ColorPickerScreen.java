package com.system22.gui;

import com.system22.data.DataStore;
import com.system22.util.GuiUtil;
import com.system22.util.OpenAnim;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * Dev-only color picker styled after Odin's ColorSetting.
 *
 * Layout: SV square (click/drag to set saturation + value), hue slider,
 * opacity slider with a typed 0–100 % input, hex field. Saturation, value,
 * hue, and alpha are tracked separately so non-saturated colors (white,
 * grays, pastels) round-trip through hex without snapping.
 */
public class ColorPickerScreen extends Screen {

    private static final int C_BG       = 0xFF0D0D0D;
    private static final int C_BORDER   = 0xFF1C1C1C;
    private static final int C_TITLEBAR = 0xFF141414;
    private static final int C_TEXT     = 0xFFD8D8D8;
    private static final int C_DIM      = 0xFF6E6E6E;
    private static final int C_ACCENT   = 0xFFFF79C6;

    private static final int W = 280;
    private static final int H_OPAQUE_ONLY = 270; // shorter when opacity row is hidden
    private static final int H_DEFAULT     = 300;

    private static final int PAD       = 10;
    private static final int TITLE_H   = 18;
    private static final int SV_H      = 130;
    private static final int SLIDER_H  = 14;
    private static final int FIELD_H   = 16;
    private static final int OPA_NUM_W = 32;
    private static final int BTN_H     = 16;

    private final Screen        parent;
    private final String        label;
    private final IntSupplier   getter;
    private final IntConsumer   setter;
    private final int           defaultColor;
    private final boolean       lockAlpha;
    private final int           H;

    private int px, py;

    private final OpenAnim openAnim = new OpenAnim();

    // HSV + alpha state.
    private float hue;       // 0..1
    private float sat;       // 0..1
    private float val;       // 0..1
    private int   alpha;     // 0..255

    private EditBox hexBox;
    private EditBox opaBox;
    private boolean syncing = false; // suppress responder loops

    // Drag region — 0 none, 1 SV, 2 hue, 3 opacity
    private int dragging = 0;

    // Cached rects (set each render so click handlers can reuse).
    private int svX1, svY1, svX2, svY2;
    private int hueX1, hueY1, hueX2, hueY2;
    private int opaX1, opaY1, opaX2, opaY2;

    public ColorPickerScreen(Screen parent, String label,
                             IntSupplier getter, IntConsumer setter, int defaultColor) {
        this(parent, label, getter, setter, defaultColor, false);
    }

    public ColorPickerScreen(Screen parent, String label,
                             IntSupplier getter, IntConsumer setter,
                             int defaultColor, boolean lockAlpha) {
        super(Component.literal("Color Picker"));
        this.parent       = parent;
        this.label        = label;
        this.getter       = getter;
        this.setter       = setter;
        this.defaultColor = defaultColor;
        this.lockAlpha    = lockAlpha;
        this.H            = lockAlpha ? H_OPAQUE_ONLY : H_DEFAULT;
    }

    @Override
    protected void init() {
        px = (width  - W) / 2;
        py = (height - H) / 2;

        loadFromArgb(getter.getAsInt());
        if (lockAlpha) alpha = 0xFF;

        // Layout: hex row Y depends on whether the opacity row is present.
        int y = py + TITLE_H + PAD + SV_H + 12 + SLIDER_H + 12;
        if (!lockAlpha) {
            int opaNumX = px + W - PAD - OPA_NUM_W;
            opaBox = new EditBox(font, opaNumX, y - 1, OPA_NUM_W, SLIDER_H + 2, Component.literal("opacity"));
            opaBox.setMaxLength(3);
            opaBox.setBordered(true);
            opaBox.setValue(String.valueOf(Math.round(alpha / 2.55f)));
            opaBox.setResponder(this::onOpaTyped);
            addRenderableWidget(opaBox);
            y += SLIDER_H + 12;
        }
        int hexX = px + PAD + 20;
        hexBox = new EditBox(font, hexX, y, W - 2 * PAD - 20, FIELD_H, Component.literal("hex"));
        hexBox.setMaxLength(6);
        hexBox.setBordered(true);
        hexBox.setValue(String.format("%06X", currentRgb()));
        hexBox.setResponder(this::onHexTyped);
        addRenderableWidget(hexBox);
    }

    // ── State sync ────────────────────────────────────────────────────────

    private void loadFromArgb(int argb) {
        alpha = (argb >>> 24) & 0xFF;
        rgbToHsv(argb & 0xFFFFFF);
    }

    private int currentRgb() { return hsvToRgb(hue, sat, val); }

    private int currentArgb() { return (alpha << 24) | (currentRgb() & 0xFFFFFF); }

    private void push() { setter.accept(currentArgb()); }

    private void syncHex() {
        if (hexBox == null) return;
        syncing = true;
        String s = String.format("%06X", currentRgb());
        if (!s.equals(hexBox.getValue())) hexBox.setValue(s);
        syncing = false;
    }

    private void syncOpa() {
        if (opaBox == null) return;
        syncing = true;
        String s = String.valueOf(Math.round(alpha / 2.55f));
        if (!s.equals(opaBox.getValue())) opaBox.setValue(s);
        syncing = false;
    }

    private void onHexTyped(String s) {
        if (syncing) return;
        if (s.length() != 6) return;
        try {
            int rgb = Integer.parseInt(s, 16);
            rgbToHsv(rgb);
            push();
        } catch (NumberFormatException ignored) {}
    }

    private void onOpaTyped(String s) {
        if (syncing) return;
        if (s.isEmpty()) return;
        try {
            int pct = Math.max(0, Math.min(100, Integer.parseInt(s)));
            alpha = Math.round(pct * 2.55f);
            push();
        } catch (NumberFormatException ignored) {}
    }

    // ── Render ────────────────────────────────────────────────────────────

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        g.fill(0, 0, width, height, 0x80000000);
        openAnim.push(g, px + W / 2f, py + H / 2f);

        GuiUtil.fillRounded(g, px - 1, py - 1, px + W + 1, py + H + 1, 11, C_BORDER);
        GuiUtil.fillRounded(g, px, py, px + W, py + H, 10, C_BG);

        GuiUtil.fillRoundedTop(g, px, py, px + W, py + TITLE_H, 10, C_TITLEBAR);
        g.drawString(font, "// " + label, px + PAD, py + (TITLE_H - 8) / 2, C_ACCENT, false);

        int y = py + TITLE_H + PAD;

        // ── SV square ──────────────────────────────────────────────────────
        svX1 = px + PAD; svX2 = px + W - PAD;
        svY1 = y;        svY2 = y + SV_H;
        int pureHueRgb = hsvToRgb(hue, 1f, 1f);
        // White → pure hue, left to right
        drawHGradient(g, svX1, svY1, svX2, svY2, 0xFFFFFFFF, 0xFF000000 | pureHueRgb);
        // Transparent → black, top to bottom
        drawVGradient(g, svX1, svY1, svX2, svY2, 0x00000000, 0xFF000000);
        g.renderOutline(svX1 - 1, svY1 - 1, svX2 - svX1 + 2, svY2 - svY1 + 2, C_BORDER);
        drawSvCursor(g,
            svX1 + Math.round(sat * (svX2 - svX1)),
            svY1 + Math.round((1f - val) * (svY2 - svY1)));
        y = svY2 + 12;

        // ── Hue slider ─────────────────────────────────────────────────────
        hueX1 = px + PAD; hueX2 = px + W - PAD;
        hueY1 = y;        hueY2 = y + SLIDER_H;
        drawHueGradient(g, hueX1, hueY1, hueX2, hueY2);
        g.renderOutline(hueX1 - 1, hueY1 - 1, hueX2 - hueX1 + 2, hueY2 - hueY1 + 2, C_BORDER);
        drawSliderThumb(g, hueX1 + Math.round(hue * (hueX2 - hueX1)), hueY1, hueY2);
        y = hueY2 + 12;

        // ── Opacity slider + numeric input (hidden when alpha is locked) ──
        if (!lockAlpha) {
            opaX1 = px + PAD;
            opaX2 = px + W - PAD - OPA_NUM_W - 6;
            opaY1 = y;
            opaY2 = y + SLIDER_H;
            drawCheckerboard(g, opaX1, opaY1, opaX2, opaY2);
            drawHGradient(g, opaX1, opaY1, opaX2, opaY2,
                    0x00000000 | (currentRgb() & 0xFFFFFF),
                    0xFF000000 | (currentRgb() & 0xFFFFFF));
            g.renderOutline(opaX1 - 1, opaY1 - 1, opaX2 - opaX1 + 2, opaY2 - opaY1 + 2, C_BORDER);
            drawSliderThumb(g, opaX1 + Math.round(alpha / 255f * (opaX2 - opaX1)), opaY1, opaY2);
            g.drawString(font, "%", opaX2 + 24, opaY1 + (SLIDER_H - 8) / 2, C_DIM, false);
            y = opaY2 + 12;
        } else {
            // Mark rect invalid so click handler can't hit it.
            opaX1 = opaX2 = opaY1 = opaY2 = -1;
        }

        // ── Hex row label "#"; the EditBox renders itself ─────────────────
        g.drawString(font, "#", px + PAD + 8, y + (FIELD_H - 8) / 2, C_DIM, false);
        y += FIELD_H + 12;

        // ── Buttons ────────────────────────────────────────────────────────
        int btnY = py + H - PAD - BTN_H;
        int btnW = (W - 2 * PAD - 8) / 2;
        drawButton(g, px + PAD,            btnY, btnW, BTN_H, "Reset", mx, my, C_DIM);
        drawButton(g, px + PAD + btnW + 8, btnY, btnW, BTN_H, "Done",  mx, my, C_ACCENT);

        openAnim.pop(g);
        super.render(g, mx, my, delta);
    }

    private void drawSvCursor(GuiGraphics g, int cx, int cy) {
        // Outer dark ring + inner white ring so it reads on both light + dark zones.
        g.fill(cx - 4, cy - 1, cx + 5, cy + 2, 0xFF000000);
        g.fill(cx - 1, cy - 4, cx + 2, cy + 5, 0xFF000000);
        g.fill(cx - 3, cy,     cx + 4, cy + 1, 0xFFFFFFFF);
        g.fill(cx,     cy - 3, cx + 1, cy + 4, 0xFFFFFFFF);
    }

    private void drawSliderThumb(GuiGraphics g, int cx, int y1, int y2) {
        g.fill(cx - 1, y1 - 2, cx + 2, y2 + 2, 0xFF000000);
        g.fill(cx,     y1 - 1, cx + 1, y2 + 1, 0xFFFFFFFF);
    }

    private void drawButton(GuiGraphics g, int x, int y, int w, int h, String txt, int mx, int my, int accent) {
        boolean hov = mx >= x && mx < x + w && my >= y && my < y + h;
        g.fill(x, y, x + w, y + h, hov ? 0xFF1A1A1A : 0xFF111111);
        g.renderOutline(x, y, w, h, hov ? accent : C_BORDER);
        int tw = font.width(txt);
        g.drawString(font, txt, x + (w - tw) / 2, y + (h - 8) / 2, hov ? accent : C_TEXT, false);
    }

    // ── Mouse ─────────────────────────────────────────────────────────────

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        int mx = (int) event.x(), my = (int) event.y();
        if (event.button() == 0) {
            if (inRect(mx, my, svX1, svY1, svX2, svY2)) {
                dragging = 1; updateSv(mx, my); return true;
            }
            if (inRect(mx, my, hueX1, hueY1, hueX2, hueY2)) {
                dragging = 2; updateHue(mx); return true;
            }
            if (inRect(mx, my, opaX1, opaY1, opaX2, opaY2)) {
                dragging = 3; updateOpa(mx); return true;
            }
            int btnY = py + H - PAD - BTN_H;
            int btnW = (W - 2 * PAD - 8) / 2;
            if (my >= btnY && my < btnY + BTN_H) {
                int r1 = px + PAD, r2 = r1 + btnW;
                int d1 = r2 + 8, d2 = d1 + btnW;
                if (mx >= r1 && mx < r2) {
                    loadFromArgb(defaultColor);
                    syncHex(); syncOpa(); push();
                    return true;
                }
                if (mx >= d1 && mx < d2) { onClose(); return true; }
            }
        }
        return super.mouseClicked(event, isDoubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (event.button() == 0 && dragging != 0) {
            int mx = (int) event.x(), my = (int) event.y();
            switch (dragging) {
                case 1 -> updateSv(mx, my);
                case 2 -> updateHue(mx);
                case 3 -> updateOpa(mx);
            }
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == 0 && dragging != 0) { dragging = 0; return true; }
        return super.mouseReleased(event);
    }

    private void updateSv(int mx, int my) {
        sat = clamp01((mx - svX1) / (float)(svX2 - svX1));
        val = 1f - clamp01((my - svY1) / (float)(svY2 - svY1));
        syncHex();
        push();
    }

    private void updateHue(int mx) {
        hue = clamp01((mx - hueX1) / (float)(hueX2 - hueX1));
        syncHex();
        push();
    }

    private void updateOpa(int mx) {
        float t = clamp01((mx - opaX1) / (float)(opaX2 - opaX1));
        alpha = Math.round(t * 255);
        syncOpa();
        push();
    }

    private static boolean inRect(int mx, int my, int x1, int y1, int x2, int y2) {
        return mx >= x1 && mx <= x2 && my >= y1 && my <= y2;
    }

    private static float clamp01(float f) { return f < 0f ? 0f : (f > 1f ? 1f : f); }

    @Override
    public boolean keyPressed(KeyEvent event) {
        boolean hexFocused = hexBox != null && hexBox.isFocused();
        boolean opaFocused = opaBox != null && opaBox.isFocused();
        if (hexFocused || opaFocused) {
            if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
                if (hexBox != null) hexBox.setFocused(false);
                if (opaBox != null) opaBox.setFocused(false);
                return true;
            }
            return super.keyPressed(event);
        }
        if (event.key() == GLFW.GLFW_KEY_ESCAPE || event.key() == GLFW.GLFW_KEY_ENTER) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        push();
        DataStore.saveSettings();
        Minecraft.getInstance().setScreen(parent);
    }

    @Override public boolean isPauseScreen() { return false; }

    // ── HSV math ──────────────────────────────────────────────────────────

    /** Sets hue / sat / val from an RGB int. Preserves hue when sat collapses to 0. */
    private void rgbToHsv(int rgb) {
        float r = ((rgb >> 16) & 0xFF) / 255f;
        float g = ((rgb >>  8) & 0xFF) / 255f;
        float b = ( rgb        & 0xFF) / 255f;
        float max = Math.max(r, Math.max(g, b));
        float min = Math.min(r, Math.min(g, b));
        float d = max - min;
        val = max;
        sat = max == 0f ? 0f : d / max;
        if (d != 0f) {
            float h;
            if      (max == r) h = ((g - b) / d) % 6f;
            else if (max == g) h = ((b - r) / d) + 2f;
            else               h = ((r - g) / d) + 4f;
            h /= 6f;
            if (h < 0f) h += 1f;
            hue = h;
        }
        // else: keep previous hue so the SV square's column doesn't reset when the
        // user types FFFFFF / a gray.
    }

    private static int hsvToRgb(float h, float s, float v) {
        h = ((h % 1f) + 1f) % 1f;
        float r, g, b;
        float i = h * 6f;
        float f = i - (float) Math.floor(i);
        int   k = (int) Math.floor(i) % 6;
        float p = v * (1f - s);
        float q = v * (1f - f * s);
        float t = v * (1f - (1f - f) * s);
        switch (k) {
            case 0 -> { r = v; g = t; b = p; }
            case 1 -> { r = q; g = v; b = p; }
            case 2 -> { r = p; g = v; b = t; }
            case 3 -> { r = p; g = q; b = v; }
            case 4 -> { r = t; g = p; b = v; }
            default -> { r = v; g = p; b = q; }
        }
        int rr = Math.round(r * 255), gg = Math.round(g * 255), bb = Math.round(b * 255);
        return (rr << 16) | (gg << 8) | bb;
    }

    // ── Gradient + checkerboard helpers ───────────────────────────────────

    private static void drawHGradient(GuiGraphics g, int x1, int y1, int x2, int y2, int left, int right) {
        int w = x2 - x1;
        int la = (left >>> 24) & 0xFF, lr = (left >> 16) & 0xFF, lg = (left >> 8) & 0xFF, lb = left & 0xFF;
        int ra = (right >>> 24) & 0xFF, rr = (right >> 16) & 0xFF, rg = (right >> 8) & 0xFF, rb = right & 0xFF;
        for (int i = 0; i < w; i++) {
            float t = i / (float) w;
            int a = Math.round(la + (ra - la) * t);
            int rc = Math.round(lr + (rr - lr) * t);
            int gc = Math.round(lg + (rg - lg) * t);
            int bc = Math.round(lb + (rb - lb) * t);
            g.fill(x1 + i, y1, x1 + i + 1, y2, (a << 24) | (rc << 16) | (gc << 8) | bc);
        }
    }

    private static void drawVGradient(GuiGraphics g, int x1, int y1, int x2, int y2, int top, int bottom) {
        int h = y2 - y1;
        int ta = (top >>> 24) & 0xFF, tr = (top >> 16) & 0xFF, tg = (top >> 8) & 0xFF, tb = top & 0xFF;
        int ba = (bottom >>> 24) & 0xFF, br = (bottom >> 16) & 0xFF, bg = (bottom >> 8) & 0xFF, bb = bottom & 0xFF;
        for (int i = 0; i < h; i++) {
            float t = i / (float) h;
            int a = Math.round(ta + (ba - ta) * t);
            int rc = Math.round(tr + (br - tr) * t);
            int gc = Math.round(tg + (bg - tg) * t);
            int bc = Math.round(tb + (bb - tb) * t);
            g.fill(x1, y1 + i, x2, y1 + i + 1, (a << 24) | (rc << 16) | (gc << 8) | bc);
        }
    }

    private static void drawHueGradient(GuiGraphics g, int x1, int y1, int x2, int y2) {
        int w = x2 - x1;
        for (int i = 0; i < w; i++) {
            int rgb = hsvToRgb(i / (float) w, 1f, 1f);
            g.fill(x1 + i, y1, x1 + i + 1, y2, 0xFF000000 | rgb);
        }
    }

    private static void drawCheckerboard(GuiGraphics g, int x1, int y1, int x2, int y2) {
        int tile = 4;
        for (int y = y1; y < y2; y += tile) {
            for (int x = x1; x < x2; x += tile) {
                boolean dark = (((x - x1) / tile + (y - y1) / tile) & 1) == 0;
                g.fill(x, y, Math.min(x + tile, x2), Math.min(y + tile, y2),
                        dark ? 0xFF707070 : 0xFFB0B0B0);
            }
        }
    }
}
