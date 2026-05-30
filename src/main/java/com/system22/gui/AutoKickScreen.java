package com.system22.gui;

import com.system22.data.DataStore;
import com.system22.feature.dungeon.AutoKick;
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

import java.util.ArrayList;
import java.util.List;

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
    private static final int VISIBLE_ROWS   = 12;
    private static final int X_BTN_W        = 18;
    private static final int ADD_H          = 16;
    private static final int ADD_BTN_W      = 46;

    private final Screen parent;
    private int px, py, panelH;
    private int scroll = 0;
    private List<String> allUuids = new ArrayList<>();
    private int maxScroll = 0;
    private boolean draggingScroll = false;

    private EditBox addBox;
    private int addBarY = -1;
    private int listTop = -1;

    public AutoKickScreen(Screen parent) {
        super(Component.literal("Auto-Kick"));
        this.parent = parent;
    }

    @Override public boolean isPauseScreen()    { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override
    protected void init() {
        recomputeLayout();
        addBox = new EditBox(font, 0, 0, 10, 10, Component.empty());
        addBox.setBordered(false);
        addBox.setMaxLength(16);
        addWidget(addBox);
    }

    private void submitAdd() {
        if (addBox == null) return;
        String ign = addBox.getValue().strip();
        if (!ign.isEmpty()) {
            AutoKick.addPlayer(ign.split("\\s+")[0]);
            addBox.setValue("");
        }
        addBox.setFocused(false);
        if (getFocused() == addBox) setFocused(null);
    }

    private void recomputeLayout() {
        panelH = TITLE_H + PAD + ADD_H + PAD + VISIBLE_ROWS * ROW_H + PAD + BTN_H + PAD;
        px = (width  - W) / 2;
        py = (height - panelH) / 2;
    }

    private final OpenAnim openAnim = new OpenAnim();

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        recomputeLayout();

        allUuids = new ArrayList<>(DataStore.settings.kickList.keySet());
        maxScroll = Math.max(0, allUuids.size() - VISIBLE_ROWS);
        scroll = Math.max(0, Math.min(maxScroll, scroll));

        g.fill(0, 0, width, height, 0x80000000);
        openAnim.push(g, px + W / 2f, py + panelH / 2f);
        GuiUtil.fillRounded(g, px - 1, py - 1, px + W + 1, py + panelH + 1, 11, C_BORDER);
        GuiUtil.fillRounded(g, px, py, px + W, py + panelH, 10, C_BG);

        GuiUtil.fillRoundedTop(g, px, py, px + W, py + TITLE_H, 10, C_TITLEBAR);
        int dy = py + TITLE_H / 2;
        drawCircle(g, px + 12, dy, 0xFFFF5F56);
        drawCircle(g, px + 26, dy, 0xFFFFBD2E);
        drawCircle(g, px + 40, dy, 0xFF27C93F);
        String title = allUuids.isEmpty() ? "// Auto Kick" : "// Auto Kick (" + allUuids.size() + ")";
        g.drawString(font, title, px + 54, py + (TITLE_H - 8) / 2, 0xFF8BE9FD, false);

        addBarY = py + TITLE_H + PAD;
        int boxX = px + PAD;
        int boxW = W - 2 * PAD - ADD_BTN_W - 6;
        boolean boxFocused = addBox != null && addBox.isFocused();
        g.fill(boxX, addBarY, boxX + boxW, addBarY + ADD_H, 0xFF111111);
        g.renderOutline(boxX, addBarY, boxW, ADD_H, boxFocused ? ACC : C_BORDER);
        if (addBox != null) {
            addBox.setX(boxX + 4);
            addBox.setY(addBarY + (ADD_H - 8) / 2);
            addBox.setWidth(boxW - 8);
            addBox.render(g, mx, my, delta);
            if (addBox.getValue().isEmpty() && !boxFocused) {
                g.drawString(font, "Enter IGN to add...", boxX + 4,
                        addBarY + (ADD_H - 8) / 2, 0xFF555555, false);
            }
        }
        int abX = boxX + boxW + 6;
        boolean addHov = mx >= abX && mx < abX + ADD_BTN_W && my >= addBarY && my < addBarY + ADD_H;
        g.fill(abX, addBarY, abX + ADD_BTN_W, addBarY + ADD_H, addHov ? 0xFF1A1A1A : 0xFF111111);
        g.renderOutline(abX, addBarY, ADD_BTN_W, ADD_H, addHov ? ACC_KEY : C_BORDER);
        int atw = font.width("Add");
        g.drawString(font, "Add", abX + (ADD_BTN_W - atw) / 2,
                addBarY + (ADD_H - 8) / 2, addHov ? ACC_KEY : C_VAL_ON, false);

        listTop = addBarY + ADD_H + PAD;
        int listH = VISIBLE_ROWS * ROW_H;
        boolean hasBar = maxScroll > 0;
        int xBtnRight = px + W - PAD - (hasBar ? 4 : 0);

        g.enableScissor(px + 2, listTop, px + W - 2, listTop + listH);
        for (int i = 0; i < VISIBLE_ROWS; i++) {
            int idx = scroll + i;
            if (idx >= allUuids.size()) break;
            int ry = listTop + i * ROW_H;
            int textY = ry + (ROW_H - 8) / 2;

            String uuid = allUuids.get(idx);
            String name = DataStore.settings.kickList.getOrDefault(uuid, uuid);

            boolean rowHov = mx >= px + 2 && mx < px + W - 2 && my >= ry && my < ry + ROW_H;
            if (rowHov) g.fill(px + 2, ry, px + W - 2, ry + ROW_H, 0xFF111111);

            g.drawString(font, "*",  px + PAD,     textY, ACC,     false);
            g.drawString(font, name, px + LABEL_X, textY, ACC_KEY, false);

            int bx = xBtnRight - X_BTN_W;
            int by = ry + (ROW_H - 10) / 2;
            boolean xHov = mx >= bx && mx < bx + X_BTN_W && my >= ry && my < ry + ROW_H;
            g.renderOutline(bx, by, X_BTN_W, 10, xHov ? ACC_KICK_H : ACC_KICK_D);
            int tw = font.width("x");
            g.drawString(font, "x", bx + (X_BTN_W - tw) / 2, by + 1,
                    xHov ? ACC_KICK_H : ACC_KICK, false);
        }
        g.disableScissor();

        if (allUuids.isEmpty()) {
            String hint = "/autokick add <ign> to add players to the Auto Kick list";
            int hw = font.width(hint);
            g.drawString(font, hint, px + (W - hw) / 2,
                    listTop + (listH - 8) / 2, 0xFF555555, false);
        }

        if (hasBar) {
            int trX = px + W - PAD;
            int thumbH = Math.max(12, listH * VISIBLE_ROWS / allUuids.size());
            int thumbY = listTop + (listH - thumbH) * scroll / maxScroll;
            g.fill(trX, listTop, trX + 3, listTop + listH, 0xFF1A1A1A);
            g.fill(trX, thumbY,  trX + 3, thumbY + thumbH, 0xFF444444);
        }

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

    private static void drawCircle(GuiGraphics g, int cx, int cy, int color) {
        g.fill(cx - 2, cy - 1, cx + 3, cy + 2, color);
        g.fill(cx - 1, cy - 2, cx + 2, cy + 3, color);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        int mx = (int) event.x(), my = (int) event.y();
        if (event.button() != 0) return super.mouseClicked(event, isDoubleClick);

        int dy = py + TITLE_H / 2;
        if (my >= dy - 4 && my <= dy + 4 && mx >= px + 8 && mx <= px + 17) {
            onClose(); return true;
        }
        if (mx < px || mx >= px + W || my < py || my >= py + panelH) {
            onClose(); return true;
        }

        if (addBarY > 0 && my >= addBarY && my < addBarY + ADD_H) {
            int boxX = px + PAD;
            int boxW = W - 2 * PAD - ADD_BTN_W - 6;
            int abX  = boxX + boxW + 6;
            if (mx >= abX && mx < abX + ADD_BTN_W) {
                submitAdd(); return true;
            }
            if (mx >= boxX && mx < boxX + boxW && addBox != null) {
                addBox.setFocused(true);
                setFocused(addBox);
                return true;
            }
        }
        if (addBox != null && addBox.isFocused()) {
            addBox.setFocused(false);
            if (getFocused() == addBox) setFocused(null);
        }

        int listH = VISIBLE_ROWS * ROW_H;
        boolean hasBar = maxScroll > 0;
        if (hasBar && mx >= px + W - PAD && mx < px + W - PAD + 3
                && my >= listTop && my < listTop + listH) {
            draggingScroll = true;
            dragScrollTo(my);
            return true;
        }

        int xBtnRight = px + W - PAD - (hasBar ? 4 : 0);
        for (int i = 0; i < VISIBLE_ROWS; i++) {
            int idx = scroll + i;
            if (idx >= allUuids.size()) break;
            int ry = listTop + i * ROW_H;
            int bx = xBtnRight - X_BTN_W;
            if (mx >= bx && mx < bx + X_BTN_W && my >= ry && my < ry + ROW_H) {
                DataStore.settings.kickList.remove(allUuids.get(idx));
                DataStore.saveSettings();
                return true;
            }
        }

        int btnY = py + panelH - PAD - BTN_H;
        if (my >= btnY && my < btnY + BTN_H && mx >= px + PAD && mx < px + W - PAD) {
            onClose(); return true;
        }

        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (addBox != null && addBox.isFocused()) {
            if (event.key() == GLFW.GLFW_KEY_ENTER) { submitAdd(); return true; }
            if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
                addBox.setFocused(false);
                if (getFocused() == addBox) setFocused(null);
                return true;
            }
            return super.keyPressed(event);
        }
        if (event.key() == GLFW.GLFW_KEY_ESCAPE || event.key() == GLFW.GLFW_KEY_ENTER) {
            onClose(); return true;
        }
        if (event.key() == GLFW.GLFW_KEY_UP   && scroll > 0)         { scroll--; return true; }
        if (event.key() == GLFW.GLFW_KEY_DOWN && scroll < maxScroll) { scroll++; return true; }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (maxScroll > 0) {
            scroll = (int) Math.max(0, Math.min(maxScroll, scroll - sy));
            return true;
        }
        return super.mouseScrolled(mx, my, sx, sy);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        if (draggingScroll && event.button() == 0) {
            dragScrollTo((int) event.y());
            return true;
        }
        return super.mouseDragged(event, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (draggingScroll && event.button() == 0) {
            draggingScroll = false;
            return true;
        }
        return super.mouseReleased(event);
    }

    private void dragScrollTo(int my) {
        if (maxScroll <= 0) return;
        int listH = VISIBLE_ROWS * ROW_H;
        double frac = (my - listTop) / (double) listH;
        scroll = (int) Math.max(0, Math.min(maxScroll, Math.round(frac * maxScroll)));
    }

    @Override
    public void onClose() {
        DataStore.saveSettings();
        Minecraft.getInstance().setScreen(parent);
    }
}
