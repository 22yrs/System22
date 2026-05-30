package com.system22.gui;

import com.system22.data.DataStore;
import com.system22.feature.general.actionbar.ActionbarParser;
import com.system22.util.GuiUtil;
import com.system22.util.OpenAnim;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public class ActionbarParserConfigScreen extends Screen {

    private static final int C_BG       = 0xFF0D0D0D;
    private static final int C_BORDER   = 0xFF1C1C1C;
    private static final int C_TITLEBAR = 0xFF141414;
    private static final int C_VAL_ON   = 0xFFD8D8D8;
    private static final int C_VAL_OFF  = 0xFF3A1818;

    private static final int ACC      = 0xFF4AF068;
    private static final int ACC_KEY  = 0xFF8BE9FD;

    private static final int W        = 520;
    private static final int TITLE_H  = 22;
    private static final int PAD      = 10;
    private static final int ROW_H    = 20;
    private static final int LABEL_X  = 18;
    private static final int HIDE_X   = 250;
    private static final int CUST_X   = 380;
    private static final int VAL_W    = 110;
    private static final int BTN_H    = 16;

    private final Screen parent;
    private int px, py, panelH;

    private static final class HideRow {
        final String label;
        final BooleanSupplier get;
        final Consumer<Boolean> set;
        HideRow(String label, BooleanSupplier get, Consumer<Boolean> set) {
            this.label = label; this.get = get; this.set = set;
        }
    }

    private final HideRow[] extraRows = {
        new HideRow("Absorption Hearts",
            () -> DataStore.settings.hideAbsorption, v -> DataStore.settings.hideAbsorption = v),
        new HideRow("XP Bar",
            () -> DataStore.settings.hideXpBar, v -> DataStore.settings.hideXpBar = v)
    };

    public ActionbarParserConfigScreen(Screen parent) {
        super(Component.literal("Actionbar Customizer"));
        this.parent = parent;
    }

    @Override public boolean isPauseScreen()    { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override
    protected void init() { recomputeLayout(); }

    private void recomputeLayout() {
        int rows = ActionbarParser.STATS.size() + extraRows.length;
        panelH = TITLE_H + PAD + 12  + rows * ROW_H + PAD + BTN_H + PAD + BTN_H + PAD;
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

        GuiUtil.fillRoundedTop(g, px, py, px + W, py + TITLE_H, 10, C_TITLEBAR);
        int dy = py + TITLE_H / 2;
        drawCircle(g, px + 12, dy, 0xFFFF5F56);
        drawCircle(g, px + 26, dy, 0xFFFFBD2E);
        drawCircle(g, px + 40, dy, 0xFF27C93F);
        g.drawString(font, "// Actionbar Customizer", px + 54, py + (TITLE_H - 8) / 2, ACC, false);

        int headerY = py + TITLE_H + PAD;
        g.drawString(font, "Hide",
                px + HIDE_X + (VAL_W - font.width("Hide")) / 2, headerY, 0xFF666666, false);
        g.drawString(font, "Custom HUD",
                px + CUST_X + (VAL_W - font.width("Custom HUD")) / 2, headerY, 0xFF666666, false);

        int startY = headerY + 12;
        var stats = ActionbarParser.STATS;
        for (int i = 0; i < stats.size(); i++) {
            var st  = stats.get(i);
            int ry  = startY + i * ROW_H;
            int textY = ry + (ROW_H - 8) / 2;

            boolean rowHov = mx >= px + 2 && mx < px + W - 2 && my >= ry && my < ry + ROW_H;
            if (rowHov) g.fill(px + 2, ry, px + W - 2, ry + ROW_H, 0xFF111111);

            g.drawString(font, "*",      px + PAD,     textY, ACC,     false);
            g.drawString(font, st.label, px + LABEL_X, textY, ACC_KEY, false);

            boolean h  = st.isHide();
            String  hs = h ? "ON" : "OFF";
            int     hx = px + HIDE_X + (VAL_W - font.width(hs)) / 2;
            boolean hHov = mx >= px + HIDE_X && mx < px + HIDE_X + VAL_W && my >= ry && my < ry + ROW_H;
            g.drawString(font, hs, hx, textY, h ? C_VAL_ON : C_VAL_OFF, false);
            if (hHov) g.fill(px + HIDE_X, ry + ROW_H - 2, px + HIDE_X + VAL_W, ry + ROW_H - 1, ACC);

            if (!st.id.equals("secrets")) {
                boolean c  = st.isCustom();
                String  cs = c ? "ON" : "OFF";
                int     cx = px + CUST_X + (VAL_W - font.width(cs)) / 2;
                boolean cHov = mx >= px + CUST_X && mx < px + CUST_X + VAL_W && my >= ry && my < ry + ROW_H;
                g.drawString(font, cs, cx, textY, c ? C_VAL_ON : C_VAL_OFF, false);
                if (cHov) g.fill(px + CUST_X, ry + ROW_H - 2, px + CUST_X + VAL_W, ry + ROW_H - 1, ACC);
            }
        }

        for (int i = 0; i < extraRows.length; i++) {
            var row = extraRows[i];
            int ry  = startY + (stats.size() + i) * ROW_H;
            int textY = ry + (ROW_H - 8) / 2;

            boolean rowHov = mx >= px + 2 && mx < px + W - 2 && my >= ry && my < ry + ROW_H;
            if (rowHov) g.fill(px + 2, ry, px + W - 2, ry + ROW_H, 0xFF111111);

            g.drawString(font, "*",       px + PAD,     textY, ACC,     false);
            g.drawString(font, row.label, px + LABEL_X, textY, ACC_KEY, false);

            boolean h  = row.get.getAsBoolean();
            String  hs = h ? "ON" : "OFF";
            int     hx = px + HIDE_X + (VAL_W - font.width(hs)) / 2;
            boolean hHov = mx >= px + HIDE_X && mx < px + HIDE_X + VAL_W && my >= ry && my < ry + ROW_H;
            g.drawString(font, hs, hx, textY, h ? C_VAL_ON : C_VAL_OFF, false);
            if (hHov) g.fill(px + HIDE_X, ry + ROW_H - 2, px + HIDE_X + VAL_W, ry + ROW_H - 1, ACC);
        }

        int doneY = py + panelH - PAD - BTN_H;
        int hudY  = doneY - PAD - BTN_H;
        drawButton(g, px + PAD, hudY,  W - 2 * PAD, BTN_H, "HUD Editor", mx, my);
        drawButton(g, px + PAD, doneY, W - 2 * PAD, BTN_H, "Done",       mx, my);
        openAnim.pop(g);
        super.render(g, mx, my, delta);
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

            int startY = py + TITLE_H + PAD + 12;
            var stats = ActionbarParser.STATS;
            for (int i = 0; i < stats.size(); i++) {
                int ry = startY + i * ROW_H;
                if (my < ry || my >= ry + ROW_H) continue;
                var st = stats.get(i);
                if (mx >= px + HIDE_X && mx < px + HIDE_X + VAL_W) {
                    st.setHide(!st.isHide());
                    DataStore.saveSettings();
                    return true;
                }
                if (!st.id.equals("secrets") && mx >= px + CUST_X && mx < px + CUST_X + VAL_W) {
                    st.setCustom(!st.isCustom());
                    DataStore.saveSettings();
                    return true;
                }
            }

            for (int i = 0; i < extraRows.length; i++) {
                int ry = startY + (stats.size() + i) * ROW_H;
                if (my < ry || my >= ry + ROW_H) continue;
                var row = extraRows[i];
                if (mx >= px + HIDE_X && mx < px + HIDE_X + VAL_W) {
                    row.set.accept(!row.get.getAsBoolean());
                    DataStore.saveSettings();
                    return true;
                }
            }

            int doneY = py + panelH - PAD - BTN_H;
            int hudY  = doneY - PAD - BTN_H;
            if (mx >= px + PAD && mx < px + W - PAD) {
                if (my >= hudY && my < hudY + BTN_H) {
                    Minecraft.getInstance().setScreen(new HudEditScreen(this));
                    return true;
                }
                if (my >= doneY && my < doneY + BTN_H) { onClose(); return true; }
            }
        }
        return super.mouseClicked(event, isDoubleClick);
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
