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

/**
 * Auto-Kick list screen. Styled after GyroWandConfigScreen.
 */
public class AutoKickScreen extends Screen {

    private static final int C_BG       = 0xFF0D0D0D;
    private static final int C_BORDER   = 0xFF1C1C1C;
    private static final int C_TITLEBAR = 0xFF141414;
    private static final int C_VAL_ON   = 0xFFD8D8D8;

    private static final int ACC       = 0xFF5DA9FF;
    private static final int ACC_KEY   = 0xFF4AF068;
    private static final int ACC_KICK  = 0xFFFF5555;
    private static final int ACC_KICK_H= 0xFFFF8888;
    private static final int ACC_KICK_D= 0xFF552222;

    private static final int W              = 520;
    private static final int TITLE_H        = 22;
    private static final int PAD            = 10;
    private static final int ROW_H          = 18;
    private static final int LABEL_X        = 18;
    private static final int BTN_H          = 16;
    private static final int ITEMS_PER_PAGE = 12;
    private static final int X_BTN_W        = 18;

    private final Screen parent;
    private int px, py, panelH;
    private int page = 0;
    private List<String> pageUuids = new ArrayList<>();
    private int totalPages = 1;

    public AutoKickScreen(Screen parent) {
        super(Component.literal("Auto-Kick"));
        this.parent = parent;
    }

    @Override public boolean isPauseScreen()    { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override
    protected void init() {
        recomputeLayout();
    }

    private void recomputeLayout() {
        panelH = TITLE_H + PAD + ITEMS_PER_PAGE * ROW_H + PAD + BTN_H + PAD + BTN_H + PAD;
        px = (width  - W) / 2;
        py = (height - panelH) / 2;
    }

    private final OpenAnim openAnim = new OpenAnim();

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        recomputeLayout();

        // Snapshot list
        List<String> all = new ArrayList<>(DataStore.settings.kickList.keySet());
        totalPages = Math.max(1, (all.size() + ITEMS_PER_PAGE - 1) / ITEMS_PER_PAGE);
        page = Math.min(page, totalPages - 1);
        if (page < 0) page = 0;
        int from = page * ITEMS_PER_PAGE;
        int to   = Math.min(from + ITEMS_PER_PAGE, all.size());
        pageUuids = all.subList(from, to);

        // Dim + frame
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
        String title = "// auto-kick (" + all.size() + ")";
        g.drawString(font, title, px + 54, py + (TITLE_H - 8) / 2, ACC, false);

        // Rows
        int listTop = py + TITLE_H + PAD;
        for (int i = 0; i < ITEMS_PER_PAGE; i++) {
            int ry = listTop + i * ROW_H;
            int textY = ry + (ROW_H - 8) / 2;

            if (i < pageUuids.size()) {
                String uuid = pageUuids.get(i);
                String name = DataStore.settings.kickList.getOrDefault(uuid, uuid);

                boolean rowHov = mx >= px + 2 && mx < px + W - 2 && my >= ry && my < ry + ROW_H;
                if (rowHov) g.fill(px + 2, ry, px + W - 2, ry + ROW_H, 0xFF111111);

                g.drawString(font, "*",  px + PAD,     textY, ACC,     false);
                g.drawString(font, name, px + LABEL_X, textY, ACC_KEY, false);

                // [x] button on right
                int bx = px + W - PAD - X_BTN_W;
                int by = ry + (ROW_H - 10) / 2;
                boolean xHov = mx >= bx && mx < bx + X_BTN_W && my >= ry && my < ry + ROW_H;
                g.renderOutline(bx, by, X_BTN_W, 10, xHov ? ACC_KICK_H : ACC_KICK_D);
                int tw = font.width("x");
                g.drawString(font, "x", bx + (X_BTN_W - tw) / 2, by + 1,
                        xHov ? ACC_KICK_H : ACC_KICK, false);
            }
        }

        // Empty-state hint
        if (all.isEmpty()) {
            String hint = "list is empty — use /system22 autokick add <ign>";
            int hw = font.width(hint);
            g.drawString(font, hint, px + (W - hw) / 2,
                    listTop + (ITEMS_PER_PAGE * ROW_H - 8) / 2, 0xFF555555, false);
        }

        // Page nav row
        int navY = py + panelH - PAD - BTN_H - PAD - BTN_H;
        String pageStr = (page + 1) + " / " + totalPages;
        int psw = font.width(pageStr);

        boolean prevHov = page > 0
                && mx >= px + PAD && mx < px + PAD + 40
                && my >= navY && my < navY + BTN_H;
        boolean nextHov = page < totalPages - 1
                && mx >= px + W - PAD - 40 && mx < px + W - PAD
                && my >= navY && my < navY + BTN_H;

        drawNavButton(g, px + PAD,          navY, 40, BTN_H, "< prev", prevHov, page > 0);
        drawNavButton(g, px + W - PAD - 40, navY, 40, BTN_H, "next >", nextHov, page < totalPages - 1);
        g.drawString(font, pageStr, px + (W - psw) / 2, navY + (BTN_H - 8) / 2, C_VAL_ON, false);

        // Done button
        int btnY = py + panelH - PAD - BTN_H;
        drawButton(g, px + PAD, btnY, W - 2 * PAD, BTN_H, "Done", mx, my);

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

    private void drawNavButton(GuiGraphics g, int x, int y, int w, int h, String txt, boolean hov, boolean enabled) {
        g.fill(x, y, x + w, y + h, enabled && hov ? 0xFF1A1A1A : 0xFF111111);
        g.renderOutline(x, y, w, h, enabled ? (hov ? ACC : C_BORDER) : 0xFF222222);
        int tw = font.width(txt);
        int col = enabled ? (hov ? ACC : C_VAL_ON) : 0xFF444444;
        g.drawString(font, txt, x + (w - tw) / 2, y + (h - 8) / 2, col, false);
    }

    private static void drawCircle(GuiGraphics g, int cx, int cy, int color) {
        g.fill(cx - 2, cy - 1, cx + 3, cy + 2, color);
        g.fill(cx - 1, cy - 2, cx + 2, cy + 3, color);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        int mx = (int) event.x(), my = (int) event.y();
        if (event.button() != 0) return super.mouseClicked(event, isDoubleClick);

        // Traffic-light close (red circle)
        int dy = py + TITLE_H / 2;
        if (my >= dy - 4 && my <= dy + 4 && mx >= px + 8 && mx <= px + 17) {
            onClose(); return true;
        }
        // Click outside → close
        if (mx < px || mx >= px + W || my < py || my >= py + panelH) {
            onClose(); return true;
        }

        // Row [x] hits
        int listTop = py + TITLE_H + PAD;
        for (int i = 0; i < pageUuids.size(); i++) {
            int ry = listTop + i * ROW_H;
            int bx = px + W - PAD - X_BTN_W;
            if (mx >= bx && mx < bx + X_BTN_W && my >= ry && my < ry + ROW_H) {
                DataStore.settings.kickList.remove(pageUuids.get(i));
                DataStore.saveSettings();
                int remaining = DataStore.settings.kickList.size();
                int newTotal  = Math.max(1, (remaining + ITEMS_PER_PAGE - 1) / ITEMS_PER_PAGE);
                page = Math.min(page, newTotal - 1);
                return true;
            }
        }

        // Page nav
        int navY = py + panelH - PAD - BTN_H - PAD - BTN_H;
        if (my >= navY && my < navY + BTN_H) {
            if (mx >= px + PAD && mx < px + PAD + 40 && page > 0) {
                page--; return true;
            }
            if (mx >= px + W - PAD - 40 && mx < px + W - PAD && page < totalPages - 1) {
                page++; return true;
            }
        }

        // Done
        int btnY = py + panelH - PAD - BTN_H;
        if (my >= btnY && my < btnY + BTN_H && mx >= px + PAD && mx < px + W - PAD) {
            onClose(); return true;
        }

        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_ESCAPE || event.key() == GLFW.GLFW_KEY_ENTER) {
            onClose(); return true;
        }
        if (event.key() == GLFW.GLFW_KEY_LEFT  && page > 0)                { page--; return true; }
        if (event.key() == GLFW.GLFW_KEY_RIGHT && page < totalPages - 1)   { page++; return true; }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        DataStore.saveSettings();
        Minecraft.getInstance().setScreen(parent);
    }
}
