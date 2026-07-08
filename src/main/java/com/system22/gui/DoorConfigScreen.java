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
 * Consolidated door configuration screen — every door setting in one place. Holds the 3D Door ESP
 * (mode dropdown, line width, ESP colors) and the 2D map door colors (thickness, gay door, per-type
 * colors). The master Door ESP on/off lives on the dungeon tab of {@code SettingsScreen}.
 *
 * Built on the {@link MapConfigScreen} row pattern, extended with a click-open DROPDOWN row type
 * (used to pick which door mode is active) instead of the cycle-on-click COMBO.
 */
public class DoorConfigScreen extends Screen {

    private static final int C_BG       = 0xFF0D0D0D;
    private static final int C_BORDER   = 0xFF1C1C1C;
    private static final int C_TITLEBAR = 0xFF141414;
    private static final int C_VAL_ON   = 0xFFD8D8D8;
    private static final int C_VAL_OFF  = 0xFF3A1818;

    private static final int ACC        = 0xFF8BE9FD;
    private static final int ACC_KEY    = 0xFF4AF068;
    private static final int SEC_COLOR  = 0xFF2E2E2E;

    private static final int W       = 540;
    private static final int TITLE_H = 22;
    private static final int PAD     = 10;
    private static final int ROW_H   = 22;
    private static final int SEC_H   = 16;
    private static final int LABEL_X = 18;
    private static final int VAL_X   = 330;
    private static final int VAL_W   = 190;
    private static final int BTN_H   = 16;
    private static final int MAX_BODY_H = 320;

    private static final int DD_W   = 150;
    private static final int DD_H   = 14;
    private static final int OPT_H  = 14;

    private final Screen parent;
    private int px, py, panelH, bodyH, bodyY;
    private int scroll = 0;
    private final List<Row> rows = new ArrayList<>();
    private Row draggingSlider = null;

    private Row openDropdown = null;
    private boolean ddDrawnThisFrame = false;
    private int ddBoxX, ddBoxY;

    public DoorConfigScreen(Screen parent) {
        super(Component.literal("Box Doors"));
        this.parent = parent;
        buildRows();
    }

    private void buildRows() {
        rows.clear();

        rows.add(Row.section("door esp (3d world)"));
        rows.add(Row.dropdown("Door Mode",
                () -> DataStore.settings.mapDoorEsp - 1, i -> DataStore.settings.mapDoorEsp = i + 1,
                () -> List.of("Full ESP", "Highlight + Fairy ESP", "Legit"), null));
        rows.add(Row.slider("ESP Line Width",
                () -> DataStore.settings.mapDoorEspWidth, v -> DataStore.settings.mapDoorEspWidth = (float) v,
                1, 10, 0.5, null));
        rows.add(Row.color("Door Outline",        () -> DataStore.settings.mapDoorEspColor,             v -> DataStore.settings.mapDoorEspColor = v,             0xFFFF0000, null));
        rows.add(Row.color("Door Fill",           () -> DataStore.settings.mapDoorEspColorFilled,       v -> DataStore.settings.mapDoorEspColorFilled = v,       0x33FF0000, null));
        rows.add(Row.color("Openable Outline",    () -> DataStore.settings.mapDoorOpenableColor,        v -> DataStore.settings.mapDoorOpenableColor = v,        0xFF00FF00, null));
        rows.add(Row.color("Openable Fill",       () -> DataStore.settings.mapDoorOpenableColorFilled,  v -> DataStore.settings.mapDoorOpenableColorFilled = v,  0x3300FF00, null));
        rows.add(Row.color("Fairy Door Outline",  () -> DataStore.settings.mapDoorFairyColor,           v -> DataStore.settings.mapDoorFairyColor = v,           0xFFF4138B, null));
        rows.add(Row.color("Fairy Door Fill",     () -> DataStore.settings.mapDoorFairyColorFilled,     v -> DataStore.settings.mapDoorFairyColorFilled = v,     0x33F4138B, null));
    }

    private List<Row> visibleRows() {
        List<Row> v = new ArrayList<>();
        for (Row r : rows) if (r.visible == null || r.visible.getAsBoolean()) v.add(r);
        return v;
    }

    @Override public boolean isPauseScreen()    { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override protected void init() { recomputeLayout(); }

    private void recomputeLayout() {
        int contentH = 0;
        for (Row r : visibleRows()) contentH += r.type == Row.Type.SECTION ? SEC_H : ROW_H;
        bodyH = Math.min(MAX_BODY_H, contentH);
        panelH = TITLE_H + PAD + bodyH + PAD + BTN_H + PAD;
        px = (width  - W) / 2;
        py = (height - panelH) / 2;
        bodyY = py + TITLE_H + PAD;
        int maxScroll = Math.max(0, contentH - bodyH);
        scroll = Math.max(0, Math.min(maxScroll, scroll));
    }

    private final OpenAnim openAnim = new OpenAnim();

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        recomputeLayout();
        g.fill(0, 0, width, height, 0x80000000);
        openAnim.push(g, px + W / 2f, py + panelH / 2f);
        GuiUtil.fillRounded(g, px - 1, py - 1, px + W + 1, py + panelH + 1, 11, C_BORDER);
        GuiUtil.fillRounded(g, px, py, px + W, py + panelH, 10, C_BG);

        GuiUtil.fillRoundedTop(g, px, py, px + W, py + TITLE_H, 10, C_TITLEBAR);
        int dy = py + TITLE_H / 2;
        drawCircle(g, px + 12, dy, 0xFFFF5F56);
        drawCircle(g, px + 26, dy, 0xFFFFBD2E);
        drawCircle(g, px + 40, dy, 0xFF27C93F);
        g.drawString(font, "// Box Doors", px + 54, py + (TITLE_H - 8) / 2, ACC, false);

        int bodyBottom = bodyY + bodyH;
        ddDrawnThisFrame = false;
        g.enableScissor(px + 1, bodyY, px + W - 1, bodyBottom);
        List<Row> v = visibleRows();
        int ry = bodyY - scroll;
        for (Row r : v) {
            int rh = r.type == Row.Type.SECTION ? SEC_H : ROW_H;
            if (ry + rh > bodyY && ry < bodyBottom) drawRow(g, r, ry, mx, my, bodyBottom);
            ry += rh;
        }
        g.disableScissor();

        if (openDropdown != null && ddDrawnThisFrame) drawDropdownPopup(g, openDropdown, mx, my);
        else openDropdown = null;

        int contentH = 0;
        for (Row r : v) contentH += r.type == Row.Type.SECTION ? SEC_H : ROW_H;
        int maxScroll = Math.max(0, contentH - bodyH);
        if (maxScroll > 0) {
            int trX = px + W - 3;
            int thH = Math.max(12, bodyH * bodyH / contentH);
            int thY = bodyY + (bodyH - thH) * scroll / maxScroll;
            g.fill(trX, bodyY, trX + 2, bodyBottom, 0xFF1A1A1A);
            g.fill(trX, thY, trX + 2, thY + thH, 0xFF333333);
        }

        int btnY = py + panelH - PAD - BTN_H;
        drawButton(g, px + PAD, btnY, W - 2 * PAD, BTN_H, "Done", mx, my);
        openAnim.pop(g);
        super.render(g, mx, my, delta);
    }

    private void drawRow(GuiGraphics g, Row r, int ry, int mx, int my, int bodyBottom) {
        if (r.type == Row.Type.SECTION) {
            int ty = ry + (SEC_H - 8) / 2;
            String lbl = "// " + r.label;
            g.drawString(font, lbl, px + 8, ty, SEC_COLOR, false);
            int lx = px + 8 + font.width(lbl) + 4;
            g.fill(lx, ty + 3, px + W - 8, ty + 4, 0xFF141414);
            return;
        }
        int textY = ry + (ROW_H - 8) / 2;
        boolean rowHov = mx >= px + 2 && mx < px + W - 4 && my >= Math.max(ry, bodyY) && my < Math.min(ry + ROW_H, bodyBottom);
        if (rowHov) g.fill(px + 2, ry, px + W - 4, ry + ROW_H, 0xFF111111);

        g.drawString(font, "*",     px + PAD,     textY, ACC,     false);
        g.drawString(font, r.label, px + LABEL_X, textY, ACC_KEY, false);

        switch (r.type) {
            case TOGGLE -> {
                boolean on = r.getBool.getAsBoolean();
                String s = on ? "ON" : "OFF";
                int sx = px + VAL_X + (VAL_W - font.width(s)) / 2;
                g.drawString(font, s, sx, textY, on ? C_VAL_ON : C_VAL_OFF, false);
            }
            case COLOR -> {
                int argb = r.getInt.getAsInt();
                int sw = 56, sh = 10;
                int sx = px + VAL_X + (VAL_W - sw) / 2;
                int sy = ry + (ROW_H - sh) / 2;
                drawCheckerboard(g, sx, sy, sw, sh);
                g.fill(sx, sy, sx + sw, sy + sh, argb);
                boolean hov = mx >= sx - 4 && mx < sx + sw + 4 && my >= ry && my < ry + ROW_H;
                g.renderOutline(sx - 1, sy - 1, sw + 2, sh + 2, hov ? ACC : C_BORDER);
            }
            case SLIDER -> {
                double frac = (r.getDouble.getAsDouble() - r.min) / (r.max - r.min);
                frac = Math.max(0, Math.min(1, frac));
                int tw = 120, th = 4;
                int tx = px + VAL_X + (VAL_W - tw) / 2 - 18;
                int ty = ry + (ROW_H - th) / 2;
                g.fill(tx, ty, tx + tw, ty + th, 0xFF2A2A2A);
                int hx = tx + (int) (tw * frac);
                g.fill(tx, ty, hx, ty + th, ACC);
                g.fill(hx - 2, ty - 3, hx + 3, ty + th + 3, ACC);
                String txt = fmt(r.getDouble.getAsDouble(), r.step);
                g.drawString(font, txt, tx + tw + 6, textY, C_VAL_ON, false);
            }
            case DROPDOWN -> {
                List<String> opts = r.options.get();
                int idx = Math.max(0, Math.min(opts.size() - 1, r.getInt.getAsInt()));
                String s = opts.isEmpty() ? "-" : opts.get(idx);
                int boxX = px + VAL_X + (VAL_W - DD_W) / 2;
                int boxY = ry + (ROW_H - DD_H) / 2;
                boolean open = openDropdown == r;
                boolean hov = mx >= boxX && mx < boxX + DD_W && my >= boxY && my < boxY + DD_H;
                g.fill(boxX, boxY, boxX + DD_W, boxY + DD_H, 0xFF111111);
                g.renderOutline(boxX, boxY, DD_W, DD_H, (hov || open) ? ACC : C_BORDER);
                g.drawString(font, s, boxX + 6, boxY + (DD_H - 8) / 2, (hov || open) ? ACC : C_VAL_ON, false);
                drawCaret(g, boxX + DD_W - 9, boxY + DD_H / 2 - 1, (hov || open) ? ACC : C_VAL_ON);
                if (open) { ddDrawnThisFrame = true; ddBoxX = boxX; ddBoxY = boxY; }
            }
            default -> {}
        }
    }

    private void drawDropdownPopup(GuiGraphics g, Row r, int mx, int my) {
        List<String> opts = r.options.get();
        int cur = Math.max(0, Math.min(opts.size() - 1, r.getInt.getAsInt()));
        int popX = ddBoxX, popY = ddBoxY + DD_H, popH = OPT_H * opts.size();
        g.fill(popX - 1, popY - 1, popX + DD_W + 1, popY + popH + 1, C_BORDER);
        g.fill(popX, popY, popX + DD_W, popY + popH, 0xFF0D0D0D);
        for (int i = 0; i < opts.size(); i++) {
            int oy = popY + i * OPT_H;
            boolean ohov = mx >= popX && mx < popX + DD_W && my >= oy && my < oy + OPT_H;
            if (ohov) g.fill(popX, oy, popX + DD_W, oy + OPT_H, 0xFF1A1A1A);
            int col = (i == cur) ? ACC : (ohov ? C_VAL_ON : 0xFF9A9A9A);
            g.drawString(font, opts.get(i), popX + 6, oy + (OPT_H - 8) / 2, col, false);
        }
    }

    private static String fmt(double v, double step) {
        if (step >= 1) return String.valueOf((int) Math.round(v));
        return String.format("%.2f", v);
    }

    private static void drawCaret(GuiGraphics g, int x, int y, int color) {
        g.fill(x, y, x + 5, y + 1, color);
        g.fill(x + 1, y + 1, x + 4, y + 2, color);
        g.fill(x + 2, y + 2, x + 3, y + 3, color);
    }

    private static void drawCheckerboard(GuiGraphics g, int x, int y, int w, int h) {
        int s = 2;
        for (int yy = 0; yy < h; yy += s)
            for (int xx = 0; xx < w; xx += s) {
                int c = ((xx / s + yy / s) & 1) == 0 ? 0xFF505050 : 0xFF303030;
                g.fill(x + xx, y + yy, Math.min(x + xx + s, x + w), Math.min(y + yy + s, y + h), c);
            }
    }

    private void drawButton(GuiGraphics g, int x, int y, int w, int h, String txt, int mx, int my) {
        boolean hov = mx >= x && mx < x + w && my >= y && my < y + h;
        g.fill(x, y, x + w, y + h, hov ? 0xFF1A1A1A : 0xFF111111);
        g.renderOutline(x, y, w, h, hov ? ACC : C_BORDER);
        g.drawString(font, txt, x + (w - font.width(txt)) / 2, y + (h - 8) / 2, hov ? ACC : C_VAL_ON, false);
    }

    private static void drawCircle(GuiGraphics g, int cx, int cy, int color) {
        g.fill(cx - 2, cy - 1, cx + 3, cy + 2, color);
        g.fill(cx - 1, cy - 2, cx + 2, cy + 3, color);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        int mx = (int) event.x(), my = (int) event.y();
        if (event.button() != 0 && event.button() != 1) return super.mouseClicked(event, isDoubleClick);

        if (openDropdown != null) {
            List<String> opts = openDropdown.options.get();
            int popX = ddBoxX, popY = ddBoxY + DD_H, popH = OPT_H * opts.size();
            if (mx >= popX && mx < popX + DD_W && my >= popY && my < popY + popH) {
                int idx = (my - popY) / OPT_H;
                if (idx >= 0 && idx < opts.size()) {
                    openDropdown.setInt.accept(idx);
                    DataStore.saveSettings();
                }
            }
            openDropdown = null;
            return true;
        }

        if (event.button() == 0) {
            int dyc = py + TITLE_H / 2;
            if (my >= dyc - 4 && my <= dyc + 4 && mx >= px + 8 && mx <= px + 17) { onClose(); return true; }
            int btnY = py + panelH - PAD - BTN_H;
            if (my >= btnY && my < btnY + BTN_H && mx >= px + PAD && mx < px + W - PAD) { onClose(); return true; }
            if (mx < px || mx >= px + W || my < py || my >= py + panelH) { onClose(); return true; }
        }

        int bodyBottom = bodyY + bodyH;
        if (my < bodyY || my >= bodyBottom) return super.mouseClicked(event, isDoubleClick);

        List<Row> v = visibleRows();
        int ry = bodyY - scroll;
        for (Row r : v) {
            int rh = r.type == Row.Type.SECTION ? SEC_H : ROW_H;
            if (r.type != Row.Type.SECTION && my >= ry && my < ry + rh && my >= bodyY && my < bodyBottom) {
                handleRowClick(r, mx, ry, event.button());
                return true;
            }
            ry += rh;
        }
        return super.mouseClicked(event, isDoubleClick);
    }

    private void handleRowClick(Row r, int mx, int ry, int button) {
        switch (r.type) {
            case TOGGLE -> {
                if (mx >= px + VAL_X && mx < px + VAL_X + VAL_W) {
                    r.setBool.accept(!r.getBool.getAsBoolean());
                    DataStore.saveSettings();
                }
            }
            case COLOR -> {
                int sw = 56;
                int sx = px + VAL_X + (VAL_W - sw) / 2;
                if (mx >= sx - 6 && mx < sx + sw + 6) {
                    Minecraft.getInstance().setScreen(new ColorPickerScreen(
                            this, r.label, r.getInt, r.setInt, r.defaultColor, false));
                }
            }
            case SLIDER -> {
                int tw = 120;
                int tx = px + VAL_X + (VAL_W - tw) / 2 - 18;
                if (mx >= tx - 4 && mx < tx + tw + 4) {
                    draggingSlider = r;
                    updateSlider(r, mx, tx, tw);
                    DataStore.saveSettings();
                }
            }
            case DROPDOWN -> {
                int boxX = px + VAL_X + (VAL_W - DD_W) / 2;
                if (mx >= boxX && mx < boxX + DD_W) openDropdown = r;
            }
            default -> {}
        }
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        if (draggingSlider != null && event.button() == 0) {
            int tw = 120;
            int tx = px + VAL_X + (VAL_W - tw) / 2 - 18;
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

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (mx >= px && mx < px + W && my >= bodyY && my < bodyY + bodyH) {
            openDropdown = null;
            scroll = (int) (scroll - sy * 16);
            recomputeLayout();
            return true;
        }
        return super.mouseScrolled(mx, my, sx, sy);
    }

    private void updateSlider(Row r, int mouseX, int tx, int tw) {
        double frac = Math.max(0, Math.min(1, (mouseX - tx) / (double) tw));
        double raw = r.min + frac * (r.max - r.min);
        double snapped = r.min + Math.round((raw - r.min) / r.step) * r.step;
        snapped = Math.max(r.min, Math.min(r.max, snapped));
        r.setDouble.accept(snapped);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_ESCAPE || event.key() == GLFW.GLFW_KEY_ENTER) {
            if (openDropdown != null) { openDropdown = null; return true; }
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
        enum Type { SECTION, TOGGLE, COLOR, SLIDER, DROPDOWN }
        final Type type;
        final String label;
        final BooleanSupplier visible;
        BooleanSupplier getBool;
        Consumer<Boolean> setBool;
        IntSupplier getInt;
        IntConsumer setInt;
        int defaultColor;
        DoubleSupplier getDouble;
        DoubleConsumer setDouble;
        double min, max, step;
        java.util.function.Supplier<List<String>> options;

        private Row(Type t, String label, BooleanSupplier visible) {
            this.type = t; this.label = label; this.visible = visible;
        }

        static Row section(String label) { return new Row(Type.SECTION, label, null); }

        static Row toggle(String label, BooleanSupplier g, Consumer<Boolean> s, BooleanSupplier visible) {
            Row r = new Row(Type.TOGGLE, label, visible); r.getBool = g; r.setBool = s; return r;
        }
        static Row color(String label, IntSupplier g, IntConsumer s, int def, BooleanSupplier visible) {
            Row r = new Row(Type.COLOR, label, visible); r.getInt = g; r.setInt = s; r.defaultColor = def; return r;
        }
        static Row slider(String label, DoubleSupplier g, DoubleConsumer s, double min, double max, double step, BooleanSupplier visible) {
            Row r = new Row(Type.SLIDER, label, visible); r.getDouble = g; r.setDouble = s; r.min = min; r.max = max; r.step = step; return r;
        }
        static Row dropdown(String label, IntSupplier g, IntConsumer s, java.util.function.Supplier<List<String>> opts, BooleanSupplier visible) {
            Row r = new Row(Type.DROPDOWN, label, visible); r.getInt = g; r.setInt = s; r.options = opts; return r;
        }
    }
}
