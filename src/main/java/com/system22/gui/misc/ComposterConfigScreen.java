package com.system22.gui.misc;

import com.system22.data.DataStore;
import com.system22.util.GuiUtil;
import com.system22.util.OpenAnim;
import com.system22.util.TimeParseUtil;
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
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public class ComposterConfigScreen extends Screen {

    private static final int C_BG       = 0xFF0D0D0D;
    private static final int C_BORDER   = 0xFF1C1C1C;
    private static final int C_TITLEBAR = 0xFF141414;
    private static final int C_VAL_ON   = 0xFFD8D8D8;
    private static final int C_VAL_OFF  = 0xFF3A1818;
    private static final int C_INFO     = 0xFF888888;
    private static final int C_BAD      = 0xFFFF6E6E;

    private static final int ACC        = 0xFF4AF068;
    private static final int ACC_KEY    = 0xFF8BE9FD;

    private static final int W          = 520;
    private static final int TITLE_H    = 22;
    private static final int PAD        = 10;
    private static final int ROW_H      = 22;
    private static final int LABEL_X    = 18;
    private static final int VAL_X      = 320;
    private static final int VAL_W      = 180;
    private static final int BTN_H      = 16;

    private final Screen parent;
    private int px, py, panelH;
    private final List<Row> rows = new ArrayList<>();

    private EditBox intervalBox;
    private int intervalRowY = -1;

    private final OpenAnim openAnim = new OpenAnim();

    public ComposterConfigScreen(Screen parent) {
        super(Component.literal("Composter"));
        this.parent = parent;
        buildRows();
    }

    private void buildRows() {
        rows.clear();
        rows.add(Row.toggle("Auto Refuel Composter",
                () -> DataStore.settings.composterAutoDeposit,
                v -> DataStore.settings.composterAutoDeposit = v,
                null));
        rows.add(Row.toggle("Reminder",
                () -> DataStore.settings.composterReminder,
                v -> DataStore.settings.composterReminder = v,
                null));
        rows.add(Row.interval(() -> DataStore.settings.composterReminder));
        rows.add(Row.info(() -> DataStore.settings.composterReminder));
        rows.add(Row.toggle("Login Reminder",
                () -> DataStore.settings.composterLoginReminder,
                v -> DataStore.settings.composterLoginReminder = v,
                null));
    }

    private final List<Row> visibleCache = new ArrayList<>();

    private String infoSource;
    private String infoText = "";
    private int infoColor;

    private List<Row> visibleRows() {
        int n = 0;
        boolean same = true;
        for (Row r : rows) {
            if (r.visible != null && !r.visible.getAsBoolean()) continue;
            if (n >= visibleCache.size() || visibleCache.get(n) != r) { same = false; break; }
            n++;
        }
        if (same && n == visibleCache.size()) return visibleCache;
        visibleCache.clear();
        for (Row r : rows) if (r.visible == null || r.visible.getAsBoolean()) visibleCache.add(r);
        return visibleCache;
    }

    @Override public boolean isPauseScreen()    { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override
    protected void init() {
        recomputeLayout();
        intervalBox = new EditBox(font, 0, 0, 10, 10, Component.empty());
        intervalBox.setBordered(false);
        intervalBox.setMaxLength(32);
        intervalBox.setValue(DataStore.settings.composterReminderInterval);
        intervalBox.moveCursorToStart(false);
        addWidget(intervalBox);
    }

    private void focusIntervalBox() {
        intervalBox.setFocused(true);
        setFocused(intervalBox);
        intervalBox.moveCursorToEnd(false);
        intervalBox.setHighlightPos(0);
    }

    private void blurIntervalBox() {
        intervalBox.setFocused(false);
        if (getFocused() == intervalBox) setFocused(null);
    }

    private void recomputeLayout() {
        List<Row> v = visibleRows();
        panelH = TITLE_H + PAD + v.size() * ROW_H + PAD + BTN_H + PAD;
        px = (width  - W) / 2;
        py = (height - panelH) / 2;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        recomputeLayout();
        g.fill(0, 0, width, height, 0x80000000);
        openAnim.push(g, px + W / 2f, py + panelH / 2f);
        GuiUtil.drawPanelChrome(g, px, py, W, panelH, TITLE_H, C_BORDER, C_BG, C_TITLEBAR);
        g.text(font, "// Composter", px + 54, py + (TITLE_H - 8) / 2, 0xFFFF79C6, false);

        intervalRowY = -1;
        List<Row> v = visibleRows();
        for (int i = 0; i < v.size(); i++) {
            Row r = v.get(i);
            int ry = py + TITLE_H + PAD + i * ROW_H;
            int textY = ry + (ROW_H - 8) / 2;

            boolean rowHov = mx >= px + 2 && mx < px + W - 2 && my >= ry && my < ry + ROW_H;
            if (rowHov && r.type != Row.Type.INFO) g.fill(px + 2, ry, px + W - 2, ry + ROW_H, 0xFF111111);

            if (r.type == Row.Type.TOGGLE) {
                g.text(font, "*",     px + PAD,     textY, ACC,     false);
                g.text(font, r.label, px + LABEL_X, textY, ACC_KEY, false);
                boolean on = r.getBool.getAsBoolean();
                String  s  = on ? "ON" : "OFF";
                int     sx = px + VAL_X + (VAL_W - font.width(s)) / 2;
                boolean hov = mx >= px + VAL_X && mx < px + VAL_X + VAL_W
                            && my >= ry && my < ry + ROW_H;
                g.text(font, s, sx, textY, on ? C_VAL_ON : C_VAL_OFF, false);
                if (hov) g.fill(px + VAL_X, ry + ROW_H - 2, px + VAL_X + VAL_W, ry + ROW_H - 1, ACC);
            } else if (r.type == Row.Type.INTERVAL) {
                g.text(font, "*",        px + PAD,     textY, ACC,     false);
                g.text(font, "Interval", px + LABEL_X, textY, ACC_KEY, false);
                int bx = px + VAL_X;
                int bw = VAL_W;
                int bh = ROW_H - 4;
                int by = ry + 2;
                boolean focused = intervalBox != null && intervalBox.isFocused();
                g.fill(bx, by, bx + bw, by + bh, 0xFF111111);
                g.outline(bx, by, bw, bh, focused ? ACC : C_BORDER);
                if (intervalBox != null) {
                    intervalBox.setX(bx + 4);
                    intervalBox.setY(by + (bh - 8) / 2);
                    intervalBox.setWidth(bw - 8);
                    intervalBox.extractRenderState(g, mx, my, delta);
                }
                intervalRowY = ry;
            } else if (r.type == Row.Type.INFO) {
                String typed = intervalBox != null ? intervalBox.getValue() : DataStore.settings.composterReminderInterval;
                if (!typed.equals(infoSource)) {
                    infoSource = typed;
                    long ms = TimeParseUtil.parseToMs(typed);
                    if (ms > 0) {
                        infoText  = "Reminder message will appear in chat every " + TimeParseUtil.formatLong(ms);
                        infoColor = C_INFO;
                    } else {
                        infoText  = "Invalid interval format (try: 30s, 1m, 1m 30s, 1h)";
                        infoColor = C_BAD;
                    }
                }
                g.text(font, infoText, px + LABEL_X, textY, infoColor, false);
            }
        }

        int btnY = py + panelH - PAD - BTN_H;
        GuiUtil.drawButton(g, font, px + PAD, btnY, W - 2 * PAD, BTN_H, "Done", mx, my, ACC, C_BORDER, C_VAL_ON);

        openAnim.pop(g);
        super.extractRenderState(g, mx, my, delta);
    }

    private void commitInterval() {
        String typed = intervalBox.getValue();
        if (TimeParseUtil.parseToMs(typed) > 0) {
            DataStore.settings.composterReminderInterval = typed;
            DataStore.saveSettings();
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        int mx = (int) event.x(), my = (int) event.y();
        if (event.button() == 0) {
            int dy = py + TITLE_H / 2;
            if (my >= dy - 4 && my <= dy + 4 && mx >= px + 8 && mx <= px + 17) {
                onClose(); return true;
            }
            if (mx < px || mx >= px + W || my < py || my >= py + panelH) {
                onClose(); return true;
            }
            if (intervalRowY > 0 && my >= intervalRowY && my < intervalRowY + ROW_H
                && mx >= px + VAL_X && mx < px + VAL_X + VAL_W) {
                if (intervalBox != null) focusIntervalBox();
                return true;
            }
            if (intervalBox != null && intervalBox.isFocused()) {
                commitInterval();
                blurIntervalBox();
            }
            List<Row> v = visibleRows();
            for (int i = 0; i < v.size(); i++) {
                int ry = py + TITLE_H + PAD + i * ROW_H;
                if (my < ry || my >= ry + ROW_H) continue;
                Row r = v.get(i);
                if (r.type == Row.Type.TOGGLE) {
                    if (mx >= px + VAL_X && mx < px + VAL_X + VAL_W) {
                        r.setBool.accept(!r.getBool.getAsBoolean());
                        DataStore.saveSettings();
                        return true;
                    }
                }
            }
            int btnY = py + panelH - PAD - BTN_H;
            if (my >= btnY && my < btnY + BTN_H && mx >= px + PAD && mx < px + W - PAD) {
                onClose(); return true;
            }
        }
        return super.mouseClicked(event, isDoubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (intervalBox != null && intervalBox.isFocused()) {
            if (event.key() == GLFW.GLFW_KEY_ENTER) {
                commitInterval();
                blurIntervalBox();
                return true;
            }
            if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
                blurIntervalBox();
                return true;
            }
            return super.keyPressed(event);
        }
        if (event.key() == GLFW.GLFW_KEY_ESCAPE || event.key() == GLFW.GLFW_KEY_ENTER) {
            onClose(); return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        if (intervalBox != null && intervalBox.isFocused()) commitInterval();
        DataStore.saveSettings();
        Minecraft.getInstance().setScreen(parent);
    }

    private static final class Row {
        enum Type { TOGGLE, INTERVAL, INFO }
        final Type type;
        final String label;
        final BooleanSupplier visible;
        BooleanSupplier getBool;
        Consumer<Boolean> setBool;

        private Row(Type t, String label, BooleanSupplier visible) {
            this.type = t; this.label = label; this.visible = visible;
        }

        static Row toggle(String label, BooleanSupplier g, Consumer<Boolean> s, BooleanSupplier visible) {
            Row r = new Row(Type.TOGGLE, label, visible);
            r.getBool = g; r.setBool = s;
            return r;
        }

        static Row interval(BooleanSupplier visible) {
            return new Row(Type.INTERVAL, "Interval", visible);
        }

        static Row info(BooleanSupplier visible) {
            return new Row(Type.INFO, "", visible);
        }
    }
}
