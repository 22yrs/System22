package com.system22.gui;

import com.system22.data.DataStore;
import com.system22.feature.dungeon.puzzles.PracticeSimonSays;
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
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * Configure screen for Simon Says Practice. Mirrors PetSwapTitleConfigScreen,
 * adds two independent SOUND rows (solver + completion).
 */
public class SimonSaysPracticeConfigScreen extends Screen {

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

    private static final int DROPDOWN_VISIBLE = 8;
    private static final int DROPDOWN_ROW_H   = 14;

    private final Screen parent;
    private int px, py, panelH;
    private final List<Row> rows = new ArrayList<>();
    private Row draggingSlider = null;

    private EditBox soundBoxSolver, soundBoxCompletion;
    private int soundRowYSolver = -1, soundRowYCompletion = -1;
    private List<String> allSoundIds;
    private final List<String> dropdown = new ArrayList<>();
    private int dropdownScroll = 0;

    public SimonSaysPracticeConfigScreen(Screen parent) {
        super(Component.literal("Simon Says Practice"));
        this.parent = parent;
        buildRows();
    }

    private void buildRows() {
        rows.clear();
        rows.add(Row.color("First Color",
                () -> DataStore.settings.ssSolverColor1,
                v -> DataStore.settings.ssSolverColor1 = v,
                0x9900FF00, null));
        rows.add(Row.color("Second Color",
                () -> DataStore.settings.ssSolverColor2,
                v -> DataStore.settings.ssSolverColor2 = v,
                0x99FF8000, null));
        rows.add(Row.color("Third Color",
                () -> DataStore.settings.ssSolverColor3,
                v -> DataStore.settings.ssSolverColor3 = v,
                0x99FF0000, null));

        // ── Solver sound ──
        rows.add(Row.toggle("Solver Sound",
                () -> DataStore.settings.ssPracticeSolverSound,
                v -> DataStore.settings.ssPracticeSolverSound = v,
                null));
        rows.add(Row.sound(0, () -> DataStore.settings.ssPracticeSolverSound));
        rows.add(Row.slider("Solver Volume",
                () -> DataStore.settings.ssPracticeSolverVolume,
                v -> DataStore.settings.ssPracticeSolverVolume = (float) v,
                0.0, 1.0, 0.1, "",
                () -> DataStore.settings.ssPracticeSolverSound));
        rows.add(Row.slider("Solver Pitch",
                () -> DataStore.settings.ssPracticeSolverPitch,
                v -> DataStore.settings.ssPracticeSolverPitch = (float) v,
                0.0, 1.0, 0.1, "",
                () -> DataStore.settings.ssPracticeSolverSound));
        rows.add(Row.action("Test Solver Sound",
                PracticeSimonSays::playSolverSound,
                () -> DataStore.settings.ssPracticeSolverSound));

        // ── Completion sound ──
        rows.add(Row.toggle("Completion Sound",
                () -> DataStore.settings.ssPracticeCompletionSound,
                v -> DataStore.settings.ssPracticeCompletionSound = v,
                null));
        rows.add(Row.sound(1, () -> DataStore.settings.ssPracticeCompletionSound));
        rows.add(Row.slider("Completion Volume",
                () -> DataStore.settings.ssPracticeCompletionVolume,
                v -> DataStore.settings.ssPracticeCompletionVolume = (float) v,
                0.0, 1.0, 0.1, "",
                () -> DataStore.settings.ssPracticeCompletionSound));
        rows.add(Row.slider("Completion Pitch",
                () -> DataStore.settings.ssPracticeCompletionPitch,
                v -> DataStore.settings.ssPracticeCompletionPitch = (float) v,
                0.0, 1.0, 0.1, "",
                () -> DataStore.settings.ssPracticeCompletionSound));
        rows.add(Row.action("Test Completion Sound",
                PracticeSimonSays::playCompletionSound,
                () -> DataStore.settings.ssPracticeCompletionSound));
    }

    private void ensureSoundIds() {
        if (allSoundIds != null) return;
        try {
            allSoundIds = BuiltInRegistries.SOUND_EVENT.keySet().stream()
                    .map(id -> id.toString()).sorted().toList();
        } catch (Throwable t) {
            allSoundIds = List.of("minecraft:entity.experience_orb.pickup");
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

    private EditBox focusedSoundBox() {
        if (soundBoxSolver != null && soundBoxSolver.isFocused()) return soundBoxSolver;
        if (soundBoxCompletion != null && soundBoxCompletion.isFocused()) return soundBoxCompletion;
        return null;
    }
    private int focusedSoundRowY() {
        if (soundBoxSolver != null && soundBoxSolver.isFocused()) return soundRowYSolver;
        if (soundBoxCompletion != null && soundBoxCompletion.isFocused()) return soundRowYCompletion;
        return -1;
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
        // Responder is a search-only filter; settings are written by dropdown pick
        // or Enter, never by partial keystrokes.
        soundBoxSolver     = makeSoundBox(DataStore.settings.ssPracticeSolverSoundId,     this::recomputeDropdown);
        soundBoxCompletion = makeSoundBox(DataStore.settings.ssPracticeCompletionSoundId, this::recomputeDropdown);
        addWidget(soundBoxSolver);
        addWidget(soundBoxCompletion);
    }

    private void focusSoundBox(EditBox box) {
        box.setFocused(true);
        setFocused(box);
        // Select all so typing replaces the displayed id rather than prepending to it.
        box.moveCursorToEnd(false);
        box.setHighlightPos(0);
        recomputeDropdown(box.getValue());
    }

    private void blurSoundBox(EditBox box, String settingValue) {
        box.setFocused(false);
        if (getFocused() == box) setFocused(null);
        // Snap visible text back to the persisted setting so partial searches don't stick.
        box.setValue(settingValue);
        box.moveCursorToStart(false);
    }

    private EditBox makeSoundBox(String initial, Consumer<String> responder) {
        EditBox box = new EditBox(font, 0, 0, 10, 10, Component.empty());
        box.setBordered(false);
        box.setMaxLength(128);
        box.setValue(initial);
        box.moveCursorToStart(false);
        box.setResponder(responder);
        return box;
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
        g.drawString(font, "// simon says practice", px + 54, py + (TITLE_H - 8) / 2, ACC, false);

        List<Row> v = visibleRows();
        for (int i = 0; i < v.size(); i++) {
            Row r = v.get(i);
            int ry = py + TITLE_H + PAD + i * ROW_H;
            int textY = ry + (ROW_H - 8) / 2;

            boolean rowHov = mx >= px + 2 && mx < px + W - 2 && my >= ry && my < ry + ROW_H;
            if (rowHov) g.fill(px + 2, ry, px + W - 2, ry + ROW_H, 0xFF111111);

            g.drawString(font, "*",     px + PAD,     textY, ACC,     false);
            g.drawString(font, r.label, px + LABEL_X, textY, ACC_KEY, false);

            switch (r.type) {
                case TOGGLE -> {
                    boolean on = r.getBool.getAsBoolean();
                    String s = on ? "ON" : "OFF";
                    int sx = px + VAL_X + (VAL_W - font.width(s)) / 2;
                    boolean hov = mx >= px + VAL_X && mx < px + VAL_X + VAL_W && my >= ry && my < ry + ROW_H;
                    g.drawString(font, s, sx, textY, on ? C_VAL_ON : C_VAL_OFF, false);
                    if (hov) g.fill(px + VAL_X, ry + ROW_H - 2, px + VAL_X + VAL_W, ry + ROW_H - 1, ACC);
                }
                case COLOR -> {
                    int argb = r.getInt.getAsInt();
                    int sw = 56, sh = 10;
                    int sx = px + VAL_X + (VAL_W - sw) / 2;
                    int sy = ry + (ROW_H - sh) / 2;
                    drawCheckerboard(g, sx, sy, sw, sh);
                    g.fill(sx, sy, sx + sw, sy + sh, argb);
                    boolean hov = mx >= sx - 4 && mx < sx + sw + 4 && my >= ry && my < ry + ROW_H;
                    g.renderOutline(sx - 1, sy - 1, sw + 2, sh + 2, hov ? ACC : C_BORDER);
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
                    String txt = String.format("%.1f%s", val, r.suffix);
                    g.drawString(font, txt, tx + tw + 8, textY, C_VAL_ON, false);
                }
                case ACTION -> {
                    String s = "Click";
                    int sx = px + VAL_X + (VAL_W - font.width(s)) / 2;
                    boolean hov = mx >= px + VAL_X && mx < px + VAL_X + VAL_W && my >= ry && my < ry + ROW_H;
                    g.drawString(font, s, sx, textY, hov ? ACC : C_VAL_ON, false);
                    if (hov) g.fill(px + VAL_X, ry + ROW_H - 2, px + VAL_X + VAL_W, ry + ROW_H - 1, ACC);
                }
                case SOUND -> {
                    int bx = px + VAL_X, bw = VAL_W, bh = ROW_H - 4, by = ry + 2;
                    EditBox box = r.slot == 0 ? soundBoxSolver : soundBoxCompletion;
                    boolean focused = box != null && box.isFocused();
                    g.fill(bx, by, bx + bw, by + bh, 0xFF111111);
                    g.renderOutline(bx, by, bw, bh, focused ? ACC : C_BORDER);
                    if (box != null) {
                        box.setX(bx + 4);
                        box.setY(by + (bh - 8) / 2);
                        box.setWidth(bw - 8);
                        box.render(g, mx, my, delta);
                    }
                    if (r.slot == 0) soundRowYSolver = ry; else soundRowYCompletion = ry;
                }
            }
        }

        int btnY = py + panelH - PAD - BTN_H;
        drawButton(g, px + PAD, btnY, W - 2 * PAD, BTN_H, "Done", mx, my);

        EditBox focused = focusedSoundBox();
        int focY = focusedSoundRowY();
        if (focused != null && !dropdown.isEmpty() && focY > 0) {
            int dx = px + LABEL_X;
            int dw = (px + W - PAD) - dx;
            int dyTop = focY + ROW_H;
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
                    String suffix = "...";
                    int suffixW = font.width(suffix);
                    String fit = font.plainSubstrByWidth(s, Math.max(0, maxW - suffixW));
                    s = fit + suffix;
                }
                g.drawString(font, s, dx + 4, iy + (DROPDOWN_ROW_H - 8) / 2, hov ? ACC : C_VAL_ON, false);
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
            // Dropdown click
            EditBox focused = focusedSoundBox();
            int focY = focusedSoundRowY();
            if (focused != null && !dropdown.isEmpty() && focY > 0) {
                int dx = px + LABEL_X, dw = (px + W - PAD) - dx, dyTop = focY + ROW_H;
                int visible = Math.min(DROPDOWN_VISIBLE, dropdown.size());
                if (mx >= dx && mx < dx + dw && my >= dyTop && my < dyTop + visible * DROPDOWN_ROW_H + 2) {
                    int row = (my - dyTop - 1) / DROPDOWN_ROW_H;
                    int idx = row + dropdownScroll;
                    if (idx >= 0 && idx < dropdown.size()) {
                        String picked = dropdown.get(idx);
                        focused.setValue(picked);
                        focused.moveCursorToStart(false);
                        focused.setFocused(false);
                        setFocused(null);
                        if (focused == soundBoxSolver)     DataStore.settings.ssPracticeSolverSoundId     = picked;
                        if (focused == soundBoxCompletion) DataStore.settings.ssPracticeCompletionSoundId = picked;
                        DataStore.saveSettings();
                        return true;
                    }
                }
            }
            int dy = py + TITLE_H / 2;
            if (my >= dy - 4 && my <= dy + 4 && mx >= px + 8 && mx <= px + 17) { onClose(); return true; }
            if (mx < px || mx >= px + W || my < py || my >= py + panelH) { onClose(); return true; }

            // Sound row focus — also select-all so typing replaces the displayed id.
            if (soundRowYSolver > 0 && my >= soundRowYSolver && my < soundRowYSolver + ROW_H
                && mx >= px + VAL_X && mx < px + VAL_X + VAL_W) {
                if (soundBoxCompletion != null) blurSoundBox(soundBoxCompletion, DataStore.settings.ssPracticeCompletionSoundId);
                if (soundBoxSolver != null) focusSoundBox(soundBoxSolver);
                return true;
            }
            if (soundRowYCompletion > 0 && my >= soundRowYCompletion && my < soundRowYCompletion + ROW_H
                && mx >= px + VAL_X && mx < px + VAL_X + VAL_W) {
                if (soundBoxSolver != null) blurSoundBox(soundBoxSolver, DataStore.settings.ssPracticeSolverSoundId);
                if (soundBoxCompletion != null) focusSoundBox(soundBoxCompletion);
                return true;
            }
            // Click anywhere else → blur any focused sound box, snap value back to settings
            if (focused != null) {
                String settingValue = (focused == soundBoxSolver)
                        ? DataStore.settings.ssPracticeSolverSoundId
                        : DataStore.settings.ssPracticeCompletionSoundId;
                blurSoundBox(focused, settingValue);
            }

            List<Row> v = visibleRows();
            for (int i = 0; i < v.size(); i++) {
                int ry = py + TITLE_H + PAD + i * ROW_H;
                if (my < ry || my >= ry + ROW_H) continue;
                Row r = v.get(i);
                switch (r.type) {
                    case TOGGLE -> {
                        if (mx >= px + VAL_X && mx < px + VAL_X + VAL_W) {
                            r.setBool.accept(!r.getBool.getAsBoolean());
                            DataStore.saveSettings();
                            return true;
                        }
                    }
                    case COLOR -> {
                        int sw = 56;
                        int sx = px + VAL_X + (VAL_W - sw) / 2;
                        if (mx >= sx - 4 && mx < sx + sw + 4) {
                            Minecraft.getInstance().setScreen(new ColorPickerScreen(
                                    this, r.label, r.getInt, r.setInt, r.defaultColor, true));
                            return true;
                        }
                    }
                    case SLIDER -> {
                        int tw = 120;
                        int tx = px + VAL_X + (VAL_W - tw) / 2 - 18;
                        if (mx >= tx - 4 && mx < tx + tw + 4) {
                            draggingSlider = r;
                            updateSlider(r, mx, tx, tw);
                            DataStore.saveSettings();
                            return true;
                        }
                    }
                    case ACTION -> {
                        if (mx >= px + VAL_X && mx < px + VAL_X + VAL_W) { r.action.run(); return true; }
                    }
                    default -> {}
                }
            }
            int btnY = py + panelH - PAD - BTN_H;
            if (my >= btnY && my < btnY + BTN_H && mx >= px + PAD && mx < px + W - PAD) { onClose(); return true; }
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
        EditBox focused = focusedSoundBox();
        int focY = focusedSoundRowY();
        if (focused != null && !dropdown.isEmpty() && focY > 0) {
            int dx = px + LABEL_X, dw = (px + W - PAD) - dx, dyTop = focY + ROW_H;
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

    private static double clamp(double v, double lo, double hi) { return v < lo ? lo : (v > hi ? hi : v); }
    private static double clamp01(double v) { return clamp(v, 0, 1); }

    @Override
    public boolean keyPressed(KeyEvent event) {
        EditBox focused = focusedSoundBox();
        if (focused != null) {
            if (event.key() == GLFW.GLFW_KEY_ENTER) {
                // Commit typed value if it parses as a valid Identifier.
                String typed = focused.getValue();
                String settingValue;
                if (typed != null && !typed.isBlank()
                        && Identifier.tryParse(typed) != null) {
                    if (focused == soundBoxSolver)     DataStore.settings.ssPracticeSolverSoundId     = typed;
                    if (focused == soundBoxCompletion) DataStore.settings.ssPracticeCompletionSoundId = typed;
                    DataStore.saveSettings();
                    settingValue = typed;
                } else {
                    settingValue = (focused == soundBoxSolver)
                            ? DataStore.settings.ssPracticeSolverSoundId
                            : DataStore.settings.ssPracticeCompletionSoundId;
                }
                blurSoundBox(focused, settingValue);
                return true;
            }
            if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
                String settingValue = (focused == soundBoxSolver)
                        ? DataStore.settings.ssPracticeSolverSoundId
                        : DataStore.settings.ssPracticeCompletionSoundId;
                blurSoundBox(focused, settingValue);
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
        int slot; // 0=solver, 1=completion (SOUND only)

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
        static Row sound(int slot, BooleanSupplier visible) {
            Row r = new Row(Type.SOUND, "Sound", visible);
            r.slot = slot;
            return r;
        }
    }
}
