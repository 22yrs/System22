package com.system22.gui;

import com.system22.data.DataStore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public class CosmeticNameScreen extends Screen {

    private static final int C_BG       = 0xFF0D0D0D;
    private static final int C_BORDER   = 0xFF1C1C1C;
    private static final int C_TITLEBAR = 0xFF141414;
    private static final int C_VAL_ON   = 0xFFD8D8D8;
    private static final int ACC        = 0xFFBD93F9; // purple (misc tab)
    private static final int ACC_KEY    = 0xFF4AF068;
    private static final int C_HINT     = 0xFF8A8A8A;

    private static final int W       = 560;
    private static final int TITLE_H = 22;
    private static final int PAD     = 10;
    private static final int FIELD_H = 18;
    private static final int LABEL_W = 64;
    private static final int BTN_H   = 16;
    private static final int LEGEND_ROW_H = 11;

    // Vanilla §-code → ARGB (matches ChatFormatting). Used to render each legend entry
    // in the color it produces, so users can pick by eye.
    private static final Object[][] COLOR_CODES = {
        {'0', "Black",        0xFF000000}, {'1', "Dark Blue",    0xFF0000AA},
        {'2', "Dark Green",   0xFF00AA00}, {'3', "Dark Aqua",    0xFF00AAAA},
        {'4', "Dark Red",     0xFFAA0000}, {'5', "Dark Purple",  0xFFAA00AA},
        {'6', "Gold",         0xFFFFAA00}, {'7', "Gray",         0xFFAAAAAA},
        {'8', "Dark Gray",    0xFF555555}, {'9', "Blue",         0xFF5555FF},
        {'a', "Green",        0xFF55FF55}, {'b', "Aqua",         0xFF55FFFF},
        {'c', "Red",          0xFFFF5555}, {'d', "Light Purple", 0xFFFF55FF},
        {'e', "Yellow",       0xFFFFFF55}, {'f', "White",        0xFFFFFFFF},
    };

    // Format codes — rendered with the actual style applied to their label.
    private static final Object[][] FORMAT_CODES = {
        {'l', "Bold",          "§lBold"},
        {'m', "Strikethrough", "§mStrikethrough"},
        {'n', "Underline",     "§nUnderline"},
        {'o', "Italic",        "§oItalic"},
        {'k', "Obfuscated",    "§kObfuscated"},
        {'r', "Reset",         "Reset"},
    };

    private final Screen parent;
    private int px, py, panelH;
    private EditBox box;

    public CosmeticNameScreen(Screen parent) {
        super(Component.literal("Cosmetic Name"));
        this.parent = parent;
    }

    @Override public boolean isPauseScreen()    { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override
    protected void init() {
        // 8 legend rows (colors arranged in 2 columns) + 6 format rows
        int colorRows  = (COLOR_CODES.length + 1) / 2;
        int formatRows = (FORMAT_CODES.length + 1) / 2;
        int legendH    = (colorRows + formatRows + 1) * LEGEND_ROW_H + PAD; // +1 for header

        panelH = TITLE_H + PAD + FIELD_H + PAD + legendH + PAD + BTN_H + PAD + BTN_H + PAD;
        px = (width  - W) / 2;
        py = (height - panelH) / 2;

        int fieldX = px + PAD + LABEL_W;
        int fieldW = W - PAD - 8 - (fieldX - px);
        int fy     = py + TITLE_H + PAD;

        box = new EditBox(font, fieldX, fy, fieldW, FIELD_H, Component.empty());
        box.setMaxLength(64);
        box.setBordered(true);
        box.setHint(Component.literal("e.g. &l&c22yrs"));
        box.setValue(DataStore.settings.cosmeticNameText == null ? "" : DataStore.settings.cosmeticNameText);
        box.setResponder(s -> DataStore.settings.cosmeticNameText = s);
        addRenderableWidget(box);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        g.fill(0, 0, width, height, 0x80000000);

        g.fill(px - 1, py - 1, px + W + 1, py + panelH + 1, C_BORDER);
        g.fill(px, py, px + W, py + panelH, C_BG);

        g.fill(px, py, px + W, py + TITLE_H, C_TITLEBAR);
        int dy = py + TITLE_H / 2;
        drawCircle(g, px + 12, dy, 0xFFFF5F56);
        drawCircle(g, px + 26, dy, 0xFFFFBD2E);
        drawCircle(g, px + 40, dy, 0xFF27C93F);
        g.drawString(font, "// cosmetic name", px + 54, py + (TITLE_H - 8) / 2, ACC, false);

        int fy = py + TITLE_H + PAD;
        g.drawString(font, "*",    px + PAD,      fy + (FIELD_H - 8) / 2, ACC,     false);
        g.drawString(font, "Name", px + PAD + 10, fy + (FIELD_H - 8) / 2, ACC_KEY, false);

        // ── Color code legend ────────────────────────────────────────────────
        int legendY = fy + FIELD_H + PAD;
        g.drawString(font, "& codes:", px + PAD, legendY, C_HINT, false);
        legendY += LEGEND_ROW_H;

        int col1X = px + PAD;
        int col2X = px + W / 2;
        int rows  = (COLOR_CODES.length + 1) / 2;
        for (int i = 0; i < rows; i++) {
            drawColorEntry(g, col1X, legendY + i * LEGEND_ROW_H, COLOR_CODES[i * 2]);
            int rIdx = i * 2 + 1;
            if (rIdx < COLOR_CODES.length) {
                drawColorEntry(g, col2X, legendY + i * LEGEND_ROW_H, COLOR_CODES[rIdx]);
            }
        }
        int formatStartY = legendY + rows * LEGEND_ROW_H;
        int fRows = (FORMAT_CODES.length + 1) / 2;
        for (int i = 0; i < fRows; i++) {
            drawFormatEntry(g, col1X, formatStartY + i * LEGEND_ROW_H, FORMAT_CODES[i * 2]);
            int rIdx = i * 2 + 1;
            if (rIdx < FORMAT_CODES.length) {
                drawFormatEntry(g, col2X, formatStartY + i * LEGEND_ROW_H, FORMAT_CODES[rIdx]);
            }
        }

        // ── Buttons ──────────────────────────────────────────────────────────
        int btnW   = W - 2 * PAD;
        int resetY = py + panelH - PAD - BTN_H * 2 - PAD;
        drawButton(g, px + PAD, resetY, btnW, BTN_H, "Reset", mx, my);
        int doneY = resetY + BTN_H + PAD;
        drawButton(g, px + PAD, doneY, btnW, BTN_H, "Done", mx, my);

        super.render(g, mx, my, delta);
    }

    private void drawColorEntry(GuiGraphics g, int x, int y, Object[] entry) {
        char code = (Character) entry[0];
        String name = (String) entry[1];
        int color = (Integer) entry[2];
        // "&X" rendered in the color it produces, then name
        String tag = "&" + code;
        g.drawString(font, tag, x, y, color, false);
        g.drawString(font, name, x + 18, y, C_VAL_ON, false);
    }

    private void drawFormatEntry(GuiGraphics g, int x, int y, Object[] entry) {
        char code = (Character) entry[0];
        String name = (String) entry[1];
        String styled = (String) entry[2];
        g.drawString(font, "&" + code, x, y, C_HINT, false);
        // Render label with the actual format applied (Font parses § codes)
        g.drawString(font, styled.equals(name) ? name : styled, x + 18, y, C_VAL_ON, false);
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
            int dy = py + TITLE_H / 2;
            if (my >= dy - 4 && my <= dy + 4 && mx >= px + 8 && mx <= px + 17) { onClose(); return true; }
            if (mx < px || mx >= px + W || my < py || my >= py + panelH) { onClose(); return true; }

            int btnW   = W - 2 * PAD;
            int resetY = py + panelH - PAD - BTN_H * 2 - PAD;
            if (mx >= px + PAD && mx < px + PAD + btnW && my >= resetY && my < resetY + BTN_H) {
                DataStore.settings.cosmeticNameText = "";
                if (box != null) box.setValue("");
                DataStore.saveSettings();
                return true;
            }
            int doneY = resetY + BTN_H + PAD;
            if (mx >= px + PAD && mx < px + PAD + btnW && my >= doneY && my < doneY + BTN_H) {
                onClose(); return true;
            }
        }
        return super.mouseClicked(event, isDoubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (box != null && box.isFocused()) {
            if (event.key() == GLFW.GLFW_KEY_ESCAPE) { box.setFocused(false); return true; }
            return super.keyPressed(event);
        }
        if (event.key() == GLFW.GLFW_KEY_ESCAPE || event.key() == GLFW.GLFW_KEY_ENTER) { onClose(); return true; }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        DataStore.saveSettings();
        Minecraft.getInstance().setScreen(parent);
    }
}
