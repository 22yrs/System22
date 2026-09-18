package com.system22.gui.misc;

import com.system22.data.DataStore;
import com.system22.feature.general.PartyFinderJoinSound;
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
import java.util.function.Supplier;

public class PartyFinderJoinSoundConfigScreen extends Screen {

    private static final int C_BG       = 0xFF0D0D0D;
    private static final int C_BORDER   = 0xFF1C1C1C;
    private static final int C_TITLEBAR = 0xFF141414;
    private static final int C_VAL_ON   = 0xFFD8D8D8;
    private static final int C_VAL_OFF  = 0xFF5A5A5A;

    private static final int ACC        = 0xFF8BE9FD;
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

    private List<String> allSoundIds;
    private final List<SoundField> soundFields = new ArrayList<>();
    private static final int DROPDOWN_VISIBLE = 8;
    private static final int DROPDOWN_ROW_H   = 14;

    public PartyFinderJoinSoundConfigScreen(Screen parent) {
        super(Component.literal("Party Finder Join Sound"));
        this.parent = parent;
        buildRows();
    }

    private void buildRows() {
        rows.clear();
        soundFields.clear();

        rows.add(Row.sound("Sound",
                () -> DataStore.settings.partyFinderJoinSoundId,
                v -> DataStore.settings.partyFinderJoinSoundId = v,
                null));
        rows.add(Row.slider("Volume",
                () -> DataStore.settings.partyFinderJoinSoundVolume,
                v -> DataStore.settings.partyFinderJoinSoundVolume = (float) v,
                0.0, 1.0, 0.1, "", false, null));
        rows.add(Row.slider("Pitch",
                () -> DataStore.settings.partyFinderJoinSoundPitch,
                v -> DataStore.settings.partyFinderJoinSoundPitch = (float) v,
                0.5, 2.0, 0.1, "", false, null));
        rows.add(Row.action("Test Sound", PartyFinderJoinSound::playConfiguredSound, null));

        rows.add(Row.toggle("Full Party Alert (" + PartyFinderJoinSound.FULL_PARTY_SIZE + " Players)",
                () -> DataStore.settings.partyFinderFullPartySound,
                v -> DataStore.settings.partyFinderFullPartySound = v,
                null));

        BooleanSupplier full = () -> DataStore.settings.partyFinderFullPartySound;

        rows.add(Row.sound("Full Party Sound",
                () -> DataStore.settings.partyFinderFullPartySoundId,
                v -> DataStore.settings.partyFinderFullPartySoundId = v,
                full));
        rows.add(Row.slider("Full Party Volume",
                () -> DataStore.settings.partyFinderFullPartyVolume,
                v -> DataStore.settings.partyFinderFullPartyVolume = (float) v,
                0.0, 1.0, 0.1, "", false, full));
        rows.add(Row.slider("Full Party Pitch",
                () -> DataStore.settings.partyFinderFullPartyPitch,
                v -> DataStore.settings.partyFinderFullPartyPitch = (float) v,
                0.5, 2.0, 0.1, "", false, full));
        rows.add(Row.slider("Play Count",
                () -> DataStore.settings.partyFinderFullPartyRepeats,
                v -> DataStore.settings.partyFinderFullPartyRepeats = (int) Math.round(v),
                1, 10, 1, "x", true, full));
        rows.add(Row.slider("Delay Between Plays",
                () -> DataStore.settings.partyFinderFullPartyRepeatDelay,
                v -> DataStore.settings.partyFinderFullPartyRepeatDelay = (float) v,
                0.1, 1.5, 0.1, "s", false, full));
        rows.add(Row.action("Test Full Party Sound", PartyFinderJoinSound::playFullPartySound, full));

        for (Row r : rows) if (r.type == Row.Type.SOUND) soundFields.add(new SoundField(r));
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

    private void ensureSoundIds() {
        if (allSoundIds != null) return;
        List<String> ids = new ArrayList<>(SoundUtil.customSoundFiles());
        BuiltInRegistries.SOUND_EVENT.keySet().stream().map(Object::toString).sorted().forEach(ids::add);
        allSoundIds = ids;
    }

    private final class SoundField {
        final Row row;
        EditBox box;
        int rowY = -1;
        final List<String> dropdown = new ArrayList<>();
        int scroll = 0;

        SoundField(Row row) { this.row = row; }

        void create() {
            box = new EditBox(font, 0, 0, 10, 10, Component.empty());
            box.setBordered(false);
            box.setMaxLength(128);
            box.setValue(row.getString.get());
            box.moveCursorToStart(false);
            box.setResponder(this::recompute);
            addWidget(box);
            recompute(box.getValue());
        }

        void recompute(String query) {
            ensureSoundIds();
            dropdown.clear();
            scroll = 0;
            String q = (query == null ? "" : query.toLowerCase(Locale.ROOT).trim());
            if (q.isEmpty()) {
                dropdown.addAll(allSoundIds);
                return;
            }
            for (String id : allSoundIds) {
                if (id.toLowerCase(Locale.ROOT).contains(q)) dropdown.add(id);
            }
        }

        boolean isFocused() { return box != null && box.isFocused(); }

        void focus() {
            for (SoundField other : soundFields) if (other != this) other.blur();
            box.setFocused(true);
            setFocused(box);
            box.moveCursorToEnd(false);
            box.setHighlightPos(0);
            recompute(box.getValue());
        }

        void blur() {
            if (box == null) return;
            box.setFocused(false);
            if (getFocused() == box) setFocused(null);
            box.setValue(row.getString.get());
            box.moveCursorToStart(false);
        }

        void commit(String id) {
            row.setString.accept(id);
            DataStore.saveSettings();
            box.setValue(id);
            box.moveCursorToStart(false);
            box.setFocused(false);
            if (getFocused() == box) setFocused(null);
        }
    }

    private SoundField fieldFor(Row r) {
        for (SoundField f : soundFields) if (f.row == r) return f;
        return null;
    }

    private SoundField focusedField() {
        for (SoundField f : soundFields) if (f.isFocused()) return f;
        return null;
    }

    @Override public boolean isPauseScreen()    { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override
    protected void init() {
        recomputeLayout();
        for (SoundField f : soundFields) f.create();
    }

    private void recomputeLayout() {
        panelH = TITLE_H + PAD + visibleRows().size() * ROW_H + PAD + BTN_H + PAD + BTN_H + PAD;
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
        g.text(font, "// Party Finder Join Sound", px + 54, py + (TITLE_H - 8) / 2, ACC, false);

        for (SoundField f : soundFields) f.rowY = -1;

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
                String txt = String.format(Locale.US, r.whole ? "%.0f%s" : "%.1f%s", val, r.suffix);
                g.text(font, txt, tx + tw + 8, textY, C_VAL_ON, false);
            } else if (r.type == Row.Type.ACTION) {
                String s = "Click";
                int sx = px + VAL_X + (VAL_W - font.width(s)) / 2;
                boolean hov = mx >= px + VAL_X && mx < px + VAL_X + VAL_W
                            && my >= ry && my < ry + ROW_H;
                g.text(font, s, sx, textY, hov ? ACC : C_VAL_ON, false);
                if (hov) g.fill(px + VAL_X, ry + ROW_H - 2, px + VAL_X + VAL_W, ry + ROW_H - 1, ACC);
            } else if (r.type == Row.Type.SOUND) {
                SoundField f = fieldFor(r);
                int bx = px + VAL_X;
                int bw = VAL_W;
                int bh = ROW_H - 4;
                int by = ry + 2;
                boolean focused = f != null && f.isFocused();
                g.fill(bx, by, bx + bw, by + bh, 0xFF111111);
                g.outline(bx, by, bw, bh, focused ? ACC : C_BORDER);
                if (f != null && f.box != null) {
                    f.box.setX(bx + 4);
                    f.box.setY(by + (bh - 8) / 2);
                    f.box.setWidth(bw - 8);
                    f.box.extractRenderState(g, mx, my, delta);
                    f.rowY = ry;
                }
            }
        }

        int doneY = py + panelH - PAD - BTN_H;
        int hudY  = doneY - PAD - BTN_H;
        GuiUtil.drawButton(g, font, px + PAD, hudY,  W - 2 * PAD, BTN_H, "HUD Editor", mx, my, ACC, C_BORDER, C_VAL_ON);
        GuiUtil.drawButton(g, font, px + PAD, doneY, W - 2 * PAD, BTN_H, "Done",       mx, my, ACC, C_BORDER, C_VAL_ON);

        SoundField open = focusedField();
        if (open != null && !open.dropdown.isEmpty() && open.rowY > 0) {
            int dx = px + LABEL_X;
            int dw = (px + W - PAD) - dx;
            int dyTop = open.rowY + ROW_H;
            int visible = Math.min(DROPDOWN_VISIBLE, open.dropdown.size());
            int dh = visible * DROPDOWN_ROW_H + 2;
            int maxScroll = Math.max(0, open.dropdown.size() - DROPDOWN_VISIBLE);
            open.scroll = Math.max(0, Math.min(maxScroll, open.scroll));

            g.fill(dx, dyTop, dx + dw, dyTop + dh, 0xFF0A0A0A);
            g.outline(dx, dyTop, dw, dh, C_BORDER);
            g.enableScissor(dx + 1, dyTop + 1, dx + dw - 1, dyTop + dh - 1);
            int textRightPad = (maxScroll > 0) ? 8 : 4;
            for (int i = 0; i < visible; i++) {
                int idx = i + open.scroll;
                if (idx >= open.dropdown.size()) break;
                int iy = dyTop + 1 + i * DROPDOWN_ROW_H;
                boolean hov = mx >= dx && mx < dx + dw && my >= iy && my < iy + DROPDOWN_ROW_H;
                if (hov) g.fill(dx + 1, iy, dx + dw - 1, iy + DROPDOWN_ROW_H, 0xFF181818);
                String s = open.dropdown.get(idx);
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
                int thumbH = Math.max(10, trH * DROPDOWN_VISIBLE / open.dropdown.size());
                int thumbY = dyTop + 2 + (trH - thumbH) * open.scroll / maxScroll;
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
            SoundField open = focusedField();
            if (open != null && !open.dropdown.isEmpty() && open.rowY > 0) {
                int dx = px + LABEL_X, dw = (px + W - PAD) - dx, dyTop = open.rowY + ROW_H;
                int visible = Math.min(DROPDOWN_VISIBLE, open.dropdown.size());
                if (mx >= dx && mx < dx + dw && my >= dyTop && my < dyTop + visible * DROPDOWN_ROW_H + 2) {
                    int row = (my - dyTop - 1) / DROPDOWN_ROW_H;
                    int idx = row + open.scroll;
                    if (idx >= 0 && idx < open.dropdown.size()) {
                        open.commit(open.dropdown.get(idx));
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
            List<Row> v = visibleRows();
            for (int i = 0; i < v.size(); i++) {
                int ry = py + TITLE_H + PAD + i * ROW_H;
                if (my < ry || my >= ry + ROW_H) continue;
                Row r = v.get(i);
                if (r.type == Row.Type.SOUND) {
                    if (mx >= px + VAL_X && mx < px + VAL_X + VAL_W) {
                        SoundField f = fieldFor(r);
                        if (f != null && f.box != null) f.focus();
                        return true;
                    }
                    if (open != null) open.blur();
                    return true;
                }
                if (open != null) open.blur();
                if (r.type == Row.Type.TOGGLE) {
                    if (mx >= px + VAL_X && mx < px + VAL_X + VAL_W) {
                        r.setBool.accept(!r.getBool.getAsBoolean());
                        DataStore.saveSettings();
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
                return true;
            }
            if (open != null) open.blur();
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
        SoundField open = focusedField();
        if (open != null && !open.dropdown.isEmpty() && open.rowY > 0) {
            int dx = px + LABEL_X, dw = (px + W - PAD) - dx, dyTop = open.rowY + ROW_H;
            int visible = Math.min(DROPDOWN_VISIBLE, open.dropdown.size());
            int dh = visible * DROPDOWN_ROW_H + 2;
            if (mx >= dx && mx < dx + dw && my >= dyTop && my < dyTop + dh) {
                int maxScroll = Math.max(0, open.dropdown.size() - DROPDOWN_VISIBLE);
                open.scroll = Math.max(0, Math.min(maxScroll, open.scroll - GuiUtil.scrollSteps(sy)));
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
        SoundField open = focusedField();
        if (open != null) {
            if (event.key() == GLFW.GLFW_KEY_ENTER) {
                String typed = open.box.getValue();
                if (typed != null && !typed.isBlank()
                        && (typed.endsWith(".ogg") || Identifier.tryParse(typed) != null)) {
                    open.row.setString.accept(typed);
                    DataStore.saveSettings();
                }
                open.blur();
                return true;
            }
            if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
                open.blur();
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
        enum Type { TOGGLE, SLIDER, ACTION, SOUND }
        final Type type;
        final String label;
        final BooleanSupplier visible;
        BooleanSupplier getBool;
        Consumer<Boolean> setBool;
        DoubleSupplier getDouble;
        DoubleConsumer setDouble;
        double min, max, step;
        String suffix = "";
        boolean whole = false;
        Runnable action;
        Supplier<String> getString;
        Consumer<String> setString;

        private Row(Type t, String label, BooleanSupplier visible) {
            this.type = t; this.label = label; this.visible = visible;
        }

        static Row toggle(String label, BooleanSupplier g, Consumer<Boolean> s, BooleanSupplier visible) {
            Row r = new Row(Type.TOGGLE, label, visible);
            r.getBool = g; r.setBool = s;
            return r;
        }

        static Row slider(String label, DoubleSupplier g, DoubleConsumer s,
                          double min, double max, double step, String suffix,
                          boolean whole, BooleanSupplier visible) {
            Row r = new Row(Type.SLIDER, label, visible);
            r.getDouble = g; r.setDouble = s;
            r.min = min; r.max = max; r.step = step; r.suffix = suffix; r.whole = whole;
            return r;
        }

        static Row action(String label, Runnable a, BooleanSupplier visible) {
            Row r = new Row(Type.ACTION, label, visible);
            r.action = a;
            return r;
        }

        static Row sound(String label, Supplier<String> g, Consumer<String> s, BooleanSupplier visible) {
            Row r = new Row(Type.SOUND, label, visible);
            r.getString = g; r.setString = s;
            return r;
        }
    }
}
