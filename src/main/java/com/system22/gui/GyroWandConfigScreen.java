package com.system22.gui;

import com.system22.data.DataStore;
import com.system22.util.GuiUtil;
import com.system22.util.OpenAnim;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * Dedicated configurator for the Gyro Wand overlay.
 * Toggle, color, and (future) slider rows. Styled after SimonSaysAnnounceScreen.
 */
public class GyroWandConfigScreen extends Screen {

    private static final int C_BG       = 0xFF0D0D0D;
    private static final int C_BORDER   = 0xFF1C1C1C;
    private static final int C_TITLEBAR = 0xFF141414;
    private static final int C_VAL_ON   = 0xFFD8D8D8;
    private static final int C_VAL_OFF  = 0xFF3A1818;

    private static final int ACC        = 0xFF5DA9FF; // Dungeon-tab accent (blueish)
    private static final int ACC_KEY    = 0xFF4AF068;

    private static final int W          = 520;
    private static final int TITLE_H    = 22;
    private static final int PAD        = 10;
    private static final int ROW_H      = 22;
    private static final int LABEL_X    = 18;
    private static final int VAL_X      = 320;
    private static final int VAL_W      = 180;
    private static final int BTN_H      = 16;

    private final Screen parent;
    private int px, py, panelH;
    private final List<Row> rows = new ArrayList<>();
    private Row draggingSlider = null;

    public GyroWandConfigScreen(Screen parent) {
        super(Component.literal("Gyro Wand"));
        this.parent = parent;
        buildRows();
    }

    private void buildRows() {
        rows.clear();
        rows.add(Row.toggle("Show Cooldown",
                () -> DataStore.settings.gyroWandShowCd,
                v -> DataStore.settings.gyroWandShowCd = v,
                null));
        rows.add(Row.color("Gyro Range Color",
                () -> DataStore.settings.gyroWandColor,
                v -> DataStore.settings.gyroWandColor = v,
                0x8055FF55,
                () -> !DataStore.settings.gyroWandShowCd));
        rows.add(Row.color("Active Gyro Range Color",
                () -> DataStore.settings.gyroWandColor,
                v -> DataStore.settings.gyroWandColor = v,
                0x8055FF55,
                () -> DataStore.settings.gyroWandShowCd));
        rows.add(Row.color("Inactive Gyro Range Color",
                () -> DataStore.settings.gyroWandCdColor,
                v -> DataStore.settings.gyroWandCdColor = v,
                0x80FF5555,
                () -> DataStore.settings.gyroWandShowCd));
        rows.add(Row.toggle("Depth Check",
                () -> DataStore.settings.gyroWandDepth,
                v -> DataStore.settings.gyroWandDepth = v,
                null));
        rows.add(Row.toggle("Block Highlight",
                () -> DataStore.settings.gyroWandBlock,
                v -> {
                    DataStore.settings.gyroWandBlock = v;
                    if (v) DataStore.settings.gyroWandFillArea = false;
                },
                null));
        rows.add(Row.toggle("Block Depth Check",
                () -> DataStore.settings.gyroWandBlockDepth,
                v -> DataStore.settings.gyroWandBlockDepth = v,
                () -> DataStore.settings.gyroWandBlock));
        rows.add(Row.color("Block Color",
                () -> DataStore.settings.gyroWandBlockColor,
                v -> DataStore.settings.gyroWandBlockColor = v,
                0x8055FF55,
                () -> DataStore.settings.gyroWandBlock));
        rows.add(Row.toggle("Fill Gyro Area",
                () -> DataStore.settings.gyroWandFillArea,
                v -> {
                    DataStore.settings.gyroWandFillArea = v;
                    if (v) DataStore.settings.gyroWandBlock = false;
                },
                null));
        rows.add(Row.slider("Line Thickness",
                () -> DataStore.settings.gyroWandLineThick,
                v -> DataStore.settings.gyroWandLineThick = (float) v,
                null));
        rows.add(Row.slider("Ring Height",
                () -> DataStore.settings.gyroWandRingHeight,
                v -> DataStore.settings.gyroWandRingHeight = (float) v,
                null));
    }

    private List<Row> visibleRows() {
        List<Row> v = new ArrayList<>();
        for (Row r : rows) if (r.visible == null || r.visible.getAsBoolean()) v.add(r);
        return v;
    }

    @Override public boolean isPauseScreen()    { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override
    protected void init() {
        recomputeLayout();
    }

    private void recomputeLayout() {
        List<Row> v = visibleRows();
        panelH = TITLE_H + PAD + v.size() * ROW_H + PAD + BTN_H + PAD;
        px = (width  - W) / 2;
        py = (height - panelH) / 2;
    }

    private final OpenAnim openAnim = new OpenAnim();

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        recomputeLayout();
        g.fill(0, 0, width, height, 0x80000000);
        openAnim.push(g, px + W / 2f, py + panelH / 2f);
        GuiUtil.fillRounded(g, px - 1, py - 1, px + W + 1, py + panelH + 1, 11, C_BORDER);
        GuiUtil.fillRounded(g, px, py, px + W, py + panelH, 10, C_BG);

        // Title bar
        GuiUtil.fillRoundedTop(g, px, py, px + W, py + TITLE_H, 10, C_TITLEBAR);
        int dy = py + TITLE_H / 2;
        drawCircle(g, px + 12, dy, 0xFFFF5F56);
        drawCircle(g, px + 26, dy, 0xFFFFBD2E);
        drawCircle(g, px + 40, dy, 0xFF27C93F);
        g.drawString(font, "// gyro wand", px + 54, py + (TITLE_H - 8) / 2, ACC, false);

        // Rows
        List<Row> v = visibleRows();
        for (int i = 0; i < v.size(); i++) {
            Row r = v.get(i);
            int ry = py + TITLE_H + PAD + i * ROW_H;
            int textY = ry + (ROW_H - 8) / 2;

            boolean rowHov = mx >= px + 2 && mx < px + W - 2 && my >= ry && my < ry + ROW_H;
            if (rowHov) g.fill(px + 2, ry, px + W - 2, ry + ROW_H, 0xFF111111);

            g.drawString(font, "*",     px + PAD,     textY, ACC,     false);
            g.drawString(font, r.label, px + LABEL_X, textY, ACC_KEY, false);

            if (r.type == Row.Type.TOGGLE) {
                boolean on = r.getBool.getAsBoolean();
                String  s  = on ? "ON" : "OFF";
                int     sx = px + VAL_X + (VAL_W - font.width(s)) / 2;
                boolean hov = mx >= px + VAL_X && mx < px + VAL_X + VAL_W
                            && my >= ry && my < ry + ROW_H;
                g.drawString(font, s, sx, textY, on ? C_VAL_ON : C_VAL_OFF, false);
                if (hov) g.fill(px + VAL_X, ry + ROW_H - 2, px + VAL_X + VAL_W, ry + ROW_H - 1, ACC);
            } else if (r.type == Row.Type.COLOR) {
                int argb = r.getInt.getAsInt();
                int sw = 56, sh = 10;
                int sx = px + VAL_X + (VAL_W - sw) / 2;
                int sy = ry + (ROW_H - sh) / 2;
                drawCheckerboard(g, sx, sy, sw, sh);
                g.fill(sx, sy, sx + sw, sy + sh, argb);
                boolean hov = mx >= sx - 4 && mx < sx + sw + 4 && my >= ry && my < ry + ROW_H;
                g.renderOutline(sx - 1, sy - 1, sw + 2, sh + 2, hov ? ACC : C_BORDER);
            } else if (r.type == Row.Type.SLIDER) {
                double val = clamp01(r.getDouble.getAsDouble());
                int step = (int) Math.round(val * 10.0);
                int tw = 120, th = 4;
                int tx = px + VAL_X + (VAL_W - tw) / 2 - 12;
                int ty = ry + (ROW_H - th) / 2;
                // track
                g.fill(tx, ty, tx + tw, ty + th, 0xFF2A2A2A);
                // filled portion
                int hx = tx + (int) (tw * (step / 10.0));
                g.fill(tx, ty, hx, ty + th, ACC);
                // handle
                int knobX = hx;
                g.fill(knobX - 2, ty - 3, knobX + 3, ty + th + 3, ACC);
                // value text
                String txt = step + "/10";
                g.drawString(font, txt, tx + tw + 6, textY, C_VAL_ON, false);
            }
        }

        int btnY = py + panelH - PAD - BTN_H;
        drawButton(g, px + PAD, btnY, W - 2 * PAD, BTN_H, "Done", mx, my);
        openAnim.pop(g);
        super.render(g, mx, my, delta);
    }

    private static void drawCheckerboard(GuiGraphics g, int x, int y, int w, int h) {
        int s = 2;
        for (int yy = 0; yy < h; yy += s) {
            for (int xx = 0; xx < w; xx += s) {
                int c = ((xx / s + yy / s) & 1) == 0 ? 0xFF505050 : 0xFF303030;
                g.fill(x + xx, y + yy, Math.min(x + xx + s, x + w), Math.min(y + yy + s, y + h), c);
            }
        }
    }

    private void drawButton(GuiGraphics g, int x, int y, int w, int h, String txt, int mx, int my) {
        boolean hov = mx >= x && mx < x + w && my >= y && my < y + h;
        g.fill(x, y, x + w, y + h, hov ? 0xFF1A1A1A : 0xFF111111);
        g.renderOutline(x, y, w, h, hov ? ACC : C_BORDER);
        int tw = font.width(txt);
        g.drawString(font, txt, x + (w - tw) / 2, y + (h - 8) / 2, hov ? ACC : C_VAL_ON, false);
    }

    private static void drawCircle(GuiGraphics g, int cx, int cy, int color) {
        g.fill(cx - 2, cy - 1, cx + 3, cy + 2, color);
        g.fill(cx - 1, cy - 2, cx + 2, cy + 3, color);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        int mx = (int) event.x(), my = (int) event.y();
        if (event.button() == 0) {
            // Traffic-light close
            int dy = py + TITLE_H / 2;
            if (my >= dy - 4 && my <= dy + 4 && mx >= px + 8 && mx <= px + 17) {
                onClose(); return true;
            }
            // Click outside panel → close
            if (mx < px || mx >= px + W || my < py || my >= py + panelH) {
                onClose(); return true;
            }
            // Row hit-tests
            List<Row> v = visibleRows();
            for (int i = 0; i < v.size(); i++) {
                int ry = py + TITLE_H + PAD + i * ROW_H;
                if (my < ry || my >= ry + ROW_H) continue;
                Row r = v.get(i);
                if (r.type == Row.Type.TOGGLE) {
                    if (mx >= px + VAL_X && mx < px + VAL_X + VAL_W) {
                        r.setBool.accept(!r.getBool.getAsBoolean());
                        DataStore.saveSettings();
                        return true;
                    }
                } else if (r.type == Row.Type.COLOR) {
                    int sw = 56;
                    int sx = px + VAL_X + (VAL_W - sw) / 2;
                    if (mx >= sx - 4 && mx < sx + sw + 4) {
                        // lockAlpha = false so the picker exposes the opacity slider
                        Minecraft.getInstance().setScreen(new ColorPickerScreen(
                                this, r.label, r.getInt, r.setInt, r.defaultColor, false));
                        return true;
                    }
                } else if (r.type == Row.Type.SLIDER) {
                    int tw = 120;
                    int tx = px + VAL_X + (VAL_W - tw) / 2 - 12;
                    if (mx >= tx - 4 && mx < tx + tw + 4) {
                        draggingSlider = r;
                        updateSlider(r, mx, tx, tw);
                        DataStore.saveSettings();
                        return true;
                    }
                }
            }
            // Done
            int btnY = py + panelH - PAD - BTN_H;
            if (my >= btnY && my < btnY + BTN_H && mx >= px + PAD && mx < px + W - PAD) {
                onClose(); return true;
            }
        }
        return super.mouseClicked(event, isDoubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        if (draggingSlider != null && event.button() == 0) {
            int tw = 120;
            int tx = px + VAL_X + (VAL_W - tw) / 2 - 12;
            updateSlider(draggingSlider, (int) event.x(), tx, tw);
            return true;
        }
        return super.mouseDragged(event, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (draggingSlider != null && event.button() == 0) {
            DataStore.saveSettings();
            draggingSlider = null;
            return true;
        }
        return super.mouseReleased(event);
    }

    private static void updateSlider(Row r, int mouseX, int tx, int tw) {
        double frac = clamp01((mouseX - tx) / (double) tw);
        int step = (int) Math.round(frac * 10.0);
        r.setDouble.accept(step / 10.0);
    }

    private static double clamp01(double v) {
        return v < 0 ? 0 : (v > 1 ? 1 : v);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_ESCAPE || event.key() == GLFW.GLFW_KEY_ENTER) {
            onClose(); return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        DataStore.saveSettings();
        Minecraft.getInstance().setScreen(parent);
    }

    private static final class Row {
        enum Type { TOGGLE, COLOR, SLIDER }
        final Type type;
        final String label;
        final BooleanSupplier visible;
        // toggle
        BooleanSupplier getBool;
        Consumer<Boolean> setBool;
        // color
        IntSupplier getInt;
        IntConsumer setInt;
        int defaultColor;
        // slider (0..1)
        DoubleSupplier getDouble;
        DoubleConsumer setDouble;

        private Row(Type t, String label, BooleanSupplier visible) {
            this.type = t; this.label = label; this.visible = visible;
        }

        static Row toggle(String label, BooleanSupplier g, Consumer<Boolean> s, BooleanSupplier visible) {
            Row r = new Row(Type.TOGGLE, label, visible);
            r.getBool = g; r.setBool = s;
            return r;
        }

        static Row color(String label, IntSupplier g, IntConsumer s, int defaultColor, BooleanSupplier visible) {
            Row r = new Row(Type.COLOR, label, visible);
            r.getInt = g; r.setInt = s; r.defaultColor = defaultColor;
            return r;
        }

        static Row slider(String label, DoubleSupplier g, DoubleConsumer s, BooleanSupplier visible) {
            Row r = new Row(Type.SLIDER, label, visible);
            r.getDouble = g; r.setDouble = s;
            return r;
        }
    }
}
