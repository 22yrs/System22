// credit to azuredclient
package com.system22.gui;

import com.system22.data.DataStore;
import com.system22.util.GuiUtil;
import com.system22.util.OpenAnim;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public class DeathMessageScreen extends Screen {

    private static final int C_BG       = 0xFF0D0D0D;
    private static final int C_BORDER   = 0xFF1C1C1C;
    private static final int C_TITLEBAR = 0xFF141414;
    private static final int C_VAL_ON   = 0xFFD8D8D8;
    private static final int C_VAL_OFF  = 0xFF3A1818;
    private static final int ACC_ORANGE = 0xFFFFB86C;
    private static final int ACC_KEY    = 0xFF4AF068;
    private static final int C_HINT     = 0xFF8A8A8A;

    private static final int W       = 560;
    private static final int TITLE_H = 22;
    private static final int PAD     = 10;
    private static final int FIELD_H = 60;
    private static final int LABEL_W = 64;
    private static final int TOGGLE_W = 40;
    private static final int BTN_H   = 16;
    private static final int HINT_H  = 12;
    private static final int TOGGLE_ROW_H = 16;

    private final Screen parent;
    private int px, py, panelH;
    private MultiLineEditBox box;

    public DeathMessageScreen(Screen parent) {
        super(Component.literal("Death Message"));
        this.parent = parent;
    }

    @Override public boolean isPauseScreen()    { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override
    protected void init() {
        panelH = TITLE_H + PAD + FIELD_H + PAD + HINT_H + PAD + TOGGLE_ROW_H + PAD + BTN_H + PAD;
        px = (width  - W) / 2;
        py = (height - panelH) / 2;

        int fieldX = px + PAD + LABEL_W;
        int fieldW = W - PAD - 8 - (fieldX - px);
        int fy     = py + TITLE_H + PAD;

        box = MultiLineEditBox.builder()
                .setX(fieldX).setY(fy)
                .setTextColor(0xFFD8D8D8)
                .setCursorColor(0xFFFFFFFF)
                .setShowBackground(true)
                .setShowDecorations(false)
                .build(font, fieldW, FIELD_H, Component.empty());
        box.setCharacterLimit(250);
        box.setLineLimit(8);
        box.setValue(DataStore.settings.deathMessageText == null ? "" : DataStore.settings.deathMessageText);
        box.setValueListener(s -> DataStore.settings.deathMessageText = s);
        addRenderableWidget(box);
    }

    private final OpenAnim openAnim = new OpenAnim();

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        g.fill(0, 0, width, height, 0x80000000);
        openAnim.push(g, px + W / 2f, py + panelH / 2f);

        GuiUtil.fillRounded(g, px - 1, py - 1, px + W + 1, py + panelH + 1, 11, C_BORDER);
        GuiUtil.fillRounded(g, px, py, px + W, py + panelH, 10, C_BG);

        GuiUtil.fillRoundedTop(g, px, py, px + W, py + TITLE_H, 10, C_TITLEBAR);
        int dy = py + TITLE_H / 2;
        drawCircle(g, px + 12, dy, 0xFFFF5F56);
        drawCircle(g, px + 26, dy, 0xFFFFBD2E);
        drawCircle(g, px + 40, dy, 0xFF27C93F);
        g.drawString(font, "// death message", px + 54, py + (TITLE_H - 8) / 2, ACC_ORANGE, false);

        int fy = py + TITLE_H + PAD;
        g.drawString(font, "*", px + PAD,      fy + (FIELD_H - 8) / 2, ACC_ORANGE, false);
        g.drawString(font, "Text", px + PAD + 10, fy + (FIELD_H - 8) / 2, ACC_KEY, false);

        // Hint line
        int hintY = fy + FIELD_H + PAD;
        g.drawString(font, "<name> = Ign Killed. Use Comma to separate messages",
            px + PAD + LABEL_W, hintY, C_HINT, false);

        // Exclude-own toggle row
        int togRowY = hintY + HINT_H + PAD;
        int togRowH = TOGGLE_ROW_H;
        int togTextY = togRowY + (togRowH - 8) / 2;
        boolean rowHov = mx >= px + PAD && mx < px + W - PAD && my >= togRowY && my < togRowY + togRowH;
        if (rowHov) g.fill(px + 2, togRowY, px + W - 2, togRowY + togRowH, 0xFF111111);
        g.drawString(font, "*", px + PAD, togTextY, ACC_ORANGE, false);
        g.drawString(font, "Ignore Own Death", px + PAD + 10, togTextY, ACC_KEY, false);

        boolean on = DataStore.settings.deathMessageExcludeOwn;
        String v   = on ? "ON" : "OFF";
        int togX   = px + PAD + LABEL_W + 64;
        int vx     = togX + (TOGGLE_W - font.width(v)) / 2;
        boolean togHov = mx >= togX && mx < togX + TOGGLE_W && my >= togRowY && my < togRowY + togRowH;
        g.drawString(font, v, vx, togTextY, on ? C_VAL_ON : C_VAL_OFF, false);
        if (togHov) g.fill(togX, togRowY + togRowH - 2, togX + TOGGLE_W, togRowY + togRowH - 1, ACC_ORANGE);

        // Done button
        int btnY = py + panelH - PAD - BTN_H;
        int btnW = W - 2 * PAD;
        drawButton(g, px + PAD, btnY, btnW, BTN_H, "Done", mx, my);

        openAnim.pop(g);
        super.render(g, mx, my, delta);
    }

    private void drawButton(GuiGraphics g, int x, int y, int w, int h, String txt, int mx, int my) {
        boolean hov = mx >= x && mx < x + w && my >= y && my < y + h;
        g.fill(x, y, x + w, y + h, hov ? 0xFF1A1A1A : 0xFF111111);
        g.renderOutline(x, y, w, h, hov ? ACC_ORANGE : C_BORDER);
        int tw = font.width(txt);
        g.drawString(font, txt, x + (w - tw) / 2, y + (h - 8) / 2, hov ? ACC_ORANGE : C_VAL_ON, false);
    }

    private static void drawCircle(GuiGraphics g, int cx, int cy, int color) {
        g.fill(cx - 2, cy - 1, cx + 3, cy + 2, color);
        g.fill(cx - 1, cy - 2, cx + 2, cy + 3, color);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        int mx = (int) event.x(), my = (int) event.y();
        if (event.button() == 0) {
            // Traffic light close
            int dy = py + TITLE_H / 2;
            if (my >= dy - 4 && my <= dy + 4 && mx >= px + 8 && mx <= px + 17) { onClose(); return true; }
            // Click outside panel → close
            if (mx < px || mx >= px + W || my < py || my >= py + panelH) { onClose(); return true; }

            // Exclude-own toggle hit-test
            int fy = py + TITLE_H + PAD;
            int hintY = fy + FIELD_H + PAD;
            int togRowY = hintY + HINT_H + PAD;
            int togX = px + PAD + LABEL_W + 64;
            if (mx >= togX && mx < togX + TOGGLE_W && my >= togRowY && my < togRowY + TOGGLE_ROW_H) {
                DataStore.settings.deathMessageExcludeOwn = !DataStore.settings.deathMessageExcludeOwn;
                DataStore.saveSettings();
                return true;
            }

            // Done button
            int btnY = py + panelH - PAD - BTN_H;
            int btnW = W - 2 * PAD;
            if (mx >= px + PAD && mx < px + PAD + btnW && my >= btnY && my < btnY + BTN_H) {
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
