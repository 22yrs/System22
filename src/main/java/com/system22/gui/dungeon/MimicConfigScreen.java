package com.system22.gui.dungeon;

import com.system22.data.DataStore;
import com.system22.gui.ColorPickerScreen;
import com.system22.util.GuiUtil;
import com.system22.util.OpenAnim;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

public class MimicConfigScreen extends Screen {

    private static final int C_BG       = 0xFF0D0D0D;
    private static final int C_BORDER   = 0xFF1C1C1C;
    private static final int C_TITLEBAR = 0xFF141414;
    private static final int C_VAL_ON   = 0xFFD8D8D8;
    private static final int C_VAL_OFF  = 0xFF3A1818;

    private static final int ACC        = 0xFF8BE9FD;
    private static final int ACC_KEY    = 0xFF4AF068;
    private static final int SEC_COLOR  = 0xFF2E2E2E;

    private static final int W       = 520;
    private static final int TITLE_H = 22;
    private static final int PAD     = 10;
    private static final int ROW_H   = 22;
    private static final int SEC_H   = 16;
    private static final int LABEL_X = 18;
    private static final int VAL_X   = 320;
    private static final int VAL_W   = 180;
    private static final int BTN_H   = 16;
    private static final int SW_W    = 56;

    private final Screen parent;
    private int px, py, panelH;
    private final List<Row> rows = new ArrayList<>();

    private final OpenAnim openAnim = new OpenAnim();

    public MimicConfigScreen(Screen parent) {
        super(Component.literal("Mimic Highlight"));
        this.parent = parent;
        rows.add(Row.section("mode"));
        rows.add(Row.toggle("Mode",
                () -> DataStore.settings.mimicEspThroughWalls, v -> DataStore.settings.mimicEspThroughWalls = v, "ESP", "Highlight"));
        rows.add(Row.section("outline"));
        rows.add(Row.toggle("Outline",
                () -> DataStore.settings.mimicEspOutline, v -> DataStore.settings.mimicEspOutline = v, "ON", "OFF"));
        rows.add(Row.color("Outline Color",
                () -> DataStore.settings.mimicEspOutlineColor, v -> DataStore.settings.mimicEspOutlineColor = v, 0xFFBA4234));
        rows.add(Row.section("highlight"));
        rows.add(Row.toggle("Highlight",
                () -> DataStore.settings.mimicEspFill, v -> DataStore.settings.mimicEspFill = v, "ON", "OFF"));
        rows.add(Row.color("Highlight Color",
                () -> DataStore.settings.mimicEspFillColor, v -> DataStore.settings.mimicEspFillColor = v, 0x55BA4234));
        rows.add(Row.section("mob"));
        rows.add(Row.toggle("Mimic mob",
                () -> DataStore.settings.mimicEspMob, v -> DataStore.settings.mimicEspMob = v, "ON", "OFF"));
    }

    @Override public boolean isPauseScreen()    { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override protected void init() { recomputeLayout(); }

    private void recomputeLayout() {
        int contentH = 0;
        for (Row r : rows) contentH += r.section ? SEC_H : ROW_H;
        panelH = TITLE_H + PAD + contentH + PAD + BTN_H + PAD;
        px = (width  - W) / 2;
        py = (height - panelH) / 2;
    }

    private int swatchX() { return px + VAL_X + (VAL_W - SW_W) / 2; }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        g.fill(0, 0, width, height, 0x80000000);
        openAnim.push(g, px + W / 2f, py + panelH / 2f);
        GuiUtil.drawPanelChrome(g, px, py, W, panelH, TITLE_H, C_BORDER, C_BG, C_TITLEBAR);
        g.text(font, "// Mimic Highlight", px + 54, py + (TITLE_H - 8) / 2, ACC, false);

        int ry = py + TITLE_H + PAD;
        for (Row r : rows) {
            if (r.section) {
                int ty = ry + (SEC_H - 8) / 2;
                String lbl = "// " + r.label;
                g.text(font, lbl, px + 8, ty, SEC_COLOR, false);
                int lx = px + 8 + font.width(lbl) + 4;
                g.fill(lx, ty + 3, px + W - 8, ty + 4, 0xFF141414);
                ry += SEC_H;
                continue;
            }
            int textY = ry + (ROW_H - 8) / 2;
            if (mx >= px + 2 && mx < px + W - 4 && my >= ry && my < ry + ROW_H) {
                g.fill(px + 2, ry, px + W - 4, ry + ROW_H, 0xFF111111);
            }
            g.text(font, "*",     px + PAD,     textY, ACC,     false);
            g.text(font, r.label, px + LABEL_X, textY, ACC_KEY, false);

            if (r.getBool != null) {
                boolean on = r.getBool.getAsBoolean();
                String s = on ? r.onText : r.offText;
                boolean dim = !on && r.offText.equals("OFF");
                g.text(font, s, px + VAL_X + (VAL_W - font.width(s)) / 2, textY, dim ? C_VAL_OFF : C_VAL_ON, false);
            } else {
                int sh = 10;
                int sx = swatchX();
                int sy = ry + (ROW_H - sh) / 2;
                GuiUtil.drawCheckerboard(g, sx, sy, SW_W, sh);
                g.fill(sx, sy, sx + SW_W, sy + sh, r.getInt.getAsInt());
                boolean hov = mx >= sx - 4 && mx < sx + SW_W + 4 && my >= ry && my < ry + ROW_H;
                g.outline(sx - 1, sy - 1, SW_W + 2, sh + 2, hov ? ACC : C_BORDER);
            }
            ry += ROW_H;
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

        int dyc = py + TITLE_H / 2;
        if (my >= dyc - 4 && my <= dyc + 4 && mx >= px + 8 && mx <= px + 17) { onClose(); return true; }
        int btnY = py + panelH - PAD - BTN_H;
        if (my >= btnY && my < btnY + BTN_H && mx >= px + PAD && mx < px + W - PAD) { onClose(); return true; }
        if (mx < px || mx >= px + W || my < py || my >= py + panelH) { onClose(); return true; }

        int ry = py + TITLE_H + PAD;
        for (Row r : rows) {
            int rh = r.section ? SEC_H : ROW_H;
            if (!r.section && my >= ry && my < ry + rh) {
                if (r.getBool != null) {
                    if (mx >= px + VAL_X && mx < px + VAL_X + VAL_W) {
                        r.setBool.accept(!r.getBool.getAsBoolean());
                        DataStore.saveSettings();
                    }
                } else if (mx >= swatchX() - 6 && mx < swatchX() + SW_W + 6) {
                    Minecraft.getInstance().setScreen(new ColorPickerScreen(
                            this, r.label, r.getInt, r.setInt, r.defaultColor, false));
                }
                return true;
            }
            ry += rh;
        }
        return super.mouseClicked(event, isDoubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_ESCAPE || event.key() == GLFW.GLFW_KEY_ENTER) { onClose(); return true; }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        DataStore.saveSettings();
        Minecraft.getInstance().setScreen(parent);
    }

    private static final class Row {
        final boolean section;
        final String label;
        BooleanSupplier getBool;
        Consumer<Boolean> setBool;
        String onText, offText;
        IntSupplier getInt;
        IntConsumer setInt;
        int defaultColor;

        private Row(boolean section, String label) { this.section = section; this.label = label; }

        static Row section(String label) { return new Row(true, label); }

        static Row toggle(String label, BooleanSupplier g, Consumer<Boolean> s, String on, String off) {
            Row r = new Row(false, label); r.getBool = g; r.setBool = s; r.onText = on; r.offText = off; return r;
        }

        static Row color(String label, IntSupplier g, IntConsumer s, int def) {
            Row r = new Row(false, label); r.getInt = g; r.setInt = s; r.defaultColor = def; return r;
        }
    }
}
