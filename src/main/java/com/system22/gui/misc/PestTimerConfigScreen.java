package com.system22.gui.misc;

import com.system22.data.DataStore;
import com.system22.feature.general.PestTimer;
import com.system22.gui.ColorPickerScreen;
import com.system22.gui.HudEditScreen;
import com.system22.util.GuiUtil;
import com.system22.util.OpenAnim;
import com.system22.util.SoundUtil;
import com.system22.util.TimeParseUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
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
import java.util.function.Supplier;

public class PestTimerConfigScreen extends Screen {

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
    private static final int ROW_H      = 17;
    private static final int LABEL_X    = 18;
    private static final int VAL_X      = 320;
    private static final int VAL_W      = 180;
    private static final int BTN_H      = 16;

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

    public PestTimerConfigScreen(Screen parent) {
        super(Component.literal("Pest Timer"));
        this.parent = parent;
        buildRows();
    }

    private void buildRows() {
        rows.clear();
        BooleanSupplier sound = () -> DataStore.settings.pestTimerSound;
        rows.add(Row.duration("Pest Spawn Cooldown (e.g. 2m 40s)",
                () -> DataStore.settings.pestTimerCooldown,
                v -> DataStore.settings.pestTimerCooldown = v));
        rows.add(Row.duration("Title Before Spawn",
                () -> DataStore.settings.pestTimerWarning,
                v -> DataStore.settings.pestTimerWarning = v));
        rows.add(Row.text("Title Text  ({time} = countdown)",
                () -> DataStore.settings.pestTimerText,
                v -> DataStore.settings.pestTimerText = v));
        rows.add(Row.color("Title Color",
                () -> DataStore.settings.pestTimerColor,
                v -> DataStore.settings.pestTimerColor = v,
                0xFFFFFF55, null));
        rows.add(Row.slider("Title Display Time",
                () -> DataStore.settings.pestTimerTime,
                v -> DataStore.settings.pestTimerTime = (float) v,
                0.5, 10.0, 0.5, "s", false, null));
        rows.add(Row.action("Test Title", PestTimer::testTitle, null));
        rows.add(Row.toggle("Play Sound", sound, v -> DataStore.settings.pestTimerSound = v, null));
        rows.add(Row.sound(sound));
        rows.add(Row.slider("Volume",
                () -> DataStore.settings.pestTimerVolume,
                v -> DataStore.settings.pestTimerVolume = (float) v,
                0.0, 1.0, 0.1, "", false, sound));
        rows.add(Row.slider("Pitch",
                () -> DataStore.settings.pestTimerPitch,
                v -> DataStore.settings.pestTimerPitch = (float) v,
                0.5, 2.0, 0.1, "", false, sound));
        rows.add(Row.slider("Play Count",
                () -> DataStore.settings.pestTimerRepeats,
                v -> DataStore.settings.pestTimerRepeats = (int) Math.round(v),
                1, 10, 1, "x", true, sound));
        rows.add(Row.slider("Delay Between Plays",
                () -> DataStore.settings.pestTimerRepeatDelay,
                v -> DataStore.settings.pestTimerRepeatDelay = (float) v,
                0.1, 1.5, 0.1, "s", false, sound));
        rows.add(Row.action("Test Sound", PestTimer::playConfiguredSound, sound));
        rows.add(Row.action("Open Sounds Folder (.ogg)",
                () -> Util.getPlatform().openPath(SoundUtil.soundsDir()), sound));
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

    private Row rowAt(int my) {
        List<Row> v = visibleRows();
        int i = Math.floorDiv(my - (py + TITLE_H + PAD), ROW_H);
        return i >= 0 && i < v.size() ? v.get(i) : null;
    }

    @Override public boolean isPauseScreen()    { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override
    protected void init() {
        recomputeLayout();
        for (Row r : rows) {
            if (r.type != Row.Type.TEXT) continue;
            EditBox box = new EditBox(font, 0, 0, 10, 10, Component.empty());
            box.setBordered(false);
            box.setMaxLength(64);
            box.setValue(r.getStr.get());
            box.moveCursorToStart(false);
            box.setResponder(r.setStr);
            addWidget(box);
            r.box = box;
        }

        soundBox = new EditBox(font, 0, 0, 10, 10, Component.empty());
        soundBox.setBordered(false);
        soundBox.setMaxLength(128);
        soundBox.setValue(DataStore.settings.pestTimerSoundId);
        soundBox.moveCursorToStart(false);
        soundBox.setResponder(this::recomputeDropdown);
        addWidget(soundBox);
        recomputeDropdown(soundBox.getValue());
    }

    private void focusBox(EditBox box) {
        blurAllBoxes();
        box.setFocused(true);
        setFocused(box);
        box.moveCursorToEnd(false);
        box.setHighlightPos(0);
        if (box == soundBox) recomputeDropdown(box.getValue());
    }

    private void blurAllBoxes() {
        boolean any = false;
        if (soundBox != null && soundBox.isFocused()) {
            soundBox.setFocused(false);
            soundBox.setValue(DataStore.settings.pestTimerSoundId);
            soundBox.moveCursorToStart(false);
            any = true;
        }
        for (Row r : rows) {
            if (r.box == null || !r.box.isFocused()) continue;
            r.box.setFocused(false);
            r.box.setValue(r.getStr.get());
            r.box.moveCursorToStart(false);
            any = true;
        }
        if (!any) return;
        setFocused(null);
        DataStore.saveSettings();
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
        g.text(font, "// Pest Timer", px + 54, py + (TITLE_H - 8) / 2, ACC, false);

        soundRowY = -1;
        List<Row> v = visibleRows();
        for (int i = 0; i < v.size(); i++) {
            Row r = v.get(i);
            int ry = py + TITLE_H + PAD + i * ROW_H;
            int textY = ry + (ROW_H - 8) / 2;

            boolean rowHov = mx >= px + 2 && mx < px + W - 2 && my >= ry && my < ry + ROW_H;
            if (rowHov) g.fill(px + 2, ry, px + W - 2, ry + ROW_H, 0xFF111111);

            g.text(font, "*",     px + PAD,     textY, ACC,     false);
            g.text(font, r.label, px + LABEL_X, textY, ACC_KEY, false);

            boolean valHov = mx >= px + VAL_X && mx < px + VAL_X + VAL_W && my >= ry && my < ry + ROW_H;
            if (r.type == Row.Type.TOGGLE) {
                boolean on = r.getBool.getAsBoolean();
                String  s  = on ? "ON" : "OFF";
                g.text(font, s, px + VAL_X + (VAL_W - font.width(s)) / 2, textY, on ? C_VAL_ON : C_VAL_OFF, false);
                if (valHov) g.fill(px + VAL_X, ry + ROW_H - 2, px + VAL_X + VAL_W, ry + ROW_H - 1, ACC);
            } else if (r.type == Row.Type.COLOR) {
                int sw = 56, sh = 10;
                int sx = px + VAL_X + (VAL_W - sw) / 2;
                int sy = ry + (ROW_H - sh) / 2;
                GuiUtil.drawCheckerboard(g, sx, sy, sw, sh);
                g.fill(sx, sy, sx + sw, sy + sh, r.getInt.getAsInt());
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
                String txt = r.integer
                        ? String.format(Locale.US, "%d%s", Math.round(val), r.suffix)
                        : String.format(Locale.US, "%.1f%s", val, r.suffix);
                g.text(font, txt, tx + tw + 8, textY, C_VAL_ON, false);
            } else if (r.type == Row.Type.ACTION) {
                String s = "Click";
                g.text(font, s, px + VAL_X + (VAL_W - font.width(s)) / 2, textY, valHov ? ACC : C_VAL_ON, false);
                if (valHov) g.fill(px + VAL_X, ry + ROW_H - 2, px + VAL_X + VAL_W, ry + ROW_H - 1, ACC);
            } else if (r.type == Row.Type.SOUND) {
                drawBox(g, soundBox, ry, mx, my, delta);
                soundRowY = ry;
            } else if (r.type == Row.Type.TEXT) {
                drawBox(g, r.box, ry, mx, my, delta);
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
                    s = font.plainSubstrByWidth(s, Math.max(0, maxW - font.width(suffix))) + suffix;
                }
                g.text(font, s, dx + 4, iy + (DROPDOWN_ROW_H - 8) / 2, hov ? ACC : C_VAL_ON, false);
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

    private void drawBox(GuiGraphicsExtractor g, EditBox box, int ry, int mx, int my, float delta) {
        if (box == null) return;
        int bx = px + VAL_X;
        int bh = ROW_H - 4;
        int by = ry + 2;
        g.fill(bx, by, bx + VAL_W, by + bh, 0xFF111111);
        g.outline(bx, by, VAL_W, bh, box.isFocused() ? ACC : C_BORDER);
        box.setX(bx + 4);
        box.setY(by + (bh - 8) / 2);
        box.setWidth(VAL_W - 8);
        box.extractRenderState(g, mx, my, delta);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        int mx = (int) event.x(), my = (int) event.y();
        if (event.button() == 0) {
            if (soundBox != null && soundBox.isFocused() && !dropdown.isEmpty() && soundRowY > 0) {
                int dx = px + LABEL_X, dw = (px + W - PAD) - dx, dyTop = soundRowY + ROW_H;
                int visible = Math.min(DROPDOWN_VISIBLE, dropdown.size());
                if (mx >= dx && mx < dx + dw && my >= dyTop && my < dyTop + visible * DROPDOWN_ROW_H + 2) {
                    int idx = (my - dyTop - 1) / DROPDOWN_ROW_H + dropdownScroll;
                    if (idx >= 0 && idx < dropdown.size()) {
                        DataStore.settings.pestTimerSoundId = dropdown.get(idx);
                        blurAllBoxes();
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

            Row r = rowAt(my);
            boolean inVal = mx >= px + VAL_X && mx < px + VAL_X + VAL_W;
            if (r != null && inVal && (r.type == Row.Type.SOUND || r.type == Row.Type.TEXT)) {
                EditBox target = r.type == Row.Type.SOUND ? soundBox : r.box;
                if (target != null) focusBox(target);
                return true;
            }
            blurAllBoxes();

            if (r != null) {
                if (r.type == Row.Type.TOGGLE && inVal) {
                    r.setBool.accept(!r.getBool.getAsBoolean());
                    DataStore.saveSettings();
                    return true;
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
                } else if (r.type == Row.Type.ACTION && inVal) {
                    r.action.run();
                    return true;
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
        double snapped = r.min + Math.round((raw - r.min) / r.step) * r.step;
        r.setDouble.accept(GuiUtil.clamp(snapped, r.min, r.max));
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        boolean enter = event.key() == GLFW.GLFW_KEY_ENTER;
        boolean esc   = event.key() == GLFW.GLFW_KEY_ESCAPE;
        if (soundBox != null && soundBox.isFocused()) {
            if (enter) {
                String typed = soundBox.getValue();
                if (typed != null && !typed.isBlank()
                        && (typed.endsWith(".ogg") || Identifier.tryParse(typed) != null)) {
                    DataStore.settings.pestTimerSoundId = typed;
                }
            }
            if (enter || esc) { blurAllBoxes(); return true; }
            return super.keyPressed(event);
        }
        if (getFocused() instanceof EditBox) {
            if (enter || esc) { blurAllBoxes(); return true; }
            return super.keyPressed(event);
        }
        if (enter || esc) { onClose(); return true; }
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
        boolean integer;
        Runnable action;
        Supplier<String> getStr;
        Consumer<String> setStr;
        EditBox box;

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
                          double min, double max, double step, String suffix, boolean integer, BooleanSupplier visible) {
            Row r = new Row(Type.SLIDER, label, visible);
            r.getDouble = g; r.setDouble = s;
            r.min = min; r.max = max; r.step = step; r.suffix = suffix; r.integer = integer;
            return r;
        }

        static Row action(String label, Runnable a, BooleanSupplier visible) {
            Row r = new Row(Type.ACTION, label, visible);
            r.action = a;
            return r;
        }

        static Row sound(BooleanSupplier visible) {
            return new Row(Type.SOUND, "Sound (vanilla id or .ogg file)", visible);
        }

        static Row text(String label, Supplier<String> g, Consumer<String> s) {
            Row r = new Row(Type.TEXT, label, null);
            r.getStr = g; r.setStr = s;
            return r;
        }

        static Row duration(String label, IntSupplier seconds, IntConsumer s) {
            return text(label, () -> TimeParseUtil.formatShort(seconds.getAsInt() * 1000L), v -> {
                long ms = TimeParseUtil.parseToMs(v, 1000L);
                if (ms > 0) s.accept((int) Math.min(Integer.MAX_VALUE, ms / 1000L));
            });
        }
    }
}
