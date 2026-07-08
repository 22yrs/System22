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

public class SecretDisplayConfigScreen extends Screen {

    private static final int C_BG       = 0xFF0D0D0D;
    private static final int C_BORDER   = 0xFF1C1C1C;
    private static final int C_TITLEBAR = 0xFF141414;
    private static final int C_VAL_ON   = 0xFFD8D8D8;
    private static final int C_VAL_OFF  = 0xFF3A1818;
    private static final int C_INFO     = 0xFF888888;

    private static final int ACC = 0xFF8BE9FD;

    private static final int W       = 560;
    private static final int TITLE_H = 22;
    private static final int PAD     = 10;
    private static final int ROW_H   = 20;
    private static final int LABEL_X = 28;
    private static final int VAL_X   = 320;
    private static final int VAL_W   = 210;
    private static final int BTN_H   = 16;

    private final Screen parent;
    private int px, py, panelH;
    private EditBox textBox;

    private final OpenAnim openAnim = new OpenAnim();

    private static final class ColorRow {
        final String label, pickerLabel;
        final IntSupplier get;
        final IntConsumer set;
        final int def;
        ColorRow(String label, String pickerLabel, IntSupplier get, IntConsumer set, int def) {
            this.label = label; this.pickerLabel = pickerLabel; this.get = get; this.set = set; this.def = def;
        }
    }

    private final ColorRow[] colorRows = {
        new ColorRow("Color: Under 50%", "Secrets Color (Under 50%)",
            () -> DataStore.settings.secretColorLow,  v -> DataStore.settings.secretColorLow = v,  0xFFAAAAAA),
        new ColorRow("Color: 50% - 99%", "Secrets Color (50-99%)",
            () -> DataStore.settings.secretColorMid,  v -> DataStore.settings.secretColorMid = v,  0xFFFFFF55),
        new ColorRow("Color: Complete",  "Secrets Color (Complete)",
            () -> DataStore.settings.secretColorFull, v -> DataStore.settings.secretColorFull = v, 0xFF55FF55),
    };

    public SecretDisplayConfigScreen(Screen parent) {
        super(Component.literal("Secret Display"));
        this.parent = parent;
    }

    @Override public boolean isPauseScreen()    { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override
    protected void init() {
        recomputeLayout();
        textBox = new EditBox(font, 0, 0, 10, 10, Component.empty());
        textBox.setBordered(false);
        textBox.setMaxLength(128);
        textBox.setValue(DataStore.settings.secretDisplayText == null ? "" : DataStore.settings.secretDisplayText);
        textBox.moveCursorToStart(false);
        textBox.setResponder(s -> DataStore.settings.secretDisplayText = s);
        addWidget(textBox);
    }

    /** rows: info + text + (3 colors) + hide. */
    private int rowCount() { return 2 + colorRows.length + 1; }

    private void recomputeLayout() {
        panelH = TITLE_H + PAD + rowCount() * ROW_H + PAD + BTN_H + PAD + BTN_H + PAD;
        px = (width  - W) / 2;
        py = (height - panelH) / 2;
    }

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
        g.drawString(font, "// Secret Display", px + 54, py + (TITLE_H - 8) / 2, ACC, false);

        int ry = py + TITLE_H + PAD;

        g.drawString(font, "Tokens: <found> <total> <color>   •   & for colours   •   blank text = default",
            px + PAD, ry + (ROW_H - 8) / 2, C_INFO, false);
        ry += ROW_H;

        drawTextRow(g, ry, mx, my, delta);
        ry += ROW_H;

        for (ColorRow row : colorRows) {
            drawColorRow(g, ry, mx, my, row.label, row.get.getAsInt());
            ry += ROW_H;
        }

        drawToggleRow(g, ry, mx, my, "Hide on Action Bar", DataStore.settings.abHideSecrets);
        ry += ROW_H;

        int doneY = py + panelH - PAD - BTN_H;
        int hudY  = doneY - PAD - BTN_H;
        drawButton(g, px + PAD, hudY,  W - 2 * PAD, BTN_H, "HUD Editor", mx, my);
        drawButton(g, px + PAD, doneY, W - 2 * PAD, BTN_H, "Done",       mx, my);

        openAnim.pop(g);
        super.render(g, mx, my, delta);
    }

    private void drawToggleRow(GuiGraphics g, int ry, int mx, int my, String label, boolean on) {
        int textY = ry + (ROW_H - 8) / 2;
        if (rowHover(mx, my, ry)) g.fill(px + 2, ry, px + W - 2, ry + ROW_H, 0xFF111111);
        g.drawString(font, "*",   px + PAD,     textY, ACC,     false);
        g.drawString(font, label, px + LABEL_X, textY, ACC, false);
        String s = on ? "ON" : "OFF";
        int sx = px + VAL_X + (VAL_W - font.width(s)) / 2;
        boolean hov = colHover(mx, my, ry);
        g.drawString(font, s, sx, textY, on ? C_VAL_ON : C_VAL_OFF, false);
        if (hov) g.fill(px + VAL_X, ry + ROW_H - 2, px + VAL_X + VAL_W, ry + ROW_H - 1, ACC);
    }

    private void drawTextRow(GuiGraphics g, int ry, int mx, int my, float delta) {
        int textY = ry + (ROW_H - 8) / 2;
        if (rowHover(mx, my, ry)) g.fill(px + 2, ry, px + W - 2, ry + ROW_H, 0xFF111111);
        g.drawString(font, "*",            px + PAD,     textY, ACC,     false);
        g.drawString(font, "Display Text", px + LABEL_X, textY, ACC, false);
        int bx = px + VAL_X, bw = VAL_W, bh = ROW_H - 4, by = ry + 2;
        boolean focused = textBox != null && textBox.isFocused();
        g.fill(bx, by, bx + bw, by + bh, 0xFF111111);
        g.renderOutline(bx, by, bw, bh, focused ? ACC : C_BORDER);
        if (textBox != null) {
            textBox.setX(bx + 4);
            textBox.setY(by + (bh - 8) / 2);
            textBox.setWidth(bw - 8);
            textBox.render(g, mx, my, delta);
        }
    }

    private void drawColorRow(GuiGraphics g, int ry, int mx, int my, String label, int argb) {
        int textY = ry + (ROW_H - 8) / 2;
        if (rowHover(mx, my, ry)) g.fill(px + 2, ry, px + W - 2, ry + ROW_H, 0xFF111111);
        g.drawString(font, "*",   px + PAD,     textY, ACC,     false);
        g.drawString(font, label, px + LABEL_X, textY, ACC, false);
        int swW = 56, swH = 10;
        int swX1 = px + VAL_X + (VAL_W - swW) / 2;
        int sy   = ry + (ROW_H - swH) / 2;
        boolean hov = colHover(mx, my, ry);
        g.fill(swX1, sy, swX1 + swW, sy + swH, argb);
        g.renderOutline(swX1 - 1, sy - 1, swW + 2, swH + 2, hov ? ACC : C_BORDER);
    }

    private boolean rowHover(int mx, int my, int ry) {
        return mx >= px + 2 && mx < px + W - 2 && my >= ry && my < ry + ROW_H;
    }

    private boolean colHover(int mx, int my, int ry) {
        return mx >= px + VAL_X && mx < px + VAL_X + VAL_W && my >= ry && my < ry + ROW_H;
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
        if (event.button() != 0) return super.mouseClicked(event, isDoubleClick);

        int dy = py + TITLE_H / 2;
        if (my >= dy - 4 && my <= dy + 4 && mx >= px + 8 && mx <= px + 17) { onClose(); return true; }
        if (mx < px || mx >= px + W || my < py || my >= py + panelH) { onClose(); return true; }

        int doneY = py + panelH - PAD - BTN_H;
        int hudY  = doneY - PAD - BTN_H;
        if (mx >= px + PAD && mx < px + W - PAD) {
            if (my >= hudY && my < hudY + BTN_H) {
                blurBox();
                Minecraft.getInstance().setScreen(new HudEditScreen(this));
                return true;
            }
            if (my >= doneY && my < doneY + BTN_H) { onClose(); return true; }
        }

        int ry = py + TITLE_H + PAD + ROW_H;

        if (colHover(mx, my, ry)) {
            if (textBox != null) {
                textBox.setFocused(true);
                setFocused(textBox);
                textBox.moveCursorToEnd(false);
                textBox.setHighlightPos(0);
            }
            return true;
        }
        ry += ROW_H;

        for (ColorRow row : colorRows) {
            if (colHover(mx, my, ry)) {
                blurBox();
                Minecraft.getInstance().setScreen(new ColorPickerScreen(
                    this, row.pickerLabel, row.get, row.set, row.def, true));
                return true;
            }
            ry += ROW_H;
        }

        if (colHover(mx, my, ry)) {
            DataStore.settings.abHideSecrets = !DataStore.settings.abHideSecrets;
            DataStore.saveSettings();
            blurBox();
            return true;
        }

        blurBox();
        return true;
    }

    private void blurBox() {
        if (textBox != null && textBox.isFocused()) textBox.setFocused(false);
        if (getFocused() instanceof EditBox) setFocused(null);
        DataStore.saveSettings();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (textBox != null && textBox.isFocused()) {
            if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_ESCAPE) {
                blurBox();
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
        blurBox();
        DataStore.saveSettings();
        Minecraft.getInstance().setScreen(parent);
    }
}
