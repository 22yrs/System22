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

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

public class SSProgressConfigScreen extends Screen {

    private static final int C_BG       = 0xFF0D0D0D;
    private static final int C_BORDER   = 0xFF1C1C1C;
    private static final int C_TITLEBAR = 0xFF141414;
    private static final int C_VAL_ON   = 0xFFD8D8D8;
    private static final int C_VAL_OFF  = 0xFF3A1818;
    private static final int C_INFO     = 0xFF888888;

    private static final int ACC        = 0xFFFFB86C;
    private static final int ACC_KEY    = 0xFF8BE9FD;
    private static final int ACC_SEC    = 0xFFBD93F9;

    private static final int W          = 560;
    private static final int TITLE_H    = 22;
    private static final int PAD        = 10;
    private static final int ROW_H      = 20;
    private static final int SEC_H      = 16;
    private static final int LABEL_X    = 28;
    private static final int VAL_X      = 320;
    private static final int VAL_W      = 210;
    private static final int BTN_H      = 16;

    private final Screen parent;
    private int px, py, panelH;

    private EditBox progressBox, completedBox, resetBox;
    private int progressBoxRowY = -1, completedBoxRowY = -1, resetBoxRowY = -1;

    private final OpenAnim openAnim = new OpenAnim();

    private static final class Group {
        final String name;
        final BooleanSupplier enabledGet;
        final Consumer<Boolean> enabledSet;
        final IntSupplier colorGet;
        final IntConsumer colorSet;
        final int colorDefault;
        final String colorLabel;
        EditBox box;
        int boxRowY = -1;

        Group(String name, BooleanSupplier eg, Consumer<Boolean> es,
              IntSupplier cg, IntConsumer cs, int cd, String cl) {
            this.name = name; this.enabledGet = eg; this.enabledSet = es;
            this.colorGet = cg; this.colorSet = cs; this.colorDefault = cd; this.colorLabel = cl;
        }
    }

    private final Group[] groups = new Group[] {
        new Group("progress",
            () -> DataStore.settings.ssProgressShowProgress,
            v  -> DataStore.settings.ssProgressShowProgress = v,
            () -> DataStore.settings.ssProgressProgressColor,
            v  -> DataStore.settings.ssProgressProgressColor = v,
            0xFFFFFFFF, "SS Progress Color"),
        new Group("completed",
            () -> DataStore.settings.ssProgressShowCompleted,
            v  -> DataStore.settings.ssProgressShowCompleted = v,
            () -> DataStore.settings.ssProgressCompletedColor,
            v  -> DataStore.settings.ssProgressCompletedColor = v,
            0xFF55FF55, "SS Completed Color"),
        new Group("reset",
            () -> DataStore.settings.ssProgressShowReset,
            v  -> DataStore.settings.ssProgressShowReset = v,
            () -> DataStore.settings.ssProgressResetColor,
            v  -> DataStore.settings.ssProgressResetColor = v,
            0xFFFF5555, "SS Reset Color"),
    };

    public SSProgressConfigScreen(Screen parent) {
        super(Component.literal("SS Progress"));
        this.parent = parent;
    }

    @Override public boolean isPauseScreen()    { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override
    protected void init() {
        recomputeLayout();
        progressBox  = makeBox(DataStore.settings.ssProgressProgressText,
                               s -> DataStore.settings.ssProgressProgressText = s);
        completedBox = makeBox(DataStore.settings.ssProgressCompletedText,
                               s -> DataStore.settings.ssProgressCompletedText = s);
        resetBox     = makeBox(DataStore.settings.ssProgressResetText,
                               s -> DataStore.settings.ssProgressResetText = s);
        groups[0].box = progressBox;
        groups[1].box = completedBox;
        groups[2].box = resetBox;
    }

    private EditBox makeBox(String initial, Consumer<String> onTyped) {
        EditBox e = new EditBox(font, 0, 0, 10, 10, Component.empty());
        e.setBordered(false);
        e.setMaxLength(64);
        e.setValue(initial == null ? "" : initial);
        e.moveCursorToStart(false);
        e.setResponder(onTyped);
        addWidget(e);
        return e;
    }

    private void recomputeLayout() {
        int rows = 1 + groups.length * (1 + 3);
        panelH = TITLE_H + PAD + rows * ROW_H + PAD + BTN_H + PAD + BTN_H + PAD;
        px = (width  - W) / 2;
        py = (height - panelH) / 2;
    }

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
        g.drawString(font, "// Simon Says Progress", px + 54, py + (TITLE_H - 8) / 2, ACC, false);

        int ry = py + TITLE_H + PAD;

        g.drawString(font, "use (n) to show the current progress of Simon Says (Ex. SS At (n)/5)",
            px + PAD, ry + (ROW_H - 8) / 2, C_INFO, false);
        ry += ROW_H;

        progressBoxRowY = completedBoxRowY = resetBoxRowY = -1;

        for (Group grp : groups) {
            int sy = ry + (ROW_H - 8) / 2;
            g.drawString(font, "# ",        px + PAD,           sy, 0xFF2E2E2E, false);
            g.drawString(font, "// " + grp.name, px + PAD + 10, sy, ACC_SEC,    false);
            ry += SEC_H;

            drawToggleRow(g, ry, mx, my, "Show", grp.enabledGet.getAsBoolean());
            ry += ROW_H;

            drawTextRow(g, ry, mx, my, delta, grp);
            ry += ROW_H;

            drawColorRow(g, ry, mx, my, "Color", grp.colorGet.getAsInt());
            ry += ROW_H;
        }

        int doneY = py + panelH - PAD - BTN_H;
        int hudY  = doneY - PAD - BTN_H;
        drawButton(g, px + PAD, hudY,  W - 2 * PAD, BTN_H, "HUD Editor", mx, my);
        drawButton(g, px + PAD, doneY, W - 2 * PAD, BTN_H, "Done",       mx, my);

        openAnim.pop(g);
        super.render(g, mx, my, delta);
    }

    private void drawToggleRow(GuiGraphics g, int ry, int mx, int my, String label, boolean on) {
        int textY = ry + (ROW_H - 8) / 2;
        boolean rowHov = mx >= px + 2 && mx < px + W - 2 && my >= ry && my < ry + ROW_H;
        if (rowHov) g.fill(px + 2, ry, px + W - 2, ry + ROW_H, 0xFF111111);
        g.drawString(font, "*",   px + PAD,     textY, ACC,     false);
        g.drawString(font, label, px + LABEL_X, textY, ACC_KEY, false);
        String s = on ? "ON" : "OFF";
        int sx = px + VAL_X + (VAL_W - font.width(s)) / 2;
        boolean hov = mx >= px + VAL_X && mx < px + VAL_X + VAL_W && my >= ry && my < ry + ROW_H;
        g.drawString(font, s, sx, textY, on ? C_VAL_ON : C_VAL_OFF, false);
        if (hov) g.fill(px + VAL_X, ry + ROW_H - 2, px + VAL_X + VAL_W, ry + ROW_H - 1, ACC);
    }

    private void drawTextRow(GuiGraphics g, int ry, int mx, int my, float delta, Group grp) {
        int textY = ry + (ROW_H - 8) / 2;
        boolean rowHov = mx >= px + 2 && mx < px + W - 2 && my >= ry && my < ry + ROW_H;
        if (rowHov) g.fill(px + 2, ry, px + W - 2, ry + ROW_H, 0xFF111111);
        g.drawString(font, "*",    px + PAD,     textY, ACC,     false);
        g.drawString(font, "Text", px + LABEL_X, textY, ACC_KEY, false);
        int bx = px + VAL_X, bw = VAL_W, bh = ROW_H - 4, by = ry + 2;
        boolean focused = grp.box != null && grp.box.isFocused();
        g.fill(bx, by, bx + bw, by + bh, 0xFF111111);
        g.renderOutline(bx, by, bw, bh, focused ? ACC : C_BORDER);
        if (grp.box != null) {
            grp.box.setX(bx + 4);
            grp.box.setY(by + (bh - 8) / 2);
            grp.box.setWidth(bw - 8);
            grp.box.render(g, mx, my, delta);
        }
        grp.boxRowY = ry;
    }

    private void drawColorRow(GuiGraphics g, int ry, int mx, int my, String label, int argb) {
        int textY = ry + (ROW_H - 8) / 2;
        boolean rowHov = mx >= px + 2 && mx < px + W - 2 && my >= ry && my < ry + ROW_H;
        if (rowHov) g.fill(px + 2, ry, px + W - 2, ry + ROW_H, 0xFF111111);
        g.drawString(font, "*",   px + PAD,     textY, ACC,     false);
        g.drawString(font, label, px + LABEL_X, textY, ACC_KEY, false);
        int swW = 56, swH = 10;
        int swX1 = px + VAL_X + (VAL_W - swW) / 2;
        int sy   = ry + (ROW_H - swH) / 2;
        boolean hov = mx >= px + VAL_X && mx < px + VAL_X + VAL_W && my >= ry && my < ry + ROW_H;
        g.fill(swX1, sy, swX1 + swW, sy + swH, argb);
        g.renderOutline(swX1 - 1, sy - 1, swW + 2, swH + 2, hov ? ACC : C_BORDER);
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

        int doneY = py + panelH - PAD - BTN_H;
        int hudY  = doneY - PAD - BTN_H;
        if (mx >= px + PAD && mx < px + W - PAD) {
            if (my >= hudY && my < hudY + BTN_H) {
                blurAllBoxes();
                Minecraft.getInstance().setScreen(new HudEditScreen(this));
                return true;
            }
            if (my >= doneY && my < doneY + BTN_H) { onClose(); return true; }
        }

        int ry = py + TITLE_H + PAD + ROW_H;
        for (Group grp : groups) {
            ry += SEC_H;

            if (my >= ry && my < ry + ROW_H && mx >= px + VAL_X && mx < px + VAL_X + VAL_W) {
                grp.enabledSet.accept(!grp.enabledGet.getAsBoolean());
                DataStore.saveSettings();
                blurAllBoxes();
                return true;
            }
            ry += ROW_H;

            if (my >= ry && my < ry + ROW_H && mx >= px + VAL_X && mx < px + VAL_X + VAL_W) {
                blurAllBoxes();
                if (grp.box != null) {
                    grp.box.setFocused(true);
                    setFocused(grp.box);
                    grp.box.moveCursorToEnd(false);
                    grp.box.setHighlightPos(0);
                }
                return true;
            }
            ry += ROW_H;

            if (my >= ry && my < ry + ROW_H && mx >= px + VAL_X && mx < px + VAL_X + VAL_W) {
                blurAllBoxes();
                final Group gref = grp;
                Minecraft.getInstance().setScreen(new ColorPickerScreen(
                    this, gref.colorLabel, gref.colorGet, gref.colorSet, gref.colorDefault, true));
                return true;
            }
            ry += ROW_H;
        }

        blurAllBoxes();
        return true;
    }

    private void blurAllBoxes() {
        for (Group grp : groups) {
            if (grp.box != null && grp.box.isFocused()) {
                grp.box.setFocused(false);
            }
        }
        if (getFocused() instanceof EditBox) setFocused(null);
        DataStore.saveSettings();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        EditBox focused = null;
        for (Group grp : groups) if (grp.box != null && grp.box.isFocused()) { focused = grp.box; break; }
        if (focused != null) {
            if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_ESCAPE) {
                blurAllBoxes();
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
        blurAllBoxes();
        DataStore.saveSettings();
        Minecraft.getInstance().setScreen(parent);
    }
}
