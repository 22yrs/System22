package com.system22.gui;

import com.system22.data.DataStore;
import com.system22.feature.dungeon.map.ScoreMessages;
import com.system22.util.GuiUtil;
import com.system22.util.OpenAnim;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

/**
 * Config screen for the "270/300 Score" feature (dungeons tab). Per threshold: a chat-message toggle
 * with a 200-char text box, and a title toggle with its own text box. {@code <time>} in any text is
 * replaced with the dungeon run time. Shared title sound (searchable dropdown + volume/pitch + test).
 *
 * Bottom buttons, top to bottom: Modify HUD, Done. Built on the
 * {@code PetSwapTitleConfigScreen} pattern, extended with SimonSays-style message rows.
 */
public class ScoreMessageConfigScreen extends Screen {

    private static final int C_BG       = 0xFF0D0D0D;
    private static final int C_BORDER   = 0xFF1C1C1C;
    private static final int C_TITLEBAR = 0xFF141414;
    private static final int C_VAL_ON   = 0xFFD8D8D8;
    private static final int C_VAL_OFF  = 0xFF3A1818;

    private static final int ACC     = 0xFF8BE9FD;
    private static final int ACC_KEY = 0xFF4AF068;
    private static final int SEC_COLOR = 0xFF2E2E2E;

    private static final int W        = 540;
    private static final int TITLE_H  = 22;
    private static final int PAD      = 10;
    private static final int ROW_H     = 22;
    private static final int MSG_TOG_X = 130;
    private static final int MSG_TOG_W = 36;
    private static final int SEC_H     = 16;
    private static final int INFO_H   = 14;
    private static final int LABEL_X  = 18;
    private static final int VAL_X    = 330;
    private static final int VAL_W    = 190;
    private static final int BTN_H    = 16;
    private static final int BTN_GAP  = 6;

    private final Screen parent;
    private int px, py, panelH;
    private final List<Row> rows = new ArrayList<>();
    private Row draggingSlider = null;

    private EditBox soundBox;
    private int soundRowY = -1;
    private List<String> allSoundIds;
    private final List<String> dropdown = new ArrayList<>();
    private int dropdownScroll = 0;
    private static final int DROPDOWN_VISIBLE = 8;
    private static final int DROPDOWN_ROW_H   = 14;

    public ScoreMessageConfigScreen(Screen parent) {
        super(Component.literal("270/300 Score"));
        this.parent = parent;
        buildRows();
    }

    private void buildRows() {
        rows.clear();
        rows.add(Row.info("<time> = run time from dungeon start (e.g. 2m 34s)"));
        rows.add(Row.info("Client Message shows only to you + hovers your floor Personal Best"));

        rows.add(Row.section("270 score"));
        rows.add(Row.msg("Party Chat Message",
                () -> DataStore.settings.mapScore270MessageEnabled, v -> DataStore.settings.mapScore270MessageEnabled = v,
                () -> DataStore.settings.mapScore270Message, v -> DataStore.settings.mapScore270Message = v));
        rows.add(Row.msg("Title",
                () -> DataStore.settings.mapScore270Title, v -> DataStore.settings.mapScore270Title = v,
                () -> DataStore.settings.mapScore270TitleText, v -> DataStore.settings.mapScore270TitleText = v));
        rows.add(Row.msg("Client Message",
                () -> DataStore.settings.mapScore270ClientEnabled, v -> DataStore.settings.mapScore270ClientEnabled = v,
                () -> DataStore.settings.mapScore270ClientMessage, v -> DataStore.settings.mapScore270ClientMessage = v));

        rows.add(Row.section("300 score"));
        rows.add(Row.msg("Party Chat Message",
                () -> DataStore.settings.mapScore300MessageEnabled, v -> DataStore.settings.mapScore300MessageEnabled = v,
                () -> DataStore.settings.mapScore300Message, v -> DataStore.settings.mapScore300Message = v));
        rows.add(Row.msg("Title",
                () -> DataStore.settings.mapScore300Title, v -> DataStore.settings.mapScore300Title = v,
                () -> DataStore.settings.mapScore300TitleText, v -> DataStore.settings.mapScore300TitleText = v));
        rows.add(Row.msg("Client Message",
                () -> DataStore.settings.mapScore300ClientEnabled, v -> DataStore.settings.mapScore300ClientEnabled = v,
                () -> DataStore.settings.mapScore300ClientMessage, v -> DataStore.settings.mapScore300ClientMessage = v));

        rows.add(Row.section("title sound"));
        rows.add(Row.toggle("Play Sound",
                () -> DataStore.settings.mapScoreTitleSound, v -> DataStore.settings.mapScoreTitleSound = v, null));
        rows.add(Row.sound(() -> DataStore.settings.mapScoreTitleSound));
        rows.add(Row.slider("Volume",
                () -> DataStore.settings.mapScoreTitleVolume, v -> DataStore.settings.mapScoreTitleVolume = (float) v,
                0.0, 1.0, 0.1, () -> DataStore.settings.mapScoreTitleSound));
        rows.add(Row.slider("Pitch",
                () -> DataStore.settings.mapScoreTitlePitch, v -> DataStore.settings.mapScoreTitlePitch = (float) v,
                0.5, 2.0, 0.1, () -> DataStore.settings.mapScoreTitleSound));
        rows.add(Row.action("Test Sound",
                ScoreMessages::playConfiguredSound,
                () -> DataStore.settings.mapScoreTitleSound));
    }

    private int rowHeight(Row r) {
        return switch (r.type) {
            case SECTION -> SEC_H;
            case INFO    -> INFO_H;
            default      -> ROW_H;
        };
    }

    private List<Row> visibleRows() {
        List<Row> v = new ArrayList<>();
        for (Row r : rows) if (r.visible == null || r.visible.getAsBoolean()) v.add(r);
        return v;
    }

    @Override public boolean isPauseScreen()    { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override
    protected void init() {
        for (Row r : rows) {
            if (r.type != Row.Type.MSG) continue;
            EditBox b = new EditBox(font, 0, 0, 10, 10, Component.empty());
            b.setBordered(false);
            b.setMaxLength(200);
            b.setValue(r.getMsg.get());
            b.moveCursorToStart(false);
            b.setResponder(r.setMsg);
            r.box = b;
            addWidget(b);
        }
        soundBox = new EditBox(font, 0, 0, 10, 10, Component.empty());
        soundBox.setBordered(false);
        soundBox.setMaxLength(128);
        soundBox.setValue(DataStore.settings.mapScoreTitleSoundId);
        soundBox.moveCursorToStart(false);
        soundBox.setResponder(this::recomputeDropdown);
        addWidget(soundBox);
        recomputeDropdown(soundBox.getValue());
        recomputeLayout();
    }

    private void recomputeLayout() {
        int contentH = 0;
        for (Row r : visibleRows()) contentH += rowHeight(r);
        int bottomH = 2 * BTN_H + BTN_GAP;
        panelH = TITLE_H + PAD + contentH + PAD + bottomH + PAD;
        px = (width  - W) / 2;
        py = (height - panelH) / 2;
    }

    private void ensureSoundIds() {
        if (allSoundIds != null) return;
        try {
            allSoundIds = BuiltInRegistries.SOUND_EVENT.keySet().stream().map(Object::toString).sorted().toList();
        } catch (Throwable t) {
            allSoundIds = Arrays.asList(ScoreMessages.SOUND_OPTIONS);
        }
    }

    private void recomputeDropdown(String query) {
        ensureSoundIds();
        dropdown.clear();
        dropdownScroll = 0;
        String q = (query == null ? "" : query.toLowerCase().trim());
        if (q.isEmpty()) { dropdown.addAll(allSoundIds); return; }
        for (String id : allSoundIds) if (id.toLowerCase().contains(q)) dropdown.add(id);
    }

    private void focusBox(EditBox target) {
        for (Row r : rows) if (r.box != null) r.box.setFocused(r.box == target);
        if (soundBox != null) soundBox.setFocused(soundBox == target);
        setFocused(target);
        if (target != null) target.moveCursorToEnd(false);
        if (target == soundBox) recomputeDropdown(soundBox.getValue());
    }

    private void blurAll() {
        for (Row r : rows) if (r.box != null) r.box.setFocused(false);
        if (soundBox != null) {
            soundBox.setFocused(false);
            soundBox.setValue(DataStore.settings.mapScoreTitleSoundId);
            soundBox.moveCursorToStart(false);
        }
        if (getFocused() instanceof EditBox) setFocused(null);
    }

    private EditBox focusedBox() {
        for (Row r : rows) if (r.box != null && r.box.isFocused()) return r.box;
        if (soundBox != null && soundBox.isFocused()) return soundBox;
        return null;
    }

    private final OpenAnim openAnim = new OpenAnim();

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
        g.drawString(font, "// 270/300 Score", px + 54, py + (TITLE_H - 8) / 2, ACC, false);

        int ry = py + TITLE_H + PAD;
        for (Row r : visibleRows()) {
            drawRow(g, r, ry, mx, my, delta);
            ry += rowHeight(r);
        }

        int doneY = py + panelH - PAD - BTN_H;
        int hudY  = doneY - BTN_GAP - BTN_H;
        drawButton(g, px + PAD, hudY,  W - 2 * PAD, BTN_H, "Modify HUD", mx, my);
        drawButton(g, px + PAD, doneY, W - 2 * PAD, BTN_H, "Done", mx, my);

        drawDropdown(g, mx, my);

        openAnim.pop(g);
        super.render(g, mx, my, delta);
    }

    private void drawRow(GuiGraphics g, Row r, int ry, int mx, int my, float delta) {
        if (r.type == Row.Type.INFO) {
            g.drawString(font, "// " + r.label, px + 8, ry + (INFO_H - 8) / 2, SEC_COLOR, false);
            return;
        }
        if (r.type == Row.Type.SECTION) {
            int ty = ry + (SEC_H - 8) / 2;
            String lbl = "// " + r.label;
            g.drawString(font, lbl, px + 8, ty, SEC_COLOR, false);
            int lx = px + 8 + font.width(lbl) + 4;
            g.fill(lx, ty + 3, px + W - 8, ty + 4, 0xFF141414);
            return;
        }

        int rh = rowHeight(r);
        int textY = ry + (ROW_H - 8) / 2;
        boolean rowHov = mx >= px + 2 && mx < px + W - 2 && my >= ry && my < ry + rh;
        if (rowHov) g.fill(px + 2, ry, px + W - 2, ry + rh, 0xFF0E0E0E);

        g.drawString(font, "*",     px + PAD,     textY, ACC,     false);
        g.drawString(font, r.label, px + LABEL_X, textY, ACC_KEY, false);

        switch (r.type) {
            case TOGGLE -> {
                boolean on = r.getBool.getAsBoolean();
                String s = on ? "ON" : "OFF";
                int sx = px + VAL_X + (VAL_W - font.width(s)) / 2;
                g.drawString(font, s, sx, textY, on ? C_VAL_ON : C_VAL_OFF, false);
            }
            case MSG -> {
                boolean on = r.getBool.getAsBoolean();
                String s = on ? "ON" : "OFF";
                int togX = px + MSG_TOG_X;
                g.drawString(font, s, togX + (MSG_TOG_W - font.width(s)) / 2, textY, on ? C_VAL_ON : C_VAL_OFF, false);
                int bx = togX + MSG_TOG_W + 8;
                int bw = (px + W - PAD) - bx;
                int bh = ROW_H - 6, by = ry + 3;
                if (on && r.box != null) {
                    r.box.visible = true;
                    r.box.setX(bx + 4);
                    r.box.setY(by + (bh - 8) / 2);
                    r.box.setWidth(bw - 8);
                    g.fill(bx, by, bx + bw, by + bh, 0xFF111111);
                    g.renderOutline(bx, by, bw, bh, r.box.isFocused() ? ACC : C_BORDER);
                    if (r.box.getValue().isEmpty() && !r.box.isFocused()) {
                        g.drawString(font, "message... (use <time>)", bx + 6, by + (bh - 8) / 2, 0xFF555555, false);
                    }
                    r.box.render(g, mx, my, delta);
                } else if (r.box != null) {
                    r.box.visible = false;
                }
            }
            case SLIDER -> {
                double val = clamp(r.getDouble.getAsDouble(), r.min, r.max);
                double frac = (val - r.min) / (r.max - r.min);
                int tw = 120, th = 4;
                int tx = px + VAL_X + (VAL_W - tw) / 2 - 18;
                int ty = ry + (ROW_H - th) / 2;
                g.fill(tx, ty, tx + tw, ty + th, 0xFF2A2A2A);
                int hx = tx + (int) Math.round(tw * frac);
                g.fill(tx, ty, hx, ty + th, ACC);
                g.fill(hx - 2, ty - 3, hx + 3, ty + th + 3, ACC);
                g.drawString(font, String.format("%.1f", val), tx + tw + 8, textY, C_VAL_ON, false);
            }
            case ACTION -> {
                String s = "Click";
                int sx = px + VAL_X + (VAL_W - font.width(s)) / 2;
                boolean hov = mx >= px + VAL_X && mx < px + VAL_X + VAL_W && my >= ry && my < ry + rh;
                g.drawString(font, s, sx, textY, hov ? ACC : C_VAL_ON, false);
                if (hov) g.fill(px + VAL_X, ry + ROW_H - 2, px + VAL_X + VAL_W, ry + ROW_H - 1, ACC);
            }
            case SOUND -> {
                int bx = px + VAL_X, bw = VAL_W, bh = ROW_H - 4, by = ry + 2;
                boolean focused = soundBox != null && soundBox.isFocused();
                g.fill(bx, by, bx + bw, by + bh, 0xFF111111);
                g.renderOutline(bx, by, bw, bh, focused ? ACC : C_BORDER);
                if (soundBox != null) {
                    soundBox.setX(bx + 4);
                    soundBox.setY(by + (bh - 8) / 2);
                    soundBox.setWidth(bw - 8);
                    soundBox.render(g, mx, my, delta);
                }
                soundRowY = ry;
            }
            default -> {}
        }
    }

    private void drawDropdown(GuiGraphics g, int mx, int my) {
        if (soundBox == null || !soundBox.isFocused() || dropdown.isEmpty() || soundRowY <= 0) return;
        int dx = px + LABEL_X;
        int dw = (px + W - PAD) - dx;
        int dyTop = soundRowY + ROW_H;
        int visible = Math.min(DROPDOWN_VISIBLE, dropdown.size());
        int dh = visible * DROPDOWN_ROW_H + 2;
        int maxScroll = Math.max(0, dropdown.size() - DROPDOWN_VISIBLE);
        dropdownScroll = Math.max(0, Math.min(maxScroll, dropdownScroll));

        g.fill(dx, dyTop, dx + dw, dyTop + dh, 0xFF0A0A0A);
        g.renderOutline(dx, dyTop, dw, dh, C_BORDER);
        g.enableScissor(dx + 1, dyTop + 1, dx + dw - 1, dyTop + dh - 1);
        int textRightPad = (maxScroll > 0) ? 8 : 4;
        for (int i = 0; i < visible; i++) {
            int idx = i + dropdownScroll;
            if (idx >= dropdown.size()) break;
            int iy = dyTop + 1 + i * DROPDOWN_ROW_H;
            boolean hov = mx >= dx && mx < dx + dw && my >= iy && my < iy + DROPDOWN_ROW_H;
            if (hov) g.fill(dx + 1, iy, dx + dw - 1, iy + DROPDOWN_ROW_H, 0xFF181818);
            String s = dropdown.get(idx);
            int maxW = dw - 8 - textRightPad;
            if (font.width(s) > maxW) {
                String fit = font.plainSubstrByWidth(s, Math.max(0, maxW - font.width("...")));
                s = fit + "...";
            }
            g.drawString(font, s, dx + 4, iy + (DROPDOWN_ROW_H - 8) / 2, hov ? ACC : C_VAL_ON, false);
        }
        g.disableScissor();
        if (maxScroll > 0) {
            int trX = dx + dw - 3, trH = dh - 4;
            int thumbH = Math.max(10, trH * DROPDOWN_VISIBLE / dropdown.size());
            int thumbY = dyTop + 2 + (trH - thumbH) * dropdownScroll / maxScroll;
            g.fill(trX, dyTop + 2, trX + 2, dyTop + 2 + trH, 0xFF1A1A1A);
            g.fill(trX, thumbY,    trX + 2, thumbY + thumbH, 0xFF333333);
        }
    }

    private void drawButton(GuiGraphics g, int x, int y, int w, int h, String txt, int mx, int my) {
        boolean hov = mx >= x && mx < x + w && my >= y && my < y + h;
        g.fill(x, y, x + w, y + h, hov ? 0xFF1A1A1A : 0xFF111111);
        g.renderOutline(x, y, w, h, hov ? ACC : C_BORDER);
        g.drawString(font, txt, x + (w - font.width(txt)) / 2, y + (h - 8) / 2, hov ? ACC : C_VAL_ON, false);
    }

    private static void drawCircle(GuiGraphics g, int cx, int cy, int color) {
        g.fill(cx - 2, cy - 1, cx + 3, cy + 2, color);
        g.fill(cx - 1, cy - 2, cx + 2, cy + 3, color);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        int mx = (int) event.x(), my = (int) event.y();
        if (event.button() != 0) return super.mouseClicked(event, isDoubleClick);

        if (soundBox != null && soundBox.isFocused() && !dropdown.isEmpty() && soundRowY > 0) {
            int dx = px + LABEL_X, dw = (px + W - PAD) - dx, dyTop = soundRowY + ROW_H;
            int visible = Math.min(DROPDOWN_VISIBLE, dropdown.size());
            if (mx >= dx && mx < dx + dw && my >= dyTop && my < dyTop + visible * DROPDOWN_ROW_H + 2) {
                int idx = (my - dyTop - 1) / DROPDOWN_ROW_H + dropdownScroll;
                if (idx >= 0 && idx < dropdown.size()) {
                    String picked = dropdown.get(idx);
                    DataStore.settings.mapScoreTitleSoundId = picked;
                    DataStore.saveSettings();
                    soundBox.setValue(picked);
                    soundBox.moveCursorToStart(false);
                    blurAll();
                    return true;
                }
            }
        }

        int dyc = py + TITLE_H / 2;
        if (my >= dyc - 4 && my <= dyc + 4 && mx >= px + 8 && mx <= px + 17) { onClose(); return true; }
        if (mx < px || mx >= px + W || my < py || my >= py + panelH) { onClose(); return true; }

        int doneY = py + panelH - PAD - BTN_H;
        int hudY  = doneY - BTN_GAP - BTN_H;
        if (mx >= px + PAD && mx < px + W - PAD) {
            if (my >= hudY  && my < hudY  + BTN_H) { blurAll(); Minecraft.getInstance().setScreen(new HudEditScreen(this)); return true; }
            if (my >= doneY && my < doneY + BTN_H) { onClose(); return true; }
        }

        int ry = py + TITLE_H + PAD;
        for (Row r : visibleRows()) {
            int rh = rowHeight(r);
            if (my >= ry && my < ry + rh) {
                if (handleRowClick(r, mx, my, ry)) return true;
            }
            ry += rh;
        }

        if (focusedBox() != null) blurAll();
        return super.mouseClicked(event, isDoubleClick);
    }

    private boolean handleRowClick(Row r, int mx, int my, int ry) {
        switch (r.type) {
            case TOGGLE -> {
                if (mx >= px + VAL_X && mx < px + VAL_X + VAL_W) {
                    r.setBool.accept(!r.getBool.getAsBoolean());
                    DataStore.saveSettings();
                    return true;
                }
            }
            case MSG -> {
                int togX = px + MSG_TOG_X;
                if (mx >= togX && mx < togX + MSG_TOG_W) {
                    boolean now = !r.getBool.getAsBoolean();
                    r.setBool.accept(now);
                    if (!now && r.box != null) r.box.setFocused(false);
                    DataStore.saveSettings();
                    return true;
                }
                if (r.getBool.getAsBoolean() && r.box != null && mx >= togX + MSG_TOG_W + 8) {
                    focusBox(r.box);
                    return true;
                }
            }
            case SOUND -> {
                if (mx >= px + VAL_X && mx < px + VAL_X + VAL_W) { focusBox(soundBox); return true; }
            }
            case ACTION -> {
                if (mx >= px + VAL_X && mx < px + VAL_X + VAL_W) { r.action.run(); return true; }
            }
            case SLIDER -> {
                int tw = 120, tx = px + VAL_X + (VAL_W - tw) / 2 - 18;
                if (mx >= tx - 4 && mx < tx + tw + 4) {
                    draggingSlider = r;
                    updateSlider(r, mx, tx, tw);
                    DataStore.saveSettings();
                    return true;
                }
            }
            default -> {}
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (draggingSlider != null && event.button() == 0) {
            int tw = 120, tx = px + VAL_X + (VAL_W - tw) / 2 - 18;
            updateSlider(draggingSlider, (int) event.x(), tx, tw);
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (draggingSlider != null && event.button() == 0) {
            DataStore.saveSettings();
            draggingSlider = null;
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (soundBox != null && soundBox.isFocused() && !dropdown.isEmpty() && soundRowY > 0) {
            int dx = px + LABEL_X, dw = (px + W - PAD) - dx, dyTop = soundRowY + ROW_H;
            int visible = Math.min(DROPDOWN_VISIBLE, dropdown.size());
            int dh = visible * DROPDOWN_ROW_H + 2;
            if (mx >= dx && mx < dx + dw && my >= dyTop && my < dyTop + dh) {
                int maxScroll = Math.max(0, dropdown.size() - DROPDOWN_VISIBLE);
                dropdownScroll = (int) Math.max(0, Math.min(maxScroll, dropdownScroll - sy));
                return true;
            }
        }
        return super.mouseScrolled(mx, my, sx, sy);
    }

    private void updateSlider(Row r, int mouseX, int tx, int tw) {
        double frac = clamp((mouseX - tx) / (double) tw, 0, 1);
        double raw = r.min + frac * (r.max - r.min);
        double snapped = r.min + Math.round((raw - r.min) / r.step) * r.step;
        r.setDouble.accept(clamp(snapped, r.min, r.max));
    }

    private static double clamp(double v, double lo, double hi) { return v < lo ? lo : (v > hi ? hi : v); }

    @Override
    public boolean keyPressed(KeyEvent event) {
        EditBox fb = focusedBox();
        if (fb != null) {
            if (event.key() == GLFW.GLFW_KEY_ESCAPE) { blurAll(); return true; }
            if (event.key() == GLFW.GLFW_KEY_ENTER) {
                if (fb == soundBox) {
                    String typed = soundBox.getValue();
                    if (typed != null && !typed.isBlank() && Identifier.tryParse(typed) != null) {
                        DataStore.settings.mapScoreTitleSoundId = typed;
                    }
                }
                DataStore.saveSettings();
                blurAll();
                return true;
            }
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

    private static final class Row {
        enum Type { SECTION, INFO, TOGGLE, MSG, SOUND, SLIDER, ACTION }
        final Type type;
        final String label;
        final BooleanSupplier visible;
        BooleanSupplier getBool;
        Consumer<Boolean> setBool;
        Supplier<String> getMsg;
        Consumer<String> setMsg;
        EditBox box;
        DoubleSupplier getDouble;
        DoubleConsumer setDouble;
        double min, max, step;
        Runnable action;

        private Row(Type t, String label, BooleanSupplier visible) {
            this.type = t; this.label = label; this.visible = visible;
        }

        static Row section(String label) { return new Row(Type.SECTION, label, null); }
        static Row info(String label)    { return new Row(Type.INFO, label, null); }

        static Row toggle(String label, BooleanSupplier g, Consumer<Boolean> s, BooleanSupplier visible) {
            Row r = new Row(Type.TOGGLE, label, visible); r.getBool = g; r.setBool = s; return r;
        }
        static Row msg(String label, BooleanSupplier g, Consumer<Boolean> s, Supplier<String> gm, Consumer<String> sm) {
            Row r = new Row(Type.MSG, label, null); r.getBool = g; r.setBool = s; r.getMsg = gm; r.setMsg = sm; return r;
        }
        static Row sound(BooleanSupplier visible) { return new Row(Type.SOUND, "Sound", visible); }
        static Row slider(String label, DoubleSupplier g, DoubleConsumer s, double min, double max, double step, BooleanSupplier visible) {
            Row r = new Row(Type.SLIDER, label, visible); r.getDouble = g; r.setDouble = s; r.min = min; r.max = max; r.step = step; return r;
        }
        static Row action(String label, Runnable a, BooleanSupplier visible) {
            Row r = new Row(Type.ACTION, label, visible); r.action = a; return r;
        }
    }
}
