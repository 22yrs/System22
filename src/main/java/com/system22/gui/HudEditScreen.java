package com.system22.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import com.system22.data.DataStore;
import com.system22.feature.dungeon.PositionalAlerts;
import com.system22.feature.dungeon.SecretsDisplay;
import com.system22.feature.dungeon.StormDeathTime;
import com.system22.feature.dungeon.combat.ExplosiveShot;
import com.system22.feature.dungeon.combat.TacticalInsertionTimer;
import com.system22.feature.dungeon.combat.VenomousStacks;
import com.system22.feature.dungeon.map.MapHud;
import com.system22.feature.dungeon.map.MapImageLoader;
import com.system22.feature.dungeon.map.MapInfoHud;
import com.system22.feature.dungeon.map.ScoreMessages;
import com.system22.feature.dungeon.puzzles.PuzzleOverlay;
import com.system22.feature.dungeon.puzzles.SimonSaysProgressDisplay;
import com.system22.feature.dungeon.splits.DungeonSplits;
import com.system22.feature.dungeon.splits.TerminalSplits;
import com.system22.feature.dungeon.splits.TerminalTracker;
import com.system22.feature.dungeon.map.BloodRushSplits;
import com.system22.feature.general.BestiaryHud;
import com.system22.feature.general.DailyReminders;
import com.system22.feature.general.InventorySearch;
import com.system22.feature.general.ClockOverlay;
import com.system22.feature.general.MouseLock;
import com.system22.feature.misc.Notch;
import com.system22.feature.misc.ScreenOverlay;
import com.system22.feature.general.PestTimer;
import com.system22.feature.general.PetSwapTitle;
import com.system22.feature.general.Timer;
import com.system22.feature.general.actionbar.ActionbarParser;
import com.system22.gui.ui.Icons;
import com.system22.gui.ui.Theme;
import com.system22.gui.ui.UiText;
import com.system22.gui.ui.UiText.Font;
import com.system22.util.ErrorReport;
import com.system22.util.GuiUtil;
import com.system22.util.SmoothShapes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

public class HudEditScreen extends Screen {

    private static final int[] LINE = { 0xFF4AF068, 0xFF4AF068, 0xFF8BE9FD, 0xFFFFB86C, 0xFFBD93F9, 0xFFFF79C6, 0xFF969AA2 };
    private static final float SNAP = 4f;
    private static final Runnable NONE = () -> {};
    private static final int[] LINES = { 1, 7, 11, 13, 14, 17, 20, 26 };
    private static Set<Integer> shown;

    private record Hit(float x, float y, float w, float h, String tip, Runnable fn) {
        boolean has(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    private record Resize(boolean fx, boolean fy, float l, float t, float r, float b, float scale) {}

    private final Screen parent;
    private final List<Elem> elemBuf = new ArrayList<>();
    private final List<Hit> hits = new ArrayList<>();
    private final ArrayDeque<float[]> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();
    private List<Integer> pile = List.of();
    private Hit done;
    private int selectedId = -1, rowHover = -1, pileTop;
    private boolean pressed, posDirty;
    private Resize resize;
    private float[] dragFrom;
    private double pressX, pressY, grabX, grabY;
    private float guideX = Float.NaN, guideY = Float.NaN;
    private String runKey;
    private long runAt, frameAt;
    private float dim;
    private Theme theme;
    private int gs = 1;

    public HudEditScreen(Screen parent) {
        super(Component.literal("HUD Edit"));
        this.parent = parent;
    }

    public HudEditScreen(Screen parent, int id) {
        this(parent);
        while (id >= Elem.COUNT && id < Elem.TOTAL - 1 && !Elem.isEnabled(id)) id++;
        selectedId = id;
    }

    public static void autoSpot() {
        ErrorReport.run("E1116", "HUD Center Update", HudEditScreen::centerSaved);
        Minecraft mc = Minecraft.getInstance();
        if (!DataStore.hudsCentered || mc.getWindow().isIconified()) return;
        boolean first = shown == null, spread = first && !DataStore.hudsSpread;
        Set<Integer> on = new TreeSet<>(), wait = new TreeSet<>();
        for (int id = 0; id < Elem.TOTAL; id++) {
            if (!Elem.isEnabled(id)) continue;
            boolean fresh = first ? spread : !shown.contains(id);
            boolean move = fresh && Elem.atDefault(id) && !Elem.of(id, mc).tied();
            if (move) wait.add(id);
            if (!move || id != Elem.IMAGE || MapImageLoader.getImage(DataStore.settings.screenImageSelection) != null) on.add(id);
        }
        shown = on;
        float[] before = values();
        List<Integer> order = new ArrayList<>(wait);
        order.removeIf(id -> !on.contains(id));
        order.sort(Comparator.comparing(id -> !Elem.centered(id)));
        for (int id : order) {
            wait.remove(id);
            freeSpot(id, wait, !spread);
        }
        if (spread) DataStore.hudsSpread = true;
        boolean moved = !Arrays.equals(before, values());
        if (moved || spread) DataStore.saveData();
        if (moved && DataStore.settings.nowPlaying) DataStore.saveSettings();
    }

    private static void centerSaved() {
        if (DataStore.hudsCentered) return;
        float[] x = new float[LINES.length];
        for (int i = 0; i < x.length; i++) {
            DataStore.HudPos p = Elem.pos(LINES[i]);
            x[i] = p.x == 100 && p.y == 100 ? p.defX : p.x - Elem.of(LINES[i], Minecraft.getInstance()).offX();
        }
        for (int i = 0; i < x.length; i++) Elem.pos(LINES[i]).x = x[i];
        DataStore.hudsCentered = true;
        DataStore.saveData();
    }

    private static void freeSpot(int id, Set<Integer> wait, boolean fresh) {
        Minecraft mc = Minecraft.getInstance();
        Elem el = Elem.of(id, mc);
        if (el.tied()) return;
        float sw = mc.getWindow().getGuiScaledWidth(), sh = mc.getWindow().getGuiScaledHeight();
        float l = el.left(), t = el.top(), r = l + el.w, b = el.fullBottom();
        List<float[]> taken = new ArrayList<>(), saved = new ArrayList<>();
        for (int o = 0; o < Elem.TOTAL; o++) {
            boolean on = Elem.isEnabled(o);
            if (o == id || wait.contains(o) || !on && (o == Elem.IMAGE || Elem.atDefault(o))) continue;
            Elem e = Elem.of(o, mc);
            if (e.tied() && (!on || wait.contains(Elem.MAP))) continue;
            float[] box = { e.left(), e.top(), e.left() + e.w, e.fullBottom() };
            if (e.tied() && id == Elem.MAP) {
                l = Math.min(l, box[0]);
                t = Math.min(t, box[1]);
                r = Math.max(r, box[2]);
                b = Math.max(b, box[3]);
            } else (on ? taken : saved).add(box);
        }
        float w = r - l, h = b - t, dx = el.left() - l, dy = el.top() - t, defX = Elem.defaults(id)[0];
        boolean mid = Elem.centered(id);
        boolean fits = t >= 0 && b <= sh && (mid || l >= 0 && r <= sw);
        boolean clear = fits && free(taken, l, t, w, h, 0);
        if (clear && (!fresh || free(saved, l, t, w, h, 0))) return;

        List<float[]> keep = id == Elem.SEARCH
                ? List.of(new float[]{ sw / 2 - 88, sh / 2 - 101, sw / 2 + 88, sh / 2 + 101 })
                : List.of(new float[]{ sw / 2 - 15, sh / 2 - 15, sw / 2 + 15, sh / 2 + 15 },
                          new float[]{ sw / 2 - 90, sh - 50, sw / 2 + 90, sh },
                          new float[]{ 0, sh - 140, 320, sh });
        for (int pass = 0; pass < 5; pass++) {
            if (clear && pass == 2) return;
            List<float[]> block = new ArrayList<>(taken);
            if (pass < 2) block.addAll(saved);
            if (pass < 3) block.addAll(keep);
            float from = pass == 0 ? 100 : 5;
            for (float x = mid ? l : from; x <= (mid ? l : sw - w - 5); x += 5) {
                for (float y = mid ? t : from; y <= sh - h - 5; y += 5) {
                    if (!free(block, x, y, w, h, pass < 4 ? 10 : 2)) continue;
                    el.setPos(mid ? defX : x + dx - el.offX(), y + dy);
                    return;
                }
            }
        }
        if (!fits) el.setPos(mid ? defX : Math.max(0, Math.min(sw - w, l)) + dx - el.offX(), Math.max(0, Math.min(sh - h, t)) + dy);
    }

    private static boolean free(List<float[]> block, float x, float y, float w, float h, float gap) {
        for (float[] o : block) if (x < o[2] + gap && x + w > o[0] - gap && y < o[3] + gap && y + h > o[1] - gap) return false;
        return true;
    }

    private void flushPositions() {
        if (!posDirty) return;
        posDirty = false;
        DataStore.saveData();
        if (DataStore.settings.nowPlaying) DataStore.saveSettings();
    }

    @Override
    public void removed() {
        flushPositions();
        super.removed();
    }

    private void leaveTo(Screen next) {
        posDirty = true;
        flushPositions();
        Minecraft.getInstance().gui.setScreen(next);
    }

    @Override
    protected void init() {
        super.init();
        if (Elem.POS.length != Elem.COUNT) ErrorReport.check("E1113", "HUD Editor Slots", "POS has " + Elem.POS.length + " slots, COUNT is " + Elem.COUNT);
        ErrorReport.run("E1114", "HUD Auto Spot", HudEditScreen::autoSpot);
        clampAll();
    }

    @Override public boolean isPauseScreen()    { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    private Elem selected() {
        if (selectedId >= 0 && Elem.isEnabled(selectedId)) return Elem.of(selectedId, Minecraft.getInstance());
        selectedId = -1;
        pile = List.of();
        return null;
    }

    private List<Elem> buildElems() {
        Minecraft mc = Minecraft.getInstance();
        elemBuf.clear();
        for (int id = 0; id < Elem.TOTAL; id++) if (Elem.isEnabled(id)) elemBuf.add(Elem.of(id, mc));
        return elemBuf;
    }

    private int pick(double mx, double my) {
        Elem sel = selected();
        List<Elem> els = buildElems();
        for (int pad = 0; pad <= 3; pad += 3) {
            if (sel != null && sel.hit(mx, my, pad)) return sel.id;
            int best = -1;
            long bestA = Long.MAX_VALUE;
            for (Elem el : els) {
                long a = (long) el.w * el.h;
                if (a < bestA && el.hit(mx, my, pad)) { best = el.id; bestA = a; }
            }
            if (best >= 0) return best;
        }
        return -1;
    }

    private List<Integer> pileAt(double mx, double my) {
        List<Elem> els = new ArrayList<>(buildElems());
        els.removeIf(el -> !el.hit(mx, my, 0));
        els.sort(Comparator.comparingLong(el -> (long) el.w * el.h));
        return els.size() > 1 ? els.stream().map(Elem::id).toList() : List.of();
    }

    private Hit hitAt(double mx, double my) {
        for (int i = hits.size() - 1; i >= 0; i--) if (hits.get(i).has(mx, my)) return hits.get(i);
        return null;
    }

    private void place(Elem el, float left, float top) {
        el.setPos(Math.max(0, Math.min(width - el.w, left)) - el.offX(), Math.max(0, Math.min(height - el.h, top)));
        posDirty = true;
    }

    private void clamp(int id) {
        DataStore.HudPos p = Elem.pos(id);
        Elem el = Elem.of(id, Minecraft.getInstance());
        if (el.tied() || p != null && p.y < 0) return;
        if (p != null && p.x < 0) {
            p.y = Math.max(0, Math.min(height - el.h, p.y));
            return;
        }
        float l = el.left(), t = el.top();
        if (l < 0 || t < 0 || l > Math.max(0, width - el.w) || t > Math.max(0, height - el.h)) place(el, l, t);
    }

    private void clampAll() {
        for (int id = 0; id < Elem.TOTAL; id++) if (Elem.isEnabled(id)) clamp(id);
    }

    private static float[] values() {
        float[] v = new float[Elem.TOTAL * 3];
        for (int id = 0; id < Elem.TOTAL; id++) {
            DataStore.HudPos p = Elem.pos(id);
            v[id * 3]     = p == null ? DataStore.settings.notchOffsetX : p.x;
            v[id * 3 + 1] = p == null ? DataStore.settings.notchOffsetY : p.y;
            v[id * 3 + 2] = p == null ? DataStore.settings.notchScale : p.scale;
        }
        return v;
    }

    private void step(String run, Runnable change) {
        float[] before = values();
        change.run();
        if (Arrays.equals(before, values())) return;
        posDirty = true;
        if (run == null || !run.startsWith("scale")) pile = List.of();
        if (dragFrom != null) return;
        long now = Util.getMillis();
        if (run == null || !run.equals(runKey) || now - runAt > 700) undo.push(before);
        redo.clear();
        runKey = run;
        runAt = now;
    }

    private void history(ArrayDeque<float[]> from, ArrayDeque<float[]> to) {
        if (pressed || dragFrom != null || from.isEmpty()) return;
        to.push(values());
        float[] v = from.pop();
        for (int id = 0; id < Elem.TOTAL; id++) {
            DataStore.HudPos p = Elem.pos(id);
            if (p == null) {
                DataStore.settings.notchOffsetX = v[id * 3];
                DataStore.settings.notchOffsetY = v[id * 3 + 1];
                DataStore.settings.notchScale   = v[id * 3 + 2];
            } else {
                p.x = v[id * 3];
                p.y = v[id * 3 + 1];
                p.scale = v[id * 3 + 2];
            }
        }
        clampAll();
        pile = List.of();
        runKey = null;
        posDirty = true;
    }

    private void center(boolean horiz, boolean vert) {
        Elem el = selected();
        if (el != null) step(null, () -> place(el, horiz ? (width - el.w) / 2f : el.left(), vert ? (height - el.h) / 2f : el.top()));
    }

    private void nudge(int dx, int dy) {
        Elem el = selected();
        if (el != null) step("nudge" + el.id, () -> place(el, el.left() + dx, el.top() + dy));
    }

    private void reset() {
        Elem el = selected();
        if (el == null) return;
        step(null, () -> {
            float[] d = Elem.defaults(el.id);
            el.setScale(d[2]);
            el.setPos(d[0], d[1]);
            freeSpot(el.id, Set.of(), false);
        });
    }

    private void openSettings(Elem el) {
        SettingsScreen next = new SettingsScreen();
        next.openFeature(el.feature());
        leaveTo(next);
    }

    private void cycleSelected(int dir) {
        int cur = selectedId >= 0 ? selectedId : dir > 0 ? -1 : Elem.TOTAL;
        for (int s = 1; s <= Elem.TOTAL; s++) {
            int k = Math.floorMod(cur + dir * s, Elem.TOTAL);
            if (!Elem.isEnabled(k)) continue;
            selectedId = k;
            pile = List.of();
            return;
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int k = event.key();
        if (k == InputConstants.KEY_ESCAPE) { leaveTo(parent); return true; }
        boolean ctrl = InputConstants.isKeyDown(InputConstants.KEY_LCONTROL)
                    || InputConstants.isKeyDown(InputConstants.KEY_RCONTROL);
        boolean shift = Minecraft.getInstance().hasShiftDown();
        if (ctrl && k == InputConstants.KEY_H) { center(true, false); return true; }
        if (ctrl && k == InputConstants.KEY_V) { center(false, true); return true; }
        if (ctrl && k == InputConstants.KEY_Z) { history(undo, redo); return true; }
        if (ctrl && k == InputConstants.KEY_Y) { history(redo, undo); return true; }
        if (k == InputConstants.KEY_TAB) { if (!pressed && resize == null) cycleSelected(shift ? -1 : 1); return true; }
        int by = shift ? 10 : 1;
        if (k == InputConstants.KEY_LEFT)  nudge(-by, 0);
        if (k == InputConstants.KEY_RIGHT) nudge(by, 0);
        if (k == InputConstants.KEY_UP)    nudge(0, -by);
        if (k == InputConstants.KEY_DOWN)  nudge(0, by);
        return true;
    }

    private boolean flipX(Elem el) { return el.left() + el.w + 8 > width; }
    private boolean flipY(Elem el) { return el.top() + el.h + 8 > height; }
    private float cornerX(Elem el) { return flipX(el) ? el.left() - 4 : el.left() + el.w + 4; }
    private float cornerY(Elem el) { return flipY(el) ? el.top() - 4 : el.top() + el.h + 4; }

    private boolean onCorner(Elem el, double mx, double my) {
        return el != null && !el.tied() && !el.hit(mx, my, 0) && Math.hypot(mx - cornerX(el), my - cornerY(el)) < 8;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return true;
        double mx = event.x(), my = event.y();
        Hit hit = hitAt(mx, my);
        if (hit != null) { hit.fn.run(); return true; }
        Elem el = selected();
        if (onCorner(el, mx, my)) {
            float l = el.left(), t = el.top();
            resize = new Resize(flipX(el), flipY(el), l, t, l + el.w, t + el.h, el.scale);
            grabX = mx - (resize.fx ? resize.l : resize.r);
            grabY = my - (resize.fy ? resize.t : resize.b);
            dragFrom = values();
            return true;
        }
        selectedId = pick(mx, my);
        pile = pileAt(mx, my);
        pileTop = 0;
        if (!pile.contains(selectedId)) pile = List.of();
        el = selected();
        if (el == null) return true;
        pressed = true;
        pressX = mx;
        pressY = my;
        grabX = mx - el.left();
        grabY = my - el.top();
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT || !pressed && resize == null) return false;
        Elem el = selected();
        if (el == null) return false;
        double mx = event.x(), my = event.y();
        if (resize != null) {
            resizeTo(el, (float) (mx - grabX), (float) (my - grabY));
            return true;
        }
        if (dragFrom == null) {
            if (Math.hypot(mx - pressX, my - pressY) < 2) return true;
            dragFrom = values();
        }
        if (!el.tied()) place(el, snap(el, (float) (mx - grabX), true), snap(el, (float) (my - grabY), false));
        return true;
    }

    private void resizeTo(Elem el, float cx, float cy) {
        Resize r = resize;
        float w0 = Math.max(1, r.r - r.l), h0 = Math.max(1, r.b - r.t);
        float w = r.fx ? r.r - cx : cx - r.l, h = r.fy ? r.b - cy : cy - r.t;
        float s = r.scale * (w * w0 + h * h0) / (w0 * w0 + h0 * h0);
        s = el.id == Elem.NOTCH ? Math.max(0.5f, Math.min(2f, Math.round(s * 2) / 2f)) : GuiUtil.clampScale(Math.round(s * 20) / 20f);
        if (s == el.scale) return;
        el.setScale(s);
        Elem now = Elem.of(el.id, Minecraft.getInstance());
        place(now, r.fx ? r.r - now.w : r.l, r.fy ? r.b - now.h : r.t);
    }

    private float snap(Elem el, float at, boolean xAxis) {
        float len = xAxis ? el.w : el.h, full = xAxis ? width : height;
        float[] best = { SNAP, at, Float.NaN };
        if (!Minecraft.getInstance().hasShiftDown()) {
            near(best, at, len, 0, 0);
            near(best, at, len, full / 2f, 0.5f);
            near(best, at, len, full, 1);
            if (Float.isNaN(best[2])) for (Elem o : buildElems()) {
                if (o.id == el.id || el.id == Elem.MAP && o.tied()) continue;
                float a = xAxis ? o.left() : o.top(), b = a + (xAxis ? o.w : o.h);
                for (float f = 0; f <= 1; f++) {
                    near(best, at, len, a, f);
                    near(best, at, len, b, f);
                }
                near(best, at, len, (a + b) / 2f, 0.5f);
            }
        }
        boolean fits = best[1] >= 0 && best[1] <= full - len;
        if (xAxis) guideX = fits ? best[2] : Float.NaN;
        else       guideY = fits ? best[2] : Float.NaN;
        return best[1];
    }

    private static void near(float[] best, float at, float len, float line, float part) {
        float d = Math.abs(at + len * part - line);
        if (d >= best[0]) return;
        best[0] = d;
        best[1] = line - len * part;
        best[2] = line;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            if (dragFrom != null) {
                if (!Arrays.equals(dragFrom, values())) { undo.push(dragFrom); redo.clear(); }
                if (resize == null) pile = List.of();
                runKey = null;
            }
            dragFrom = null;
            resize = null;
            pressed = false;
            guideX = guideY = Float.NaN;
            flushPositions();
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (resize != null) return true;
        Hit hit = hitAt(mx, my);
        if (hit != null && hit != done && hit.fn != NONE && pile.size() > 1 && hit.tip == null) { pileTop -= (int) Math.signum(sy); return true; }
        int k = pressed || hit != null ? selectedId : pick(mx, my);
        if (k < 0) return false;
        Minecraft mc = Minecraft.getInstance();
        Elem el = Elem.of(k, mc);
        step("scale" + k, () -> {
            el.setScale(k == Elem.NOTCH ? Math.max(0.5f, Math.min(2f, DataStore.settings.notchScale + (sy > 0 ? 0.5f : -0.5f))) : stepScale(el.scale, sy));
            clamp(k);
        });
        if (pressed) {
            Elem now = Elem.of(k, mc);
            grabX = mx - now.left();
            grabY = my - now.top();
        }
        return true;
    }

    private static float stepScale(float scale, double sy) {
        return GuiUtil.clampScale(Math.round((scale + sy * 0.05) * 20) / 20f);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        super.extractRenderState(g, mx, my, delta);
        Minecraft mc = Minecraft.getInstance();
        gs = Math.max(1, (int) Math.round(mc.getWindow().getGuiScale()));
        UiText.setUnit(gs);
        theme = Theme.current();

        Elem sel = selected();
        boolean busy = dragFrom != null;
        Hit over = busy ? null : hitAt(mx, my);
        int hover = busy || over != null ? -1 : pick(mx, my);
        int focus = !busy && rowHover >= 0 && Elem.isEnabled(rowHover) ? rowHover : selectedId;

        long now = Util.getMillis();
        float target = busy ? 0.64f : focus >= 0 ? 0.5f : 0f;
        dim += (target - dim) * (1f - (float) Math.exp((frameAt - now) / 50f));
        if (Math.abs(target - dim) < 0.004f) dim = target;
        frameAt = now;

        g.fill(0, 0, width, height, 0x29000000);
        List<Elem> els = new ArrayList<>(buildElems());
        els.sort((a, b) -> a.id == focus ? 1 : b.id == focus ? -1 : Long.compare((long) b.w * b.h, (long) a.w * a.h));
        for (Elem el : els) {
            if (el.id == focus) veil(g);
            el.draw(g, mc);
            outline(g, el, el.id == selectedId ? lineColor() : el.id == hover || el.id == rowHover ? 0xF2FFFFFF : 0x80FFFFFF);
            if (el.id == selectedId && !el.tied()) corner(g, el, resize != null || over == null && onCorner(el, mx, my) ? 0xFFFFFFFF : lineColor());
        }
        if (focus < 0) veil(g);
        if (hover >= 0 && focus >= 0 && hover != focus) outline(g, Elem.of(hover, mc), 0xF2FFFFFF);

        if (!Float.isNaN(guideX)) thin(g, Math.min(guideX, width - 1f / gs), 0, height, true, Theme.alpha(lineColor(), 0.95f));
        if (!Float.isNaN(guideY)) thin(g, 0, Math.min(guideY, height - 1f / gs), width, false, Theme.alpha(lineColor(), 0.95f));

        g.nextStratum();
        hits.clear();
        rowHover = -1;
        controls(g, sel, busy, mx, my);

        if (resize != null || busy && sel != null && !sel.tied()) g.requestCursor(CursorTypes.RESIZE_ALL);
        else if (over != null && over.fn != NONE) g.requestCursor(CursorTypes.POINTING_HAND);
        else if (over == null && onCorner(sel, mx, my)) g.requestCursor(CursorTypes.RESIZE_ALL);
    }

    private void veil(GuiGraphicsExtractor g) {
        g.nextStratum();
        g.fill(0, 0, width, height, Theme.alpha(0xFF000000, dim));
        g.nextStratum();
    }

    private static int lineColor() {
        return LINE[Math.max(0, Math.min(LINE.length - 1, DataStore.settings.uiAccent))];
    }

    private static void outline(GuiGraphicsExtractor g, Elem el, int color) {
        float x0 = el.left() - 4, y0 = el.top() - 4, x1 = el.left() + el.w + 4, y1 = el.top() + el.h + 4;
        SmoothShapes.stroke(g, x0 - 0.5f, y0 - 0.5f, x1 + 0.5f, y1 + 0.5f, 5.5f, 2f, 0x59000000);
        SmoothShapes.stroke(g, x0, y0, x1, y1, 5f, 1f, color);
    }

    private void corner(GuiGraphicsExtractor g, Elem el, int color) {
        hook(g, el, 4.5f, 0x66000000);
        hook(g, el, 3f, color);
    }

    private void hook(GuiGraphicsExtractor g, Elem el, float w, int c) {
        boolean l = flipX(el), t = flipY(el);
        float sx = l ? 1 : -1, sy = t ? 1 : -1, h = w / 2;
        float x = cornerX(el) + sx * 0.5f, y = cornerY(el) + sy * 0.5f;
        float len = Math.min(9f, Math.min(el.w + 8, el.h + 8) * 0.45f), r = Math.min(4.5f, len);
        float from = (float) Math.PI * (l ? t ? 1f : 0.5f : t ? 1.5f : 0f);
        SmoothShapes.ring(g, x + sx * r, y + sy * r, r - h, r + h, new float[]{ from }, new float[]{ from + (float) Math.PI / 2 }, new int[]{ c });
        float near = r - 0.5f, far = len + h;
        float top = t ? y + near : y - far, left = l ? x + near : x - far;
        SmoothShapes.rect(g, x - h, top, x + h, top + far - near, t ? 0 : h, t ? 0 : h, t ? h : 0, t ? h : 0, c, c, false, 0);
        SmoothShapes.rect(g, left, y - h, left + far - near, y + h, l ? 0 : h, l ? h : 0, l ? h : 0, l ? 0 : h, c, c, false, 0);
    }

    private void thin(GuiGraphicsExtractor g, float x, float y, float len, boolean vertical, int color) {
        var pose = g.pose();
        pose.pushMatrix();
        pose.scale(1f / gs, 1f / gs);
        int px = Math.round(x * gs), py = Math.round(y * gs), n = Math.round(len * gs);
        g.fill(px, py, px + (vertical ? 1 : n), py + (vertical ? n : 1), color);
        pose.popMatrix();
    }

    private float px(float v) { return Math.round(v * gs) / (float) gs; }

    private static float tw(String s, Font f) { return UiText.width(s, f) - 1f; }

    private int text()  { return theme.light ? 0xFF1D1D1F : 0xFFECECEE; }
    private int muted() { return theme.light ? 0xFF6E6E73 : 0xFFA4A4AC; }
    private int faint() { return theme.light ? 0xFFA8A8AE : 0xFF66666E; }
    private int sep()   { return theme.light ? 0x1C000000 : 0x1FFFFFFF; }
    private int over()  { return theme.light ? 0x12000000 : 0x1CFFFFFF; }

    private Hit panel(GuiGraphicsExtractor g, float x, float y, float w, float h, float r) {
        SmoothShapes.halo(g, x, y + 2.5f, x + w, y + h, r, 9f, theme.light ? 0x30000000 : 0x3D000000);
        SmoothShapes.rect(g, x, y, x + w, y + h, r, theme.light ? 0xF2FAFAFC : 0xED101014);
        SmoothShapes.stroke(g, x, y, x + w, y + h, r, 0.5f, theme.light ? 0xF2FFFFFF : 0x33FFFFFF);
        Hit hit = new Hit(x, y, w, h, null, NONE);
        hits.add(hit);
        return hit;
    }

    private void button(GuiGraphicsExtractor g, float x, float y, String icon, String tip, boolean on, int mx, int my, Runnable fn) {
        Hit hit = new Hit(x, y, 18, 18, on ? tip : null, on ? fn : NONE);
        hits.add(hit);
        if (on && hit.has(mx, my)) SmoothShapes.rect(g, x, y, x + 18, y + 18, 9, over());
        Icons.draw(icon, g, x + 9, y + 9, 9.5f, on ? text() : faint());
    }

    private void controls(GuiGraphicsExtractor g, Elem sel, boolean busy, int mx, int my) {
        List<Hit> block = new ArrayList<>();
        if (sel != null) {
            boolean tied = sel.tied();
            String info = tied ? "Tied to Map" : String.format(Locale.US, "%.2fx", sel.scale);
            float nameW = tw(sel.label, Font.SB10) + 6, tagW = nameW + (tied ? 9 : 0) + tw(info, Font.R10) + 16;
            float pw = busy ? tagW : tagW + 7 + (tied ? 2 : 3) * 18, ph = busy ? 17 : 22;
            float x = px(Math.max(6, Math.min(width - pw - 6, sel.left() + sel.w / 2f - pw / 2)));
            float below = sel.top() + sel.h + 11, y = below;
            if (y + ph > height - 34) y = sel.top() - ph - 9;
            if (y < 4) y = Math.max(4, Math.min(height - 60, below));
            y = px(y);
            Hit pill = panel(g, x, y, pw, ph, ph / 2);
            block.add(pill);
            float tx = x + 8, ty = y + (ph - 7) / 2;
            UiText.draw(g, sel.label, tx, ty, text(), Font.SB10);
            tx += nameW;
            if (tied) { Icons.draw("lock", g, tx + 3, ty + 3.2f, 8f, muted()); tx += 9; }
            UiText.draw(g, info, tx, ty, muted(), Font.R10);
            if (!busy) {
                float bx = x + tagW;
                thin(g, bx - 2, y + 6, ph - 12, true, sep());
                if (!tied) { button(g, bx, y + 2, "center", "Center", true, mx, my, () -> center(true, false)); bx += 18; }
                button(g, bx, y + 2, "reset", "Reset", true, mx, my, this::reset);
                button(g, bx + 18, y + 2, "cog", "Open Settings", true, mx, my, () -> openSettings(sel));
                if (pile.size() > 1) block.add(pileList(g, pill, y < sel.top(), mx, my));
            }
        }
        if (!busy) bar(g, sel == null ? "Click a HUD to move it" : "Scroll to resize", block, mx, my);

        Hit tip = hitAt(mx, my);
        if (busy || tip == null || tip.tip == null) return;
        float w = tw(tip.tip, Font.R10) + 12;
        float x = px(Math.max(4, Math.min(width - w - 4, tip.x + tip.w / 2 - w / 2))), y = tip.y < 40 ? tip.y + tip.h + 6 : tip.y - 21;
        panel(g, x, y, w, 15, 5);
        UiText.draw(g, tip.tip, x + 6, y + 4, text(), Font.R10);
    }

    private Hit pileList(GuiGraphicsExtractor g, Hit pill, boolean up, int mx, int my) {
        Minecraft mc = Minecraft.getInstance();
        int rows = Math.min(pile.size(), Math.max(1, (height - 62) / 15));
        pileTop = Math.max(0, Math.min(pile.size() - rows, pileTop));
        String head = pile.size() + " HUDs Here";
        float w = tw(head, Font.R10) + 20, h = rows * 15 + 20;
        for (int id : pile) w = Math.max(w, tw(Elem.of(id, mc).label, Font.R10) + 34);
        float x = pill.x + (pill.w - w) / 2, above = pill.y - h - 5, y = up ? above : pill.y + pill.h + 5;
        if (y + h > height - 38) y = above;
        if (y < 4) {
            y = Math.max(4, Math.min(height - h - 38, pill.y));
            x = pill.x + pill.w + 5 + w <= width - 4 ? pill.x + pill.w + 5 : pill.x - w - 5;
        }
        x = px(Math.max(4, Math.min(width - w - 4, x)));
        y = px(y);
        Hit box = panel(g, x, y, w, h, 8);
        UiText.draw(g, head, x + 10, y + 6, muted(), Font.R10);
        for (int i = 0; i < rows; i++) {
            int id = pile.get(pileTop + i);
            Hit row = new Hit(x + 4, y + 16 + i * 15, w - 8, 15, null, () -> selectedId = id);
            hits.add(row);
            boolean on = id == selectedId, hov = row.has(mx, my);
            if (hov) rowHover = id;
            if (on || hov) SmoothShapes.rect(g, row.x, row.y, row.x + row.w, row.y + row.h, 5, on ? theme.accent(0) : over());
            UiText.draw(g, Elem.of(id, mc).label, row.x + 6, row.y + 4, on ? theme.onAccent : text(), Font.R10);
        }
        return box;
    }

    private void bar(GuiGraphicsExtractor g, String hint, List<Hit> block, int mx, int my) {
        boolean hist = !undo.isEmpty() || !redo.isEmpty();
        float doneW = tw("Done", Font.R10) + 14;
        float w = (hist ? 50 : 10) + tw(hint, Font.R10) + doneW + 14, h = 24;
        float x = Math.round((width - w) / 2);
        float low = height - h - 9, y = low;
        List<Elem> els = buildElems();
        while (y > height / 2f && covers(els, block, x, y, w, h)) y -= 4;
        if (y <= height / 2f) y = low;
        panel(g, x, y, w, h, 12);
        float tx = x + 10;
        if (hist) {
            button(g, x + 4, y + 3, "undo", "Undo", !undo.isEmpty(), mx, my, () -> history(undo, redo));
            button(g, x + 22, y + 3, "redo", "Redo", !redo.isEmpty(), mx, my, () -> history(redo, undo));
            thin(g, x + 44, y + 6, h - 12, true, sep());
            tx = x + 50;
        }
        UiText.draw(g, hint, tx, y + 8.5f, muted(), Font.R10);
        done = new Hit(x + w - doneW - 4, y + 4, doneW, 16, null, () -> leaveTo(parent));
        hits.add(done);
        SmoothShapes.rect(g, done.x, done.y, done.x + done.w, done.y + done.h, 8, Theme.alpha(theme.accent(0), done.has(mx, my) ? 0.85f : 1f));
        UiText.draw(g, "Done", done.x + 7, done.y + 4.5f, theme.onAccent, Font.R10);
    }

    private static boolean covers(List<Elem> els, List<Hit> block, float x, float y, float w, float h) {
        for (Elem el : els) {
            if (x - 14 < el.left() + el.w + 4 && x + w + 14 > el.left() - 4 && y < el.top() + el.h + 4 && y + h > el.top() - 4) return true;
        }
        for (Hit b : block) if (x < b.x + b.w + 4 && x + w > b.x - 4 && y < b.y + b.h + 4 && y + h > b.y - 4) return true;
        return false;
    }

    private record Elem(int id, String label, float scale, int x, int y, int w, int h) {

        Elem { h -= gap(id, scale); }

        static int gap(int id, float scale) {
            return (int) (switch (id) {
                case 0 -> 3;
                case 4, 12 -> 2;
                case 8, 19, 21, 23, 24, 25 -> 0;
                default -> 1;
            } * scale);
        }

        float fullBottom() { return top() + h + gap(id, scale); }

        static final int COUNT = 27, MAP = 8, IMAGE = 19, SEARCH = 24, NOTCH = 25;
        static final int TOTAL = COUNT + ActionbarParser.STATS.size();

        static final DataStore.HudPos[] POS = {
            DataStore.puzzleOverlayHud, DataStore.clockHud, DataStore.terminalTrackerHud, DataStore.explosiveShotHud,
            DataStore.terminalSplitsHud, DataStore.simonSaysProgressHud, DataStore.petSwapTitleHud, DataStore.tacticalInsertionHud,
            DataStore.dungeonMapHud, DataStore.scoreTitleHud, DataStore.secretDisplayHud, DataStore.mapInfoHud,
            DataStore.dungeonSplitsHud, DataStore.stormDeathTimerHud, DataStore.timerHud, DataStore.timerPopupHud,
            DataStore.pestTimerHud, DataStore.mouseLockHud, DataStore.positionalAlertsHud,
            DataStore.screenImageHud, DataStore.screenTextHud, DataStore.bestiaryHud, DataStore.bloodRushHud,
            DataStore.dailyHud, DataStore.searchBarHud, null, DataStore.venomousStacksHud
        };

        static DataStore.HudPos pos(int id) {
            return id < COUNT ? POS[id] : DataStore.getActionbarPos(ActionbarParser.STATS.get(id - COUNT).id);
        }

        static float[] defaults(int id) {
            DataStore.HudPos p = pos(id);
            return p == null ? new float[]{ 0, 0, 1 } : new float[]{ p.defX, p.defY, p.defScale };
        }

        static boolean centered(int id) { return id == NOTCH || pos(id).defX < 0; }

        static boolean atDefault(int id) {
            DataStore.HudPos p = pos(id);
            return p == null ? DataStore.settings.notchOffsetX == 0 && DataStore.settings.notchOffsetY == 0 : p.x == p.defX && p.y == p.defY;
        }

        String feature() {
            return switch (id) {
                case 4 -> "Dungeon Splits";
                case 15 -> "Timer";
                case 23 -> "Daily Reminders";
                default -> id < COUNT ? label : "Action Bar Customizer";
            };
        }

        static boolean isEnabled(int id) {
            return switch (id) {
                case 0 -> DataStore.settings.puzzleOverlay;
                case 1 -> DataStore.settings.clockDisplay;
                case 2 -> DataStore.settings.terminalTracker;
                case 3 -> DataStore.settings.explosiveShot;
                case 4 -> DataStore.settings.terminalSplits;
                case 5 -> DataStore.settings.simonSaysProgress;
                case 6 -> DataStore.settings.petSwapTitle;
                case 7 -> DataStore.settings.tacticalInsertionTimer;
                case 8 -> DataStore.settings.mapEnabled;
                case 9 -> DataStore.settings.mapScoreMessages;
                case 10 -> DataStore.settings.secretDisplay;
                case 11 -> MapInfoHud.enabled();
                case 12 -> DataStore.settings.dungeonSplits;
                case 13 -> StormDeathTime.hudEnabled();
                case 14, 15 -> DataStore.settings.timerDisplay;
                case 16 -> DataStore.settings.pestTimer;
                case 17 -> DataStore.settings.mouseLock && DataStore.settings.mouseLockIndicator;
                case 18 -> DataStore.settings.positionalAlerts;
                case 19 -> ScreenOverlay.imageEnabled();
                case 20 -> ScreenOverlay.textEnabled();
                case 21 -> DataStore.settings.bestiaryHud;
                case 22 -> DataStore.settings.bloodRushSplits;
                case 23 -> DataStore.settings.dailyReminders && DataStore.settings.dailyRemindHud;
                case 24 -> DataStore.settings.inventorySearch;
                case 25 -> DataStore.settings.nowPlaying;
                case 26 -> DataStore.settings.venomousStacks;
                default -> DataStore.settings.actionbarParser && ActionbarParser.STATS.get(id - COUNT).isCustom();
            };
        }

        static Elem of(int id, Minecraft mc) {
            return switch (id) {
                case 0 -> {
                    float s = GuiUtil.clampScale(DataStore.puzzleOverlayHud.scale);
                    int w = (int)(PuzzleOverlay.baseWidth(mc) * s);
                    int h = (int)(PuzzleOverlay.baseHeight(mc) * s);
                    float x, y;
                    if (DataStore.settings.puzzleMapTied) {
                        float[] p = PuzzleOverlay.tiedPos(w, h);
                        x = p[0]; y = p[1];
                    } else {
                        x = DataStore.puzzleOverlayHud.x; y = DataStore.puzzleOverlayHud.y;
                    }
                    yield new Elem(0, "Puzzle Overlay", s, (int) x, (int) y, w, h);
                }
                case 1 -> {
                    float s = GuiUtil.clampScale(DataStore.clockHud.scale);
                    yield new Elem(1, "Clock Display", s,
                            (int) DataStore.clockHud.x, (int) DataStore.clockHud.y,
                            (int)(ClockOverlay.baseWidth(mc) * s), (int)(ClockOverlay.baseHeight(mc) * s));
                }
                case 2 -> {
                    float s = GuiUtil.clampScale(DataStore.terminalTrackerHud.scale);
                    int previewW = (int)(TerminalTracker.previewWidth(mc) * s);
                    yield new Elem(2, "Terminal Tracker", s,
                            (int)(DataStore.terminalTrackerHud.x - previewW / 2f), (int) DataStore.terminalTrackerHud.y,
                            previewW, (int)(mc.font.lineHeight * s));
                }
                case 3 -> {
                    float s = GuiUtil.clampScale(DataStore.explosiveShotHud.scale);
                    String preview = DataStore.settings.explosiveShotShowTotal
                            ? "32,502,983,688 | 4 Enemies"
                            : "8,125,745,922";
                    int previewW = (int)(mc.font.width(preview) * s);
                    float ex = ExplosiveShot.resolvedX(mc);
                    float ey = ExplosiveShot.resolvedY(mc);
                    yield new Elem(3, "Explosive Shot Tracker", s,
                            (int)(ex - previewW / 2f), (int) ey,
                            previewW, (int)(mc.font.lineHeight * s));
                }
                case 4 -> {
                    float s = GuiUtil.clampScale(DataStore.terminalSplitsHud.scale);
                    yield new Elem(4, "Terminal Splits", s,
                            (int) DataStore.terminalSplitsHud.x, (int) DataStore.terminalSplitsHud.y,
                            (int)(TerminalSplits.previewWidth() * s),
                            (int)(TerminalSplits.previewHeight() * s));
                }
                case 5 -> {
                    float s = GuiUtil.clampScale(DataStore.simonSaysProgressHud.scale);
                    int w = (int)(SimonSaysProgressDisplay.previewWidth(mc) * s);
                    yield new Elem(5, "Simon Says Progress", s,
                            (int)(DataStore.simonSaysProgressHud.x - w / 2f), (int) DataStore.simonSaysProgressHud.y,
                            w, (int)(mc.font.lineHeight * s));
                }
                case 6 -> {
                    float s = GuiUtil.clampScale(DataStore.petSwapTitleHud.scale);
                    int previewW = (int)(PetSwapTitle.previewWidth(mc) * s);
                    yield new Elem(6, "Pet Swap Title", s,
                            (int)(PetSwapTitle.resolvedX(mc) - previewW / 2f), (int) PetSwapTitle.resolvedY(mc),
                            previewW, (int)(mc.font.lineHeight * s));
                }
                case 7 -> {
                    float s = GuiUtil.clampScale(DataStore.tacticalInsertionHud.scale);
                    int previewW = (int)(TacticalInsertionTimer.previewWidth(mc) * s);
                    yield new Elem(7, "Tactical Insertion Timer", s,
                            (int) DataStore.tacticalInsertionHud.x, (int) DataStore.tacticalInsertionHud.y,
                            previewW, (int)(mc.font.lineHeight * s));
                }
                case 8 -> {
                    float s = GuiUtil.clampScale(DataStore.dungeonMapHud.scale);
                    yield new Elem(8, "Dungeon Map", s,
                            (int) DataStore.dungeonMapHud.x, (int) DataStore.dungeonMapHud.y,
                            (int)(MapHud.baseSize() * s), (int)(MapHud.baseSize() * s));
                }
                case 9 -> {
                    float s = GuiUtil.clampScale(DataStore.scoreTitleHud.scale);
                    int previewW = (int)(ScoreMessages.previewWidth(mc) * s);
                    yield new Elem(9, "270/300 Score", s,
                            (int)(ScoreMessages.resolvedX(mc) - previewW / 2f), (int) ScoreMessages.resolvedY(mc),
                            previewW, (int)(mc.font.lineHeight * s));
                }
                case 10 -> {
                    float s = GuiUtil.clampScale(DataStore.secretDisplayHud.scale);
                    int previewW = (int)(SecretsDisplay.previewWidth(mc) * s);
                    yield new Elem(10, "Secret Display", s,
                            (int)(DataStore.secretDisplayHud.x - previewW / 2f), (int) DataStore.secretDisplayHud.y,
                            previewW, (int)(mc.font.lineHeight * s));
                }
                case 11 -> {
                    float s = GuiUtil.clampScale(DataStore.mapInfoHud.scale);
                    int w = (int)(MapInfoHud.baseWidth(mc) * s);
                    int h = (int)(MapInfoHud.baseHeight(mc) * s);
                    float x, y;
                    if (DataStore.settings.mapInfoMapTied) {
                        float[] a = MapHud.tiedAnchor();
                        x = a[0] - w / 2f; y = a[1];
                    } else {
                        x = DataStore.mapInfoHud.x; y = DataStore.mapInfoHud.y;
                    }
                    yield new Elem(11, "Map Info", s, (int) x, (int) y, w, h);
                }
                case 12 -> {
                    float s = GuiUtil.clampScale(DataStore.dungeonSplitsHud.scale);
                    yield new Elem(12, "Dungeon Splits", s,
                            (int) DataStore.dungeonSplitsHud.x, (int) DataStore.dungeonSplitsHud.y,
                            (int)(DungeonSplits.previewWidth() * s),
                            (int)(DungeonSplits.previewHeight() * s));
                }
                case 13 -> {
                    float s = GuiUtil.clampScale(DataStore.stormDeathTimerHud.scale);
                    yield new Elem(13, "Storm Death Time", s,
                            (int) DataStore.stormDeathTimerHud.x, (int) DataStore.stormDeathTimerHud.y,
                            (int)(StormDeathTime.previewWidth(mc) * s), (int)(mc.font.lineHeight * s));
                }
                case 14 -> {
                    float s = GuiUtil.clampScale(DataStore.timerHud.scale);
                    yield new Elem(14, "Timer", s,
                            (int) DataStore.timerHud.x, (int) DataStore.timerHud.y,
                            (int)(Timer.previewWidth(mc) * s), (int)(mc.font.lineHeight * s));
                }
                case 15 -> {
                    float s = GuiUtil.clampScale(DataStore.timerPopupHud.scale);
                    int previewW = (int)(Timer.popupPreviewWidth(mc) * s);
                    yield new Elem(15, "Timer Popup", s,
                            (int)(Timer.resolvedPopupX(mc) - previewW / 2f), (int) Timer.resolvedPopupY(mc),
                            previewW, (int)(mc.font.lineHeight * s));
                }
                case 16 -> {
                    float s = GuiUtil.clampScale(DataStore.pestTimerHud.scale);
                    int previewW = (int)(PestTimer.previewWidth(mc) * s);
                    yield new Elem(16, "Pest Timer", s,
                            (int)(PestTimer.resolvedX(mc) - previewW / 2f), (int) PestTimer.resolvedY(mc),
                            previewW, (int)(mc.font.lineHeight * s));
                }
                case 17 -> {
                    float s = GuiUtil.clampScale(DataStore.mouseLockHud.scale);
                    yield new Elem(17, "Mouse Lock", s,
                            (int) DataStore.mouseLockHud.x, (int) DataStore.mouseLockHud.y,
                            (int)(MouseLock.previewWidth(mc) * s), (int)(mc.font.lineHeight * s));
                }
                case 18 -> {
                    float s = GuiUtil.clampScale(DataStore.positionalAlertsHud.scale);
                    int previewW = (int)(PositionalAlerts.previewWidth(mc) * s);
                    yield new Elem(18, "Positional Alerts", s,
                            (int)(PositionalAlerts.resolvedX(mc) - previewW / 2f), (int) PositionalAlerts.resolvedY(mc),
                            previewW, (int)(mc.font.lineHeight * s * PositionalAlerts.previewLines()));
                }
                case 19 -> {
                    float s = GuiUtil.clampScale(DataStore.screenImageHud.scale);
                    yield new Elem(19, "Screen Image", s,
                            (int) DataStore.screenImageHud.x, (int) DataStore.screenImageHud.y,
                            ScreenOverlay.imageWidth(s), ScreenOverlay.imageHeight(s));
                }
                case 20 -> {
                    float s = GuiUtil.clampScale(DataStore.screenTextHud.scale);
                    yield new Elem(20, "Screen Text", s,
                            (int) DataStore.screenTextHud.x, (int) DataStore.screenTextHud.y,
                            (int)(ScreenOverlay.textWidth(mc) * s), (int)(mc.font.lineHeight * s));
                }
                case 21 -> {
                    float s = GuiUtil.clampScale(DataStore.bestiaryHud.scale);
                    yield new Elem(21, "Bestiary HUD", s,
                            (int) DataStore.bestiaryHud.x, (int) DataStore.bestiaryHud.y,
                            (int)(BestiaryHud.previewWidth(mc) * s), (int)(BestiaryHud.previewHeight() * s));
                }
                case 22 -> {
                    float s = GuiUtil.clampScale(DataStore.bloodRushHud.scale);
                    yield new Elem(22, "Blood Rush Splits", s,
                            (int) DataStore.bloodRushHud.x, (int) DataStore.bloodRushHud.y,
                            (int)(BloodRushSplits.previewWidth(mc) * s), (int)(BloodRushSplits.previewHeight() * s));
                }
                case 23 -> {
                    float s = GuiUtil.clampScale(DataStore.dailyHud.scale);
                    yield new Elem(23, "Daily Tasks", s,
                            (int) DataStore.dailyHud.x, (int) DataStore.dailyHud.y,
                            (int)(DailyReminders.previewWidth(mc) * s), (int)(DailyReminders.previewHeight() * s));
                }
                case 24 -> {
                    float s = GuiUtil.clampScale(DataStore.searchBarHud.scale);
                    yield new Elem(24, "Inventory Search", s,
                            InventorySearch.resolvedX(mc),
                            InventorySearch.resolvedY(mc),
                            InventorySearch.previewWidth(), InventorySearch.previewHeight());
                }
                case 25 -> {
                    int[] b = Notch.editBox(mc);
                    yield new Elem(25, "Notch", DataStore.settings.notchScale, b[0], b[1], b[2], b[3]);
                }
                case 26 -> {
                    float s = GuiUtil.clampScale(DataStore.venomousStacksHud.scale);
                    yield new Elem(26, "Venomous Stacks", s,
                            (int) DataStore.venomousStacksHud.x, (int) DataStore.venomousStacksHud.y,
                            (int)(VenomousStacks.previewWidth(mc) * s), (int)(mc.font.lineHeight * s));
                }
                default -> {
                    var st = ActionbarParser.STATS.get(id - COUNT);
                    DataStore.HudPos p = pos(id);
                    float s = GuiUtil.clampScale(p.scale);
                    int w = (int)(ActionbarParser.previewWidth(mc, st) * s);
                    yield new Elem(id, st.label, s, (int)(p.x - w / 2f), (int) p.y, w, (int)(mc.font.lineHeight * s));
                }
            };
        }

        void draw(GuiGraphicsExtractor g, Minecraft mc) {
            switch (id) {
                case 0 -> PuzzleOverlay.renderForEdit(g, mc);
                case 1 -> ClockOverlay.renderForEdit(g, mc);
                case 2 -> TerminalTracker.renderForEdit(g, mc);
                case 3 -> ExplosiveShot.renderForEdit(g, mc);
                case 4 -> TerminalSplits.renderForEdit(g, mc);
                case 5 -> SimonSaysProgressDisplay.renderForEdit(g, mc);
                case 6 -> PetSwapTitle.renderForEdit(g, mc);
                case 7 -> TacticalInsertionTimer.renderForEdit(g, mc);
                case 8 -> MapHud.renderForEdit(g, mc);
                case 9 -> ScoreMessages.renderForEdit(g, mc);
                case 10 -> SecretsDisplay.renderForEdit(g, mc);
                case 11 -> MapInfoHud.renderForEdit(g, mc);
                case 12 -> DungeonSplits.renderForEdit(g, mc);
                case 13 -> StormDeathTime.renderForEdit(g, mc);
                case 14 -> Timer.renderForEdit(g, mc);
                case 15 -> Timer.renderPopupForEdit(g, mc);
                case 16 -> PestTimer.renderForEdit(g, mc);
                case 17 -> MouseLock.renderForEdit(g, mc);
                case 18 -> PositionalAlerts.renderForEdit(g, mc);
                case 19 -> ScreenOverlay.renderImageForEdit(g, mc);
                case 20 -> ScreenOverlay.renderTextForEdit(g, mc);
                case 21 -> BestiaryHud.renderForEdit(g, mc);
                case 22 -> BloodRushSplits.renderForEdit(g, mc);
                case 23 -> DailyReminders.renderForEdit(g, mc);
                case 24 -> InventorySearch.renderForEdit(g, mc);
                case 25 -> Notch.renderForEdit(g, mc);
                case 26 -> VenomousStacks.renderForEdit(g, mc);
                default -> ActionbarParser.renderForEdit(g, mc, ActionbarParser.STATS.get(id - COUNT));
            }
        }

        boolean tied() {
            return id == 11 && DataStore.settings.mapInfoMapTied || id == 0 && DataStore.settings.puzzleMapTied;
        }

        float offX() {
            return switch (id) {
                case 2, 3, 5, 6, 9, 10, 15, 16, 18 -> -w / 2f;
                case 1, 7, 11, 13, 14, 17, 20, 26 -> -(lineWidth() / 2) * scale;
                case NOTCH -> (Minecraft.getInstance().getWindow().getGuiScaledWidth() - w) / 2f;
                default -> id < COUNT ? 0 : -w / 2f;
            };
        }

        int lineWidth() {
            Minecraft mc = Minecraft.getInstance();
            return switch (id) {
                case 1 -> ClockOverlay.baseWidth(mc);
                case 7 -> TacticalInsertionTimer.previewWidth(mc);
                case 11 -> MapInfoHud.baseWidth(mc);
                case 13 -> StormDeathTime.previewWidth(mc);
                case 14 -> Timer.previewWidth(mc);
                case 17 -> MouseLock.previewWidth(mc);
                case 26 -> VenomousStacks.previewWidth(mc);
                default -> ScreenOverlay.textWidth(mc);
            };
        }

        float left() { return tied() || id == 24 ? x : storeX() + offX(); }
        float top()  { return tied() || id == 24 ? y : storeY(); }

        float storeX() {
            Minecraft mc = Minecraft.getInstance();
            return switch (id) {
                case 3 -> ExplosiveShot.resolvedX(mc);
                case 6 -> PetSwapTitle.resolvedX(mc);
                case 9 -> ScoreMessages.resolvedX(mc);
                case 15 -> Timer.resolvedPopupX(mc);
                case 16 -> PestTimer.resolvedX(mc);
                case 18 -> PositionalAlerts.resolvedX(mc);
                case 1, 7, 11, 13, 14, 17, 20, 26 -> pos(id).lineX(lineWidth());
                case 24 -> DataStore.searchBarHud.x >= 0 ? DataStore.searchBarHud.x : InventorySearch.resolvedX(mc);
                case 25 -> DataStore.settings.notchOffsetX;
                default -> pos(id).x;
            };
        }
        float storeY() {
            Minecraft mc = Minecraft.getInstance();
            return switch (id) {
                case 3 -> ExplosiveShot.resolvedY(mc);
                case 6 -> PetSwapTitle.resolvedY(mc);
                case 9 -> ScoreMessages.resolvedY(mc);
                case 15 -> Timer.resolvedPopupY(mc);
                case 16 -> PestTimer.resolvedY(mc);
                case 18 -> PositionalAlerts.resolvedY(mc);
                case 24 -> DataStore.searchBarHud.y >= 0 ? DataStore.searchBarHud.y : InventorySearch.resolvedY(mc);
                case 25 -> DataStore.settings.notchOffsetY;
                default -> pos(id).y;
            };
        }

        void setPos(float nx, float ny) {
            if (tied()) return;
            if (id == 25) { DataStore.settings.notchOffsetX = nx; DataStore.settings.notchOffsetY = ny < 0.5f ? 0 : ny; return; }
            pos(id).x = nx;
            pos(id).y = ny;
        }

        void setScale(float s) {
            if (id == 25) { DataStore.settings.notchScale = s; return; }
            pos(id).scale = s;
        }

        boolean hit(double mx, double my, int pad) {
            float l = left(), t = top();
            return mx >= l - pad && mx < l + w + pad && my >= t - pad && my < t + h + pad;
        }
    }
}
