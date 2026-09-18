package com.system22.gui.misc;

import com.system22.data.DataStore;
import com.system22.feature.misc.ChatFilters;
import com.system22.util.GuiUtil;
import com.system22.util.OpenAnim;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class ChatFiltersScreen extends Screen {

    private static final int C_BG       = 0xFF0D0D0D;
    private static final int C_BORDER   = 0xFF1C1C1C;
    private static final int C_TITLEBAR = 0xFF141414;
    private static final int C_VAL_ON   = 0xFFD8D8D8;

    private static final int ACC        = 0xFF5DA9FF;
    private static final int ACC_LINK_H = 0xFF8BE9FD;
    private static final int ACC_KEY    = 0xFF4AF068;
    private static final int ACC_X      = 0xFFFF5555;
    private static final int ACC_X_H    = 0xFFFF8888;
    private static final int ACC_X_D    = 0xFF552222;
    private static final int ACC_ADD_H  = 0xFF8AF5A0;
    private static final int ACC_ADD_D  = 0xFF1E4A28;

    private static final String INFO = "Regex for the whole message. Brackets need \\ like \\[NPC\\]. Test at ";
    private static final String LINK = "regex101.com";
    private static final String URL  = "https://regex101.com";

    private static final int W            = 520;
    private static final int TITLE_H      = 22;
    private static final int PAD          = 10;
    private static final int ROW_H        = 18;
    private static final int BOX_H        = 14;
    private static final int BTN_H        = 16;
    private static final int MARGIN       = 16;
    private static final int X_BTN_W      = 18;
    private static final int ADD_BTN_W    = 64;
    private static final int SEARCH_W     = 160;
    private static final int CHROME_H     = TITLE_H + PAD + BTN_H + PAD + PAD + BTN_H + PAD;

    private final Screen parent;
    private final List<EditBox> rows = new ArrayList<>();
    private final List<EditBox> view = new ArrayList<>();
    private final Set<EditBox> invalid = new HashSet<>();
    private final OpenAnim openAnim = new OpenAnim();
    private final EditBox search;
    private int px, py, topY, listTop, visibleRows, listH, panelH;
    private int scroll = 0;
    private boolean draggingScroll = false;

    public ChatFiltersScreen(Screen parent) {
        super(Component.literal("Chat Filters"));
        this.parent = parent;
        for (String f : ChatFilters.get()) addRow(rows.size(), f);
        view.addAll(rows);
        search = new EditBox(font, 0, 0, SEARCH_W - 8, 8, Component.empty());
        search.setBordered(false);
        search.setMaxLength(64);
        search.setHint(Component.literal("search filters..."));
        search.setResponder(s -> refreshView());
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    protected void init() {
        visibleRows = Math.max(4, (height - 2 * MARGIN - CHROME_H) / ROW_H);
        listH = visibleRows * ROW_H;
        panelH = CHROME_H + listH;
        px = (width - W) / 2;
        py = (height - panelH) / 2;
        topY = py + TITLE_H + PAD;
        listTop = topY + BTN_H + PAD;
    }

    private EditBox addRow(int index, String value) {
        EditBox box = new EditBox(font, 0, 0, 10, 8, Component.empty());
        box.setBordered(false);
        box.setMaxLength(1024);
        box.setResponder(s -> {
            if (ChatFilters.isValid(s)) invalid.remove(box);
            else invalid.add(box);
        });
        box.setValue(value);
        box.moveCursorToStart(false);
        rows.add(index, box);
        return box;
    }

    private void refreshView() {
        view.clear();
        String q = search.getValue().toLowerCase(Locale.ROOT);
        for (EditBox box : rows) if (box.getValue().toLowerCase(Locale.ROOT).contains(q)) view.add(box);
        scroll = 0;
    }

    @Override
    public void setFocused(GuiEventListener focused) {
        if (getFocused() instanceof EditBox old && old != focused) old.moveCursorToStart(false);
        super.setFocused(focused);
    }

    private int maxScroll() { return Math.max(0, view.size() - visibleRows); }
    private int linkX()     { return px + PAD + font.width(INFO); }
    private int addX()      { return px + W - PAD - ADD_BTN_W; }
    private int searchX()   { return px + W - PAD - SEARCH_W; }
    private int searchY()   { return py + (TITLE_H - BOX_H) / 2; }
    private int xBtnX()     { return px + W - PAD - (maxScroll() > 0 ? 4 : 0) - X_BTN_W; }
    private int plusBtnX()  { return xBtnX() - 4 - X_BTN_W; }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        scroll = Math.max(0, Math.min(maxScroll(), scroll));
        boolean searching = !search.getValue().isEmpty();

        g.fill(0, 0, width, height, 0x80000000);
        openAnim.push(g, px + W / 2f, py + panelH / 2f);
        GuiUtil.drawPanelChrome(g, px, py, W, panelH, TITLE_H, C_BORDER, C_BG, C_TITLEBAR);
        String title = (searching ? "// Chat Filters (" + view.size() + "/" + rows.size() + ")"
                : rows.isEmpty() ? "// Chat Filters" : "// Chat Filters (" + rows.size() + ")")
                + " | " + String.format(Locale.US, "%,d", DataStore.chatFiltersDeleted);
        g.text(font, title, px + 54, py + (TITLE_H - 8) / 2, 0xFF8BE9FD, false);

        int sx = searchX(), sy = searchY();
        g.fill(sx, sy, sx + SEARCH_W, sy + BOX_H, 0xFF111111);
        g.outline(sx, sy, SEARCH_W, BOX_H, search.isFocused() ? ACC : C_BORDER);
        search.setX(sx + 4);
        search.setY(sy + (BOX_H - 8) / 2);
        search.extractRenderState(g, mx, my, delta);

        int infoY = topY + (BTN_H - 8) / 2;
        g.text(font, INFO, px + PAD, infoY, 0xFF777777, false);
        int lx = linkX(), lw = font.width(LINK);
        int linkColor = mx >= lx && mx < lx + lw && my >= topY && my < topY + BTN_H ? ACC_LINK_H : ACC;
        g.text(font, LINK, lx, infoY, linkColor, false);
        g.fill(lx, infoY + 9, lx + lw, infoY + 10, linkColor);
        GuiUtil.drawButton(g, font, addX(), topY, ADD_BTN_W, BTN_H, "Add Filter", mx, my, ACC_KEY, C_BORDER, C_VAL_ON);

        int bx = xBtnX(), pbx = plusBtnX();
        int boxX = px + PAD, boxW = pbx - 6 - boxX;
        int end = Math.min(view.size(), scroll + visibleRows);
        g.enableScissor(px + 2, listTop, px + W - 2, listTop + listH);
        for (int vi = scroll; vi < end; vi++) {
            EditBox box = view.get(vi);
            int ry = listTop + (vi - scroll) * ROW_H;
            int by = ry + (ROW_H - BOX_H) / 2;
            g.fill(boxX, by, boxX + boxW, by + BOX_H, 0xFF111111);
            g.outline(boxX, by, boxW, BOX_H, invalid.contains(box) ? ACC_X : box.isFocused() ? ACC : C_BORDER);
            box.setX(boxX + 4);
            box.setY(by + (BOX_H - 8) / 2);
            box.setWidth(boxW - 8);
            box.extractRenderState(g, mx, my, delta);

            int xy = ry + (ROW_H - 10) / 2;
            boolean pHov = mx >= pbx && mx < pbx + X_BTN_W && my >= ry && my < ry + ROW_H;
            g.outline(pbx, xy, X_BTN_W, 10, pHov ? ACC_ADD_H : ACC_ADD_D);
            g.text(font, "+", pbx + (X_BTN_W - font.width("+")) / 2, xy + 1, pHov ? ACC_ADD_H : ACC_KEY, false);
            boolean xHov = mx >= bx && mx < bx + X_BTN_W && my >= ry && my < ry + ROW_H;
            g.outline(bx, xy, X_BTN_W, 10, xHov ? ACC_X_H : ACC_X_D);
            g.text(font, "x", bx + (X_BTN_W - font.width("x")) / 2, xy + 1, xHov ? ACC_X_H : ACC_X, false);
        }
        g.disableScissor();

        if (view.isEmpty()) {
            String hint = rows.isEmpty() ? "Click Add Filter to add one" : "No filters match your search";
            g.text(font, hint, px + (W - font.width(hint)) / 2, listTop + (listH - 8) / 2, 0xFF555555, false);
        }

        int max = maxScroll();
        if (max > 0) {
            int trX = px + W - PAD;
            int thumbH = Math.max(12, listH * visibleRows / view.size());
            int thumbY = listTop + (listH - thumbH) * scroll / max;
            g.fill(trX, listTop, trX + 3, listTop + listH, 0xFF1A1A1A);
            g.fill(trX, thumbY,  trX + 3, thumbY + thumbH, 0xFF444444);
        }

        GuiUtil.drawButton(g, font, px + PAD, py + panelH - PAD - BTN_H, W - 2 * PAD, BTN_H, "Done", mx, my, ACC, C_BORDER, C_VAL_ON);

        openAnim.pop(g);
        super.extractRenderState(g, mx, my, delta);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        if (event.button() != 0) return super.mouseClicked(event, isDoubleClick);
        int mx = (int) event.x(), my = (int) event.y();

        int dy = py + TITLE_H / 2;
        if (my >= dy - 4 && my <= dy + 4 && mx >= px + 8 && mx <= px + 17) {
            onClose(); return true;
        }
        if (mx < px || mx >= px + W || my < py || my >= py + panelH) {
            onClose(); return true;
        }

        int sx = searchX(), sy = searchY();
        if (mx >= sx && mx < sx + SEARCH_W && my >= sy && my < sy + BOX_H) {
            setFocused(search);
            search.onClick(event, isDoubleClick);
            setDragging(true);
            return true;
        }

        if (my >= topY && my < topY + BTN_H) {
            int lx = linkX();
            if (mx >= lx && mx < lx + font.width(LINK)) {
                ConfirmLinkScreen.confirmLinkNow(this, URL);
                return true;
            }
            if (mx >= addX() && mx < addX() + ADD_BTN_W) {
                EditBox box = addRow(view.isEmpty() ? rows.size() : rows.indexOf(view.getLast()) + 1, "");
                view.add(box);
                setFocused(box);
                scroll = maxScroll();
                return true;
            }
        }

        int max = maxScroll();
        if (max > 0 && mx >= px + W - PAD && mx < px + W - PAD + 3 && my >= listTop && my < listTop + listH) {
            draggingScroll = true;
            dragScrollTo(my);
            return true;
        }

        if (my >= listTop && my < listTop + listH) {
            int vi = scroll + (my - listTop) / ROW_H;
            int bx = xBtnX(), pbx = plusBtnX();
            if (vi < view.size()) {
                if (mx >= pbx && mx < pbx + X_BTN_W) {
                    EditBox box = addRow(rows.indexOf(view.get(vi)) + 1, "");
                    view.add(vi + 1, box);
                    setFocused(box);
                    if (vi + 1 >= scroll + visibleRows) scroll = vi + 2 - visibleRows;
                    return true;
                }
                if (mx >= bx && mx < bx + X_BTN_W) {
                    EditBox removed = view.remove(vi);
                    rows.remove(removed);
                    invalid.remove(removed);
                    if (getFocused() == removed) setFocused(null);
                    return true;
                }
                if (mx >= px + PAD && mx < pbx - 6) {
                    EditBox box = view.get(vi);
                    setFocused(box);
                    box.onClick(event, isDoubleClick);
                    setDragging(true);
                    return true;
                }
            }
        }
        setFocused(null);

        int btnY = py + panelH - PAD - BTN_H;
        if (my >= btnY && my < btnY + BTN_H && mx >= px + PAD && mx < px + W - PAD) {
            onClose(); return true;
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (getFocused() instanceof EditBox box) {
            if (event.key() == GLFW.GLFW_KEY_ESCAPE || event.key() == GLFW.GLFW_KEY_ENTER) {
                setFocused(null);
                return true;
            }
            return box.keyPressed(event);
        }
        if (event.key() == GLFW.GLFW_KEY_ESCAPE) { onClose(); return true; }
        if (event.key() == GLFW.GLFW_KEY_UP   && scroll > 0)           { scroll--; return true; }
        if (event.key() == GLFW.GLFW_KEY_DOWN && scroll < maxScroll()) { scroll++; return true; }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        scroll = Math.max(0, Math.min(maxScroll(), scroll - (int) Math.signum(sy) * 3));
        return true;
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
        int max = maxScroll();
        if (max <= 0) return;
        double frac = (my - listTop) / (double) listH;
        scroll = (int) Math.max(0, Math.min(max, Math.round(frac * max)));
    }

    @Override
    public void removed() {
        List<String> out = new ArrayList<>(rows.size());
        for (EditBox box : rows) if (!box.getValue().isEmpty()) out.add(box.getValue());
        ChatFilters.set(out);
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(parent);
    }
}
