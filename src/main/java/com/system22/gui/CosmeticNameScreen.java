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

public class CosmeticNameScreen extends Screen {

    private static final int C_BG       = 0xFF0D0D0D;
    private static final int C_BORDER   = 0xFF1C1C1C;
    private static final int C_TITLEBAR = 0xFF141414;
    private static final int C_VAL_ON   = 0xFFD8D8D8;
    private static final int ACC        = 0xFFBD93F9;
    private static final int ACC_KEY    = 0xFF4AF068;
    private static final int C_HINT     = 0xFF8A8A8A;

    private static final int W       = 560;
    private static final int TITLE_H = 22;
    private static final int PAD     = 10;
    private static final int FIELD_H = 18;
    private static final int LABEL_W = 64;
    private static final int BTN_H   = 16;
    private static final int LEGEND_ROW_H = 11;
    private static final int PREVIEW_H    = 12;
    private static final int GRADIENT_BOX_H = 11 * 6;

    private static final int PRESET_HEADER_H  = 16;
    private static final int PRESET_ROW_H     = 13;
    private static final int PRESET_VISIBLE   = 5;
    private static final int PRESETS_VIEW_H   = PRESET_ROW_H * PRESET_VISIBLE;
    private static final int PRESET_GAP       = 4;
    private static final int SAVE_BTN_W       = 96;
    private static final int RANDOM_BTN_W     = 70;
    private static final int HEADER_BTN_GAP   = 6;
    private static final int PRESET_X_W       = 11;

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
    private int presetScroll = 0;

    private int dragPresetIdx = -1;
    private boolean dragMoved = false;
    private double dragPressY = 0;

    public CosmeticNameScreen(Screen parent) {
        super(Component.literal("Cosmetic Name"));
        this.parent = parent;
    }

    @Override public boolean isPauseScreen()    { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override
    protected void init() {
        int colorRows  = (COLOR_CODES.length + 1) / 2;
        int formatRows = (FORMAT_CODES.length + 1) / 2;
        int legendH    = (colorRows + formatRows + 1) * LEGEND_ROW_H + PAD;

        int presetsSectionH = PRESET_HEADER_H + PRESET_GAP + PRESETS_VIEW_H + PAD;

        panelH = TITLE_H + PAD + FIELD_H + PAD + PREVIEW_H + PAD + legendH + PAD
               + GRADIENT_BOX_H + PAD + presetsSectionH + BTN_H + PAD + BTN_H + PAD;
        px = (width  - W) / 2;
        py = (height - panelH) / 2;

        int fieldX = px + PAD + LABEL_W;
        int fieldW = W - PAD - (fieldX - px);
        int fy     = py + TITLE_H + PAD;

        box = new EditBox(font, fieldX, fy, fieldW, FIELD_H, Component.empty());
        box.setMaxLength(256);
        box.setBordered(false);
        box.setHint(Component.literal("e.g. &l&#90e0ef,&#2234a822yrs"));
        box.setValue(DataStore.settings.cosmeticNameText == null ? "" : DataStore.settings.cosmeticNameText);
        box.setResponder(s -> DataStore.settings.cosmeticNameText = s);
        addWidget(box);
    }

    private final OpenAnim openAnim = new OpenAnim();

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        com.system22.util.CosmeticTextReplacer.setSuppressed(true);
        try {
            renderInner(g, mx, my, delta);
        } finally {
            com.system22.util.CosmeticTextReplacer.setSuppressed(false);
        }
    }

    private void renderInner(GuiGraphics g, int mx, int my, float delta) {
        g.fill(0, 0, width, height, 0x80000000);
        openAnim.push(g, px + W / 2f, py + panelH / 2f);

        GuiUtil.fillRounded(g, px - 1, py - 1, px + W + 1, py + panelH + 1, 11, C_BORDER);
        GuiUtil.fillRounded(g, px, py, px + W, py + panelH, 10, C_BG);

        GuiUtil.fillRoundedTop(g, px, py, px + W, py + TITLE_H, 10, C_TITLEBAR);
        int dy = py + TITLE_H / 2;
        drawCircle(g, px + 12, dy, 0xFFFF5F56);
        drawCircle(g, px + 26, dy, 0xFFFFBD2E);
        drawCircle(g, px + 40, dy, 0xFF27C93F);
        g.drawString(font, "// Cosmetic Name", px + 54, py + (TITLE_H - 8) / 2, ACC, false);

        int fy = py + TITLE_H + PAD;
        g.drawString(font, "*",    px + PAD,      fy + (FIELD_H - 8) / 2, ACC,     false);
        g.drawString(font, "Name", px + PAD + 10, fy + (FIELD_H - 8) / 2, ACC_KEY, false);

        if (box != null) {
            int fieldX = px + PAD + LABEL_W;
            int fieldW = W - PAD - (fieldX - px);
            boolean focused = box.isFocused();
            g.fill(fieldX, fy, fieldX + fieldW, fy + FIELD_H, 0xFF111111);
            g.renderOutline(fieldX, fy, fieldW, FIELD_H, focused ? ACC : C_BORDER);
            box.setX(fieldX + 4);
            box.setY(fy + (FIELD_H - 8) / 2);
            box.setWidth(fieldW - 8);
            box.render(g, mx, my, delta);
        }

        int previewY = fy + FIELD_H + PAD;
        g.drawString(font, "Preview:", px + PAD, previewY + (PREVIEW_H - 8) / 2, C_HINT, false);
        String raw = DataStore.settings.cosmeticNameText == null ? "" : DataStore.settings.cosmeticNameText;
        Component rendered = com.system22.util.CosmeticTextReplacer.buildComponent(raw);
        com.system22.util.CosmeticTextReplacer.setSuppressed(true);
        try {
            g.drawString(font, rendered, px + PAD + LABEL_W, previewY + (PREVIEW_H - 8) / 2, 0xFFFFFFFF, false);
        } finally {
            com.system22.util.CosmeticTextReplacer.setSuppressed(false);
        }

        drawButton(g, saveBtnX(), saveBtnY(), SAVE_BTN_W, BTN_H, "Save Current", mx, my);

        int legendY = previewY + PREVIEW_H + PAD;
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

        int gradY = formatStartY + fRows * LEGEND_ROW_H + PAD;

        g.drawString(font, "§lColor Code Guide:", px + PAD, gradY, 0xFFE0E0E0, false);

        com.system22.util.CosmeticTextReplacer.setSuppressed(true);
        try {
            Component solid = com.system22.util.CosmeticTextReplacer.buildComponent("&#90e0ef22yrs");
            Component grad  = com.system22.util.CosmeticTextReplacer.buildComponent("&#90e0ef,&#2234a822yrs");
            g.drawString(font, Component.literal("§7One Color: §r&#90e0ef22yrs §8→§r ").append(solid),
                px + PAD, gradY + LEGEND_ROW_H, C_VAL_ON, false);
            g.drawString(font, Component.literal("§7Multiple Colors: §r&#90e0ef,&#2234a822yrs §8→§r ").append(grad),
                px + PAD, gradY + LEGEND_ROW_H * 2, C_VAL_ON, false);
        } finally {
            com.system22.util.CosmeticTextReplacer.setSuppressed(false);
        }

        g.drawString(font, "§7Text Styles: §r&l §7bold  §r&o §7italic  §r&n §7underline  §r&m §7strike §8(put these first)",
            px + PAD, gradY + LEGEND_ROW_H * 3, C_VAL_ON, false);
        g.drawString(font, "§7Use a comma to blend more colors.  §c§lNever use spaces!",
            px + PAD, gradY + LEGEND_ROW_H * 4, C_HINT, false);

        renderPresets(g, mx, my);

        int btnW   = W - 2 * PAD;
        int resetY = py + panelH - PAD - BTN_H * 2 - PAD;
        drawButton(g, px + PAD, resetY, btnW, BTN_H, "Reset", mx, my);
        int doneY = resetY + BTN_H + PAD;
        drawButton(g, px + PAD, doneY, btnW, BTN_H, "Done", mx, my);

        openAnim.pop(g);
        super.render(g, mx, my, delta);
    }

    private int presetsResetY()      { return py + panelH - PAD - BTN_H * 2 - PAD; }
    private int presetsViewBottom()  { return presetsResetY() - PAD; }
    private int presetsViewTop()     { return presetsViewBottom() - PRESETS_VIEW_H; }
    private int presetsHeaderY()     { return presetsViewTop() - PRESET_GAP - PRESET_HEADER_H; }
    private int saveBtnX()           { return px + W - PAD - SAVE_BTN_W; }
    private int saveBtnY()           { return py + TITLE_H + PAD + FIELD_H + PAD + (PREVIEW_H - BTN_H) / 2; }
    private int randomBtnX()         { return px + W - PAD - RANDOM_BTN_W; }

    private int maxPresetScroll() {
        int n = DataStore.settings.cosmeticNamePresets.size();
        return Math.max(0, n * PRESET_ROW_H - PRESETS_VIEW_H);
    }

    private void renderPresets(GuiGraphics g, int mx, int my) {
        java.util.List<String> presets = DataStore.settings.cosmeticNamePresets;
        presetScroll = Math.max(0, Math.min(presetScroll, maxPresetScroll()));

        int headerY  = presetsHeaderY();
        int viewTop  = presetsViewTop();
        int viewBot  = presetsViewBottom();
        int viewX    = px + PAD;
        int viewR    = px + W - PAD;

        g.drawString(font, "Saved Presets", viewX, headerY + (PRESET_HEADER_H - 8) / 2, ACC_KEY, false);
        drawButton(g, randomBtnX(), headerY, RANDOM_BTN_W, BTN_H, "Random", mx, my);

        GuiUtil.fillRounded(g, viewX, viewTop, viewR, viewBot, 4, 0xFF111111);
        g.renderOutline(viewX, viewTop, viewR - viewX, viewBot - viewTop, C_BORDER);

        if (presets.isEmpty()) {
            String hint = "Type a name above, then click Save.";
            int tw = font.width(hint);
            g.drawString(font, hint, viewX + (viewR - viewX - tw) / 2,
                viewTop + (PRESETS_VIEW_H - 8) / 2, C_HINT, false);
            return;
        }

        g.enableScissor(viewX, viewTop, viewR, viewBot);
        com.system22.util.CosmeticTextReplacer.setSuppressed(true);
        try {
            for (int i = 0; i < presets.size(); i++) {
                int rowY = viewTop + i * PRESET_ROW_H - presetScroll;
                if (rowY + PRESET_ROW_H <= viewTop || rowY >= viewBot) continue;

                int xBtnX = viewR - PRESET_X_W - 2;
                boolean rowHov = mx >= viewX && mx < xBtnX && my >= rowY && my < rowY + PRESET_ROW_H
                              && my >= viewTop && my < viewBot;
                boolean xHov   = mx >= xBtnX && mx < xBtnX + PRESET_X_W && my >= rowY && my < rowY + PRESET_ROW_H
                              && my >= viewTop && my < viewBot;
                boolean beingDragged = i == dragPresetIdx && dragMoved;
                if (beingDragged) {
                    g.fill(viewX + 1, rowY, viewR - 1, rowY + PRESET_ROW_H, 0xFF22203A);
                    g.fill(viewX + 1, rowY, viewX + 2, rowY + PRESET_ROW_H, ACC);
                } else if (rowHov) {
                    g.fill(viewX + 1, rowY, xBtnX, rowY + PRESET_ROW_H, 0xFF1A1A1A);
                }

                Component rendered = com.system22.util.CosmeticTextReplacer.buildComponent(presets.get(i));
                g.drawString(font, rendered, viewX + 5, rowY + (PRESET_ROW_H - 8) / 2, 0xFFFFFFFF, false);

                g.drawString(font, "x", xBtnX + 4, rowY + (PRESET_ROW_H - 8) / 2,
                    xHov ? 0xFFFF5555 : C_HINT, false);
            }
        } finally {
            com.system22.util.CosmeticTextReplacer.setSuppressed(false);
            g.disableScissor();
        }
    }

    private void drawColorEntry(GuiGraphics g, int x, int y, Object[] entry) {
        char code = (Character) entry[0];
        String name = (String) entry[1];
        int color = (Integer) entry[2];
        String tag = "&" + code;
        g.drawString(font, tag, x, y, color, false);
        g.drawString(font, name, x + 18, y, C_VAL_ON, false);
    }

    private void drawFormatEntry(GuiGraphics g, int x, int y, Object[] entry) {
        char code = (Character) entry[0];
        String name = (String) entry[1];
        String styled = (String) entry[2];
        g.drawString(font, "&" + code, x, y, C_HINT, false);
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

            java.util.List<String> presets = DataStore.settings.cosmeticNamePresets;

            int headerY = presetsHeaderY();
            int saveY = saveBtnY();
            if (mx >= saveBtnX() && mx < saveBtnX() + SAVE_BTN_W && my >= saveY && my < saveY + BTN_H) {
                String cur = DataStore.settings.cosmeticNameText;
                if (cur != null && !cur.trim().isEmpty() && !presets.contains(cur)) {
                    presets.add(cur);
                    DataStore.saveSettings();
                    presetScroll = maxPresetScroll();
                }
                return true;
            }

            if (mx >= randomBtnX() && mx < randomBtnX() + RANDOM_BTN_W && my >= headerY && my < headerY + BTN_H) {
                if (!presets.isEmpty()) {
                    String val = presets.get((int) (Math.random() * presets.size()));
                    DataStore.settings.cosmeticNameText = val;
                    if (box != null) box.setValue(val);
                    DataStore.saveSettings();
                }
                return true;
            }

            int viewTop = presetsViewTop();
            int viewBot = presetsViewBottom();
            int viewX   = px + PAD;
            int viewR   = px + W - PAD;
            if (mx >= viewX && mx < viewR && my >= viewTop && my < viewBot && !presets.isEmpty()) {
                int xBtnX = viewR - PRESET_X_W - 2;
                for (int i = 0; i < presets.size(); i++) {
                    int rowY = viewTop + i * PRESET_ROW_H - presetScroll;
                    if (my < rowY || my >= rowY + PRESET_ROW_H) continue;
                    if (mx >= xBtnX) {
                        presets.remove(i);
                        DataStore.saveSettings();
                        presetScroll = Math.max(0, Math.min(presetScroll, maxPresetScroll()));
                    } else {
                        dragPresetIdx = i;
                        dragMoved = false;
                        dragPressY = my;
                    }
                    return true;
                }
                return true;
            }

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
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (event.button() == 0 && dragPresetIdx >= 0) {
            double my = event.y();
            if (!dragMoved && Math.abs(my - dragPressY) > 3) dragMoved = true;
            if (dragMoved) {
                java.util.List<String> presets = DataStore.settings.cosmeticNamePresets;
                int rel = (int) ((my - presetsViewTop() + presetScroll) / PRESET_ROW_H);
                int target = Math.max(0, Math.min(presets.size() - 1, rel));
                if (target != dragPresetIdx) {
                    presets.add(target, presets.remove(dragPresetIdx));
                    dragPresetIdx = target;
                }
            }
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == 0 && dragPresetIdx >= 0) {
            java.util.List<String> presets = DataStore.settings.cosmeticNamePresets;
            if (dragMoved) {
                DataStore.saveSettings();
            } else if (dragPresetIdx < presets.size()) {
                String val = presets.get(dragPresetIdx);
                DataStore.settings.cosmeticNameText = val;
                if (box != null) box.setValue(val);
                DataStore.saveSettings();
            }
            dragPresetIdx = -1;
            dragMoved = false;
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (mx >= px + PAD && mx < px + W - PAD && my >= presetsViewTop() && my < presetsViewBottom()) {
            presetScroll = Math.max(0, Math.min(maxPresetScroll(), presetScroll - (int) (sy * PRESET_ROW_H)));
            return true;
        }
        return super.mouseScrolled(mx, my, sx, sy);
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
