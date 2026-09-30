package com.system22.gui.dungeon;

import com.system22.data.DataStore;
import com.system22.gui.ColorPickerScreen;
import com.system22.util.GuiUtil;
import com.system22.util.OpenAnim;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

public class PuzzleSolverConfigScreen extends Screen {

    private static final int C_BG       = 0xFF0D0D0D;
    private static final int C_BORDER   = 0xFF1C1C1C;
    private static final int C_TITLEBAR = 0xFF141414;
    private static final int C_VAL_ON   = 0xFFD8D8D8;
    private static final int C_VAL_OFF  = 0xFF3A1818;

    private static final int ACC      = 0xFFFFA940;
    private static final int ACC_KEY  = 0xFF8BE9FD;
    private static final int ACC_SEC  = 0xFFBD93F9;

    private static final int W       = 440;
    private static final int TITLE_H = 22;
    private static final int PAD     = 10;
    private static final int ROW_H   = 16;
    private static final int SEC_H   = 14;
    private static final int LABEL_X = 28;
    private static final int VAL_X   = 250;
    private static final int VAL_W   = 180;
    private static final int BTN_H   = 16;

    private static final int MAX_BODY_H = 320;

    private static final float[] BOX_SIZES = { 0.1f, 0.3f, 0.5f, 0.7f, 0.9f };
    private static final String[] COUNT_LABELS = { "1", "2", "3" };
    private static final float[] LINE_WIDTHS = { 1f, 3f, 5f, 7f, 9f };
    private static final String[] LEVEL_LABELS = { "1", "2", "3", "4", "5" };

    private final Screen parent;
    private int px, py, panelH, bodyY, bodyH, contentH;
    private int scroll = 0;

    private final OpenAnim openAnim = new OpenAnim();

    private enum Kind { SECTION, TOGGLE, TEXT, CYCLE, COLOR }

    private static final class Row {
        Kind kind;
        String label;
        BooleanSupplier bget; Consumer<Boolean> bset;
        IntSupplier iget; IntConsumer iset; String[] options;
        int colorDefault; boolean lockAlpha;
        Supplier<String> sget; Consumer<String> sset; EditBox box;
        BooleanSupplier visible;
    }

    private final List<Row> rows = new ArrayList<>();
    private BooleanSupplier curVisible;

    public PuzzleSolverConfigScreen(Screen parent) {
        super(Component.literal("Puzzle Solver"));
        this.parent = parent;
        buildRows();
    }

    private void buildRows() {
        var s = DataStore.settings;

        section("blaze");
        toggle("Enabled", () -> s.blazeEnabled, v -> s.blazeEnabled = v);
        curVisible = () -> s.blazeEnabled;
        toggle("Send Complete to Party Chat", () -> s.blazeSendComplete, v -> s.blazeSendComplete = v);
        text("Complete Message", () -> s.blazeCompleteMessage, v -> s.blazeCompleteMessage = v);
        toggle("Don't Render Blazes", () -> s.blazeNoRender, v -> s.blazeNoRender = v);
        cycle("Big Box Count", () -> s.blazeFirstWidthCount - 1, v -> s.blazeFirstWidthCount = v + 1, COUNT_LABELS);

        section("blaze box size");
        cycle("Big Box Size",   () -> nearestIndex(BOX_SIZES, s.blazeFirstWidth), v -> s.blazeFirstWidth = BOX_SIZES[v], LEVEL_LABELS);
        cycle("Other Box Size", () -> nearestIndex(BOX_SIZES, s.blazeOtherWidth), v -> s.blazeOtherWidth = BOX_SIZES[v], LEVEL_LABELS);

        section("blaze connecting lines");
        toggle("Show Connecting Lines", () -> s.blazeShowLines, v -> s.blazeShowLines = v);
        cycle("Line Thickness", () -> nearestIndex(LINE_WIDTHS, s.blazeLineWidth), v -> s.blazeLineWidth = LINE_WIDTHS[v], LEVEL_LABELS);

        section("blaze colors");
        color("First",  () -> s.blazeFirstColor,  v -> s.blazeFirstColor = v,  0xFF00FF00, true);
        color("Second", () -> s.blazeSecondColor, v -> s.blazeSecondColor = v, 0xFFFFA500, true);
        color("Third",  () -> s.blazeThirdColor,  v -> s.blazeThirdColor = v,  0xFFFF0000, true);
        color("Other",  () -> s.blazeOtherColor,  v -> s.blazeOtherColor = v,  0xFF000000, true);

        curVisible = null;
        section("tic tac toe");
        toggle("Enabled", () -> s.ticTacToeEnabled, v -> s.ticTacToeEnabled = v);
        curVisible = () -> s.ticTacToeEnabled;
        toggle("Send Complete to Party Chat", () -> s.ticTacToeSendComplete, v -> s.ticTacToeSendComplete = v);
        text("Complete Message", () -> s.ticTacToeCompleteMessage, v -> s.ticTacToeCompleteMessage = v);

        section("tic tac toe colors");
        color("Correct",            () -> s.ticTacToeCorrectColor,   v -> s.ticTacToeCorrectColor = v,   0xFF00FF00, false);
        color("Correct Background", () -> s.ticTacToeCorrectBgColor, v -> s.ticTacToeCorrectBgColor = v, 0x7F00FF00, false);
        color("Gamble",             () -> s.ticTacToeGambleColor,    v -> s.ticTacToeGambleColor = v,    0xFFFFC800, false);
        color("Gamble Background",  () -> s.ticTacToeGambleBgColor,  v -> s.ticTacToeGambleBgColor = v,  0x7FFFC800, false);
    }

    private static int nearestIndex(float[] options, float v) {
        int best = 0;
        float bestDiff = Float.MAX_VALUE;
        for (int i = 0; i < options.length; i++) {
            float diff = Math.abs(options[i] - v);
            if (diff < bestDiff) { bestDiff = diff; best = i; }
        }
        return best;
    }

    private Row add(Kind kind, String label) {
        Row r = new Row(); r.kind = kind; r.label = label; r.visible = curVisible; rows.add(r); return r;
    }
    private void section(String label) {
        add(Kind.SECTION, label);
    }
    private void toggle(String label, BooleanSupplier get, Consumer<Boolean> set) {
        Row r = add(Kind.TOGGLE, label); r.bget = get; r.bset = set;
    }
    private void text(String label, Supplier<String> get, Consumer<String> set) {
        Row r = add(Kind.TEXT, label); r.sget = get; r.sset = set;
    }
    private void cycle(String label, IntSupplier get, IntConsumer set, String[] options) {
        Row r = add(Kind.CYCLE, label); r.iget = get; r.iset = set; r.options = options;
    }
    private void color(String label, IntSupplier get, IntConsumer set, int def, boolean lockAlpha) {
        Row r = add(Kind.COLOR, label); r.iget = get; r.iset = set; r.colorDefault = def; r.lockAlpha = lockAlpha;
    }

    private static boolean shown(Row r) {
        return r.visible == null || r.visible.getAsBoolean();
    }

    @Override public boolean isPauseScreen()    { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override
    protected void init() {
        for (Row r : rows) {
            if (r.kind != Kind.TEXT) continue;
            EditBox box = new EditBox(font, 0, 0, 10, 10, Component.empty());
            box.setBordered(false);
            box.setMaxLength(120);
            String v = r.sget.get();
            box.setValue(v == null ? "" : v);
            box.moveCursorToStart(false);
            box.setResponder(r.sset);
            addWidget(box);
            r.box = box;
        }
        recomputeLayout();
    }

    private EditBox focusedBox() {
        for (Row r : rows) if (r.box != null && r.box.isFocused()) return r.box;
        return null;
    }

    private void focus(EditBox box) {
        blur();
        box.setFocused(true);
        setFocused(box);
        box.moveCursorToEnd(false);
    }

    private void blur() {
        for (Row r : rows) if (r.box != null) r.box.setFocused(false);
        setFocused(null);
    }

    private void recomputeLayout() {
        contentH = 0;
        for (Row r : rows) if (shown(r)) contentH += r.kind == Kind.SECTION ? SEC_H : ROW_H;
        int chrome = TITLE_H + PAD + PAD + BTN_H + PAD;
        bodyH = Math.max(ROW_H, Math.min(Math.min(contentH, MAX_BODY_H), height - chrome - 20));
        panelH = chrome + bodyH;
        px = (width  - W) / 2;
        py = (height - panelH) / 2;
        bodyY = py + TITLE_H + PAD;
        scroll = Math.max(0, Math.min(contentH - bodyH, scroll));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        recomputeLayout();
        g.fill(0, 0, width, height, 0x80000000);
        openAnim.push(g, px + W / 2f, py + panelH / 2f);
        GuiUtil.drawPanelChrome(g, px, py, W, panelH, TITLE_H, C_BORDER, C_BG, C_TITLEBAR);
        g.text(font, "// Puzzle Solver", px + 54, py + (TITLE_H - 8) / 2, ACC, false);

        int bodyBottom = bodyY + bodyH;
        boolean inBody = my >= bodyY && my < bodyBottom;
        g.enableScissor(px + 1, bodyY, px + W - 1, bodyBottom);
        int ry = bodyY - scroll;
        for (Row r : rows) {
            if (!shown(r)) continue;
            int rh = r.kind == Kind.SECTION ? SEC_H : ROW_H;
            if (ry + rh > bodyY && ry < bodyBottom) {
                if (r.kind == Kind.SECTION) {
                    int sy = ry + (SEC_H - 8) / 2;
                    g.text(font, "# ",            px + PAD,      sy, 0xFF2E2E2E, false);
                    g.text(font, "// " + r.label, px + PAD + 10, sy, ACC_SEC,    false);
                } else {
                    drawRow(g, r, ry, mx, inBody ? my : -1, delta);
                }
            }
            ry += rh;
        }
        g.disableScissor();

        int maxScroll = contentH - bodyH;
        if (maxScroll > 0) {
            int trX = px + W - 3;
            int thH = Math.max(12, bodyH * bodyH / contentH);
            int thY = bodyY + (bodyH - thH) * scroll / maxScroll;
            g.fill(trX, bodyY, trX + 2, bodyBottom, 0xFF1A1A1A);
            g.fill(trX, thY, trX + 2, thY + thH, 0xFF333333);
        }

        int doneY = py + panelH - PAD - BTN_H;
        GuiUtil.drawButton(g, font, px + PAD, doneY, W - 2 * PAD, BTN_H, "Done", mx, my, ACC, C_BORDER, C_VAL_ON);

        openAnim.pop(g);
        super.extractRenderState(g, mx, my, delta);
    }

    private void drawRow(GuiGraphicsExtractor g, Row r, int ry, int mx, int my, float delta) {
        int textY = ry + (ROW_H - 8) / 2;
        boolean rowHov = mx >= px + 2 && mx < px + W - 2 && my >= ry && my < ry + ROW_H;
        if (rowHov) g.fill(px + 2, ry, px + W - 2, ry + ROW_H, 0xFF111111);
        g.text(font, "*",     px + PAD,     textY, ACC,     false);
        g.text(font, r.label, px + LABEL_X, textY, ACC_KEY, false);

        boolean valHov = mx >= px + VAL_X && mx < px + VAL_X + VAL_W && my >= ry && my < ry + ROW_H;
        switch (r.kind) {
            case TOGGLE -> {
                boolean on = r.bget.getAsBoolean();
                String t = on ? "ON" : "OFF";
                int sx = px + VAL_X + (VAL_W - font.width(t)) / 2;
                g.text(font, t, sx, textY, on ? C_VAL_ON : C_VAL_OFF, false);
                if (valHov) g.fill(px + VAL_X, ry + ROW_H - 2, px + VAL_X + VAL_W, ry + ROW_H - 1, ACC);
            }
            case TEXT -> {
                int bx = px + VAL_X, bw = VAL_W, bh = ROW_H - 4, by = ry + 2;
                boolean focused = r.box != null && r.box.isFocused();
                g.fill(bx, by, bx + bw, by + bh, 0xFF111111);
                g.outline(bx, by, bw, bh, focused ? ACC : C_BORDER);
                if (r.box != null) {
                    r.box.setX(bx + 4);
                    r.box.setY(by + (bh - 8) / 2);
                    r.box.setWidth(bw - 8);
                    r.box.extractRenderState(g, mx, my, delta);
                }
            }
            case CYCLE -> {
                String t = r.options[Math.floorMod(r.iget.getAsInt(), r.options.length)];
                int sx = px + VAL_X + (VAL_W - font.width(t)) / 2;
                g.text(font, t, sx, textY, C_VAL_ON, false);
                if (valHov) g.fill(px + VAL_X, ry + ROW_H - 2, px + VAL_X + VAL_W, ry + ROW_H - 1, ACC);
            }
            case COLOR -> {
                int argb = r.iget.getAsInt();
                int swW = 56, swH = 10;
                int swX = px + VAL_X + (VAL_W - swW) / 2;
                int sy  = ry + (ROW_H - swH) / 2;
                GuiUtil.drawCheckerboard(g, swX, sy, swW, swH);
                g.fill(swX, sy, swX + swW, sy + swH, argb);
                g.outline(swX - 1, sy - 1, swW + 2, swH + 2, valHov ? ACC : C_BORDER);
            }
            default -> { }
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        int mx = (int) event.x(), my = (int) event.y();
        if (event.button() != 0) return super.mouseClicked(event, isDoubleClick);

        int dy = py + TITLE_H / 2;
        if (my >= dy - 4 && my <= dy + 4 && mx >= px + 8 && mx <= px + 17) { onClose(); return true; }
        if (mx < px || mx >= px + W || my < py || my >= py + panelH) { onClose(); return true; }

        int doneY = py + panelH - PAD - BTN_H;
        if (mx >= px + PAD && mx < px + W - PAD && my >= doneY && my < doneY + BTN_H) { onClose(); return true; }

        if (my >= bodyY && my < bodyY + bodyH) {
            int ry = bodyY - scroll;
            for (Row r : rows) {
                if (!shown(r)) continue;
                if (r.kind == Kind.SECTION) { ry += SEC_H; continue; }
                boolean valHit = my >= ry && my < ry + ROW_H && mx >= px + VAL_X && mx < px + VAL_X + VAL_W;
                if (valHit) {
                    switch (r.kind) {
                        case TEXT   -> focus(r.box);
                        case TOGGLE -> { blur(); r.bset.accept(!r.bget.getAsBoolean()); DataStore.saveSettings(); }
                        case CYCLE  -> { blur(); r.iset.accept(Math.floorMod(r.iget.getAsInt() + 1, r.options.length)); DataStore.saveSettings(); }
                        case COLOR  -> {
                            blur();
                            Minecraft.getInstance().setScreen(new ColorPickerScreen(
                                this, r.label, r.iget, r.iset, r.colorDefault, r.lockAlpha));
                        }
                        default -> { }
                    }
                    return true;
                }
                ry += ROW_H;
            }
        }
        blur();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (mx >= px && mx < px + W && my >= bodyY && my < bodyY + bodyH) {
            scroll = scroll - GuiUtil.scrollSteps(sy) * 16;
            recomputeLayout();
            return true;
        }
        return super.mouseScrolled(mx, my, sx, sy);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (focusedBox() != null) {
            if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_ESCAPE) {
                DataStore.saveSettings();
                blur();
                return true;
            }
            return super.keyPressed(event);
        }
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
}
