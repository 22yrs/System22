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

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Per-round message configurator for SS Chat Announce.
 * Styled after the main /22 settings panel + ColorPickerScreen.
 */
public class SimonSaysAnnounceScreen extends Screen {

    private static final int C_BG       = 0xFF0D0D0D;
    private static final int C_BORDER   = 0xFF1C1C1C;
    private static final int C_TITLEBAR = 0xFF141414;
    private static final int C_VAL_ON   = 0xFFD8D8D8;
    private static final int C_VAL_OFF  = 0xFF3A1818;

    // F7/M7 accent (orange) — matches the tab this screen is launched from.
    private static final int ACC_ORANGE = 0xFFFFB86C;
    private static final int ACC_KEY    = 0xFF4AF068; // green key — matches depth-1 nesting

    private static final int W       = 560;
    private static final int TITLE_H = 22;
    private static final int PAD     = 10;
    private static final int ROW_H   = 60;
    private static final int FIELD_H = 52;
    private static final int LABEL_W = 56;
    private static final int TOGGLE_W = 32;
    private static final int BTN_H   = 16;

    private final Screen parent;
    private int px, py, panelH;

    private final Row[] rows = new Row[] {
        new Row("1/5",
            () -> DataStore.settings.simon1Enabled, v -> DataStore.settings.simon1Enabled = v,
            () -> DataStore.settings.simon1Message, v -> DataStore.settings.simon1Message = v),
        new Row("2/5",
            () -> DataStore.settings.simon2Enabled, v -> DataStore.settings.simon2Enabled = v,
            () -> DataStore.settings.simon2Message, v -> DataStore.settings.simon2Message = v),
        new Row("3/5",
            () -> DataStore.settings.simon3Enabled, v -> DataStore.settings.simon3Enabled = v,
            () -> DataStore.settings.simon3Message, v -> DataStore.settings.simon3Message = v),
        new Row("4/5",
            () -> DataStore.settings.simon4Enabled, v -> DataStore.settings.simon4Enabled = v,
            () -> DataStore.settings.simon4Message, v -> DataStore.settings.simon4Message = v),
        new Row("5/5",
            () -> DataStore.settings.simon5Enabled, v -> DataStore.settings.simon5Enabled = v,
            () -> DataStore.settings.simon5Message, v -> DataStore.settings.simon5Message = v),
        new Row("Break",
            () -> DataStore.settings.simonBreakEnabled, v -> DataStore.settings.simonBreakEnabled = v,
            () -> DataStore.settings.simonBreakMessage, v -> DataStore.settings.simonBreakMessage = v),
    };

    public SimonSaysAnnounceScreen(Screen parent) {
        super(Component.literal("SS Chat Announce"));
        this.parent = parent;
    }

    @Override public boolean isPauseScreen()    { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override
    protected void init() {
        panelH = TITLE_H + PAD + rows.length * ROW_H + PAD + BTN_H + PAD;
        px = (width  - W) / 2;
        py = (height - panelH) / 2;

        int fieldX = px + PAD + LABEL_W + TOGGLE_W + 8;
        int fieldW = W - PAD - 8 - (fieldX - px);
        for (int i = 0; i < rows.length; i++) {
            int fy = py + TITLE_H + PAD + i * ROW_H + (ROW_H - FIELD_H) / 2;
            Row r = rows[i];
            r.box = MultiLineEditBox.builder()
                    .setX(fieldX).setY(fy)
                    .setTextColor(0xFFD8D8D8)
                    .setCursorColor(0xFFFFFFFF)
                    .setShowBackground(true)
                    .setShowDecorations(false)
                    .build(font, fieldW, FIELD_H, Component.empty());
            r.box.setCharacterLimit(250);
            r.box.setLineLimit(32);
            r.box.setValue(r.getMsg.get());
            r.box.setValueListener(s -> r.setMsg.accept(s));
            addRenderableWidget(r.box);
        }
    }

    private final OpenAnim openAnim = new OpenAnim();

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        // Show the EditBox only when its row is toggled on.
        for (Row r : rows) {
            if (r.box != null) r.box.visible = r.getEnabled.getAsBoolean();
        }
        g.fill(0, 0, width, height, 0x80000000);
        openAnim.push(g, px + W / 2f, py + panelH / 2f);

        // Panel + border
        GuiUtil.fillRounded(g, px - 1, py - 1, px + W + 1, py + panelH + 1, 11, C_BORDER);
        GuiUtil.fillRounded(g, px, py, px + W, py + panelH, 10, C_BG);

        // Title bar with traffic-light dots, mac-style
        GuiUtil.fillRoundedTop(g, px, py, px + W, py + TITLE_H, 10, C_TITLEBAR);
        int dy = py + TITLE_H / 2;
        drawCircle(g, px + 12, dy, 0xFFFF5F56);
        drawCircle(g, px + 26, dy, 0xFFFFBD2E);
        drawCircle(g, px + 40, dy, 0xFF27C93F);
        g.drawString(font, "// ss chat announce", px + 54, py + (TITLE_H - 8) / 2, ACC_ORANGE, false);

        // Rows
        for (int i = 0; i < rows.length; i++) {
            Row r = rows[i];
            int ry = py + TITLE_H + PAD + i * ROW_H;
            int textY = ry + (ROW_H - 8) / 2;

            // Hover background
            boolean rowHov = mx >= px + 2 && mx < px + W - 2 && my >= ry && my < ry + ROW_H;
            if (rowHov) g.fill(px + 2, ry, px + W - 2, ry + ROW_H, 0xFF111111);

            // Caret + label
            g.drawString(font, "*", px + PAD,      textY, ACC_ORANGE, false);
            g.drawString(font, r.label, px + PAD + 10, textY, ACC_KEY, false);

            // Toggle
            boolean on = r.getEnabled.getAsBoolean();
            String  v  = on ? "ON" : "OFF";
            int     vx = px + PAD + LABEL_W + (TOGGLE_W - font.width(v)) / 2;
            boolean togHov = mx >= px + PAD + LABEL_W && mx < px + PAD + LABEL_W + TOGGLE_W
                          && my >= ry && my < ry + ROW_H;
            g.drawString(font, v, vx, textY, on ? C_VAL_ON : C_VAL_OFF, false);
            if (togHov) {
                g.fill(px + PAD + LABEL_W, ry + ROW_H - 2,
                       px + PAD + LABEL_W + TOGGLE_W, ry + ROW_H - 1, ACC_ORANGE);
            }
        }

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
            if (my >= dy - 4 && my <= dy + 4 && mx >= px + 8 && mx <= px + 17) {
                onClose(); return true;
            }
            // Click outside panel → close (and save)
            if (mx < px || mx >= px + W || my < py || my >= py + panelH) {
                onClose(); return true;
            }
            // Toggle hit-test per row
            for (int i = 0; i < rows.length; i++) {
                int ry = py + TITLE_H + PAD + i * ROW_H;
                if (mx >= px + PAD + LABEL_W && mx < px + PAD + LABEL_W + TOGGLE_W
                 && my >= ry && my < ry + ROW_H) {
                    Row r = rows[i];
                    boolean now = !r.getEnabled.getAsBoolean();
                    r.setEnabled.accept(now);
                    if (!now && r.box != null) r.box.setFocused(false);
                    DataStore.saveSettings();
                    return true;
                }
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
        for (Row r : rows) {
            if (r.box != null && r.box.isFocused()) {
                if (event.key() == GLFW.GLFW_KEY_ESCAPE) { r.box.setFocused(false); return true; }
                return super.keyPressed(event);
            }
        }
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

    private static final class Row {
        final String label;
        final BooleanSupplier getEnabled;
        final Consumer<Boolean> setEnabled;
        final Supplier<String> getMsg;
        final Consumer<String> setMsg;
        MultiLineEditBox box;

        Row(String label,
            BooleanSupplier getEnabled, Consumer<Boolean> setEnabled,
            Supplier<String> getMsg, Consumer<String> setMsg) {
            this.label = label;
            this.getEnabled = getEnabled;
            this.setEnabled = setEnabled;
            this.getMsg = getMsg;
            this.setMsg = setMsg;
        }
    }
}
