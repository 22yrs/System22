package com.system22.gui;

import com.system22.data.DataStore;
import com.system22.feature.general.PetSwapTitle;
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
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * Configurator for Pet Swap Title. Mirrors GyroWandConfigScreen styling.
 * Slider uses a configurable min/max/step (0.1s–2.0s, step 0.1).
 */
public class PetSwapTitleConfigScreen extends Screen {

    private static final int C_BG       = 0xFF0D0D0D;
    private static final int C_BORDER   = 0xFF1C1C1C;
    private static final int C_TITLEBAR = 0xFF141414;
    private static final int C_VAL_ON   = 0xFFD8D8D8;
    private static final int C_VAL_OFF  = 0xFF3A1818;

    private static final int ACC        = 0xFF4AF068; // General tab green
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

    private EditBox soundBox;
    private int soundRowY = -1;       // y position of the sound row (updated each render)
    private List<String> allSoundIds; // cached from BuiltInRegistries on first use
    private final List<String> dropdown = new ArrayList<>();
    private int dropdownScroll = 0;
    private static final int DROPDOWN_VISIBLE = 8;  // rows shown at once
    private static final int DROPDOWN_ROW_H   = 14; // taller rows for readability

    public PetSwapTitleConfigScreen(Screen parent) {
        super(Component.literal("Pet Swap Title"));
        this.parent = parent;
        buildRows();
    }

    private void buildRows() {
        rows.clear();
        rows.add(Row.slider("Display Time",
                () -> DataStore.settings.petSwapTitleTime,
                v -> DataStore.settings.petSwapTitleTime = (float) v,
                0.1, 2.0, 0.1,
                "s",
                null));
        rows.add(Row.toggle("Use Rarity Color",
                () -> DataStore.settings.petSwapTitleUseRarity,
                v -> DataStore.settings.petSwapTitleUseRarity = v,
                null));
        rows.add(Row.color("Display Color",
                () -> DataStore.settings.petSwapTitleColor,
                v -> DataStore.settings.petSwapTitleColor = v,
                0xFFFFFFFF,
                () -> !DataStore.settings.petSwapTitleUseRarity));
        rows.add(Row.toggle("Play Sound",
                () -> DataStore.settings.petSwapTitleSound,
                v -> DataStore.settings.petSwapTitleSound = v,
                null));
        rows.add(Row.sound(() -> DataStore.settings.petSwapTitleSound));
        rows.add(Row.slider("Volume",
                () -> DataStore.settings.petSwapTitleVolume,
                v -> DataStore.settings.petSwapTitleVolume = (float) v,
                0.0, 1.0, 0.1, "",
                () -> DataStore.settings.petSwapTitleSound));
        rows.add(Row.slider("Pitch",
                () -> DataStore.settings.petSwapTitlePitch,
                v -> DataStore.settings.petSwapTitlePitch = (float) v,
                0.0, 1.0, 0.1, "",
                () -> DataStore.settings.petSwapTitleSound));
        rows.add(Row.action("Test Sound",
                PetSwapTitle::playConfiguredSound,
                () -> DataStore.settings.petSwapTitleSound));
        rows.add(Row.action("Open HUD Editor",
                () -> Minecraft.getInstance().setScreen(new HudEditScreen(this)),
                null));
    }

    private void ensureSoundIds() {
        if (allSoundIds != null) return;
        try {
            allSoundIds = BuiltInRegistries.SOUND_EVENT.keySet().stream()
                    .map(id -> id.toString())
                    .sorted()
                    .toList();
        } catch (Throwable t) {
            allSoundIds = Arrays.asList(PetSwapTitle.SOUND_OPTIONS);
        }
    }

    private void recomputeDropdown(String query) {
        ensureSoundIds();
        dropdown.clear();
        dropdownScroll = 0;
        String q = (query == null ? "" : query.toLowerCase().trim());
        if (q.isEmpty()) {
            dropdown.addAll(allSoundIds);
            return;
        }
        for (String id : allSoundIds) {
            if (id.toLowerCase().contains(q)) dropdown.add(id);
        }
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
        recomputeLayout();
        soundBox = new EditBox(font, 0, 0, 10, 10, Component.empty());
        soundBox.setBordered(false);
        soundBox.setMaxLength(128);
        soundBox.setValue(DataStore.settings.petSwapTitleSoundId);
        soundBox.moveCursorToStart(false);
        // Responder is a search-only filter; settings are written by dropdown pick
        // or Enter, never by partial keystrokes.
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
        soundBox.setValue(DataStore.settings.petSwapTitleSoundId);
        soundBox.moveCursorToStart(false);
    }

    private void recomputeLayout() {
        List<Row> v = visibleRows();
        panelH = TITLE_H + PAD + v.size() * ROW_H + PAD + BTN_H + PAD;
        px = (width  - W) / 2;
        py = (height - panelH) / 2;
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
        g.drawString(font, "// pet swap title", px + 54, py + (TITLE_H - 8) / 2, ACC, false);

        List<Row> v = visibleRows();
        for (int i = 0; i < v.size(); i++) {
            Row r = v.get(i);
            int ry = py + TITLE_H + PAD + i * ROW_H;
            int textY = ry + (ROW_H - 8) / 2;

            boolean rowHov = mx >= px + 2 && mx < px + W - 2 && my >= ry && my < ry + ROW_H;
            if (rowHov) g.fill(px + 2, ry, px + W - 2, ry + ROW_H, 0xFF111111);

            g.drawString(font, "*",     px + PAD,     textY, ACC,     false);
            g.drawString(font, r.label, px + LABEL_X, textY, ACC_KEY, false);

            if (r.type == Row.Type.TOGGLE) {
                boolean on = r.getBool.getAsBoolean();
                String  s  = on ? "ON" : "OFF";
                int     sx = px + VAL_X + (VAL_W - font.width(s)) / 2;
                boolean hov = mx >= px + VAL_X && mx < px + VAL_X + VAL_W
                            && my >= ry && my < ry + ROW_H;
                g.drawString(font, s, sx, textY, on ? C_VAL_ON : C_VAL_OFF, false);
                if (hov) g.fill(px + VAL_X, ry + ROW_H - 2, px + VAL_X + VAL_W, ry + ROW_H - 1, ACC);
            } else if (r.type == Row.Type.COLOR) {
                int argb = r.getInt.getAsInt();
                int sw = 56, sh = 10;
                int sx = px + VAL_X + (VAL_W - sw) / 2;
                int sy = ry + (ROW_H - sh) / 2;
                drawCheckerboard(g, sx, sy, sw, sh);
                g.fill(sx, sy, sx + sw, sy + sh, argb);
                boolean hov = mx >= sx - 4 && mx < sx + sw + 4 && my >= ry && my < ry + ROW_H;
                g.renderOutline(sx - 1, sy - 1, sw + 2, sh + 2, hov ? ACC : C_BORDER);
            } else if (r.type == Row.Type.SLIDER) {
                double val = clamp(r.getDouble.getAsDouble(), r.min, r.max);
                double frac = (val - r.min) / (r.max - r.min);
                int tw = 120, th = 4;
                int tx = px + VAL_X + (VAL_W - tw) / 2 - 18;
                int ty = ry + (ROW_H - th) / 2;
                g.fill(tx, ty, tx + tw, ty + th, 0xFF2A2A2A);
                int hx = tx + (int) Math.round(tw * frac);
                g.fill(tx, ty, hx, ty + th, ACC);
                g.fill(hx - 2, ty - 3, hx + 3, ty + th + 3, ACC);
                String txt = String.format("%.1f%s", val, r.suffix);
                g.drawString(font, txt, tx + tw + 8, textY, C_VAL_ON, false);
            } else if (r.type == Row.Type.ACTION) {
                String s = "Click";
                int sx = px + VAL_X + (VAL_W - font.width(s)) / 2;
                boolean hov = mx >= px + VAL_X && mx < px + VAL_X + VAL_W
                            && my >= ry && my < ry + ROW_H;
                g.drawString(font, s, sx, textY, hov ? ACC : C_VAL_ON, false);
                if (hov) g.fill(px + VAL_X, ry + ROW_H - 2, px + VAL_X + VAL_W, ry + ROW_H - 1, ACC);
            } else if (r.type == Row.Type.SOUND) {
                // Render an EditBox in the val area; position it freshly each frame.
                int bx = px + VAL_X;
                int bw = VAL_W;
                int bh = ROW_H - 4;
                int by = ry + 2;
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
        }

        int btnY = py + panelH - PAD - BTN_H;
        drawButton(g, px + PAD, btnY, W - 2 * PAD, BTN_H, "Done", mx, my);

        // Dropdown — render last so it overlays everything
        if (soundBox != null && soundBox.isFocused() && !dropdown.isEmpty() && soundRowY > 0) {
            // Wider than the val column so long sound ids actually fit.
            int dx = px + LABEL_X;
            int dw = (px + W - PAD) - dx;
            int dyTop = soundRowY + ROW_H;
            int visible = Math.min(DROPDOWN_VISIBLE, dropdown.size());
            int dh = visible * DROPDOWN_ROW_H + 2;
            int maxScroll = Math.max(0, dropdown.size() - DROPDOWN_VISIBLE);
            dropdownScroll = Math.max(0, Math.min(maxScroll, dropdownScroll));

            g.fill(dx, dyTop, dx + dw, dyTop + dh, 0xFF0A0A0A);
            g.renderOutline(dx, dyTop, dw, dh, C_BORDER);
            // Clip text/highlight to the dropdown box so nothing leaks out.
            g.enableScissor(dx + 1, dyTop + 1, dx + dw - 1, dyTop + dh - 1);
            int textRightPad = (maxScroll > 0) ? 8 : 4;
            for (int i = 0; i < visible; i++) {
                int idx = i + dropdownScroll;
                if (idx >= dropdown.size()) break;
                int iy = dyTop + 1 + i * DROPDOWN_ROW_H;
                boolean hov = mx >= dx && mx < dx + dw && my >= iy && my < iy + DROPDOWN_ROW_H;
                if (hov) g.fill(dx + 1, iy, dx + dw - 1, iy + DROPDOWN_ROW_H, 0xFF181818);
                String s = dropdown.get(idx);
                // Truncate to available width with an ellipsis.
                int maxW = dw - 8 - textRightPad;
                if (font.width(s) > maxW) {
                    String suffix = "...";
                    int suffixW = font.width(suffix);
                    String fit = font.plainSubstrByWidth(s, Math.max(0, maxW - suffixW));
                    s = fit + suffix;
                }
                g.drawString(font, s, dx + 4, iy + (DROPDOWN_ROW_H - 8) / 2,
                        hov ? ACC : C_VAL_ON, false);
            }
            g.disableScissor();
            // Scrollbar (only when there's overflow)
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
        super.render(g, mx, my, delta);
    }

    private static void drawCheckerboard(GuiGraphics g, int x, int y, int w, int h) {
        int s = 2;
        for (int yy = 0; yy < h; yy += s) {
            for (int xx = 0; xx < w; xx += s) {
                int c = ((xx / s + yy / s) & 1) == 0 ? 0xFF505050 : 0xFF303030;
                g.fill(x + xx, y + yy, Math.min(x + xx + s, x + w), Math.min(y + yy + s, y + h), c);
            }
        }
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
        if (event.button() == 0) {
            // Dropdown click (only when sound box is focused)
            if (soundBox != null && soundBox.isFocused() && !dropdown.isEmpty() && soundRowY > 0) {
                int dx = px + LABEL_X, dw = (px + W - PAD) - dx, dyTop = soundRowY + ROW_H;
                int visible = Math.min(DROPDOWN_VISIBLE, dropdown.size());
                if (mx >= dx && mx < dx + dw && my >= dyTop && my < dyTop + visible * DROPDOWN_ROW_H + 2) {
                    int row = (my - dyTop - 1) / DROPDOWN_ROW_H;
                    int idx = row + dropdownScroll;
                    if (idx >= 0 && idx < dropdown.size()) {
                        String picked = dropdown.get(idx);
                        DataStore.settings.petSwapTitleSoundId = picked;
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
            // Sound row: focus the EditBox when clicked (select-all so typing replaces)
            if (soundRowY > 0 && my >= soundRowY && my < soundRowY + ROW_H
                && mx >= px + VAL_X && mx < px + VAL_X + VAL_W) {
                if (soundBox != null) focusSoundBox();
                return true;
            }
            // Click anywhere else inside the panel → blur, snap value back to settings
            if (soundBox != null && soundBox.isFocused()) blurSoundBox();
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
                        DataStore.saveSettings();
                        return true;
                    }
                } else if (r.type == Row.Type.ACTION) {
                    if (mx >= px + VAL_X && mx < px + VAL_X + VAL_W) {
                        r.action.run();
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
        double frac = clamp01((mouseX - tx) / (double) tw);
        double raw = r.min + frac * (r.max - r.min);
        double steps = Math.round((raw - r.min) / r.step);
        double snapped = r.min + steps * r.step;
        snapped = clamp(snapped, r.min, r.max);
        r.setDouble.accept(snapped);
    }

    private static double clamp(double v, double lo, double hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }
    private static double clamp01(double v) { return clamp(v, 0, 1); }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (soundBox != null && soundBox.isFocused()) {
            if (event.key() == GLFW.GLFW_KEY_ENTER) {
                // Commit typed value if it parses as a valid Identifier.
                String typed = soundBox.getValue();
                if (typed != null && !typed.isBlank()
                        && Identifier.tryParse(typed) != null) {
                    DataStore.settings.petSwapTitleSoundId = typed;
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
        enum Type { TOGGLE, COLOR, SLIDER, ACTION, SOUND }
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
    }
}
