package com.system22.gui.misc;

import com.mojang.blaze3d.platform.InputConstants;
import com.system22.data.DataStore;
import com.system22.feature.dungeon.ClassMessage;
import com.system22.util.GuiUtil;
import com.system22.util.OpenAnim;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

public class ClassMessageScreen extends Screen {

    private static final int C_BG       = 0xFF0D0D0D;
    private static final int C_BORDER   = 0xFF1C1C1C;
    private static final int C_TITLEBAR = 0xFF141414;
    private static final int C_VAL_ON   = 0xFFD8D8D8;
    private static final int ACC_ORANGE = 0xFFFFB86C;
    private static final int ACC_KEY    = 0xFF4AF068;
    private static final int C_HINT     = 0xFF8A8A8A;

    private static final int W       = 560;
    private static final int TITLE_H = 22;
    private static final int PAD     = 10;
    private static final int FIELD_H = 60;
    private static final int LABEL_W = 64;
    private static final int KEY_W   = 80;
    private static final int BTN_H   = 16;
    private static final int HINT_H  = 12;
    private static final int KEY_ROW_H = 16;

    private final Screen parent;
    private int px, py, panelH;
    private MultiLineEditBox box;
    private boolean listening;

    public ClassMessageScreen(Screen parent) {
        super(Component.literal("SS Reset Custom Message"));
        this.parent = parent;
    }

    @Override public boolean isPauseScreen()    { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override
    protected void init() {
        panelH = TITLE_H + PAD + FIELD_H + PAD + HINT_H + PAD + KEY_ROW_H + PAD + BTN_H + PAD;
        px = (width  - W) / 2;
        py = (height - panelH) / 2;

        int fieldX = px + PAD + LABEL_W;
        int fieldW = W - PAD - 8 - (fieldX - px);
        int fy     = py + TITLE_H + PAD;

        box = MultiLineEditBox.builder()
                .setX(fieldX).setY(fy)
                .setTextColor(0xFFD8D8D8)
                .setCursorColor(0xFFFFFFFF)
                .setShowBackground(true)
                .setShowDecorations(false)
                .build(font, fieldW, FIELD_H, Component.empty());
        box.setCharacterLimit(ClassMessage.LIMIT);
        box.setLineLimit(8);
        box.setValue(DataStore.settings.classMessageText == null ? "" : DataStore.settings.classMessageText);
        box.setValueListener(s -> DataStore.settings.classMessageText = s);
        addRenderableWidget(box);
    }

    private final OpenAnim openAnim = new OpenAnim();

    private static int keyNameKey = Integer.MIN_VALUE;
    private static String keyNameCache = "NONE";

    private static String keyName(int key) {
        if (key == GLFW.GLFW_KEY_UNKNOWN) return "NONE";
        if (key != keyNameKey) {
            keyNameKey = key;
            keyNameCache = InputConstants.Type.KEYSYM.getOrCreate(key).getDisplayName()
                    .getString().toUpperCase(Locale.ROOT);
        }
        return keyNameCache;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        g.fill(0, 0, width, height, 0x80000000);
        openAnim.push(g, px + W / 2f, py + panelH / 2f);

        GuiUtil.drawPanelChrome(g, px, py, W, panelH, TITLE_H, C_BORDER, C_BG, C_TITLEBAR);
        g.text(font, "// SS Reset Custom Message", px + 54, py + (TITLE_H - 8) / 2, 0xFF8BE9FD, false);

        int fy = py + TITLE_H + PAD;
        g.text(font, "*", px + PAD,      fy + (FIELD_H - 8) / 2, ACC_ORANGE, false);
        g.text(font, "Text", px + PAD + 10, fy + (FIELD_H - 8) / 2, ACC_KEY, false);

        int hintY = fy + FIELD_H + PAD;
        g.text(font, "<healer> <mage> <berserk> <archer> <tank> = that class's ign. Dungeons only, max "
                + ClassMessage.LIMIT + " chars", px + PAD + LABEL_W, hintY, C_HINT, false);

        int keyRowY  = hintY + HINT_H + PAD;
        int keyTextY = keyRowY + (KEY_ROW_H - 8) / 2;
        boolean rowHov = mx >= px + PAD && mx < px + W - PAD && my >= keyRowY && my < keyRowY + KEY_ROW_H;
        if (rowHov) g.fill(px + 2, keyRowY, px + W - 2, keyRowY + KEY_ROW_H, 0xFF111111);
        g.text(font, "*", px + PAD, keyTextY, ACC_ORANGE, false);
        g.text(font, "Keybind", px + PAD + 10, keyTextY, ACC_KEY, false);

        String v  = listening ? "PRESS A KEY" : keyName(DataStore.settings.classMessageKey);
        int keyX  = px + PAD + LABEL_W + 64;
        int vx    = keyX + (KEY_W - font.width(v)) / 2;
        boolean keyHov = mx >= keyX && mx < keyX + KEY_W && my >= keyRowY && my < keyRowY + KEY_ROW_H;
        g.text(font, v, vx, keyTextY, listening ? ACC_ORANGE : C_VAL_ON, false);
        if (keyHov) g.fill(keyX, keyRowY + KEY_ROW_H - 2, keyX + KEY_W, keyRowY + KEY_ROW_H - 1, ACC_ORANGE);

        int btnY = py + panelH - PAD - BTN_H;
        int btnW = W - 2 * PAD;
        GuiUtil.drawButton(g, font, px + PAD, btnY, btnW, BTN_H, "Done", mx, my, ACC_ORANGE, C_BORDER, C_VAL_ON);

        openAnim.pop(g);
        super.extractRenderState(g, mx, my, delta);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        int mx = (int) event.x(), my = (int) event.y();
        if (event.button() == 0) {
            int dy = py + TITLE_H / 2;
            if (my >= dy - 4 && my <= dy + 4 && mx >= px + 8 && mx <= px + 17) { onClose(); return true; }
            if (mx < px || mx >= px + W || my < py || my >= py + panelH) { onClose(); return true; }

            int fy = py + TITLE_H + PAD;
            int hintY = fy + FIELD_H + PAD;
            int keyRowY = hintY + HINT_H + PAD;
            int keyX = px + PAD + LABEL_W + 64;
            if (mx >= keyX && mx < keyX + KEY_W && my >= keyRowY && my < keyRowY + KEY_ROW_H) {
                if (box != null) box.setFocused(false);
                listening = !listening;
                return true;
            }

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
        if (listening) {
            listening = false;
            DataStore.settings.classMessageKey =
                    event.key() == GLFW.GLFW_KEY_ESCAPE ? GLFW.GLFW_KEY_UNKNOWN : event.key();
            DataStore.saveSettings();
            return true;
        }
        if (box != null && box.isFocused()) {
            if (event.key() == GLFW.GLFW_KEY_ESCAPE) { box.setFocused(false); return true; }
            return super.keyPressed(event);
        }
        if (event.key() == GLFW.GLFW_KEY_ESCAPE || event.key() == GLFW.GLFW_KEY_ENTER) { onClose(); return true; }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        DataStore.saveSettings();
        Minecraft.getInstance().setScreen(parent);
    }
}
