package com.system22.gui.dungeon;

import com.system22.data.DataStore;
import com.system22.gui.HudEditScreen;
import com.system22.util.GuiUtil;
import com.system22.util.OpenAnim;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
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

public class TerminalSplitsConfigScreen extends Screen {

    private static final int C_BG       = 0xFF0D0D0D;
    private static final int C_BORDER   = 0xFF1C1C1C;
    private static final int C_TITLEBAR = 0xFF141414;
    private static final int C_VAL_ON   = 0xFFD8D8D8;
    private static final int C_VAL_OFF  = 0xFF3A1818;

    private static final int ACC      = 0xFFFFB86C;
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

    private final Screen parent;
    private int px, py, panelH;

    private final OpenAnim openAnim = new OpenAnim();

    private enum Kind { SECTION, TOGGLE, CYCLE }

    private static final class Row {
        Kind kind;
        String label;
        BooleanSupplier bget; Consumer<Boolean> bset;
        IntSupplier iget; IntConsumer iset; String[] options;
    }

    private final List<Row> rows = new ArrayList<>();

    public TerminalSplitsConfigScreen(Screen parent) {
        super(Component.literal("Terminal Splits"));
        this.parent = parent;
        buildRows();
    }

    private void buildRows() {
        var s = DataStore.settings;
        section("display");
        toggle("Enabled",           () -> s.terminalSplits,        v -> s.terminalSplits = v);
        toggle("Show Est Run Time", () -> s.terminalSplitsShowEst, v -> s.terminalSplitsShowEst = v);

        section("behavior");
        cycle("Display Window", () -> s.terminalSplitsMode, v -> s.terminalSplitsMode = v,
                new String[]{"Boss Entry → End of Run", "Boss Entry → End of Terms",
                             "Terminal Phase", "Terminal Phase → End of Run"});
    }

    private void section(String label) {
        Row r = new Row(); r.kind = Kind.SECTION; r.label = label; rows.add(r);
    }
    private void toggle(String label, BooleanSupplier get, Consumer<Boolean> set) {
        Row r = new Row(); r.kind = Kind.TOGGLE; r.label = label; r.bget = get; r.bset = set; rows.add(r);
    }
    private void cycle(String label, IntSupplier get, IntConsumer set, String[] options) {
        Row r = new Row(); r.kind = Kind.CYCLE; r.label = label; r.iget = get; r.iset = set; r.options = options; rows.add(r);
    }

    @Override public boolean isPauseScreen()    { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    private void recomputeLayout() {
        int h = TITLE_H + PAD;
        for (Row r : rows) h += r.kind == Kind.SECTION ? SEC_H : ROW_H;
        h += PAD + BTN_H + PAD + BTN_H + PAD;
        panelH = h;
        px = (width  - W) / 2;
        py = (height - panelH) / 2;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        recomputeLayout();
        g.fill(0, 0, width, height, 0x80000000);
        openAnim.push(g, px + W / 2f, py + panelH / 2f);
        GuiUtil.drawPanelChrome(g, px, py, W, panelH, TITLE_H, C_BORDER, C_BG, C_TITLEBAR);
        g.text(font, "// Terminal Splits", px + 54, py + (TITLE_H - 8) / 2, ACC, false);

        int ry = py + TITLE_H + PAD;
        for (Row r : rows) {
            if (r.kind == Kind.SECTION) {
                int sy = ry + (SEC_H - 8) / 2;
                g.text(font, "# ",          px + PAD,      sy, 0xFF2E2E2E, false);
                g.text(font, "// " + r.label, px + PAD + 10, sy, ACC_SEC,    false);
                ry += SEC_H;
            } else {
                drawRow(g, r, ry, mx, my);
                ry += ROW_H;
            }
        }

        int doneY = py + panelH - PAD - BTN_H;
        int hudY  = doneY - PAD - BTN_H;
        GuiUtil.drawButton(g, font, px + PAD, hudY,  W - 2 * PAD, BTN_H, "HUD Editor", mx, my, ACC, C_BORDER, C_VAL_ON);
        GuiUtil.drawButton(g, font, px + PAD, doneY, W - 2 * PAD, BTN_H, "Done",       mx, my, ACC, C_BORDER, C_VAL_ON);

        openAnim.pop(g);
        super.extractRenderState(g, mx, my, delta);
    }

    private void drawRow(GuiGraphicsExtractor g, Row r, int ry, int mx, int my) {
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
            case CYCLE -> {
                String t = r.options[Math.floorMod(r.iget.getAsInt(), r.options.length)];
                int sx = px + VAL_X + (VAL_W - font.width(t)) / 2;
                g.text(font, t, sx, textY, C_VAL_ON, false);
                if (valHov) g.fill(px + VAL_X, ry + ROW_H - 2, px + VAL_X + VAL_W, ry + ROW_H - 1, ACC);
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
        int hudY  = doneY - PAD - BTN_H;
        if (mx >= px + PAD && mx < px + W - PAD) {
            if (my >= hudY && my < hudY + BTN_H) {
                Minecraft.getInstance().setScreen(new HudEditScreen(this));
                return true;
            }
            if (my >= doneY && my < doneY + BTN_H) { onClose(); return true; }
        }

        int ry = py + TITLE_H + PAD;
        for (Row r : rows) {
            if (r.kind == Kind.SECTION) { ry += SEC_H; continue; }
            boolean valHit = my >= ry && my < ry + ROW_H && mx >= px + VAL_X && mx < px + VAL_X + VAL_W;
            if (valHit) {
                switch (r.kind) {
                    case TOGGLE -> { r.bset.accept(!r.bget.getAsBoolean()); DataStore.saveSettings(); }
                    case CYCLE  -> { r.iset.accept(Math.floorMod(r.iget.getAsInt() + 1, r.options.length)); DataStore.saveSettings(); }
                    default -> { }
                }
                return true;
            }
            ry += ROW_H;
        }
        return true;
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
}
