package com.system22.gui.dungeon;

import com.system22.data.DataStore;
import com.system22.feature.dungeon.croesus.CroesusPrices;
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
import java.util.Map;

public class CroesusScreen extends Screen {

    private static final int C_BG       = 0xFF0D0D0D;
    private static final int C_BORDER   = 0xFF1C1C1C;
    private static final int C_TITLEBAR = 0xFF141414;
    private static final int C_VAL_ON   = 0xFFD8D8D8;
    private static final int C_DIM      = 0xFF555555;
    private static final int C_INPUT    = 0xFF111111;

    private static final int ACC        = 0xFF5DA9FF;
    private static final int ACC_GOLD   = 0xFFFFD479;
    private static final int ACC_KICK   = 0xFFFF5555;
    private static final int ACC_KICK_H = 0xFFFF8888;

    private static final int W            = 520;
    private static final int TITLE_H      = 22;
    private static final int PAD          = 10;
    private static final int STAT_H       = 32;
    private static final int ROW_H        = 18;
    private static final int LABEL_X      = 18;
    private static final int BTN_H        = 16;
    private static final int VISIBLE_ROWS = 10;
    private static final int SEARCH_H     = 16;
    private static final int MODE_BTN_W   = 72;
    private static final int RESET_BTN_W  = 64;
    private static final int COUNT_W      = 56;
    private static final int VALUE_W      = 64;
    private static final int POP_W        = 230;
    private static final int POP_H        = 62;

    private static final String[] STAT_LABELS = { "total", "per run", "drops", "runs" };

    private record Row(String name, int count, double value, String countText, String valueText) {}

    private final Screen parent;
    private final OpenAnim openAnim = new OpenAnim();

    private int px, py, panelH, statY, searchY, listTop;
    private int scroll, maxScroll;
    private boolean resetArmed;

    private List<Row> rows = List.of();
    private String[] stats = { "0", "0", "0", "0" };
    private boolean dirty = true;
    private int pricesSeen = -1;

    private EditBox searchBox;
    private EditBox countBox;
    private boolean editRuns;
    private String editItem;

    public CroesusScreen(Screen parent) {
        super(Component.literal("Croesus Tracker"));
        this.parent = parent;
    }

    @Override public boolean isPauseScreen()    { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override
    protected void init() {
        CroesusPrices.refresh();
        editRuns = false;
        editItem = null;
        dirty = true;
        recomputeLayout();

        searchBox = new EditBox(font, 0, 0, 10, 10, Component.empty());
        searchBox.setBordered(false);
        searchBox.setMaxLength(32);
        searchBox.setResponder(s -> { scroll = 0; dirty = true; });
        addWidget(searchBox);

        countBox = new EditBox(font, 0, 0, 10, 10, Component.empty());
        countBox.setBordered(false);
        countBox.setMaxLength(9);
        countBox.setResponder(s -> {
            String digits = s.replaceAll("\\D", "");
            if (!digits.equals(s)) countBox.setValue(digits);
        });
        addWidget(countBox);
    }

    private void recomputeLayout() {
        panelH  = TITLE_H + PAD + STAT_H + PAD + SEARCH_H + PAD + ROW_H + VISIBLE_ROWS * ROW_H + PAD + BTN_H + PAD;
        px      = (width  - W) / 2;
        py      = (height - panelH) / 2;
        statY   = py + TITLE_H + PAD;
        searchY = statY + STAT_H + PAD;
        listTop = searchY + SEARCH_H + PAD + ROW_H;
    }

    private void rebuild() {
        dirty = false;
        pricesSeen = CroesusPrices.version();
        String q = searchBox == null ? "" : searchBox.getValue().strip().toLowerCase(Locale.ROOT);
        List<Row> out = new ArrayList<>();
        double total = 0;
        long drops = 0;
        for (Map.Entry<String, Integer> e : DataStore.croesusLoot.entrySet()) {
            double v = CroesusPrices.value(e.getKey()) * e.getValue();
            total += v;
            if (!e.getKey().endsWith(" Essence")) drops += e.getValue();
            if (!e.getKey().toLowerCase(Locale.ROOT).contains(q)) continue;
            out.add(new Row(e.getKey(), e.getValue(), v, String.valueOf(e.getValue()), v > 0 ? CroesusPrices.fmt(v) : "-"));
        }
        out.sort((a, b) -> Double.compare(b.value(), a.value()));
        rows = out;
        stats = new String[]{
            CroesusPrices.fmt(total),
            CroesusPrices.fmt(total / Math.max(1, DataStore.croesusRuns)),
            String.valueOf(drops),
            String.valueOf(DataStore.croesusRuns)
        };
        maxScroll = Math.max(0, rows.size() - VISIBLE_ROWS);
        scroll = Math.min(scroll, maxScroll);
    }

    private int statW()      { return (W - 2 * PAD - 3) / 4; }
    private int searchW()    { return W - 2 * PAD - MODE_BTN_W - RESET_BTN_W - 12; }
    private int valueRight() { return px + W - PAD - (maxScroll > 0 ? 6 : 0); }
    private int countRight() { return valueRight() - VALUE_W - 10; }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        recomputeLayout();
        if (dirty || CroesusPrices.version() != pricesSeen) rebuild();

        g.fill(0, 0, width, height, 0x80000000);
        openAnim.push(g, px + W / 2f, py + panelH / 2f);
        GuiUtil.drawPanelChrome(g, px, py, W, panelH, TITLE_H, C_BORDER, C_BG, C_TITLEBAR);
        g.text(font, "// Croesus Tracker", px + 54, py + (TITLE_H - 8) / 2, 0xFF8BE9FD, false);

        int hx = resetArmed ? -1 : mx, hy = resetArmed ? -1 : my;
        drawStats(g, hx, hy, delta);
        drawSearchRow(g, hx, hy, delta);
        drawList(g, hx, hy, delta);

        int btnY = py + panelH - PAD - BTN_H;
        GuiUtil.drawButton(g, font, px + PAD, btnY, W - 2 * PAD, BTN_H, "Done", hx, hy, ACC, C_BORDER, C_VAL_ON);

        if (resetArmed) drawResetPopup(g, mx, my);
        openAnim.pop(g);
        super.extractRenderState(g, mx, my, delta);
    }

    private void drawStats(GuiGraphicsExtractor g, int mx, int my, float delta) {
        int cw = statW();
        Minecraft mc = Minecraft.getInstance();
        g.fill(px + PAD, statY, px + W - PAD, statY + STAT_H, C_BORDER);
        for (int i = 0; i < 4; i++) {
            int cx = px + PAD + i * (cw + 1);
            boolean hov = i == 3 && mx >= cx && mx < cx + cw && my >= statY && my < statY + STAT_H;
            g.fill(cx, statY, cx + cw, statY + STAT_H, hov ? C_TITLEBAR : C_BG);
            g.text(font, STAT_LABELS[i], cx + 10, statY + 6, C_DIM, false);
            if (i == 3 && editRuns) {
                drawCountBox(g, cx + 10, statY + 18, cw - 20, mx, my, delta);
            } else {
                GuiUtil.drawScaled(g, mc, stats[i], cx + 10, statY + 17, 1.4f, i < 2 ? ACC_GOLD : C_VAL_ON, false);
            }
        }
    }

    private void drawSearchRow(GuiGraphicsExtractor g, int mx, int my, float delta) {
        int boxX = px + PAD;
        int boxW = searchW();
        boolean focused = searchBox.isFocused();
        g.fill(boxX, searchY, boxX + boxW, searchY + SEARCH_H, C_INPUT);
        g.outline(boxX, searchY, boxW, SEARCH_H, focused ? ACC : C_BORDER);
        searchBox.setX(boxX + 4);
        searchBox.setY(searchY + (SEARCH_H - 8) / 2);
        searchBox.setWidth(boxW - 8);
        searchBox.extractRenderState(g, mx, my, delta);
        if (searchBox.getValue().isEmpty() && !focused) {
            g.text(font, "Search drops...", boxX + 4, searchY + (SEARCH_H - 8) / 2, C_DIM, false);
        }

        int modeX = boxX + boxW + 6;
        String mode = CroesusPrices.MODES[Math.floorMod(DataStore.settings.croesusPriceMode, CroesusPrices.MODES.length)];
        GuiUtil.drawButton(g, font, modeX, searchY, MODE_BTN_W, SEARCH_H, mode, mx, my, ACC, C_BORDER, C_VAL_ON);

        int rbX = modeX + MODE_BTN_W + 6;
        boolean resetHov = mx >= rbX && mx < rbX + RESET_BTN_W && my >= searchY && my < searchY + SEARCH_H;
        String resetLabel = "Reset All";
        g.fill(rbX, searchY, rbX + RESET_BTN_W, searchY + SEARCH_H, resetHov ? 0xFF1A1A1A : C_INPUT);
        g.outline(rbX, searchY, RESET_BTN_W, SEARCH_H, resetArmed || resetHov ? ACC_KICK : C_BORDER);
        g.text(font, resetLabel, rbX + (RESET_BTN_W - font.width(resetLabel)) / 2,
                searchY + (SEARCH_H - 8) / 2, resetArmed || resetHov ? ACC_KICK_H : C_VAL_ON, false);
    }

    private int popX()    { return px + (W - POP_W) / 2; }
    private int popY()    { return py + (panelH - POP_H) / 2; }
    private int popBtnW() { return (POP_W - 30) / 2; }
    private int popBtnY() { return popY() + POP_H - BTN_H - 8; }

    private void drawResetPopup(GuiGraphicsExtractor g, int mx, int my) {
        int x = popX(), y = popY(), bw = popBtnW(), by = popBtnY();
        g.nextStratum();
        GuiUtil.fillRounded(g, px, py, px + W, py + panelH, 10, 0xA0000000);
        GuiUtil.fillRounded(g, x - 1, y - 1, x + POP_W + 1, y + POP_H + 1, 5, ACC_KICK);
        GuiUtil.fillRounded(g, x, y, x + POP_W, y + POP_H, 4, C_BG);
        String title = "Are you sure?";
        String sub   = "This wipes all Croesus loot and runs.";
        g.text(font, title, x + (POP_W - font.width(title)) / 2, y + 9,  C_VAL_ON, false);
        g.text(font, sub,   x + (POP_W - font.width(sub))   / 2, y + 21, C_DIM,    false);
        GuiUtil.drawButton(g, font, x + 10,      by, bw, BTN_H, "Cancel",  mx, my, ACC,      C_BORDER, C_VAL_ON);
        GuiUtil.drawButton(g, font, x + 20 + bw, by, bw, BTN_H, "Confirm", mx, my, ACC_KICK, ACC_KICK, ACC_KICK_H);
    }

    private void drawList(GuiGraphicsExtractor g, int mx, int my, float delta) {
        int vr = valueRight(), cr = countRight();
        int headY = listTop - ROW_H + (ROW_H - 8) / 2;
        g.text(font, "Item",  px + LABEL_X, headY, C_DIM, false);
        g.text(font, "Count", cr - font.width("Count"), headY, C_DIM, false);
        g.text(font, "Value", vr - font.width("Value"), headY, C_DIM, false);

        int listH = VISIBLE_ROWS * ROW_H;
        g.enableScissor(px + 2, listTop, px + W - 2, listTop + listH);
        for (int i = 0; i < VISIBLE_ROWS; i++) {
            int idx = scroll + i;
            if (idx >= rows.size()) break;
            Row r = rows.get(idx);
            int ry = listTop + i * ROW_H;
            int textY = ry + (ROW_H - 8) / 2;

            boolean rowHov = mx >= px + 2 && mx < px + W - 2 && my >= ry && my < ry + ROW_H;
            if (rowHov) g.fill(px + 2, ry, px + W - 2, ry + ROW_H, C_INPUT);

            g.text(font, "*",      px + PAD,     textY, ACC,      false);
            g.text(font, r.name(), px + LABEL_X, textY, C_VAL_ON, false);
            if (r.name().equals(editItem)) {
                drawCountBox(g, cr - COUNT_W + 6, textY, COUNT_W - 6, mx, my, delta);
            } else {
                boolean countHov = rowHov && mx >= cr - COUNT_W && mx < cr;
                g.text(font, r.countText(), cr - font.width(r.countText()), textY, countHov ? ACC : C_VAL_ON, false);
            }
            g.text(font, r.valueText(), vr - font.width(r.valueText()), textY, r.value() > 0 ? ACC_GOLD : C_DIM, false);
        }
        g.disableScissor();

        if (rows.isEmpty()) {
            String hint = DataStore.croesusLoot.isEmpty()
                    ? "Open a Croesus chest to start tracking loot"
                    : "No drops match";
            g.text(font, hint, px + (W - font.width(hint)) / 2, listTop + (listH - 8) / 2, C_DIM, false);
        }

        if (maxScroll > 0) {
            int trX = px + W - PAD;
            int thumbH = Math.max(12, listH * VISIBLE_ROWS / rows.size());
            int thumbY = listTop + (listH - thumbH) * scroll / maxScroll;
            g.fill(trX, listTop, trX + 3, listTop + listH, 0xFF1A1A1A);
            g.fill(trX, thumbY,  trX + 3, thumbY + thumbH, 0xFF444444);
        }
    }

    private void drawCountBox(GuiGraphicsExtractor g, int x, int y, int w, int mx, int my, float delta) {
        g.fill(x - 3, y - 3, x + w + 3, y + 11, C_INPUT);
        g.outline(x - 3, y - 3, w + 6, 14, ACC);
        countBox.setX(x);
        countBox.setY(y);
        countBox.setWidth(w);
        countBox.extractRenderState(g, mx, my, delta);
    }

    private boolean editing() {
        return editRuns || editItem != null;
    }

    private void startEdit(boolean runs, String item, int current) {
        editRuns = runs;
        editItem = item;
        countBox.setValue(String.valueOf(current));
        countBox.setFocused(true);
        setFocused(countBox);
    }

    private void commitEdit() {
        String v = countBox.getValue();
        int n = v.isEmpty() ? 0 : Integer.parseInt(v);
        if (editRuns) DataStore.croesusRuns = n;
        else if (n > 0) DataStore.croesusLoot.put(editItem, n);
        else DataStore.croesusLoot.remove(editItem);
        DataStore.saveCroesus();
        dirty = true;
        stopEdit();
    }

    private void stopEdit() {
        editRuns = false;
        editItem = null;
        countBox.setFocused(false);
        if (getFocused() == countBox) setFocused(null);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        int mx = (int) event.x(), my = (int) event.y();
        if (event.button() != 0) return super.mouseClicked(event, isDoubleClick);
        if (editing()) commitEdit();

        if (resetArmed) {
            resetArmed = false;
            int cx = popX() + 20 + popBtnW(), by = popBtnY();
            if (mx >= cx && mx < cx + popBtnW() && my >= by && my < by + BTN_H) {
                DataStore.croesusLoot.clear();
                DataStore.croesusRuns = 0;
                DataStore.saveCroesus();
                dirty = true;
            }
            return true;
        }

        int dy = py + TITLE_H / 2;
        if (my >= dy - 4 && my <= dy + 4 && mx >= px + 8 && mx <= px + 17) {
            onClose(); return true;
        }
        if (mx < px || mx >= px + W || my < py || my >= py + panelH) {
            onClose(); return true;
        }

        if (my >= searchY && my < searchY + SEARCH_H) {
            int boxW  = searchW();
            int modeX = px + PAD + boxW + 6;
            int rbX   = modeX + MODE_BTN_W + 6;
            if (mx >= rbX && mx < rbX + RESET_BTN_W) {
                resetArmed = !DataStore.croesusLoot.isEmpty() || DataStore.croesusRuns > 0;
                return true;
            }
            if (mx >= modeX && mx < modeX + MODE_BTN_W) {
                DataStore.settings.croesusPriceMode = Math.floorMod(DataStore.settings.croesusPriceMode + 1, CroesusPrices.MODES.length);
                DataStore.saveSettings();
                dirty = true;
                return true;
            }
            if (mx >= px + PAD && mx < px + PAD + boxW) {
                searchBox.setFocused(true);
                setFocused(searchBox);
                return true;
            }
        }
        if (searchBox.isFocused()) {
            searchBox.setFocused(false);
            if (getFocused() == searchBox) setFocused(null);
        }

        int cw = statW();
        int runsX = px + PAD + 3 * (cw + 1);
        if (mx >= runsX && mx < runsX + cw && my >= statY && my < statY + STAT_H) {
            startEdit(true, null, DataStore.croesusRuns);
            return true;
        }

        int cr = countRight();
        for (int i = 0; i < VISIBLE_ROWS; i++) {
            int idx = scroll + i;
            if (idx >= rows.size()) break;
            int ry = listTop + i * ROW_H;
            if (mx >= cr - COUNT_W && mx < cr && my >= ry && my < ry + ROW_H) {
                Row r = rows.get(idx);
                startEdit(false, r.name(), r.count());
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
        int key = event.key();
        if (resetArmed) {
            if (key == GLFW.GLFW_KEY_ESCAPE) resetArmed = false;
            return true;
        }
        if (editing()) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) { commitEdit(); return true; }
            if (key == GLFW.GLFW_KEY_ESCAPE) { stopEdit(); return true; }
            return super.keyPressed(event);
        }
        if (searchBox.isFocused()) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_ESCAPE) {
                searchBox.setFocused(false);
                if (getFocused() == searchBox) setFocused(null);
                return true;
            }
            return super.keyPressed(event);
        }
        if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_ENTER) {
            onClose(); return true;
        }
        if (key == GLFW.GLFW_KEY_UP   && scroll > 0)         { scroll--; return true; }
        if (key == GLFW.GLFW_KEY_DOWN && scroll < maxScroll) { scroll++; return true; }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (resetArmed) return true;
        if (maxScroll > 0) {
            scroll = Math.max(0, Math.min(maxScroll, scroll - GuiUtil.scrollSteps(sy)));
            return true;
        }
        return super.mouseScrolled(mx, my, sx, sy);
    }

    @Override
    public void onClose() {
        if (editing()) commitEdit();
        Minecraft.getInstance().setScreen(parent);
    }
}
