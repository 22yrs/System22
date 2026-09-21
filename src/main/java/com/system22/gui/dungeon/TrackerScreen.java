package com.system22.gui.dungeon;

import com.system22.data.DataStore;
import com.system22.data.TrackerPlayer;
import com.system22.data.TrackerStore;
import com.system22.feature.dungeon.AutoKick;
import com.system22.feature.dungeon.tracker.TrackerHooks;
import com.system22.feature.dungeon.tracker.TrackerSession;
import com.system22.feature.dungeon.tracker.TrackerSplits;
import com.system22.util.Background;
import com.system22.util.GuiUtil;
import com.system22.util.OpenAnim;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

public class TrackerScreen extends Screen {

    private static final int C_BG       = 0xFF0D0D0D;
    private static final int C_BORDER   = 0xFF1C1C1C;
    private static final int C_TITLEBAR = 0xFF141414;
    private static final int C_VAL_ON   = 0xFFD8D8D8;
    private static final int C_HOVER    = 0xFF141414;
    private static final int C_SEL      = 0xFF151515;

    private static final int ACC     = 0xFFFFB86C;
    private static final int ACC_KEY = 0xFF8BE9FD;
    private static final int ACC_SEC = 0xFFBD93F9;
    private static final int DIM     = 0xFF4A4A4A;

    private static final int GOOD = 0xFF4AF068;
    private static final int OK   = 0xFFFFB86C;
    private static final int BAD  = 0xFFFF5F56;

    private static final int C_INPUT  = 0xFF111111;
    private static final int C_BTN    = 0xFF9A9A9A;
    private static final int C_CHIP   = 0xFF5A5A5A;
    private static final int C_EMPTY  = 0xFF3A3A3A;
    private static final int C_SWATCH = 0xFF242424;
    private static final int C_TRACK  = 0xFF121212;
    private static final int C_THUMB  = 0xFF2A2A2A;

    private static final int DOT_RED   = 0xFFFF5F56;
    private static final int DOT_AMBER = 0xFFFFBD2E;
    private static final int DOT_GREEN = 0xFF27C93F;

    private static final int R = 3;

    private static final int W     = 680;
    private static final int PAD   = 12;
    private static final int RIGHT = W - PAD;

    private static final int TITLE_H = 24;
    private static final int TAB_H   = 20;
    private static final int TAB_PAD = 14;
    private static final int BTN_H   = 16;

    private static final int SEARCH_H = 16;
    private static final int CHIP_H   = 13;
    private static final int CHIP_GAP = 4;
    private static final int CHIP_PAD = 7;

    private static final int ROW_H   = 16;
    private static final int SPLIT_H = 13;
    private static final int SEC_H   = 15;

    private static final int BTN_TEXT_PAD = 18;
    private static final int BTN_GAP      = 6;
    private static final int DBTN_H       = 15;

    private static final int ROW_GAP     = 10;
    private static final int SWATCH_W    = 11;
    private static final int W_CLASS     = 62;
    private static final int W_RUNS      = 74;
    private static final int W_NOTE      = 10;

    private static final int COL_AVG_REAL = 400;
    private static final int COL_AVG_TICK = 470;
    private static final int COL_PB_REAL  = 585;
    private static final int COL_PB_TICK  = RIGHT;
    private static final int STAT_GAP = 16;
    private static final int W_XPKEY = 100;
    private static final int CELL_PAD = 12;

    private static final int SEARCH_Y = 8;
    private static final int CHIPS_Y  = SEARCH_Y + SEARCH_H + 4;
    private static final int HEAD_H   = CHIPS_Y + CHIP_H * 2 + CHIP_GAP + 6;

    private static final int DETAIL_H =
        SEC_H + 22 + SPLIT_H * TrackerSplits.MAX_SPLITS + 3 + 13 + 16 + DBTN_H + 8;
    private static final long COPY_FLASH_MS = 1200;

    private static final int MIN_ROWS = 4;
    private static final int MAX_ROWS = 20;

    private static final String[] TABS = { "players", "session", "floors" };

    private static final int PAST_SESSIONS = 12;
    private static final DateTimeFormatter DATE =
        DateTimeFormatter.ofPattern("MMM d HH:mm").withZone(ZoneId.systemDefault());
    private static final String[] DETAIL_BTNS = { "invite", "kick" };
    private static final String[] LIVE_STATS = { "runs", "elapsed", "avg time", "s+ rate" };
    private static final String[] PAST_STATS = { "runs", "time", "avg time", "s+ rate" };

    private static final String[] F_HEAD =
        { "floor", "runs", "fastest", "avg", "slowest", "avg score" };

    private final Screen parent;
    private final OpenAnim openAnim = new OpenAnim();
    private final String initialTarget;

    private int listH, bodyH, panelH;
    private int px, py, bodyY;

    private int tab       = 0;
    private int floorIdx  = 13;
    private int partySize = 5;
    private int scroll    = 0;
    private int contentH  = 0;
    private int listScroll   = 0;
    private int listContentH = 0;

    private String selected = null;

    private EditBox searchBox;
    private EditBox noteBox;

    private int noteBoxY = -999, noteBoxX = -999, noteBoxW = 0;
    private int detailBtnY = -999;
    private int splitTopY = -999;
    private String[] splitRows = new String[0];
    private String copiedSplit = null;
    private long   copiedAt    = 0;
    private int sessionBtnY = -999, sessionBtnW = 0;

    private List<TrackerSession> pastSessions;
    private TrackerSession viewing, shown;
    private String sessionFloor;
    private int pastTopY = -999, teamTopY = -999, chipsX, chipsY = -999, sessionScroll;
    private List<Map.Entry<String, Integer>> teamSorted = List.of();
    private TrackerSession.Floor teamFor;
    private int teamRuns = -1;
    private final int[] detailBtnX = new int[DETAIL_BTNS.length + 1];
    private final int[] detailBtnW = new int[DETAIL_BTNS.length + 1];

    private String[][] cachedFloorRows;
    private int cachedFloorParty = -1, cachedFloorVersion = -1;

    private List<TrackerPlayer> cachedVisible;
    private String cachedQuery;
    private int    cachedRosterSize = -1;
    private int    cachedFloorIdx   = -1;

    public TrackerScreen(Screen parent) { this(parent, null); }

    public TrackerScreen(Screen parent, String target) {
        super(Component.literal("Tracker"));
        this.parent = parent;
        this.initialTarget = target == null || target.isBlank()
                ? null : target.trim().toLowerCase(Locale.ROOT);
        var s = DataStore.settings;
        tab       = this.initialTarget != null ? 0 : Math.max(0, Math.min(TABS.length - 1, s.trackerTab));
        floorIdx  = Math.max(0, Math.min(TrackerSplits.FLOORS.length - 1, s.trackerFloorIdx));
        partySize = Math.max(1, Math.min(5, s.trackerPartySize));
    }

    private String floor() { return TrackerSplits.FLOORS[floorIdx]; }

    @Override public boolean isPauseScreen()    { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override
    protected void init() {
        super.init();
        layout();

        searchBox = new EditBox(font, px + PAD + 6, bodyY + SEARCH_Y, W - 2 * PAD - 80, 8, Component.empty());
        searchBox.setHint(Component.literal("search roster..."));
        searchBox.setBordered(false);
        searchBox.setMaxLength(16);
        searchBox.setResponder(s -> { scroll = 0; listScroll = 0; clampSelection(); });
        addWidget(searchBox);

        noteBox = new EditBox(font, -999, -999, 200, 8, Component.empty());
        noteBox.setHint(Component.literal("add a note..."));
        noteBox.setBordered(false);
        noteBox.setMaxLength(64);
        noteBox.setResponder(this::commitNote);
        addWidget(noteBox);

        if (initialTarget != null) {
            searchBox.setValue(initialTarget);
            if (TrackerStore.get(initialTarget) != null) selected = initialTarget;
        }
        clampSelection();
        syncNoteBox();
    }

    private void layout() {
        int chrome = TITLE_H + TAB_H + HEAD_H + DETAIL_H + PAD + BTN_H + PAD;
        int rows   = Math.max(MIN_ROWS, Math.min(MAX_ROWS, (height - 16 - chrome) / ROW_H));
        listH  = rows * ROW_H;
        bodyH  = HEAD_H + listH + DETAIL_H;
        panelH = TITLE_H + TAB_H + bodyH + PAD + BTN_H + PAD;
        px    = Math.max(0, (width  - W) / 2);
        py    = Math.max(0, (height - panelH) / 2);
        bodyY = py + TITLE_H + TAB_H;
    }

    private String query() {
        return searchBox == null ? "" : searchBox.getValue().toLowerCase(Locale.ROOT).trim();
    }

    private List<TrackerPlayer> visible() {
        String q = query();
        int size = TrackerStore.players.size();
        if (cachedVisible != null && q.equals(cachedQuery)
                && size == cachedRosterSize && floorIdx == cachedFloorIdx) {
            return cachedVisible;
        }
        List<TrackerPlayer> out = new ArrayList<>();
        for (TrackerPlayer p : TrackerStore.roster(floor())) {
            if (p.name == null) continue;
            if (q.isEmpty() || p.name.contains(q)) out.add(p);
        }
        cachedVisible    = out;
        cachedQuery      = q;
        cachedRosterSize = size;
        cachedFloorIdx   = floorIdx;
        return out;
    }

    private void clampSelection() {
        List<TrackerPlayer> v = visible();
        if (v.isEmpty()) { selected = null; return; }
        for (TrackerPlayer p : v) if (p.name.equals(selected)) return;
        selected = v.get(0).name;
        syncNoteBox();
    }

    private void syncNoteBox() {
        if (noteBox == null) return;
        TrackerPlayer p = selected == null ? null : TrackerStore.get(selected);
        String note = p == null || p.note == null ? "" : p.note;
        if (!note.equals(noteBox.getValue())) {
            noteBox.setResponder(s -> {});
            noteBox.setValue(note);
            noteBox.setResponder(this::commitNote);
        }
    }

    private boolean noteDirty = false;

    private void commitNote(String text) {
        if (selected == null) return;
        TrackerPlayer p = TrackerStore.get(selected);
        if (p == null) return;
        p.note = text.isBlank() ? null : text;
        noteDirty = true;
    }

    private void flushNote() {
        if (!noteDirty) return;
        noteDirty = false;
        TrackerStore.markPlayersDirty();
    }

    private void roundedBox(GuiGraphicsExtractor g, int x, int y, int w, int h, int border, int fill) {
        GuiUtil.fillRounded(g, x, y, x + w, y + h, R, border);
        GuiUtil.fillRounded(g, x + 1, y + 1, x + w - 1, y + h - 1, R - 1, fill);
    }

    private void dot(GuiGraphicsExtractor g, int cx, int cy, int color) {
        GuiUtil.fillRounded(g, cx - 3, cy - 3, cx + 4, cy + 4, 3, color);
    }

    private int btnW(String text) { return font.width(text) + BTN_TEXT_PAD; }

    private void button(GuiGraphicsExtractor g, int x, int y, int w, int h, String text,
                        int mx, int my, int rest, int accent) {
        boolean hov = mx >= x && mx < x + w && my >= y && my < y + h;
        roundedBox(g, x, y, w, h, hov ? accent : C_BORDER, C_INPUT);
        g.text(font, text, x + (w - font.width(text)) / 2, y + (h - 8) / 2, hov ? accent : rest, false);
    }

    private void button(GuiGraphicsExtractor g, int x, int y, int w, int h, String text, int mx, int my) {
        button(g, x, y, w, h, text, mx, my, C_BTN, ACC);
    }

    private void chip(GuiGraphicsExtractor g, int x, int y, int w, int h, String text,
                      boolean on, boolean hov) {
        if (on) GuiUtil.fillRounded(g, x, y, x + w, y + h, R, ACC);
        else    roundedBox(g, x, y, w, h, hov ? ACC : C_BORDER, C_BG);
        g.text(font, text, x + (w - font.width(text)) / 2, y + (h - 8) / 2,
                on ? C_BG : (hov ? ACC : C_CHIP), false);
    }

    private void section(GuiGraphicsExtractor g, String label, int y) {
        g.text(font, "// " + label, px + PAD, y + 4, ACC_SEC, false);
    }

    private void right(GuiGraphicsExtractor g, String s, int rightEdge, int y, int color) {
        g.text(font, s, px + rightEdge - font.width(s), y, color, false);
    }

    private int pairFlow(GuiGraphicsExtractor g, String label, String value,
                         int x, int y, int valueColor) {
        String lab = label + " ";
        g.text(font, lab, x, y, DIM, false);
        g.text(font, value, x + font.width(lab), y, valueColor, false);
        return x + font.width(lab) + font.width(value);
    }

    private void vscroll(GuiGraphicsExtractor g, int top, int h, int content, int pos) {
        if (content <= h) return;
        int barH = Math.max(12, h * h / content);
        int maxS = Math.max(1, content - h);
        int barY = top + (h - barH) * Math.min(pos, maxS) / maxS;
        g.fill(px + W - 5, top, px + W - 2, top + h, C_TRACK);
        GuiUtil.fillRounded(g, px + W - 5, barY, px + W - 2, barY + barH, 1, C_THUMB);
    }

    private int band(long v, long[] b, int off) {
        if (v <= 0 || b == null || b[off] <= 0) return C_EMPTY;
        return v < b[off] ? GOOD : v < b[off + 1] ? OK : BAD;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        layout();
        g.fill(0, 0, width, height, 0x80000000);
        openAnim.push(g, px + W / 2f, py + panelH / 2f);

        GuiUtil.fillRounded(g, px - 1, py - 1, px + W + 1, py + panelH + 1, 11, C_BORDER);
        GuiUtil.fillRounded(g, px, py, px + W, py + panelH, 10, C_BG);
        GuiUtil.fillRoundedTop(g, px, py, px + W, py + TITLE_H, 10, C_TITLEBAR);
        g.fill(px + 1, py + TITLE_H, px + W - 1, py + TITLE_H + 1, C_BORDER);

        int dy = py + TITLE_H / 2;
        dot(g, px + 14, dy, DOT_RED);
        dot(g, px + 27, dy, DOT_AMBER);
        dot(g, px + 40, dy, DOT_GREEN);
        g.text(font, "// tracker", px + 57, py + (TITLE_H - 8) / 2, ACC, false);

        drawTabs(g, mx, my);

        int bottom = bodyY + bodyH;
        g.enableScissor(px + 1, bodyY, px + W - 1, bottom);
        switch (tab) {
            case 0  -> drawPlayers(g, mx, my);
            case 1  -> drawSession(g, mx, my);
            default -> drawFloors(g, mx, my);
        }
        g.disableScissor();

        if (tab != 0) vscroll(g, bodyY, bodyH, contentH, scroll);

        button(g, px + PAD, doneY(), W - 2 * PAD, BTN_H, "Done", mx, my);
        openAnim.pop(g);
        super.extractRenderState(g, mx, my, delta);
    }

    private int doneY() { return py + panelH - PAD - BTN_H; }

    private int tabWidth(int i) { return font.width(TABS[i]) + TAB_PAD * 2; }

    private void drawTabs(GuiGraphicsExtractor g, int mx, int my) {
        int tx = px + PAD, ty = py + TITLE_H;
        g.fill(px + 1, ty + TAB_H, px + W - 1, ty + TAB_H + 1, C_BORDER);
        for (int i = 0; i < TABS.length; i++) {
            int w = tabWidth(i);
            boolean on  = i == tab;
            boolean hov = mx >= tx && mx < tx + w && my >= ty && my < ty + TAB_H;
            g.text(font, TABS[i], tx + TAB_PAD, ty + (TAB_H - 8) / 2,
                    on ? ACC_KEY : (hov ? C_VAL_ON : DIM), false);
            if (on) g.fill(tx, ty + TAB_H - 1, tx + w, ty + TAB_H + 1, ACC);
            tx += w;
        }
    }

    private int chipW() { return font.width("M7") + CHIP_PAD * 2; }

    private void drawPlayers(GuiGraphicsExtractor g, int mx, int my) {
        boolean sf = searchBox != null && searchBox.isFocused();
        int sy = bodyY + SEARCH_Y;
        List<TrackerPlayer> v = visible();
        String cnt = v.size() + " / " + TrackerStore.players.size();

        int cntW = font.width(cnt);
        int inputW = W - 2 * PAD - cntW - 8;
        roundedBox(g, px + PAD, sy, inputW, SEARCH_H, sf ? ACC : C_BORDER, C_INPUT);
        if (searchBox != null) {
            searchBox.setX(px + PAD + 6);
            searchBox.setY(sy + (SEARCH_H - 8) / 2);
            searchBox.setWidth(inputW - 12);
            searchBox.extractRenderState(g, mx, my, 0);
        }
        g.text(font, cnt, px + RIGHT - cntW, sy + (SEARCH_H - 8) / 2, DIM, false);

        int cw = chipW();
        for (int i = 0; i < TrackerSplits.FLOORS.length; i++) {
            int cx = px + PAD + (i % 7) * (cw + CHIP_GAP);
            int cy = bodyY + CHIPS_Y + (i / 7) * (CHIP_H + CHIP_GAP);
            boolean hov = mx >= cx && mx < cx + cw && my >= cy && my < cy + CHIP_H;
            chip(g, cx, cy, cw, CHIP_H, TrackerSplits.FLOORS[i], i == floorIdx, hov);
        }

        int listTop = bodyY + HEAD_H;
        int listBot = listTop + listH;
        g.fill(px + 1, listTop, px + W - 1, listTop + 1, C_BORDER);

        listContentH = Math.max(v.size(), 1) * ROW_H + 4;
        listScroll   = Math.max(0, Math.min(Math.max(0, listContentH - listH), listScroll));

        g.enableScissor(px + 1, listTop + 1, px + W - 1, listBot);
        int y = listTop + 2 - listScroll;
        for (TrackerPlayer p : v) {
            drawPlayerRow(g, p, y, mx, my, listTop, listBot);
            y += ROW_H;
        }
        if (v.isEmpty()) {
            g.text(font, initialTarget != null ? "no tracked player matches" : "no players match",
                    px + PAD, y + 4, DIM, false);
        }
        g.disableScissor();

        vscroll(g, listTop + 1, listH - 1, listContentH, listScroll);
        g.fill(px + 1, listBot, px + W - 1, listBot + 1, C_BORDER);
        drawDetail(g, listBot + 4, mx, my);
    }

    private void drawPlayerRow(GuiGraphicsExtractor g, TrackerPlayer p, int y,
                               int mx, int my, int top, int bottom) {
        if (y + ROW_H < top || y > bottom) return;
        boolean on  = p.name.equals(selected);
        boolean hov = !on && mx >= px + 2 && mx < px + W - 6
                   && my >= Math.max(y, top) && my < Math.min(y + ROW_H, bottom);
        if (on)       g.fill(px + 2, y, px + W - 6, y + ROW_H, C_SEL);
        else if (hov) g.fill(px + 2, y, px + W - 6, y + ROW_H, C_HOVER);
        if (on)       g.fill(px + 2, y, px + 4, y + ROW_H, ACC);

        int ty = y + (ROW_H - 8) / 2;

        int noteX  = RIGHT - W_NOTE;
        int runsR  = noteX - ROW_GAP;
        int classX = runsR - W_RUNS - ROW_GAP - W_CLASS;

        int sy = y + (ROW_H - SWATCH_W) / 2;
        GuiUtil.fillRounded(g, px + PAD, sy, px + PAD + SWATCH_W, sy + SWATCH_W, 2, C_SWATCH);
        g.text(font, p.name, px + PAD + SWATCH_W + ROW_GAP, ty, ACC_KEY, false);
        g.text(font, p.clazz == null ? "--" : p.clazz, px + classX, ty, DIM, false);

        int runs = p.runsOn(floor());
        right(g, runs > 0 ? runs + " runs" : "--", runsR, ty, runs > 0 ? C_VAL_ON : C_EMPTY);
        if (p.note != null && !p.note.isBlank()) g.text(font, "*", px + noteX, ty, ACC_SEC, false);
    }

    private void drawDetail(GuiGraphicsExtractor g, int y, int mx, int my) {
        TrackerPlayer p = selected == null ? null : TrackerStore.get(selected);
        noteBoxY = -999;
        detailBtnY = -999;
        splitTopY = -999;
        if (p == null) {
            section(g, "select a player", y);
            return;
        }

        String f = floor();
        g.text(font, "// " + p.name, px + PAD, y + 4, ACC_SEC, false);
        g.text(font, f, px + PAD + font.width("// " + p.name) + 8, y + 4, DIM, false);
        y += SEC_H;

        if (p.runsOn(f) == 0) {
            g.text(font, "no runs recorded on " + f, px + PAD + 14, y, DIM, false);
            return;
        }

        int colW   = font.width("0:00.00");
        int avgMid = (COL_AVG_REAL - colW + COL_AVG_TICK) / 2;
        int pbMid  = (COL_PB_REAL  - colW + COL_PB_TICK)  / 2;
        g.text(font, "avg", px + avgMid - font.width("avg") / 2, y, DIM, false);
        g.text(font, "pb",  px + pbMid  - font.width("pb")  / 2, y, DIM, false);
        y += 11;
        right(g, "real", COL_AVG_REAL, y, DIM);
        right(g, "tick", COL_AVG_TICK, y, DIM);
        right(g, "real", COL_PB_REAL,  y, DIM);
        right(g, "tick", COL_PB_TICK,  y, DIM);
        y += 11;

        splitRows = TrackerSplits.splitsFor(f);
        splitTopY = y - 2;
        for (int i = 0; i < splitRows.length; i++) {
            String split = splitRows[i];
            TrackerPlayer.Agg a = p.agg(f, split);
            long[] b = TrackerSplits.bands(f, split);
            boolean tickOnly = TrackerSplits.isTickOnly(split);

            int rowTop = splitTopY + i * SPLIT_H;
            if (mx >= px + PAD && mx < px + RIGHT && my >= rowTop && my < rowTop + SPLIT_H) {
                g.fill(px + 2, rowTop, px + W - 6, rowTop + SPLIT_H, C_HOVER);
            }

            g.text(font, "*", px + PAD, y, DIM, false);
            g.text(font, split, px + PAD + 14, y, ACC_KEY, false);
            if (split.equals(copiedSplit) && System.currentTimeMillis() - copiedAt < COPY_FLASH_MS) {
                g.text(font, "copied", px + PAD + 14 + font.width(split) + 6, y, GOOD, false);
            }

            long avg  = a == null ? 0 : a.median();
            long tavg = a == null ? 0 : a.tickMedian();
            long pb   = a == null ? 0 : a.pb();
            long tpb  = a == null ? 0 : a.tickPb();
            boolean hasPbBand = b != null && b[2] > 0;

            boolean showPb = hasPbBand || tickOnly;

            if (!tickOnly) {
                right(g, TrackerSplits.fmt(avg), COL_AVG_REAL, y, C_VAL_ON);
                right(g, showPb ? TrackerSplits.fmt(pb) : "--", COL_PB_REAL, y,
                        showPb ? C_VAL_ON : C_EMPTY);
            }

            right(g, TrackerSplits.fmt(tavg), COL_AVG_TICK, y, band(tavg, b, 0));
            right(g, showPb ? TrackerSplits.fmt(tpb) : "--", COL_PB_TICK, y,
                    showPb && tpb > 0 ? band(tpb, b, tickOnly ? 0 : 2) : C_EMPTY);
            y += SPLIT_H;
        }

        y += 3;
        refreshStatStrings(p, f);
        int sx = px + PAD;
        sx = pairFlow(g, "Runs", statRuns, sx, y, C_VAL_ON) + STAT_GAP;

        double dpr = p.runs == 0 ? 0 : (double) p.deaths / p.runs;
        sx = pairFlow(g, "DPR", statDpr, sx, y, dpr < 0.25 ? GOOD : dpr < 0.5 ? OK : BAD) + STAT_GAP;

        if (p.pre4Total > 0) {
            double rate = (double) p.pre4Hit / p.pre4Total;
            sx = pairFlow(g, "Pre 4", statPre4, sx, y, rate > 0.75 ? GOOD : rate > 0.5 ? OK : BAD) + STAT_GAP;
        } else {
            sx = pairFlow(g, "Pre 4", "--", sx, y, C_EMPTY) + STAT_GAP;
        }

        pairFlow(g, "Last", statLast, sx, y, p.lastRun > 0 ? C_VAL_ON : C_EMPTY);
        y += 13;

        boolean nf = noteBox != null && noteBox.isFocused();
        int labW = font.width("note ");
        noteBoxY = y;
        noteBoxX = px + PAD + labW;
        noteBoxW = px + RIGHT - noteBoxX;
        g.text(font, "note ", px + PAD, y, DIM, false);
        if (nf) {
            roundedBox(g, noteBoxX - 4, y - 3, noteBoxW + 4, 13, ACC, C_INPUT);
            noteBox.setX(noteBoxX);
            noteBox.setY(y);
            noteBox.setWidth(noteBoxW - 6);
            noteBox.extractRenderState(g, mx, my, 0);
        } else {
            boolean has = p.note != null && !p.note.isBlank();
            g.text(font, has ? p.note : "none", noteBoxX, y, has ? ACC_SEC : C_EMPTY, false);
        }
        y += 16;

        detailBtnY = y;
        int bx = px + PAD;
        for (int i = 0; i < DETAIL_BTNS.length; i++) {
            int w = btnW(DETAIL_BTNS[i]);
            detailBtnX[i] = bx; detailBtnW[i] = w;
            button(g, bx, y, w, DBTN_H, DETAIL_BTNS[i], mx, my);
            bx += w + BTN_GAP;
        }
        boolean listed = AutoKick.isListed(selected);
        String kl = listed ? "- kicklist" : "+ kicklist";
        int klW = btnW(kl);
        detailBtnX[DETAIL_BTNS.length] = bx; detailBtnW[DETAIL_BTNS.length] = klW;
        button(g, bx, y, klW, DBTN_H, kl, mx, my, listed ? BAD : C_BTN, listed ? BAD : ACC);
    }

    private void drawSession(GuiGraphicsExtractor g, int mx, int my) {
        final int start = bodyY + 6;
        int y = start - scroll;
        sessionBtnY = -999;
        pastTopY    = -999;
        teamTopY    = -999;
        chipsY      = -999;
        shown       = viewing != null ? viewing : TrackerHooks.session;

        if (shown == null) {
            section(g, "current session", y);
            y += SEC_H;
            g.text(font, "no session running", px + PAD + 14, y, DIM, false);
            y = sessionButton(g, "start session", y + 16, mx, my);
            y = drawPastSessions(g, y + 8, mx, my);
        } else if (viewing != null) {
            String head = "// " + DATE.format(Instant.ofEpochMilli(viewing.startedAt));
            g.text(font, head, px + PAD, y + 4, ACC_SEC, false);
            right(g, "right click to go back", RIGHT, y + 4, DIM);
            y = drawSessionBody(g, viewing, head, y, mx, my);
            y = sessionButton(g, "back", y + 6, mx, my);
        } else {
            String head = "// current session";
            g.text(font, head, px + PAD, y + 4, ACC_SEC, false);
            y = drawSessionBody(g, shown, head, y, mx, my);
            y = sessionButton(g, "end + save", y + 6, mx, my);
            y = drawPastSessions(g, y + 8, mx, my);
        }
        contentH = (y + scroll) - start + 8;
    }

    private int sessionButton(GuiGraphicsExtractor g, String label, int y, int mx, int my) {
        sessionBtnY = y;
        sessionBtnW = btnW(label);
        button(g, px + PAD, y, sessionBtnW, DBTN_H, label, mx, my);
        return y + DBTN_H;
    }

    private int drawSessionBody(GuiGraphicsExtractor g, TrackerSession s, String head, int y, int mx, int my) {
        List<String> fl = s.sortedFloors();
        if (!s.floors.containsKey(sessionFloor)) sessionFloor = fl.isEmpty() ? null : fl.get(0);
        int cw = chipW();
        chipsX = px + PAD + font.width(head) + 8;
        chipsY = y + 2;
        for (int i = 0; i < fl.size(); i++) {
            int cx = chipsX + i * (cw + CHIP_GAP);
            boolean hov = mx >= cx && mx < cx + cw && my >= chipsY && my < chipsY + CHIP_H;
            chip(g, cx, chipsY, cw, CHIP_H, fl.get(i), fl.get(i).equals(sessionFloor), hov);
        }
        y += SEC_H + 4;

        TrackerSession.Floor f = sessionFloor == null ? null : s.floors.get(sessionFloor);
        boolean past = s == viewing;
        y = statBoxes(g, past ? PAST_STATS : LIVE_STATS, new String[]{
            f == null ? "0" : String.valueOf(f.runs),
            TrackerSplits.fmtLong(past ? Math.max(0, s.lastRunAt - s.startedAt) / 1000L : s.elapsedSecs()),
            f == null || f.runs == 0 ? "--" : TrackerSplits.fmt(f.totalRunSecs * 1000L / f.runs),
            f == null || f.scored == 0 ? "--" : Math.round(f.sPlus * 100.0 / f.scored) + "%"
        }, y);
        if (f == null) {
            g.text(font, "no completed runs yet", px + PAD + 14, y, DIM, false);
            return y + SPLIT_H;
        }

        section(g, "class xp gained", y);
        y += SEC_H;
        if (f.xp.isEmpty()) {
            g.text(font, "none recorded", px + PAD + 14, y, DIM, false);
            y += SPLIT_H;
        }
        for (Map.Entry<String, Long> e : f.xp.entrySet()) {
            g.text(font, e.getKey(), px + PAD, y, ACC_KEY, false);
            g.text(font, xpString(e.getValue()), px + PAD + W_XPKEY, y, C_VAL_ON, false);
            y += SPLIT_H;
        }

        y += 4;
        section(g, "split averages", y);
        y += SEC_H;
        right(g, "avg",  COL_AVG_TICK, y, DIM);
        right(g, "best", COL_PB_TICK,  y, DIM);
        y += SPLIT_H;
        for (String split : TrackerSplits.splitsFor(sessionFloor)) {
            long[] v = f.splits.get(split);
            if (v == null || v.length < 3 || v[0] <= 0) continue;
            long avg = v[1] / v[0];
            g.text(font, "*", px + PAD, y, DIM, false);
            g.text(font, split, px + PAD + 14, y, ACC_KEY, false);
            right(g, TrackerSplits.fmt(avg),  COL_AVG_TICK, y, band(avg, TrackerSplits.bands(sessionFloor, split), 0));
            right(g, TrackerSplits.fmt(v[2]), COL_PB_TICK,  y, DIM);
            y += SPLIT_H;
        }
        long[] lag = f.splits.get(TrackerSplits.LAG);
        if (lag != null && lag.length >= 3 && lag[0] > 0) {
            g.text(font, "*", px + PAD, y, DIM, false);
            g.text(font, TrackerSplits.LAG, px + PAD + 14, y, ACC_KEY, false);
            right(g, TrackerSplits.fmt(lag[1] / lag[0]), COL_AVG_TICK, y, C_VAL_ON);
            right(g, TrackerSplits.fmt(lag[2]),          COL_PB_TICK,  y, DIM);
            y += SPLIT_H;
        }

        if (f.teammates.isEmpty()) return y;
        if (f != teamFor || f.runs != teamRuns) {
            List<Map.Entry<String, Integer>> l = new ArrayList<>(f.teammates.entrySet());
            l.sort(Map.Entry.<String, Integer>comparingByValue().reversed());
            teamSorted = l;
            teamFor    = f;
            teamRuns   = f.runs;
        }
        y += 4;
        section(g, "teammates", y);
        y += SEC_H;
        right(g, "runs",    COL_AVG_TICK, y, DIM);
        right(g, "avg run", COL_PB_REAL,  y, DIM);
        right(g, "pb run",  COL_PB_TICK,  y, DIM);
        y += SPLIT_H;
        teamTopY = y - 2;
        long[] b = TrackerSplits.bands(sessionFloor, TrackerSplits.RUN);
        for (Map.Entry<String, Integer> e : teamSorted) {
            int rowTop = y - 2;
            if (mx >= px + PAD && mx < px + RIGHT && my >= rowTop && my < rowTop + SPLIT_H) {
                g.fill(px + 2, rowTop, px + W - 6, rowTop + SPLIT_H, C_HOVER);
            }
            TrackerPlayer p = TrackerStore.get(e.getKey());
            TrackerPlayer.Agg a = p == null ? null : p.agg(sessionFloor, TrackerSplits.RUN);
            long avg = a == null ? 0 : a.median();
            int runs = e.getValue();
            g.text(font, e.getKey(), px + PAD, y, ACC_KEY, false);
            g.text(font, p == null || p.clazz == null ? "--" : p.clazz, px + PAD + 2 * W_XPKEY, y, DIM, false);
            right(g, runs > 0 ? String.valueOf(runs) : "--", COL_AVG_TICK, y, runs > 0 ? C_VAL_ON : C_EMPTY);
            right(g, TrackerSplits.fmt(avg), COL_PB_REAL, y, band(avg, b, 0));
            right(g, TrackerSplits.fmt(a == null ? 0 : a.pb()), COL_PB_TICK, y, DIM);
            y += SPLIT_H;
        }
        return y;
    }

    private int statBoxes(GuiGraphicsExtractor g, String[] labels, String[] values, int y) {
        int cw = (W - 2 * PAD - 3) / 4;
        g.fill(px + PAD, y, px + RIGHT, y + 32, C_BORDER);
        Minecraft mc = Minecraft.getInstance();
        for (int i = 0; i < 4; i++) {
            int cx = px + PAD + i * (cw + 1);
            g.fill(cx, y, cx + cw, y + 32, C_BG);
            g.text(font, labels[i], cx + 10, y + 6, DIM, false);
            GuiUtil.drawScaled(g, mc, values[i], cx + 10, y + 17, 1.4f, C_VAL_ON, false);
        }
        return y + 38;
    }

    private TrackerPlayer statPlayer;
    private String statFloor;
    private long   statKey;
    private String statRuns, statDpr, statPre4, statLast;

    private void refreshStatStrings(TrackerPlayer p, String f) {
        long key = ((((((long) p.runs * 31 + p.deaths) * 31 + p.pre4Hit) * 31 + p.pre4Total) * 31 + p.lastRun) * 31)
                + System.currentTimeMillis() / 60_000L;
        if (p == statPlayer && key == statKey && Objects.equals(f, statFloor)) return;
        statPlayer = p;
        statFloor  = f;
        statKey    = key;
        statRuns   = String.valueOf(p.runsOn(f));
        statDpr    = String.format(Locale.US, "%.2f", p.runs == 0 ? 0 : (double) p.deaths / p.runs);
        statPre4   = p.pre4Total > 0
                ? p.pre4Hit + "/" + p.pre4Total + " (" + Math.round((double) p.pre4Hit / p.pre4Total * 100) + "%)"
                : "--";
        statLast   = p.lastRun > 0
                ? String.format(Locale.US, "%.1fd", (System.currentTimeMillis() - p.lastRun) / 86_400_000.0)
                : "--";
    }

    private final Map<Long, String> xpStrings = new HashMap<>();

    private String xpString(long xp) {
        return xpStrings.computeIfAbsent(xp, v -> String.format(Locale.US, "%,d", v));
    }

    private boolean sessionsLoading = false;

    private int drawPastSessions(GuiGraphicsExtractor g, int y, int mx, int my) {
        if (pastSessions == null) {
            if (!sessionsLoading) {
                sessionsLoading = true;
                long live = TrackerHooks.session == null ? -1 : TrackerHooks.session.startedAt;
                Background.IO.execute(() -> {
                    List<TrackerSession> loaded =
                            TrackerStore.loadSessions(TrackerSession.class, PAST_SESSIONS);
                    loaded.removeIf(d -> d.startedAt == live);
                    loaded.forEach(TrackerSession::upgradeLegacy);
                    Minecraft.getInstance().execute(() -> {
                        pastSessions = loaded;
                        sessionsLoading = false;
                    });
                });
            }
            section(g, "past sessions", y);
            g.text(font, "loading...", px + PAD + font.width("// past sessions") + 8, y + 4, DIM, false);
            return y + SEC_H;
        }
        if (pastSessions.isEmpty()) return y;

        section(g, "past sessions", y);
        g.text(font, "right click for details", px + PAD + font.width("// past sessions") + 8, y + 4, DIM, false);
        y += SEC_H;
        right(g, "runs", COL_AVG_TICK, y, DIM);
        right(g, "time", COL_PB_REAL,  y, DIM);
        right(g, "s+",   COL_PB_TICK,  y, DIM);
        y += SPLIT_H;

        pastTopY = y - 2;
        for (TrackerSession d : pastSessions) {
            int rowTop = y - 2;
            if (mx >= px + PAD && mx < px + RIGHT && my >= rowTop && my < rowTop + SPLIT_H) {
                g.fill(px + 2, rowTop, px + W - 6, rowTop + SPLIT_H, C_HOVER);
            }
            g.text(font, DATE.format(Instant.ofEpochMilli(d.startedAt)), px + PAD, y, ACC_KEY, false);
            g.text(font, d.floorsLabel(), px + PAD + W_XPKEY, y, C_VAL_ON, false);
            right(g, String.valueOf(d.runs), COL_AVG_TICK, y, C_VAL_ON);
            right(g, TrackerSplits.fmtLong(Math.max(0, d.lastRunAt - d.startedAt) / 1000L),
                    COL_PB_REAL, y, C_VAL_ON);
            right(g, d.scored == 0 ? "--" : Math.round(d.sPlus * 100.0 / d.scored) + "%",
                    COL_PB_TICK, y, DIM);
            y += SPLIT_H;
        }
        return y;
    }

    private String[] floorCells(String f) {
        TrackerStore.FloorAgg a = TrackerStore.floorAgg(f, partySize);
        if (a == null || a.runs == 0) return null;
        return new String[]{
            f,
            String.valueOf(a.runs),
            TrackerSplits.fmt(a.fastest * 1000L),
            TrackerSplits.fmt((long) (a.avgSecs * 1000)),
            TrackerSplits.fmt(a.slowest * 1000L),
            a.scoreN == 0 ? "--" : String.valueOf(Math.round(a.avgScore))
        };
    }

    private int[] cachedColEdges;
    private String[][] cachedEdgeRows;

    private String[][] floorRows() {
        if (cachedFloorRows != null && cachedFloorParty == partySize
                && cachedFloorVersion == TrackerStore.floorsVersion) {
            return cachedFloorRows;
        }
        String[][] rows = new String[TrackerSplits.FLOORS.length][];
        for (int i = 0; i < rows.length; i++) rows[i] = floorCells(TrackerSplits.FLOORS[i]);
        cachedFloorRows    = rows;
        cachedFloorParty   = partySize;
        cachedFloorVersion = TrackerStore.floorsVersion;
        return rows;
    }

    private void drawFloors(GuiGraphicsExtractor g, int mx, int my) {
        final int start = bodyY + 6;
        int y = start - scroll;

        int cw = CHIP_H + 5;
        g.text(font, "party size", px + PAD, y + 3, DIM, false);
        int chipsX = px + PAD + font.width("party size") + 10;
        for (int i = 1; i <= 5; i++) {
            int cx = chipsX + (i - 1) * (cw + CHIP_GAP);
            boolean hov = mx >= cx && mx < cx + cw && my >= y && my < y + CHIP_H;
            chip(g, cx, y, cw, CHIP_H, String.valueOf(i), i == partySize, hov);
        }
        y += 22;

        String[][] rows = floorRows();
        if (cachedColEdges == null || cachedEdgeRows != rows) {
            int[] colW = new int[F_HEAD.length];
            for (int c = 0; c < F_HEAD.length; c++) colW[c] = font.width(F_HEAD[c]);
            for (String[] cells : rows) {
                if (cells == null) continue;
                for (int c = 0; c < cells.length; c++) colW[c] = Math.max(colW[c], font.width(cells[c]));
            }
            int total = 0;
            for (int c = 0; c < colW.length; c++) { colW[c] += CELL_PAD * 2; total += colW[c]; }
            colW[0] += Math.max(0, (W - 2 * PAD) - total);

            int[] edges = new int[F_HEAD.length];
            int acc = PAD;
            for (int c = 0; c < colW.length; c++) { acc += colW[c]; edges[c] = acc - CELL_PAD; }
            cachedColEdges = edges;
            cachedEdgeRows = rows;
        }
        int[] edge = cachedColEdges;

        g.text(font, F_HEAD[0], px + PAD, y, DIM, false);
        for (int c = 1; c < F_HEAD.length; c++) right(g, F_HEAD[c], edge[c], y, DIM);
        y += SPLIT_H;

        int[] colors = { ACC_KEY, C_VAL_ON, GOOD, C_VAL_ON, BAD, DIM };
        for (int i = 0; i < rows.length; i++) {
            String[] cells = rows[i];
            g.text(font, TrackerSplits.FLOORS[i], px + PAD, y, ACC_KEY, false);
            if (cells == null) {
                g.text(font, "no data", px + edge[0] + CELL_PAD, y, C_EMPTY, false);
            } else {
                for (int c = 1; c < cells.length; c++) right(g, cells[c], edge[c], y, colors[c]);
            }
            y += SPLIT_H;
        }
        contentH = (y + scroll) - start + 8;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        int mx = (int) event.x(), my = (int) event.y();
        if (event.button() == 1) {
            if (tab == 0 && copySplitAt(mx, my)) return true;
            if (tab == 1 && toggleSessionAt(mx, my)) return true;
            return super.mouseClicked(event, isDoubleClick);
        }
        if (event.button() != 0) return super.mouseClicked(event, isDoubleClick);

        int dy = py + TITLE_H / 2;
        if (my >= dy - 4 && my <= dy + 4 && mx >= px + 10 && mx <= px + 18) { onClose(); return true; }
        if (mx < px || mx >= px + W || my < py || my >= py + panelH) { onClose(); return true; }

        if (searchBox != null) searchBox.setFocused(false);
        if (noteBox   != null) noteBox.setFocused(false);
        setFocused(null);

        if (my >= doneY() && my < doneY() + BTN_H && mx >= px + PAD && mx < px + W - PAD) {
            onClose();
            return true;
        }

        if (my >= py + TITLE_H && my < py + TITLE_H + TAB_H) {
            int tx = px + PAD;
            for (int i = 0; i < TABS.length; i++) {
                int w = tabWidth(i);
                if (mx >= tx && mx < tx + w) {
                    tab = i; scroll = 0;
                    DataStore.settings.trackerTab = i;
                    DataStore.saveSettings();
                    return true;
                }
                tx += w;
            }
            return true;
        }

        if (my < bodyY || my >= bodyY + bodyH) return true;
        return switch (tab) {
            case 0  -> clickPlayers(mx, my);
            case 1  -> clickSession(mx, my);
            default -> clickFloors(mx, my);
        };
    }

    private boolean clickPlayers(int mx, int my) {
        int sy = bodyY + SEARCH_Y;
        if (my >= sy && my < sy + SEARCH_H && mx >= px + PAD && mx < px + W - PAD) {
            if (searchBox != null) { searchBox.setFocused(true); setFocused(searchBox); }
            return true;
        }

        int cw = chipW();
        for (int i = 0; i < TrackerSplits.FLOORS.length; i++) {
            int cx = px + PAD + (i % 7) * (cw + CHIP_GAP);
            int cy = bodyY + CHIPS_Y + (i / 7) * (CHIP_H + CHIP_GAP);
            if (mx >= cx && mx < cx + cw && my >= cy && my < cy + CHIP_H) {
                floorIdx   = i;
                listScroll = 0;
                DataStore.settings.trackerFloorIdx = i;
                DataStore.saveSettings();
                return true;
            }
        }

        int listTop = bodyY + HEAD_H;
        if (my < listTop) return true;

        if (my < listTop + listH) {
            int y = listTop + 2 - listScroll;
            for (TrackerPlayer p : visible()) {
                if (my >= y && my < y + ROW_H) { selected = p.name; syncNoteBox(); return true; }
                y += ROW_H;
            }
            return true;
        }

        if (noteBox != null && noteBoxY > -999 && my >= noteBoxY - 3 && my < noteBoxY + 10
                && mx >= px + PAD && mx < noteBoxX + noteBoxW) {
            noteBox.setFocused(true);
            setFocused(noteBox);
            return true;
        }

        if (selected != null && detailBtnY > -999 && my >= detailBtnY && my < detailBtnY + DBTN_H) {
            for (int i = 0; i < detailBtnX.length; i++) {
                if (mx < detailBtnX[i] || mx >= detailBtnX[i] + detailBtnW[i]) continue;
                switch (i) {
                    case 0 -> runCommand("p invite " + selected);
                    case 1 -> runCommand("p kick " + selected);
                    default -> {
                        if (AutoKick.isListed(selected)) AutoKick.removePlayer(selected);
                        else                             AutoKick.addPlayer(selected);
                    }
                }
                return true;
            }
        }
        return true;
    }

    private boolean copySplitAt(int mx, int my) {
        if (selected == null || splitTopY <= -999) return false;
        if (mx < px + PAD || mx >= px + RIGHT || my < splitTopY) return false;
        int i = (my - splitTopY) / SPLIT_H;
        if (i >= splitRows.length) return false;
        TrackerPlayer p = TrackerStore.get(selected);
        if (p == null) return false;

        String split = splitRows[i];
        Minecraft.getInstance().keyboardHandler.setClipboard(splitLine(p, floor(), split));
        copiedSplit = split;
        copiedAt    = System.currentTimeMillis();
        return true;
    }

    private String splitLine(TrackerPlayer p, String f, String split) {
        TrackerPlayer.Agg a = p.agg(f, split);
        boolean tickOnly = TrackerSplits.isTickOnly(split);
        long avg  = a == null ? 0 : a.median();
        long tavg = a == null ? 0 : a.tickMedian();
        long pb   = a == null ? 0 : a.pb();
        long tpb  = a == null ? 0 : a.tickPb();
        return "IGN: " + p.name
             + " | " + split + " AVG - " + timePair(avg, tavg, tickOnly)
             + " | " + split + " PB - "  + timePair(pb,  tpb,  tickOnly);
    }

    private static String timePair(long real, long tick, boolean tickOnly) {
        if (tickOnly) return TrackerSplits.fmt(tick);
        return TrackerSplits.fmt(real) + " (" + TrackerSplits.fmt(tick) + ")";
    }

    private boolean toggleSessionAt(int mx, int my) {
        if (mx < px || mx >= px + W || my < bodyY || my >= bodyY + bodyH) return false;
        if (viewing != null) {
            closeViewing();
            return true;
        }
        if (pastTopY <= -999 || my < pastTopY) return false;
        int i = (my - pastTopY) / SPLIT_H;
        if (i >= pastSessions.size()) return false;
        viewing       = pastSessions.get(i);
        sessionFloor  = null;
        sessionScroll = scroll;
        scroll        = 0;
        return true;
    }

    private void closeViewing() {
        viewing      = null;
        sessionFloor = null;
        scroll       = sessionScroll;
    }

    private void openPlayer(String name, String f) {
        for (int i = 0; i < TrackerSplits.FLOORS.length; i++) {
            if (TrackerSplits.FLOORS[i].equals(f)) floorIdx = i;
        }
        tab      = 0;
        selected = name;
        searchBox.setValue(name);
        syncNoteBox();
    }

    private boolean clickSession(int mx, int my) {
        if (shown != null && chipsY > -999 && my >= chipsY && my < chipsY + CHIP_H) {
            List<String> fl = shown.sortedFloors();
            int cw = chipW();
            for (int i = 0; i < fl.size(); i++) {
                int cx = chipsX + i * (cw + CHIP_GAP);
                if (mx >= cx && mx < cx + cw) {
                    sessionFloor = fl.get(i);
                    return true;
                }
            }
        }
        if (teamTopY > -999 && my >= teamTopY && mx >= px + PAD && mx < px + RIGHT) {
            int i = (my - teamTopY) / SPLIT_H;
            if (i < teamSorted.size()) {
                openPlayer(teamSorted.get(i).getKey(), sessionFloor);
                return true;
            }
        }
        if (sessionBtnY <= -999) return true;
        if (my < sessionBtnY || my >= sessionBtnY + DBTN_H) return true;
        if (mx < px + PAD || mx >= px + PAD + sessionBtnW) return true;
        if (viewing != null) {
            closeViewing();
            return true;
        }
        if (TrackerHooks.session == null) {
            TrackerHooks.startSession();
        } else {
            TrackerHooks.endSession();
            flushNote();
            TrackerStore.flushNow();
        }
        pastSessions = null;
        sessionsLoading = false;
        return true;
    }

    private boolean clickFloors(int mx, int my) {
        int y = bodyY + 6 - scroll;
        int cw = CHIP_H + 5;
        int chipsX = px + PAD + font.width("party size") + 10;
        for (int i = 1; i <= 5; i++) {
            int cx = chipsX + (i - 1) * (cw + CHIP_GAP);
            if (mx >= cx && mx < cx + cw && my >= y && my < y + CHIP_H) {
                partySize = i;
                DataStore.settings.trackerPartySize = i;
                DataStore.saveSettings();
                return true;
            }
        }
        return true;
    }

    private void runCommand(String cmd) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.connection.sendCommand(cmd);
        onClose();
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (mx < px || mx >= px + W || my < bodyY || my >= bodyY + bodyH) {
            return super.mouseScrolled(mx, my, sx, sy);
        }
        if (tab == 0) {
            int listTop = bodyY + HEAD_H;
            if (my >= listTop && my < listTop + listH) {
                int max = Math.max(0, listContentH - listH);
                listScroll = Math.max(0, Math.min(max, listScroll - GuiUtil.scrollSteps(sy) * ROW_H));
            }
            return true;
        }
        int max = Math.max(0, contentH - bodyH);
        scroll = Math.max(0, Math.min(max, scroll - GuiUtil.scrollSteps(sy) * 14));
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        boolean typing = (searchBox != null && searchBox.isFocused())
                      || (noteBox   != null && noteBox.isFocused());
        if (typing) {
            if (event.key() == GLFW.GLFW_KEY_ESCAPE || event.key() == GLFW.GLFW_KEY_ENTER) {
                if (searchBox != null) searchBox.setFocused(false);
                if (noteBox   != null) noteBox.setFocused(false);
                setFocused(null);
                return true;
            }
            return super.keyPressed(event);
        }
        if (event.key() == GLFW.GLFW_KEY_ESCAPE) { onClose(); return true; }
        return true;
    }

    @Override
    public void onClose() {
        DataStore.saveSettings();
        flushNote();
        TrackerStore.flushNow();
        Minecraft.getInstance().setScreen(parent);
    }
}
