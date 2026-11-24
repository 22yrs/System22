package com.system22.gui;

import com.system22.System22;
import com.system22.auth.Whitelist;
import com.system22.data.DataStore;
import com.system22.data.Settings;
import com.system22.feature.dev.CustomEsp;
import com.system22.feature.dev.LegitToggle;
import com.system22.feature.dungeon.tracker.TrackerSplits;
import com.system22.feature.general.PingTracker;
import com.system22.feature.general.TpsTracker;
import com.system22.feature.general.tablist.CompactTabList;
import com.system22.feature.misc.ChatFilters;
import com.system22.feature.misc.CosmeticNameRegistry;
import com.system22.feature.misc.FeedbackSender;
import com.system22.feature.misc.FluidColors;
import com.system22.feature.misc.InstallReporter;
import com.system22.feature.misc.Updater;
import com.system22.gui.settings.Catalog;
import com.system22.gui.settings.Model;
import com.system22.gui.settings.Model.Button;
import com.system22.gui.settings.Model.Category;
import com.system22.gui.settings.Model.Choice;
import com.system22.gui.settings.Model.Custom;
import com.system22.gui.settings.Model.Dual;
import com.system22.gui.settings.Model.Feature;
import com.system22.gui.settings.Model.Group;
import com.system22.gui.settings.Model.Info;
import com.system22.gui.settings.Model.Key;
import com.system22.gui.settings.Model.Num;
import com.system22.gui.settings.Model.Opt;
import com.system22.gui.settings.Model.Section;
import com.system22.gui.settings.Model.Text;
import com.system22.gui.settings.Model.Toggle;
import com.system22.feature.dungeon.M7BlockOverlay;
import com.system22.feature.dungeon.map.MapImageLoader;
import com.system22.gui.ui.BlockTiles;
import com.system22.gui.ui.Icons;
import com.system22.gui.ui.Slider;
import com.system22.gui.ui.TextInput;
import com.system22.gui.ui.SunTimes;
import com.system22.gui.ui.Theme;
import com.system22.gui.ui.UiText;
import com.system22.gui.ui.UiText.Font;
import com.system22.util.CosmeticStyle;
import com.system22.util.CosmeticTextReplacer;
import com.system22.util.ErrorReport;
import com.system22.util.DevMode;
import com.system22.util.NameFilter;
import com.system22.util.OpenAnim;
import com.system22.util.SmoothShapes;
import com.system22.util.SoundUtil;
import com.mojang.blaze3d.Blaze3D;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.cursor.CursorType;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.level.block.Block;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.time.LocalTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;

public class SettingsScreen extends Screen implements Catalog.Nav {

    private static final float STD_W = 660, STD_H = 410, MIN_W = 460, MIN_H = 340;
    private static final float SIDE = 166, HEAD = 34, ROW = 24, PAD = 14;
    private static final float EDGE = 4, CORNER = 8, PCT_W = 38;
    private static final String K_SEARCH = "search";

    private static final int[][] TILE = {
            {0xFF5EE07A, 0xFF23A845}, {0xFF63D3FF, 0xFF1A8BE0}, {0xFFFFBF4D, 0xFFF27A00},
            {0xFFCF8BFF, 0xFF8A3FE0}, {0xFFFF8FC8, 0xFFE0408F}, {0xFF6BEBD6, 0xFF0FA396},
            {0xFF9AA6FF, 0xFF4A5CE6}};
    private static final int[] TILE_LOOK = {0xFF5A5A60, 0xFF1E1E22};
    private static final int[] TILE_HUD  = {0xFFFF7A95, 0xFFE0305A};
    private static final int[] TILE_IDEA = {0xFFFFE14D, 0xFFFFA300};
    private static final int[] TILE_UPDATE = {0xFFFF7B72, 0xFFE23B30};
    private static final int[] TILE_OK = {0xFF5EE07A, 0xFF22A447};

    private float unit = 2;
    private float k = 1f, vw = 960, vh = 540;
    private float wx, wy, ww = STD_W, wh = STD_H;
    private boolean full, positioned;
    private float[] saved;
    private OpenAnim openAnim = new OpenAnim();
    private Theme T;
    private List<Category> cats = List.of();
    private boolean dev;

    private record Page(String kind, int cat, Feature feat) {}

    private Page page;
    private final Deque<Page> back = new ArrayDeque<>(), fwd = new ArrayDeque<>();
    private long pageAt = System.currentTimeMillis();
    private int pageDir = 0;

    private float scroll, scrollTarget, contentH, bodyTop, bodyBottom, bodyLeft, bodyRight;

    private final TextInput search = new TextInput("", 64, false);
    private final Map<Object, TextInput> inputs = new IdentityHashMap<>();
    private Object focusKey;
    private final Map<Object, float[]> boxes = new IdentityHashMap<>();

    private record Hit(float x, float y, float w, float h, Runnable click, Runnable right, CursorType cursor, Object key) {
        boolean has(float px, float py) { return px >= x && px < x + w && py >= y && py < y + h; }
    }

    private final List<Hit> hits = new ArrayList<>();
    private final List<Hit> frame = new ArrayList<>();
    private float mx = -1, my = -1;

    private final Map<Object, float[]> anim = new IdentityHashMap<>();
    private long lastNs;
    private float dt = 0.016f;

    private Choice menuOpt;
    private float[] menuAnchor;
    private int menuHover = -1;
    private float menuScroll;

    private Model.Color colorOpt;
    private float[] colorAnchor;
    private int colorStart;
    private float cH, cS, cV, cA;
    private int colorDrag;
    private final TextInput colorHex = new TextInput("", 9, false);

    private boolean helpOpen;
    private float[] helpAnchor;

    private Object tipKey;
    private long tipSince;
    private String tipText;
    private float tipX, tipY;

    private String toast;
    private long toastAt;

    private Key listening;
    private boolean resetArmed;
    private String pbArmed;

    private int sugType = -1, sugState;
    private boolean sugMoreOpen;
    private String sugError;
    private final TextInput sugBody = new TextInput("", 600, true);
    private final TextInput sugMore = new TextInput("", 1400, true);

    private List<TextInput> filters;
    private boolean filtersDirty;

    private boolean dirty;
    private long dirtyAt;

    private int barDrag;
    private float barGrab;
    private float[] pageBar, sideBar;
    private Object selKey, lastFieldKey;
    private boolean selArea;
    private long lastFieldAt;
    private int fieldClicks;

    private int dragMode;
    private int dragEdges;
    private float dragX, dragY;
    private float[] dragStart;
    private float[] snapTarget;
    private long lastClickAt;

    private boolean ampm = DataStore.settings.timeFormatAmPm;
    private long statsAt;
    private String sTime = "", sTps = "", sFps = "", sPing = "", sServer = "";
    private int cTps, cFps, cPing;
    private long pingAt;

    private List<String> soundIds;

    public SettingsScreen() {
        super(Component.literal("System22"));
        Theme.refreshAuto();
    }

    @Override
    public Screen self() { return this; }

    @Override
    public void openPage(String id) { go(new Page(id, currentCat(), null)); }

    @Override
    protected void init() {
        super.init();
        computeScale();
        if (cats.isEmpty() || dev != DevMode.isActive()) {
            dev = DevMode.isActive();
            cats = Catalog.build(this);
        }
        if (page == null) {
            int c = Math.max(0, Math.min(cats.size() - 1, DataStore.settings.activeTab));
            page = new Page("cat", c, null);
        }
        if (!positioned) {
            positioned = true;
            full = DataStore.settings.guiFullscreen;
            int sw = DataStore.settings.guiW, sh = DataStore.settings.guiH;
            if (sw > 0 && sh > 0) {
                ww = sw; wh = sh; wx = DataStore.settings.guiX; wy = DataStore.settings.guiY;
                if (wx < 0 || wy < 0) center();
            } else {
                ww = STD_W; wh = STD_H; center();
            }
            openAnim = new OpenAnim();
        }
        clampWindow();
    }

    private void computeScale() {
        var win = Minecraft.getInstance().getWindow();
        int ph = win.getHeight(), pw = win.getWidth();
        float u = Math.max(1f, Math.min(4f, (float) Math.ceil(ph / 600f)));
        while (u > 1f && (pw / u < MIN_W + 20 || ph / u < MIN_H + 20)) u -= 1f;
        unit = u;
        UiText.setUnit(unit);
        double gs = win.getGuiScale();
        k = (float) (unit / gs);
        vw = width / k;
        vh = height / k;
    }

    private void center() {
        ww = Math.min(STD_W, vw - 16);
        wh = Math.min(STD_H, vh - 16);
        wx = Math.round((vw - ww) / 2f);
        wy = Math.round((vh - wh) / 2f);
    }

    private void clampWindow() {
        if (full) { wx = 0; wy = 0; ww = vw; wh = vh; return; }
        ww = Math.max(Math.min(MIN_W, vw), Math.min(ww, vw));
        wh = Math.max(Math.min(MIN_H, vh), Math.min(wh, vh));
        wx = Math.max(0, Math.min(vw - ww, wx));
        wy = Math.max(0, Math.min(vh - wh, wy));
    }

    private void persistBounds() {
        if (!full) {
            DataStore.settings.guiW = Math.round(ww);
            DataStore.settings.guiH = Math.round(wh);
            DataStore.settings.guiX = Math.round(wx);
            DataStore.settings.guiY = Math.round(wy);
        }
        DataStore.settings.guiFullscreen = full;
        markDirty();
    }

    private void standard() {
        full = false;
        saved = null;
        center();
        persistBounds();
        showToast("Standard Size");
    }

    private void toggleFull() {
        if (full) {
            full = false;
            if (saved != null) { wx = saved[0]; wy = saved[1]; ww = saved[2]; wh = saved[3]; } else center();
            saved = null;
        } else {
            saved = new float[]{wx, wy, ww, wh};
            full = true;
        }
        clampWindow();
        persistBounds();
    }

    private void markDirty() { dirty = true; dirtyAt = System.currentTimeMillis(); }

    private void flush() {
        if (dirty) { DataStore.saveSettings(); dirty = false; }
        if (filtersDirty && filters != null) {
            List<String> out = new ArrayList<>();
            for (TextInput t : filters) if (!t.value.isEmpty()) out.add(t.value);
            ChatFilters.set(out);
            filtersDirty = false;
        }
    }

    @Override
    public void removed() {
        commitFocus();
        syncTextInput();
        flush();
        CosmeticNameRegistry.invalidate();
        InstallReporter.nameChanged();
        super.removed();
    }

    @Override
    public void onClose() {
        commitFocus();
        flush();
        Minecraft.getInstance().gui.setScreen(null);
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public boolean shouldCloseOnEsc() { return false; }

    private int currentCat() { return page == null ? 0 : Math.max(0, Math.min(cats.size() - 1, page.cat())); }

    private void go(Page p) {
        if (p.equals(page) && search.value.isEmpty()) return;
        commitFocus();
        closePops();
        search.set("");
        if (page != null) back.push(page);
        fwd.clear();
        setPage(p, 1);
    }

    private void setPage(Page p, int dir) {
        page = p;
        pageDir = dir;
        pageAt = System.currentTimeMillis();
        scroll = scrollTarget = 0;
        scrolledAt = pageAt;
        resetArmed = false;
        pbArmed = null;
        Catalog.splitsResetArmed = false;
        listening = null;
        if (p.kind().equals("cat")) {
            DataStore.settings.activeTab = p.cat();
            markDirty();
        }
    }

    private void goBack() {
        if (back.isEmpty()) return;
        commitFocus();
        closePops();
        fwd.push(page);
        setPage(back.pop(), -1);
    }

    private void goForward() {
        if (fwd.isEmpty()) return;
        commitFocus();
        closePops();
        back.push(page);
        setPage(fwd.pop(), 1);
    }

    private void closePops() {
        if (colorOpt != null) colorDone();
        menuOpt = null;
        helpOpen = false;
    }

    private void showToast(String t) { toast = t; toastAt = System.currentTimeMillis(); }

    private float a(String key, float target, float speed) {
        float[] v = anim.computeIfAbsent(key.intern(), x -> new float[]{target});
        v[0] += (target - v[0]) * (1f - (float) Math.exp(-speed * dt));
        if (Math.abs(target - v[0]) < 0.002f) v[0] = target;
        return v[0];
    }

    private float a(Object key, float target, float speed) {
        float[] v = anim.computeIfAbsent(key, x -> new float[]{target});
        v[0] += (target - v[0]) * (1f - (float) Math.exp(-speed * dt));
        if (Math.abs(target - v[0]) < 0.002f) v[0] = target;
        return v[0];
    }

    private boolean over(float x, float y, float w, float h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private boolean overBody(float x, float y, float w, float h) {
        return over(x, y, w, h) && my >= bodyTop && my < bodyBottom;
    }

    private void hit(float x, float y, float w, float h, Runnable click) { frame.add(new Hit(x, y, w, h, click, null, CursorTypes.POINTING_HAND, null)); }

    private void hit(float x, float y, float w, float h, Runnable click, Runnable right, CursorType cur, Object key) {
        frame.add(new Hit(x, y, w, h, click, right, cur, key));
    }

    private void bodyHit(float x, float y, float w, float h, Runnable click, Runnable right, CursorType cur, Object key) {
        float y0 = Math.max(y, bodyTop), y1 = Math.min(y + h, bodyBottom);
        if (y1 > y0) frame.add(new Hit(x, y0, w, y1 - y0, click, right, cur, key));
    }

    private void rect(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1, float r, int c) {
        if ((c >>> 24) != 0) SmoothShapes.rect(g, x0, y0, x1, y1, r, c);
    }

    private void topRect(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1, float rl, float rr, int c) {
        SmoothShapes.rect(g, x0, y0, x1, y1, rl, rr, 0, 0, c, c, false, 0f);
    }

    private void text(GuiGraphicsExtractor g, String s, float x, float cy, int c, Font f) { UiText.drawMid(g, s, x, cy, c, f); }

    private void textR(GuiGraphicsExtractor g, String s, float rx, float cy, int c, Font f) { UiText.drawMidRight(g, s, rx, cy, c, f); }

    private void textC(GuiGraphicsExtractor g, String s, float cx, float cy, int c, Font f) { UiText.drawMidCentered(g, s, cx, cy, c, f); }

    private int acc() { return T.accent(accentCat()); }

    private int accentCat() {
        if (page == null) return 0;
        if (cats.isEmpty()) return 0;
        return cats.get(currentCat()).accent();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        Theme t = T != null ? T : Theme.current();
        if (t.blurs()) g.blurBeforeThisStratum();
        g.fill(0, 0, width, height, t.light ? 0x1A000000 : 0x55000000);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int gmx, int gmy, float delta) {
        long now = System.nanoTime();
        dt = lastNs == 0 ? 0.016f : Math.max(0.001f, Math.min(0.05f, (now - lastNs) / 1e9f));
        lastNs = now;
        syncTextInput();
        if (dev != DevMode.isActive()) { dev = DevMode.isActive(); cats = Catalog.build(this); if (currentCat() >= cats.size()) page = new Page("cat", 0, null); }
        T = Theme.current();
        computeScale();
        clampWindow();
        mx = gmx / k;
        my = gmy / k;
        if (dirty && System.currentTimeMillis() - dirtyAt > 700) flush();

        super.extractRenderState(g, gmx, gmy, delta);
        boolean wasSuppressed = CosmeticTextReplacer.isSuppressed();
        CosmeticTextReplacer.setSuppressed(true);

        frame.clear();
        sliderSeen = false;
        slideSeen = false;
        blkListRect = null;
        var pose = g.pose();
        pose.pushMatrix();
        pose.scale(k, k);
        openAnim.push(g, wx + ww / 2f, wy + wh / 2f);

        if (snapTarget != null) {
            float[] st = snapTarget;
            float sr = st[2] >= vw - 1 ? 0 : 13;
            rect(g, st[0], st[1], st[0] + st[2], st[1] + st[3], sr, Theme.alpha(acc(), 0.12f));
            SmoothShapes.stroke(g, st[0], st[1], st[0] + st[2], st[1] + st[3], sr, 1.5f, Theme.alpha(acc(), 0.6f));
        }
        drawWindow(g);
        drawSidebar(g);
        drawToolbar(g);
        drawBody(g);
        drawPops(g);
        drawTooltip(g);
        drawToast(g);

        openAnim.pop(g);
        pose.popMatrix();
        CosmeticTextReplacer.setSuppressed(wasSuppressed);

        if (sliderFocus != null && !sliderSeen) sliderFocus = null;
        if (slideOpt != null && !slideSeen) slideOpt = null;
        hits.clear();
        hits.addAll(frame);
        CursorType cur = null;
        if (dragMode == 1) cur = CursorTypes.RESIZE_ALL;
        else if (dragMode == 2) cur = edgeCursor(dragEdges);
        else {
            int e = full ? 0 : edgesAt(mx, my);
            if (e != 0 && colorOpt == null && menuOpt == null) cur = edgeCursor(e);
            else for (int i = hits.size() - 1; i >= 0; i--) if (hits.get(i).has(mx, my)) { cur = hits.get(i).cursor(); break; }
        }
        if (cur != null) g.requestCursor(cur);
    }

    private CursorType edgeCursor(int e) {
        boolean h = (e & 3) != 0, v = (e & 12) != 0;
        if (h && v) return CursorTypes.RESIZE_ALL;
        return h ? CursorTypes.RESIZE_EW : CursorTypes.RESIZE_NS;
    }

    private void drawWindow(GuiGraphicsExtractor g) {
        float r = full ? 0 : 13;
        float x0 = wx, y0 = wy, x1 = wx + ww, y1 = wy + wh;
        if (!full) {
            SmoothShapes.halo(g, x0, y0 + 8, x1, y1, r, 34, Theme.alpha(T.shadow, 0.55f));
            SmoothShapes.halo(g, x0, y0 + 1, x1, y1, r, 6, Theme.alpha(T.shadow, 0.35f));
        }
        rect(g, x0, y0, x1, y1, r, T.main);
        if (T.sheen != 0) {
            SmoothShapes.gradient(g, x0, y0, x1, y0 + wh * 0.42f, r, T.sheen, T.sheen & 0x00FFFFFF, false);
            SmoothShapes.gradient(g, x0, y0, x0 + ww * 0.4f, y1, r, Theme.alpha(T.sheen, 0.45f), T.sheen & 0x00FFFFFF, true);
        }
        if (!full) SmoothShapes.stroke(g, x0, y0, x1, y1, r, 1f, T.borderTop, T.border, 0.5f);
    }

    private int edgesAt(float px, float py) {
        if (px < wx - EDGE || px > wx + ww + EDGE || py < wy - EDGE || py > wy + wh + EDGE) return 0;
        int e = 0;
        if (px <= wx + CORNER) e |= 1;
        if (px >= wx + ww - CORNER) e |= 2;
        if (py <= wy + CORNER) e |= 4;
        if (py >= wy + wh - CORNER) e |= 8;
        if (e == 1 && px > wx + EDGE) e = 0;
        if (e == 2 && px < wx + ww - EDGE) e = 0;
        if (e == 4 && py > wy + EDGE) e = 0;
        if (e == 8 && py < wy + wh - EDGE) e = 0;
        return e;
    }

    private void drawSidebar(GuiGraphicsExtractor g) {
        float px = wx + 6, py = wy + 6, pw = SIDE - 6, ph = wh - 12;
        rect(g, px, py, px + pw, py + ph, 10, T.side);
        SmoothShapes.stroke(g, px, py, px + pw, py + ph, 10, 1f, T.sideBorder);

        float ly = py + 13;
        String[] tips = {"Close", "Standard Size", "Fullscreen"};
        int[] cols = {0xFFFF5F56, 0xFFFFBD2E, 0xFF27C93F};
        boolean groupHover = over(px + 6, ly - 7, 48, 14);
        for (int i = 0; i < 3; i++) {
            float cx = px + 14 + i * 14;
            SmoothShapes.disc(g, cx, ly, 4.2f, cols[i]);
            SmoothShapes.ring(g, cx, ly, 3.9f, 4.4f, 0x33000000);
            if (groupHover) {
                int gc = 0xA0000000 | (i == 0 ? 0x4A0002 : i == 1 ? 0x5A3A00 : 0x003A06);
                if (i == 0) Icons.cross(g, cx, ly, 6.4f, gc, 1.8f);
                else if (i == 1) Icons.minus(g, cx, ly, 6.4f, gc, 1.8f);
                else Icons.expand(g, cx, ly, 6.2f, gc);
            }
            final int idx = i;
            hit(cx - 5, ly - 5, 10, 10, () -> {
                if (idx == 0) onClose(); else if (idx == 1) standard(); else toggleFull();
            }, null, CursorTypes.POINTING_HAND, tips[i]);
            if (over(cx - 5, ly - 5, 10, 10)) tip(tips[i], tips[i], cx - 6, ly + 9);
        }

        float sx = px + 8, sy = py + 26, sw = pw - 16, sh = 20;
        drawField(g, K_SEARCH, search, sx, sy, sw - (search.value.isEmpty() ? 0 : 18), sh, "Search", true, false);
        if (!search.value.isEmpty()) {
            float cx = sx + sw - 9, cy = sy + sh / 2f;
            boolean hov = over(cx - 8, cy - 8, 16, 16);
            SmoothShapes.disc(g, cx, cy, 6.5f, hov ? T.text2 : T.faint);
            Icons.cross(g, cx, cy, 7, T.light ? 0xFFFFFFFF : 0xFF1A1A1E, 1.6f);
            hit(cx - 8, cy - 8, 16, 16, () -> { search.set(""); focusKey = null; }, null, CursorTypes.POINTING_HAND, "clearsearch");
        }

        float y = py + 52;
        float ts = new float[]{15, 18, 22}[Math.max(0, Math.min(2, DataStore.settings.uiIconSize))];
        float ih = Math.max(22, ts + 5);
        boolean notice = Updater.showNotice();
        float itemsEnd = y + 31 + (notice ? 31 : 0) + 8 + cats.size() * (ih + 1) + 8 + 2 * (ih + 1) + 8 + ih;
        boolean card = itemsEnd <= py + ph - 58;
        float bottomLimit = py + ph - (card ? 58 : 6);
        float listEnd = itemsEnd + (card ? 0 : 6 + 46) + 4;
        float maxSide = Math.max(0, listEnd - bottomLimit);
        sideScrollTarget = Math.max(0, Math.min(maxSide, sideScrollTarget));
        sideScroll += (sideScrollTarget - sideScroll) * (1f - (float) Math.exp(-22f * dt));
        if (Math.abs(sideScrollTarget - sideScroll) < 0.1f) sideScroll = sideScrollTarget;
        sideScroll = Math.min(sideScroll, maxSide);
        clipTop = y;
        clipBottom = bottomLimit;
        float listTop = y;
        y -= sideScroll;
        g.enableScissor(Math.round(px), Math.round(listTop), Math.round(px + pw), Math.round(bottomLimit));

        boolean aboutAct = page != null && page.kind().equals("about");
        y = sideItem(g, "about", px + 6, y, pw - 12, 30, aboutAct, () -> go(new Page("about", currentCat(), null)), (x, cy, act) -> {
            float r = 12;
            conic(g, x + r, cy, r);
            textC(g, "22", x + r, cy + 0.5f, 0xFF0B0B0B, Font.SB10);
            text(g, "System22", x + 2 * r + 7, cy - 5.5f, act ? T.onAccent : T.text, Font.SB10);
            text(g, UiText.ellipsize("Version " + System22.MOD_VERSION, pw - 12 - 2 * r - 15, Font.R9), x + 2 * r + 7, cy + 6f, act ? Theme.alpha(T.onAccent, 0.72f) : T.muted, Font.R9);
        });
        if (notice) {
            boolean updAct = page != null && page.kind().equals("update");
            y = sideItem(g, "update", px + 6, y, pw - 12, 30, updAct, () -> go(new Page("update", currentCat(), null)), (x, cy, act) -> {
                text(g, "Update Available", x + 2, cy - 5.5f, act ? T.onAccent : T.text, Font.R10);
                text(g, UiText.ellipsize(Updater.version() + " is ready", pw - 48, Font.R9), x + 2, cy + 6f, act ? Theme.alpha(T.onAccent, 0.72f) : T.muted, Font.R9);
                float bx = px + pw - 18;
                SmoothShapes.disc(g, bx, cy, 6.5f, T.red);
                textC(g, "1", bx, cy + 0.5f, 0xFFFFFFFF, Font.R9);
            });
        }
        y += 8;

        for (int i = 0; i < cats.size(); i++) {
            Category c = cats.get(i);
            final int ci = i;
            boolean act = page != null && page.kind().equals("cat") && page.cat() == i && search.value.isEmpty();
            boolean actFeat = page != null && page.kind().equals("feat") && page.cat() == i && search.value.isEmpty();
            if ((act || actFeat) && revealAt != pageAt) {
                revealAt = pageAt;
                if (y < listTop) sideScrollTarget -= listTop - y + 4;
                else if (y + ih > bottomLimit) sideScrollTarget += y + ih - bottomLimit + 4;
            }
            y = sideItem(g, "cat" + i, px + 6, y, pw - 12, ih, act || actFeat, () -> {
                search.set("");
                if (!(page.kind().equals("cat") && page.cat() == ci)) go(new Page("cat", ci, null));
            }, (x, cy, a) -> {
                int[] tc = TILE[Math.min(TILE.length - 1, c.accent())];
                Icons.tile(g, x + ts / 2f, cy, ts, tc, c.icon());
                text(g, c.name(), x + ts + 7, cy, a ? T.onAccent : T.text, Font.R10);
            });
        }
        y += 8;
        boolean lookAct = page != null && page.kind().equals("look");
        y = sideItem(g, "look", px + 6, y, pw - 12, ih, lookAct, () -> go(new Page("look", currentCat(), null)), (x, cy, a) -> {
            Icons.tile(g, x + ts / 2f, cy, ts, TILE_LOOK, "look");
            text(g, "Appearance", x + ts + 7, cy, a ? T.onAccent : T.text, Font.R10);
        });
        y = sideItem(g, "hud", px + 6, y, pw - 12, ih, false, () -> Minecraft.getInstance().gui.setScreen(new HudEditScreen(this)), (x, cy, a) -> {
            Icons.tile(g, x + ts / 2f, cy, ts, TILE_HUD, "hud");
            text(g, "HUD Editor", x + ts + 7, cy, T.text, Font.R10);
        });
        y += 8;
        boolean sugAct = page != null && page.kind().equals("suggest");
        y = sideItem(g, "suggest", px + 6, y, pw - 12, ih, sugAct, () -> go(new Page("suggest", currentCat(), null)), (x, cy, a) -> {
            Icons.tile(g, x + ts / 2f, cy, ts, TILE_IDEA, "idea");
            text(g, "Suggestion", x + ts + 7, cy, a ? T.onAccent : T.text, Font.R10);
        });
        if (!card) drawServerCard(g, px + 6, y + 5, pw - 12, 46, 8);
        g.disableScissor();

        if (maxSide > 0) {
            long nowMs = System.currentTimeMillis();
            if (Math.abs(sideScrollTarget - sideScroll) > 0.5f) sideScrolledAt = nowMs;
            boolean show = barDrag == 2 || nowMs - sideScrolledAt < 900 || over(px, listTop, pw, bottomLimit - listTop);
            float vis = a("sidebar-scroll", show ? 1f : 0f, show ? 14f : 5f);
            float trackH = bottomLimit - listTop - 8;
            float th = Math.max(20, trackH * (bottomLimit - listTop) / (listEnd - listTop));
            float ty = listTop + 4 + (trackH - th) * (sideScroll / maxSide);
            rect(g, px + pw - 4.5f, ty, px + pw - 1.5f, ty + th, 1.5f, Theme.alpha(T.line, 1.4f * vis));
            if (sideScroll > 0.5f) rect(g, px + 1, listTop, px + pw - 1, listTop + 1, 0, T.sep);
            sideBar = new float[]{listTop + 4, trackH - th, maxSide, ty, th};
            hit(px + pw - 7, listTop, 8, bottomLimit - listTop, () -> ErrorReport.run("E1108", "Menu Scrollbar", () -> grabBar(2)), null, null, "bar:side");
        } else sideBar = null;
        clipTop = -1e9f;
        clipBottom = 1e9f;
        if (card) drawServerCard(g, px + 6, py + ph - 52, pw - 12, 46, 4);
    }

    private float sideScroll, sideScrollTarget, clipTop = -1e9f, clipBottom = 1e9f;
    private long sideScrolledAt, revealAt;

    private boolean overClip(float x, float y, float w, float h) {
        return over(x, y, w, h) && my >= clipTop && my < clipBottom;
    }

    private void clipHit(float x, float y, float w, float h, Runnable click, Object key) {
        float y0 = Math.max(y, clipTop), y1 = Math.min(y + h, clipBottom);
        if (y1 > y0) frame.add(new Hit(x, y0, w, y1 - y0, click, null, CursorTypes.POINTING_HAND, key));
    }

    private interface ItemBody { void draw(float x, float cy, boolean act); }

    private float sideItem(GuiGraphicsExtractor g, String key, float x, float y, float w, float h, boolean act, Runnable click, ItemBody body) {
        boolean hov = overClip(x, y, w, h) && colorOpt == null && menuOpt == null;
        float hv = a("side:" + key, hov ? 1f : 0f, 18f);
        if (act) {
            int ac = acc();
            SmoothShapes.gradient(g, x, y, x + w, y + h, 7, Theme.lighten(ac, 0.08f), ac, false);
        } else if (hv > 0.01f) {
            rect(g, x, y, x + w, y + h, 7, Theme.alpha(T.hover, hv * 1.4f));
        }
        body.draw(x + 6, y + h / 2f, act);
        clipHit(x, y, w, h, click, null);
        return y + h + 1;
    }

    private static final int[] CONIC = {0xFF4AF068, 0xFF8BE9FD, 0xFFBD93F9, 0xFFFFB86C, 0xFF4AF068};

    private void conic(GuiGraphicsExtractor g, float cx, float cy, float r) {
        SmoothShapes.conic(g, cx, cy, r, CONIC);
    }

    private int onCount(Category c) {
        int n = 0;
        for (Feature f : c.features()) if (f.master != null && f.master.get.apply(DataStore.settings)) n++;
        return n;
    }

    private int onCountAll() {
        int n = 0;
        for (Category c : cats) n += onCount(c);
        return n;
    }

    private int featureCount(Category c) {
        int n = 0;
        for (Feature f : c.features()) if (f.master != null) n++;
        return n;
    }

    private void drawServerCard(GuiGraphicsExtractor g, float x, float y, float w, float h, float rBottom) {
        refreshStats();
        SmoothShapes.rect(g, x, y, x + w, y + h, 8, 8, rBottom, rBottom, T.group, T.group, false, 0f);
        float cx = x + 9;
        SmoothShapes.disc(g, cx + 2, y + 10, 2.4f, T.accents[0]);
        SmoothShapes.disc(g, cx + 2, y + 10, 4.5f, Theme.alpha(T.accents[0], 0.25f));
        text(g, UiText.ellipsize(sServer, w - 24, Font.SB10), cx + 9, y + 10, T.text, Font.SB10);
        float lx = cx;
        boolean online = !"-".equals(sTps);
        if (online) {
            lx = stat(g, sTps, cTps, lx, y + 23);
            lx = stat(g, " TPS | ", T.muted, lx, y + 23);
        }
        lx = stat(g, sFps, cFps, lx, y + 23);
        lx = stat(g, " FPS", T.muted, lx, y + 23);
        if (online) {
            lx = stat(g, " | ", T.muted, lx, y + 23);
            stat(g, sPing, cPing, lx, y + 23);
        }
        float tw = UiText.width(sTime, Font.R9);
        text(g, sTime, cx, y + 36, T.muted, Font.R9);
        clipHit(cx - 2, y + 30, tw + 4, 12, () -> {
            ampm = !ampm;
            DataStore.settings.timeFormatAmPm = ampm;
            markDirty();
            statsAt = 0;
            showToast(ampm ? "12 hour time" : "24 hour time");
        }, "time");
        if (overClip(cx - 2, y + 30, tw + 4, 12)) tip("time", "Click to switch 12 and 24 hour time", cx, y + 44);
    }

    private float stat(GuiGraphicsExtractor g, String s, int c, float x, float cy) {
        text(g, s, x, cy, c, Font.R9);
        return x + UiText.width(s, Font.R9);
    }

    private String clock(int minutes) {
        int h = minutes / 60 % 24, m = minutes % 60;
        if (!ampm) return String.format(Locale.US, "%d:%02d", h, m);
        return (h % 12 == 0 ? 12 : h % 12) + ":" + String.format(Locale.US, "%02d", m) + (h >= 12 ? " PM" : " AM");
    }

    private void refreshStats() {
        long now = System.currentTimeMillis();
        if (now - statsAt < 250) return;
        statsAt = now;
        Minecraft mc = Minecraft.getInstance();
        boolean sp = mc.getCurrentServer() == null && mc.getSingleplayerServer() != null;
        sTime = clock(LocalTime.now().toSecondOfDay() / 60);
        int fps = mc.getFps();
        sFps = String.valueOf(fps);
        cFps = fps >= 90 ? T.accents[0] : fps >= 60 ? T.accents[2] : T.red;
        if (sp || mc.getCurrentServer() == null) {
            sTps = "-"; cTps = T.faint; sPing = "-"; cPing = T.faint;
            sServer = sp ? "Singleplayer" : "-";
        } else {
            double tps = TpsTracker.getCurrentTps();
            sTps = String.format(Locale.US, "%.1f", tps);
            cTps = tps >= 19 ? T.accents[0] : tps >= 16 ? T.accents[2] : T.red;
            if (now - pingAt > 2000) { pingAt = now; PingTracker.request(); }
            int p = PingTracker.getCurrentPing();
            if (p >= 0) {
                sPing = p + "ms";
                cPing = p <= 60 ? T.accents[0] : p <= 120 ? T.accents[2] : T.red;
            } else if (!sPing.endsWith("ms")) {
                sPing = "-"; cPing = T.faint;
            }
            sServer = mc.getCurrentServer().ip;
        }
    }

    private void drawToolbar(GuiGraphicsExtractor g) {
        float x0 = wx + SIDE, y0 = wy, cy = y0 + HEAD / 2f + 1;
        hit(x0, y0, ww - SIDE, HEAD, null, null, null, "titlebar");
        float px = x0 + 12;
        rect(g, px, cy - 10, px + 40, cy + 10, 10, T.field);
        boolean canBack = !back.isEmpty(), canFwd = !fwd.isEmpty();
        navBtn(g, px, cy, canBack, 0, this::goBack);
        navBtn(g, px + 20, cy, canFwd, 1, this::goForward);

        String title = pageTitle();
        float tx = px + 50;
        float right = wx + ww - 12;
        float maxTitle = right - 56 - tx;
        String t = UiText.ellipsize(title, maxTitle, Font.SB12);
        text(g, t, tx, cy, T.text, Font.SB12);

        float bx = right - 20;
        roundBtn(g, "theme", bx, cy, () -> {
            DataStore.settings.uiTheme = T.light ? Theme.MODE_DARK : Theme.MODE_LIGHT;
            markDirty();
        }, (cx, c) -> { if (T.light) Icons.moon(g, cx, cy, 11, c); else Icons.sun(g, cx, cy, 11, c); },
            T.light ? "Switch to dark mode" : "Switch to light mode");
        roundBtn(g, "help", bx - 24, cy, () -> { helpOpen = !helpOpen; helpAnchor = new float[]{bx - 34, cy + 12}; anim.put("pop:help", new float[]{0f}); }, (cx, c) -> Icons.question(g, cx, cy, 11, c), "Help");

        if (scroll > 2) rect(g, x0, y0 + HEAD - 1, wx + ww - (full ? 0 : 1), y0 + HEAD, 0, T.sep);
    }

    private interface Glyph { void draw(float cx, int color); }

    private void roundBtn(GuiGraphicsExtractor g, String key, float cx, float cy, Runnable click, Glyph glyph, String tipText) {
        boolean hov = over(cx - 10, cy - 10, 20, 20);
        float hv = a("rb:" + key, hov ? 1f : 0f, 18f);
        rect(g, cx - 10, cy - 10, cx + 10, cy + 10, 10, Theme.mix(T.field, T.line, hv));
        glyph.draw(cx, Theme.mix(T.text2, T.text, hv));
        hit(cx - 10, cy - 10, 20, 20, click);
        if (hov) tip("rb:" + key, tipText, cx - 30, cy + 14);
    }

    private void navBtn(GuiGraphicsExtractor g, float x, float cy, boolean enabled, int dir, Runnable click) {
        boolean hov = enabled && over(x, cy - 10, 20, 20);
        if (hov) rect(g, x, cy - 10, x + 20, cy + 10, 10, T.hover);
        int c = enabled ? (hov ? T.text : T.text2) : Theme.alpha(T.text2, 0.3f);
        Icons.chevron(g, x + 10, cy, 10, c, dir);
        if (enabled) hit(x, cy - 10, 20, 20, click);
    }

    private String pageTitle() {
        if (!search.value.isEmpty()) return "Search";
        return switch (page.kind()) {
            case "feat" -> page.feat().name;
            case "about" -> "System22";
            case "look" -> "Appearance";
            case "suggest" -> "Suggestion";
            case "update" -> "Update";
            case "changelog" -> "Changelog";
            case "roompbs" -> "Room Personal Bests";
            default -> cats.get(currentCat()).name();
        };
    }

    private float fa = 1f;

    private int a(int c) { return fa >= 1f ? c : Theme.alpha(c, fa); }

    private void drawBody(GuiGraphicsExtractor g) {
        bodyLeft = wx + SIDE + PAD;
        bodyRight = wx + ww - PAD;
        bodyTop = wy + HEAD;
        bodyBottom = wy + wh - (full ? 0 : 6);
        float maxScroll = Math.max(0, contentH - (bodyBottom - bodyTop) + PAD);
        scrollTarget = Math.max(0, Math.min(maxScroll, scrollTarget));
        scroll += (scrollTarget - scroll) * (1f - (float) Math.exp(-22f * dt));
        if (Math.abs(scrollTarget - scroll) < 0.1f) scroll = scrollTarget;

        float t = Math.min(1f, (System.currentTimeMillis() - pageAt) / 200f);
        float e = 1f - (float) Math.pow(1f - t, 3);
        fa = 0.25f + 0.75f * e;
        float off = (1f - e) * 10f * pageDir;

        g.enableScissor(Math.round(wx + SIDE), Math.round(bodyTop), Math.round(wx + ww), Math.round(bodyBottom));
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(off, 0);
        float y0 = bodyTop - scroll + 2;
        float y;
        if (!search.value.isEmpty()) y = drawSearch(g, y0);
        else y = switch (page.kind()) {
            case "feat" -> drawFeature(g, page.feat(), y0);
            case "about" -> drawAbout(g, y0);
            case "look" -> drawAppearance(g, y0);
            case "suggest" -> drawSuggest(g, y0);
            case "update" -> drawUpdate(g, y0);
            case "changelog" -> drawChangelog(g, y0);
            case "roompbs" -> drawRoomPbs(g, y0);
            default -> drawCategory(g, cats.get(currentCat()), y0);
        };
        pose.popMatrix();
        g.disableScissor();
        fa = 1f;
        contentH = y - y0;
        float fade = Math.min(1f, scroll / 12f);
        if (fade > 0.01f) {
            int base = T.light ? 0xFFF4F4F7 : 0xFF101014;
            SmoothShapes.gradient(g, wx + SIDE, bodyTop, wx + ww - (full ? 0 : 1), bodyTop + 10, 0,
                    Theme.alpha(base, 0.55f * fade), base & 0x00FFFFFF, false);
        }
        float fadeB = Math.min(1f, (maxScroll - scroll) / 12f);
        if (fadeB > 0.01f) {
            int base = T.light ? 0xFFF4F4F7 : 0xFF050508;
            SmoothShapes.gradient(g, wx + SIDE, bodyBottom - 14, full ? wx + ww : bodyRight, bodyBottom, 0,
                    base & 0x00FFFFFF, Theme.alpha(base, 0.6f * fadeB), false);
        }

        float viewH = bodyBottom - bodyTop;
        if (contentH > viewH + 1) {
            float trackX = wx + ww - 5, trackY0 = bodyTop + 4, trackY1 = bodyBottom - 6;
            float th = Math.max(24, (trackY1 - trackY0) * viewH / (contentH + PAD));
            float ms = Math.max(1, contentH - viewH + PAD);
            float ty = trackY0 + (trackY1 - trackY0 - th) * (scroll / ms);
            long nowMs = System.currentTimeMillis();
            if (Math.abs(scrollTarget - scroll) > 0.5f) scrolledAt = nowMs;
            boolean show = barDrag == 1 || nowMs - scrolledAt < 900 || over(wx + ww - 14, bodyTop, 14, viewH);
            float vis = a("scrollbar", show ? 1f : 0f, show ? 14f : 5f);
            rect(g, trackX - 1.5f, ty, trackX + 1.5f, ty + th, 1.5f, Theme.alpha(T.line, 1.4f * vis));
            pageBar = new float[]{trackY0, trackY1 - trackY0 - th, ms, ty, th};
            hit(wx + ww - 12, bodyTop, 12, viewH, () -> ErrorReport.run("E1108", "Menu Scrollbar", () -> grabBar(1)), null, null, "bar:page");
        } else pageBar = null;
    }

    private void grabBar(int which) {
        float[] b = which == 1 ? pageBar : sideBar;
        if (b == null) return;
        barDrag = which;
        boolean onThumb = my >= b[3] && my < b[3] + b[4];
        barGrab = onThumb ? my - b[3] : b[4] / 2f;
        if (!onThumb) dragBar(my, false);
    }

    private void dragBar(float py, boolean instant) {
        float[] b = barDrag == 1 ? pageBar : sideBar;
        if (b == null) return;
        float v = b[1] <= 0 ? 0 : Math.max(0, Math.min(1, (py - barGrab - b[0]) / b[1])) * b[2];
        if (barDrag == 1) { scrollTarget = v; if (instant) scroll = v; }
        else { sideScrollTarget = v; if (instant) sideScroll = v; }
    }

    private long scrolledAt;

    private static final float DUAL_A = 58;

    private float groupHeader(GuiGraphicsExtractor g, String title, float y) {
        if (title == null) return y + 6;
        text(g, title, bodyLeft + 4, y + 13, a(T.text), Font.SB10);
        return y + 22;
    }

    private void groupBox(GuiGraphicsExtractor g, float y0, float y1) {
        rect(g, bodyLeft, y0, bodyRight, y1, 11, a(T.group));
    }

    private float drawCategory(GuiGraphicsExtractor g, Category c, float y) {
        for (Group gr : c.groups()) {
            y = groupHeader(g, gr.title(), y);
            float gy = y;
            float h = gr.features().size() * ROW;
            groupBox(g, gy, gy + h);
            for (int i = 0; i < gr.features().size(); i++) {
                drawFeatureRow(g, gr.features().get(i), c, y, i > 0);
                y += ROW;
            }
            y += 4;
        }
        return y + 8;
    }

    private void separator(GuiGraphicsExtractor g, float y) {
        rect(g, bodyLeft + 10, y, bodyRight - 10, y + 1, 0, a(T.sep));
    }

    private void drawFeatureRow(GuiGraphicsExtractor g, Feature f, Category c, float y, boolean sep) {
        drawFeatureRow(g, f, c, y, sep, ROW, null);
    }

    private void drawFeatureRow(GuiGraphicsExtractor g, Feature f, Category c, float y, boolean sep, float rh, String sub) {
        if (sep) separator(g, y);
        float x0 = bodyLeft, x1 = bodyRight, cy = y + rh / 2f;
        boolean hov = overBody(x0, y, x1 - x0, rh) && colorOpt == null && menuOpt == null;
        float hv = a(f, hov ? 1f : 0f, 20f);
        if (hv > 0.01f) rect(g, x0 + 2, y + 1, x1 - 2, y + rh - 1, 9, a(Theme.alpha(T.hover, hv)));
        int accent = T.accent(c.accent());
        float right = x1 - 10;
        Runnable open = () -> go(new Page("feat", cats.indexOf(c), f));
        if (f.action != null) {
            float bw = pill(g, f, f.actionLabel, right, cy, f.action, true, accent);
            right -= bw + 6;
        } else if (f.master != null) {
            swtch(g, f.master, right - 26, cy, f.master.get.apply(DataStore.settings), accent, v -> setToggle(f.master, v));
            right -= 34;
            if (f.hasPage()) {
                infoBtn(g, f, right - 7, cy, open, accent);
                right -= 20;
            }
        }
        float lw = right - (x0 + 12);
        String label = UiText.ellipsize(f.name, lw, Font.R10);
        text(g, label, x0 + 12, sub != null ? cy - 6 : cy, a(T.text), Font.R10);
        if (sub != null) text(g, UiText.ellipsize(sub, lw, Font.R9), x0 + 12, cy + 7, a(T.muted), Font.R9);
        Runnable click = f.hasPage() ? open : f.action != null ? f.action : f.master != null ? () -> setToggle(f.master, !f.master.get.apply(DataStore.settings)) : null;
        bodyHit(x0, y, right - x0, rh, click, f.master != null ? () -> resetOpt(f.master, f.name) : null, CursorTypes.POINTING_HAND, f);
        if (overBody(x0, y, right - x0, rh)) tip(f, f.desc, x0 + 12, y + rh + 2);
    }

    private void infoBtn(GuiGraphicsExtractor g, Object key, float cx, float cy, Runnable click, int accent) {
        boolean hov = overBody(cx - 7, cy - 7, 14, 14);
        float hv = a("info:" + System.identityHashCode(key), hov ? 1f : 0f, 18f);
        int c = Theme.mix(T.muted, accent, hv);
        Icons.info(g, cx, cy, 13f, a(c));
        bodyHit(cx - 8, cy - 8, 16, 16, click, null, CursorTypes.POINTING_HAND, "info");
    }

    private float pill(GuiGraphicsExtractor g, Object key, String label, float right, float cy, Runnable click, boolean chevron, int accent) {
        float tw = UiText.width(label, Font.R10);
        float w = tw + 20 + (chevron ? 8 : 0);
        float x = right - w;
        boolean hov = overBody(x, cy - 9, w, 18);
        float hv = a("pill:" + System.identityHashCode(key) + label, hov ? 1f : 0f, 18f);
        rect(g, x, cy - 9, right, cy + 9, 9, a(Theme.mix(T.field, Theme.alpha(accent, 0.28f), hv)));
        text(g, label, x + 10, cy, a(T.text), Font.R10);
        if (chevron) Icons.chevron(g, right - 10, cy, 8, a(T.muted), 1);
        bodyHit(x, cy - 9, w, 18, click, null, CursorTypes.POINTING_HAND, key);
        return w;
    }

    private interface BoolSet { void set(boolean v); }

    private void swtch(GuiGraphicsExtractor g, Object key, float x, float cy, boolean on, int accent, BoolSet set) {
        float t = a(key, on ? 1f : 0f, 16f);
        float y = cy - 7.5f;
        int track = Theme.mix(T.swOff, accent, t);
        rect(g, x, y, x + 26, y + 15, 7.5f, a(track));
        float kx = x + 7.5f + t * 11f;
        SmoothShapes.disc(g, kx, cy + 0.6f, 6.2f, a(0x30000000));
        SmoothShapes.disc(g, kx, cy, 5.5f, a(T.knob));
        bodyHit(x - 2, y - 3, 30, 21, () -> set.set(!on), null, CursorTypes.POINTING_HAND, key);
    }

    private void setToggle(Toggle t, boolean v) {
        t.set.accept(DataStore.settings, v);
        markDirty();
    }

    private void resetOpt(Opt o, String label) {
        if (!o.resettable) return;
        o.reset(DataStore.settings);
        inputs.remove(o);
        markDirty();
        showToast((label == null || label.isEmpty() ? o.label : label) + " reset to default");
    }

    private float drawFeature(GuiGraphicsExtractor g, Feature f, float y) {
        Category c = cats.get(currentCat());
        int accent = T.accent(c.accent());
        float x0 = bodyLeft, x1 = bodyRight;
        List<String> descLines = wrapText(f.desc, x1 - x0 - 110, Font.R10);
        float hh = Math.max(46, 22 + descLines.size() * 13 + 6);
        y += 6;
        groupBox(g, y, y + hh);
        int[] tc = TILE[Math.min(TILE.length - 1, c.accent())];
        Icons.tile(g, x0 + 12 + 15, y + hh / 2f, 30, tc, f.icon != null ? f.icon : c.icon());
        text(g, f.name, x0 + 52, y + 16, a(T.text), Font.SB12);
        float ly = y + 30;
        for (String l : descLines) { text(g, l, x0 + 52, ly, a(T.muted), Font.R10); ly += 13; }
        if (f.master != null) {
            swtch(g, f.master, x1 - 36, y + hh / 2f, f.master.get.apply(DataStore.settings), accent, v -> setToggle(f.master, v));
        }
        y += hh + 4;
        boolean off = f.master != null && !f.master.get.apply(DataStore.settings);
        float dim = a("dim:" + System.identityHashCode(f), off ? 0.5f : 1f, 14f);
        float baseFa = fa;
        fa = baseFa * dim;
        for (Section s : f.sections) {
            List<Opt> vis = new ArrayList<>();
            for (Opt o : s.opts()) if (o.visible.test(DataStore.settings)) vis.add(o);
            if (vis.isEmpty()) continue;
            if (s.title() != null && vis.get(0) instanceof Dual d) dualHeader(g, d, y + 13);
            y = groupHeader(g, s.title(), y);
            float gy = y;
            float[] heights = new float[vis.size()];
            float total = 0;
            for (int i = 0; i < vis.size(); i++) { heights[i] = optHeight(vis.get(i)); total += heights[i]; }
            if (!(vis.size() == 1 && vis.get(0) instanceof Custom cu && cu.kind.equals("customEsp"))) groupBox(g, gy, gy + total);
            for (int i = 0; i < vis.size(); i++) {
                if (i > 0) separator(g, y);
                drawOpt(g, vis.get(i), y, heights[i], accent);
                y += heights[i];
            }
            y += 4;
        }
        fa = baseFa;
        return y + 10;
    }

    private void dualHeader(GuiGraphicsExtractor g, Dual d, float cy) {
        float right = bodyRight - 10;
        textC(g, d.colA, right - 13 - DUAL_A, cy, a(T.muted), Font.R9);
        if (d.colB != null) textC(g, d.colB, Math.min(right - 13, right - UiText.width(d.colB, Font.R9) / 2f), cy, a(T.muted), Font.R9);
    }

    private float optHeight(Opt o) {
        float w = bodyRight - bodyLeft - 24;
        if (o instanceof Text t && t.area) {
            String v = input(t).value;
            int lines = Math.max(2, TextInput.wrap(v, w - 16, Font.R10).size());
            return 22 + 8 + lines * 12 + 10;
        }
        if (o instanceof Info i) {
            return Math.max(ROW, wrapText(i.text.get(), w, Font.R9).size() * 12 + 10);
        }
        if (o instanceof Dual d && d.note != null) return ROW + 8;
        if (o instanceof Custom c) {
            return switch (c.kind) {
                case "filters" -> 51 + Math.max(1, filterView().size()) * 26 + 6;
                case "cosmetic" -> cosmeticHeight();
                case "blocks" -> blocksHeight();
                case "mapImage" -> mapImageHeight();
                case "customEsp" -> espHeight();
                default -> ROW;
            };
        }
        return ROW;
    }

    private void drawOpt(GuiGraphicsExtractor g, Opt o, float y, float h, int accent) {
        float x0 = bodyLeft, x1 = bodyRight, cy = y + (o instanceof Dual dd && dd.note != null ? h : ROW) / 2f;
        float right = x1 - 10;
        Settings s = DataStore.settings;
        Runnable reset = o.resettable ? () -> resetOpt(o, null) : null;
        if (o instanceof Info i) {
            float ly = y + 11;
            for (String l : wrapText(i.text.get(), x1 - x0 - 24, Font.R9)) { text(g, l, x0 + 12, ly, a(i.warn.test(s) ? T.red : T.muted), Font.R9); ly += 12; }
            return;
        }
        if (o instanceof Custom c) {
            if (c.kind.equals("filters")) drawFilters(g, y, accent);
            else if (c.kind.equals("cosmetic")) drawCosmetic(g, y, accent);
            else if (c.kind.equals("blocks")) drawBlocks(g, y, accent);
            else if (c.kind.equals("mapImage")) drawMapImage(g, y);
            else if (c.kind.equals("customEsp")) drawEspMobs(g, y, accent);
            return;
        }
        if (o instanceof Text t && t.area) {
            text(g, o.label, x0 + 12, y + 12, a(T.text), Font.R10);
            bodyHit(x0, y, x1 - x0, 22, null, reset, null, o);
            drawField(g, o, input(t), x0 + 10, y + 22, x1 - x0 - 20, h - 30, t.hint, false, true);
            return;
        }
        String label = o.label;
        String note = o instanceof Dual dn ? dn.note : null;
        float labelMax = o instanceof Toggle ? right - 38 - (x0 + 12) : o instanceof Dual ? right - DUAL_A - 36 - (x0 + 12) : (x1 - x0) * 0.5f;
        text(g, UiText.ellipsize(label, labelMax, Font.R10), x0 + 12, note != null ? cy - 6 : cy, a(T.text), Font.R10);
        if (note != null) text(g, UiText.ellipsize(note, labelMax, Font.R9), x0 + 12, cy + 7, a(T.muted), Font.R9);
        bodyHit(x0, y, o instanceof Toggle ? labelMax + 12 : (x1 - x0) * 0.45f, h, o instanceof Toggle tg ? () -> setToggle(tg, !tg.get.apply(s)) : null, reset,
                o instanceof Toggle ? CursorTypes.POINTING_HAND : null, o);

        if (o instanceof Toggle tg) {
            swtch(g, tg, right - 26, cy, tg.get.apply(s), accent, v -> setToggle(tg, v));
        } else if (o instanceof Dual d) {
            if (d.colB != null) swtch(g, d.setB, right - 26, cy, d.getB.apply(s), accent, v -> { d.setB.accept(s, v); markDirty(); });
            swtch(g, d.setA, right - 26 - DUAL_A, cy, d.getA.apply(s), accent, v -> { d.setA.accept(s, v); markDirty(); });
        } else if (o instanceof Choice ch) {
            drawChoice(g, ch, right, cy, accent);
        } else if (o instanceof Num n) {
            drawSlider(g, n, right, cy);
        } else if (o instanceof Model.Color col) {
            swatch(g, col, right, cy, accent, reset);
        } else if (o instanceof Text t) {
            float fw = Math.min(230, (x1 - x0) * 0.52f);
            drawField(g, o, input(t), right - fw, cy - 9, fw, 18, t.hint, false, false);
        } else if (o instanceof Button b) {
            pill(g, b, b.text.get(), right, cy, b.run, false, accent);
        } else if (o instanceof Key kk) {
            boolean lis = listening == kk;
            int code = kk.get.applyAsInt(s);
            String name = lis ? "Press a key" : code < 0 ? "None" : InputConstants.Type.KEYBOARD.getOrCreate(code).getDisplayName().getString();
            pill(g, kk, name, right, cy, () -> { listening = lis ? null : kk; commitFocus(); }, false, accent);
        }
    }

    private void swatch(GuiGraphicsExtractor g, Model.Color col, float right, float cy, int accent, Runnable reset) {
        int v = col.get.applyAsInt(DataStore.settings);
        boolean hov = overBody(right - 22, cy - 11, 24, 22);
        float sx = right - 9;
        if (col.alpha) checker(g, sx - 8, cy - 8, sx + 8, cy + 8, 8);
        SmoothShapes.disc(g, sx, cy, 8, a(col.alpha ? v : (v | 0xFF000000)));
        SmoothShapes.ring(g, sx, cy, 7.4f, 8.4f, a(hov ? Theme.alpha(accent, 0.9f) : T.line));
        bodyHit(right - 22, cy - 11, 24, 22, () -> openColor(col, right - 9, cy), reset, CursorTypes.POINTING_HAND, col);
        if (hov && colorOpt == null) {
            String hx = hex(v, col.alpha);
            tip(col, hx, sx - 14 - UiText.width(hx, Font.R9) - 16, cy - 9);
        }
    }

    private static final Object ESP_KEY = new Object();
    private final TextInput espIn = new TextInput("", 64, false);

    private static final Set<String> ESP_OPEN = new HashSet<>();
    private static final float ESP_HEAD = 28, ESP_TOOLS = 24, ESP_SUB = 22, ESP_CHIP = 17;

    private float espHeight() { return drawEspMobs(null, 0, 0); }

    private boolean espVis(float y, float h) { return y + h > bodyTop && y < bodyBottom; }

    private Runnable espRun(Runnable r) { return () -> ErrorReport.run("E1112", "Custom ESP Mob List", r); }

    private float drawEspMobs(GuiGraphicsExtractor g, float y, int accent) {
        List<String> on = DataStore.settings.customEspMobs;
        String q = espIn.value.toLowerCase(Locale.ROOT).trim();
        float x0 = bodyLeft, x1 = bodyRight, top = y;
        if (g != null) {
            text(g, "Mobs", x0 + 4, y + 7, a(T.text), Font.SB10);
            if (!on.isEmpty()) text(g, on.size() + " On", x0 + 12 + UiText.width("Mobs", Font.SB10), y + 7, a(T.muted), Font.R10);
            boolean anyOpen = !ESP_OPEN.isEmpty();
            float lw = espLink(g, anyOpen ? "Collapse All" : "Expand All", x1 - 4, y + 7, accent, () -> {
                if (anyOpen) ESP_OPEN.clear();
                else CustomEsp.AREAS.forEach(ar -> ESP_OPEN.add(ar.name()));
            });
            if (!on.isEmpty()) espLink(g, "Turn All Off", x1 - 14 - lw, y + 7, accent, () -> { on.clear(); markDirty(); });
        }
        y += 16;
        if (g != null) drawField(g, ESP_KEY, espIn, x0, y, x1 - x0, 20, "Search mobs", false, false);
        y += 26;
        if (!on.isEmpty()) {
            List<String> picked = new ArrayList<>(on);
            picked.sort(String.CASE_INSENSITIVE_ORDER);
            float cx = x0;
            for (String n : picked) {
                float w = UiText.width(n, Font.R10) + 27;
                if (cx > x0 && cx + w > x1) { cx = x0; y += ESP_CHIP + 4; }
                if (g != null && espVis(y, ESP_CHIP)) espChip(g, n, cx, y, w, accent, on);
                cx += w + 4;
            }
            y += ESP_CHIP + 8;
        }
        boolean any = false;
        for (CustomEsp.Area ar : CustomEsp.AREAS) {
            List<List<String>> shown = new ArrayList<>();
            int hits = 0, total = 0, onN = 0;
            for (CustomEsp.Group gr : ar.groups()) {
                List<String> ms = q.isEmpty() ? gr.mobs() : gr.mobs().stream().filter(n -> n.toLowerCase(Locale.ROOT).contains(q)).toList();
                shown.add(ms);
                hits += ms.size();
                total += gr.mobs().size();
                for (String n : gr.mobs()) if (on.contains(n)) onN++;
            }
            if (hits == 0) continue;
            any = true;
            boolean open = !q.isEmpty() || ESP_OPEN.contains(ar.name());
            float h = ESP_HEAD;
            if (open) {
                h += ESP_TOOLS;
                for (int i = 0; i < shown.size(); i++) {
                    if (shown.get(i).isEmpty()) continue;
                    if (!ar.groups().get(i).name().isEmpty()) h += ESP_SUB;
                    h += shown.get(i).size() * ROW;
                }
            }
            if (g != null && espVis(y, h)) espArea(g, ar, shown, y, h, open, total, onN, accent, q, on);
            y += h + 6;
        }
        if (!any) {
            if (g != null) textC(g, "No mobs match your search", (x0 + x1) / 2f, y + ROW / 2f, a(T.faint), Font.R10);
            y += ROW;
        }
        return y - top;
    }

    private void espArea(GuiGraphicsExtractor g, CustomEsp.Area ar, List<List<String>> shown, float y, float h, boolean open,
                         int total, int onN, int accent, String q, List<String> on) {
        float x0 = bodyLeft, x1 = bodyRight, sx = x1 - 36, right = sx - 16, cy = y + ESP_HEAD / 2f;
        List<String> all = ar.groups().stream().flatMap(gr -> gr.mobs().stream()).toList();
        groupBox(g, y, y + h);
        boolean hov = overBody(x0, y, sx - 4 - x0, ESP_HEAD) && colorOpt == null && menuOpt == null;
        float hv = a(ar, hov ? 1f : 0f, 20f);
        if (hv > 0.01f) rect(g, x0 + 2, y + 1, x1 - 2, y + ESP_HEAD - 1, 9, a(Theme.alpha(T.hover, hv)));
        Icons.chevron(g, x0 + 15, cy, 9, a(T.muted), open ? 2 : 1);
        text(g, ar.name(), x0 + 26, cy, a(T.text), Font.SB10);
        String cnt = total + (total == 1 ? " Mob" : " Mobs");
        float cw = UiText.width(cnt, Font.R10);
        text(g, cnt, right - cw, cy, a(T.muted), Font.R10);
        if (onN > 0) {
            String b = onN + " On";
            float bw = UiText.width(b, Font.SB10) + 12, bx = right - cw - 8 - bw;
            rect(g, bx, cy - 7, bx + bw, cy + 7, 7, a(accent));
            text(g, b, bx + 6, cy, a(T.onAccent), Font.SB10);
        }
        bodyHit(x0, y, sx - 4 - x0, ESP_HEAD, espRun(() -> { if (!ESP_OPEN.remove(ar.name())) ESP_OPEN.add(ar.name()); }), null, CursorTypes.POINTING_HAND, ar);
        boolean allOn = onN == total;
        swtch(g, "espa:" + ar.name(), sx, cy, allOn, accent, nv -> espRun(() -> {
            if (allOn) on.removeAll(all);
            else for (String n : all) if (!on.contains(n)) on.add(n);
            markDirty();
        }).run());
        if (!open) return;

        float ry = y + ESP_HEAD, tcy = ry + ESP_TOOLS / 2f - 1;
        if (espVis(ry, ESP_TOOLS)) {
            text(g, onN + " of " + total + " On", x0 + 26, tcy, a(T.muted), Font.R10);
            float w = pill(g, ar, "All Off", x1 - 10, tcy, espRun(() -> { on.removeAll(all); markDirty(); }), false, accent);
            pill(g, ar, "All On", right - w - 5, tcy, espRun(() -> {
                for (String n : all) if (!on.contains(n)) on.add(n);
                markDirty();
            }), false, accent);
        }
        ry += ESP_TOOLS;
        for (int i = 0; i < shown.size(); i++) {
            List<String> ms = shown.get(i);
            if (ms.isEmpty()) continue;
            String sub = ar.groups().get(i).name();
            if (!sub.isEmpty()) {
                if (espVis(ry, ESP_SUB)) text(g, sub, x0 + 26, ry + 13, a(T.muted), Font.SB10);
                ry += ESP_SUB;
            }
            for (int j = 0; j < ms.size(); j++) {
                if (espVis(ry, ROW)) espMob(g, ar, ms.get(j), ry, j > 0, accent, q, on);
                ry += ROW;
            }
        }
    }

    private void espMob(GuiGraphicsExtractor g, CustomEsp.Area ar, String n, float y, boolean sep, int accent, String q, List<String> on) {
        float x0 = bodyLeft, x1 = bodyRight, cy = y + ROW / 2f, tx = x0 + 26, sx = x1 - 36;
        if (sep) rect(g, tx, y, x1 - 10, y + 1, 0, a(T.sep));
        boolean hov = overBody(x0, y, x1 - x0, ROW) && colorOpt == null && menuOpt == null;
        float hv = a("espm:" + ar.name() + ":" + n, hov ? 1f : 0f, 20f);
        if (hv > 0.01f) rect(g, x0 + 2, y + 1, x1 - 2, y + ROW - 1, 9, a(Theme.alpha(T.hover, hv)));
        boolean v = on.contains(n);
        Runnable flip = espRun(() -> {
            on.remove(n);
            if (!v) on.add(n);
            markDirty();
        });
        String label = UiText.ellipsize(n, sx - 12 - tx, Font.R10);
        int i = q.isEmpty() || !label.equals(n) ? -1 : n.toLowerCase(Locale.ROOT).indexOf(q);
        if (i >= 0) {
            float hx = tx + UiText.width(n.substring(0, i), Font.R10);
            rect(g, hx - 1, cy - 6, hx + UiText.width(n.substring(i, i + q.length()), Font.R10) + 1, cy + 6, 2, a(Theme.alpha(accent, 0.32f)));
        }
        text(g, label, tx, cy, a(T.text), Font.R10);
        bodyHit(x0, y, sx - 4 - x0, ROW, flip, null, CursorTypes.POINTING_HAND, n);
        swtch(g, n, sx, cy, v, accent, nv -> flip.run());
    }

    private void espChip(GuiGraphicsExtractor g, String n, float x, float y, float w, int accent, List<String> on) {
        float cy = y + ESP_CHIP / 2f, xc = x + w - 9.5f;
        boolean hov = overBody(x, y, w, ESP_CHIP);
        rect(g, x, y, x + w, y + ESP_CHIP, ESP_CHIP / 2f, a(Theme.alpha(accent, 0.16f)));
        SmoothShapes.stroke(g, x, y, x + w, y + ESP_CHIP, ESP_CHIP / 2f, 1f, a(Theme.alpha(accent, 0.35f)));
        text(g, n, x + 8, cy, a(T.text), Font.R10);
        if (hov) SmoothShapes.disc(g, xc, cy, 5.5f, a(Theme.alpha(accent, 0.35f)));
        Icons.cross(g, xc, cy, 6, a(hov ? T.text : T.muted), 1.3f);
        bodyHit(x, y, w, ESP_CHIP, espRun(() -> { on.remove(n); markDirty(); }), null, CursorTypes.POINTING_HAND, "espchip:" + n);
    }

    private float espLink(GuiGraphicsExtractor g, String label, float right, float cy, int accent, Runnable click) {
        float w = UiText.width(label, Font.R10), x = right - w;
        text(g, label, x, cy, a(accent), Font.R10);
        if (overBody(x, cy - 7, w, 14)) rect(g, x, cy + 6, right, cy + 7, 0, a(accent));
        bodyHit(x, cy - 7, w, 14, espRun(click), null, CursorTypes.POINTING_HAND, label);
        return w;
    }

    private void checker(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1, float r) {
        rect(g, x0, y0, x1, y1, r, a(0xFFFFFFFF));
        float c = 4;
        for (float yy = y0; yy < y1; yy += c) for (float xx = x0; xx < x1; xx += c) {
            if ((((int) ((xx - x0) / c)) + ((int) ((yy - y0) / c))) % 2 == 0) {
                float cx0 = Math.max(xx, x0), cy0 = Math.max(yy, y0), cx1 = Math.min(xx + c, x1), cy1 = Math.min(yy + c, y1);
                float dx = Math.max(Math.abs(cx0 - (x0 + x1) / 2), Math.abs(cx1 - (x0 + x1) / 2));
                float dy = Math.max(Math.abs(cy0 - (y0 + y1) / 2), Math.abs(cy1 - (y0 + y1) / 2));
                if (dx * dx + dy * dy <= r * r * 1.1f) rect(g, cx0, cy0, cx1, cy1, 0, a(0xFFCFCFCF));
            }
        }
    }

    private String hex(int v, boolean alpha) {
        String h = String.format(Locale.US, "#%06X", v & 0xFFFFFF);
        int a = v >>> 24;
        return alpha && a < 255 ? h + "  " + Math.round(a / 2.55f) + "%" : h;
    }

    private String hexField(int v, boolean alpha) {
        return alpha && (v >>> 24) < 255 ? String.format(Locale.US, "%08X", v) : String.format(Locale.US, "%06X", v & 0xFFFFFF);
    }

    private void drawChoice(GuiGraphicsExtractor g, Choice ch, float right, float cy, int accent) {
        List<String> opts = ch.options.get();
        int cur = Math.min(opts.size() - 1, ch.get.applyAsInt(DataStore.settings));
        float total = 0;
        for (String o : opts) total += UiText.width(o, Font.R10) + 16;
        if (opts.size() <= 3 && total < (bodyRight - bodyLeft) * 0.46f) {
            float x = right - total - 2;
            rect(g, x, cy - 9, right, cy + 9, 8, a(T.field));
            float sx = x + 1;
            for (int i = 0; i < opts.size(); i++) {
                float w = UiText.width(opts.get(i), Font.R10) + 16;
                boolean sel = i == cur;
                float sv = a(ch.label + "#" + i + System.identityHashCode(ch), sel ? 1f : 0f, 18f);
                if (sv > 0.01f) {
                    SmoothShapes.halo(g, sx, cy - 8, sx + w, cy + 8, 7, 2, a(Theme.alpha(0x40000000, sv)));
                    rect(g, sx, cy - 8, sx + w, cy + 8, 7, a(Theme.alpha(T.light ? 0xFFFFFFFF : 0xFF3A3A40, sv)));
                }
                boolean hov = overBody(sx, cy - 9, w, 18);
                text(g, opts.get(i), sx + 8, cy, a(sel ? T.text : hov ? T.text2 : T.muted), Font.R10);
                final int idx = i;
                bodyHit(sx, cy - 9, w, 18, () -> { ch.set.accept(DataStore.settings, idx); markDirty(); }, () -> resetOpt(ch, null), CursorTypes.POINTING_HAND, ch);
                sx += w;
            }
        } else {
            String label = opts.isEmpty() || cur < 0 ? "Choose" : opts.get(cur);
            label = UiText.ellipsize(label, (bodyRight - bodyLeft) * 0.4f, Font.R10);
            float w = UiText.width(label, Font.R10) + 30;
            float x = right - w;
            boolean open = menuOpt == ch;
            boolean hov = overBody(x, cy - 9, w, 18) || open;
            float hv = a("choice:" + System.identityHashCode(ch), hov ? 1f : 0f, 18f);
            rect(g, x, cy - 9, right, cy + 9, 7, a(Theme.mix(T.field, T.line, hv)));
            text(g, label, x + 9, cy, a(T.text), Font.R10);
            Icons.upDown(g, right - 10, cy, 10, a(T.muted));
            bodyHit(x, cy - 9, w, 18, () -> {
                if (menuOpt == ch) { menuOpt = null; return; }
                closePops();
                menuOpt = ch;
                menuAnchor = new float[]{x, cy - 9, w, 18};
                menuHover = cur;
                menuScroll = Math.max(0, cur - 6) * 20;
                anim.put("pop:menu", new float[]{0f});
            }, () -> resetOpt(ch, null), CursorTypes.POINTING_HAND, ch);
        }
    }

    private Slider slider(Num n) {
        return new Slider(n.min, n.max, n.step, n.fmt, v -> { n.set.accept(DataStore.settings, v); markDirty(); });
    }

    private void drawSlider(GuiGraphicsExtractor g, Num n, float right, float cy) {
        Slider sl = slider(n);
        double v = n.snap(n.get.applyAsDouble(DataStore.settings));
        float vw = Math.max(34f, Math.max(UiText.width(sl.text(n.min), Font.R10), UiText.width(sl.text(n.max), Font.R10)));
        float sw = Math.max(64f, Math.min(140f, (bodyRight - bodyLeft) * 0.28f));
        float sx = right - vw - 8 - sw;
        float held = a("slide:" + System.identityHashCode(n), slideOpt == n ? 1f : 0f, 26f);
        if (sliderFocus == n) sliderSeen = true;
        if (slideOpt == n) slideSeen = true;
        sl.draw(g, T, sx, cy, sw, v, held);
        textR(g, sl.text(v), right, cy, a(T.text2), Font.R10);
        bodyHit(sx, cy - Slider.HEIGHT / 2f, sw, Slider.HEIGHT, () -> beginSlide(n, sx, sw), () -> resetOpt(n, null), CursorTypes.RESIZE_EW, new SliderKey(n));
    }

    private void beginSlide(Num n, float sx, float sw) {
        slideOpt = n;
        slideX = sx;
        slideW = sw;
        slidePage = page;
        sliderFocus = n;
        applySlide(mx);
    }

    private void applySlide(float px) {
        if (slidePage != page) { slideOpt = null; return; }
        Slider sl = slider(slideOpt);
        double nv = sl.valueAt(px, slideX, slideW);
        if (nv != slideOpt.snap(slideOpt.get.applyAsDouble(DataStore.settings))) sl.set(nv);
    }

    private record SliderKey(Num n) {}

    private Num slideOpt;
    private Num sliderFocus;
    private boolean sliderSeen, slideSeen;
    private Page slidePage;
    private float slideX, slideW;

    private TextInput input(Text t) {
        TextInput in = inputs.get(t);
        String cur = t.get.apply(DataStore.settings);
        if (in == null) {
            in = new TextInput(cur, t.max, t.newlines);
            inputs.put(t, in);
        } else if (focusKey != t && !in.value.equals(cur)) {
            in.set(cur);
        }
        return in;
    }

    private static final java.util.Set<String> SOUND_GROUPS = java.util.Set.of(
            "block", "entity", "item", "ui", "music", "ambient", "event", "weather", "enchant", "particle", "music_disc");

    static String prettySound(String id) {
        if (id == null || id.isEmpty()) return id;
        String p = id.substring(id.indexOf(':') + 1);
        String[] parts = p.split("\\.");
        int from = parts.length > 1 && SOUND_GROUPS.contains(parts[0]) ? 1 : 0;
        String joined = String.join(" ", java.util.Arrays.copyOfRange(parts, from, parts.length)).replace('_', ' ').replace("levelup", "level up").trim();
        return joined.isEmpty() ? id : Model.title(joined);
    }

    private void drawField(GuiGraphicsExtractor g, Object key, TextInput in, float x, float y, float w, float h, String hint, boolean searchStyle, boolean area) {
        boolean focused = focusKey == key;
        boolean hov = searchStyle ? over(x, y, w, h) : overBody(x, y, w, h);
        float fv = a("field:" + System.identityHashCode(key), focused ? 1f : 0f, 20f);
        int bg = searchStyle ? T.field : Theme.mix(T.field, T.light ? 0xCCFFFFFF : 0x26FFFFFF, fv * 0.5f);
        rect(g, x, y, x + w, y + h, 7, a(bg));
        if (fv > 0.01f) SmoothShapes.stroke(g, x - 1.5f, y - 1.5f, x + w + 1.5f, y + h + 1.5f, 8.5f, 1.5f, a(Theme.alpha(acc(), 0.75f * fv)));
        boolean invalid = key instanceof Text tt && tt.valid != null && !in.value.isEmpty() && !tt.valid.test(in.value);
        if (invalid) SmoothShapes.stroke(g, x - 1, y - 1, x + w + 1, y + h + 1, 8, 1f, a(T.red));
        boolean isSearch = K_SEARCH.equals(key) || key == ESP_KEY;
        float tx = x + (isSearch ? 20 : 8);
        if (isSearch) Icons.search(g, x + 10, y + h / 2f, 9, a(T.muted));
        float tw = w - (tx - x) - 8;
        int sx0 = Math.round(tx - 1), sy0 = Math.round(y), sx1 = Math.round(tx + tw + 1), sy1 = Math.round(y + h);
        boolean clip = !area;
        if (clip) g.enableScissor(sx0, Math.max(sy0, Math.round(searchStyle ? y : bodyTop)), sx1, Math.min(sy1, Math.round(searchStyle ? y + h : bodyBottom)));
        long blinkT = (System.currentTimeMillis() - in.blink) % 1000;
        boolean caret = focused && blinkT < 530;
        if (area) {
            List<int[]> lines = TextInput.wrap(in.value, tw, Font.R10);
            float ly = y + 10;
            if (in.value.isEmpty() && !focused && hint != null) {
                float hy = ly;
                for (int[] hl : TextInput.wrap(hint, tw, Font.R10)) { text(g, hint.substring(hl[0], hl[1]).trim(), tx, hy, a(T.faint), Font.R10); hy += 12; }
            }
            for (int[] ln : lines) {
                String part = in.value.substring(ln[0], ln[1]).replace("\n", "");
                if (focused && in.hasSel()) {
                    int a0 = Math.max(in.selStart(), ln[0]), a1 = Math.min(in.selEnd(), ln[1]);
                    if (a1 > a0) {
                        float sx = tx + UiText.width(in.value.substring(ln[0], a0), Font.R10);
                        float ex = tx + UiText.width(in.value.substring(ln[0], a1), Font.R10);
                        rect(g, sx, ly - 6, ex, ly + 6, 1, a(Theme.alpha(acc(), 0.35f)));
                    }
                }
                text(g, part, tx, ly, a(T.text), Font.R10);
                if (caret && lines.indexOf(ln) == caretLine(lines, in.cursor)) {
                    float cx = tx + UiText.width(in.value.substring(ln[0], Math.min(in.cursor, ln[1])), Font.R10);
                    rect(g, cx, ly - 6, cx + 1, ly + 6, 0, a(acc()));
                }
                ly += 12;
            }
            boxes.put(key, new float[]{tx, y + 10, tw, 12});
        } else {
            String v = in.value;
            float cw = UiText.width(v.substring(0, Math.min(in.cursor, v.length())), Font.R10);
            if (focused) {
                if (cw - in.scroll > tw - 2) in.scroll = cw - tw + 2;
                if (cw - in.scroll < 0) in.scroll = cw;
            } else in.scroll = 0;
            float bx = tx - in.scroll, cy = y + h / 2f;
            if (v.isEmpty() && hint != null && !hint.isEmpty()) text(g, hint, tx, cy, a(T.faint), Font.R10);
            if (focused && in.hasSel()) {
                float sx = bx + UiText.width(v.substring(0, in.selStart()), Font.R10);
                float ex = bx + UiText.width(v.substring(0, in.selEnd()), Font.R10);
                rect(g, sx, cy - 6, ex, cy + 6, 1, a(Theme.alpha(acc(), 0.35f)));
            }
            text(g, !focused && key instanceof Text st && st.sound ? prettySound(v) : v, bx, cy, a(T.text), Font.R10);
            if (caret) rect(g, bx + cw, cy - 6, bx + cw + 1, cy + 6, 0, a(acc()));
            boxes.put(key, new float[]{bx, cy, tw, h});
        }
        if (clip) g.disableScissor();
        Runnable click = () -> focusField(key, in, area);
        if (searchStyle) hit(x, y, w, h, click, () -> { in.set(""); }, CursorTypes.IBEAM, key);
        else bodyHit(x, y, w, h, click, key instanceof Opt o && o.resettable ? () -> resetOpt(o, null) : null, CursorTypes.IBEAM, key);
        if (focused && key instanceof Text t && t.sound) soundAnchor = new float[]{x, y + h + 3, w};
    }

    private static int caretLine(List<int[]> lines, int cursor) {
        for (int i = lines.size() - 1; i >= 0; i--) if (lines.get(i)[0] <= cursor) return i;
        return 0;
    }

    private float[] soundAnchor;
    private String focusStart;

    private void focusField(Object key, TextInput in, boolean area) {
        boolean again = focusKey == key;
        if (!again) {
            commitFocus();
            focusKey = key;
            focusStart = key instanceof Text t ? t.get.apply(DataStore.settings) : null;
            if (key instanceof Text t && t.sound) in.selectAll();
        }
        ErrorReport.run("E1109", "Text Highlighting", () -> {
            long now = System.currentTimeMillis();
            fieldClicks = key == lastFieldKey && now - lastFieldAt < 400 ? fieldClicks + 1 : 1;
            lastFieldKey = key;
            lastFieldAt = now;
            selKey = null;
            int idx = fieldIndex(key, in, area);
            if (idx < 0) return;
            if (fieldClicks == 2) in.selectWord(idx);
            else if (fieldClicks >= 3) in.selectAll();
            else if (area || !(key instanceof Text t && t.sound && in.hasSel())) {
                in.clickTo(idx, again && Minecraft.getInstance().hasShiftDown());
                selKey = key;
                selArea = area;
            }
        });
        in.blink = System.currentTimeMillis();
    }

    private int fieldIndex(Object key, TextInput in, boolean area) {
        float[] b = boxes.get(key);
        if (b == null) return -1;
        if (!area) return in.indexAt(in.value, mx - b[0], Font.R10);
        List<int[]> lines = TextInput.wrap(in.value, b[2], Font.R10);
        int li = Math.max(0, Math.min(lines.size() - 1, (int) Math.floor((my - (b[1] - 6)) / 12f)));
        int[] ln = lines.get(li);
        return ln[0] + in.indexAt(in.value.substring(ln[0], ln[1]), mx - b[0], Font.R10);
    }

    private void commitFocus() {
        Object k0 = focusKey;
        focusKey = null;
        soundAnchor = null;
        if (k0 instanceof Text t) {
            TextInput in = inputs.get(t);
            if (in != null) {
                if (t.valid == null || t.valid.test(in.value)) {
                    if (!in.value.equals(t.get.apply(DataStore.settings))) { t.set.accept(DataStore.settings, in.value); markDirty(); }
                }
                in.set(t.get.apply(DataStore.settings));
            }
        }
        if (k0 == colorHex && colorOpt != null) { applyHex(); colorHex.set(hexField(colorOpt.get.applyAsInt(DataStore.settings), colorOpt.alpha)); }
    }

    private void revertFocus() {
        Object k0 = focusKey;
        focusKey = null;
        soundAnchor = null;
        if (k0 instanceof Text t) {
            if (t.live() && focusStart != null && !focusStart.equals(t.get.apply(DataStore.settings))) {
                t.set.accept(DataStore.settings, focusStart);
                markDirty();
            }
            TextInput in = inputs.get(t);
            if (in != null) in.set(t.get.apply(DataStore.settings));
        }
    }

    private void liveUpdate(Object key) {
        if (key instanceof Text t && t.live()) {
            TextInput in = inputs.get(t);
            if (in != null) { t.set.accept(DataStore.settings, in.value); markDirty(); }
        }
        if (key instanceof FilterKey) { filtersDirty = true; markDirty(); fltKeep.add(focusedInput()); }
        if (key == FLT_KEY) fltKeep.clear();
        if (key == COS_KEY) { DataStore.settings.cosmeticNameText = cosInput().value; markDirty(); }
        if (key == BLK_KEY) blkScroll = 0;
    }

    private float subtitle(GuiGraphicsExtractor g, String s, float cx, float cy) {
        List<String> lines = wrapText(s, bodyRight - bodyLeft - 24, Font.R10);
        for (int i = 0; i < lines.size(); i++) textC(g, lines.get(i), cx, cy + i * 13, a(T.muted), Font.R10);
        return (lines.size() - 1) * 13;
    }

    private List<String> wrapText(String s, float w, Font f) {
        List<String> out = new ArrayList<>();
        if (s == null) return out;
        for (int[] ln : TextInput.wrap(s, w, f)) out.add(s.substring(ln[0], ln[1]).strip());
        return out;
    }

    private record FilterKey(int i) {}

    private List<TextInput> filterList() {
        if (filters == null) {
            filters = new ArrayList<>();
            for (String f : ChatFilters.get()) filters.add(new TextInput(f, 1024, false));
        }
        return filters;
    }

    private final Map<Integer, FilterKey> filterKeys = new HashMap<>();

    private FilterKey fkey(int i) { return filterKeys.computeIfAbsent(i, FilterKey::new); }

    private static final Object FLT_KEY = new Object();
    private final TextInput fltIn = new TextInput("", 64, false);
    private final Set<TextInput> fltKeep = new java.util.HashSet<>();
    private final Map<String, Boolean> fltValid = new HashMap<>();

    private List<Integer> filterView() {
        List<TextInput> list = filterList();
        String q = fltIn.value.toLowerCase(Locale.ROOT);
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            TextInput in = list.get(i);
            String v = in.value;
            if (q.isEmpty() || v.isEmpty() || fltKeep.contains(in) || v.toLowerCase(Locale.ROOT).contains(q)) out.add(i);
        }
        return out;
    }

    private void drawFilters(GuiGraphicsExtractor g, float y, int accent) {
        List<TextInput> list = filterList();
        List<Integer> view = filterView();
        float x0 = bodyLeft + 10, x1 = bodyRight - 10;
        String shown = fltIn.value.isEmpty() ? list.size() + (list.size() == 1 ? " filter" : " filters")
                : view.size() + " of " + list.size() + " filters";
        text(g, shown, x0, y + 12, a(T.faint), Font.R9);
        long hidden = DataStore.chatFiltersDeleted;
        textR(g, String.format(Locale.US, "%,d %s hidden so far", hidden, hidden == 1 ? "line" : "lines"), x1, y + 12, a(T.faint), Font.R9);
        float cy0 = y + 34;
        float addW = pill(g, "addfilter", "Add Filter", x1, cy0, () -> {
            commitFocus();
            fltIn.set("");
            list.add(0, new TextInput("", 1024, false));
            filtersDirty = true;
            focusKey = fkey(0);
        }, false, accent);
        drawField(g, FLT_KEY, fltIn, x0, cy0 - 10, x1 - x0 - addW - 8, 20, "Search filters", false, false);
        float ry = y + 51;
        for (int i : view) {
            if (ry + 26 <= bodyTop || ry >= bodyBottom) { ry += 26; continue; }
            TextInput in = list.get(i);
            FilterKey fk = fkey(i);
            boolean valid = fltValid.computeIfAbsent(in.value, ChatFilters::isValid);
            drawField(g, fk, in, x0, ry + 1, x1 - x0 - 48, 20, "Filter regex", false, false);
            if (!valid && !in.value.isEmpty()) SmoothShapes.stroke(g, x0 - 1, ry, x1 - 47, ry + 22, 8, 1f, a(T.red));
            float bx = x1 - 10, bcy = ry + 11, px = bx - 22;
            final int idx = i;
            boolean phov = overBody(px - 8, bcy - 8, 16, 16);
            rect(g, px - 8, bcy - 8, px + 8, bcy + 8, 8, a(phov ? Theme.alpha(accent, 0.2f) : T.field));
            Icons.plus(g, px, bcy, 8, a(phov ? accent : T.muted), 1.4f);
            bodyHit(px - 8, bcy - 8, 16, 16, () -> {
                commitFocus();
                list.add(idx + 1, new TextInput("", 1024, false));
                filtersDirty = true;
                focusKey = fkey(idx + 1);
            }, null, CursorTypes.POINTING_HAND, "addf" + i);
            boolean hov = overBody(bx - 8, bcy - 8, 16, 16);
            rect(g, bx - 8, bcy - 8, bx + 8, bcy + 8, 8, a(hov ? Theme.alpha(T.red, 0.2f) : T.field));
            Icons.cross(g, bx, bcy, 8, a(hov ? T.red : T.muted), 1.4f);
            bodyHit(bx - 8, bcy - 8, 16, 16, () -> {
                commitFocus();
                list.remove(idx);
                filtersDirty = true;
                markDirty();
            }, null, CursorTypes.POINTING_HAND, "rmf" + i);
            ry += 26;
        }
        if (view.isEmpty()) {
            textC(g, list.isEmpty() ? "Click Add Filter to add one" : "No filters match your search", (x0 + x1) / 2f, ry + 11, a(T.faint), Font.R10);
            ry += 26;
        }
    }

    private static final Object BLK_KEY = new Object();
    private static final int BLK_CELL = 34, BLK_ROWS = 8, BLK_ROW = 18;
    private final TextInput blkIn = new TextInput("", 64, false);
    private int blkSel = -1;
    private float blkScroll;
    private float[] blkListRect;
    private String blkQuery;
    private List<BlockTiles.Entry> blkCache = List.of();

    private boolean blocksStacked() { return bodyRight - bodyLeft < 330; }

    private float blocksLeftH() { return 12 + 3 * BLK_CELL + 4 + 12 + 42 + 20 + 12; }

    private float blocksHeight() {
        float right = 20 + 6 + BLK_ROWS * BLK_ROW;
        return blocksStacked() ? 12 + 3 * BLK_CELL + 4 + 16 + right + 12 : Math.max(blocksLeftH(), 12 + right + 12);
    }

    private String blkId(int i) {
        String[] c = DataStore.settings.m7BlockIds;
        String id = c != null && i < c.length ? c[i] : null;
        return id != null && !id.isBlank() ? id : M7BlockOverlay.DEFAULT_BLOCK_IDS[i];
    }

    private void blkSet(int i, String id) {
        String[] c = DataStore.settings.m7BlockIds;
        if (c == null || c.length != 9) {
            String[] n = new String[9];
            if (c != null) System.arraycopy(c, 0, n, 0, Math.min(9, c.length));
            c = n;
            DataStore.settings.m7BlockIds = c;
        }
        c[i] = id;
        markDirty();
        M7BlockOverlay.onBlocksChanged();
    }

    private List<BlockTiles.Entry> blkMatches() {
        String q = blkIn.value.toLowerCase(Locale.ROOT).trim();
        if (!q.equals(blkQuery)) {
            blkQuery = q;
            if (q.isEmpty()) blkCache = BlockTiles.all();
            else {
                List<BlockTiles.Entry> out = new ArrayList<>();
                for (BlockTiles.Entry e : BlockTiles.all()) if (UiText.searchMatch(e.search(), q)) out.add(e);
                out.sort(java.util.Comparator.comparing((BlockTiles.Entry e) -> !e.name().toLowerCase(Locale.ROOT).startsWith(q)));
                blkCache = out;
            }
        }
        return blkCache;
    }

    private void blkSelect(int i) {
        commitFocus();
        blkSel = i;
        blkIn.set("");
        focusKey = BLK_KEY;
        Block cur = M7BlockOverlay.resolveBlockId(blkId(i));
        List<BlockTiles.Entry> all = blkMatches();
        blkScroll = 0;
        for (int k = 0; k < all.size(); k++) {
            if (M7BlockOverlay.resolveBlockId(all.get(k).id()) == cur) { blkScroll = Math.max(0, (k - 3) * BLK_ROW); break; }
        }
    }

    private void blkEnter() {
        String v = blkIn.value.trim();
        if (blkSel >= 0 && !v.isEmpty()) {
            if (M7BlockOverlay.resolveBlockId(v) != null) blkSet(blkSel, v);
            else if (!blkMatches().isEmpty()) blkSet(blkSel, blkMatches().get(0).id());
        }
        blkIn.set("");
        focusKey = null;
    }

    private void drawBlocks(GuiGraphicsExtractor g, float y, int accent) {
        float x0 = bodyLeft + 12, top = y + 12, gap = 2, grid = 3 * BLK_CELL + 2 * gap;
        int alpha = Math.round(255 * fa);
        for (int i = 0; i < 9; i++) {
            float cx = x0 + (i % 3) * (BLK_CELL + gap), cy = top + (i / 3) * (BLK_CELL + gap);
            boolean preview = i == blkSel && focusKey == BLK_KEY && M7BlockOverlay.resolveBlockId(blkIn.value.trim()) != null;
            String id = preview ? blkIn.value.trim() : blkId(i);
            if (!BlockTiles.draw(g, id, Math.round(cx), Math.round(cy), BLK_CELL, alpha)) {
                rect(g, cx, cy, cx + BLK_CELL, cy + BLK_CELL, 3, a(T.field));
                textC(g, "?", cx + BLK_CELL / 2f, cy + BLK_CELL / 2f, a(T.red), Font.R10);
            }
            if (i != blkSel && overBody(cx, cy, BLK_CELL, BLK_CELL)) rect(g, cx, cy, cx + BLK_CELL, cy + BLK_CELL, 0, a(0x2EFFFFFF));
            final int idx = i;
            bodyHit(cx, cy, BLK_CELL, BLK_CELL, () -> blkSelect(idx), () -> {
                blkSet(idx, null);
                showToast("Slot " + (idx + 1) + " reset to default");
            }, CursorTypes.POINTING_HAND, "blk" + i);
        }
        SmoothShapes.stroke(g, x0 - 1, top - 1, x0 + grid + 1, top + grid + 1, 3, 1f, a(T.line));
        if (blkSel >= 0) {
            float cx = x0 + (blkSel % 3) * (BLK_CELL + gap), cy = top + (blkSel / 3) * (BLK_CELL + gap);
            SmoothShapes.stroke(g, cx - 1.5f, cy - 1.5f, cx + BLK_CELL + 1.5f, cy + BLK_CELL + 1.5f, 4, 2f, a(accent));
        }

        boolean stack = blocksStacked();
        float rdX = stack ? x0 + grid + 16 : x0, ry = stack ? top - 2 : top + grid + 12;
        float rdW = stack ? bodyRight - 12 - rdX : grid;
        x0 = rdX;
        grid = rdW;
        if (blkSel < 0) {
            List<String> hint = new ArrayList<>(wrapText("Click a block to change it", grid, Font.R9));
            hint.addAll(wrapText("Right-click resets it", grid, Font.R9));
            for (int i = 0; i < hint.size(); i++) text(g, hint.get(i), x0, ry + 6 + i * 12, a(i < hint.size() - 1 ? T.muted : T.faint), Font.R9);
        } else {
            text(g, "Slot " + (blkSel + 1), x0, ry + 6, a(T.muted), Font.R9);
            List<String> nm = wrapText(BlockTiles.name(blkId(blkSel)), grid, Font.R10);
            for (int i = 0; i < Math.min(2, nm.size()); i++) {
                String l = i == 1 && nm.size() > 2 ? UiText.ellipsize(String.join(" ", nm.subList(1, nm.size())), grid, Font.R10) : nm.get(i);
                text(g, l, x0, ry + 20 + i * 12, a(T.text), Font.R10);
            }
            final int sel = blkSel;
            float pw = UiText.width("Reset Slot", Font.R10) + 20;
            pill(g, "blk-reset", "Reset Slot", x0 + pw, ry + 54, () -> {
                blkSet(sel, null);
                showToast("Slot " + (sel + 1) + " reset to default");
            }, false, accent);
        }

        float gx = bodyLeft + 12, gw = 3 * BLK_CELL + 4;
        float rx = stack ? gx : gx + gw + 18, rw = bodyRight - 12 - rx;
        float rtop = stack ? top + gw + 16 : top;
        drawField(g, BLK_KEY, blkIn, rx, rtop, rw, 20, blkSel < 0 ? "Pick a slot, then search" : "Search blocks", false, false);
        float ly = rtop + 26, lh = BLK_ROWS * BLK_ROW;
        rect(g, rx, ly, rx + rw, ly + lh, 7, a(T.field));
        List<BlockTiles.Entry> m = blkMatches();
        float max = Math.max(0, m.size() * BLK_ROW - lh);
        blkScroll = Math.max(0, Math.min(max, blkScroll));
        blkListRect = new float[]{rx, ly, rw, lh};
        if (m.isEmpty()) {
            text(g, "No blocks match", rx + 10, ly + 12, a(T.faint), Font.R10);
            return;
        }
        Block cur = blkSel >= 0 ? M7BlockOverlay.resolveBlockId(blkId(blkSel)) : null;
        g.enableScissor(Math.round(rx), Math.round(Math.max(ly, bodyTop)), Math.round(rx + rw), Math.round(Math.min(ly + lh, bodyBottom)));
        int first = (int) (blkScroll / BLK_ROW);
        for (int k = first; k < Math.min(m.size(), first + BLK_ROWS + 1); k++) {
            BlockTiles.Entry e = m.get(k);
            float iy = ly + k * BLK_ROW - blkScroll;
            float hy0 = Math.max(iy, ly), hy1 = Math.min(iy + BLK_ROW, ly + lh);
            boolean hov = hy1 > hy0 && overBody(rx, hy0, rw, hy1 - hy0);
            if (hov) rect(g, rx + 3, iy + 1, rx + rw - 3, iy + BLK_ROW - 1, 5, a(T.hover));
            BlockTiles.draw(g, e.id(), Math.round(rx + 7), Math.round(iy + 2), 14, alpha);
            boolean isCur = cur != null && M7BlockOverlay.resolveBlockId(e.id()) == cur;
            text(g, UiText.ellipsize(e.name(), rw - 46, Font.R10), rx + 28, iy + BLK_ROW / 2f, a(isCur || hov ? T.text : T.text2), Font.R10);
            if (isCur) Icons.check(g, rx + rw - 13, iy + BLK_ROW / 2f, 9, a(accent));
            if (hy1 > hy0) {
                bodyHit(rx, hy0, rw, hy1 - hy0, () -> {
                    if (blkSel < 0) { showToast("Pick a slot first"); return; }
                    blkSet(blkSel, e.id());
                }, null, CursorTypes.POINTING_HAND, "blkrow" + k);
            }
        }
        g.disableScissor();
        if (max > 0) {
            float th = Math.max(16, lh * lh / (m.size() * BLK_ROW));
            float ty = ly + 2 + (lh - 4 - th) * (blkScroll / max);
            rect(g, rx + rw - 4, ty, rx + rw - 2, ty + th, 1, a(T.line));
        }
    }

    private static final Object COS_KEY = new Object();
    private TextInput cosIn;

    private TextInput cosInput() {
        if (cosIn == null) cosIn = new TextInput(DataStore.settings.cosmeticNameText, 256, false);
        else if (focusKey != COS_KEY && !cosIn.value.equals(DataStore.settings.cosmeticNameText)) cosIn.set(DataStore.settings.cosmeticNameText);
        return cosIn;
    }

    private int[] mapImageFit(MapImageLoader.ImageData d) {
        float k = Math.min((bodyRight - bodyLeft - 24) / d.w(), 64f / d.h());
        return new int[] { Math.max(1, Math.round(d.w() * k)), Math.max(1, Math.round(d.h() * k)) };
    }

    private float mapImageHeight() {
        MapImageLoader.ImageData d = MapImageLoader.getImage(DataStore.settings.mapImageSelection);
        return d == null ? ROW : 8 + mapImageFit(d)[1] + 8 + 12 + 8;
    }

    private void drawMapImage(GuiGraphicsExtractor g, float y) {
        String name = DataStore.settings.mapImageSelection;
        float x0 = bodyLeft + 12;
        MapImageLoader.ImageData d = MapImageLoader.getImage(name);
        if (d == null) {
            boolean bad = MapImageLoader.failed(name);
            text(g, bad ? "Not a supported image" : "-", x0, y + ROW / 2f, a(bad ? T.red : T.muted), Font.R9);
            return;
        }
        int[] fit = mapImageFit(d);
        int ix = Math.round(x0), iy = Math.round(y + 8), iw = fit[0], ih = fit[1];
        rect(g, ix, iy, ix + iw, iy + ih, 0, a(T.field));
        int alpha = Math.round(Math.max(0, Math.min(255, DataStore.settings.mapImageAlpha)) * fa);
        g.blit(RenderPipelines.GUI_TEXTURED, d.id(), ix, iy, 0f, 0f, iw, ih, iw, ih, (alpha << 24) | 0xFFFFFF);
        SmoothShapes.stroke(g, ix - 1, iy - 1, ix + iw + 1, iy + ih + 1, 0, 1f, a(T.line));
        text(g, d.w() + " x " + d.h() + " px", x0, iy + ih + 8 + 6, a(T.muted), Font.R9);
    }

    private float cosmeticHeight() {
        int presets = DataStore.settings.cosmeticNamePresets.size();
        return 34 + 30 + 24 + 30 + 74 + (presets == 0 ? 22 : presets * 22) + 10;
    }

    private final Model.Color[] cosStops = new Model.Color[CosmeticStyle.MAX_STOPS];
    private static final int[] COS_NEW_STOPS = {0x90E0EF, 0x2234A8, 0xFF79C6, 0xFFC371};
    private String cosPrevSrc;
    private FormattedCharSequence cosPrevSeq;

    private Model.Color cosStop(int k) {
        if (cosStops[k] == null) cosStops[k] = new Model.Color("Color " + (k + 1), s -> {
            CosmeticStyle.Simple p = CosmeticStyle.parse(s.cosmeticNameText);
            return 0xFF000000 | (p == null || p.stops() == null || k >= p.stops().length ? COS_NEW_STOPS[k] : p.stops()[k]);
        }, (s, v) -> {
            CosmeticStyle.Simple p = CosmeticStyle.parse(s.cosmeticNameText);
            if (p == null || p.stops() == null || k >= p.stops().length) return;
            int[] st = p.stops().clone();
            st[k] = v & 0xFFFFFF;
            s.cosmeticNameText = CosmeticStyle.compose(new CosmeticStyle.Simple(p.anim(), p.formats(), st, p.text()));
        }, false);
        return cosStops[k];
    }

    private void cosSet(TextInput in, String v) {
        DataStore.settings.cosmeticNameText = v;
        in.set(v);
        markDirty();
    }

    private String cosText(CosmeticStyle.Simple p) {
        return p.text().isBlank() ? Minecraft.getInstance().getUser().getName() : p.text();
    }

    private void cosStopEdit(TextInput in, int remove) {
        CosmeticStyle.Simple p = CosmeticStyle.parse(in.value);
        if (p == null) return;
        int n = p.stops() == null ? 0 : p.stops().length;
        int[] st;
        if (remove >= 0) {
            if (remove >= n) return;
            st = new int[n - 1];
            for (int i = 0, j = 0; i < n; i++) if (i != remove) st[j++] = p.stops()[i];
            if (st.length == 0) st = null;
        } else if (n == 0) {
            st = new int[]{COS_NEW_STOPS[0], COS_NEW_STOPS[1]};
        } else {
            if (n >= CosmeticStyle.MAX_STOPS) return;
            st = java.util.Arrays.copyOf(p.stops(), n + 1);
            st[n] = COS_NEW_STOPS[n];
        }
        cosSet(in, CosmeticStyle.compose(new CosmeticStyle.Simple(p.anim(), p.formats(), st, cosText(p))));
    }

    private void cosLook(TextInput in, int[] stops) {
        CosmeticStyle.Simple p = CosmeticStyle.parse(in.value);
        if (p == null) { showToast("Custom codes | clear the name to use a look"); return; }
        cosSet(in, CosmeticStyle.compose(new CosmeticStyle.Simple(p.anim(), p.formats(), stops.clone(), cosText(p))));
    }

    private float drawCosmeticStyle(GuiGraphicsExtractor g, TextInput in, float x0, float x1, float ry, int accent) {
        CosmeticStyle.Simple sp = CosmeticStyle.parse(in.value);
        text(g, "Colors", x0 + 2, ry, a(T.text), Font.R10);
        float sx = x0 + 60;
        if (sp == null) {
            text(g, "Custom codes | edit as text", sx, ry, a(T.faint), Font.R10);
        } else {
            int n = sp.stops() == null ? 0 : sp.stops().length;
            for (int k = 0; k < n; k++) {
                float scx = sx + 8 + k * 22;
                Model.Color col = cosStop(k);
                boolean hov = overBody(scx - 11, ry - 11, 22, 22);
                SmoothShapes.disc(g, scx, ry, 8, a(0xFF000000 | sp.stops()[k]));
                SmoothShapes.ring(g, scx, ry, 7.4f, 8.4f, a(hov ? Theme.alpha(accent, 0.9f) : T.line));
                final int idx = k;
                final float ay = ry;
                bodyHit(scx - 11, ry - 11, 22, 22, () -> openColor(col, x1 + 18, ay), () -> cosStopEdit(in, idx), CursorTypes.POINTING_HAND, col);
                if (hov && colorOpt == null) tip(col, hex(sp.stops()[k], false) + " | right-click removes", scx - 8, ry + 12);
            }
            if (n < CosmeticStyle.MAX_STOPS) {
                float pcx = sx + 8 + n * 22;
                boolean hov = overBody(pcx - 11, ry - 11, 22, 22);
                SmoothShapes.ring(g, pcx, ry, 7.4f, 8.4f, a(hov ? Theme.alpha(accent, 0.9f) : T.line));
                Icons.plus(g, pcx, ry, 7, a(hov ? T.text : T.muted), 1.4f);
                bodyHit(pcx - 11, ry - 11, 22, 22, () -> cosStopEdit(in, -1), null, CursorTypes.POINTING_HAND, "cos-add");
                if (hov && colorOpt == null) tip("cos-add", n == 0 ? "Add a gradient" : "Add a color", pcx - 8, ry + 12);
            }
        }

        ry += 24;
        text(g, "Style", x0 + 2, ry, a(T.text), Font.R10);
        int cur = CosmeticStyle.anim(in.value);
        float ax = sx;
        for (int k = 0; k < CosmeticStyle.NAMES.length; k++) {
            String lbl = CosmeticStyle.NAMES[k];
            float w = UiText.width(lbl, Font.R10) + 20;
            boolean sel = cur == k, hov = overBody(ax, ry - 9, w, 18);
            float hv = a("cos-anim" + k, hov ? 1f : 0f, 18f);
            rect(g, ax, ry - 9, ax + w, ry + 9, 9, a(sel ? Theme.alpha(accent, 0.55f) : Theme.mix(T.field, Theme.alpha(accent, 0.28f), hv)));
            text(g, lbl, ax + 10, ry, a(T.text), Font.R10);
            final int kk = k;
            bodyHit(ax, ry - 9, w, 18, () -> cosSet(in, CosmeticStyle.withAnim(in.value, kk)), null, CursorTypes.POINTING_HAND, "cos-anim" + k);
            ax += w + 6;
        }
        if (cur == CosmeticStyle.WAVE && (sp == null || sp.stops() == null || sp.stops().length < 2)) {
            text(g, "Wave needs 2 or more colors", ax + 4, ry, a(T.faint), Font.R9);
        }

        ry += 24;
        text(g, "Looks", x0 + 2, ry, a(T.text), Font.R10);
        float lx = sx, lw = 30, lh = 14;
        for (int k = 0; k < CosmeticStyle.LOOKS.length; k++) {
            CosmeticStyle.Look lk = CosmeticStyle.LOOKS[k];
            if (lx + lw > x1) break;
            int[] st = lk.stops();
            for (int j = 0; j < st.length - 1; j++) {
                float a0 = lx + lw * j / (st.length - 1), a1 = lx + lw * (j + 1) / (st.length - 1) + (j < st.length - 2 ? 0.5f : 0);
                float rl = j == 0 ? 5 : 0, rr = j == st.length - 2 ? 5 : 0;
                SmoothShapes.rect(g, a0, ry - lh / 2, a1, ry + lh / 2, rl, rr, rr, rl, a(0xFF000000 | st[j]), a(0xFF000000 | st[j + 1]), true, 0f);
            }
            boolean hov = overBody(lx, ry - lh / 2, lw, lh);
            if (hov) SmoothShapes.stroke(g, lx - 1, ry - lh / 2 - 1, lx + lw + 1, ry + lh / 2 + 1, 6, 1f, a(T.text));
            bodyHit(lx, ry - lh / 2, lw, lh, () -> cosLook(in, lk.stops()), null, CursorTypes.POINTING_HAND, "cos-look" + k);
            if (hov && colorOpt == null) tip("cos-look" + k, lk.name(), lx, ry + 12);
            lx += lw + 6;
        }
        return ry;
    }

    private void drawCosmetic(GuiGraphicsExtractor g, float y, int accent) {
        float x0 = bodyLeft + 10, x1 = bodyRight - 10;
        Settings s = DataStore.settings;
        TextInput in = cosInput();
        text(g, "Name", x0 + 2, y + 12, a(T.text), Font.R10);
        drawField(g, COS_KEY, in, x0 + 60, y + 3, x1 - x0 - 60, 20, "&l&#90e0ef,&#2234a822yrs", false, false);
        float py = y + 34;
        rect(g, x0, py, x1, py + 24, 7, a(0xFF18181B));
        boolean clean = NameFilter.isClean(in.value);
        if (!clean) {
            text(g, "Blocked | this name is not allowed", x0 + 10, py + 12, a(T.red), Font.R10);
        } else if (in.value.isEmpty()) {
            text(g, "Preview", x0 + 10, py + 12, a(0xFF77777C), Font.R10);
        } else {
            if (!in.value.equals(cosPrevSrc)) {
                cosPrevSrc = in.value;
                CosmeticStyle.Animated an = CosmeticStyle.animated(in.value);
                cosPrevSeq = an == null ? null : an.sequence(Style.EMPTY);
            }
            var pose = g.pose();
            g.enableScissor(Math.round(x0 + 4), Math.round(Math.max(py, bodyTop)), Math.round(x1 - 4), Math.round(Math.min(py + 24, bodyBottom)));
            pose.pushMatrix();
            pose.translate(x0 + 10, py + 4);
            pose.scale(2f, 2f);
            if (cosPrevSeq != null) g.text(Minecraft.getInstance().font, cosPrevSeq, 0, 0, 0xFFFFFFFF, true);
            else g.text(Minecraft.getInstance().font, CosmeticTextReplacer.buildComponent(in.value), 0, 0, 0xFFFFFFFF, true);
            pose.popMatrix();
            g.disableScissor();
        }
        float cy = py + 24 + 15;
        String[] codes = {"0", "1", "2", "3", "4", "5", "6", "7", "8", "9", "a", "b", "c", "d", "e", "f", "l", "o", "n", "m", "r"};
        int[] mc = {0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA, 0x555555, 0x5555FF,
                0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF};
        float cx = x0;
        float chip = Math.min(16, (x1 - x0 - 20 * 3) / 21f);
        for (int i = 0; i < codes.length; i++) {
            boolean color = i < 16;
            int bg = color ? 0xFF000000 | mc[i] : (T.light ? 0xFF55555A : 0xFF3A3A40);
            boolean hov = overBody(cx, cy - chip / 2, chip, chip);
            rect(g, cx, cy - chip / 2, cx + chip, cy + chip / 2, 4, a(bg));
            if (hov) SmoothShapes.stroke(g, cx - 1, cy - chip / 2 - 1, cx + chip + 1, cy + chip / 2 + 1, 5, 1f, a(T.text));
            if (!color) textC(g, codes[i], cx + chip / 2, cy, a(0xFFFFFFFF), Font.SB10);
            final String code = "&" + codes[i];
            bodyHit(cx, cy - chip / 2, chip, chip, () -> {
                focusKey = COS_KEY;
                in.insert(code);
                liveUpdate(COS_KEY);
            }, null, CursorTypes.POINTING_HAND, "code" + i);
            if (hov) tip("code" + i, code + " inserts " + (color ? "a color" : codes[i].equals("l") ? "bold" : codes[i].equals("o") ? "italic" : codes[i].equals("n") ? "underline" : codes[i].equals("m") ? "strikethrough" : "a reset"), cx, cy + 12);
            cx += chip + 3;
        }
        float by = drawCosmeticStyle(g, in, x0, x1, cy + 26, accent) + 26;
        float bx = x0;
        bx += pill(g, "cos-save", "Save Current", bx + UiText.width("Save Current", Font.R10) + 20, by, () -> {
            String cur = in.value;
            if (cur.isBlank()) { showToast("Type a name first"); return; }
            if (!NameFilter.isClean(cur)) { showToast("That name is blocked"); return; }
            if (s.cosmeticNamePresets.contains(cur)) { showToast("Already saved"); return; }
            s.cosmeticNamePresets.add(cur);
            markDirty();
            showToast("Saved");
        }, false, accent) + 6;
        bx += pill(g, "cos-random", "Random", bx + UiText.width("Random", Font.R10) + 20, by, () -> {
            if (s.cosmeticNamePresets.isEmpty()) { showToast("Save a name first"); return; }
            String p = s.cosmeticNamePresets.get(new Random().nextInt(s.cosmeticNamePresets.size()));
            s.cosmeticNameText = p; in.set(p); markDirty();
        }, false, accent) + 6;
        pill(g, "cos-clear", "Clear", bx + UiText.width("Clear", Font.R10) + 20, by, () -> {
            s.cosmeticNameText = ""; in.set(""); markDirty();
        }, false, accent);
        float ly = by + 18;
        text(g, "Saved Names", x0 + 2, ly + 4, a(T.muted), Font.R9);
        ly += 12;
        if (s.cosmeticNamePresets.isEmpty()) {
            text(g, "Nothing saved yet", x0 + 2, ly + 10, a(T.faint), Font.R10);
            return;
        }
        for (int i = 0; i < s.cosmeticNamePresets.size(); i++) {
            String p = s.cosmeticNamePresets.get(i);
            boolean hov = overBody(x0, ly, x1 - x0, 20);
            if (hov) rect(g, x0, ly, x1, ly + 20, 6, a(T.hover));
            if (NameFilter.isClean(p)) {
                var pose = g.pose();
                pose.pushMatrix();
                pose.translate(x0 + 6, ly + 6);
                g.text(Minecraft.getInstance().font, CosmeticTextReplacer.buildComponent(p), 0, 0, 0xFFFFFFFF, true);
                pose.popMatrix();
            }
            textR(g, UiText.ellipsize(p, (x1 - x0) * 0.55f, Font.R9), x1 - 26, ly + 10, a(T.faint), Font.R9);
            final int idx = i;
            bodyHit(x0, ly, x1 - x0 - 24, 20, () -> { s.cosmeticNameText = p; in.set(p); markDirty(); }, null, CursorTypes.POINTING_HAND, "preset" + i);
            float rx = x1 - 10, rcy = ly + 10;
            boolean rh = overBody(rx - 8, rcy - 8, 16, 16);
            Icons.cross(g, rx, rcy, 8, a(rh ? T.red : T.faint), 1.4f);
            bodyHit(rx - 8, rcy - 8, 16, 16, () -> { s.cosmeticNamePresets.remove(idx); markDirty(); }, null, CursorTypes.POINTING_HAND, "rmp" + i);
            ly += 22;
        }
    }

    private float drawSearch(GuiGraphicsExtractor g, float y) {
        String q = search.value.toLowerCase(Locale.ROOT).trim();
        int n = 0;
        for (int ci = 0; ci < cats.size(); ci++) {
            Category c = cats.get(ci);
            for (Group gr : c.groups()) {
                List<Feature> keep = new ArrayList<>();
                boolean groupHit = gr.title().toLowerCase(Locale.ROOT).contains(q);
                for (Feature f : gr.features()) if (groupHit || matches(f, q)) keep.add(f);
                if (keep.isEmpty()) continue;
                n += keep.size();
                text(g, c.name() + "  ›  " + gr.title(), bodyLeft + 4, y + 13, a(T.accent(c.accent())), Font.SB10);
                y += 22;
                String[] subs = new String[keep.size()];
                float total = 0;
                for (int i = 0; i < keep.size(); i++) {
                    subs[i] = groupHit ? null : matchedOpts(keep.get(i), q);
                    total += subs[i] != null ? ROW + 8 : ROW;
                }
                groupBox(g, y, y + total);
                for (int i = 0; i < keep.size(); i++) {
                    float rh = subs[i] != null ? ROW + 8 : ROW;
                    drawFeatureRow(g, keep.get(i), c, y, i > 0, rh, subs[i]);
                    y += rh;
                }
                y += 4;
            }
        }
        List<Feature> files = new ArrayList<>();
        for (Feature f : FILE_ROWS) if (matches(f, q)) files.add(f);
        if (!files.isEmpty()) {
            n += files.size();
            text(g, "System22  ›  Settings File", bodyLeft + 4, y + 13, a(T.accent(cats.get(currentCat()).accent())), Font.SB10);
            y += 22;
            groupBox(g, y, y + files.size() * ROW);
            for (int i = 0; i < files.size(); i++) {
                drawFeatureRow(g, files.get(i), cats.get(currentCat()), y, i > 0);
                y += ROW;
            }
            y += 4;
        }
        if (n == 0) {
            String q0 = UiText.ellipsize(search.value, bodyRight - bodyLeft - 24 - UiText.width("No results for \"\"", Font.R10), Font.R10);
            textC(g, "No results for \"" + q0 + "\"", (bodyLeft + bodyRight) / 2f, y + 60, a(T.muted), Font.R10);
            y += 90;
        }
        return y + 8;
    }

    private String matchedOpts(Feature f, String q) {
        if (f.name.toLowerCase(Locale.ROOT).contains(q) || f.desc.toLowerCase(Locale.ROOT).contains(q)) return null;
        List<String> hits = new ArrayList<>();
        for (Section s : f.sections) {
            if (s.title() != null && s.title().toLowerCase(Locale.ROOT).contains(q)) hits.add(s.title());
            for (Opt o : s.opts()) if (!o.label.isEmpty() && o.label.toLowerCase(Locale.ROOT).contains(q) && !hits.contains(o.label)) hits.add(o.label);
        }
        return hits.isEmpty() ? null : String.join(" | ", hits);
    }

    private boolean matches(Feature f, String q) {
        if (f.name.toLowerCase(Locale.ROOT).contains(q) || f.desc.toLowerCase(Locale.ROOT).contains(q)) return true;
        for (Section s : f.sections) {
            if (s.title() != null && s.title().toLowerCase(Locale.ROOT).contains(q)) return true;
            for (Opt o : s.opts()) if (!o.label.isEmpty() && o.label.toLowerCase(Locale.ROOT).contains(q)) return true;
        }
        return false;
    }

    private static void openConfigDir() {
        Blaze3D.openPath(FabricLoader.getInstance().getConfigDir().resolve("System22"));
    }

    private static void openSoundsDir() {
        Blaze3D.openPath(SoundUtil.soundsDir());
    }

    private static Feature fileRow(String name, String desc, Runnable open) {
        Feature f = new Feature(name, desc);
        f.actionLabel = "Open";
        f.action = open;
        return f;
    }

    private static final List<Feature> FILE_ROWS = List.of(
        fileRow("Config Folder", "Folder with your System22 settings file", SettingsScreen::openConfigDir),
        fileRow("Sounds Folder", "OGG, MP3, MP4 and M4A files here show up in every sound picker", SettingsScreen::openSoundsDir));

    private float drawAbout(GuiGraphicsExtractor g, float y) {
        float cx = (bodyLeft + bodyRight) / 2f;
        y += 10;
        conic(g, cx, y + 20, 20);
        textC(g, "22", cx, y + 20 + Font.SB16.scale / 2f, 0xFF0B0B0B, Font.SB16);
        textC(g, "System22", cx, y + 58, a(T.text), Font.SB16);
        y += 94 + subtitle(g, "Quality of life and dungeon features for Hypixel SkyBlock", cx, y + 75);
        String wl = Whitelist.getTokenB64() != null ? "Active" : Whitelist.isDenied() ? "Not whitelisted" : "Checking";
        String[][] rows = {
                {"Version", System22.MOD_VERSION},
                {"Minecraft", System22.MC_VERSION + " | Fabric"},
                {"Whitelist", Whitelist.isDev() ? wl + " | Developer" : wl},
                {"Features On", onCountAll() + " of " + cats.stream().mapToInt(this::featureCount).sum()}};
        groupBox(g, y, y + (rows.length + 1) * ROW);
        for (int i = 0; i < rows.length; i++) {
            if (i > 0) separator(g, y);
            text(g, rows[i][0], bodyLeft + 12, y + ROW / 2f, a(T.text), Font.R10);
            textR(g, rows[i][1], bodyRight - 12, y + ROW / 2f, a(T.muted), Font.R10);
            y += ROW;
        }
        int accent = acc();
        separator(g, y);
        text(g, "Changelog", bodyLeft + 12, y + ROW / 2f, a(T.text), Font.R10);
        pill(g, "changelog", "View", bodyRight - 10, y + ROW / 2f, () -> go(new Page("changelog", currentCat(), null)), false, accent);
        y += ROW + 4;
        y = groupHeader(g, "Settings File", y);
        groupBox(g, y, y + ROW * 3);
        text(g, "Config Folder", bodyLeft + 12, y + ROW / 2f, a(T.text), Font.R10);
        pill(g, "cfg", "Open", bodyRight - 10, y + ROW / 2f, SettingsScreen::openConfigDir, false, accent);
        y += ROW;
        separator(g, y);
        text(g, "Sounds Folder", bodyLeft + 12, y + ROW / 2f, a(T.text), Font.R10);
        pill(g, "sounds", "Open", bodyRight - 10, y + ROW / 2f, SettingsScreen::openSoundsDir, false, accent);
        y += ROW;
        separator(g, y);
        text(g, resetArmed ? "Click again to reset every setting" : "Reset Every Setting", bodyLeft + 12, y + ROW / 2f, a(resetArmed ? T.red : T.text), Font.R10);
        dangerPill(g, "resetall", resetArmed ? "Confirm Reset" : "Reset All", bodyRight - 10, y + ROW / 2f, resetArmed, () -> {
            if (!resetArmed) { resetArmed = true; return; }
            resetAll();
            resetArmed = false;
            showToast("Every setting is back to default");
        });
        y += ROW + 4;
        for (String l : wrapText("Your window size, appearance and tracker data are kept", bodyRight - bodyLeft - 8, Font.R9)) {
            text(g, l, bodyLeft + 4, y + 8, a(T.faint), Font.R9);
            y += 12;
        }
        return y + 12;
    }

    private void dangerPill(GuiGraphicsExtractor g, Object key, String label, float right, float cy, boolean armed, Runnable click) {
        float w = UiText.width(label, Font.R10) + 20, x = right - w;
        boolean hov = overBody(x, cy - 9, w, 18);
        int bg = armed ? T.red : hov ? Theme.alpha(T.red, 0.2f) : T.field;
        rect(g, x, cy - 9, right, cy + 9, 9, a(bg));
        text(g, label, x + 10, cy, a(armed ? 0xFFFFFFFF : T.red), Font.R10);
        bodyHit(x, cy - 9, w, 18, click, null, CursorTypes.POINTING_HAND, key);
    }

    private static final Set<String> KEEP = Set.of("devMode", "firstInstall", "activeTab", "timeFormatAmPm", "guiFullscreen",
            "guiW", "guiH", "guiX", "guiY", "uiTheme", "uiAutoMode", "uiLightAt", "uiDarkAt", "uiGlass", "uiAccent", "uiIconSize", "tracker", "croesusTracker", "trackerTab", "trackerFloorIdx", "trackerPartySize", "trackerTickMode", "legitSaved", "legitOff",
            "kickList", "kickListAdded", "cosmeticNamePresets", "partyFinderJoinMessageStats");

    private void resetAll() {
        Settings fresh = new Settings();
        for (Field f : Settings.class.getDeclaredFields()) {
            int mod = f.getModifiers();
            if (Modifier.isStatic(mod) || Modifier.isFinal(mod) || KEEP.contains(f.getName())) continue;
            try {
                f.setAccessible(true);
                f.set(DataStore.settings, f.get(fresh));
            } catch (Exception e) {
                ErrorReport.send("E1901", "Reset All Settings", e);
            }
        }
        LegitToggle.keepDefaults(DataStore.settings);
        LegitToggle.enforce(DataStore.settings);
        inputs.clear();
        cosIn = null;
        CompactTabList.reset();
        CosmeticNameRegistry.invalidate();
        FluidColors.onChange();
        M7BlockOverlay.onBlocksChanged();
        markDirty();
    }

    private boolean sideBySide(String label, String desc, float ctrlW) {
        float tw = Math.max(UiText.width(label, Font.R10), UiText.width(desc, Font.R9));
        return 12 + tw + 16 + ctrlW + 12 <= bodyRight - bodyLeft;
    }

    private void rowText(GuiGraphicsExtractor g, String label, String desc, float y, float cy, boolean side, float ctrlW) {
        float max = bodyRight - bodyLeft - 24 - (side ? ctrlW + 16 : 0);
        float ty = side ? cy : y + 19;
        text(g, UiText.ellipsize(label, max, Font.R10), bodyLeft + 12, ty - 6, a(T.text), Font.R10);
        text(g, UiText.ellipsize(desc, max, Font.R9), bodyLeft + 12, ty + 7, a(T.muted), Font.R9);
    }

    private float drawAppearance(GuiGraphicsExtractor g, float y) {
        Settings s = DataStore.settings;
        y += 6;
        float thumbsW = 3 * 50 - 6;
        boolean auto = s.uiTheme == Theme.MODE_AUTO;
        String l1 = "Mode", d1 = "Auto changes with the time of day";
        if (auto) {
            int[] sched = Theme.schedule();
            d1 = Theme.autoLight() ? "Light until " + clock(sched[1]) : "Dark until " + clock(sched[0]);
            if (s.uiAutoMode == Theme.AUTO_SUN && !SunTimes.located()) d1 += " | Sunset times need a connection";
        }
        String l2 = "Window Glass", d2 = "How much of the game shows through";
        boolean side1 = sideBySide(l1, d1, thumbsW), side2 = sideBySide(l2, d2, thumbsW);
        float h1 = side1 ? 58 : 90, h2 = side2 ? 58 : 90;
        float hAuto = !auto ? 0 : s.uiAutoMode == Theme.AUTO_CUSTOM ? 3 * ROW : ROW;
        groupBox(g, y, y + h1 + hAuto + h2);

        rowText(g, l1, d1, y, y + h1 / 2f, side1, thumbsW);
        String[] modes = {"Auto", "Light", "Dark"};
        int[] modeIdx = {Theme.MODE_AUTO, Theme.MODE_LIGHT, Theme.MODE_DARK};
        float tx = side1 ? bodyRight - 12 - thumbsW : bodyLeft + 12, ty = side1 ? y + 8 : y + 40;
        for (int i = 0; i < 3; i++) {
            final int m = modeIdx[i];
            thumb(g, "mode" + i, tx + i * 50, ty, modes[i], s.uiTheme == m, i == 0 ? 2 : i == 1 ? 1 : 0, -1, () -> { s.uiTheme = m; Theme.refreshAuto(); markDirty(); });
        }
        y += h1;
        if (auto) {
            for (Choice ch : s.uiAutoMode == Theme.AUTO_CUSTOM ? List.of(autoMode, lightAt, darkAt) : List.of(autoMode)) {
                separator(g, y);
                text(g, ch.label, bodyLeft + 12, y + ROW / 2f, a(T.text), Font.R10);
                drawChoice(g, ch, bodyRight - 10, y + ROW / 2f, acc());
                y += ROW;
            }
        }
        separator(g, y);
        rowText(g, l2, d2, y, y + h2 / 2f, side2, thumbsW);
        String[] glass = {"Liquid", "Tinted", "Solid"};
        tx = side2 ? bodyRight - 12 - thumbsW : bodyLeft + 12;
        ty = side2 ? y + 8 : y + 40;
        for (int i = 0; i < 3; i++) {
            final int gi = i;
            thumb(g, "glass" + i, tx + i * 50, ty, glass[i], s.uiGlass == i, T.light ? 1 : 0, i, () -> { s.uiGlass = gi; markDirty(); });
        }
        y += h2 + 4;

        y = groupHeader(g, "Theme", y);
        float dotsW = 6 * 19 + 16;
        String l3 = "Accent Color", d3 = "Multicolor gives each category its own";
        boolean side3 = sideBySide(l3, d3, dotsW);
        float h3 = side3 ? 38 : 64;
        groupBox(g, y, y + h3);
        rowText(g, l3, d3, y, y + 19, side3, dotsW);
        float dx = side3 ? bodyRight - 12 - dotsW + 8 : bodyLeft + 12 + 8;
        float dcy = side3 ? y + 14 : y + 48;
        for (int i = 0; i < 7; i++) {
            float cx = dx + i * 19, cy = dcy;
            boolean sel = s.uiAccent == i;
            boolean hov = overBody(cx - 8, cy - 8, 16, 16);
            if (sel) SmoothShapes.ring(g, cx, cy, 8.4f, 10f, a(i == 0 ? T.text2 : T.accentChoice(i)));
            if (i == 0) conic(g, cx, cy, 6.5f);
            else SmoothShapes.disc(g, cx, cy, 6.5f, a(T.accentChoice(i)));
            if (hov && !sel) SmoothShapes.ring(g, cx, cy, 8.4f, 9.2f, a(T.line));
            final int ai = i;
            bodyHit(cx - 9, cy - 9, 18, 18, () -> { s.uiAccent = ai; markDirty(); }, null, CursorTypes.POINTING_HAND, "acc" + i);
            if (hov) tip("acc" + i, Theme.ACCENT_NAMES[i], cx - 12, cy + 12);
        }
        String an = Theme.ACCENT_NAMES[s.uiAccent];
        if (side3) textR(g, an, bodyRight - 12, y + 29, a(T.muted), Font.R9);
        else text(g, an, dx + 6 * 19 + 16, dcy, a(T.muted), Font.R9);
        y += h3 + 4;
        y = groupHeader(g, "Sidebar", y);
        groupBox(g, y, y + ROW);
        text(g, "Icon Size", bodyLeft + 12, y + ROW / 2f, a(T.text), Font.R10);
        drawChoice(g, iconSize, bodyRight - 10, y + ROW / 2f, acc());
        y += ROW + 4;
        return y + 10;
    }

    private final Choice autoMode = new Choice("Schedule", () -> List.of("Sunset to Sunrise", "Custom Schedule"),
            s -> s.uiAutoMode, (s, i) -> { s.uiAutoMode = i; Theme.refreshAuto(); });
    private final Choice lightAt = new Choice("Light Appearance", this::halfHours, s -> s.uiLightAt, (s, i) -> { s.uiLightAt = i; Theme.refreshAuto(); });
    private final Choice darkAt = new Choice("Dark Appearance", this::halfHours, s -> s.uiDarkAt, (s, i) -> { s.uiDarkAt = i; Theme.refreshAuto(); });

    private List<String> halfHours() {
        List<String> out = new ArrayList<>(48);
        for (int i = 0; i < 48; i++) out.add(clock(i * 30));
        return out;
    }

    private final Choice iconSize = new Choice("Icon Size", () -> List.of("Small", "Medium", "Large"),
            s -> s.uiIconSize, (s, i) -> s.uiIconSize = i);

    private void thumb(GuiGraphicsExtractor g, String key, float x, float y, String label, boolean sel, int look, int glass, Runnable click) {
        float w = 44, h = 28;
        boolean hov = overBody(x, y, w, h + 14);
        float sv = a("thumb:" + key, sel ? 1f : 0f, 18f);
        SmoothShapes.gradient(g, x, y, x + w, y + h, 6, a(0xFF3A6FB0), a(0xFFC06A3A), true);
        rect(g, x, y, x + w, y + h, 6, a(0x337A4FB8));
        float mx0 = x + 5, my0 = y + 5, mx1 = x + w - 5, my1 = y + h;
        if (glass >= 0) {
            int body = glass == 0 ? (look == 1 ? 0x80FFFFFF : 0xD6030305) : glass == 1 ? (look == 1 ? 0xE6F6F6F8 : 0xF5040406) : (look == 1 ? 0xFFF5F5F7 : 0xFF040406);
            topRect(g, mx0, my0, mx1, my1, 4, 4, a(body));
            if (glass == 0) SmoothShapes.stroke(g, mx0, my0, mx1, my1, 4, 0.8f, a(0xCCFFFFFF), 0x00FFFFFF, 0.18f);
        } else if (look == 2) {
            topRect(g, mx0, my0, (mx0 + mx1) / 2f, my1, 4, 0, a(0xFFFFFFFF));
            topRect(g, (mx0 + mx1) / 2f, my0, mx1, my1, 0, 4, a(0xFF0C0C0E));
        } else {
            boolean lt = look == 1;
            topRect(g, mx0, my0, mx1, my1, 4, 4, a(lt ? 0xFFFFFFFF : 0xFF0C0C0E));
            topRect(g, mx0, my0, mx0 + 12, my1, 4, 0, a(lt ? 0xFFE4E4E8 : 0xFF1C1C20));
        }
        if (sv > 0.01f) SmoothShapes.stroke(g, x - 2, y - 2, x + w + 2, y + h + 2, 8, 2f, a(Theme.alpha(acc(), sv)));
        else if (hov) SmoothShapes.stroke(g, x - 1, y - 1, x + w + 1, y + h + 1, 7, 1f, a(T.line));
        textC(g, label, x + w / 2f, y + h + 9, a(sel ? T.text : T.muted), sel ? Font.M10 : Font.R10);
        bodyHit(x - 2, y - 2, w + 4, h + 18, click, null, CursorTypes.POINTING_HAND, key);
    }

    private float drawSuggest(GuiGraphicsExtractor g, float y) {
        float cx = (bodyLeft + bodyRight) / 2f;
        y += 10;
        Icons.tile(g, cx, y + 18, 36, TILE_IDEA, "idea");
        if (sugState == 2) {
            textC(g, "Sent", cx, y + 52, a(T.text), Font.SB16);
            y += 84 + subtitle(g, "Thanks | Every suggestion gets read", cx, y + 68);
            pill(g, "sug-again", "Send Another", cx + (UiText.width("Send Another", Font.R10) + 20) / 2f, y + 10, () -> {
                sugState = 0; sugType = -1; sugMoreOpen = false; sugError = null; sugBody.set(""); sugMore.set("");
            }, false, acc());
            return y + 30;
        }
        textC(g, "Suggestion", cx, y + 52, a(T.text), Font.SB16);
        y += 84 + subtitle(g, "Bug reports and feature ideas go straight to the owner", cx, y + 68);
        groupBox(g, y, y + ROW);
        text(g, "Type", bodyLeft + 12, y + ROW / 2f, a(T.text), Font.R10);
        drawChoice(g, sugKind, bodyRight - 10, y + ROW / 2f, acc());
        y += ROW + 8;
        float fw = bodyRight - bodyLeft;
        String ph = sugType == 0 ? "What's the bug? A few words is fine" : sugType == 1 ? "What's the idea? A few words is fine" : "Pick a type, then say what it is";
        float bh = Math.max(2, TextInput.wrap(sugBody.value.isEmpty() ? ph : sugBody.value, fw - 16, Font.R10).size()) * 12 + 14;
        drawField(g, "sug-body", sugBody, bodyLeft, y, fw, bh, ph, false, true);
        y += bh + 6;
        if (sugMoreOpen) {
            String mh = sugType == 1 ? "Anything else, like how it would work" : "Steps, how often, or paste an error report";
            float sh = Math.max(3, TextInput.wrap(sugMore.value.isEmpty() ? mh : sugMore.value, fw - 16, Font.R10).size()) * 12 + 14;
            drawField(g, "sug-more", sugMore, bodyLeft, y, fw, sh, mh, false, true);
            y += sh + 6;
        } else {
            float lw = UiText.width("+ Add Details", Font.R10);
            boolean lh = overBody(bodyLeft, y, lw + 8, 14);
            text(g, "+ Add Details", bodyLeft + 4, y + 7, a(lh ? acc() : T.muted), Font.R10);
            bodyHit(bodyLeft, y, lw + 8, 14, () -> { sugMoreOpen = true; focusKey = "sug-more"; sugMore.blink = System.currentTimeMillis(); }, null, CursorTypes.POINTING_HAND, "sug-add");
            y += 16;
        }
        boolean ready = sugType >= 0 && !sugBody.value.isBlank() && sugState == 0;
        float bw = UiText.width(sugState == 1 ? "Sending" : "Send", Font.R10) + 28;
        float bx = bodyRight - bw, bcy = y + 9;
        float room = bx - bodyLeft - 14;
        String err = sugError;
        if (err != null) text(g, UiText.ellipsize(err, room, Font.R10), bodyLeft + 4, y + 9, a(T.red), Font.R10);
        else {
            String where = FeedbackSender.where();
            text(g, UiText.ellipsize("Enter to send | " + System22.MOD_VERSION + (where.isEmpty() ? "" : " | " + where), room, Font.R10), bodyLeft + 4, y + 9, a(T.faint), Font.R10);
        }
        boolean hov = ready && overBody(bx, bcy - 10, bw, 20);
        int ac = acc();
        rect(g, bx, bcy - 10, bodyRight, bcy + 10, 10, a(ready ? (hov ? Theme.lighten(ac, 0.1f) : ac) : T.field));
        textC(g, sugState == 1 ? "Sending" : "Send", bx + bw / 2f, bcy, a(ready ? T.onAccent : T.faint), Font.M10);
        bodyHit(bx, bcy - 10, bw, 20, this::sendSuggestion, null, CursorTypes.POINTING_HAND, "sug-send");
        return y + 30;
    }

    private static boolean sugKey(Object k) {
        return "sug-body".equals(k) || "sug-more".equals(k);
    }

    private void sendSuggestion() {
        if (sugType < 0) { sugError = "Pick a type first"; return; }
        if (sugBody.value.isBlank()) { sugError = sugType == 0 ? "Say what the bug is first" : "Say what the idea is first"; return; }
        if (sugState != 0) return;
        commitFocus();
        sugState = 1;
        sugError = null;
        boolean bug = sugType == 0;
        String text = sugBody.value.trim();
        String first = text.split("\n", 2)[0].trim();
        String title = first.length() > 60 ? first.substring(0, 57).trim() + "..." : first;
        StringBuilder body = new StringBuilder();
        if (!text.equals(title)) body.append(text);
        if (!sugMore.value.isBlank()) body.append(body.length() > 0 ? "\n\n" : "").append("More details:\n").append(sugMore.value.trim());
        if (bug) {
            String recent = "";
            try { recent = ErrorReport.recent(15 * 60000L); } catch (Throwable t) { ErrorReport.send("E1519", "Suggestion Recent Errors", t); }
            if (!recent.isEmpty()) body.append(body.length() > 0 ? "\n\n" : "").append("Recent errors: ").append(recent);
        }
        FeedbackSender.send(bug ? "bug" : "idea", title, body.toString(), res -> {
            if (res == null) sugState = 2;
            else { sugState = 0; sugError = res; }
        });
    }

    private float drawUpdate(GuiGraphicsExtractor g, float y) {
        float cx = (bodyLeft + bodyRight) / 2f;
        Updater.State st = Updater.state();
        y += 10;
        boolean latest = st == Updater.State.NONE;
        Icons.tile(g, cx, y + 18, 36, latest ? TILE_OK : TILE_UPDATE, latest ? "check" : "update");
        textC(g, "System22 " + (latest ? System22.MOD_VERSION : Updater.version()), cx, y + 52, a(T.text), Font.SB16);
        String sub = switch (st) {
            case NONE -> "You have the latest version";
            case READY -> "A new version is ready to download";
            case DOWNLOADING -> "Downloading";
            case DONE -> "Downloaded | Restart Minecraft to finish";
        };
        y += 84 + subtitle(g, sub, cx, y + 68);
        if (st == Updater.State.NONE) return y;
        groupBox(g, y, y + ROW);
        float cy = y + ROW / 2f;
        if (st == Updater.State.DOWNLOADING) {
            float x0 = bodyLeft + 12, x1 = bodyRight - 12;
            rect(g, x0, cy - 2.5f, x1, cy + 2.5f, 2.5f, a(T.field));
            float p = Updater.progress();
            if (p > 0.01f) rect(g, x0, cy - 2.5f, x0 + (x1 - x0) * p, cy + 2.5f, 2.5f, a(acc()));
        } else if (st == Updater.State.READY) {
            text(g, String.format(Locale.ROOT, "Size %.1f MB", Updater.size() / 1048576f), bodyLeft + 12, cy, a(T.text), Font.R10);
            primaryPill(g, "upd-dl", "Download", bodyRight - 10, cy, Updater::download);
        } else {
            text(g, "Ready to Install", bodyLeft + 12, cy, a(T.text), Font.R10);
            primaryPill(g, "upd-later", "Restart Later", bodyRight - 10, cy, () -> {
                Updater.dismiss();
                showToast("Installs next time Minecraft starts");
                go(new Page("cat", currentCat(), null));
            });
        }
        y += ROW + 4;
        String err = Updater.error();
        if (err != null) text(g, err, bodyLeft + 4, y + 8, a(T.red), Font.R10);
        return y + 24;
    }

    private float drawChangelog(GuiGraphicsExtractor g, float y) {
        var log = Updater.changelog();
        if (log.isEmpty()) {
            textC(g, "No changelog in this build", (bodyLeft + bodyRight) / 2f, y + 40, a(T.muted), Font.R10);
            return y + 60;
        }
        float w = bodyRight - bodyLeft - 24;
        for (var e : log.entrySet()) {
            if (e.getValue().isEmpty()) continue;
            if (e.getKey().equals(System22.MOD_VERSION)) textR(g, "Installed", bodyRight - 4, y + 13, a(T.muted), Font.R9);
            y = groupHeader(g, "Version " + e.getKey(), y);
            List<List<String>> rows = new ArrayList<>();
            float h = 0;
            for (String n : e.getValue()) {
                List<String> ls = wrapText(n, w, Font.R10);
                rows.add(ls);
                h += Math.max(ROW, ls.size() * 12 + 12);
            }
            groupBox(g, y, y + h);
            for (int i = 0; i < rows.size(); i++) {
                List<String> ls = rows.get(i);
                float rh = Math.max(ROW, ls.size() * 12 + 12);
                if (i > 0) separator(g, y);
                float cy = y + rh / 2f - (ls.size() - 1) * 6f;
                for (String l : ls) {
                    text(g, l, bodyLeft + 12, cy, a(T.text), Font.R10);
                    cy += 12;
                }
                y += rh;
            }
            y += 4;
        }
        return y + 8;
    }

    private void primaryPill(GuiGraphicsExtractor g, Object key, String label, float right, float cy, Runnable click) {
        float w = UiText.width(label, Font.M10) + 24, x = right - w;
        boolean hov = overBody(x, cy - 9, w, 18);
        int ac = acc();
        rect(g, x, cy - 9, right, cy + 9, 9, a(hov ? Theme.lighten(ac, 0.1f) : ac));
        textC(g, label, x + w / 2f, cy, a(T.onAccent), Font.M10);
        bodyHit(x, cy - 9, w, 18, click, null, CursorTypes.POINTING_HAND, key);
    }

    private final Choice sugKind = new Choice("Type", () -> List.of("Bug Report", "Feature Idea"), s -> sugType, (s, i) -> { sugType = i; sugError = null; });
    private static String secs(long ms) {
        String t = TrackerSplits.fmt(ms);
        return t.equals("-") || t.contains(":") ? t : t + "s";
    }

    private float drawRoomPbs(GuiGraphicsExtractor g, float y) {
        List<String> rooms = new ArrayList<>(DataStore.roomSecretPBs.keySet());
        rooms.sort(String.CASE_INSENSITIVE_ORDER);
        y += 6;
        if (rooms.isEmpty()) {
            textC(g, "No room personal bests yet", (bodyLeft + bodyRight) / 2f, y + 40, a(T.muted), Font.R10);
            textC(g, "Clear every secret in a room yourself to set one", (bodyLeft + bodyRight) / 2f, y + 56, a(T.faint), Font.R9);
            return y + 80;
        }
        float colTick = bodyRight - 62, colReal = colTick - 58;
        text(g, "Room", bodyLeft + 12, y + 8, a(T.muted), Font.R9);
        textR(g, "Real", colReal, y + 8, a(T.muted), Font.R9);
        textR(g, "Tick", colTick, y + 8, a(T.muted), Font.R9);
        y += 16;
        groupBox(g, y, y + rooms.size() * ROW);
        for (int i = 0; i < rooms.size(); i++) {
            String r = rooms.get(i);
            long[] v = DataStore.roomSecretPBs.get(r);
            if (i > 0) separator(g, y);
            float cy = y + ROW / 2f;
            text(g, UiText.ellipsize(r, colReal - 50 - (bodyLeft + 12), Font.R10), bodyLeft + 12, cy, a(T.text), Font.R10);
            textR(g, v == null ? "-" : secs(v[0]), colReal, cy, a(T.text2), Font.R10);
            textR(g, v == null ? "-" : secs(v[1]), colTick, cy, a(T.text2), Font.R10);
            boolean armed = r.equals(pbArmed);
            if (armed || overBody(bodyLeft, y, bodyRight - bodyLeft, ROW)) {
                dangerPill(g, "pb" + r, armed ? "Confirm" : "Reset", bodyRight - 10, cy, armed, () -> {
                    if (!r.equals(pbArmed)) { pbArmed = r; return; }
                    DataStore.clearRoomSecretPB(r);
                    pbArmed = null;
                    showToast(r + " reset");
                });
            }
            y += ROW;
        }
        y += 10;
        boolean allArmed = "__all".equals(pbArmed);
        dangerPill(g, "pball", allArmed ? "Confirm Reset All" : "Reset All", bodyRight, y + 10, allArmed, () -> {
            if (!"__all".equals(pbArmed)) { pbArmed = "__all"; return; }
            int n = DataStore.clearRoomSecretPBs();
            pbArmed = null;
            showToast(n == 1 ? "1 room reset" : n + " rooms reset");
        });
        return y + 30;
    }

    private void openColor(Model.Color c, float ax, float ay) {
        commitFocus();
        closePops();
        colorOpt = c;
        colorAnchor = new float[]{ax, ay};
        colorStart = c.get.applyAsInt(DataStore.settings);
        int v = c.alpha ? colorStart : colorStart | 0xFF000000;
        float[] hsv = rgbToHsv(v);
        cH = hsv[0]; cS = hsv[1]; cV = hsv[2];
        cA = (v >>> 24) / 255f;
        colorHex.set(hexField(v, c.alpha));
        anim.put("pop:color", new float[]{0f});
    }

    private void colorApply() {
        int rgb = hsvToRgb(cH, cS, cV);
        int a = colorOpt.alpha ? Math.round(cA * 255) : 255;
        int v = a << 24 | rgb;
        colorOpt.set.accept(DataStore.settings, v);
        if (focusKey != colorHex) colorHex.set(hexField(v, colorOpt.alpha));
        markDirty();
    }

    private void applyHex() {
        String h = colorHex.value.trim().replace("#", "");
        try {
            if (h.length() == 6 || h.length() == 8) {
                long lv = Long.parseLong(h, 16);
                int v = h.length() == 6 ? (int) (0xFF000000L | lv) : (int) lv;
                float[] hsv = rgbToHsv(v);
                cH = hsv[0]; cS = hsv[1]; cV = hsv[2];
                cA = colorOpt.alpha ? (v >>> 24) / 255f : 1f;
                colorApply();
            }
        } catch (NumberFormatException ignored) {
        }
    }

    private void colorDone() {
        if (focusKey == colorHex) { focusKey = null; applyHex(); }
        colorOpt = null;
        colorDrag = 0;
    }

    private void colorCancel() {
        if (colorOpt != null) { colorOpt.set.accept(DataStore.settings, colorStart); markDirty(); }
        if (focusKey == colorHex) focusKey = null;
        colorOpt = null;
        colorDrag = 0;
    }

    private static float[] rgbToHsv(int c) {
        float r = (c >> 16 & 0xFF) / 255f, g = (c >> 8 & 0xFF) / 255f, b = (c & 0xFF) / 255f;
        float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b)), d = max - min;
        float h = 0;
        if (d > 0) {
            if (max == r) h = ((g - b) / d) % 6f;
            else if (max == g) h = (b - r) / d + 2f;
            else h = (r - g) / d + 4f;
            h /= 6f;
            if (h < 0) h += 1f;
        }
        return new float[]{h, max == 0 ? 0 : d / max, max};
    }

    private static int hsvToRgb(float h, float s, float v) {
        float hh = (h % 1f + 1f) % 1f * 6f;
        int i = (int) Math.floor(hh);
        float f = hh - i, p = v * (1 - s), q = v * (1 - s * f), t = v * (1 - s * (1 - f));
        float r, g, b;
        switch (i) {
            case 0 -> { r = v; g = t; b = p; }
            case 1 -> { r = q; g = v; b = p; }
            case 2 -> { r = p; g = v; b = t; }
            case 3 -> { r = p; g = q; b = v; }
            case 4 -> { r = t; g = p; b = v; }
            default -> { r = v; g = p; b = q; }
        }
        return Math.round(r * 255) << 16 | Math.round(g * 255) << 8 | Math.round(b * 255);
    }

    private float[] colorRect() {
        float w = 212, h = colorOpt.alpha ? 262 : 242;
        float x = colorAnchor[0] - w - 18, y = colorAnchor[1] - h / 2f;
        x = Math.max(wx + 6, Math.min(wx + ww - w - 6, x));
        y = Math.max(wy + 6, Math.min(wy + wh - h - 6, y));
        return new float[]{x, y, w, h};
    }

    private float[] menuRect() {
        List<String> opts = menuOpt.options.get();
        float w = menuAnchor[2];
        for (String o : opts) w = Math.max(w, UiText.width(o, Font.R10) + 40);
        int vis = Math.min(opts.size(), 10);
        float h = vis * 20 + 8;
        float x = menuAnchor[0] + menuAnchor[2] - w, y = menuAnchor[1] + menuAnchor[3] + 4;
        if (y + h > wy + wh - 6) y = menuAnchor[1] - 4 - h;
        x = Math.max(wx + 6, x);
        y = Math.max(wy + 6, y);
        return new float[]{x, y, w, h};
    }

    private void popPanel(GuiGraphicsExtractor g, float x, float y, float w, float h, String key) {
        float t = a("pop:" + key, 1f, 22f);
        SmoothShapes.halo(g, x, y + 6, x + w, y + h, 10, 24, Theme.alpha(0x66000000, t));
        rect(g, x, y, x + w, y + h, 10, Theme.alpha(T.menu, t));
        SmoothShapes.stroke(g, x, y, x + w, y + h, 10, 1f, Theme.alpha(T.line, t));
    }

    private void drawPops(GuiGraphicsExtractor g) {
        if (menuOpt != null) {
            float[] r = menuRect();
            pushPop(g, "menu", r[0] + r[2], r[1]);
            popPanel(g, r[0], r[1], r[2], r[3], "menu");
            hit(r[0], r[1], r[2], r[3], () -> {}, null, null, "menu");
            List<String> opts = menuOpt.options.get();
            int cur = menuOpt.get.applyAsInt(DataStore.settings);
            float maxScroll = Math.max(0, opts.size() * 20 - (r[3] - 8));
            menuScroll = Math.max(0, Math.min(maxScroll, menuScroll));
            g.enableScissor(Math.round(r[0]), Math.round(r[1] + 4), Math.round(r[0] + r[2]), Math.round(r[1] + r[3] - 4));
            int ac = acc();
            for (int i = 0; i < opts.size(); i++) {
                float iy = r[1] + 4 + i * 20 - menuScroll;
                float top = Math.max(iy, r[1] + 4), bot = Math.min(iy + 20, r[1] + r[3] - 4);
                if (bot <= top) continue;
                boolean hov = over(r[0] + 4, top, r[2] - 8, bot - top);
                if (hov) menuHover = i;
                boolean hl = menuHover == i;
                if (hl) rect(g, r[0] + 4, iy, r[0] + r[2] - 4, iy + 20, 6, ac);
                int tc = hl ? T.onAccent : T.text;
                if (i == cur) Icons.check(g, r[0] + 14, iy + 10, 9, tc);
                text(g, opts.get(i), r[0] + 24, iy + 10, tc, Font.R10);
                final int idx = i;
                hit(r[0] + 4, top, r[2] - 8, bot - top, () -> pickMenu(idx), null, CursorTypes.POINTING_HAND, "mi" + i);
            }
            g.disableScissor();
            g.pose().popMatrix();
        }
        if (colorOpt != null) {
            float[] r = colorRect();
            pushPop(g, "color", r[0] + r[2], r[1] + r[3] / 2f);
            drawColorPop(g);
            g.pose().popMatrix();
        }
        if (helpOpen) {
            String[] lines = {"Hover a setting to see what it does", "The i button opens a feature's settings",
                    "Right-click a setting to reset it", "Drag the top bar to move the window",
                    "Drag an edge to resize the window", "Double-click the top bar for fullscreen",
                    "/ to search | Esc goes back or closes"};
            float w = 0, h = 22 + lines.length * 14;
            for (String l : lines) w = Math.max(w, UiText.width(l, Font.R9));
            w += 24;
            float x = Math.min(wx + ww - w - 8, helpAnchor[0] - w + 40), y = helpAnchor[1] + 4;
            pushPop(g, "help", x + w, y);
            popPanel(g, x, y, w, h, "help");
            hit(x, y, w, h, () -> helpOpen = false, null, null, "helppop");
            text(g, "Tips", x + 12, y + 13, T.text, Font.SB10);
            for (int i = 0; i < lines.length; i++) text(g, lines[i], x + 12, y + 28 + i * 14, T.text2, Font.R9);
            g.pose().popMatrix();
        }
        if (soundAnchor != null && focusKey instanceof Text t && t.sound) drawSoundList(g, t);
    }

    private void pushPop(GuiGraphicsExtractor g, String key, float ox, float oy) {
        float t = a("pop:" + key, 1f, 22f);
        float s = 0.94f + 0.06f * t;
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(ox, oy);
        pose.scale(s, s);
        pose.translate(-ox, -oy);
    }

    private void pickMenu(int idx) {
        if (menuOpt == null) return;
        menuOpt.set.accept(DataStore.settings, idx);
        markDirty();
        menuOpt = null;
    }

    private void drawColorPop(GuiGraphicsExtractor g) {
        float[] r = colorRect();
        float x = r[0], y = r[1], w = r[2], h = r[3];
        popPanel(g, x, y, w, h, "color");
        hit(x, y, w, h, () -> {}, null, null, "colorpop");
        text(g, colorOpt.label, x + 12, y + 14, T.text, Font.SB10);
        float sx = x + 12, sy = y + 26, sw = w - 24, sh = 110;
        int hueCol = 0xFF000000 | hsvToRgb(cH, 1, 1);
        rect(g, sx, sy, sx + sw, sy + sh, 0, hueCol);
        SmoothShapes.gradient(g, sx, sy, sx + sw, sy + sh, 0, 0xFFFFFFFF, 0x00FFFFFF, true);
        SmoothShapes.gradient(g, sx, sy, sx + sw, sy + sh, 0, 0x00000000, 0xFF000000, false);
        corners(g, sx, sy, sx + sw, sy + sh, 6);
        float kx = sx + cS * sw, ky = sy + (1 - cV) * sh;
        SmoothShapes.ring(g, kx, ky, 4.5f, 6.5f, 0xFFFFFFFF);
        SmoothShapes.ring(g, kx, ky, 6.5f, 7.3f, 0x55000000);
        hit(sx, sy, sw, sh, () -> colorDrag = 1, null, CursorTypes.CROSSHAIR, "sv");

        float hy = sy + sh + 10, hh = 10;
        int[] hues = {0xFFFF0000, 0xFFFFFF00, 0xFF00FF00, 0xFF00FFFF, 0xFF0000FF, 0xFFFF00FF, 0xFFFF0000};
        for (int i = 0; i < 6; i++) {
            float x0 = sx + sw * i / 6f, x1 = sx + sw * (i + 1) / 6f + (i < 5 ? 0.5f : 0);
            float rl = i == 0 ? 5 : 0, rr = i == 5 ? 5 : 0;
            SmoothShapes.rect(g, x0, hy, x1, hy + hh, rl, rr, rr, rl, hues[i], hues[i + 1], true, 0f);
        }
        float hx = sx + cH * sw;
        SmoothShapes.disc(g, hx, hy + hh / 2, 6.5f, 0x55000000);
        SmoothShapes.disc(g, hx, hy + hh / 2, 6, 0xFFFFFFFF);
        SmoothShapes.disc(g, hx, hy + hh / 2, 4.5f, hueCol);
        hit(sx - 4, hy - 3, sw + 8, hh + 6, () -> colorDrag = 2, null, CursorTypes.POINTING_HAND, "hue");

        float ny = hy + hh + 10;
        int full = hsvToRgb(cH, cS, cV);
        if (colorOpt.alpha) {
            float aw = sw - PCT_W;
            checkerBar(g, sx, ny, sx + aw, ny + hh);
            SmoothShapes.gradient(g, sx, ny, sx + aw, ny + hh, 0, full & 0xFFFFFF, 0xFF000000 | full, true);
            corners(g, sx, ny, sx + aw, ny + hh, 5);
            float ax = sx + cA * aw;
            SmoothShapes.disc(g, ax, ny + hh / 2, 6.5f, 0x55000000);
            SmoothShapes.disc(g, ax, ny + hh / 2, 6, 0xFFFFFFFF);
            hit(sx - 4, ny - 3, aw + 8, hh + 6, () -> colorDrag = 3, null, CursorTypes.POINTING_HAND, "alpha");
            textR(g, Math.round(cA * 100) + "%", sx + sw, ny + hh / 2, T.text, Font.R10);
            ny += hh + 10;
        }

        float py = ny;
        rect(g, sx, py, sx + 26, py + 20, 0, 0xFF000000 | full);
        if (colorOpt.alpha) {
            checkerBar(g, sx + 11, py, sx + 26, py + 20);
            rect(g, sx + 11, py, sx + 26, py + 20, 0, Math.round(cA * 255) << 24 | full);
        }
        corners(g, sx, py, sx + 26, py + 20, 6);
        drawField(g, colorHex, colorHex, sx + 32, py, sw - 32, 20, "RRGGBB", true, false);

        float gy = py + 28;
        int[] pal = {0xFFFFFFFF, 0xFFAAAAAA, 0xFF555555, 0xFF000000, 0xFFFF5555, 0xFFAA0000, 0xFFFFAA00, 0xFFFFFF55,
                0xFF55FF55, 0xFF00AA00, 0xFF55FFFF, 0xFF00AAAA, 0xFF5555FF, 0xFF0000AA, 0xFFFF55FF, 0xFFAA00AA};
        float cw = (sw - 15 * 2) / 16f;
        for (int i = 0; i < pal.length; i++) {
            float cx0 = sx + i * (cw + 2);
            int pc = pal[i];
            boolean hov = over(cx0, gy, cw, cw);
            rect(g, cx0, gy, cx0 + cw, gy + cw, 3, pc);
            if (hov) SmoothShapes.stroke(g, cx0 - 1, gy - 1, cx0 + cw + 1, gy + cw + 1, 4, 1f, T.text);
            hit(cx0, gy, cw, cw, () -> {
                float[] hsv = rgbToHsv(pc);
                cH = hsv[0]; cS = hsv[1]; cV = hsv[2];
                colorApply();
            }, null, CursorTypes.POINTING_HAND, "pal" + i);
        }

        float by = y + h - 18;
        float bw = 60;
        popButton(g, "cancel", "Cancel", x + w - 12 - bw * 2 - 6, by, bw, false, this::colorCancel);
        popButton(g, "done", "Done", x + w - 12 - bw, by, bw, true, this::colorDone);
        popButton(g, "default", "Default", x + 12, by, bw, false, () -> {
            int d = colorOpt.get.applyAsInt(Model.DEFAULTS);
            float[] hsv = rgbToHsv(d);
            cH = hsv[0]; cS = hsv[1]; cV = hsv[2];
            cA = colorOpt.alpha ? (d >>> 24) / 255f : 1f;
            colorApply();
        });
    }

    private void checkerBar(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1) {
        rect(g, x0, y0, x1, y1, 0, 0xFFFFFFFF);
        float c = 5;
        for (float xx = x0; xx < x1; xx += c) for (float yy = y0; yy < y1; yy += c)
            if (((int) ((xx - x0) / c) + (int) ((yy - y0) / c)) % 2 == 0) rect(g, xx, yy, Math.min(x1, xx + c), Math.min(y1, yy + c), 0, 0xFFCCCCCC);
    }

    private void corners(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1, float r) {
        float p = (float) Math.PI, o = r * 1.5f + 1;
        int[] c = {T.menu};
        SmoothShapes.ring(g, x0 + r, y0 + r, r, o, new float[]{p}, new float[]{1.5f * p}, c);
        SmoothShapes.ring(g, x1 - r, y0 + r, r, o, new float[]{1.5f * p}, new float[]{2 * p}, c);
        SmoothShapes.ring(g, x1 - r, y1 - r, r, o, new float[]{0}, new float[]{0.5f * p}, c);
        SmoothShapes.ring(g, x0 + r, y1 - r, r, o, new float[]{0.5f * p}, new float[]{p}, c);
    }

    private void popButton(GuiGraphicsExtractor g, String key, String label, float x, float cy, float w, boolean primary, Runnable click) {
        boolean hov = over(x, cy - 9, w, 18);
        int ac = acc();
        int bg = primary ? (hov ? Theme.lighten(ac, 0.1f) : ac) : (hov ? T.line : T.field);
        rect(g, x, cy - 9, x + w, cy + 9, 9, bg);
        textC(g, label, x + w / 2f, cy, primary ? T.onAccent : T.text, primary ? Font.M10 : Font.R10);
        hit(x, cy - 9, w, 18, click, null, CursorTypes.POINTING_HAND, "pb:" + key);
    }

    private List<String> soundMatches(String q) {
        if (soundIds == null) {
            List<String> ids = new ArrayList<>(SoundUtil.customSoundFiles());
            List<String> reg = new ArrayList<>();
            for (var id : BuiltInRegistries.SOUND_EVENT.keySet()) reg.add(id.toString());
            reg.sort(String::compareTo);
            ids.addAll(reg);
            soundIds = ids;
        }
        String s = q.toLowerCase(Locale.ROOT).trim();
        if (s.isEmpty()) return soundIds.subList(0, Math.min(60, soundIds.size()));
        List<String> out = new ArrayList<>();
        for (String id : soundIds) if (UiText.searchMatch(id, s)) out.add(id);
        out.sort(java.util.Comparator.comparingInt((String id) -> UiText.soundRank(id.toLowerCase(Locale.ROOT), s)).thenComparing(id -> id));
        return out.size() > 60 ? out.subList(0, 60) : out;
    }

    private float soundScroll;

    private void drawSoundList(GuiGraphicsExtractor g, Text t) {
        TextInput in = inputs.get(t);
        if (in == null) return;
        String q = in.hasSel() && in.selStart() == 0 && in.selEnd() == in.value.length() ? "" : in.value;
        List<String> list = soundMatches(q);
        if (list.isEmpty()) return;
        float x = soundAnchor[0], y = soundAnchor[1], w = soundAnchor[2];
        int vis = Math.min(8, list.size());
        float h = vis * 18 + 8;
        if (y + h > wy + wh - 6) y = soundAnchor[1] - 24 - h;
        popPanel(g, x, y, w, h, "sound");
        hit(x, y, w, h, () -> {}, null, null, "soundpop");
        float maxScroll = Math.max(0, list.size() * 18 - (h - 8));
        soundScroll = Math.max(0, Math.min(maxScroll, soundScroll));
        g.enableScissor(Math.round(x), Math.round(y + 4), Math.round(x + w), Math.round(y + h - 4));
        for (int i = 0; i < list.size(); i++) {
            float iy = y + 4 + i * 18 - soundScroll;
            float top = Math.max(iy, y + 4), bot = Math.min(iy + 18, y + h - 4);
            if (bot <= top) continue;
            boolean hov = over(x + 4, top, w - 8, bot - top);
            if (hov) rect(g, x + 4, iy, x + w - 4, iy + 18, 5, acc());
            String id = list.get(i);
            String nice = prettySound(id);
            float nw = Math.min(UiText.width(nice, Font.R10), w - 30);
            text(g, UiText.ellipsize(nice, nw + 1, Font.R10), x + 10, iy + 9, hov ? T.onAccent : T.text, Font.R10);
            float iw = w - 30 - nw;
            if (iw > 40) textR(g, UiText.ellipsize(id, iw, Font.R9), x + w - 10, iy + 9, hov ? Theme.alpha(T.onAccent, 0.7f) : T.faint, Font.R9);
            hit(x + 4, top, w - 8, bot - top, () -> {
                t.set.accept(DataStore.settings, id);
                in.set(id);
                markDirty();
                focusKey = null;
                soundAnchor = null;
            }, null, CursorTypes.POINTING_HAND, "snd" + i);
        }
        g.disableScissor();
        soundRect = new float[]{x, y, w, h};
    }

    private float[] soundRect;

    private void tip(Object key, String text, float x, float y) {
        if (text == null || text.isEmpty()) return;
        if (tipKey != key) { tipKey = key; tipSince = System.currentTimeMillis(); }
        tipText = text;
        tipX = x;
        tipY = y;
        tipSeen = true;
    }

    private boolean tipSeen;

    private void drawTooltip(GuiGraphicsExtractor g) {
        if (!tipSeen) { tipKey = null; }
        tipSeen = false;
        if (tipKey == null || tipText == null || menuOpt != null || colorOpt != null) return;
        long held = System.currentTimeMillis() - tipSince;
        if (held < 450) return;
        float t = Math.min(1f, (held - 450) / 120f);
        float w = Math.min(260, UiText.width(tipText, Font.R9) + 16);
        List<String> lines = wrapText(tipText, w - 16, Font.R9);
        float h = lines.size() * 12 + 8;
        float x = Math.max(wx + 4, Math.min(wx + ww - w - 4, tipX)), y = tipY;
        if (y + h > wy + wh - 4) y = tipY - h - 30;
        SmoothShapes.halo(g, x, y + 2, x + w, y + h, 6, 10, Theme.alpha(0x40000000, t));
        rect(g, x, y, x + w, y + h, 6, Theme.alpha(T.light ? 0xF2FFFFFF : 0xF2141417, t));
        SmoothShapes.stroke(g, x, y, x + w, y + h, 6, 1f, Theme.alpha(T.line, t));
        for (int i = 0; i < lines.size(); i++) text(g, lines.get(i), x + 8, y + 10 + i * 12, Theme.alpha(T.text2, t), Font.R9);
    }

    private void drawToast(GuiGraphicsExtractor g) {
        if (toast == null) return;
        long age = System.currentTimeMillis() - toastAt;
        if (age > 1900) { toast = null; return; }
        float t = age < 150 ? age / 150f : age > 1600 ? 1f - (age - 1600) / 300f : 1f;
        float w = UiText.width(toast, Font.R10) + 28;
        float x = wx + SIDE + (ww - SIDE - w) / 2f, y = wy + wh - 34 + (1 - t) * 6;
        SmoothShapes.halo(g, x, y + 3, x + w, y + 22, 11, 14, Theme.alpha(0x55000000, t));
        rect(g, x, y, x + w, y + 22, 11, Theme.alpha(T.light ? 0xF2FFFFFF : 0xF2141417, t));
        SmoothShapes.stroke(g, x, y, x + w, y + 22, 11, 1f, Theme.alpha(T.line, t));
        textC(g, toast, x + w / 2f, y + 11, Theme.alpha(T.text, t), Font.R10);
    }

    private Hit topHit(float px, float py) {
        for (int i = hits.size() - 1; i >= 0; i--) if (hits.get(i).has(px, py)) return hits.get(i);
        return null;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean dbl) {
        float px = (float) event.x() / k, py = (float) event.y() / k;
        mx = px; my = py;
        int btn = event.button();
        if (listening != null) {
            listening = null;
            return true;
        }
        if (menuOpt != null) {
            float[] r = menuRect();
            if (!(px >= r[0] && px < r[0] + r[2] && py >= r[1] && py < r[1] + r[3])) { menuOpt = null; return true; }
        }
        if (colorOpt != null) {
            float[] r = colorRect();
            if (!(px >= r[0] && px < r[0] + r[2] && py >= r[1] && py < r[1] + r[3])) { colorDone(); return true; }
        }
        if (helpOpen && btn == InputConstants.MOUSE_BUTTON_LEFT) {
            Hit h = topHit(px, py);
            if (h == null || !"helppop".equals(h.key())) { helpOpen = false; if (h == null || !"help".equals(String.valueOf(h.key()))) return true; }
        }
        if (btn == InputConstants.MOUSE_BUTTON_LEFT && !full) {
            int e = edgesAt(px, py);
            if (e != 0) {
                commitFocus();
                dragMode = 2;
                dragEdges = e;
                dragX = px; dragY = py;
                dragStart = new float[]{wx, wy, ww, wh};
                return true;
            }
        }
        Hit h = topHit(px, py);
        if (!(h != null && h.key() instanceof SliderKey)) sliderFocus = null;
        Object prevFocus = focusKey;
        if (btn == InputConstants.MOUSE_BUTTON_LEFT) {
            if (h != null && h.click() != null) {
                Object hk = h.key();
                boolean keep = hk != null && (hk == focusKey || isFieldKey(hk)
                        || hk instanceof String hs && (hs.startsWith("snd") || hs.startsWith("code") || hs.startsWith("bar:") || hs.equals("soundpop")));
                if (!keep && focusKey != null) commitFocus();
                h.click().run();
                if (colorOpt != null && ("sv".equals(h.key()) || "hue".equals(h.key()) || "alpha".equals(h.key()))) colorDrag(px, py);
                return true;
            }
            if (prevFocus != null) commitFocus();
            boolean inTitle = (py >= wy && py < wy + HEAD && px >= wx + SIDE && px < wx + ww)
                    || (py >= wy + 6 && py < wy + 22 && px >= wx + 6 && px < wx + SIDE);
            if (inTitle && (h == null || h.click() == null)) {
                long now = System.currentTimeMillis();
                if (now - lastClickAt < 300) { toggleFull(); lastClickAt = 0; return true; }
                lastClickAt = now;
                dragMode = 1;
                dragX = px; dragY = py;
                dragStart = new float[]{wx, wy, ww, wh};
                return true;
            }
            return true;
        }
        if (btn == InputConstants.MOUSE_BUTTON_RIGHT) {
            if (h != null && h.right() != null) { h.right().run(); return true; }
            return true;
        }
        return super.mouseClicked(event, dbl);
    }

    private boolean isFieldKey(Object k0) {
        return k0 instanceof Text || k0 instanceof FilterKey || K_SEARCH.equals(k0) || k0 == COS_KEY
                || sugKey(k0) || k0 == colorHex || k0 == BLK_KEY || k0 == FLT_KEY || k0 == ESP_KEY;
    }

    private void colorDrag(float px, float py) {
        if (colorOpt == null) return;
        float[] r = colorRect();
        float sx = r[0] + 12, sy = r[1] + 26, sw = r[2] - 24, sh = 110;
        if (colorDrag == 1) {
            cS = Math.max(0, Math.min(1, (px - sx) / sw));
            cV = 1 - Math.max(0, Math.min(1, (py - sy) / sh));
        } else if (colorDrag == 2) {
            cH = Math.max(0, Math.min(0.9999f, (px - sx) / sw));
        } else if (colorDrag == 3) {
            cA = Math.max(0, Math.min(1, (px - sx) / (sw - PCT_W)));
        }
        colorApply();
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        float px = (float) event.x() / k, py = (float) event.y() / k;
        mx = px; my = py;
        if (slideOpt != null) { applySlide(px); if (slideOpt != null) return true; }
        if (colorDrag != 0) { colorDrag(px, py); return true; }
        if (barDrag != 0) { ErrorReport.run("E1108", "Menu Scrollbar", () -> dragBar(py, true)); return true; }
        if (selKey != null && selKey == focusKey) {
            TextInput in = focusedInput();
            if (in != null) ErrorReport.run("E1109", "Text Highlighting", () -> {
                int idx = fieldIndex(selKey, in, selArea);
                if (idx >= 0) in.clickTo(idx, true);
            });
            return true;
        }
        if (dragMode == 1) {
            if (full) {
                float fw = saved != null ? saved[2] : STD_W, fh = saved != null ? saved[3] : STD_H;
                full = false;
                ww = fw; wh = fh;
                wx = px - fw / 2f; wy = 0;
                dragStart = new float[]{wx, wy, ww, wh};
                dragX = px; dragY = py;
                saved = null;
            }
            wx = Math.round(dragStart[0] + px - dragX);
            wy = Math.round(dragStart[1] + py - dragY);
            clampWindow();
            float half = Math.round(vw / 2f);
            snapTarget = py <= 3 ? new float[]{0, 0, vw, vh} : px <= 3 ? new float[]{8, 8, half - 12, vh - 16}
                    : px >= vw - 3 ? new float[]{half + 4, 8, vw - half - 12, vh - 16} : null;
            return true;
        }
        if (dragMode == 2) {
            float ddx = px - dragX, ddy = py - dragY;
            float x = dragStart[0], y = dragStart[1], w = dragStart[2], h = dragStart[3];
            if ((dragEdges & 2) != 0) w = dragStart[2] + ddx;
            if ((dragEdges & 8) != 0) h = dragStart[3] + ddy;
            if ((dragEdges & 1) != 0) { x = dragStart[0] + ddx; w = dragStart[2] - ddx; }
            if ((dragEdges & 4) != 0) { y = dragStart[1] + ddy; h = dragStart[3] - ddy; }
            float minW = Math.min(MIN_W, vw), minH = Math.min(MIN_H, vh);
            if (w < minW) { if ((dragEdges & 1) != 0) x -= minW - w; w = minW; }
            if (h < minH) { if ((dragEdges & 4) != 0) y -= minH - h; h = minH; }
            if (x < 0) { if ((dragEdges & 1) != 0) w += x; x = 0; }
            if (y < 0) { if ((dragEdges & 4) != 0) h += y; y = 0; }
            if (x + w > vw) w = vw - x;
            if (y + h > vh) h = vh - y;
            wx = Math.round(x); wy = Math.round(y); ww = Math.round(Math.max(minW, w)); wh = Math.round(Math.max(minH, h));
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        selKey = null;
        if (slideOpt != null) { slideOpt = null; return true; }
        if (colorDrag != 0) { colorDrag = 0; return true; }
        if (barDrag != 0) { barDrag = 0; return true; }
        if (dragMode != 0) {
            if (dragMode == 1 && snapTarget != null) {
                saved = dragStart;
                if (snapTarget[2] >= vw - 1) full = true;
                else { wx = snapTarget[0]; wy = snapTarget[1]; ww = snapTarget[2]; wh = snapTarget[3]; }
                clampWindow();
            }
            snapTarget = null;
            dragMode = 0;
            persistBounds();
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double gx, double gy, double sx, double sy) {
        float px = (float) gx / k, py = (float) gy / k;
        mx = px; my = py;
        if (menuOpt != null) {
            float[] r = menuRect();
            if (px >= r[0] && px < r[0] + r[2] && py >= r[1] && py < r[1] + r[3]) menuScroll -= (float) sy * 20;
            return true;
        }
        if (soundRect != null && focusKey instanceof Text t && t.sound && px >= soundRect[0] && px < soundRect[0] + soundRect[2] && py >= soundRect[1] && py < soundRect[1] + soundRect[3]) {
            soundScroll -= (float) sy * 18;
            return true;
        }
        if (colorOpt != null) return true;
        float[] br = blkListRect;
        if (br != null && px >= br[0] && px < br[0] + br[2] && py >= br[1] && py < br[1] + br[3]) {
            blkScroll -= (float) sy * BLK_ROW;
            return true;
        }
        Hit h = topHit(px, py);
        if (h != null && h.key() instanceof SliderKey sk) {
            Num n = sk.n();
            slider(n).step(n.snap(n.get.applyAsDouble(DataStore.settings)), sy > 0 ? 1 : -1);
            sliderFocus = n;
            return true;
        }
        if (px >= wx + SIDE && px < wx + ww && py >= bodyTop && py < bodyBottom) {
            scrollTarget -= (float) sy * 36;
            return true;
        }
        if (px >= wx && px < wx + SIDE && py >= wy + 58) {
            sideScrollTarget -= (float) sy * 24;
            return true;
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        int key = e.key();
        if (listening != null) {
            listening.set.accept(DataStore.settings, key == InputConstants.KEY_ESCAPE ? -1 : key);
            listening = null;
            markDirty();
            return true;
        }
        if (menuOpt != null) {
            int n = menuOpt.options.get().size();
            if (key == InputConstants.KEY_ESCAPE) { menuOpt = null; return true; }
            if (key == InputConstants.KEY_DOWN) { menuHover = Math.min(n - 1, menuHover + 1); return true; }
            if (key == InputConstants.KEY_UP) { menuHover = Math.max(0, menuHover - 1); return true; }
            if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER || key == InputConstants.KEY_SPACE) { if (menuHover >= 0) pickMenu(menuHover); return true; }
            return true;
        }
        if (focusKey != null) {
            TextInput in = focusedInput();
            if (key == InputConstants.KEY_ESCAPE) {
                if (focusKey == colorHex) { focusKey = null; colorHex.set(hexField(colorOpt.get.applyAsInt(DataStore.settings), colorOpt.alpha)); }
                else if (focusKey == K_SEARCH) { search.set(""); focusKey = null; }
                else revertFocus();
                return true;
            }
            if (in != null) {
                if (sugKey(focusKey) && (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER)) {
                    boolean send = e.hasControlDown() || ("sug-body".equals(focusKey) && !e.hasShiftDown());
                    if (send) ErrorReport.run("E1110", "Suggestion Send", this::sendSuggestion);
                    else { in.insert("\n"); liveUpdate(focusKey); }
                    return true;
                }
                if (sugKey(focusKey) && key == InputConstants.KEY_TAB && sugMoreOpen) {
                    focusKey = "sug-body".equals(focusKey) ? "sug-more" : "sug-body";
                    TextInput next = focusedInput();
                    if (next != null) next.blink = System.currentTimeMillis();
                    return true;
                }
                if (in.keyPressed(e)) { liveUpdate(focusKey); return true; }
                if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) {
                    if (focusKey == colorHex) { applyHex(); focusKey = null; colorHex.set(hexField(colorOpt.get.applyAsInt(DataStore.settings), colorOpt.alpha)); return true; }
                    if (focusKey == BLK_KEY) { blkEnter(); return true; }
                    if (focusKey instanceof Text t && t.sound) {
                        List<String> m = soundMatches(in.value);
                        if (t.valid != null && !t.valid.test(in.value) && !m.isEmpty()) in.set(m.get(0));
                    }
                    commitFocus();
                    return true;
                }
                if (key == InputConstants.KEY_TAB) { commitFocus(); return true; }
                return true;
            }
        }
        if (colorOpt != null) {
            if (key == InputConstants.KEY_ESCAPE) { colorCancel(); return true; }
            if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) { colorDone(); return true; }
            return true;
        }
        if (sliderFocus != null && !e.hasAltDown()) {
            Slider sl = slider(sliderFocus);
            double cur = sliderFocus.snap(sliderFocus.get.applyAsDouble(DataStore.settings));
            if (key == InputConstants.KEY_LEFT || key == InputConstants.KEY_DOWN) { sl.step(cur, -1); return true; }
            if (key == InputConstants.KEY_RIGHT || key == InputConstants.KEY_UP) { sl.step(cur, 1); return true; }
            if (key == InputConstants.KEY_HOME) { sl.set(sliderFocus.min); return true; }
            if (key == InputConstants.KEY_END) { sl.set(sliderFocus.max); return true; }
        }
        if (helpOpen && key == InputConstants.KEY_ESCAPE) { helpOpen = false; return true; }
        if (key == InputConstants.KEY_SLASH || (e.hasControlDown() && key == InputConstants.KEY_F)) {
            focusKey = K_SEARCH;
            search.selectAll();
            swallowChar = key == InputConstants.KEY_SLASH;
            return true;
        }
        if (key == InputConstants.KEY_ESCAPE) {
            if (!search.value.isEmpty()) { search.set(""); return true; }
            if (!page.kind().equals("cat") && !back.isEmpty()) { goBack(); return true; }
            onClose();
            return true;
        }
        if (key == InputConstants.KEY_E) { onClose(); return true; }
        if (e.hasAltDown() && key == InputConstants.KEY_LEFT) { goBack(); return true; }
        if (e.hasAltDown() && key == InputConstants.KEY_RIGHT) { goForward(); return true; }
        if (key >= InputConstants.KEY_1 && key <= InputConstants.KEY_9) {
            int ci = key - InputConstants.KEY_1;
            if (ci < cats.size()) { search.set(""); go(new Page("cat", ci, null)); }
            return true;
        }
        return true;
    }

    @Override
    public boolean charTyped(CharacterEvent e) {
        if (swallowChar) { swallowChar = false; if (e.codepoint() == '/') return true; }
        if (focusKey == null) return false;
        TextInput in = focusedInput();
        if (in == null) return false;
        if (in.charTyped(e)) {
            liveUpdate(focusKey);
            if (focusKey == K_SEARCH) { scroll = scrollTarget = 0; }
            if (focusKey instanceof Text t && t.sound) soundScroll = 0;
            return true;
        }
        return false;
    }

    private boolean swallowChar;
    private boolean textInputOn;

    private void syncTextInput() {
        boolean want = focusKey != null;
        if (want == textInputOn) return;
        textInputOn = want;
        minecraft.onTextInputFocusChange(this, want);
    }

    private TextInput focusedInput() {
        Object k0 = focusKey;
        if (k0 == null) return null;
        if (K_SEARCH.equals(k0)) return search;
        if (k0 == colorHex) return colorHex;
        if (k0 == COS_KEY) return cosInput();
        if (k0 == BLK_KEY) return blkIn;
        if (k0 == FLT_KEY) return fltIn;
        if (k0 == ESP_KEY) return espIn;
        if ("sug-body".equals(k0)) return sugBody;
        if ("sug-more".equals(k0)) return sugMore;
        if (k0 instanceof FilterKey fk) {
            List<TextInput> l = filterList();
            return fk.i() < l.size() ? l.get(fk.i()) : null;
        }
        if (k0 instanceof Text t) return input(t);
        return null;
    }
}
