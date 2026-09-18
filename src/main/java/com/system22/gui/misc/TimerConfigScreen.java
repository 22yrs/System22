package com.system22.gui.misc;

import com.system22.data.DataStore;
import com.system22.feature.general.Timer;
import com.system22.gui.ColorPickerScreen;
import com.system22.gui.HudEditScreen;
import com.system22.util.GuiUtil;
import com.system22.util.OpenAnim;
import com.system22.util.SoundUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

public class TimerConfigScreen extends Screen {

    private static final int C_BG       = 0xFF0D0D0D;
    private static final int C_BORDER   = 0xFF1C1C1C;
    private static final int C_TITLEBAR = 0xFF141414;
    private static final int C_VAL_ON   = 0xFFD8D8D8;
    private static final int C_VAL_OFF  = 0xFF3A1818;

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
    private Row draggingSlider = null;

    private EditBox popupTextBox;
    private int popupTextRowY = -1;

    private EditBox soundBox;
    private int soundRowY = -1;
    private List<String> allSoundIds;
    private final List<String> dropdown = new ArrayList<>();
    private int dropdownScroll = 0;
    private static final int DROPDOWN_VISIBLE = 8;
    private static final int DROPDOWN_ROW_H   = 14;

    public TimerConfigScreen(Screen parent) {
        super(Component.literal("Timer"));
        this.parent = parent;
        buildRows();
    }

    private void buildRows() {
        rows.clear();
        rows.add(Row.text());
        rows.add(Row.slider("Popup Display Time",
                () -> DataStore.settings.timerPopupTime,
                v -> DataStore.settings.timerPopupTime = (float) v,
                0.5, 10.0, 0.5,
                "s",
                null));
        rows.add(Row.color("HUD Color",
                () -> DataStore.settings.timerColor,
                v -> DataStore.settings.timerColor = v,
                0xFFFFFFFF,
                null));
        rows.add(Row.color("Popup Color",
                () -> DataStore.settings.timerPopupColor,
                v -> DataStore.settings.timerPopupColor = v,
                0xFFFFFFFF,
                null));
        rows.add(Row.toggle("Play Sound",
                () -> DataStore.settings.timerPopupSound,
                v -> DataStore.settings.timerPopupSound = v,
                null));
        rows.add(Row.sound(() -> DataStore.settings.timerPopupSound));
        rows.add(Row.slider("Volume",
                () -> DataStore.settings.timerPopupVolume,
                v -> DataStore.settings.timerPopupVolume = (float) v,
                0.0, 1.0, 0.1, "",
                () -> DataStore.settings.timerPopupSound));
        rows.add(Row.slider("Pitch",
                () -> DataStore.settings.timerPopupPitch,
                v -> DataStore.settings.timerPopupPitch = (float) v,
                0.5, 2.0, 0.1, "",
                () -> DataStore.settings.timerPopupSound));
        rows.add(Row.action("Test Sound",
                Timer::playConfiguredSound,
                () -> DataStore.settings.timerPopupSound));
    }

    private void ensureSoundIds() {
        if (allSoundIds != null) return;
        List<String> ids = new ArrayList<>(SoundUtil.customSoundFiles());
        BuiltInRegistries.SOUND_EVENT.keySet().stream().map(Object::toString).sorted().forEach(ids::add);
        allSoundIds = ids;
    }

    private void recomputeDropdown(String query) {
        ensureSoundIds();
        dropdown.clear();
        dropdownScroll = 0;
        String q = (query == null ? "" : query.toLowerCase(Locale.ROOT).trim());
        if (q.isEmpty()) {
            dropdown.addAll(allSoundIds);
            return;
        }
        for (String id : allSoundIds) {
            if (id.toLowerCase(Locale.ROOT).contains(q)) dropdown.add(id);
        }
    }

    private final List<Row> visibleCache = new ArrayList<>();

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
        popupTextBox = new EditBox(font, 0, 0, 10, 10, Component.empty());
        popupTextBox.setBordered(false);
        popupTextBox.setMaxLength(64);
        popupTextBox.setValue(DataStore.settings.timerPopupText);
        popupTextBox.moveCursorToStart(false);
        popupTextBox.setResponder(s -> DataStore.settings.timerPopupText = s);
        addWidget(popupTextBox);

        soundBox = new EditBox(font, 0, 0, 10, 10, Component.empty());
        soundBox.setBordered(false);
        soundBox.setMaxLength(128);
        soundBox.setValue(DataStore.settings.timerPopupSoundId);
        soundBox.moveCursorToStart(false);
        soundBox.setResponder(this::recomputeDropdown);
        addWidget(soundBox);
        recomputeDropdown(soundBox.getValue());
    }

    private void focusSoundBox() {
        soundBox.setFocused(true);
        setFocused(soundBox);
        soundBox.moveCursorToEnd(false);
        soundBox.setHighlightPos(0);
        recomputeDropdown(soundBox.getValue());
    }

    private void blurSoundBox() {
        soundBox.setFocused(false);
        if (getFocused() == soundBox) setFocused(null);
        soundBox.setValue(DataStore.settings.timerPopupSoundId);
        soundBox.moveCursorToStart(false);
    }

    private void focusPopupTextBox() {
        popupTextBox.setFocused(true);
        setFocused(popupTextBox);
        popupTextBox.moveCursorToEnd(false);
        popupTextBox.setHighlightPos(0);
    }

    private void blurPopupTextBox() {
        popupTextBox.setFocused(false);
        if (getFocused() == popupTextBox) setFocused(null);
    }

    private void blurAllBoxes() {
        if (soundBox != null && soundBox.isFocused()) blurSoundBox();
        if (popupTextBox != null && popupTextBox.isFocused()) blurPopupTextBox();
    }

    private void recomputeLayout() {
        List<Row> v = visibleRows();
        panelH = TITLE_H + PAD + v.size() * ROW_H + PAD + BTN_H + PAD + BTN_H + PAD;
        px = (width  - W) / 2;
        py = (height - panelH) / 2;
    }

    private final OpenAnim openAnim = new OpenAnim();

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        recomputeLayout();
        g.fill(0, 0, width, height, 0x80000000);
        openAnim.push(g, px + W / 2f, py + panelH / 2f);
        GuiUtil.drawPanelChrome(g, px, py, W, panelH, TITLE_H, C_BORDER, C_BG, C_TITLEBAR);
        g.text(font, "// Timer", px + 54, py + (TITLE_H - 8) / 2, ACC, false);

        soundRowY = -1;
        popupTextRowY = -1;
        List<Row> v = visibleRows();
        for (int i = 0; i < v.size(); i++) {
            Row r = v.get(i);
            int ry = py + TITLE_H + PAD + i * ROW_H;
            int textY = ry + (ROW_H - 8) / 2;

            boolean rowHov = mx >= px + 2 && mx < px + W - 2 && my >= ry && my < ry + ROW_H;
            if (rowHov) g.fill(px + 2, ry, px + W - 2, ry + ROW_H, 0xFF111111);

            g.text(font, "*",     px + PAD,     textY, ACC,     false);
            g.text(font, r.label, px + LABEL_X, textY, ACC_KEY, false);

            if (r.type == Row.Type.TOGGLE) {
                boolean on = r.getBool.getAsBoolean();
                String  s  = on ? "ON" : "OFF";
                int     sx = px + VAL_X + (VAL_W - font.width(s)) / 2;
                boolean hov = mx >= px + VAL_X && mx < px + VAL_X + VAL_W
                            && my >= ry && my < ry + ROW_H;
                g.text(font, s, sx, textY, on ? C_VAL_ON : C_VAL_OFF, false);
                if (hov) g.fill(px + VAL_X, ry + ROW_H - 2, px + VAL_X + VAL_W, ry + ROW_H - 1, ACC);
            } else if (r.type == Row.Type.COLOR) {
                int argb = r.getInt.getAsInt();
                int sw = 56, sh = 10;
                int sx = px + VAL_X + (VAL_W - sw) / 2;
                int sy = ry + (ROW_H - sh) / 2;
                GuiUtil.drawCheckerboard(g, sx, sy, sw, sh);
                g.fill(sx, sy, sx + sw, sy + sh, argb);
                boolean hov = mx >= sx - 4 && mx < sx + sw + 4 && my >= ry && my < ry + ROW_H;
                g.outline(sx - 1, sy - 1, sw + 2, sh + 2, hov ? ACC : C_BORDER);
            } else if (r.type == Row.Type.SLIDER) {
                double val = GuiUtil.clamp(r.getDouble.getAsDouble(), r.min, r.max);
                double frac = (val - r.min) / (r.max - r.min);
                int tw = 120, th = 4;
                int tx = px + VAL_X + (VAL_W - tw) / 2 - 18;
                int ty = ry + (ROW_H - th) / 2;
                g.fill(tx, ty, tx + tw, ty + th, 0xFF2A2A2A);
                int hx = tx + (int) Math.round(tw * frac);
                g.fill(tx, ty, hx, ty + th, ACC);
                g.fill(hx - 2, ty - 3, hx + 3, ty + th + 3, ACC);
                String txt = String.format(Locale.US, "%.1f%s", val, r.suffix);
                g.text(font, txt, tx + tw + 8, textY, C_VAL_ON, false);
            } else if (r.type == Row.Type.ACTION) {
                String s = "Click";
                int sx = px + VAL_X + (VAL_W - font.width(s)) / 2;
                boolean hov = mx >= px + VAL_X && mx < px + VAL_X + VAL_W
                            && my >= ry && my < ry + ROW_H;
                g.text(font, s, sx, textY, hov ? ACC : C_VAL_ON, false);
                if (hov) g.fill(px + VAL_X, ry + ROW_H - 2, px + VAL_X + VAL_W, ry + ROW_H - 1, ACC);
            } else if (r.type == Row.Type.SOUND) {
                int bx = px + VAL_X;
                int bw = VAL_W;
                int bh = ROW_H - 4;
                int by = ry + 2;
                boolean focused = soundBox != null && soundBox.isFocused();
                g.fill(bx, by, bx + bw, by + bh, 0xFF111111);
                g.outline(bx, by, bw, bh, focused ? ACC : C_BORDER);
                if (soundBox != null) {
                    soundBox.setX(bx + 4);
                    soundBox.setY(by + (bh - 8) / 2);
                    soundBox.setWidth(bw - 8);
                    soundBox.extractRenderState(g, mx, my, delta);
                }
                soundRowY = ry;
            } else if (r.type == Row.Type.TEXT) {
                int bx = px + VAL_X;
                int bw = VAL_W;
                int bh = ROW_H - 4;
                int by = ry + 2;
                boolean focused = popupTextBox != null && popupTextBox.isFocused();
                g.fill(bx, by, bx + bw, by + bh, 0xFF111111);
                g.outline(bx, by, bw, bh, focused ? ACC : C_BORDER);
                if (popupTextBox != null) {
                    popupTextBox.setX(bx + 4);
                    popupTextBox.setY(by + (bh - 8) / 2);
                    popupTextBox.setWidth(bw - 8);
                    popupTextBox.extractRenderState(g, mx, my, delta);
                }
                popupTextRowY = ry;
            }
        }

        int doneY = py + panelH - PAD - BTN_H;
        int hudY  = doneY - PAD - BTN_H;
        GuiUtil.drawButton(g, font, px + PAD, hudY,  W - 2 * PAD, BTN_H, "HUD Editor", mx, my, ACC, C_BORDER, C_VAL_ON);
        GuiUtil.drawButton(g, font, px + PAD, doneY, W - 2 * PAD, BTN_H, "Done",       mx, my, ACC, C_BORDER, C_VAL_ON);

        if (soundBox != null && soundBox.isFocused() && !dropdown.isEmpty() && soundRowY > 0) {
            int dx = px + LABEL_X;
            int dw = (px + W - PAD) - dx;
            int dyTop = soundRowY + ROW_H;
            int visible = Math.min(DROPDOWN_VISIBLE, dropdown.size());
            int dh = visible * DROPDOWN_ROW_H + 2;
            int maxScroll = Math.max(0, dropdown.size() - DROPDOWN_VISIBLE);
            dropdownScroll = Math.max(0, Math.min(maxScroll, dropdownScroll));

            g.fill(dx, dyTop, dx + dw, dyTop + dh, 0xFF0A0A0A);
            g.outline(dx, dyTop, dw, dh, C_BORDER);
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
                    String suffix = "...";
                    int suffixW = font.width(suffix);
                    String fit = font.plainSubstrByWidth(s, Math.max(0, maxW - suffixW));
                    s = fit + suffix;
                }
                g.text(font, s, dx + 4, iy + (DROPDOWN_ROW_H - 8) / 2,
                        hov ? ACC : C_VAL_ON, false);
            }
            g.disableScissor();
            if (maxScroll > 0) {
                int trX = dx + dw - 3;
                int trH = dh - 4;
                int thumbH = Math.max(10, trH * DROPDOWN_VISIBLE / dropdown.size());
                int thumbY = dyTop + 2 + (trH - thumbH) * dropdownScroll / maxScroll;
                g.fill(trX, dyTop + 2, trX + 2, dyTop + 2 + trH, 0xFF1A1A1A);
                g.fill(trX, thumbY,    trX + 2, thumbY + thumbH, 0xFF333333);
            }
        }

        openAnim.pop(g);
        super.extractRenderState(g, mx, my, delta);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        int mx = (int) event.x(), my = (int) event.y();
        if (event.button() == 0) {
            if (soundBox != null && soundBox.isFocused() && !dropdown.isEmpty() && soundRowY > 0) {
                int dx = px + LABEL_X, dw = (px + W - PAD) - dx, dyTop = soundRowY + ROW_H;
                int visible = Math.min(DROPDOWN_VISIBLE, dropdown.size());
                if (mx >= dx && mx < dx + dw && my >= dyTop && my < dyTop + visible * DROPDOWN_ROW_H + 2) {
                    int row = (my - dyTop - 1) / DROPDOWN_ROW_H;
                    int idx = row + dropdownScroll;
                    if (idx >= 0 && idx < dropdown.size()) {
                        String picked = dropdown.get(idx);
                        DataStore.settings.timerPopupSoundId = picked;
                        DataStore.saveSettings();
                        soundBox.setValue(picked);
                        soundBox.moveCursorToStart(false);
                        soundBox.setFocused(false);
                        setFocused(null);
                        return true;
                    }
                }
            }
            int dy = py + TITLE_H / 2;
            if (my >= dy - 4 && my <= dy + 4 && mx >= px + 8 && mx <= px + 17) {
                onClose(); return true;
            }
            if (mx < px || mx >= px + W || my < py || my >= py + panelH) {
                onClose(); return true;
            }
            if (soundRowY > 0 && my >= soundRowY && my < soundRowY + ROW_H
                && mx >= px + VAL_X && mx < px + VAL_X + VAL_W) {
                if (soundBox != null) { blurPopupTextBox(); focusSoundBox(); }
                return true;
            }
            if (popupTextRowY > 0 && my >= popupTextRowY && my < popupTextRowY + ROW_H
                && mx >= px + VAL_X && mx < px + VAL_X + VAL_W) {
                if (popupTextBox != null) { blurSoundBox(); focusPopupTextBox(); }
                return true;
            }
            blurAllBoxes();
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
                } else if (r.type == Row.Type.COLOR) {
                    int sw = 56;
                    int sx = px + VAL_X + (VAL_W - sw) / 2;
                    if (mx >= sx - 4 && mx < sx + sw + 4) {
                        Minecraft.getInstance().setScreen(new ColorPickerScreen(
                                this, r.label, r.getInt, r.setInt, r.defaultColor, true));
                        return true;
                    }
                } else if (r.type == Row.Type.SLIDER) {
                    int tw = 120;
                    int tx = px + VAL_X + (VAL_W - tw) / 2 - 18;
                    if (mx >= tx - 4 && mx < tx + tw + 4) {
                        draggingSlider = r;
                        updateSlider(r, mx, tx, tw);
                        return true;
                    }
                } else if (r.type == Row.Type.ACTION) {
                    if (mx >= px + VAL_X && mx < px + VAL_X + VAL_W) {
                        r.action.run();
                        return true;
                    }
                }
            }
            int doneY = py + panelH - PAD - BTN_H;
            int hudY  = doneY - PAD - BTN_H;
            if (mx >= px + PAD && mx < px + W - PAD) {
                if (my >= hudY && my < hudY + BTN_H) {
                    Minecraft.getInstance().setScreen(new HudEditScreen(this));
                    return true;
                }
                if (my >= doneY && my < doneY + BTN_H) { onClose(); return true; }
            }
        }
        return super.mouseClicked(event, isDoubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        if (draggingSlider != null && event.button() == 0) {
            int tw = 120;
            int tx = px + VAL_X + (VAL_W - tw) / 2 - 18;
            updateSlider(draggingSlider, (int) event.x(), tx, tw);
            return true;
        }
        return super.mouseDragged(event, deltaX, deltaY);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (soundBox != null && soundBox.isFocused() && soundRowY <= 0) blurSoundBox();
        if (soundBox != null && soundBox.isFocused() && !dropdown.isEmpty() && soundRowY > 0) {
            int dx = px + LABEL_X, dw = (px + W - PAD) - dx, dyTop = soundRowY + ROW_H;
            int visible = Math.min(DROPDOWN_VISIBLE, dropdown.size());
            int dh = visible * DROPDOWN_ROW_H + 2;
            if (mx >= dx && mx < dx + dw && my >= dyTop && my < dyTop + dh) {
                int maxScroll = Math.max(0, dropdown.size() - DROPDOWN_VISIBLE);
                dropdownScroll = Math.max(0, Math.min(maxScroll, dropdownScroll - GuiUtil.scrollSteps(sy)));
                return true;
            }
        }
        return super.mouseScrolled(mx, my, sx, sy);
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

    private static void updateSlider(Row r, int mouseX, int tx, int tw) {
        double frac = GuiUtil.clamp01((mouseX - tx) / (double) tw);
        double raw = r.min + frac * (r.max - r.min);
        double steps = Math.round((raw - r.min) / r.step);
        double snapped = r.min + steps * r.step;
        snapped = GuiUtil.clamp(snapped, r.min, r.max);
        r.setDouble.accept(snapped);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (soundBox != null && soundBox.isFocused()) {
            if (event.key() == GLFW.GLFW_KEY_ENTER) {
                String typed = soundBox.getValue();
                if (typed != null && !typed.isBlank()
                        && (typed.endsWith(".ogg") || Identifier.tryParse(typed) != null)) {
                    DataStore.settings.timerPopupSoundId = typed;
                    DataStore.saveSettings();
                }
                blurSoundBox();
                return true;
            }
            if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
                blurSoundBox();
                return true;
            }
            return super.keyPressed(event);
        }
        if (popupTextBox != null && popupTextBox.isFocused()) {
            if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_ESCAPE) {
                blurPopupTextBox();
                DataStore.saveSettings();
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

    private static final class Row {
        enum Type { TOGGLE, COLOR, SLIDER, ACTION, SOUND, TEXT }
        final Type type;
        final String label;
        final BooleanSupplier visible;
        BooleanSupplier getBool;
        Consumer<Boolean> setBool;
        IntSupplier getInt;
        IntConsumer setInt;
        int defaultColor;
        DoubleSupplier getDouble;
        DoubleConsumer setDouble;
        double min, max, step;
        String suffix = "";
        Runnable action;

        private Row(Type t, String label, BooleanSupplier visible) {
            this.type = t; this.label = label; this.visible = visible;
        }

        static Row toggle(String label, BooleanSupplier g, Consumer<Boolean> s, BooleanSupplier visible) {
            Row r = new Row(Type.TOGGLE, label, visible);
            r.getBool = g; r.setBool = s;
            return r;
        }

        static Row color(String label, IntSupplier g, IntConsumer s, int defaultColor, BooleanSupplier visible) {
            Row r = new Row(Type.COLOR, label, visible);
            r.getInt = g; r.setInt = s; r.defaultColor = defaultColor;
            return r;
        }

        static Row slider(String label, DoubleSupplier g, DoubleConsumer s,
                          double min, double max, double step, String suffix, BooleanSupplier visible) {
            Row r = new Row(Type.SLIDER, label, visible);
            r.getDouble = g; r.setDouble = s;
            r.min = min; r.max = max; r.step = step; r.suffix = suffix;
            return r;
        }

        static Row action(String label, Runnable a, BooleanSupplier visible) {
            Row r = new Row(Type.ACTION, label, visible);
            r.action = a;
            return r;
        }

        static Row sound(BooleanSupplier visible) {
            return new Row(Type.SOUND, "Sound", visible);
        }

        static Row text() {
            return new Row(Type.TEXT, "Popup Text", null);
        }
    }
}
