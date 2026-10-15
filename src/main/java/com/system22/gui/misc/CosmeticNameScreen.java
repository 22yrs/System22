package com.system22.gui.misc;

import com.system22.data.DataStore;
import com.system22.feature.misc.CosmeticNameRegistry;
import com.system22.feature.misc.InstallReporter;
import com.system22.util.CosmeticTextReplacer;
import com.system22.util.GuiUtil;
import com.system22.util.NameFilter;
import com.system22.util.OpenAnim;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.List;

public class CosmeticNameScreen extends Screen {

    private static Component exampleSolid;
    private static Component exampleGrad;

    private static final int C_BG       = 0xFF0D0D0D;
    private static final int C_BORDER   = 0xFF1C1C1C;
    private static final int C_TITLEBAR = 0xFF141414;
    private static final int C_VAL_ON   = 0xFFD8D8D8;
    private static final int C_VAL_OFF  = 0xFF3A1818;
    private static final int ACC        = 0xFFBD93F9;
    private static final int ACC_KEY    = 0xFF4AF068;
    private static final int C_HINT     = 0xFF8A8A8A;
    private static final int C_BAD      = 0xFFFF5555;

    private static final int W              = 560;
    private static final int TITLE_H        = 22;
    private static final int PAD            = 10;
    private static final int FIELD_H        = 18;
    private static final int LABEL_W        = 64;
    private static final int BTN_H          = 16;
    private static final int LEGEND_ROW_H   = 11;
    private static final int PREVIEW_H      = 12;
    private static final int GRADIENT_BOX_H = 11 * 6;
    private static final int TOGGLE_ROW_H   = 12;
    private static final int TOGGLE_VAL_W   = 30;
    private static final int TOGGLE_ROWS    = 2;

    private static final int PRESET_HEADER_H = 16;
    private static final int PRESET_ROW_H    = 13;
    private static final int PRESET_VISIBLE  = 5;
    private static final int PRESETS_VIEW_H  = PRESET_ROW_H * PRESET_VISIBLE;
    private static final int PRESET_GAP      = 4;
    private static final int SAVE_BTN_W      = 96;
    private static final int RANDOM_BTN_W    = 70;
    private static final int PRESET_X_W      = 11;

    private record CodeEntry(char code, String label, int color, String styled) {}

    private static final CodeEntry[] COLOR_CODES = {
        new CodeEntry('0', "Black", 0xFF000000, null), new CodeEntry('1', "Dark Blue", 0xFF0000AA, null),
        new CodeEntry('2', "Dark Green", 0xFF00AA00, null), new CodeEntry('3', "Dark Aqua", 0xFF00AAAA, null),
        new CodeEntry('4', "Dark Red", 0xFFAA0000, null), new CodeEntry('5', "Dark Purple", 0xFFAA00AA, null),
        new CodeEntry('6', "Gold", 0xFFFFAA00, null), new CodeEntry('7', "Gray", 0xFFAAAAAA, null),
        new CodeEntry('8', "Dark Gray", 0xFF555555, null), new CodeEntry('9', "Blue", 0xFF5555FF, null),
        new CodeEntry('a', "Green", 0xFF55FF55, null), new CodeEntry('b', "Aqua", 0xFF55FFFF, null),
        new CodeEntry('c', "Red", 0xFFFF5555, null), new CodeEntry('d', "Light Purple", 0xFFFF55FF, null),
        new CodeEntry('e', "Yellow", 0xFFFFFF55, null), new CodeEntry('f', "White", 0xFFFFFFFF, null),
    };

    private static final CodeEntry[] FORMAT_CODES = {
        new CodeEntry('l', "Bold", 0, "§lBold"),
        new CodeEntry('m', "Strikethrough", 0, "§mStrikethrough"),
        new CodeEntry('n', "Underline", 0, "§nUnderline"),
        new CodeEntry('o', "Italic", 0, "§oItalic"),
        new CodeEntry('k', "Obfuscated", 0, "§kObfuscated"),
        new CodeEntry('r', "Reset", 0, "Reset"),
    };

    private final Screen parent;
    private final OpenAnim openAnim = new OpenAnim();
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
        int presetsH   = PRESET_HEADER_H + PRESET_GAP + PRESETS_VIEW_H + PAD;
        int togglesH   = TOGGLE_ROWS * TOGGLE_ROW_H + PAD;

        panelH = TITLE_H + PAD + FIELD_H + PAD + PREVIEW_H + PAD + togglesH + legendH + PAD
               + GRADIENT_BOX_H + PAD + presetsH + BTN_H + PAD + BTN_H + PAD;
        px = (width  - W) / 2;
        py = (height - panelH) / 2;

        box = new EditBox(font, fieldX(), fieldY(), fieldW(), FIELD_H, Component.empty());
        box.setMaxLength(256);
        box.setBordered(false);
        box.setHint(Component.literal("e.g. &l&#90e0ef,&#2234a822yrs"));
        box.setValue(DataStore.settings.cosmeticNameText == null ? "" : DataStore.settings.cosmeticNameText);
        box.setResponder(s -> DataStore.settings.cosmeticNameText = s);
        addWidget(box);
    }

    private int fieldX()            { return px + PAD + LABEL_W; }
    private int fieldW()            { return W - PAD - (fieldX() - px); }
    private int fieldY()            { return py + TITLE_H + PAD; }
    private int previewY()          { return fieldY() + FIELD_H + PAD; }
    private int togglesTop()        { return previewY() + PREVIEW_H + PAD; }
    private int saveBtnX()          { return px + W - PAD - SAVE_BTN_W; }
    private int saveBtnY()          { return previewY() + (PREVIEW_H - BTN_H) / 2; }
    private int resetBtnY()         { return py + panelH - PAD - BTN_H * 2 - PAD; }
    private int doneBtnY()          { return resetBtnY() + BTN_H + PAD; }
    private int presetsViewBottom() { return resetBtnY() - PAD; }
    private int presetsViewTop()    { return presetsViewBottom() - PRESETS_VIEW_H; }
    private int presetsHeaderY()    { return presetsViewTop() - PRESET_GAP - PRESET_HEADER_H; }
    private int randomBtnX()        { return px + W - PAD - RANDOM_BTN_W; }

    private int maxPresetScroll() {
        return Math.max(0, DataStore.settings.cosmeticNamePresets.size() * PRESET_ROW_H - PRESETS_VIEW_H);
    }

    private static boolean inside(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private int toggleRowAt(int mx, int my) {
        int valX = px + PAD + LABEL_W;
        if (mx < valX || mx >= valX + TOGGLE_VAL_W) return -1;
        int rel = my - togglesTop();
        if (rel < 0 || rel >= TOGGLE_ROWS * TOGGLE_ROW_H) return -1;
        return rel / TOGGLE_ROW_H;
    }

    private static void unreplaced(Runnable r) {
        boolean previous = CosmeticTextReplacer.isSuppressed();
        CosmeticTextReplacer.setSuppressed(true);
        try {
            r.run();
        } finally {
            CosmeticTextReplacer.setSuppressed(previous);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        unreplaced(() -> renderInner(g, mx, my, delta));
    }

    private void renderInner(GuiGraphicsExtractor g, int mx, int my, float delta) {
        g.fill(0, 0, width, height, 0x80000000);
        openAnim.push(g, px + W / 2f, py + panelH / 2f);

        GuiUtil.drawPanelChrome(g, px, py, W, panelH, TITLE_H, C_BORDER, C_BG, C_TITLEBAR);
        g.text(font, "// Cosmetic Name", px + 54, py + (TITLE_H - 8) / 2, ACC, false);

        renderNameField(g, mx, my, delta);
        renderPreview(g);
        GuiUtil.drawButton(g, font, saveBtnX(), saveBtnY(), SAVE_BTN_W, BTN_H, "Save Current", mx, my, ACC, C_BORDER, C_VAL_ON);

        int togglesY = togglesTop();
        drawToggle(g, togglesY, "Global", "See cosmetic names from other System22 users",
            DataStore.settings.cosmeticNameGlobal, mx, my);
        drawToggle(g, togglesY + TOGGLE_ROW_H, "Share", "Let other System22 users see your name",
            DataStore.settings.cosmeticNameShare, mx, my);

        int guideY = renderLegend(g, togglesY + TOGGLE_ROWS * TOGGLE_ROW_H + PAD);
        renderGuide(g, guideY);
        renderPresets(g, mx, my);

        int btnW = W - 2 * PAD;
        GuiUtil.drawButton(g, font, px + PAD, resetBtnY(), btnW, BTN_H, "Reset", mx, my, ACC, C_BORDER, C_VAL_ON);
        GuiUtil.drawButton(g, font, px + PAD, doneBtnY(), btnW, BTN_H, "Done", mx, my, ACC, C_BORDER, C_VAL_ON);

        openAnim.pop(g);
        super.extractRenderState(g, mx, my, delta);
    }

    private void renderNameField(GuiGraphicsExtractor g, int mx, int my, float delta) {
        int fy = fieldY();
        g.text(font, "*",    px + PAD,      fy + (FIELD_H - 8) / 2, ACC,     false);
        g.text(font, "Name", px + PAD + 10, fy + (FIELD_H - 8) / 2, ACC_KEY, false);
        if (box == null) return;

        int fx = fieldX(), fw = fieldW();
        g.fill(fx, fy, fx + fw, fy + FIELD_H, 0xFF111111);
        g.outline(fx, fy, fw, FIELD_H, box.isFocused() ? ACC : C_BORDER);
        box.setX(fx + 4);
        box.setY(fy + (FIELD_H - 8) / 2);
        box.setWidth(fw - 8);
        box.extractRenderState(g, mx, my, delta);
    }

    private void renderPreview(GuiGraphicsExtractor g) {
        int y = previewY() + (PREVIEW_H - 8) / 2;
        g.text(font, "Preview:", px + PAD, y, C_HINT, false);
        String raw = DataStore.settings.cosmeticNameText == null ? "" : DataStore.settings.cosmeticNameText;
        if (!NameFilter.isClean(raw)) {
            g.text(font, "Blocked - this name is not allowed.", px + PAD + LABEL_W, y, C_BAD, false);
            return;
        }
        Component rendered = CosmeticTextReplacer.buildComponent(raw);
        unreplaced(() -> g.text(font, rendered, px + PAD + LABEL_W, y, 0xFFFFFFFF, false));
    }

    private void drawToggle(GuiGraphicsExtractor g, int ry, String label, String hint, boolean on, int mx, int my) {
        int textY = ry + (TOGGLE_ROW_H - 8) / 2;
        int valX  = px + PAD + LABEL_W;
        g.text(font, "*",   px + PAD,      textY, ACC,     false);
        g.text(font, label, px + PAD + 10, textY, ACC_KEY, false);

        String v = on ? "ON" : "OFF";
        g.text(font, v, valX + (TOGGLE_VAL_W - font.width(v)) / 2, textY, on ? C_VAL_ON : C_VAL_OFF, false);
        if (inside(mx, my, valX, ry, TOGGLE_VAL_W, TOGGLE_ROW_H)) {
            g.fill(valX, ry + TOGGLE_ROW_H - 2, valX + TOGGLE_VAL_W, ry + TOGGLE_ROW_H - 1, ACC);
        }
        g.text(font, hint, valX + TOGGLE_VAL_W + 8, textY, C_HINT, false);
    }

    private int renderLegend(GuiGraphicsExtractor g, int y) {
        g.text(font, "& codes:", px + PAD, y, C_HINT, false);
        y += LEGEND_ROW_H;
        int col1X = px + PAD, col2X = px + W / 2;

        for (int i = 0; i < COLOR_CODES.length; i++) {
            drawColorEntry(g, i % 2 == 0 ? col1X : col2X, y + (i / 2) * LEGEND_ROW_H, COLOR_CODES[i]);
        }
        y += (COLOR_CODES.length + 1) / 2 * LEGEND_ROW_H;

        for (int i = 0; i < FORMAT_CODES.length; i++) {
            drawFormatEntry(g, i % 2 == 0 ? col1X : col2X, y + (i / 2) * LEGEND_ROW_H, FORMAT_CODES[i]);
        }
        return y + (FORMAT_CODES.length + 1) / 2 * LEGEND_ROW_H + PAD;
    }

    private void renderGuide(GuiGraphicsExtractor g, int y) {
        g.text(font, "§lColor Code Guide:", px + PAD, y, 0xFFE0E0E0, false);
        unreplaced(() -> {
            if (exampleSolid == null) exampleSolid = CosmeticTextReplacer.buildComponent("&#90e0ef22yrs");
            if (exampleGrad == null) exampleGrad = CosmeticTextReplacer.buildComponent("&#90e0ef,&#2234a822yrs");
            Component solid = exampleSolid;
            Component grad  = exampleGrad;
            g.text(font, Component.literal("§7One Color: §r&#90e0ef22yrs §8→§r ").append(solid),
                px + PAD, y + LEGEND_ROW_H, C_VAL_ON, false);
            g.text(font, Component.literal("§7Multiple Colors: §r&#90e0ef,&#2234a822yrs §8→§r ").append(grad),
                px + PAD, y + LEGEND_ROW_H * 2, C_VAL_ON, false);
        });
        g.text(font, "§7Text Styles: §r&l §7bold  §r&o §7italic  §r&n §7underline  §r&m §7strike §8(put these first)",
            px + PAD, y + LEGEND_ROW_H * 3, C_VAL_ON, false);
        g.text(font, "§7Use a comma to blend more colors.  §c§lNever use spaces!",
            px + PAD, y + LEGEND_ROW_H * 4, C_HINT, false);
    }

    private void renderPresets(GuiGraphicsExtractor g, int mx, int my) {
        List<String> presets = DataStore.settings.cosmeticNamePresets;
        presetScroll = Math.max(0, Math.min(presetScroll, maxPresetScroll()));

        int headerY = presetsHeaderY();
        int viewTop = presetsViewTop();
        int viewBot = presetsViewBottom();
        int viewX   = px + PAD;
        int viewR   = px + W - PAD;

        g.text(font, "Saved Presets", viewX, headerY + (PRESET_HEADER_H - 8) / 2, ACC_KEY, false);
        GuiUtil.drawButton(g, font, randomBtnX(), headerY, RANDOM_BTN_W, BTN_H, "Random", mx, my, ACC, C_BORDER, C_VAL_ON);

        GuiUtil.fillRounded(g, viewX, viewTop, viewR, viewBot, 4, 0xFF111111);
        g.outline(viewX, viewTop, viewR - viewX, viewBot - viewTop, C_BORDER);

        if (presets.isEmpty()) {
            String hint = "Type a name above, then click Save.";
            g.text(font, hint, viewX + (viewR - viewX - font.width(hint)) / 2,
                viewTop + (PRESETS_VIEW_H - 8) / 2, C_HINT, false);
            return;
        }

        g.enableScissor(viewX, viewTop, viewR, viewBot);
        try {
            unreplaced(() -> {
                int xBtnX = viewR - PRESET_X_W - 2;
                boolean inView = my >= viewTop && my < viewBot;
                for (int i = 0; i < presets.size(); i++) {
                    int rowY = viewTop + i * PRESET_ROW_H - presetScroll;
                    if (rowY + PRESET_ROW_H <= viewTop || rowY >= viewBot) continue;

                    boolean inRow = inView && my >= rowY && my < rowY + PRESET_ROW_H;
                    boolean rowHov = inRow && mx >= viewX && mx < xBtnX;
                    boolean xHov   = inRow && mx >= xBtnX && mx < xBtnX + PRESET_X_W;
                    if (i == dragPresetIdx && dragMoved) {
                        g.fill(viewX + 1, rowY, viewR - 1, rowY + PRESET_ROW_H, 0xFF22203A);
                        g.fill(viewX + 1, rowY, viewX + 2, rowY + PRESET_ROW_H, ACC);
                    } else if (rowHov) {
                        g.fill(viewX + 1, rowY, xBtnX, rowY + PRESET_ROW_H, 0xFF1A1A1A);
                    }

                    int textY = rowY + (PRESET_ROW_H - 8) / 2;
                    g.text(font, CosmeticTextReplacer.buildComponent(presets.get(i)), viewX + 5, textY, 0xFFFFFFFF, false);
                    g.text(font, "x", xBtnX + 4, textY, xHov ? 0xFFFF5555 : C_HINT, false);
                }
            });
        } finally {
            g.disableScissor();
        }
    }

    private void drawColorEntry(GuiGraphicsExtractor g, int x, int y, CodeEntry entry) {
        g.text(font, "&" + entry.code(), x, y, entry.color(), false);
        g.text(font, entry.label(), x + 18, y, C_VAL_ON, false);
    }

    private void drawFormatEntry(GuiGraphicsExtractor g, int x, int y, CodeEntry entry) {
        String name = entry.label();
        String styled = entry.styled();
        g.text(font, "&" + entry.code(), x, y, C_HINT, false);
        g.text(font, styled.equals(name) ? name : styled, x + 18, y, C_VAL_ON, false);
    }

    private void setName(String val) {
        DataStore.settings.cosmeticNameText = val;
        if (box != null) box.setValue(val);
        DataStore.saveSettings();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        if (event.button() != 0) return super.mouseClicked(event, isDoubleClick);
        int mx = (int) event.x(), my = (int) event.y();

        int dy = py + TITLE_H / 2;
        if (my >= dy - 4 && my <= dy + 4 && mx >= px + 8 && mx <= px + 17) { onClose(); return true; }
        if (!inside(mx, my, px, py, W, panelH)) { onClose(); return true; }

        List<String> presets = DataStore.settings.cosmeticNamePresets;

        int toggle = toggleRowAt(mx, my);
        if (toggle == 0) {
            DataStore.settings.cosmeticNameGlobal = !DataStore.settings.cosmeticNameGlobal;
            DataStore.saveSettings();
            CosmeticNameRegistry.invalidate();
            return true;
        }
        if (toggle == 1) {
            DataStore.settings.cosmeticNameShare = !DataStore.settings.cosmeticNameShare;
            DataStore.saveSettings();
            return true;
        }

        if (inside(mx, my, saveBtnX(), saveBtnY(), SAVE_BTN_W, BTN_H)) {
            String cur = DataStore.settings.cosmeticNameText;
            if (cur != null && !cur.trim().isEmpty() && !presets.contains(cur) && NameFilter.isClean(cur)) {
                presets.add(cur);
                DataStore.saveSettings();
                presetScroll = maxPresetScroll();
            }
            return true;
        }

        if (inside(mx, my, randomBtnX(), presetsHeaderY(), RANDOM_BTN_W, BTN_H)) {
            if (!presets.isEmpty()) setName(presets.get((int) (Math.random() * presets.size())));
            return true;
        }

        int viewTop = presetsViewTop();
        int viewBot = presetsViewBottom();
        if (inside(mx, my, px + PAD, viewTop, W - 2 * PAD, viewBot - viewTop) && !presets.isEmpty()) {
            int xBtnX = px + W - PAD - PRESET_X_W - 2;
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

        int btnW = W - 2 * PAD;
        if (inside(mx, my, px + PAD, resetBtnY(), btnW, BTN_H)) {
            setName("");
            return true;
        }
        if (inside(mx, my, px + PAD, doneBtnY(), btnW, BTN_H)) {
            onClose();
            return true;
        }
        return super.mouseClicked(event, isDoubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (event.button() != 0 || dragPresetIdx < 0) return super.mouseDragged(event, dx, dy);
        double my = event.y();
        if (!dragMoved && Math.abs(my - dragPressY) > 3) dragMoved = true;
        if (dragMoved) {
            List<String> presets = DataStore.settings.cosmeticNamePresets;
            int rel = (int) ((my - presetsViewTop() + presetScroll) / PRESET_ROW_H);
            int target = Math.max(0, Math.min(presets.size() - 1, rel));
            if (target != dragPresetIdx) {
                presets.add(target, presets.remove(dragPresetIdx));
                dragPresetIdx = target;
            }
        }
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() != 0 || dragPresetIdx < 0) return super.mouseReleased(event);
        List<String> presets = DataStore.settings.cosmeticNamePresets;
        if (dragMoved) {
            DataStore.saveSettings();
        } else if (dragPresetIdx < presets.size()) {
            setName(presets.get(dragPresetIdx));
        }
        dragPresetIdx = -1;
        dragMoved = false;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (mx >= px + PAD && mx < px + W - PAD && my >= presetsViewTop() && my < presetsViewBottom()) {
            presetScroll = Math.max(0, Math.min(maxPresetScroll(), presetScroll - GuiUtil.scrollSteps(sy) * PRESET_ROW_H));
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
        CosmeticNameRegistry.invalidate();
        InstallReporter.nameChanged();
        Minecraft.getInstance().setScreen(parent);
    }
}
