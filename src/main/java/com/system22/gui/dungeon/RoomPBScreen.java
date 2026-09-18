package com.system22.gui.dungeon;

import com.system22.data.DataStore;
import com.system22.feature.dungeon.tracker.TrackerSplits;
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
import java.util.Locale;

public class RoomPBScreen extends Screen {

    private static final int C_BG       = 0xFF0D0D0D;
    private static final int C_BORDER   = 0xFF1C1C1C;
    private static final int C_TITLEBAR = 0xFF141414;
    private static final int C_VAL_ON   = 0xFFD8D8D8;
    private static final int C_DIM      = 0xFF555555;

    private static final int ACC       = 0xFF5DA9FF;
    private static final int ACC_REAL  = 0xFF4AF068;
    private static final int ACC_TICK  = 0xFFAAAAAA;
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
    private static final int SEARCH_H       = 16;
    private static final int RESET_BTN_W    = 64;
    private static final int TIME_COL_W     = 60;

    private final Screen parent;
    private int px, py, panelH;
    private int scroll = 0;
    private List<String> rows = new ArrayList<>();
    private int maxScroll = 0;
    private boolean draggingScroll = false;
    private boolean resetArmed = false;

    private EditBox searchBox;
    private int searchY = -1;
    private int listTop = -1;

    public RoomPBScreen(Screen parent) {
        super(Component.literal("Room PBs"));
        this.parent = parent;
    }

    @Override public boolean isPauseScreen()    { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override
    protected void init() {
        recomputeLayout();
        searchBox = new EditBox(font, 0, 0, 10, 10, Component.empty());
        searchBox.setBordered(false);
        searchBox.setMaxLength(32);
        searchBox.setResponder(s -> scroll = 0);
        addWidget(searchBox);
    }

    private void recomputeLayout() {
        panelH = TITLE_H + PAD + SEARCH_H + PAD + ROW_H + VISIBLE_ROWS * ROW_H + PAD + BTN_H + PAD;
        px = (width  - W) / 2;
        py = (height - panelH) / 2;
    }

    private void refreshRows() {
        String q = searchBox == null ? "" : searchBox.getValue().strip().toLowerCase(Locale.ROOT);
        rows = new ArrayList<>();
        for (String name : DataStore.roomSecretPBs.keySet()) {
            if (name.toLowerCase(Locale.ROOT).contains(q)) rows.add(name);
        }
        rows.sort(String.CASE_INSENSITIVE_ORDER);
        maxScroll = Math.max(0, rows.size() - VISIBLE_ROWS);
        scroll = Math.max(0, Math.min(maxScroll, scroll));
    }

    private int xBtnX() { return px + W - PAD - (maxScroll > 0 ? 4 : 0) - X_BTN_W; }
    private int tickRight() { return xBtnX() - 12; }
    private int realRight() { return tickRight() - TIME_COL_W; }

    private final OpenAnim openAnim = new OpenAnim();

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        recomputeLayout();
        refreshRows();

        g.fill(0, 0, width, height, 0x80000000);
        openAnim.push(g, px + W / 2f, py + panelH / 2f);
        GuiUtil.drawPanelChrome(g, px, py, W, panelH, TITLE_H, C_BORDER, C_BG, C_TITLEBAR);
        int total = DataStore.roomSecretPBs.size();
        g.text(font, total == 0 ? "// Room PBs" : "// Room PBs (" + total + ")",
                px + 54, py + (TITLE_H - 8) / 2, 0xFF8BE9FD, false);

        searchY = py + TITLE_H + PAD;
        int boxX = px + PAD;
        int boxW = W - 2 * PAD - RESET_BTN_W - 6;
        boolean boxFocused = searchBox != null && searchBox.isFocused();
        g.fill(boxX, searchY, boxX + boxW, searchY + SEARCH_H, 0xFF111111);
        g.outline(boxX, searchY, boxW, SEARCH_H, boxFocused ? ACC : C_BORDER);
        if (searchBox != null) {
            searchBox.setX(boxX + 4);
            searchBox.setY(searchY + (SEARCH_H - 8) / 2);
            searchBox.setWidth(boxW - 8);
            searchBox.extractRenderState(g, mx, my, delta);
            if (searchBox.getValue().isEmpty() && !boxFocused) {
                g.text(font, "Search rooms...", boxX + 4, searchY + (SEARCH_H - 8) / 2, C_DIM, false);
            }
        }
        int rbX = boxX + boxW + 6;
        boolean resetHov = mx >= rbX && mx < rbX + RESET_BTN_W && my >= searchY && my < searchY + SEARCH_H;
        String resetLabel = resetArmed ? "Confirm?" : "Reset All";
        g.fill(rbX, searchY, rbX + RESET_BTN_W, searchY + SEARCH_H, resetHov ? 0xFF1A1A1A : 0xFF111111);
        g.outline(rbX, searchY, RESET_BTN_W, SEARCH_H, resetArmed || resetHov ? ACC_KICK : C_BORDER);
        g.text(font, resetLabel, rbX + (RESET_BTN_W - font.width(resetLabel)) / 2,
                searchY + (SEARCH_H - 8) / 2, resetArmed || resetHov ? ACC_KICK_H : C_VAL_ON, false);

        int headY = searchY + SEARCH_H + PAD + (ROW_H - 8) / 2;
        g.text(font, "Room", px + LABEL_X, headY, C_DIM, false);
        g.text(font, "Real", realRight() - font.width("Real"), headY, C_DIM, false);
        g.text(font, "Tick", tickRight() - font.width("Tick"), headY, C_DIM, false);

        listTop = searchY + SEARCH_H + PAD + ROW_H;
        int listH = VISIBLE_ROWS * ROW_H;

        g.enableScissor(px + 2, listTop, px + W - 2, listTop + listH);
        for (int i = 0; i < VISIBLE_ROWS; i++) {
            int idx = scroll + i;
            if (idx >= rows.size()) break;
            int ry = listTop + i * ROW_H;
            int textY = ry + (ROW_H - 8) / 2;

            String name = rows.get(idx);
            long[] pb = DataStore.roomSecretPBs.get(name);
            String real = TrackerSplits.fmt(pb[0]);
            String tick = TrackerSplits.fmt(pb[1]);

            boolean rowHov = mx >= px + 2 && mx < px + W - 2 && my >= ry && my < ry + ROW_H;
            if (rowHov) g.fill(px + 2, ry, px + W - 2, ry + ROW_H, 0xFF111111);

            g.text(font, "*",  px + PAD,     textY, ACC,      false);
            g.text(font, name, px + LABEL_X, textY, C_VAL_ON, false);
            g.text(font, real, realRight() - font.width(real), textY, ACC_REAL, false);
            g.text(font, tick, tickRight() - font.width(tick), textY, ACC_TICK, false);

            int bx = xBtnX();
            int by = ry + (ROW_H - 10) / 2;
            boolean xHov = mx >= bx && mx < bx + X_BTN_W && my >= ry && my < ry + ROW_H;
            g.outline(bx, by, X_BTN_W, 10, xHov ? ACC_KICK_H : ACC_KICK_D);
            g.text(font, "x", bx + (X_BTN_W - font.width("x")) / 2, by + 1,
                    xHov ? ACC_KICK_H : ACC_KICK, false);
        }
        g.disableScissor();

        if (rows.isEmpty()) {
            String hint = total == 0
                    ? "No room secrets PBs yet - clear every secret in a room yourself to set one"
                    : "No rooms match";
            g.text(font, hint, px + (W - font.width(hint)) / 2, listTop + (listH - 8) / 2, C_DIM, false);
        }

        if (maxScroll > 0) {
            int trX = px + W - PAD;
            int thumbH = Math.max(12, listH * VISIBLE_ROWS / rows.size());
            int thumbY = listTop + (listH - thumbH) * scroll / maxScroll;
            g.fill(trX, listTop, trX + 3, listTop + listH, 0xFF1A1A1A);
            g.fill(trX, thumbY,  trX + 3, thumbY + thumbH, 0xFF444444);
        }

        int btnY = py + panelH - PAD - BTN_H;
        GuiUtil.drawButton(g, font, px + PAD, btnY, W - 2 * PAD, BTN_H, "Done", mx, my, ACC, C_BORDER, C_VAL_ON);

        openAnim.pop(g);
        super.extractRenderState(g, mx, my, delta);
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

        boolean wasArmed = resetArmed;
        resetArmed = false;

        if (searchY > 0 && my >= searchY && my < searchY + SEARCH_H) {
            int boxX = px + PAD;
            int boxW = W - 2 * PAD - RESET_BTN_W - 6;
            int rbX  = boxX + boxW + 6;
            if (mx >= rbX && mx < rbX + RESET_BTN_W) {
                if (wasArmed) DataStore.clearRoomSecretPBs();
                else if (!DataStore.roomSecretPBs.isEmpty()) resetArmed = true;
                return true;
            }
            if (mx >= boxX && mx < boxX + boxW && searchBox != null) {
                searchBox.setFocused(true);
                setFocused(searchBox);
                return true;
            }
        }
        if (searchBox != null && searchBox.isFocused()) {
            searchBox.setFocused(false);
            if (getFocused() == searchBox) setFocused(null);
        }

        int listH = VISIBLE_ROWS * ROW_H;
        if (maxScroll > 0 && mx >= px + W - PAD && mx < px + W - PAD + 3
                && my >= listTop && my < listTop + listH) {
            draggingScroll = true;
            dragScrollTo(my);
            return true;
        }

        int bx = xBtnX();
        for (int i = 0; i < VISIBLE_ROWS; i++) {
            int idx = scroll + i;
            if (idx >= rows.size()) break;
            int ry = listTop + i * ROW_H;
            if (mx >= bx && mx < bx + X_BTN_W && my >= ry && my < ry + ROW_H) {
                DataStore.clearRoomSecretPB(rows.get(idx));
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
        if (searchBox != null && searchBox.isFocused()) {
            if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_ESCAPE) {
                searchBox.setFocused(false);
                if (getFocused() == searchBox) setFocused(null);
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
            scroll = Math.max(0, Math.min(maxScroll, scroll - GuiUtil.scrollSteps(sy)));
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
        Minecraft.getInstance().setScreen(parent);
    }
}
