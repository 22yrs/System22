package com.system22.gui.misc;

import com.system22.feature.misc.FeedbackSender;
import com.system22.util.GuiUtil;
import com.system22.util.OpenAnim;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public class FeedbackScreen extends Screen {

    private static final int C_BG       = 0xFF0D0D0D;
    private static final int C_BORDER   = 0xFF1C1C1C;
    private static final int C_TITLEBAR = 0xFF141414;
    private static final int C_FIELD    = 0xFF111111;
    private static final int C_LABEL    = 0xFF444444;
    private static final int C_HINT     = 0xFF555555;
    private static final int C_TEXT     = 0xFFD8D8D8;

    private static final int ACC        = 0xFF8BE9FD;
    private static final int ACC_BUG    = 0xFFFFB86C;
    private static final int ACC_IDEA   = 0xFF8BE9FD;
    private static final int ACC_SEND   = 0xFF4AF068;
    private static final int ACC_ERR    = 0xFFFF5555;

    private static final int DIM_BUG    = 0xFF3D2E14;
    private static final int DIM_IDEA   = 0xFF1A3040;

    private static final int W        = 460;
    private static final int TITLE_H  = 22;
    private static final int PAD      = 10;
    private static final int CARD_H   = 42;
    private static final int LABEL_H  = 12;
    private static final int FIELD_H  = 18;
    private static final int BODY_H   = 68;
    private static final int BTN_H    = 16;
    private static final int BTN_W    = 62;

    private static final int MAX_TITLE   = 120;
    private static final int MAX_DETAILS = 2000;

    private final Screen parent;
    private final OpenAnim openAnim = new OpenAnim();

    private int px, py, panelH;
    private EditBox titleBox;
    private MultiLineEditBox bodyBox;

    private String type = null;
    private boolean sending = false;
    private boolean sent = false;
    private String status = null;
    private int statusColor = ACC_ERR;

    public FeedbackScreen(Screen parent) {
        super(Component.literal("Feedback"));
        this.parent = parent;
    }

    @Override public boolean isPauseScreen()    { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override
    protected void init() {
        panelH = TITLE_H + PAD + CARD_H + PAD + LABEL_H + FIELD_H + PAD
               + LABEL_H + BODY_H + PAD + BTN_H + PAD;
        px = (width  - W) / 2;
        py = (height - panelH) / 2;

        int fx = px + PAD;
        int fw = W - PAD * 2;
        int ty = titleFieldY();

        String keptTitle = titleBox != null ? titleBox.getValue() : null;
        String keptBody  = bodyBox  != null ? bodyBox.getValue()  : null;

        titleBox = new EditBox(font, fx + 4, ty + (FIELD_H - 8) / 2, fw - 8, 8, Component.empty());
        titleBox.setBordered(false);
        titleBox.setMaxLength(MAX_TITLE);
        titleBox.setHint(Component.literal("Title Here"));
        addWidget(titleBox);

        bodyBox = MultiLineEditBox.builder()
                .setX(fx + 4)
                .setY(bodyFieldY() + 4)
                .setPlaceholder(Component.literal("Explain to the best of your ability"))
                .setTextColor(C_TEXT)
                .setTextShadow(false)
                .setCursorColor(C_TEXT)
                .setShowBackground(false)
                .setShowDecorations(false)
                .build(font, fw - 8, BODY_H - 8, Component.empty());
        bodyBox.setCharacterLimit(MAX_DETAILS);
        addWidget(bodyBox);

        if (keptTitle != null) titleBox.setValue(keptTitle);
        if (keptBody  != null) bodyBox.setValue(keptBody);
    }

    private int cardsY()      { return py + TITLE_H + PAD; }
    private int titleFieldY() { return cardsY() + CARD_H + PAD + LABEL_H; }
    private int bodyFieldY()  { return titleFieldY() + FIELD_H + PAD + LABEL_H; }
    private int buttonsY()    { return bodyFieldY() + BODY_H + PAD; }

    private int cardW() { return (W - PAD * 3) / 2; }
    private int bugX()  { return px + PAD; }
    private int ideaX() { return px + PAD * 2 + cardW(); }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        g.fill(0, 0, width, height, 0x80000000);
        openAnim.push(g, px + W / 2f, py + panelH / 2f);

        GuiUtil.drawPanelChrome(g, px, py, W, panelH, TITLE_H, C_BORDER, C_BG, C_TITLEBAR);
        g.text(font, "// Feedback", px + 54, py + (TITLE_H - 8) / 2, ACC, false);

        renderCard(g, bugX(),  "Bug Report",   "bug",  ACC_BUG,  DIM_BUG,  mx, my);
        renderCard(g, ideaX(), "Feature Idea", "idea", ACC_IDEA, DIM_IDEA, mx, my);

        int fx = px + PAD, fw = W - PAD * 2;

        int ty = titleFieldY();
        g.text(font, "Title", fx, ty - LABEL_H + 2, C_LABEL, false);
        boolean tf = titleBox != null && titleBox.isFocused();
        g.fill(fx, ty, fx + fw, ty + FIELD_H, C_FIELD);
        g.outline(fx, ty, fw, FIELD_H, tf ? ACC : C_BORDER);
        if (titleBox != null) titleBox.extractRenderState(g, mx, my, delta);

        int by = bodyFieldY();
        g.text(font, "Details", fx, by - LABEL_H + 2, C_LABEL, false);
        g.fill(fx, by, fx + fw, by + BODY_H, C_FIELD);
        g.outline(fx, by, fw, BODY_H, bodyBox != null && bodyBox.isFocused() ? ACC : C_BORDER);
        if (bodyBox != null) bodyBox.extractRenderState(g, mx, my, delta);

        int cy = buttonsY();
        if (status != null)
            g.text(font, status, fx + BTN_W + PAD, cy + (BTN_H - 8) / 2, statusColor, false);

        int sendX   = px + W - PAD - BTN_W;
        int cancelX = sendX - PAD - BTN_W;
        GuiUtil.drawButton(g, font, cancelX, cy, BTN_W, BTN_H, sent ? "Close" : "Cancel",
                mx, my, 0xFF888888, C_BORDER, C_LABEL);
        if (!sent) {
            GuiUtil.drawButton(g, font, fx, cy, BTN_W, BTN_H, "Clear",
                    mx, my, ACC_ERR, C_BORDER, C_LABEL);
            String label = sending ? "Sending" : "Send";
            GuiUtil.drawButton(g, font, sendX, cy, BTN_W, BTN_H, label,
                    mx, my, ACC_SEND, C_BORDER, sending ? C_LABEL : 0xFF888888);
        }

        openAnim.pop(g);
    }

    private void renderCard(GuiGraphicsExtractor g, int x, String label,
                            String kind, int accent, int dim, int mx, int my) {
        int y = cardsY(), w = cardW();
        boolean picked = kind.equals(type);
        boolean hov    = mx >= x && mx < x + w && my >= y && my < y + CARD_H;

        g.fill(x, y, x + w, y + CARD_H, picked || hov ? 0xFF0A0A0A : C_BG);
        g.outline(x, y, w, CARD_H, picked ? accent : dim);
        g.text(font, label, x + (w - font.width(label)) / 2, y + (CARD_H - 8) / 2, picked || hov ? accent : 0xFF777777, false);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        int mx = (int) event.x(), my = (int) event.y();

        int dy = py + TITLE_H / 2;
        if (my >= dy - 4 && my <= dy + 4 && mx >= px + 8 && mx <= px + 17) { onClose(); return true; }

        if (!sent) {
            int cy = cardsY(), w = cardW();
            if (my >= cy && my < cy + CARD_H) {
                if (mx >= bugX() && mx < bugX() + w)   { pick("bug");  return true; }
                if (mx >= ideaX() && mx < ideaX() + w) { pick("idea"); return true; }
            }
        }

        int by = buttonsY();
        int sendX   = px + W - PAD - BTN_W;
        int cancelX = sendX - PAD - BTN_W;
        if (my >= by && my < by + BTN_H) {
            if (mx >= cancelX && mx < cancelX + BTN_W) { onClose(); return true; }
            if (!sent && mx >= sendX && mx < sendX + BTN_W) { trySend(); return true; }
            int clearX = px + PAD;
            if (!sent && !sending && mx >= clearX && mx < clearX + BTN_W) { clear(); return true; }
        }

        int fx = px + PAD, fw = W - PAD * 2;
        int ty = titleFieldY(), byy = bodyFieldY();
        boolean onTitle = mx >= fx && mx < fx + fw && my >= ty && my < ty + FIELD_H;
        boolean onBody  = mx >= fx && mx < fx + fw && my >= byy && my < byy + BODY_H;

        if (onTitle && titleBox != null) {
            titleBox.setFocused(true);
            if (bodyBox != null) bodyBox.setFocused(false);
            setFocused(titleBox);
            return true;
        }
        if (onBody && bodyBox != null) {
            if (titleBox != null) titleBox.setFocused(false);
            bodyBox.setFocused(true);
            setFocused(bodyBox);
            return bodyBox.mouseClicked(event, isDoubleClick);
        }

        if (titleBox != null) titleBox.setFocused(false);
        if (bodyBox != null)  bodyBox.setFocused(false);
        setFocused(null);
        return true;
    }

    private void pick(String kind) {
        type = kind;
        if (status != null && !sent) status = null;
    }

    private void trySend() {
        if (sending) return;
        if (type == null)                        { fail("Pick one first."); return; }
        String t = titleBox == null ? "" : titleBox.getValue().trim();
        if (t.isEmpty())                         { fail("Needs a title."); return; }

        String d = bodyBox == null ? "" : bodyBox.getValue().trim();

        sending = true;
        status = "Sending";
        statusColor = C_HINT;

        FeedbackSender.send(type, t, d, err -> {
            sending = false;
            if (err == null) {
                sent = true;
                status = "Sent";
                statusColor = ACC_SEND;
            } else {
                status = err;
                statusColor = ACC_ERR;
            }
        });
    }

    private void clear() {
        type = null;
        status = null;
        if (titleBox != null) titleBox.setValue("");
        if (bodyBox != null)  bodyBox.setValue("");
    }

    private void fail(String msg) {
        status = msg;
        statusColor = ACC_ERR;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        boolean typing = (titleBox != null && titleBox.isFocused())
                      || (bodyBox != null && bodyBox.isFocused());

        if (typing) {
            if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
                titleBox.setFocused(false);
                bodyBox.setFocused(false);
                setFocused(null);
                return true;
            }
            if (event.key() == GLFW.GLFW_KEY_TAB) {
                boolean toBody = titleBox.isFocused();
                titleBox.setFocused(!toBody);
                bodyBox.setFocused(toBody);
                setFocused(toBody ? bodyBox : titleBox);
                return true;
            }
            return super.keyPressed(event);
        }

        if (event.key() == GLFW.GLFW_KEY_ESCAPE) { onClose(); return true; }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(parent);
    }
}
