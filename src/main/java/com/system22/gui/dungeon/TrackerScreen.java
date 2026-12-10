package com.system22.gui.dungeon;

import com.mojang.blaze3d.platform.InputConstants;
import com.system22.data.DataStore;
import com.system22.data.TrackerPlayer;
import com.system22.data.TrackerStore;
import com.system22.feature.dungeon.AutoKick;
import com.system22.feature.dungeon.croesus.CroesusIcons;
import com.system22.feature.dungeon.croesus.CroesusPrices;
import com.system22.feature.kuudra.KuudraTracker;
import com.system22.feature.dungeon.splits.DungeonSplits;
import com.system22.feature.dungeon.tracker.TrackerHooks;
import com.system22.feature.dungeon.tracker.TrackerSession;
import com.system22.feature.dungeon.tracker.TrackerSplits;
import com.system22.feature.dungeon.map.DungeonState;
import com.system22.feature.general.PartyFinderJoinMessage;
import com.system22.feature.general.PartyFinderJoinSound;
import com.system22.feature.misc.partycommands.PartyTracker;
import com.system22.util.Background;
import com.system22.util.ChatUtil;
import com.system22.util.ErrorReport;
import com.system22.util.GuiUtil;
import com.system22.util.OpenAnim;
import com.system22.util.SmoothShapes;
import com.system22.util.SoundUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class TrackerScreen extends Screen {

    public static final int TAB_PLAYERS = 0, TAB_SESSIONS = 1, TAB_FLOORS = 2, TAB_LOOT = 3, TAB_PARTY_FINDER = 4, TAB_KICKLIST = 5, TAB_KUUDRA = 6;

    private static final int C_GROUND_TOP = 0xFF0C1119, C_GROUND_BOT = 0xFF06080D;
    private static final int C_GLASS    = 0x94141924;
    private static final int C_GLASS2   = 0x09FFFFFF;
    private static final int C_GLASS3   = 0x0FFFFFFF;
    private static final int C_HOVER    = 0x0DFFFFFF;
    private static final int C_LINE     = 0x14FFFFFF;
    private static final int C_LINE2    = 0x24FFFFFF;
    private static final int C_ROWLINE  = 0x0BFFFFFF;
    private static final int C_WELL     = 0x40000000;
    private static final int C_SEG      = 0x47000000;
    private static final int C_CHIP     = 0x33000000;
    private static final int C_STAT     = 0xB80E121B;
    private static final int C_TEXT     = 0xFFE8EDF5;
    private static final int C_TEXT2    = 0xFFB7C0CF;
    private static final int C_MUTED    = 0xFF7D889B;
    private static final int C_FAINT    = 0xFF4F596B;
    private static final int C_ACC      = 0xFF8FD3FF;
    private static final int C_ACC_SOFT = 0x248FD3FF;
    private static final int C_ACC_EDGE = 0x808FD3FF;
    private static final int C_ACC_TILE = 0x8C8FD3FF;
    private static final int C_GOOD     = 0xFF5FE08A;
    private static final int C_OK       = 0xFFF6C35B;
    private static final int C_BAD      = 0xFFFF7A7A;
    private static final int C_NOTE     = 0xFFC7B8FF;
    private static final int C_NOTE_BG  = 0x0DC7B8FF;
    private static final int C_NOTE_EDGE = 0x24C7B8FF;
    private static final int C_BAD_BG   = 0x1AFF7A7A;
    private static final int C_BAD_BG2  = 0x2EFF7A7A;
    private static final int C_BAD_EDGE = 0x59FF7A7A;
    private static final int C_BAD_ON   = 0x24FF7A7A;
    private static final int C_BAD_ON_EDGE = 0x66FF7A7A;
    private static final int C_OK_BG    = 0x1AF6C35B;
    private static final int C_OK_EDGE  = 0x4DF6C35B;
    private static final int C_SW_OFF   = 0x1FFFFFFF;
    private static final int C_SW_ON    = 0x595FE08A;
    private static final int C_SW_ON_EDGE = 0x8C5FE08A;
    private static final int C_KNOB     = 0xFFCFD6E2;
    private static final int C_PRIMARY_TEXT  = 0xFF07131D;
    private static final int C_PRIMARY_HOVER = 0xFFB0E0FF;
    private static final int C_BTN_HOVER = 0x1AFFFFFF;
    private static final int C_COUNT    = 0x12FFFFFF;
    private static final int C_TOAST    = 0xE6141924;
    private static final int C_KBAR     = 0x04FFFFFF;
    private static final int C_SAMPLE   = 0x73000000;
    private static final int C_ICON_BG  = 0x4D000000;
    private static final int C_POPUP    = 0xFF161B26;
    private static final int C_SHADOW   = 0x40000000;
    private static final int C_GOOD_RING = 0x265FE08A;
    private static final int C_THUMB    = 0x1FFFFFFF;
    private static final int C_THUMB_LIT = 0x3FFFFFFF;

    private static final int[] GLOW_COLOR = { 0x66285096, 0x59AA5A28, 0x736246AA, 0x8C2D788C };
    private static final float[][] GLOW_GEOM = {
        { 0.25f, 0.85f, 0.30f, 0.35f }, { 0.70f, 0.88f, 0.45f, 0.50f },
        { 0.82f, 0.18f, 0.35f, 0.45f }, { 0.18f, 0.22f, 0.40f, 0.50f } };

    private static final int W = 760, H = 464, R = 14, TOP_H = 42, BODY = TOP_H + 1, LIST_W = 193, PAD_X = 17;
    private static final int DX = LIST_W + PAD_X, DR = W - PAD_X, DW = DR - DX;
    private static final int PX0 = 15, PW = W - 30;
    private static final int PF_LX = 17, PF_LW = 298, PF_RX = PF_LX + PF_LW + 10, PF_RW = W - 17 - PF_RX;
    private static final int SEG_H = 22, BTN_H = 22, INPUT_H = 24, ROW_H = 34, ITEM_H = 42, TD_H = 26, TH_H = 21;
    private static final int LOOT_STAT_H = 44;
    private static final int STAT_H = 64, HEAD_H = 41, HEAD_TXT = 32, FOOT_H = 106, KBAR_H = 40, CARD_HEAD = 48;
    private static final int FIELD_H = 36, PH_H = 14, CHIP_H = 20, PREVIEW_LH = 12, POP_ROWS = 8, POP_ROW_H = 14;
    private static final int LOOT_ROW_H = 31, SIDE_W = 187;
    private static final int MAX_HITS = 768;
    private static final long TOAST_MS = 1800;
    private static final int PAST_SESSIONS = 30;

    private static final int SC_ROSTER = 0, SC_PROFILE = 1, SC_SLIST = 2, SC_SESSION = 3, SC_FLOORS = 4, SC_LOOTPAGE = 5,
            SC_LOOT = 6, SC_PF = 7, SC_KLIST = 8, SC_KDETAIL = 9, SC_POP = 10, SC_KUUDRA = 11, SC_N = 12;

    private static final int A_NONE = 1, A_TAB = 2, A_LIVE = 3, A_SEARCH = 4, A_MODE = 5, A_FLOORNUM = 6, A_PLAYER = 7,
            A_NOTE = 8, A_KICK_ADD = 9, A_KICK_OPEN = 10, A_PFLOOR = 11, A_TIME = 12, A_COPY_SPLIT = 13,
            A_SESSION = 14, A_SFLOOR = 15, A_S_END = 16, A_S_START = 17, A_S_BACK = 18, A_MATE = 19,
            A_SET_TRACK = 20, A_SET_AUTO = 21, A_STEP = 22, A_FMODE = 23, A_PSIZE = 24, A_TILE = 25,
            A_COPY_PB = 26, A_COPY_BEST = 27, A_LOOT_MODE = 28, A_LOOT_TRACK = 29, A_LOOT_ARM = 30,
            A_LOOT_CANCEL = 31, A_LOOT_WIPE = 32, A_LOOT_TAB = 33, A_LOOT_SORT = 34, A_LOOT_SEARCH = 35,
            A_PF_TOGGLE = 37, A_SOUND_OPEN = 38, A_SOUND_PLAY = 39, A_SOUND_BOX = 40,
            A_PF_KIND = 41, A_PF_FRESH_ON = 42, A_TPL = 43, A_TPL_RESET = 44, A_PH = 45, A_PF_CLASS = 46,
            A_PF_STAT = 47, A_PF_TIME = 48, A_PF_RESET_CLASS = 49, A_PF_NOTE = 50, A_KB_TOGGLE = 51,
            A_KICK_ROW = 52, A_KICK_SEARCH = 53, A_KICK_SUBMIT = 54, A_KICK_PROFILE = 55, A_KICK_REMOVE = 56,
            A_KNOTE = 57, A_POP_ROW = 58, A_KS_MODE = 59, A_BAR = 60, A_S_MERGE = 61, A_S_UNDO = 62,
            A_LOOT_KIND = 63, A_KUUDRA_TIER = 64, A_KUUDRA_TRACK = 65;

    private static final int ST_IDLE = 0, ST_JVOL = 1, ST_JPITCH = 2, ST_JDELAY = 3, ST_FVOL = 4, ST_FPITCH = 5,
            ST_FREPS = 6, ST_FGAP = 7, ST_KVOL = 8, ST_KPITCH = 9;

    private static final String[] TABS = { "Players", "Sessions", "Floors", "Loot", "Party Finder", "Kicklist", "Kuudra" };
    private static final String[] LOOT_KINDS = { "Dungeons", "Kuudra" };
    private static final String[] MODES = { "F", "M" };
    private static final String[] NUMS = { "1", "2", "3", "4", "5", "6", "7" };
    private static final String[] TIMES = { "Real", "Tick" };
    private static final String[] FMODES = { "Normal", "Master" };
    private static final String[] SIZES = { "1", "2", "3", "4", "5" };
    private static final String[] PARTY = { "Solo", "2 players", "3 players", "4 players", "5 players" };
    private static final String[] BOSS = { "Bonzo", "Scarf", "Professor", "Thorn", "Livid", "Sadan", "Necron" };
    private static final String[] FLOOR_ORDER = { "M7", "M6", "M5", "M4", "M3", "M2", "M1", "F7", "F6", "F5", "F4", "F3", "F2", "F1", DungeonState.ENTRANCE };
    private static final int[] IDLE_STEPS = { 0, 30, 45, 60, 90, 120 };
    private static final String[] PRICE_MODES = { "Instasell", "Sell offer", "NPC" };
    private static final String[] LOOT_TYPES = { "Items", "Books", "Shards", "Essence" };
    private static final String[] LOOT_TABS = { "All", "Items", "Books", "Shards", "Essence" };
    private static final String[] LOOT_HEADS = { "Item", "Qty", "Each", "Value" };
    private static final String[] PF_KINDS = { "Runs tracked", "No runs yet" };
    private static final String[] KS_MODES = { "Join sound", "Different sound" };
    private static final String BOSS_ENTRY = "Boss Entry";
    private static final String FRESH_SAMPLE = "n00bslayer";
    private static final String SAMPLE_NAME = "SubscribeTo22yrs";
    private static final String SAMPLE_NOTE = "Carries clear | Good at 3-4 terms";
    private static TrackerPlayer sample;

    private static final DateTimeFormatter DATE12 = DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.US).withZone(ZoneId.systemDefault());
    private static final DateTimeFormatter DATE24 = DateTimeFormatter.ofPattern("MMM d, HH:mm", Locale.US).withZone(ZoneId.systemDefault());
    private static final DateTimeFormatter DAY  = DateTimeFormatter.ofPattern("MMM d", Locale.US).withZone(ZoneId.systemDefault());
    private static final DateTimeFormatter TIME12 = DateTimeFormatter.ofPattern("h:mm a", Locale.US).withZone(ZoneId.systemDefault());
    private static final DateTimeFormatter TIME24 = DateTimeFormatter.ofPattern("HH:mm", Locale.US).withZone(ZoneId.systemDefault());

    private static boolean tickMode;

    private final Screen parent;
    private final OpenAnim openAnim = new OpenAnim();
    private final String initialTarget;

    private static float lw = 0.5f;
    private float scale = 1f, base = 2f, tHead = 2f, tBig = 1.5f;
    private int ox, oy, vmx = -1, vmy = -1;
    private int clipX0, clipY0, clipX1 = W, clipY1 = H;

    private final int[] hx = new int[MAX_HITS], hy = new int[MAX_HITS], hw = new int[MAX_HITS], hh = new int[MAX_HITS];
    private final int[] ha = new int[MAX_HITS], hv = new int[MAX_HITS];
    private final Object[] ho = new Object[MAX_HITS];
    private int nh;

    private final int[] sPos = new int[SC_N], sMax = new int[SC_N];
    private final int[] sx = new int[SC_N], sy = new int[SC_N], sw = new int[SC_N], sh = new int[SC_N];
    private final boolean[] sOn = new boolean[SC_N];
    private final int[] scOrder = new int[SC_N];
    private int scCount, barDrag = -1, barGrab;
    private final int[] clipStack = new int[SC_N * 4];
    private int clipDepth;

    private boolean popBlock, drawingPop;
    private int popX, popY, popW, popH, popAlt;

    private int tab;
    private int floorIdx;
    private String selected;
    private boolean editingNote;

    private int sessionSel = -1;
    private String sessionFloor;
    private List<TrackerSession> pastSessions;
    private boolean sessionsLoading;
    private boolean mergeArmed;
    private record MergeUndo(long start, int runs, TrackerSession cur, TrackerSession prev) {}
    private static final List<MergeUndo> MERGE_UNDO = new ArrayList<>();
    private static final int MERGE_UNDO_MAX = 20;
    private List<Map.Entry<String, Integer>> teamSorted = List.of();
    private TrackerSession.Floor teamFor;
    private int teamRuns = -1;

    private int floorSel;
    private int partySize;

    private static boolean lootKuudra;
    private int kuudraTier = -1;
    private int lootTab;
    private int lootSort = 3;
    private boolean lootDesc = true;
    private boolean lootArmed;
    private long lootRefreshedAt;
    private int lootKey = Integer.MIN_VALUE;
    private List<LootRow> lootAll = List.of(), lootRows = List.of();
    private final int[] lootCounts = new int[5];
    private final double[] lootTypeValue = new double[4];
    private double lootTotal;
    private long lootDrops;
    private int lootUnpriced;
    private LootRow lootBest, lootCommon;

    private boolean pfFresh;
    private int pfClass;
    private int soundOpen = -1;
    private List<String> soundIds;
    private final List<String> soundMatches = new ArrayList<>();
    private boolean tplDirty, syncingTpl;

    private List<Kick> kickCache;
    private int kickKey;
    private List<FormattedCharSequence> preview = List.of();
    private String previewKey = "";
    private String kickSel;
    private boolean editingKickNote;
    private String pendingKickSelect;

    private EditBox searchBox, noteBox, kickBox, kickNoteBox, lootBox, soundBox, tplBox;

    private String toastA, toastB;
    private long toastAt;

    private List<TrackerPlayer> cachedVisible;
    private String cachedQuery;
    private int cachedRosterSize = -1, cachedFloorIdx = -1, cachedVersion = -1, cachedOnFloor;

    private final Map<String, List<String>> pbNames = new HashMap<>();
    private final Map<String, String[]> bestNames = new HashMap<>();

    private record LootRow(String name, String display, int qty, double each, double value, int type, int color,
                           ItemStack icon, String qtyText, String eachText, String valueText) {}

    private record Kick(String uuid, String name, TrackerPlayer player, long added) {}

    public TrackerScreen(Screen parent, String target, int tab) {
        super(Component.literal("Dungeon Tracker"));
        this.parent = parent;
        this.initialTarget = target == null || target.isBlank() ? null : target.trim().toLowerCase(Locale.ROOT);
        var s = DataStore.settings;
        this.tab = tab >= 0 ? tab : initialTarget != null ? TAB_PLAYERS : GuiUtil.clamp(s.trackerTab, 0, TABS.length - 1);
        floorIdx  = GuiUtil.clamp(s.trackerFloorIdx, 0, TrackerSplits.FLOORS.length - 1);
        floorSel  = floorIdx;
        partySize = GuiUtil.clamp(s.trackerPartySize, 1, 5);
        tickMode  = s.trackerTickMode;
    }

    @Override public boolean isPauseScreen()    { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override
    protected void init() {
        int gs = minecraft.getWindow().getGuiScale();
        float fit = Math.min(1f, Math.min((width - 16f) / W, (height - 16f) / H));
        float px = (float) Math.floor(fit * gs + 1e-4f);
        scale = px >= 1f ? px / gs : fit;
        base = gs * scale;
        lw = 1f / base;
        tHead = snap(2f, base);
        tBig  = snap(1.5f, base);
        ox = Math.round((width - W * scale) / 2f);
        oy = Math.round((height - H * scale) / 2f);

        searchBox   = remake(searchBox, 16, "Search players", initialTarget);
        noteBox     = remake(noteBox, 120, "Add a note", null);
        kickBox     = remake(kickBox, 16, "Search or add", null);
        kickNoteBox = remake(kickNoteBox, 120, "Why are they on the list?", null);
        lootBox     = remake(lootBox, 32, "Search drops", null);
        soundBox    = remake(soundBox, 128, "Search sounds", null);
        tplBox      = remake(tplBox, 256, null, null);
        searchBox.setResponder(v -> sPos[SC_ROSTER] = 0);
        kickBox.setResponder(v -> sPos[SC_KLIST] = 0);
        lootBox.setResponder(v -> sPos[SC_LOOT] = 0);
        soundBox.setResponder(this::filterSounds);
        tplBox.setResponder(v -> {
            if (syncingTpl) return;
            if (pfFresh) DataStore.settings.partyFinderJoinMessageFreshText = v;
            else DataStore.settings.partyFinderJoinMessageText = v;
            tplDirty = true;
        });
        syncTemplate();

        if (selected == null) {
            TrackerPlayer p = initialTarget == null ? null : TrackerStore.get(initialTarget);
            if ((p == null || p.runs <= 0) && initialTarget != null) p = bestMatch(initialTarget);
            if (p != null && p.runs > 0) {
                selected = p.name;
                if (p.runsOn(floor()) <= 0) floorIdx = floorIndex(topFloor(p));
            } else {
                List<TrackerPlayer> v = visible();
                if (!v.isEmpty()) selected = v.get(0).name;
            }
        }
        if (tab == TAB_LOOT) {
            lootRefreshedAt = System.currentTimeMillis();
            CroesusPrices.refresh();
        }
    }

    private EditBox remake(EditBox old, int max, String hint, String initial) {
        String value = old != null ? old.getValue() : initial == null ? "" : initial;
        boolean focused = old != null && old.isFocused();
        EditBox b = new EditBox(font, 0, 0, 100, 9, Component.empty());
        b.setBordered(false);
        b.setMaxLength(max);
        b.setTextColor(C_TEXT);
        b.setTextShadow(false);
        if (hint != null) b.setHint(Component.literal(hint).withStyle(st -> st.withColor(C_FAINT & 0xFFFFFF)));
        b.setValue(value);
        b.moveCursorToStart(false);
        addWidget(b);
        if (focused) focus(b);
        return b;
    }

    private static float snap(float size, float base) {
        return Math.max(1, Math.round(base * size)) / base;
    }

    private String floor() { return TrackerSplits.FLOORS[floorIdx]; }

    private static int floorIndex(String f) {
        for (int i = 0; i < TrackerSplits.FLOORS.length; i++) if (TrackerSplits.FLOORS[i].equals(f)) return i;
        return 13;
    }

    private String query() { return searchBox == null ? "" : searchBox.getValue().toLowerCase(Locale.ROOT).trim(); }

    private List<TrackerPlayer> visible() {
        String q = query();
        int size = TrackerStore.players.size();
        if (cachedVisible != null && q.equals(cachedQuery) && size == cachedRosterSize && floorIdx == cachedFloorIdx
                && cachedVersion == TrackerStore.floorsVersion) {
            return cachedVisible;
        }
        String f = floor();
        List<TrackerPlayer> out = new ArrayList<>();
        int onFloor = 0;
        for (TrackerPlayer p : TrackerStore.roster(f)) {
            if (p.name == null || p.runsOn(f) <= 0) continue;
            onFloor++;
            if (q.isEmpty() || p.name.contains(q)) out.add(p);
        }
        cachedOnFloor = onFloor;
        cachedVisible = out;
        cachedQuery = q;
        cachedRosterSize = size;
        cachedFloorIdx = floorIdx;
        cachedVersion = TrackerStore.floorsVersion;
        return out;
    }

    private TrackerPlayer bestMatch(String q) {
        String f = floor();
        TrackerPlayer best = null;
        for (TrackerPlayer p : TrackerStore.players.values()) {
            if (p.name == null || p.runs <= 0 || !p.name.contains(q)) continue;
            if (best == null || p.runsOn(f) > best.runsOn(f) || p.runsOn(f) == best.runsOn(f) && p.runs > best.runs) best = p;
        }
        return best;
    }

    private int rosterTotal() {
        int n = 0;
        for (TrackerPlayer p : TrackerStore.players.values()) if (p.runs > 0) n++;
        return n;
    }

    private void hit(int x, int y, int w, int h, int act, int v, Object o) {
        int x0 = Math.max(x, clipX0), y0 = Math.max(y, clipY0);
        int x1 = Math.min(x + w, clipX1), y1 = Math.min(y + h, clipY1);
        if (x1 <= x0 || y1 <= y0 || nh >= MAX_HITS) return;
        hx[nh] = x0; hy[nh] = y0; hw[nh] = x1 - x0; hh[nh] = y1 - y0;
        ha[nh] = act; hv[nh] = v; ho[nh] = o;
        nh++;
    }

    private boolean hov(int x, int y, int w, int h) {
        if (popBlock && !drawingPop && vmx >= popX && vmx < popX + popW && vmy >= popY && vmy < popY + popH) return false;
        return vmx >= Math.max(x, clipX0) && vmx < Math.min(x + w, clipX1)
            && vmy >= Math.max(y, clipY0) && vmy < Math.min(y + h, clipY1);
    }

    private int beginScroll(GuiGraphicsExtractor g, int id, int x, int y, int w, int h) {
        sOn[id] = true;
        if (scCount < SC_N) scOrder[scCount++] = id;
        sx[id] = x; sy[id] = y; sw[id] = w; sh[id] = h;
        sPos[id] = Math.max(0, Math.min(sMax[id], sPos[id]));
        g.enableScissor(x, y, x + w, y + h);
        int d = clipDepth++ * 4;
        clipStack[d] = clipX0; clipStack[d + 1] = clipY0; clipStack[d + 2] = clipX1; clipStack[d + 3] = clipY1;
        clipX0 = Math.max(clipX0, x); clipY0 = Math.max(clipY0, y);
        clipX1 = Math.min(clipX1, x + w); clipY1 = Math.min(clipY1, y + h);
        return y - sPos[id];
    }

    private void endScroll(GuiGraphicsExtractor g, int id, int endY) {
        int content = endY + sPos[id] - sy[id];
        sMax[id] = Math.max(0, content - sh[id]);
        g.disableScissor();
        int d = --clipDepth * 4;
        clipX0 = clipStack[d]; clipY0 = clipStack[d + 1]; clipX1 = clipStack[d + 2]; clipY1 = clipStack[d + 3];
        if (sMax[id] <= 0) return;
        int x = sx[id] + sw[id] - 5, barY = barY(id);
        boolean lit = barDrag == id || barDrag < 0 && hov(x - 3, sy[id], 8, sh[id]);
        SmoothShapes.rect(g, x, barY, x + 3, barY + barH(id), 1.5f, lit ? C_THUMB_LIT : C_THUMB);
        hit(x - 3, sy[id], 8, sh[id], A_BAR, id, null);
    }

    private int barH(int id) {
        int h = sh[id] - 6;
        return Math.max(16, h * h / Math.max(1, sMax[id] + sh[id]));
    }

    private int barY(int id) {
        return sy[id] + 3 + (sh[id] - 6 - barH(id)) * Math.min(sPos[id], sMax[id]) / sMax[id];
    }

    private void grabBar(int id, int my) {
        int y = barY(id), h = barH(id);
        boolean onThumb = my >= y && my < y + h;
        barDrag = id;
        barGrab = onThumb ? my - y : h / 2;
        if (!onThumb) dragBar(my);
    }

    private void dragBar(int my) {
        int id = barDrag, span = sh[id] - 6 - barH(id);
        if (!sOn[id] || sMax[id] <= 0 || span <= 0) return;
        sPos[id] = Math.max(0, Math.min(sMax[id], Math.round((my - barGrab - sy[id] - 3) * (float) sMax[id] / span)));
    }

    private void text(GuiGraphicsExtractor g, String s, int x, int y, int c) { g.text(font, s, x, y, c, false); }

    private void textR(GuiGraphicsExtractor g, String s, int r, int y, int c) { g.text(font, s, r - font.width(s), y, c, false); }

    private void textC(GuiGraphicsExtractor g, String s, int cx, int y, int c) { g.text(font, s, cx - font.width(s) / 2, y, c, false); }

    private float snapPx(float v) { return Math.round(v * base) / base; }

    private void scaled(GuiGraphicsExtractor g, String s, float x, float y, float k, int c) {
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(snapPx(x), snapPx(y));
        pose.scale(k, k);
        g.text(font, s, 0, 0, c, false);
        pose.popMatrix();
    }

    private int sw(String s, float k) { return Math.round(font.width(s) * k); }

    private int nameW(String s) { return font.width(Component.literal(s)); }

    private static String me() {
        String self = PartyTracker.selfName();
        return self == null ? "" : self.toLowerCase(Locale.ROOT);
    }

    private String fit(String s, int max) {
        if (font.width(s) <= max) return s;
        return font.plainSubstrByWidth(s, Math.max(0, max - font.width("..."))) + "...";
    }

    private int label(GuiGraphicsExtractor g, String s, float x, float y, int color) {
        g.text(font, s, Math.round(x), Math.round(y) - 1, color, false);
        return font.width(s);
    }

    private int labelW(String s) { return font.width(s); }

    private void labelR(GuiGraphicsExtractor g, String s, float r, float y, int color) {
        label(g, s, r - labelW(s), y, color);
    }

    private static void fillR(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int c) {
        SmoothShapes.rect(g, x, y, x + w, y + h, r, c);
    }

    private static void strokeR(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int c) {
        SmoothShapes.stroke(g, x, y, x + w, y + h, r, lw, c);
    }

    private static void box(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int fill, int border) {
        if (fill != 0) fillR(g, x, y, w, h, r, fill);
        if (border != 0) strokeR(g, x, y, w, h, r, border);
    }

    private static int mul(int c, float a) {
        if (a >= 1f) return c;
        return Math.round((c >>> 24) * a) << 24 | (c & 0xFFFFFF);
    }

    private static void hline(GuiGraphicsExtractor g, float x0, float x1, float y, int c) {
        SmoothShapes.rect(g, x0, y, x1, y + lw, 0f, c);
    }

    private static void vline(GuiGraphicsExtractor g, float x, float y0, float y1, int c) {
        SmoothShapes.rect(g, x, y0, x + lw, y1, 0f, c);
    }

    private static void dot(GuiGraphicsExtractor g, float cx, float cy, float r, int c) { SmoothShapes.disc(g, cx, cy, r, c); }

    private static int classColor(String c) {
        if (c == null) return C_TEXT2;
        return switch (c) {
            case "Healer"  -> 0xFFFF9ECF;
            case "Archer"  -> 0xFFFFB86B;
            case "Mage"    -> 0xFF8FD3FF;
            case "Tank"    -> 0xFF7FE0A6;
            case "Berserk" -> 0xFFFF8F8F;
            default        -> 0xFFC9D2E0;
        };
    }

    private static int splitColor(String n) {
        return switch (n) {
            case "Blood Open", "Dragons"    -> 0xFFE25B5B;
            case "Blood Clear", "Necron"    -> 0xFFFF7F7F;
            case "Boss Entry"               -> 0xFF8C8CFF;
            case "Portal"                   -> 0xFFFF80FF;
            case "Terracottas", "Terminals" -> 0xFFFFE46B;
            case "First Kill", "Undeads", "Guardians", "Dialogue" -> 0xFFFFE46B;
            case "Giants", "Goldor", "Phase 1" -> 0xFFFFB347;
            case "Maxor"                    -> 0xFFC77DDE;
            default                         -> 0xFF45C9C9;
        };
    }

    private static int band(long v, long[] b, int off) {
        if (v <= 0) return C_FAINT;
        if (b == null || b[off] <= 0) return C_TEXT;
        return v < b[off] ? C_GOOD : v < b[off + 1] ? C_OK : C_BAD;
    }

    private static int rate(double v, double good, double ok, boolean lowerBetter) {
        if (lowerBetter) return v < good ? C_GOOD : v < ok ? C_OK : C_BAD;
        return v > good ? C_GOOD : v > ok ? C_OK : C_BAD;
    }

    private static int scoreColor(double v) { return v >= 300 ? C_GOOD : v >= 270 ? C_OK : C_BAD; }

    private static String t(long ms) { return ms <= 0 ? "-" : TrackerSplits.fmt(ms); }

    private static String pct(int a, int b) { return b == 0 ? "-" : Math.round(a * 100.0 / b) + "%"; }

    private static String grouped(long v) { return String.format(Locale.US, "%,d", v); }

    private static String timeOf(long ms) {
        return (DataStore.settings.clock24Hour ? TIME24 : TIME12).format(Instant.ofEpochMilli(ms));
    }

    private static String dateOf(long ms) {
        return (DataStore.settings.clock24Hour ? DATE24 : DATE12).format(Instant.ofEpochMilli(ms));
    }

    private static String coins(double v) {
        if (v >= 1e9) return num(v / 1e9) + "b";
        if (v >= 1e6) return num(v / 1e6) + "m";
        if (v >= 1e3) return num(v / 1e3) + "k";
        return grouped(Math.round(v));
    }

    private static String plural(int count, String noun) {
        return count + " " + noun + (count == 1 ? "" : "s");
    }

    private static String num(double n) {
        return String.format(Locale.US, n < 10 ? "%.2f" : n < 100 ? "%.1f" : "%.0f", n);
    }

    private void searchIcon(GuiGraphicsExtractor g, float x, float y, int c) {
        SmoothShapes.ring(g, x + 4.2f, y + 4.2f, 2.6f, 3.8f, c);
        SmoothShapes.line(g, x + 7f, y + 7f, x + 9.2f, y + 9.2f, 1.3f, c);
    }

    private void pencilIcon(GuiGraphicsExtractor g, float x, float y, int c) {
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x + 5.5f, y + 4.5f);
        pose.rotate((float) (-Math.PI / 4));
        SmoothShapes.stroke(g, -3.6f, -1.5f, 4.2f, 1.5f, 0.8f, 1f, c);
        SmoothShapes.triangle(g, -3.6f, -1.5f, -3.6f, 1.5f, -5.6f, 0f, c);
        pose.popMatrix();
        SmoothShapes.line(g, x + 5.5f, y + 9.5f, x + 10f, y + 9.5f, 1f, c);
    }

    private void copyIcon(GuiGraphicsExtractor g, float x, float y, int c) {
        SmoothShapes.stroke(g, x + 3f, y + 3f, x + 9f, y + 9f, 1.4f, 1.1f, c);
        SmoothShapes.line(g, x + 1f, y + 6.2f, x + 1f, y + 2f, 1.1f, c);
        SmoothShapes.line(g, x + 2f, y + 1f, x + 6.3f, y + 1f, 1.1f, c);
    }

    private void chevronRight(GuiGraphicsExtractor g, float cx, float cy, int c) {
        SmoothShapes.line(g, cx - 1.4f, cy - 2.8f, cx + 1.4f, cy, 1.4f, c);
        SmoothShapes.line(g, cx + 1.4f, cy, cx - 1.4f, cy + 2.8f, 1.4f, c);
    }

    private void chevronDown(GuiGraphicsExtractor g, float cx, float cy, int c) {
        SmoothShapes.line(g, cx - 2.8f, cy - 1.4f, cx, cy + 1.4f, 1.5f, c);
        SmoothShapes.line(g, cx, cy + 1.4f, cx + 2.8f, cy - 1.4f, 1.5f, c);
    }

    private void checkIcon(GuiGraphicsExtractor g, float x, float y, int c) {
        SmoothShapes.line(g, x, y + 3f, x + 2.4f, y + 5.4f, 1.6f, c);
        SmoothShapes.line(g, x + 2.4f, y + 5.4f, x + 6.6f, y + 0.6f, 1.6f, c);
    }

    private void playIcon(GuiGraphicsExtractor g, float cx, float cy, int c) {
        SmoothShapes.triangle(g, cx - 2.2f, cy - 3.4f, cx - 2.2f, cy + 3.4f, cx + 3.4f, cy, c);
    }

    private void arrowIcon(GuiGraphicsExtractor g, float cx, float y, boolean down, int c) {
        SmoothShapes.line(g, cx, y, cx, y + 6f, 1.2f, c);
        float tip = down ? y + 6f : y, back = down ? y + 3.4f : y + 2.6f;
        SmoothShapes.line(g, cx - 2.4f, back, cx, tip, 1.2f, c);
        SmoothShapes.line(g, cx + 2.4f, back, cx, tip, 1.2f, c);
    }

    private int segBtnW(String l, String e) { return font.width(l) + 14 + (e == null ? 0 : 4 + font.width(e)); }

    private int segW(String[] labels, String[] extra) {
        int w = 4 + 2 * (labels.length - 1);
        for (int i = 0; i < labels.length; i++) w += segBtnW(labels[i], extra == null ? null : extra[i]);
        return w;
    }

    private int seg(GuiGraphicsExtractor g, int x, int y, int fillW, String[] labels, String[] extra,
                    int sel, int act, Object payload) {
        int n = labels.length, w = fillW > 0 ? fillW : segW(labels, extra);
        box(g, x, y, w, SEG_H, 7, C_SEG, C_LINE);
        float bx = x + 2, each = fillW > 0 ? (fillW - 4 - 2f * (n - 1)) / n : 0;
        for (int i = 0; i < n; i++) {
            String e = extra == null ? null : extra[i];
            float bw = fillW > 0 ? each : segBtnW(labels[i], e);
            int ix = Math.round(bx), iw = Math.round(bx + bw) - ix;
            boolean on = i == sel, over = hov(ix, y + 2, iw, SEG_H - 4);
            if (on) box(g, ix, y + 2, iw, SEG_H - 4, 5, C_GLASS3, C_LINE2);
            int tw = font.width(labels[i]) + (e == null ? 0 : 4 + font.width(e));
            int tx = ix + (iw - tw) / 2;
            text(g, labels[i], tx, y + 7, on || over ? C_TEXT : C_MUTED);
            if (e != null) text(g, e, tx + font.width(labels[i]) + 4, y + 7, on ? C_MUTED : C_FAINT);
            hit(ix, y + 2, iw, SEG_H - 4, act, i, payload);
            bx += bw + 2;
        }
        return w;
    }

    private static final int B_DEFAULT = 0, B_QUIET = 1, B_QUIET_RED = 2, B_PRIMARY = 3, B_CHIP = 4, B_DANGER_ON = 5;

    private int btnW(String s, boolean arrow) { return font.width(s) + 20 + (arrow ? 10 : 0); }

    private int btn(GuiGraphicsExtractor g, int x, int y, int h, String s, int style, boolean arrow, int act, int v, Object o) {
        int w = btnW(s, arrow);
        boolean over = hov(x, y, w, h);
        int fill, border, tc;
        switch (style) {
            case B_QUIET     -> { fill = over ? C_HOVER : 0; border = C_LINE; tc = over ? C_TEXT : C_TEXT2; }
            case B_QUIET_RED -> { fill = over ? C_HOVER : 0; border = C_LINE; tc = C_BAD; }
            case B_PRIMARY   -> { fill = over ? C_PRIMARY_HOVER : C_ACC; border = 0; tc = C_PRIMARY_TEXT; }
            case B_CHIP      -> { fill = over ? C_BAD_BG2 : C_BAD_BG; border = C_BAD_EDGE; tc = C_BAD; }
            case B_DANGER_ON -> { fill = C_BAD_ON; border = C_BAD_ON_EDGE; tc = C_BAD; }
            default          -> { fill = over ? C_BTN_HOVER : C_GLASS3; border = C_LINE2; tc = C_TEXT; }
        }
        box(g, x, y, w, h, 6.5f, fill, border);
        text(g, s, x + 10, y + (h - 8) / 2, tc);
        if (arrow) chevronRight(g, x + w - 13, y + h / 2f, tc);
        hit(x, y, w, h, act, v, o);
        return w;
    }

    private void toggle(GuiGraphicsExtractor g, int x, int y, boolean on, boolean disabled, int act, int v) {
        float a = disabled ? 0.35f : 1f;
        box(g, x, y, 23, 13, 6.5f, mul(on ? C_SW_ON : C_SW_OFF, a), mul(on ? C_SW_ON_EDGE : C_LINE2, a));
        dot(g, on ? x + 16.6f : x + 6.4f, y + 6.5f, 4.5f, mul(on ? 0xFFFFFFFF : C_KNOB, a));
        if (!disabled) hit(x, y, 23, 13, act, v, null);
    }

    private int stepper(GuiGraphicsExtractor g, int x, int y, int valW, String value, boolean disabled, int id) {
        int w = 36 + valW, h = SEG_H;
        float a = disabled ? 0.35f : 1f;
        box(g, x, y, w, h, 6.5f, mul(C_WELL, a), mul(C_LINE, a));
        boolean l = !disabled && hov(x, y, 18, h), r = !disabled && hov(x + w - 18, y, 18, h);
        if (l) SmoothShapes.rect(g, x + 1, y + 1, x + 18, y + h - 1, 5.5f, 0, 0, 5.5f, C_HOVER, C_HOVER, false, 0f);
        if (r) SmoothShapes.rect(g, x + w - 18, y + 1, x + w - 1, y + h - 1, 0, 5.5f, 5.5f, 0, C_HOVER, C_HOVER, false, 0f);
        int lc = mul(l ? C_TEXT : C_TEXT2, a), rc = mul(r ? C_TEXT : C_TEXT2, a);
        SmoothShapes.line(g, x + 6.5f, y + 11f, x + 11.5f, y + 11f, 1.4f, lc);
        SmoothShapes.line(g, x + w - 11.5f, y + 11f, x + w - 6.5f, y + 11f, 1.4f, rc);
        SmoothShapes.line(g, x + w - 9f, y + 8.5f, x + w - 9f, y + 13.5f, 1.4f, rc);
        textC(g, value, x + 18 + valW / 2, y + 7, mul(C_TEXT, a));
        if (!disabled) {
            hit(x, y, 18, h, A_STEP, id, -1);
            hit(x + w - 18, y, 18, h, A_STEP, id, 1);
        }
        return w;
    }

    private int schipW(String s, boolean check) { return font.width(s) + 18 + (check ? 11 : 0); }

    private int schip(GuiGraphicsExtractor g, int x, int y, int h, String s, boolean on, boolean disabled, int act, int v, Object o) {
        boolean check = on && !disabled;
        int w = schipW(s, check);
        float a = disabled ? 0.4f : 1f;
        boolean over = !disabled && hov(x, y, w, h);
        int fill = check ? C_ACC_SOFT : C_CHIP;
        int border = check ? C_ACC_EDGE : over ? C_LINE2 : C_LINE;
        int tc = check || over ? C_TEXT : C_MUTED;
        box(g, x, y, w, h, 6.5f, mul(fill, a), mul(border, a));
        int tx = x + 9;
        if (check) {
            checkIcon(g, x + 8, y + h / 2f - 3f, C_ACC);
            tx += 11;
        }
        text(g, s, tx, y + (h - 8) / 2, mul(tc, a));
        if (!disabled) hit(x, y, w, h, act, v, o);
        return w;
    }

    private void input(GuiGraphicsExtractor g, EditBox b, int x, int y, int w, int h, boolean icon, int act) {
        boolean f = b.isFocused();
        if (f) SmoothShapes.stroke(g, x - 2, y - 2, x + w + 2, y + h + 2, 9.5f, 2f, C_ACC_SOFT);
        box(g, x, y, w, h, 7.5f, C_WELL, f ? C_ACC_EDGE : C_LINE);
        int tx = x + 9;
        if (icon) {
            searchIcon(g, x + 8, y + (h - 10) / 2f, C_MUTED);
            tx = x + 23;
        }
        b.setX(tx);
        b.setY(y + (h - 8) / 2);
        b.setWidth(x + w - 8 - tx);
        b.extractRenderState(g, vmx, vmy, 0);
        hit(x, y, w, h, act, 0, b);
    }

    private int stats(GuiGraphicsExtractor g, int x, int y, int w, int h, String[] labels, String[] values,
                      int[] colors, String[] subs) {
        int n = labels.length;
        boolean compact = h < STAT_H;
        fillR(g, x, y, w, h, 10, C_LINE);
        float cw = (w - 2 - (n - 1)) / (float) n;
        float cx = x + 1;
        for (int i = 0; i < n; i++) {
            int x0 = Math.round(cx), x1 = i == n - 1 ? x + w - 1 : Math.round(cx + cw);
            float rl = i == 0 ? 9 : 0, rr = i == n - 1 ? 9 : 0;
            SmoothShapes.rect(g, x0, y + 1, x1, y + h - 1, rl, rr, rr, rl, C_STAT, C_STAT, false, 0f);
            int tx = x0 + 11, vy = compact ? y + h / 2 : y + 25;
            label(g, labels[i], tx, y + 11, C_MUTED);
            scaled(g, values[i], tx, vy, tBig, colors[i]);
            cx = x1 + 1;
            if (subs[i] == null) continue;
            if (!compact) text(g, fit(subs[i], x1 - x0 - 20), tx, vy + Math.round(8 * tBig * 1.45f) + 4, C_MUTED);
            else if (hov(x0, y, x1 - x0, h)) g.setTooltipForNextFrame(font, Component.literal(subs[i]), tipX(), tipY());
        }
        strokeR(g, x, y, w, h, 10, C_LINE);
        return y + h;
    }

    private int stats(GuiGraphicsExtractor g, int x, int y, int w, String[] labels, String[] values, int[] colors, String[] subs) {
        return stats(g, x, y, w, STAT_H, labels, values, colors, subs);
    }

    private void panel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        box(g, x, y, w, h, 10, C_GLASS2, C_LINE);
    }

    private int panelHead(GuiGraphicsExtractor g, int x, int y, int w, String title, String note) {
        text(g, title, x + 12, y + 12, C_TEXT);
        if (note != null) textR(g, note, x + w - 12, y + 12, C_MUTED);
        hline(g, x + 1, x + w - 1, y + HEAD_TXT - 1, C_LINE);
        return y + HEAD_TXT;
    }

    private void emptyPanel(GuiGraphicsExtractor g, int x, int y, int w, int h, String msg) {
        textC(g, fit(msg, w - 24), x + w / 2, y + (h - 8) / 2, C_MUTED);
    }

    private void emptyState(GuiGraphicsExtractor g, int cx, int cy, String title, String sub, String action, int act) {
        scaled(g, title, cx - sw(title, tBig) / 2f, cy - 26, tBig, C_TEXT);
        textC(g, sub, cx, cy - 4, C_MUTED);
        if (action != null) btn(g, cx - btnW(action, false) / 2, cy + 12, BTN_H, action, B_PRIMARY, false, act, 0, null);
    }

    private void tableRowBg(GuiGraphicsExtractor g, int x, int w, int ry, int i, boolean over) {
        if (over) fillR(g, x + 5, ry, w - 10, TD_H, 5, C_HOVER);
        else if (i > 0) hline(g, x + 5, x + w - 5, ry, C_ROWLINE);
    }

    private void toast(String a, String b) {
        toastA = a;
        toastB = b;
        toastAt = System.currentTimeMillis();
    }

    private void toast(String a) { toast(a, null); }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float delta) {
        g.fillGradient(0, 0, width, height, C_GROUND_TOP, C_GROUND_BOT);
        for (int i = 0; i < GLOW_COLOR.length; i++) {
            float[] q = GLOW_GEOM[i];
            SmoothShapes.radial(g, q[0] * width, q[1] * height, q[2] * width * 0.7f, q[3] * height * 0.7f, GLOW_COLOR[i]);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        nh = 0;
        scCount = 0;
        clipDepth = 0;
        clipX0 = 0; clipY0 = 0; clipX1 = W; clipY1 = H;
        for (int i = 0; i < SC_N; i++) sOn[i] = false;
        vmx = (int) Math.floor((mx - ox) / scale);
        vmy = (int) Math.floor((my - oy) / scale);
        popBlock = soundOpen >= 0 && popW > 0;
        drawingPop = false;
        syncKickSelection();

        openAnim.push(g, width / 2f, height / 2f);
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(ox, oy);
        pose.scale(scale, scale);

        SmoothShapes.halo(g, 0, 0, W, H, R, 44, C_SHADOW);
        fillR(g, 0, 0, W, H, R, C_GLASS);
        hline(g, R, W - R, 1, C_LINE);
        drawTop(g);
        switch (tab) {
            case TAB_PLAYERS      -> drawPlayers(g);
            case TAB_SESSIONS     -> drawSessions(g);
            case TAB_FLOORS       -> drawFloors(g);
            case TAB_LOOT         -> drawLoot(g);
            case TAB_PARTY_FINDER -> drawPartyFinder(g);
            case TAB_KUUDRA       -> drawKuudra(g);
            default               -> drawKicklist(g);
        }
        strokeR(g, 0, 0, W, H, R, C_LINE2);
        drawToast(g);

        pose.popMatrix();
        openAnim.pop(g);
        super.extractRenderState(g, mx, my, delta);
    }

    private void drawTop(GuiGraphicsExtractor g) {
        text(g, "§lDungeon Tracker", 15, 17, C_TEXT);
        int nx = 15 + font.width("§lDungeon Tracker") + 12, ny = 9, nh = 25;
        String kc = String.valueOf(DataStore.settings.kickList.size());
        int kcw = font.width(kc) + 8;
        int navW = 6 + 2 * (TABS.length - 1);
        for (int i = 0; i < TABS.length; i++) navW += font.width(TABS[i]) + 16 + (i == TAB_KICKLIST ? 6 + kcw : 0);
        box(g, nx, ny, navW, nh, 8, C_WELL, C_LINE);
        int bx = nx + 3;
        for (int i = 0; i < TABS.length; i++) {
            int bw = font.width(TABS[i]) + 16 + (i == TAB_KICKLIST ? 6 + kcw : 0);
            boolean on = i == tab, over = hov(bx, ny + 2, bw, nh - 4);
            if (on) box(g, bx, ny + 2, bw, nh - 4, 6, C_GLASS3, C_LINE2);
            text(g, TABS[i], bx + 8, ny + 9, on || over ? C_TEXT : C_MUTED);
            if (i == TAB_KICKLIST) {
                int cx = bx + 8 + font.width(TABS[i]) + 6;
                fillR(g, cx, ny + 7, kcw, 11, 5.5f, on ? C_BAD_ON : C_COUNT);
                text(g, kc, cx + 4, ny + 9, on ? C_BAD : C_MUTED);
            }
            hit(bx, ny + 2, bw, nh - 4, A_TAB, i, null);
            bx += bw + 2;
        }
        drawLivePill(g, nx + navW + 12);
        hline(g, 1, W - 1, TOP_H, C_LINE);
    }

    private void drawLivePill(GuiGraphicsExtractor g, int minX) {
        TrackerSession s = TrackerHooks.session;
        boolean tracking = DataStore.settings.tracker, live = tracking && s != null;
        String lead = !tracking ? "Tracking off" : live ? "Live" : "No session";
        List<String> parts = new ArrayList<>(3);
        if (live) {
            parts.add(plural(s.runs, "run"));
            parts.add(TrackerSplits.fmtLong(s.elapsedSecs()));
            if (s.scored > 0) parts.add(pct(s.sPlus, s.scored) + " S+");
        } else if (tracking) {
            parts.add("Starts on your next run");
        }
        int pw = 30 + font.width(lead);
        for (String p : parts) pw += 13 + font.width(p);
        while (pw > W - 12 - minX && !parts.isEmpty()) pw -= 13 + font.width(parts.remove(parts.size() - 1));
        int px = W - 12 - pw, py = 10, ph = 21;
        boolean over = hov(px, py, pw, ph);
        box(g, px, py, pw, ph, 10.5f, over ? C_HOVER : C_GLASS2, over ? C_LINE2 : C_LINE);
        float dx = px + 12, dy = py + ph / 2f;
        if (live) pulse(g, dx, dy);
        dot(g, dx, dy, 2.6f, live ? C_GOOD : C_FAINT);
        int x = px + 21;
        text(g, lead, x, py + 7, C_TEXT);
        x += font.width(lead);
        for (String p : parts) {
            vline(g, x + 6, py + 6, py + 15, C_LINE2);
            x += 13;
            text(g, p, x, py + 7, C_MUTED);
            x += font.width(p);
        }
        hit(px, py, pw, ph, A_LIVE, 0, null);
    }

    private void pulse(GuiGraphicsExtractor g, float cx, float cy) {
        float k = (float) (0.5 - 0.5 * Math.cos((System.currentTimeMillis() % 2000L) / 2000.0 * Math.PI * 2));
        SmoothShapes.disc(g, cx, cy, 5.2f + k * 1.9f, mul(C_GOOD_RING, 1f - 0.66f * k));
    }

    private void drawToast(GuiGraphicsExtractor g) {
        if (toastA == null) return;
        long age = System.currentTimeMillis() - toastAt;
        if (age > TOAST_MS) { toastA = null; return; }
        float a = Math.max(0.01f, Math.min(1f, Math.min(age / 200f, (TOAST_MS - age) / 200f)));
        float rise = (1f - Math.min(1f, age / 200f)) * 12f;
        String b = toastB == null ? null : fit(toastB, W - 160 - font.width(toastA));
        int w = font.width(toastA) + (b == null ? 0 : font.width(b)) + 22;
        int x = (W - w) / 2, y = Math.round((height - oy) / scale) - 36 + Math.round(rise);
        g.nextStratum();
        box(g, x, y, w, 22, 8, mul(C_TOAST, a), mul(C_LINE2, a));
        text(g, toastA, x + 11, y + 7, mul(C_TEXT, a));
        if (b != null) text(g, b, x + 11 + font.width(toastA), y + 7, mul(C_ACC, a));
    }

    private void drawPlayers(GuiGraphicsExtractor g) {
        vline(g, LIST_W, BODY, H - 1, C_LINE);
        int lx = 10, lw = LIST_W - 20;
        input(g, searchBox, lx, BODY + 12, lw, INPUT_H, true, A_SEARCH);

        int py = BODY + 12 + INPUT_H + 8;
        int mw = seg(g, lx, py, 0, MODES, null, floorIdx >= 7 ? 1 : 0, A_MODE, null);
        seg(g, lx + mw + 4, py, lw - mw - 4, NUMS, null, floorIdx % 7, A_FLOORNUM, null);
        int lineY = py + SEG_H + 8;
        hline(g, 1, LIST_W, lineY, C_LINE);

        List<TrackerPlayer> v = visible();
        String f = floor();
        label(g, "Players on " + f, 12, lineY + 10, C_MUTED);
        textR(g, query().isEmpty() ? String.valueOf(cachedOnFloor) : v.size() + " of " + cachedOnFloor, LIST_W - 12, lineY + 8, C_MUTED);

        int top = lineY + 21;
        int y = beginScroll(g, SC_ROSTER, 1, top, LIST_W - 1, H - 1 - top) + 5;
        for (TrackerPlayer p : v) {
            if (y + ROW_H >= clipY0 && y <= clipY1) rosterRow(g, p, f, 5, y, LIST_W - 10);
            y += ROW_H;
        }
        if (v.isEmpty()) {
            String msg = !query().isEmpty() ? "Nobody called “" + query() + "” on " + f
                    : rosterTotal() == 0 ? "No players tracked yet" : "No runs on " + f + " yet";
            textC(g, fit(msg, LIST_W - 24), LIST_W / 2, y + 18, C_MUTED);
            y += 44;
        }
        endScroll(g, SC_ROSTER, y + 5);
        drawProfile(g);
    }

    private void rosterRow(GuiGraphicsExtractor g, TrackerPlayer p, String f, int x, int y, int w) {
        boolean sel = p.name.equals(selected), over = hov(x, y, w, ROW_H);
        if (sel) box(g, x, y, w, ROW_H, 8, C_GLASS3, C_LINE2);
        else if (over) fillR(g, x, y, w, ROW_H, 8, C_HOVER);
        int runs = p.runsOn(f);
        String rs = runs > 0 ? plural(runs, "run") : "-";
        String ag = TrackerSplits.ago(p.lastRun);
        int rightW = Math.max(font.width(rs), font.width(ag));
        String name = fit(p.shown(), w - 26 - rightW);
        text(g, name, x + 7, y + 7, C_TEXT);
        if (p.note != null && !p.note.isBlank()) dot(g, x + 7 + nameW(name) + 5, y + 10.5f, 2f, C_NOTE);
        int sx = x + 7;
        if (p.clazz != null) {
            dot(g, sx + 2.25f, y + 23.5f, 2.25f, classColor(p.clazz));
            text(g, p.clazz, sx + 8, y + 20, C_MUTED);
            sx += 8 + font.width(p.clazz);
        }
        if (AutoKick.isListed(p.name)) {
            if (p.clazz != null) { text(g, " | ", sx, y + 20, C_FAINT); sx += font.width(" | "); }
            text(g, "Kicklist", sx, y + 20, C_BAD);
        }
        textR(g, rs, x + w - 7, y + 7, runs > 0 ? C_TEXT2 : C_FAINT);
        textR(g, ag, x + w - 7, y + 20, C_MUTED);
        hit(x, y, w, ROW_H, A_PLAYER, 0, p.name);
    }

    private void drawProfile(GuiGraphicsExtractor g) {
        int y = beginScroll(g, SC_PROFILE, LIST_W + 1, BODY, W - LIST_W - 2, H - 1 - BODY) + 14;
        TrackerPlayer p = selected == null ? null : TrackerStore.get(selected);
        if (p == null) {
            emptyState(g, DX + DW / 2, (BODY + H) / 2, "Pick a player", "Their splits, deaths and notes show up here", null, 0);
            endScroll(g, SC_PROFILE, y);
            return;
        }
        String f = floor();
        boolean self = p.name.equals(me()), listed = AutoKick.isListed(p.name);
        String action = listed ? "On kicklist" : "Add to kicklist";
        int aw = self ? 0 : btnW(action, listed);
        if (!self) btn(g, DR - aw, y, BTN_H, action, listed ? B_CHIP : B_QUIET, listed, listed ? A_KICK_OPEN : A_KICK_ADD, 0, p.shown());

        scaled(g, fit(p.shown(), (int) ((DW - aw - 16) / tHead)), DX, y + 1, tHead, C_TEXT);
        int subY = y + 24;
        int x = DX;
        if (p.clazz != null) {
            dot(g, x + 2.5f, subY + 3.5f, 2.5f, classColor(p.clazz));
            text(g, p.clazz, x + 8, subY, C_TEXT2);
            x = sep(g, x + 8 + font.width(p.clazz), subY);
        }
        String together = self ? plural(p.runs, "run") : plural(p.runs, "run") + " together";
        text(g, together, x, subY, C_MUTED);
        x = sep(g, x + font.width(together), subY);
        text(g, "Last run " + TrackerSplits.ago(p.lastRun), x, subY, C_MUTED);
        y += 37 + 12;

        y = noteRow(g, p, y, editingNote, noteBox, A_NOTE, "Add a note") + 12;
        y = playerStats(g, p, f, y) + 12;
        if (p.pre4Total > 0) y = roleStrip(g, p, y) + 12;
        y = splitsPanel(g, p, f, y);
        endScroll(g, SC_PROFILE, y + 18);
    }

    private int sep(GuiGraphicsExtractor g, int x, int y) {
        text(g, "|", x + 5, y, C_FAINT);
        return x + 10 + font.width("|");
    }

    private int noteRow(GuiGraphicsExtractor g, TrackerPlayer p, int y, boolean editing, EditBox b, int act, String hint) {
        int h = 29;
        box(g, DX, y, DW, h, 8, C_NOTE_BG, editing ? C_ACC_EDGE : C_NOTE_EDGE);
        pencilIcon(g, DX + 10, y + 9.5f, C_NOTE);
        if (editing) {
            String tip = "Enter to save | Esc to cancel";
            textR(g, tip, DR - 10, y + 11, C_MUTED);
            b.setX(DX + 28);
            b.setY(y + 11);
            b.setWidth(DW - 50 - font.width(tip));
            b.extractRenderState(g, vmx, vmy, 0);
        } else {
            boolean has = p != null && p.note != null && !p.note.isBlank();
            text(g, has ? fit(p.note, DW - 44) : hint, DX + 28, y + 11, has ? C_NOTE : C_FAINT);
        }
        hit(DX, y, DW, h, act, 0, editing ? b : null);
        return y + h;
    }

    private String topFloor(TrackerPlayer p) {
        String rf = null;
        int best = 0;
        for (String f : FLOOR_ORDER) {
            int n = p.runsOn(f);
            if (n > best) { best = n; rf = f; }
        }
        return rf;
    }

    private int playerStats(GuiGraphicsExtractor g, TrackerPlayer p, String f, int y) {
        String rf = f != null && p.runsOn(f) > 0 ? f : topFloor(p);
        TrackerPlayer.Agg run = rf == null ? null : p.agg(rf, TrackerSplits.RUN);
        long avg  = run == null ? 0 : tickMode ? run.tickMedian() : run.median();
        long best = run == null ? 0 : tickMode ? run.tickPb() : run.pb();
        double dpr = p.runs == 0 ? 0 : (double) p.deaths / p.runs;
        String first = f != null ? "Runs on " + f : "Runs together";
        String firstV = String.valueOf(f != null ? p.runsOn(f) : p.runs);
        String firstS = f != null ? p.runs + " on all floors" : playedList(p);
        String avgL = rf == null || rf.equals(f) ? "Avg run" : "Avg run on " + rf;
        return stats(g, DX, y, DW,
                new String[]{ first, "Deaths per run", avgL },
                new String[]{ firstV, String.format(Locale.US, "%.2f", dpr), avg > 0 ? TrackerSplits.fmt(avg) : "-" },
                new int[]{ C_TEXT, p.runs == 0 ? C_FAINT : rate(dpr, 0.25, 0.5, true),
                        avg > 0 ? band(avg, TrackerSplits.bands(rf, TrackerSplits.RUN), 0) : C_TEXT },
                new String[]{ firstS, plural(p.deaths, "death"), best > 0 ? "Best " + TrackerSplits.fmt(best) : "No full runs yet" });
    }

    private String playedList(TrackerPlayer p) {
        StringBuilder sb = new StringBuilder();
        for (String f : FLOOR_ORDER) {
            if (p.runsOn(f) <= 0) continue;
            if (!sb.isEmpty()) sb.append(" | ");
            sb.append(f);
        }
        return sb.toString();
    }

    private int roleStrip(GuiGraphicsExtractor g, TrackerPlayer p, int y) {
        int h = 24;
        box(g, DX, y, DW, h, 8, C_GLASS2, C_LINE);
        int x = DX + 11;
        dot(g, x + 2.25f, y + 12f, 2.25f, classColor("Berserk"));
        x += 8 + label(g, "As Berserk", x + 8, y + 10, C_MUTED) + 14;
        text(g, "i4", x, y + 8, C_TEXT);
        x += font.width("i4") + 6;
        double r = (double) p.pre4Hit / p.pre4Total;
        String v = Math.round(r * 100) + "%";
        text(g, v, x, y + 8, rate(r, 0.75, 0.5, false));
        x += font.width(v) + 6;
        text(g, p.pre4Hit + " of " + p.pre4Total + " hit", x, y + 8, C_MUTED);
        return y + h;
    }

    private int splitsPanel(GuiGraphicsExtractor g, TrackerPlayer p, String f, int y) {
        String[] rows = TrackerSplits.splitsFor(f);
        boolean has = p.runsOn(f) > 0;
        int bodyH = has ? 4 + TH_H + rows.length * TD_H + 5 : 44;
        panel(g, DX, y, DW, HEAD_H + bodyH);

        int tw = segW(TIMES, null);
        seg(g, DR - 12 - tw, y + 9, 0, TIMES, null, tickMode ? 1 : 0, A_TIME, null);
        List<String> keys = new ArrayList<>();
        List<String> counts = new ArrayList<>();
        for (String k : FLOOR_ORDER) {
            int n = p.runsOn(k);
            if (n > 0) { keys.add(k); counts.add(String.valueOf(n)); }
        }
        if (!keys.isEmpty()) {
            String[] k = keys.toArray(new String[0]);
            String[] c = counts.toArray(new String[0]);
            if (segW(k, c) > DW - 24 - tw - 10) c = null;
            seg(g, DX + 12, y + 9, 0, k, c, keys.indexOf(f), A_PFLOOR, k);
        }
        hline(g, DX + 1, DR - 1, y + HEAD_H - 1, C_LINE);

        int by = y + HEAD_H;
        if (!has) {
            emptyPanel(g, DX, by, DW, bodyH, "No runs with " + p.shown() + " on " + f);
            return by + bodyH;
        }
        int cAvg = DX + Math.round(DW * 0.596f), cBest = DX + Math.round(DW * 0.796f), cRuns = DX + Math.round(DW * 0.939f);
        int hy = by + 4 + 8;
        label(g, "Split", DX + 13, hy, C_MUTED);
        labelR(g, "Average", cAvg, hy, C_MUTED);
        labelR(g, "Best", cBest, hy, C_MUTED);
        labelR(g, "Runs", cRuns, hy, C_MUTED);
        int ry = by + 4 + TH_H;
        for (int i = 0; i < rows.length; i++) {
            String split = rows[i];
            TrackerPlayer.Agg a = p.agg(f, split);
            long[] b = TrackerSplits.bands(f, split);
            boolean tickOnly = TrackerSplits.isTickOnly(split);
            boolean na = !tickMode && tickOnly;
            long avg = a == null ? 0 : tickMode ? a.tickMedian() : a.median();
            long pb  = a == null ? 0 : tickMode ? a.tickPb() : a.pb();
            int cnt  = a == null ? 0 : tickMode || tickOnly ? a.tn : a.n;
            boolean over = hov(DX + 5, ry, DW - 10, TD_H);
            tableRowBg(g, DX, DW, ry, i, over);
            text(g, split, DX + 13, ry + 9, C_TEXT);
            if (tickOnly) label(g, "Tick only", DX + 19 + font.width(split), ry + 10, C_MUTED);
            textR(g, na ? "-" : t(avg), cAvg, ry + 9, na ? C_FAINT : band(avg, b, 0));
            textR(g, na ? "-" : t(pb), cBest, ry + 9, na ? C_FAINT : band(pb, b, tickOnly ? 0 : 2));
            textR(g, String.valueOf(cnt), cRuns, ry + 9, C_MUTED);
            if (over) copyIcon(g, DR - 22, ry + 8, C_MUTED);
            hit(DX + 5, ry, DW - 10, TD_H, A_COPY_SPLIT, i, null);
            ry += TD_H;
        }
        return by + bodyH;
    }

    private String splitLine(TrackerPlayer p, String f, String split) {
        TrackerPlayer.Agg a = p.agg(f, split);
        boolean tick = tickMode || TrackerSplits.isTickOnly(split);
        long avg = a == null ? 0 : tick ? a.tickMedian() : a.median();
        long pb  = a == null ? 0 : tick ? a.tickPb() : a.pb();
        return p.shown() + " " + f + " " + split + " avg " + t(avg) + " pb " + t(pb);
    }

    private TrackerSession shownSession() {
        if (sessionSel < 0) return TrackerHooks.session;
        return pastSessions != null && sessionSel < pastSessions.size() ? pastSessions.get(sessionSel) : null;
    }

    private MergeUndo mergeUndo(TrackerSession s) {
        if (s == null || pastSessions == null) return null;
        for (int i = MERGE_UNDO.size() - 1; i >= 0; i--) {
            MergeUndo u = MERGE_UNDO.get(i);
            if (u.start == s.startedAt && u.runs == s.runs) return u;
        }
        return null;
    }

    private void loadSessions() {
        if (pastSessions != null || sessionsLoading) return;
        sessionsLoading = true;
        long live = TrackerHooks.session == null ? -1 : TrackerHooks.session.startedAt;
        Background.IO.execute(() -> {
            List<TrackerSession> loaded = TrackerStore.loadSessions(TrackerSession.class, PAST_SESSIONS);
            loaded.removeIf(d -> d.startedAt == live);
            loaded.forEach(TrackerSession::upgradeLegacy);
            Minecraft.getInstance().execute(() -> {
                pastSessions = loaded;
                sessionsLoading = false;
            });
        });
    }

    private void drawSessions(GuiGraphicsExtractor g) {
        loadSessions();
        vline(g, LIST_W, BODY, H - 1, C_LINE);
        int footY = H - 1 - FOOT_H;
        hline(g, 1, LIST_W, footY, C_LINE);

        int y = beginScroll(g, SC_SLIST, 1, BODY, LIST_W - 1, footY - BODY) + 5;
        label(g, "Live", 12, y + 10, C_MUTED);
        y += 22;
        TrackerSession cur = TrackerHooks.session;
        if (cur != null) sessionItem(g, cur, true, -1, 5, y, LIST_W - 10);
        else {
            boolean sel = sessionSel < 0, over = hov(5, y, LIST_W - 10, ITEM_H);
            if (sel) box(g, 5, y, LIST_W - 10, ITEM_H, 8, C_GLASS3, C_LINE2);
            else if (over) fillR(g, 5, y, LIST_W - 10, ITEM_H, 8, C_HOVER);
            dot(g, 16, y + 13, 2.6f, C_FAINT);
            text(g, "No session running", 23, y + 9, C_TEXT);
            text(g, fit("Start one to track runs and XP", LIST_W - 30), 13, y + 25, C_MUTED);
            hit(5, y, LIST_W - 10, ITEM_H, A_SESSION, -1, null);
        }
        y += ITEM_H;
        label(g, "Past sessions", 12, y + 10, C_MUTED);
        y += 22;
        if (pastSessions == null) {
            text(g, "Loading", 13, y + 4, C_MUTED);
            y += 20;
        } else if (pastSessions.isEmpty()) {
            text(g, "None saved yet", 13, y + 4, C_MUTED);
            y += 20;
        } else {
            for (int i = 0; i < pastSessions.size(); i++) {
                if (y + ITEM_H >= clipY0 && y <= clipY1) sessionItem(g, pastSessions.get(i), false, i, 5, y, LIST_W - 10);
                y += ITEM_H;
            }
        }
        endScroll(g, SC_SLIST, y + 5);

        var s = DataStore.settings;
        int fy = footY + 8;
        switchRow(g, "Track runs", "Splits, deaths and teammates", fy, false, LIST_W - 10 - 23 - 6);
        toggle(g, LIST_W - 10 - 23, fy + 8, s.tracker, false, A_SET_TRACK, 0);
        fy += 30;
        switchRow(g, "Start automatically", "Begins on your first run", fy, !s.tracker, LIST_W - 10 - 23 - 6);
        toggle(g, LIST_W - 10 - 23, fy + 8, s.trackerAutoSession, !s.tracker, A_SET_AUTO, 0);
        fy += 30;
        int stepW = 36 + 40;
        switchRow(g, "End when idle", s.trackerSessionIdleMins > 0 ? "After this long" : "Ends manually",
                fy, !s.tracker, LIST_W - 10 - stepW - 6);
        stepper(g, LIST_W - 10 - stepW, fy + 4, 40,
                s.trackerSessionIdleMins == 0 ? "Never" : s.trackerSessionIdleMins + " min", !s.tracker, ST_IDLE);

        drawSessionDetail(g);
    }

    private void switchRow(GuiGraphicsExtractor g, String title, String sub, int y, boolean off, int right) {
        text(g, fit(title, right - 11), 11, y + 5, off ? mul(C_TEXT, 0.5f) : C_TEXT);
        text(g, fit(sub, right - 11), 11, y + 17, off ? mul(C_MUTED, 0.5f) : C_MUTED);
    }

    private void sessionItem(GuiGraphicsExtractor g, TrackerSession s, boolean live, int idx, int x, int y, int w) {
        boolean sel = sessionSel == idx, over = hov(x, y, w, ITEM_H);
        if (sel) box(g, x, y, w, ITEM_H, 8, C_GLASS3, C_LINE2);
        else if (over) fillR(g, x, y, w, ITEM_H, 8, C_HOVER);
        String title = live ? "Current session" : dateOf(s.startedAt);
        int tx = live ? x + 18 : x + 8;
        if (!s.floors.isEmpty()) textR(g, fit(s.floorsLabel(), x + w - 8 - tx - font.width(title) - 8), x + w - 8, y + 9, C_ACC);
        if (live) {
            pulse(g, x + 11, y + 13);
            dot(g, x + 11, y + 13, 2.6f, C_GOOD);
        }
        text(g, title, tx, y + 9, C_TEXT);
        long dur = live ? s.elapsedSecs() : Math.max(0, s.lastRunAt - s.startedAt) / 1000L;
        int bx = x + 8;
        String a = plural(s.runs, "run"), b = TrackerSplits.fmtLong(dur), c = pct(s.sPlus, s.scored) + " S+";
        text(g, a, bx, y + 25, C_MUTED);
        bx = sep(g, bx + font.width(a), y + 25);
        text(g, b, bx, y + 25, C_MUTED);
        bx += font.width(b);
        if (s.scored > 0 && bx + 12 + font.width(c) <= x + w - 8) text(g, c, sep(g, bx, y + 25), y + 25, C_MUTED);
        hit(x, y, w, ITEM_H, A_SESSION, idx, null);
    }

    private void drawSessionDetail(GuiGraphicsExtractor g) {
        int y = beginScroll(g, SC_SESSION, LIST_W + 1, BODY, W - LIST_W - 2, H - 1 - BODY) + 14;
        TrackerSession s = shownSession();
        boolean live = sessionSel < 0;
        if (s == null) {
            if (live) emptyState(g, DX + DW / 2, (BODY + H) / 2, "No session running",
                    "One starts on your next run | Sessions group your runs, XP and teammates", "Start session", A_S_START);
            endScroll(g, SC_SESSION, y);
            return;
        }
        if (!DataStore.settings.tracker) {
            box(g, DX, y, DW, 24, 7, C_OK_BG, C_OK_EDGE);
            text(g, "Run tracking is off, so new runs aren't recorded", DX + 10, y + 8, C_OK);
            y += 24 + 12;
        }
        List<String> fl = s.sortedFloors();
        if (sessionFloor == null || !s.floors.containsKey(sessionFloor)) sessionFloor = fl.isEmpty() ? null : fl.get(0);
        TrackerSession.Floor f = sessionFloor == null ? null : s.floors.get(sessionFloor);
        long dur = live ? s.elapsedSecs() : Math.max(0, s.lastRunAt - s.startedAt) / 1000L;

        String act = live ? "End session" : "Back to current";
        int aw = btnW(act, false);
        btn(g, DR - aw, y, BTN_H, act, B_QUIET, false, live ? A_S_END : A_S_BACK, 0, null);
        int ax = DR - aw - 6, left;
        if (pastSessions != null && sessionSel + 1 < pastSessions.size()) {
            String m = mergeArmed ? "Confirm merge" : "Merge with previous";
            int mw = btnW(m, false);
            btn(g, ax - mw, y, BTN_H, m, mergeArmed ? B_DANGER_ON : B_QUIET, false, A_S_MERGE, 0, null);
            ax -= mw + 6;
        }
        if (mergeUndo(s) != null) {
            String u = "Undo merge";
            int uw = btnW(u, false);
            btn(g, ax - uw, y, BTN_H, u, B_QUIET, false, A_S_UNDO, 0, null);
            ax -= uw + 6;
        }
        if (fl.size() > 1) {
            String[] keys = fl.toArray(new String[0]);
            String[] counts = new String[keys.length];
            for (int i = 0; i < keys.length; i++) counts[i] = String.valueOf(s.floors.get(keys[i]).runs);
            int w = segW(keys, counts);
            if (w > ax - DX - 120) {
                counts = null;
                w = segW(keys, null);
            }
            left = ax - w;
            seg(g, left, y, 0, keys, counts, fl.indexOf(sessionFloor), A_SFLOOR, keys);
        } else if (fl.size() == 1) {
            String k = fl.get(0);
            int w = font.width(k) + 18;
            left = ax - w;
            box(g, left, y + 3, w, 16, 8, C_GLASS3, C_LINE);
            text(g, k, left + 9, y + 7, C_TEXT2);
        } else left = ax;

        scaled(g, fit(live ? "Current session" : dateOf(s.startedAt), (int) ((left - DX - 10) / tHead)), DX, y + 1, tHead, C_TEXT);
        int subY = y + 24;
        if (live) {
            String a = "Started " + timeOf(s.startedAt);
            text(g, a, DX, subY, C_MUTED);
            int x = sep(g, DX + font.width(a), subY);
            text(g, "Last run " + (s.runs > 0 ? TrackerSplits.ago(s.lastRunAt) : "none yet"), x, subY, C_MUTED);
        } else {
            String a = plural(s.runs, "run"), b = TrackerSplits.fmtLong(dur), c = pct(s.sPlus, s.scored) + " S+";
            text(g, a, DX, subY, C_MUTED);
            int x = sep(g, DX + font.width(a), subY);
            text(g, b, x, subY, C_MUTED);
            if (s.scored > 0) text(g, c, sep(g, x + font.width(b), subY), subY, C_MUTED);
        }
        y += 37 + 12;

        if (f == null) {
            panel(g, DX, y, DW, 44);
            emptyPanel(g, DX, y, DW, 44, "No completed runs yet | Finish a run and it will show up here");
            endScroll(g, SC_SESSION, y + 62);
            return;
        }
        long[] rv = f.splits.get(TrackerSplits.RUN);
        long avgRun = rv != null && rv[0] > 0 ? rv[1] / rv[0] : f.runs == 0 ? 0 : f.totalRunSecs * 1000L / f.runs;
        y = stats(g, DX, y, DW,
                new String[]{ "Runs on " + sessionFloor, live ? "Elapsed" : "Duration", "Avg run", "S+ rate" },
                new String[]{ String.valueOf(f.runs), TrackerSplits.fmtLong(dur), t(avgRun), pct(f.sPlus, f.scored) },
                new int[]{ C_TEXT, C_TEXT, avgRun > 0 ? band(avgRun, TrackerSplits.bands(sessionFloor, TrackerSplits.RUN), 0) : C_TEXT,
                        f.scored == 0 ? C_TEXT : rate((double) f.sPlus / f.scored, 0.85, 0.65, false) },
                new String[]{ s.runs + " this session", TrackerSplits.fmtLong(f.totalRunSecs) + " in runs",
                        rv != null && rv[2] > 0 ? "Best " + t(rv[2]) : null, f.sPlus + " of " + plural(f.scored, "run") }) + 12;

        int cw = (DW - 12) / 2;
        int a = sessionSplits(g, f, DX, y, cw);
        int b = xpPanel(g, f, DX + cw + 12, y, DW - cw - 12);
        y = Math.max(a, b) + 12;
        y = teammates(g, f, y);
        endScroll(g, SC_SESSION, y + 18);
    }

    private int sessionSplits(GuiGraphicsExtractor g, TrackerSession.Floor f, int x, int y, int w) {
        List<String> rows = new ArrayList<>();
        for (String k : TrackerSplits.splitsFor(sessionFloor)) {
            long[] v = f.splits.get(k);
            if (v != null && v.length >= 3 && v[0] > 0) rows.add(k);
        }
        long[] lag = f.splits.get(TrackerSplits.LAG);
        if (lag != null && lag.length >= 3 && lag[0] > 0) rows.add(TrackerSplits.LAG);
        int h = HEAD_TXT + 4 + TH_H + rows.size() * TD_H + 5;
        panel(g, x, y, w, h);
        int by = panelHead(g, x, y, w, "Splits", "Real time");
        int cAvg = x + Math.round(w * 0.664f), cBest = x + Math.round(w * 0.95f);
        label(g, "Split", x + 13, by + 12, C_MUTED);
        labelR(g, "Average", cAvg, by + 12, C_MUTED);
        labelR(g, "Best", cBest, by + 12, C_MUTED);
        int ry = by + 4 + TH_H;
        for (int i = 0; i < rows.size(); i++) {
            String k = rows.get(i);
            long[] v = f.splits.get(k);
            long avg = v[1] / v[0];
            long[] b = TrackerSplits.bands(sessionFloor, k);
            boolean tickOnly = TrackerSplits.isTickOnly(k);
            if (i > 0) hline(g, x + 5, x + w - 5, ry, C_ROWLINE);
            text(g, k, x + 13, ry + 9, C_TEXT);
            if (tickOnly) label(g, "Tick", x + 19 + font.width(k), ry + 10, C_MUTED);
            textR(g, t(avg), cAvg, ry + 9, band(avg, b, 0));
            textR(g, t(v[2]), cBest, ry + 9, band(v[2], b, tickOnly ? 0 : 2));
            ry += TD_H;
        }
        return y + h;
    }

    private int xpPanel(GuiGraphicsExtractor g, TrackerSession.Floor f, int x, int y, int w) {
        int n = Math.max(1, f.xp.size());
        int h = HEAD_TXT + 4 + n * 25 + 4;
        panel(g, x, y, w, h);
        int ry = panelHead(g, x, y, w, "XP gained", null) + 4;
        int i = 0;
        if (f.xp.isEmpty()) {
            text(g, "None recorded", x + 12, ry + 9, C_MUTED);
            ry += 25;
        }
        for (Map.Entry<String, Long> e : f.xp.entrySet()) {
            if (i++ > 0) hline(g, x + 12, x + w - 12, ry, C_ROWLINE);
            fillR(g, x + 12, ry + 9.5f, 5, 5, 1.5f, classColor(e.getKey()));
            text(g, e.getKey(), x + 24, ry + 9, C_TEXT);
            textR(g, grouped(e.getValue()), x + w - 12, ry + 9, C_TEXT);
            ry += 25;
        }
        return y + h;
    }

    private int teammates(GuiGraphicsExtractor g, TrackerSession.Floor f, int y) {
        if (f.teammates.isEmpty()) return y;
        if (f != teamFor || f.runs != teamRuns) {
            List<Map.Entry<String, Integer>> l = new ArrayList<>(f.teammates.entrySet());
            l.sort(Map.Entry.<String, Integer>comparingByValue().reversed());
            teamSorted = l;
            teamFor = f;
            teamRuns = f.runs;
        }
        int h = HEAD_TXT + 4 + TH_H + teamSorted.size() * TD_H + 5;
        panel(g, DX, y, DW, h);
        int by = panelHead(g, DX, y, DW, "Teammates", plural(teamSorted.size(), "player"));
        int cClass = DX + Math.round(DW * 0.31f), cRuns = DX + Math.round(DW * 0.56f), cAvg = DX + Math.round(DW * 0.74f),
                cBest = DX + Math.round(DW * 0.915f);
        label(g, "Player", DX + 13, by + 12, C_MUTED);
        label(g, "Class", cClass, by + 12, C_MUTED);
        labelR(g, "Runs", cRuns, by + 12, C_MUTED);
        labelR(g, "Avg run", cAvg, by + 12, C_MUTED);
        labelR(g, "Best run", cBest, by + 12, C_MUTED);
        long[] b = TrackerSplits.bands(sessionFloor, TrackerSplits.RUN);
        String me = me();
        int ry = by + 4 + TH_H, i = 0;
        for (Map.Entry<String, Integer> e : teamSorted) {
            TrackerPlayer p = TrackerStore.get(e.getKey());
            boolean mine = e.getKey().equals(me);
            long[] r = mine ? f.splits.get(TrackerSplits.RUN) : f.mateRuns.get(e.getKey());
            boolean open = p != null && !mine;
            boolean over = open && hov(DX + 5, ry, DW - 10, TD_H);
            tableRowBg(g, DX, DW, ry, i, over);
            text(g, mine ? "You" : p != null ? p.shown() : e.getKey(), DX + 13, ry + 9, mine ? C_MUTED : C_TEXT);
            if (p != null && p.clazz != null) {
                dot(g, cClass + 2.25f, ry + 12.5f, 2.25f, classColor(p.clazz));
                text(g, p.clazz, cClass + 8, ry + 9, C_MUTED);
            } else text(g, "-", cClass, ry + 9, C_FAINT);
            textR(g, String.valueOf(e.getValue()), cRuns, ry + 9, C_TEXT);
            long avg = r == null || r[0] == 0 ? 0 : r[1] / r[0], pb = r == null ? 0 : r[2];
            textR(g, t(avg), cAvg, ry + 9, band(avg, b, 0));
            textR(g, t(pb), cBest, ry + 9, band(pb, b, 2));
            if (open) {
                chevronRight(g, DR - 17, ry + 13, over ? C_TEXT2 : C_FAINT);
                hit(DX + 5, ry, DW - 10, TD_H, A_MATE, -1, e.getKey());
            }
            ry += TD_H;
            i++;
        }
        return y + h;
    }

    private List<String> pbRows(String f) {
        return pbNames.computeIfAbsent(f, k -> {
            List<String> out = DungeonSplits.pbRows(k);
            DungeonSplits.addSumRows(out);
            return out;
        });
    }

    private void drawFloors(GuiGraphicsExtractor g) {
        int y = beginScroll(g, SC_FLOORS, 1, BODY, W - 2, H - 1 - BODY) + 13;
        String f = TrackerSplits.FLOORS[floorSel];
        boolean master = floorSel >= 7 && floorSel < 14;

        seg(g, PX0, y, 0, FMODES, null, master ? 1 : 0, A_FMODE, null);
        int zw = segW(SIZES, null);
        seg(g, PX0 + PW - zw, y, 0, SIZES, null, partySize - 1, A_PSIZE, null);
        labelR(g, "Party size", PX0 + PW - zw - 9, y + 8, C_MUTED);
        y += SEG_H + 10;

        int gap = 5, tiles = master ? 7 : 8;
        float tw = (PW - (tiles - 1f) * gap) / tiles;
        for (int i = 0; i < tiles; i++) {
            int idx = master ? 7 + i : i == 0 ? 14 : i - 1;
            String k = TrackerSplits.FLOORS[idx];
            TrackerStore.FloorAgg a = TrackerStore.floorAgg(k, partySize);
            int x = PX0 + Math.round(i * (tw + gap)), w = Math.round(PX0 + i * (tw + gap) + tw) - x;
            boolean on = idx == floorSel, over = hov(x, y, w, 59);
            box(g, x, y, w, 59, 9, on ? C_ACC_SOFT : over ? C_HOVER : C_GLASS2, on ? C_ACC_TILE : over ? C_LINE2 : C_LINE);
            boolean none = a == null || a.runs == 0;
            text(g, fit(k, w - 16), x + 8, y + 9, none ? C_FAINT : C_TEXT);
            text(g, fit(idx == 14 ? "The Watcher" : BOSS[idx % 7], w - 16), x + 8, y + 24, C_MUTED);
            TrackerStore.BestRun tb = none ? null : TrackerStore.bestRun(k, partySize);
            String meta = none ? "No runs" : plural(a.runs, "run") + " | " + (tb != null ? t(tb.real) : TrackerSplits.fmt(a.fastest * 1000L).replace(".00", ""));
            if (!none && font.width(meta) > w - 14) meta = plural(a.runs, "run");
            text(g, fit(meta, w - 14), x + 8, y + 42, none ? C_FAINT : C_TEXT2);
            hit(x, y, w, 59, A_TILE, idx, null);
        }
        y += 59 + 10;

        TrackerStore.FloorAgg a = TrackerStore.floorAgg(f, partySize);
        TrackerStore.BestRun br = TrackerStore.bestRun(f, partySize);
        if (a != null && a.runs > 0) {
            long fastest = br != null ? br.real : a.fastest * 1000L;
            y = stats(g, PX0, y, PW,
                    new String[]{ "Runs", "Fastest", "Average", "Slowest", "Avg score" },
                    new String[]{ String.valueOf(a.runs), t(fastest), t((long) (a.avgSecs * 1000)), t(a.slowest * 1000L),
                            a.scoreN == 0 ? "-" : String.valueOf(Math.round(a.avgScore)) },
                    new int[]{ C_TEXT, C_GOOD, C_TEXT, C_TEXT, a.scoreN == 0 ? C_FAINT : scoreColor(a.avgScore) },
                    new String[]{ PARTY[partySize - 1], null, null, null, null }) + 10;
        } else {
            List<String> others = new ArrayList<>();
            for (int n = 1; n <= 5; n++) {
                TrackerStore.FloorAgg o = n == partySize ? null : TrackerStore.floorAgg(f, n);
                if (o != null && o.runs > 0) others.add(partyLabel(n));
            }
            String msg = "No " + partyLabel(partySize) + " runs on " + f
                    + (others.isEmpty() ? "" : " | You have " + joinAnd(others) + " runs");
            panel(g, PX0, y, PW, 44);
            emptyPanel(g, PX0, y, PW, 44, msg);
            y += 44 + 10;
        }
        int cw = (PW - 12) / 2;
        int l = splitPbs(g, f, PX0, y, cw);
        int r = bestRun(g, f, br, PX0 + cw + 12, y, PW - cw - 12);
        endScroll(g, SC_FLOORS, Math.max(l, r) + 17);
    }

    private int pbRow(GuiGraphicsExtractor g, int x, int w, int ry, int i, String name, long real, long tick,
                      boolean marker, boolean total, int act, int v) {
        int h = total ? TD_H + 4 : TD_H;
        boolean over = hov(x + 5, ry, w - 10, h);
        int cReal = x + Math.round(w * 0.708f), cTick = x + Math.round(w * 0.91f);
        if (total) {
            hline(g, x + 5, x + w - 5, ry, C_LINE2);
            if (over) fillR(g, x + 5, ry + 1, w - 10, h - 1, 5, C_HOVER);
        } else tableRowBg(g, x, w, ry, i, over);
        int ty = ry + (total ? 13 : 9);
        if (total) {
            text(g, name, x + 13, ty, C_ACC);
            textR(g, t(real), cReal, ty, C_TEXT);
            textR(g, t(tick), cTick, ty, C_MUTED);
        } else {
            fillR(g, x + 13, ty + 1.5f, 5, 5, 1.5f, splitColor(name));
            text(g, name, x + 24, ty, marker ? C_MUTED : C_TEXT);
            if (marker) label(g, "Not in total", x + 30 + font.width(name), ty + 1, C_MUTED);
            textR(g, t(real), cReal, ty, marker ? C_MUTED : C_TEXT);
            textR(g, t(tick), cTick, ty, C_MUTED);
        }
        if (over) copyIcon(g, x + w - 23, ty - 1, C_MUTED);
        hit(x + 5, ry, w - 10, h, act, v, null);
        return ry + h;
    }

    private int splitPbs(GuiGraphicsExtractor g, String f, int x, int y, int w) {
        List<String> names = pbRows(f);
        boolean any = false;
        for (String n : names) {
            long[] pb = DataStore.getSplitPB(f, n);
            if (pb != null && (pb[0] > 0 || pb[1] > 0)) { any = true; break; }
        }
        if (!any) {
            panel(g, x, y, w, HEAD_TXT + 44);
            int by = panelHead(g, x, y, w, "Split PBs", null);
            emptyPanel(g, x, by, w, 44, "No split PBs on " + f + " yet");
            return y + HEAD_TXT + 44;
        }
        int h = HEAD_TXT + 4 + TH_H + names.size() * TD_H + TD_H + 4 + 5;
        panel(g, x, y, w, h);
        int by = panelHead(g, x, y, w, "Split PBs", "Best of each split, any run");
        label(g, "Split", x + 13, by + 12, C_MUTED);
        labelR(g, "Real", x + Math.round(w * 0.708f), by + 12, C_MUTED);
        labelR(g, "Tick", x + Math.round(w * 0.91f), by + 12, C_MUTED);
        int ry = by + 4 + TH_H;
        long sumReal = 0, sumTick = 0;
        for (int i = 0; i < names.size(); i++) {
            String n = names.get(i);
            long[] pb = DungeonSplits.splitPb(f, n);
            long real = pb == null ? 0 : pb[0], tick = pb == null ? 0 : pb[1];
            boolean marker = !DungeonSplits.inBestSplits(n);
            if (!marker) { sumReal += real; sumTick += tick; }
            ry = pbRow(g, x, w, ry, i, n, real, tick, marker, false, A_COPY_PB, i);
        }
        pbRow(g, x, w, ry, names.size(), "Best Splits", sumReal, sumTick, false, true, A_COPY_PB, -1);
        return y + h;
    }

    private int bestRun(GuiGraphicsExtractor g, String f, TrackerStore.BestRun br, int x, int y, int w) {
        if (br == null) {
            panel(g, x, y, w, HEAD_TXT + 44);
            int by = panelHead(g, x, y, w, "Best run", null);
            emptyPanel(g, x, by, w, 44, "Finish a " + partyLabel(partySize) + " run on " + f + " and your fastest one shows up here");
            return y + HEAD_TXT + 44;
        }
        String me = me();
        List<String> order = new ArrayList<>(br.party.keySet());
        order.sort(Comparator.comparingInt(n -> n.equals(me) ? 0 : 1));
        int rowsN = 1, cx = x + 12;
        for (String n : order) {
            int cw = nameW(chipLabel(n, me)) + 22;
            if (cx > x + 12 && cx + cw > x + w - 12) { cx = x + 12; rowsN++; }
            cx += cw + 4;
        }
        int chipsH = order.isEmpty() ? 0 : 8 + rowsN * 20 + (rowsN - 1) * 4 + 8 + 1;
        String[] names = runNames(f);
        int n = names.length + (names.length >= 3 ? 1 : 0) + 1;
        int headH = 42;
        int h = headH + chipsH + 4 + TH_H + n * TD_H + TD_H + 4 + 5;
        panel(g, x, y, w, h);

        text(g, "Best run", x + 12, y + 11, C_TEXT);
        text(g, t(br.real), x + 18 + font.width("Best run"), y + 11, C_GOOD);
        String sub = DAY.format(Instant.ofEpochMilli(br.at)) + " | " + plural(br.party.size(), "player")
                + (br.score > 0 ? " | Score " + br.score : "");
        text(g, sub, x + 12, y + 25, C_MUTED);
        hline(g, x + 1, x + w - 1, y + headH - 1, C_LINE);

        int by = y + headH;
        if (!order.isEmpty()) {
            cx = x + 12;
            int cy = by + 8;
            for (String name : order) {
                boolean mine = name.equals(me);
                String lbl = chipLabel(name, me);
                int cw = nameW(lbl) + 22;
                if (cx > x + 12 && cx + cw > x + w - 12) { cx = x + 12; cy += 24; }
                boolean over = !mine && hov(cx, cy, cw, 20);
                box(g, cx, cy, cw, 20, 6, over ? C_ACC_SOFT : C_CHIP, over ? C_ACC_EDGE : C_LINE);
                dot(g, cx + 9.5f, cy + 10, 2.25f, classColor(br.party.get(name)));
                text(g, lbl, cx + 15, cy + 6, mine ? C_MUTED : C_TEXT);
                if (!mine) hit(cx, cy, cw, 20, A_MATE, floorSel, name);
                cx += cw + 4;
            }
            by += chipsH;
            hline(g, x + 1, x + w - 1, by - 1, C_LINE);
        }
        label(g, "Split", x + 13, by + 12, C_MUTED);
        labelR(g, "Real", x + Math.round(w * 0.708f), by + 12, C_MUTED);
        labelR(g, "Tick", x + Math.round(w * 0.91f), by + 12, C_MUTED);
        int ry = by + 4 + TH_H, i = 0;
        for (int k = 0; k < names.length; k++) {
            ry = pbRow(g, x, w, ry, i++, names[k], runPart(br, names, br.reals, k), runPart(br, names, br.ticks, k), false, false, A_COPY_BEST, k);
            if (k == 1) ry = pbRow(g, x, w, ry, i++, DungeonSplits.SCORE_300, br.score300Real, br.score300Tick, true, false, A_COPY_BEST, -3);
            if (k == 2) ry = pbRow(g, x, w, ry, i++, BOSS_ENTRY, bestEntry(br.reals), bestEntry(br.ticks), true, false, A_COPY_BEST, -2);
        }
        pbRow(g, x, w, ry, i, "Run", br.real, br.tick, false, true, A_COPY_BEST, -1);
        return y + h;
    }

    private static String partyLabel(int n) {
        return n == 1 ? "solo" : n + "-player";
    }

    private static String joinAnd(List<String> parts) {
        if (parts.size() == 1) return parts.get(0);
        return String.join(", ", parts.subList(0, parts.size() - 1)) + " and " + parts.get(parts.size() - 1);
    }

    private static String chipLabel(String key, String me) {
        if (key.equals(me)) return "You";
        TrackerPlayer p = TrackerStore.get(key);
        return (p != null ? p.shown() : key);
    }

    private String[] runNames(String f) {
        return bestNames.computeIfAbsent(f, k -> DungeonSplits.splitNames(k).toArray(new String[0]));
    }

    private static long runPart(TrackerStore.BestRun br, String[] names, long[] v, int k) {
        return k < br.names.length && k < v.length && names[k].equals(br.names[k]) ? v[k] : 0;
    }

    private static long bestEntry(long[] v) {
        long s = 0;
        for (int i = 0; i < 3 && i < v.length; i++) {
            if (v[i] <= 0) return 0;
            s += v[i];
        }
        return s;
    }

    private static int lootType(String cat) {
        return switch (cat) {
            case "BOOK"    -> 1;
            case "SHARD"   -> 2;
            case "ESSENCE" -> 3;
            default        -> 0;
        };
    }

    private static int rarityColor(String name, String cat) {
        return switch (cat) {
            case "UNCOMMON"                -> 0xFF55FF55;
            case "RARE"                    -> 0xFF6B6BFF;
            case "EPIC"                    -> 0xFFB94FD0;
            case "LEGENDARY"               -> 0xFFFFAA00;
            case "MYTHIC"                  -> 0xFFFF55FF;
            case "DIVINE"                  -> 0xFF55FFFF;
            case "SPECIAL", "VERY_SPECIAL" -> 0xFFFF5555;
            case "ESSENCE"                 -> 0xFFD4D7DD;
            case "SHARD"                   -> tierColor(CroesusPrices.tier(name));
            case "BOOK"                    -> CroesusPrices.ultimateBook(name) ? 0xFFFF55FF : 0xFF6B6BFF;
            default                        -> 0xFFFFFFFF;
        };
    }

    private static int tierColor(String tier) {
        if (tier == null) return 0xFF5CE1D0;
        return switch (tier) {
            case "UNCOMMON"  -> 0xFF55FF55;
            case "RARE"      -> 0xFF6B6BFF;
            case "EPIC"      -> 0xFFB94FD0;
            case "LEGENDARY" -> 0xFFFFAA00;
            case "MYTHIC"    -> 0xFFFF55FF;
            default          -> 0xFFFFFFFF;
        };
    }

    private void rebuildLoot() {
        Map<String, Integer> loot = lootKuudra ? KuudraTracker.data.loot : DataStore.croesusLoot;
        int key = lootKuudra ? KuudraTracker.version * 31 + 1 : DataStore.croesusLoot.hashCode() * 31 + DataStore.croesusRuns;
        key = key * 31 + CroesusPrices.version();
        key = key * 31 + DataStore.settings.croesusPriceMode;
        key = key * 31 + lootTab;
        key = key * 31 + lootSort * 2 + (lootDesc ? 1 : 0);
        key = key * 31 + lootBox.getValue().hashCode();
        if (key == lootKey) return;
        lootKey = key;

        List<LootRow> all = new ArrayList<>();
        Arrays.fill(lootCounts, 0);
        Arrays.fill(lootTypeValue, 0);
        lootTotal = 0;
        lootDrops = 0;
        lootUnpriced = 0;
        for (Map.Entry<String, Integer> e : loot.entrySet()) {
            String name = e.getKey();
            int qty = e.getValue();
            String cat = CroesusPrices.category(name);
            int type = lootType(cat);
            double each = CroesusPrices.value(name), v = each * qty;
            String display = CroesusPrices.displayName(name);
            all.add(new LootRow(name, display, qty, each, v, type, rarityColor(name, cat), CroesusIcons.icon(name),
                    "×" + grouped(qty), each > 0 ? coins(each) : "-", v > 0 ? coins(v) : "-"));
            lootCounts[0]++;
            lootCounts[type + 1]++;
            lootTypeValue[type] += v;
            lootTotal += v;
            if (type != 3) lootDrops += qty;
            if (each <= 0) lootUnpriced++;
        }
        lootAll = all;
        lootBest = null;
        lootCommon = null;
        for (LootRow r : all) {
            if (r.each() > 0 && (lootBest == null || r.each() > lootBest.each())) lootBest = r;
            if (r.type() != 3 && (lootCommon == null || r.qty() > lootCommon.qty())) lootCommon = r;
        }
        String q = lootBox.getValue().strip().toLowerCase(Locale.ROOT);
        List<LootRow> rows = new ArrayList<>();
        for (LootRow r : all) {
            if ((lootTab == 0 || r.type() == lootTab - 1) && r.display().toLowerCase(Locale.ROOT).contains(q)) rows.add(r);
        }
        Comparator<LootRow> byValue = Comparator.comparingDouble(LootRow::value);
        Comparator<LootRow> c = switch (lootSort) {
            case 0  -> Comparator.comparing(LootRow::display, String.CASE_INSENSITIVE_ORDER);
            case 1  -> Comparator.comparingInt(LootRow::qty);
            case 2  -> Comparator.comparingDouble(LootRow::each);
            default -> byValue;
        };
        rows.sort((lootDesc ? c.reversed() : c).thenComparing(byValue.reversed()));
        lootRows = rows;
    }

    private void drawLoot(GuiGraphicsExtractor g) {
        long now = System.currentTimeMillis();
        if (now - lootRefreshedAt > 30_000L) {
            lootRefreshedAt = now;
            CroesusPrices.refresh();
        }
        rebuildLoot();
        var s = DataStore.settings;
        int y = beginScroll(g, SC_LOOTPAGE, 1, BODY, W - 2, H - 1 - BODY) + 13;
        int mode = Math.floorMod(s.croesusPriceMode, PRICE_MODES.length);
        var kd = KuudraTracker.data;
        boolean tracking = lootKuudra ? s.kuudraTracker : s.croesusTracker;
        if (lootKuudra) {
            double keys = KuudraTracker.keysSpent(), kis = KuudraTracker.kismetsSpent(), profit = lootTotal - keys - kis;
            int chests = kd.free + kd.paid;
            y = stats(g, PX0, y, PW, LOOT_STAT_H,
                    new String[]{ "Profit", "Per chest", "Total value", "Costs", "Chests" },
                    new String[]{ (profit < 0 ? "-" : "") + coins(Math.abs(profit)), (profit < 0 ? "-" : "") + coins(Math.abs(profit) / Math.max(1, chests)),
                            coins(lootTotal), coins(keys + kis), grouped(chests) },
                    new int[]{ profit < 0 ? C_BAD : C_GOOD, C_TEXT, C_TEXT, C_BAD, C_TEXT },
                    new String[]{ "Total value minus keys and Kismet Feathers", null, null,
                            "Keys " + coins(keys) + " | " + plural(kd.kismets, "Kismet Feather") + " " + coins(kis),
                            plural(kd.free, "free chest") + " | " + plural(kd.paid, "paid chest") }) + 10;
        } else {
            int per = Math.max(1, DataStore.croesusRuns);
            double kis = DataStore.croesusKismets * CroesusPrices.buy("KISMET_FEATHER");
            y = stats(g, PX0, y, PW, LOOT_STAT_H,
                    new String[]{ "Total value", "Per run", "Runs", "Drops", "Kismet cost" },
                    new String[]{ coins(lootTotal), coins(lootTotal / per), grouped(DataStore.croesusRuns), grouped(lootDrops), coins(kis) },
                    new int[]{ C_GOOD, C_TEXT, C_TEXT, C_TEXT, C_BAD },
                    new String[]{ null, null, "Claimed at Croesus", "Excluding essence", plural(DataStore.croesusKismets, "Kismet Feather") + " used" }) + 10;
        }

        int kw = seg(g, PX0, y, 0, LOOT_KINDS, null, lootKuudra ? 1 : 0, A_LOOT_KIND, null);
        int pw = kw + 8 + seg(g, PX0 + kw + 8, y, 0, PRICE_MODES, null, mode, A_LOOT_MODE, null);
        int rx = PX0 + PW, right;
        if (lootArmed) {
            int w1 = btnW("Wipe loot", false), w0 = btnW("Cancel", false);
            String msg1 = "Wipe all loot?", msg2 = lootKuudra ? " Clears every drop and the chest count" : " Clears every drop and the run count";
            int cw = 12 + font.width(msg1) + font.width(msg2) + 10 + w0 + 6 + w1 + 4;
            box(g, rx - cw, y - 3, cw, 28, 8, C_BAD_BG, C_BAD_EDGE);
            text(g, msg1, rx - cw + 12, y + 7, C_BAD);
            text(g, msg2, rx - cw + 12 + font.width(msg1), y + 7, C_TEXT);
            btn(g, rx - 4 - w1 - 6 - w0, y, BTN_H, "Cancel", B_DEFAULT, false, A_LOOT_CANCEL, 0, null);
            btn(g, rx - 4 - w1, y, BTN_H, "Wipe loot", B_DANGER_ON, false, A_LOOT_WIPE, 0, null);
            right = rx - cw;
        } else {
            boolean empty = lootKuudra ? kd.loot.isEmpty() && kd.free + kd.paid + kd.kismets == 0
                    : DataStore.croesusLoot.isEmpty() && DataStore.croesusRuns + DataStore.croesusKismets == 0;
            int rw = btnW("Reset all", false);
            if (empty) {
                box(g, rx - rw, y, rw, BTN_H, 6.5f, 0, mul(C_LINE, 0.4f));
                text(g, "Reset all", rx - rw + 10, y + 7, mul(C_BAD, 0.4f));
            } else btn(g, rx - rw, y, BTN_H, "Reset all", B_QUIET_RED, false, A_LOOT_ARM, 0, null);
            int tx = rx - rw - 12 - 23;
            toggle(g, tx, y + 4, tracking, false, A_LOOT_TRACK, 0);
            String tl = lootKuudra ? "Track Kuudra" : "Track loot";
            textR(g, tl, tx - 8, y + 7, C_TEXT2);
            right = tx - 8 - font.width(tl);
        }
        long at = CroesusPrices.pricedAt();
        int down = CroesusPrices.down();
        String status = down != 0 ? "Couldn't reach " + CroesusPrices.downNames(down) + ", retrying"
                : at == 0 ? "Loading prices" : "Prices updated " + timeOf(at);
        text(g, fit(status, right - (PX0 + pw + 12) - 12), PX0 + pw + 12, y + 7, down != 0 ? C_BAD : C_MUTED);
        y += SEG_H + 10;
        if (!tracking) {
            box(g, PX0, y, PW, 24, 7, C_OK_BG, C_OK_EDGE);
            text(g, lootKuudra ? "Kuudra tracking is off, so new Kuudra chests aren't counted"
                    : "Loot tracking is off, so new Croesus claims aren't counted", PX0 + 10, y + 8, C_OK);
            y += 24 + 10;
        }
        if (lootAll.isEmpty()) {
            panel(g, PX0, y, PW, 58);
            textC(g, "No loot tracked yet", PX0 + PW / 2, y + 16, C_MUTED);
            textC(g, lootKuudra ? "Open Kuudra chests and every drop shows up here"
                    : "Claim chests at Croesus and every drop shows up here", PX0 + PW / 2, y + 32, C_MUTED);
            endScroll(g, SC_LOOTPAGE, y + 58 + 17);
            return;
        }
        int tableW = PW - 10 - SIDE_W;
        List<FormattedCharSequence> warn = lootWarn();
        int sideH = lootSideH(warn);
        int tableH = Math.max(H - 18 - (y + sPos[SC_LOOTPAGE]), sideH);
        lootTable(g, PX0, y, tableW, tableH);
        lootSide(g, PX0 + tableW + 10, y, SIDE_W, sideH, warn);
        endScroll(g, SC_LOOTPAGE, y + tableH + 17);
    }

    private void lootTable(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        panel(g, x, y, w, h);
        int tx = x + 9, ty = y + 8;
        for (int i = 0; i < LOOT_TABS.length; i++) {
            String cnt = String.valueOf(lootCounts[i]);
            int bw = font.width(LOOT_TABS[i]) + 4 + font.width(cnt) + 14;
            boolean on = i == lootTab, over = hov(tx, ty, bw, 20);
            if (on) box(g, tx, ty, bw, 20, 6, C_GLASS3, C_LINE2);
            text(g, LOOT_TABS[i], tx + 7, ty + 6, on || over ? C_TEXT : C_MUTED);
            text(g, cnt, tx + 7 + font.width(LOOT_TABS[i]) + 4, ty + 6, on ? C_MUTED : C_FAINT);
            hit(tx, ty, bw, 20, A_LOOT_TAB, i, null);
            tx += bw + 3;
        }
        input(g, lootBox, x + w - 9 - 129, y + 6, 129, 24, true, A_LOOT_SEARCH);
        hline(g, x + 1, x + w - 1, y + 36, C_LINE);

        int hy = y + 37 + 4 + 8;
        int[] rights = { 0, x + Math.round(w * 0.67f), x + Math.round(w * 0.82f), x + w - 16 };
        for (int i = 0; i < 4; i++) {
            boolean on = lootSort == i;
            int lw = labelW(LOOT_HEADS[i]) + (on ? 8 : 0);
            int lx = i == 0 ? x + 13 : rights[i] - lw;
            boolean over = hov(lx - 4, hy - 6, lw + 8, 18);
            label(g, LOOT_HEADS[i], lx, hy, on || over ? C_TEXT : C_MUTED);
            if (on) arrowIcon(g, lx + labelW(LOOT_HEADS[i]) + 5, hy - 0.5f, lootDesc, C_ACC);
            hit(lx - 4, hy - 6, lw + 8, 18, A_LOOT_SORT, i, null);
        }
        int top = y + 37 + 4 + TH_H;
        int ry = beginScroll(g, SC_LOOT, x + 1, top, w - 2, y + h - 5 - top);
        for (int i = 0; i < lootRows.size(); i++) {
            LootRow r = lootRows.get(i);
            if (ry + LOOT_ROW_H >= clipY0 && ry <= clipY1) {
                boolean over = hov(x + 5, ry, w - 10, LOOT_ROW_H);
                if (over) fillR(g, x + 5, ry, w - 10, LOOT_ROW_H, 5, C_HOVER);
                else if (i > 0) hline(g, x + 5, x + w - 5, ry, C_ROWLINE);
                lootItem(g, r, x + 13, ry + 5, 21);
                text(g, fit(r.display(), rights[1] - font.width(r.qtyText()) - 14 - (x + 42)), x + 42, ry + 12, r.color());
                textR(g, r.qtyText(), rights[1], ry + 12, C_MUTED);
                textR(g, r.eachText(), rights[2], ry + 12, r.each() > 0 ? C_MUTED : C_FAINT);
                textR(g, r.valueText(), rights[3], ry + 12, r.value() > 0 ? C_TEXT : C_FAINT);
            }
            ry += LOOT_ROW_H;
        }
        if (lootRows.isEmpty()) {
            textC(g, "No drops match “" + lootBox.getValue().strip() + "”", x + w / 2, ry + 18, C_MUTED);
            ry += 44;
        }
        endScroll(g, SC_LOOT, ry + 4);
    }

    private void lootItem(GuiGraphicsExtractor g, LootRow r, int x, int y, int size) {
        box(g, x, y, size, size, size > 24 ? 7 : 5, C_ICON_BG, C_LINE);
        if (r.icon().isEmpty()) {
            textC(g, r.display().substring(0, 1), x + size / 2, y + (size - 8) / 2, r.color());
            return;
        }
        float k = size > 24 ? 1.5f : 1f;
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(snapPx(x + (size - 16 * k) / 2f), snapPx(y + (size - 16 * k) / 2f));
        pose.scale(k, k);
        g.item(r.icon(), 0, 0);
        pose.popMatrix();
    }

    private List<FormattedCharSequence> lootWarn() {
        if (lootUnpriced <= 0) return List.of();
        return font.split(Component.literal(lootUnpriced + (lootUnpriced > 1 ? " drops have" : " drop has") + " no "
                + (DataStore.settings.croesusPriceMode == 2 ? "NPC " : "") + "price and "
                + (lootUnpriced > 1 ? "are" : "is") + " left out of the total"), SIDE_W - 36);
    }

    private static int lootSideH(List<FormattedCharSequence> warn) {
        return 10 + 17 + 42 + 10 + 17 + 32 + 10 + 14 + 4 * 22 + (warn.isEmpty() ? 0 : 6 + warn.size() * 11) + 10;
    }

    private void lootSide(GuiGraphicsExtractor g, int x, int y, int w, int h, List<FormattedCharSequence> warn) {
        panel(g, x, y, w, h);
        int sy = y + 10;
        label(g, "Best drop", x + 12, sy + 1, C_MUTED);
        sy += 17;
        if (lootBest != null) {
            lootItem(g, lootBest, x + 12, sy, 31);
            text(g, fit(lootBest.display(), w - 60), x + 51, sy + 6, lootBest.color());
            text(g, fit(coins(lootBest.each()) + " each | ×" + grouped(lootBest.qty()), w - 63), x + 51, sy + 19, C_MUTED);
        } else text(g, "Nothing has a price yet", x + 12, sy + 10, C_FAINT);
        sy += 42;
        hline(g, x + 1, x + w - 1, sy, C_LINE);
        sy += 10;
        label(g, "Most common", x + 12, sy + 1, C_MUTED);
        sy += 17;
        if (lootCommon != null) {
            lootItem(g, lootCommon, x + 12, sy, 21);
            String q = "×" + grouped(lootCommon.qty());
            text(g, fit(lootCommon.display(), w - 62 - font.width(q)), x + 40, sy + 7, lootCommon.color());
            textR(g, q, x + w - 12, sy + 7, C_TEXT);
        } else text(g, "-", x + 12, sy + 7, C_FAINT);
        sy += 32;
        hline(g, x + 1, x + w - 1, sy, C_LINE);
        sy += 10;
        label(g, "Value by type", x + 12, sy + 1, C_MUTED);
        sy += 14;
        for (int i = 0; i < 4; i++) {
            if (i > 0) hline(g, x + 12, x + w - 12, sy, C_ROWLINE);
            double v = lootTypeValue[i], p = lootTotal > 0 ? v / lootTotal * 100 : 0;
            String pc = p > 0 && p < 1 ? "<1%" : Math.round(p) + "%";
            text(g, LOOT_TYPES[i], x + 12, sy + 7, C_TEXT2);
            textR(g, coins(v), x + w - 50, sy + 7, C_TEXT);
            textR(g, pc, x + w - 12, sy + 7, C_MUTED);
            sy += 22;
        }
        if (!warn.isEmpty()) {
            sy += 6;
            dot(g, x + 14, sy + 4f, 2f, C_OK);
            for (FormattedCharSequence line : warn) {
                g.text(font, line, x + 20, sy, C_OK, false);
                sy += 11;
            }
        }
    }

    private void syncTemplate() {
        var s = DataStore.settings;
        String v = pfFresh ? s.partyFinderJoinMessageFreshText : s.partyFinderJoinMessageText;
        if (v == null) v = "";
        if (v.equals(tplBox.getValue())) return;
        syncingTpl = true;
        tplBox.setValue(v);
        tplBox.moveCursorToStart(false);
        syncingTpl = false;
    }

    private void ensureSoundIds() {
        if (soundIds != null) return;
        List<String> ids = new ArrayList<>(SoundUtil.customSoundFiles());
        BuiltInRegistries.SOUND_EVENT.keySet().stream().map(Object::toString).sorted().forEach(ids::add);
        soundIds = ids;
    }

    private void filterSounds(String query) {
        ensureSoundIds();
        soundMatches.clear();
        sPos[SC_POP] = 0;
        String q = query == null ? "" : query.toLowerCase(Locale.ROOT).trim();
        for (String id : soundIds) if (com.system22.gui.ui.UiText.searchMatch(id, q)) soundMatches.add(id);
        if (!q.isEmpty()) soundMatches.sort(Comparator.comparingInt((String id) -> com.system22.gui.ui.UiText.soundRank(id.toLowerCase(Locale.ROOT), q)).thenComparing(id -> id));
    }

    private int joinBodyH() {
        int h = 10 + SEG_H;
        if (pfFresh && !DataStore.settings.partyFinderJoinMessageFresh) h += 10 + 12;
        else h += 10 + 10 + 5 + INPUT_H + 6 + PH_H;
        if (!pfFresh) {
            String cls = PartyFinderJoinMessage.CLASSES[pfClass];
            h += 10 + SEG_H + 6 + SEG_H + 8 + chipRows(cls, PF_RW - 24) * (CHIP_H + 6) - 6;
            if (!PartyFinderJoinMessage.isDefault(cls)) h += 6 + 10;
            h += 10 + 28;
        }
        h += 10 + 10 + 5 + 8 + preview.size() * PREVIEW_LH + 6;
        return h + 12;
    }

    private int chipRows(String cls, int width) {
        List<String> chosen = PartyFinderJoinMessage.stats(cls);
        int rows = 1, x = 0;
        for (int i = 0; i < PartyFinderJoinMessage.STATS.length; i++) {
            int w = schipW(PartyFinderJoinMessage.CHIPS[i], chosen.contains(PartyFinderJoinMessage.STATS[i]));
            if (x > 0 && x + w > width) { rows++; x = 0; }
            x += w + 6;
        }
        return rows;
    }

    private static TrackerPlayer sample(String cls) {
        if (sample == null) {
            TrackerPlayer p = new TrackerPlayer(SAMPLE_NAME.toLowerCase(Locale.ROOT));
            p.display = SAMPLE_NAME;
            p.note = SAMPLE_NOTE;
            p.runs = 64;
            p.deaths = 5;
            p.pre4Hit = 30;
            p.pre4Total = 32;
            p.runsByFloor.put("M7", 64);
            seed(p, TrackerSplits.BLOOD_RUSH, 19_850, 23_400);
            seed(p, TrackerSplits.CAMP, 62_300, 67_900);
            seed(p, TrackerSplits.SCORE_300, 76_750, 95_100);
            seed(p, TrackerSplits.STORM_KILL, 35_150, 35_400);
            seed(p, TrackerSplits.SS, 11_400, 12_600);
            seed(p, TrackerSplits.TERMS, 41_300, 47_200);
            seed(p, TrackerSplits.RUN, 298_000, 318_000);
            sample = p;
        }
        sample.clazz = cls;
        sample.lastRun = System.currentTimeMillis() - 3 * 3_600_000L;
        return sample;
    }

    private static void seed(TrackerPlayer p, String split, long best, long avg) {
        for (long ms : new long[]{ best, avg - 300, avg, avg + 400, avg + 900 }) p.addSplit("M7", split, ms, ms - 150);
    }

    private void wrapPreview(int width) {
        String cls = pfFresh ? "Mage" : PartyFinderJoinMessage.CLASSES[pfClass];
        TrackerPlayer p = pfFresh ? null : sample(cls);
        String name = pfFresh ? FRESH_SAMPLE : SAMPLE_NAME;
        List<String> lines = PartyFinderJoinMessage.lines(p, name, cls, "50");
        String key = cls + "\n" + DataStore.settings.partyFinderJoinMessageTick + "\n" + String.join("\n", lines);
        if (key.equals(previewKey)) return;
        previewKey = key;
        List<FormattedCharSequence> out = new ArrayList<>(font.split(Component.literal(
                "§dParty Finder §f> §b" + name + " §ejoined the dungeon group! (§b" + cls + " Level 50§e)"), width));
        for (Component c : PartyFinderJoinMessage.components(lines, p, name, false)) out.addAll(font.split(c, width));
        preview = out;
    }

    private void previewTip(GuiGraphicsExtractor g, FormattedCharSequence line) {
        Style[] st = new Style[1];
        line.accept((i, style, cp) -> {
            st[0] = style;
            return false;
        });
        if (st[0] != null && st[0].getHoverEvent() instanceof HoverEvent.ShowText(Component tip)) {
            g.setTooltipForNextFrame(font, font.split(tip, Math.max(width / 2, 200)), tipX(), tipY());
        }
    }

    private static String mss(long secs) {
        return secs <= 0 ? "-" : secs / 60 + ":" + (secs % 60 < 10 ? "0" : "") + secs % 60;
    }

    private void drawKuudra(GuiGraphicsExtractor g) {
        var s = DataStore.settings;
        List<KuudraTracker.Run> all = KuudraTracker.data.runs;
        String[] counts = new String[5];
        int[] n = new int[5];
        for (KuudraTracker.Run r : all) n[r.tier - 1]++;
        for (int i = 0; i < 5; i++) counts[i] = String.valueOf(n[i]);
        if (kuudraTier < 0) kuudraTier = all.isEmpty() ? 0 : all.get(all.size() - 1).tier - 1;
        int tier = kuudraTier + 1;

        int y = beginScroll(g, SC_KUUDRA, 1, BODY, W - 2, H - 1 - BODY) + 13;
        seg(g, PX0, y, 0, KuudraTracker.TIERS, counts, kuudraTier, A_KUUDRA_TIER, null);
        int tx = PX0 + PW - 23;
        toggle(g, tx, y + 4, s.kuudraTracker, false, A_KUUDRA_TRACK, 0);
        textR(g, "Track Kuudra", tx - 8, y + 7, C_TEXT2);
        y += SEG_H + 10;

        long best = 0, total = 0, last = 0;
        int runs = 0;
        for (KuudraTracker.Run r : all) {
            if (r.tier != tier) continue;
            runs++;
            total += r.secs;
            last = r.secs;
            if (best == 0 || r.secs < best) best = r.secs;
        }
        y = stats(g, PX0, y, PW, LOOT_STAT_H,
                new String[]{ "Runs", "Personal best", "Average", "Last run" },
                new String[]{ grouped(runs), mss(best), mss(runs == 0 ? 0 : Math.round(total / (double) runs)), mss(last) },
                new int[]{ C_TEXT, C_GOOD, C_TEXT, C_TEXT },
                new String[]{ "Finished runs only", "Hypixel's run time", null, null }) + 10;

        if (!s.kuudraTracker) {
            box(g, PX0, y, PW, 24, 7, C_OK_BG, C_OK_EDGE);
            text(g, "Kuudra tracking is off, so new runs aren't saved", PX0 + 10, y + 8, C_OK);
            y += 24 + 10;
        }

        int[] shown = KuudraTracker.phasesOf(tier);
        long[] pBest = new long[7], pSum = new long[7];
        int[] pN = new int[7];
        for (KuudraTracker.Run r : all) {
            if (r.tier != tier || r.phases == null) continue;
            for (int i = 0; i < 7; i++) {
                long v = r.phases[i];
                if (v <= 0) continue;
                pN[i]++;
                pSum[i] += v;
                if (pBest[i] == 0 || v < pBest[i]) pBest[i] = v;
            }
        }
        int phH = HEAD_TXT + shown.length * 20 + 6;
        panel(g, PX0, y, PW, phH);
        int py = panelHead(g, PX0, y, PW, "Phases", "Personal best | Average | Runs with this phase");
        for (int k = 0; k < shown.length; k++) {
            int i = shown[k];
            text(g, KuudraTracker.PHASES[i], PX0 + 12, py + 6, C_TEXT);
            text(g, t(pBest[i]), PX0 + 190, py + 6, pBest[i] > 0 ? C_GOOD : C_MUTED);
            text(g, t(pN[i] == 0 ? 0 : pSum[i] / pN[i]), PX0 + 290, py + 6, C_TEXT2);
            text(g, plural(pN[i], "run"), PX0 + 420, py + 6, C_MUTED);
            py += 20;
            if (k < shown.length - 1) hline(g, PX0 + 1, PX0 + PW - 1, py, C_LINE);
        }
        y += phH + 10;

        List<KuudraTracker.Session> list = new ArrayList<>();
        for (KuudraTracker.Session ss : KuudraTracker.sessions()) {
            for (KuudraTracker.Run r : ss.runs()) if (r.tier == tier) { list.add(ss); break; }
        }
        int rowH = 24, ph = HEAD_TXT + Math.max(1, list.size()) * rowH + 6;
        panel(g, PX0, y, PW, ph);
        int ry = panelHead(g, PX0, y, PW, "Sessions", "New session after " + s.trackerSessionIdleMins + " minutes idle");
        if (list.isEmpty()) {
            textC(g, "No " + KuudraTracker.TIERS[kuudraTier] + " runs yet | Finish a run and it shows up here", PX0 + PW / 2, ry + 8, C_MUTED);
        }
        for (int i = list.size() - 1; i >= 0; i--) {
            KuudraTracker.Session ss = list.get(i);
            long sb = 0, st = 0;
            int sr = 0;
            for (KuudraTracker.Run r : ss.runs()) {
                if (r.tier != tier) continue;
                sr++;
                st += r.secs;
                if (sb == 0 || r.secs < sb) sb = r.secs;
            }
            int cy = ry + 8;
            text(g, dateOf(ss.start()), PX0 + 12, cy, C_TEXT);
            text(g, plural(sr, "run"), PX0 + 190, cy, C_TEXT2);
            text(g, "Average " + mss(Math.round(st / (double) sr)), PX0 + 290, cy, C_TEXT2);
            text(g, "Best " + mss(sb), PX0 + 420, cy, sb == best ? C_GOOD : C_TEXT2);
            textR(g, TrackerSplits.fmtLong((ss.end() - ss.start()) / 1000), PX0 + PW - 12, cy, C_MUTED);
            ry += rowH;
            if (i > 0) hline(g, PX0 + 1, PX0 + PW - 1, ry, C_LINE);
        }
        endScroll(g, SC_KUUDRA, y + ph + 17);
    }

    private void drawPartyFinder(GuiGraphicsExtractor g) {
        var s = DataStore.settings;
        int y0 = beginScroll(g, SC_PF, 1, BODY, W - 2, H - 1 - BODY) + 14;
        int lx = PF_LX, lw = PF_LW;

        int y = y0;
        int bodyJ = 10 + FIELD_H + 10 + FIELD_H + 10 + FIELD_H + 12;
        y = card(g, lx, y, lw, "Join sound", "Plays when someone joins", s.partyFinderJoinSound, false, 0,
                s.partyFinderJoinSound ? bodyJ : 0);
        if (s.partyFinderJoinSound) {
            int by = y - bodyJ + 10;
            soundField(g, lx + 12, by, lw - 24, 0, s.partyFinderJoinSoundId);
            by += FIELD_H + 10;
            label(g, "Volume", lx + 12, by + 1, C_MUTED);
            stepper(g, lx + 12, by + 14, 30, String.format(Locale.US, "%.1f", s.partyFinderJoinSoundVolume), false, ST_JVOL);
            label(g, "Pitch", lx + 12 + 76, by + 1, C_MUTED);
            stepper(g, lx + 12 + 76, by + 14, 30, String.format(Locale.US, "%.1f", s.partyFinderJoinSoundPitch), false, ST_JPITCH);
            by += FIELD_H + 10;
            label(g, "Kick check delay", lx + 12, by + 1, C_MUTED);
            int dw = stepper(g, lx + 12, by + 14, 36, String.format(Locale.US, "%.2fs", s.partyFinderJoinSoundDelay), false, ST_JDELAY);
            List<FormattedCharSequence> hint = font.split(
                    Component.literal("Waits this long first | No sound plays if they're kicked in that time"), lw - 24 - dw - 10);
            int hy = by + 14 + (SEG_H - hint.size() * 10) / 2 + 1;
            for (FormattedCharSequence line : hint) {
                g.text(font, line, lx + 12 + dw + 10, hy, C_MUTED, false);
                hy += 10;
            }
        }
        y += 12;
        boolean fullShown = s.partyFinderFullPartySound && s.partyFinderJoinSound;
        int bodyF = 10 + FIELD_H + 10 + FIELD_H + 10 + FIELD_H + 12;
        y = card(g, lx, y, lw, "Full party sound", s.partyFinderJoinSound ? "Plays instead when the 5th player joins"
                : "Turn on the join sound first", s.partyFinderFullPartySound, !s.partyFinderJoinSound, 1, fullShown ? bodyF : 0);
        if (fullShown) {
            int by = y - bodyF + 10;
            soundField(g, lx + 12, by, lw - 24, 1, s.partyFinderFullPartySoundId);
            by += FIELD_H + 10;
            label(g, "Volume", lx + 12, by + 1, C_MUTED);
            stepper(g, lx + 12, by + 14, 30, String.format(Locale.US, "%.1f", s.partyFinderFullPartyVolume), false, ST_FVOL);
            label(g, "Pitch", lx + 12 + 76, by + 1, C_MUTED);
            stepper(g, lx + 12 + 76, by + 14, 30, String.format(Locale.US, "%.1f", s.partyFinderFullPartyPitch), false, ST_FPITCH);
            by += FIELD_H + 10;
            label(g, "Plays", lx + 12, by + 1, C_MUTED);
            stepper(g, lx + 12, by + 14, 30, String.valueOf(s.partyFinderFullPartyRepeats), false, ST_FREPS);
            label(g, "Gap", lx + 12 + 76, by + 1, C_MUTED);
            stepper(g, lx + 12 + 76, by + 14, 36, String.format(Locale.US, "%.2fs", s.partyFinderFullPartyRepeatDelay), false, ST_FGAP);
        }
        y += 12;
        int bodyK = 10 + SEG_H + (s.autoKickSoundCustom ? 10 + FIELD_H + 10 + FIELD_H : 0) + 12;
        y = card(g, lx, y, lw, "Kicklist sound", "Plays when someone on your kicklist joins", s.autoKickSound, false, 3,
                s.autoKickSound ? bodyK : 0);
        if (s.autoKickSound) {
            int by = y - bodyK + 10;
            seg(g, lx + 12, by, 0, KS_MODES, null, s.autoKickSoundCustom ? 1 : 0, A_KS_MODE, null);
            if (s.autoKickSoundCustom) {
                by += SEG_H + 10;
                soundField(g, lx + 12, by, lw - 24, 2, s.autoKickSoundId);
                by += FIELD_H + 10;
                label(g, "Volume", lx + 12, by + 1, C_MUTED);
                stepper(g, lx + 12, by + 14, 30, String.format(Locale.US, "%.1f", s.autoKickSoundVolume), false, ST_KVOL);
                label(g, "Pitch", lx + 12 + 76, by + 1, C_MUTED);
                stepper(g, lx + 12 + 76, by + 14, 30, String.format(Locale.US, "%.1f", s.autoKickSoundPitch), false, ST_KPITCH);
            }
        }
        int leftEnd = y;

        if (s.partyFinderJoinMessage) wrapPreview(PF_RW - 24 - 18);
        int bodyM = s.partyFinderJoinMessage ? joinBodyH() : 0;
        y = card(g, PF_RX, y0, PF_RW, "Join message", "Client side message with what the tracker knows about them",
                s.partyFinderJoinMessage, false, 2, bodyM);
        if (s.partyFinderJoinMessage) joinBody(g, PF_RX, y - bodyM, PF_RW);
        int end = Math.max(leftEnd, y);
        drawSoundPopup(g);
        endScroll(g, SC_PF, end + 18);
    }

    private int card(GuiGraphicsExtractor g, int x, int y, int w, String title, String sub, boolean on, boolean disabled,
                     int which, int bodyH) {
        int h = CARD_HEAD + (bodyH > 0 ? 1 + bodyH : 0);
        box(g, x, y, w, h, 10, C_GLASS2, C_LINE);
        float a = disabled ? 0.5f : 1f;
        text(g, title, x + 12, y + 12, mul(C_TEXT, a));
        text(g, fit(sub, w - 60), x + 12, y + 26, mul(C_MUTED, a));
        toggle(g, x + w - 12 - 23, y + 17, on, disabled, A_PF_TOGGLE, which);
        if (bodyH > 0) hline(g, x + 1, x + w - 1, y + CARD_HEAD, C_LINE);
        return y + h;
    }

    private void soundField(GuiGraphicsExtractor g, int x, int y, int w, int which, String id) {
        label(g, "Sound", x, y + 1, C_MUTED);
        int sy = y + 14, selW = w - 23 - 6;
        boolean open = soundOpen == which;
        boolean over = hov(x, sy, selW, SEG_H);
        box(g, x, sy, selW, SEG_H, 6.5f, C_WELL, open ? C_ACC_EDGE : C_LINE);
        if (open) {
            soundBox.setX(x + 9);
            soundBox.setY(sy + 7);
            soundBox.setWidth(selW - 30);
            soundBox.extractRenderState(g, vmx, vmy, 0);
            popX = x;
            popY = sy + SEG_H + 3;
            popW = w;
            popH = Math.min(POP_ROWS, Math.max(1, soundMatches.size())) * POP_ROW_H + 6;
            popAlt = sy - 3 - popH;
            hit(x, sy, selW, SEG_H, A_SOUND_BOX, which, soundBox);
        } else {
            text(g, fit(id == null ? "" : id, selW - 30), x + 9, sy + 7, C_TEXT);
            hit(x, sy, selW, SEG_H, A_SOUND_OPEN, which, null);
        }
        chevronDown(g, x + selW - 12, sy + SEG_H / 2f, over || open ? C_TEXT2 : C_MUTED);
        int px = x + selW + 6;
        boolean pOver = hov(px, sy, 23, SEG_H);
        box(g, px, sy, 23, SEG_H, 6.5f, C_WELL, pOver ? C_ACC_EDGE : C_LINE);
        playIcon(g, px + 11.5f, sy + SEG_H / 2f, C_ACC);
        hit(px, sy, 23, SEG_H, A_SOUND_PLAY, which, null);
    }

    private void drawSoundPopup(GuiGraphicsExtractor g) {
        if (soundOpen < 0) { popW = 0; return; }
        g.nextStratum();
        drawingPop = true;
        if (popY + popH > H - 6) popY = popAlt >= BODY + 4 ? popAlt : H - 6 - popH;
        int x = popX, y = popY, w = popW, h = popH;
        box(g, x, y, w, h, 7, C_POPUP, C_LINE2);
        hit(x, y, w, h, A_NONE, 0, null);
        String cur = soundId(soundOpen);
        int ry = beginScroll(g, SC_POP, x + 1, y + 3, w - 2, h - 6);
        if (soundMatches.isEmpty()) text(g, "No sounds match", x + 9, ry + 3, C_MUTED);
        for (String id : soundMatches) {
            if (ry + POP_ROW_H >= clipY0 && ry <= clipY1) {
                boolean over = hov(x + 3, ry, w - 6, POP_ROW_H);
                if (over) fillR(g, x + 3, ry, w - 6, POP_ROW_H, 4, C_HOVER);
                text(g, fit(id, w - 22), x + 9, ry + 3, id.equals(cur) ? C_ACC : over ? C_TEXT : C_TEXT2);
                hit(x + 3, ry, w - 6, POP_ROW_H, A_POP_ROW, 0, id);
            }
            ry += POP_ROW_H;
        }
        endScroll(g, SC_POP, ry);
        drawingPop = false;
    }

    private void joinBody(GuiGraphicsExtractor g, int x, int y, int w) {
        var s = DataStore.settings;
        int ix = x + 12, iw = w - 24;
        int by = y + 10;
        seg(g, ix, by, 0, PF_KINDS, null, pfFresh ? 1 : 0, A_PF_KIND, null);
        if (pfFresh) {
            int tx = ix + iw - 23;
            toggle(g, tx, by + 4, s.partyFinderJoinMessageFresh, false, A_PF_FRESH_ON, 0);
            textR(g, "Post a message", tx - 8, by + 7, C_TEXT2);
        }
        by += SEG_H + 10;
        if (pfFresh && !s.partyFinderJoinMessageFresh) {
            text(g, "Nothing is posted when someone you've never played with joins", ix, by + 2, C_MUTED);
            by += 12;
        } else {
            label(g, "First line", ix, by + 1, C_MUTED);
            String def = pfFresh ? PartyFinderJoinMessage.DEFAULT_FRESH : PartyFinderJoinMessage.DEFAULT_TEXT;
            if (!def.equals(tplBox.getValue())) {
                int rw = font.width("Reset");
                boolean over = hov(ix + iw - rw, by - 2, rw, 12);
                text(g, "Reset", ix + iw - rw, by, C_ACC);
                if (over) hline(g, ix + iw - rw, ix + iw, by + 9, C_ACC);
                hit(ix + iw - rw, by - 2, rw, 12, A_TPL_RESET, 0, null);
            }
            by += 10 + 5;
            input(g, tplBox, ix, by, iw, INPUT_H, false, A_TPL);
            by += INPUT_H + 6;
            int px = ix;
            for (String ph : PartyFinderJoinMessage.PLACEHOLDERS) {
                String t = "{" + ph + "}";
                int pw = font.width(t) + 12;
                boolean over = hov(px, by, pw, PH_H);
                box(g, px, by, pw, PH_H, 5, C_CHIP, over ? C_ACC_EDGE : C_LINE);
                text(g, t, px + 6, by + 3, over ? C_TEXT : C_TEXT2);
                hit(px, by, pw, PH_H, A_PH, 0, t);
                px += pw + 4;
            }
            int hw = font.width("&b &7 ") + font.width("for colour");
            if (px + 4 + hw <= ix + iw) {
                text(g, "&b &7", px + 4, by + 3, C_TEXT2);
                text(g, "for colour", px + 4 + font.width("&b &7 "), by + 3, C_MUTED);
            }
            by += PH_H;
        }
        if (!pfFresh) {
            by += 10;
            String cls = PartyFinderJoinMessage.CLASSES[pfClass];
            label(g, "Stats line | By the class they join as", ix, by + 8, C_MUTED);
            int tw = segW(TIMES, null);
            seg(g, ix + iw - tw, by, 0, TIMES, null, s.partyFinderJoinMessageTick ? 1 : 0, A_PF_TIME, null);
            by += SEG_H + 6;
            seg(g, ix, by, 0, PartyFinderJoinMessage.CLASSES, null, pfClass, A_PF_CLASS, null);
            by += SEG_H + 8;
            List<String> chosen = PartyFinderJoinMessage.stats(cls);
            int cx = ix;
            for (int i = 0; i < PartyFinderJoinMessage.STATS.length; i++) {
                String id = PartyFinderJoinMessage.STATS[i];
                boolean on = chosen.contains(id);
                int cw = schipW(PartyFinderJoinMessage.CHIPS[i], on);
                if (cx > ix && cx + cw > ix + iw) { cx = ix; by += CHIP_H + 6; }
                schip(g, cx, by, CHIP_H, PartyFinderJoinMessage.CHIPS[i], on, false, A_PF_STAT, 0, id);
                cx += cw + 6;
            }
            by += CHIP_H;
            if (!PartyFinderJoinMessage.isDefault(cls)) {
                by += 6;
                String t = "Reset " + cls;
                boolean over = hov(ix, by - 1, font.width(t), 12);
                text(g, t, ix, by, C_ACC);
                if (over) hline(g, ix, ix + font.width(t), by + 9, C_ACC);
                hit(ix, by - 1, font.width(t), 12, A_PF_RESET_CLASS, 0, null);
                by += 10;
            }
            by += 10;
            text(g, "Their note", ix, by + 4, C_TEXT);
            text(g, "Adds your note as a last line", ix, by + 16, C_MUTED);
            toggle(g, ix + iw - 23, by + 8, s.partyFinderJoinMessageNote, false, A_PF_NOTE, 0);
            by += 28;
        }
        by += 10;
        label(g, "In chat", ix, by + 1, C_MUTED);
        by += 10 + 5;
        int sh = 8 + preview.size() * PREVIEW_LH + 6;
        fillR(g, ix, by, iw, sh, 7, C_SAMPLE);
        int ly = by + 8;
        for (FormattedCharSequence line : preview) {
            g.text(font, line, ix + 9, ly, 0xFFFFFFFF, true);
            if (hov(ix + 9, ly - 2, font.width(line), PREVIEW_LH)) previewTip(g, line);
            ly += PREVIEW_LH;
        }
    }

    private List<Kick> kicks() {
        String q = kickBox.getValue().toLowerCase(Locale.ROOT).trim();
        int key = (DataStore.settings.kickList.hashCode() * 31 + q.hashCode()) * 31 + TrackerStore.players.size();
        if (kickCache != null && key == kickKey) return kickCache;
        kickKey = key;
        List<Kick> out = new ArrayList<>();
        for (Map.Entry<String, String> e : DataStore.settings.kickList.entrySet()) {
            String name = e.getValue();
            if (!q.isEmpty() && !name.toLowerCase(Locale.ROOT).contains(q)) continue;
            out.add(new Kick(e.getKey(), name, TrackerStore.get(name), AutoKick.addedAt(e.getKey())));
        }
        out.sort(Comparator.comparingInt((Kick k) -> k.player() == null ? 0 : k.player().runs).reversed()
                .thenComparing(Comparator.comparingLong(Kick::added).reversed()));
        kickCache = out;
        return out;
    }

    private void syncKickSelection() {
        if (pendingKickSelect == null) return;
        String uuid = AutoKick.uuidOf(pendingKickSelect);
        if (uuid == null) return;
        kickSel = uuid;
        pendingKickSelect = null;
    }

    private void drawKicklist(GuiGraphicsExtractor g) {
        var s = DataStore.settings;
        int kb = BODY + KBAR_H;
        g.fill(1, BODY, W - 1, kb, C_KBAR);
        hline(g, 1, W - 1, kb, C_LINE);
        toggle(g, 13, BODY + 13, s.autoKick, false, A_KB_TOGGLE, 0);
        text(g, "Autokick " + (s.autoKick ? "on" : "off"), 44, BODY + 9, C_TEXT);
        text(g, s.autoKick ? "Listed players are kicked on join" : "You get a warning with a kick button",
                44, BODY + 22, C_MUTED);
        String[] chips = { "Party chat message", "Client side reason", "Client side message" };
        boolean[] on = { s.autoKickPartyMessage, s.autoKickClientReason, s.autoKickClientMessage };
        boolean[] dis = { !s.autoKick, !s.autoKick || !s.autoKickClientMessage, !s.autoKick };
        int[] ids = { 3, 2, 1 };
        String[] tips = { "Posts “Kicking name: reason” in party chat before the kick",
                "Adds their reason to your client side message",
                "“Kicking name” in your chat | Only you see it" };
        int cx = W - 13;
        for (int i = 0; i < chips.length; i++) {
            int cw = schipW(chips[i], on[i] && !dis[i]);
            cx -= cw;
            schip(g, cx, BODY + 10, 20, chips[i], on[i], dis[i], A_KB_TOGGLE, ids[i], null);
            if (hov(cx, BODY + 10, cw, 20)) g.setTooltipForNextFrame(font, Component.literal(tips[i]), tipX(), tipY());
            cx -= 6;
        }
        textR(g, "When kicking", cx - 3, BODY + 16, C_MUTED);

        vline(g, LIST_W, kb + 1, H - 1, C_LINE);
        int ay = kb + 1 + 12;
        int addW = btnW("Add", false);
        input(g, kickBox, 10, ay, LIST_W - 20 - addW - 6, INPUT_H, true, A_KICK_SEARCH);
        btn(g, LIST_W - 10 - addW, ay, INPUT_H, "Add", B_DEFAULT, false, A_KICK_SUBMIT, 0, null);
        int lineY = ay + INPUT_H + 8;
        hline(g, 1, LIST_W, lineY, C_LINE);
        List<Kick> list = kicks();
        label(g, "Most runs first", 12, lineY + 10, C_MUTED);
        int total = s.kickList.size();
        textR(g, kickBox.getValue().isBlank() ? String.valueOf(total) : list.size() + " of " + total, LIST_W - 12, lineY + 8, C_MUTED);

        if (kickSel == null || !s.kickList.containsKey(kickSel)) kickSel = list.isEmpty() ? null : list.get(0).uuid();
        int top = lineY + 21;
        int y = beginScroll(g, SC_KLIST, 1, top, LIST_W - 1, H - 1 - top) + 5;
        for (Kick k : list) {
            if (y + ROW_H >= clipY0 && y <= clipY1) kickRow(g, k, 5, y, LIST_W - 10);
            y += ROW_H;
        }
        if (list.isEmpty()) {
            String q = kickBox.getValue().trim();
            String a = q.isEmpty() ? "Nobody on your kicklist" : "“" + q + "” isn't on your kicklist";
            String b = q.isEmpty() ? "Type a name above and press Add" : "Press Add to add them";
            textC(g, fit(a, LIST_W - 24), LIST_W / 2, y + 14, C_MUTED);
            textC(g, fit(b, LIST_W - 24), LIST_W / 2, y + 26, C_MUTED);
            y += 44;
        }
        endScroll(g, SC_KLIST, y + 5);
        drawKickDetail(g, kb + 1);
    }

    private int tipX() { return Math.round(ox + vmx * scale); }

    private int tipY() { return Math.round(oy + vmy * scale); }

    private void kickRow(GuiGraphicsExtractor g, Kick k, int x, int y, int w) {
        boolean sel = k.uuid().equals(kickSel), over = hov(x, y, w, ROW_H);
        if (sel) box(g, x, y, w, ROW_H, 8, C_GLASS3, C_LINE2);
        else if (over) fillR(g, x, y, w, ROW_H, 8, C_HOVER);
        TrackerPlayer p = k.player();
        int runs = p == null ? 0 : p.runs;
        String rs = runs > 0 ? plural(runs, "run") : "-";
        String ag = k.added() > 0 ? TrackerSplits.ago(k.added()) : "";
        int rightW = Math.max(font.width(rs), font.width(ag));
        text(g, fit(k.name(), w - 26 - rightW), x + 7, y + 7, C_TEXT);
        boolean has = p != null && p.note != null && !p.note.isBlank();
        text(g, has ? fit(p.note, w - 22 - rightW) : "No reason", x + 7, y + 20, has ? C_MUTED : C_FAINT);
        textR(g, rs, x + w - 7, y + 7, runs > 0 ? C_TEXT2 : C_FAINT);
        textR(g, ag, x + w - 7, y + 20, C_MUTED);
        hit(x, y, w, ROW_H, A_KICK_ROW, 0, k.uuid());
    }

    private void drawKickDetail(GuiGraphicsExtractor g, int top) {
        var s = DataStore.settings;
        int y = beginScroll(g, SC_KDETAIL, LIST_W + 1, top, W - LIST_W - 2, H - 1 - top) + 14;
        String name = kickSel == null ? null : s.kickList.get(kickSel);
        if (name == null) {
            emptyState(g, DX + DW / 2, (top + H) / 2, "Kicklist is empty", "Add someone by name, or from their profile in Players", null, 0);
            endScroll(g, SC_KDETAIL, y);
            return;
        }
        TrackerPlayer p = TrackerStore.get(name);
        int rw = btnW("Remove", false);
        btn(g, DR - rw, y, BTN_H, "Remove", B_QUIET_RED, false, A_KICK_REMOVE, 0, kickSel);
        int used = rw;
        if (p != null && p.runs > 0) {
            int pw = btnW("Profile", true);
            btn(g, DR - rw - 6 - pw, y, BTN_H, "Profile", B_QUIET, true, A_KICK_PROFILE, 0, name);
            used += 6 + pw;
        }
        scaled(g, fit(name, (int) ((DW - used - 16) / tHead)), DX, y + 1, tHead, C_TEXT);
        int subY = y + 24, x = DX;
        if (p != null && p.clazz != null) {
            dot(g, x + 2.5f, subY + 3.5f, 2.5f, classColor(p.clazz));
            text(g, p.clazz, x + 8, subY, C_TEXT2);
            x = sep(g, x + 8 + font.width(p.clazz), subY);
        }
        long added = AutoKick.addedAt(kickSel);
        text(g, added > 0 ? "On your list since " + DAY.format(Instant.ofEpochMilli(added)) : "On your list", x, subY, C_MUTED);
        y += 37 + 12;

        label(g, "Reason", DX, y + 1, C_MUTED);
        y += 10 + 6;
        y = noteRow(g, p, y, editingKickNote, kickNoteBox, A_KNOTE, "Why are they on the list?");
        String where = kickWhere();
        if (where != null) {
            boolean has = p != null && p.note != null && !p.note.isBlank();
            text(g, has ? "Added to " + where + " when they're kicked" : "Add one and it goes in " + where, DX, y + 6, C_MUTED);
            y += 18;
        }
        y += 12;
        label(g, "With you", DX, y + 1, C_MUTED);
        y += 10 + 6;
        if (p != null && p.runs > 0) y = playerStats(g, p, null, y);
        else {
            text(g, "No runs together yet", DX, y + 2, C_MUTED);
            y += 12;
        }
        endScroll(g, SC_KDETAIL, y + 18);
    }

    private String kickWhere() {
        var s = DataStore.settings;
        String a = s.autoKick && s.autoKickClientMessage && s.autoKickClientReason ? "your client side message" : null;
        String b = s.autoKick && s.autoKickPartyMessage ? "the party chat message" : null;
        if (a != null && b != null) return a + " and " + b;
        return a != null ? a : b;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return true;
        double fx = (event.x() - ox) / scale, fy = (event.y() - oy) / scale;
        int mx = (int) Math.floor(fx), my = (int) Math.floor(fy);
        if (mx < 0 || mx >= W || my < 0 || my >= H) {
            if (soundOpen >= 0) closeSound();
            return true;
        }
        int found = -1;
        for (int i = nh - 1; i >= 0; i--) {
            if (mx >= hx[i] && mx < hx[i] + hw[i] && my >= hy[i] && my < hy[i] + hh[i]) { found = i; break; }
        }
        int act = found < 0 ? 0 : ha[found];
        if (soundOpen >= 0) {
            boolean inPop = mx >= popX && mx < popX + popW && my >= popY && my < popY + popH;
            if (act != A_POP_ROW && act != A_SOUND_BOX && !inPop) {
                closeSound();
                return true;
            }
        }
        if (act == A_BAR) {
            int id = hv[found];
            ErrorReport.run("E1111", "Tracker Scrollbar", () -> grabBar(id, my));
            return true;
        }
        if (act != A_SEARCH && searchBox.isFocused()) blur(searchBox);
        if (act != A_KICK_SEARCH && act != A_KICK_SUBMIT && kickBox.isFocused()) blur(kickBox);
        if (act != A_LOOT_SEARCH && lootBox.isFocused()) blur(lootBox);
        if (act != A_TPL && act != A_PH && tplBox.isFocused()) {
            blur(tplBox);
            saveTemplate();
        }
        if (act != A_NOTE && editingNote) commitNote();
        if (act != A_KNOTE && editingKickNote) commitKickNote();
        if (act != A_LOOT_ARM && act != A_LOOT_CANCEL && act != A_LOOT_WIPE) lootArmed = false;
        if (act != A_S_MERGE) mergeArmed = false;
        if (found >= 0) {
            Object o = ho[found];
            act(act, hv[found], o);
            if (o instanceof EditBox b && b.isFocused()) b.mouseClicked(new MouseButtonEvent(fx, fy, event.buttonInfo()), isDoubleClick);
        }
        return true;
    }

    private void blur(EditBox b) {
        b.setFocused(false);
        b.moveCursorToStart(false);
        if (getFocused() == b) setFocused(null);
    }

    private void focus(EditBox b) {
        for (EditBox o : new EditBox[]{ searchBox, noteBox, kickBox, kickNoteBox, lootBox, soundBox, tplBox }) {
            if (o != null && o != b && o.isFocused()) blur(o);
        }
        b.setFocused(true);
        setFocused(b);
    }

    private void act(int act, int v, Object o) {
        var s = DataStore.settings;
        switch (act) {
            case A_TAB -> setTab(v);
            case A_LIVE -> {
                setTab(TAB_SESSIONS);
                sessionSel = -1;
                sessionFloor = null;
                sPos[SC_SESSION] = 0;
            }
            case A_SEARCH -> { if (!searchBox.isFocused()) focus(searchBox); }
            case A_MODE -> setFloor((v == 1 ? 7 : 0) + floorIdx % 7);
            case A_FLOORNUM -> setFloor((floorIdx >= 7 ? 7 : 0) + v);
            case A_PFLOOR -> setFloor(floorIndex(((String[]) o)[v]));
            case A_PLAYER -> {
                if (!o.equals(selected)) {
                    selected = (String) o;
                    sPos[SC_PROFILE] = 0;
                }
            }
            case A_NOTE -> {
                if (editingNote) return;
                TrackerPlayer p = TrackerStore.get(selected);
                if (p == null) return;
                editingNote = true;
                noteBox.setValue(p.note == null ? "" : p.note);
                noteBox.moveCursorToEnd(false);
                focus(noteBox);
            }
            case A_KICK_ADD -> {
                String n = (String) o;
                toast("Adding " + n + " to your kicklist");
                AutoKick.addPlayer(n, msg -> toast(ChatUtil.stripColor(msg)));
            }
            case A_KICK_OPEN -> {
                String uuid = AutoKick.uuidOf((String) o);
                if (uuid != null) kickSel = uuid;
                kickBox.setValue("");
                sPos[SC_KDETAIL] = 0;
                setTab(TAB_KICKLIST);
            }
            case A_TIME -> {
                tickMode = v == 1;
                s.trackerTickMode = tickMode;
                DataStore.saveSettings();
            }
            case A_COPY_SPLIT -> {
                TrackerPlayer p = TrackerStore.get(selected);
                String[] rows = TrackerSplits.splitsFor(floor());
                if (p != null && v < rows.length) copy(splitLine(p, floor(), rows[v]));
            }
            case A_SESSION -> {
                sessionSel = v;
                sessionFloor = null;
                sPos[SC_SESSION] = 0;
            }
            case A_SFLOOR -> sessionFloor = ((String[]) o)[v];
            case A_S_START -> {
                TrackerHooks.startSession();
                sessionSel = -1;
                toast("Session started");
            }
            case A_S_END -> {
                String saved = TrackerHooks.endSession();
                TrackerStore.flushNow();
                pastSessions = null;
                sessionsLoading = false;
                sessionSel = -1;
                sessionFloor = null;
                toast(saved == null ? "Session discarded (no runs)" : "Session saved");
            }
            case A_S_BACK -> { sessionSel = -1; sessionFloor = null; sPos[SC_SESSION] = 0; }
            case A_S_MERGE -> {
                if (!mergeArmed) {
                    mergeArmed = true;
                    return;
                }
                mergeArmed = false;
                TrackerSession cur = shownSession(), prev = pastSessions.remove(sessionSel + 1);
                String old = cur.startedAt + ".json";
                TrackerSession before = TrackerStore.copy(cur, TrackerSession.class);
                cur.absorb(prev);
                TrackerStore.replaceSessionFileAsync(cur, cur.startedAt + ".json", old);
                MERGE_UNDO.add(new MergeUndo(cur.startedAt, cur.runs, before, prev));
                if (MERGE_UNDO.size() > MERGE_UNDO_MAX) MERGE_UNDO.remove(0);
                toast("Sessions merged");
            }
            case A_S_UNDO -> {
                MergeUndo u = mergeUndo(shownSession());
                if (u == null) return;
                MERGE_UNDO.remove(u);
                TrackerSession cur = u.cur, prev = u.prev;
                boolean keep = cur.runs > 0;
                if (sessionSel < 0) {
                    TrackerHooks.session = cur;
                    pastSessions.add(0, prev);
                } else if (keep) {
                    pastSessions.set(sessionSel, cur);
                    pastSessions.add(sessionSel + 1, prev);
                } else {
                    pastSessions.set(sessionSel, prev);
                }
                TrackerStore.splitSessionFileAsync(prev, prev.startedAt + ".json", keep ? cur : null, cur.startedAt + ".json");
                sessionFloor = null;
                toast("Merge undone");
            }
            case A_MATE -> openPlayer((String) o, v >= 0 ? TrackerSplits.FLOORS[v] : sessionFloor);
            case A_SET_TRACK -> {
                s.tracker = !s.tracker;
                DataStore.saveSettings();
                toast("Run tracking " + (s.tracker ? "on" : "off"));
            }
            case A_SET_AUTO -> {
                s.trackerAutoSession = !s.trackerAutoSession;
                DataStore.saveSettings();
                toast("Auto start sessions " + (s.trackerAutoSession ? "on" : "off"));
            }
            case A_STEP -> step(v, (Integer) o);
            case A_FMODE -> { if (v == 1) floorSel = 7 + floorSel % 7; else if (floorSel >= 7 && floorSel < 14) floorSel -= 7; }
            case A_PSIZE -> {
                partySize = v + 1;
                s.trackerPartySize = partySize;
                DataStore.saveSettings();
            }
            case A_TILE -> floorSel = v;
            case A_COPY_PB -> copyPb(v);
            case A_COPY_BEST -> copyBest(v);
            case A_LOOT_MODE -> {
                if (s.croesusPriceMode != v) {
                    s.croesusPriceMode = v;
                    DataStore.saveSettings();
                }
            }
            case A_LOOT_TRACK -> {
                if (lootKuudra) {
                    s.kuudraTracker = !s.kuudraTracker;
                    toast("Kuudra tracking " + (s.kuudraTracker ? "on" : "off"));
                } else {
                    s.croesusTracker = !s.croesusTracker;
                    toast("Loot tracking " + (s.croesusTracker ? "on" : "off"));
                }
                DataStore.saveSettings();
            }
            case A_KUUDRA_TRACK -> {
                s.kuudraTracker = !s.kuudraTracker;
                DataStore.saveSettings();
                toast("Kuudra tracking " + (s.kuudraTracker ? "on" : "off"));
            }
            case A_LOOT_KIND -> {
                if (lootKuudra != (v == 1)) {
                    lootKuudra = v == 1;
                    lootArmed = false;
                    sPos[SC_LOOT] = 0;
                }
            }
            case A_KUUDRA_TIER -> kuudraTier = v;
            case A_LOOT_ARM -> lootArmed = true;
            case A_LOOT_CANCEL -> lootArmed = false;
            case A_LOOT_WIPE -> {
                if (lootKuudra) KuudraTracker.wipeLoot();
                else {
                    DataStore.croesusLoot.clear();
                    DataStore.croesusRuns = 0;
                    DataStore.croesusKismets = 0;
                    DataStore.saveCroesus();
                }
                lootArmed = false;
                toast("Loot wiped");
            }
            case A_LOOT_TAB -> { lootTab = v; sPos[SC_LOOT] = 0; }
            case A_LOOT_SORT -> {
                lootDesc = lootSort == v ? !lootDesc : v != 0;
                lootSort = v;
            }
            case A_LOOT_SEARCH -> { if (!lootBox.isFocused()) focus(lootBox); }
            case A_PF_TOGGLE -> {
                switch (v) {
                    case 0 -> s.partyFinderJoinSound = !s.partyFinderJoinSound;
                    case 1 -> s.partyFinderFullPartySound = !s.partyFinderFullPartySound;
                    case 2 -> s.partyFinderJoinMessage = !s.partyFinderJoinMessage;
                    default -> s.autoKickSound = !s.autoKickSound;
                }
                DataStore.saveSettings();
            }
            case A_SOUND_OPEN -> {
                soundOpen = v;
                soundBox.setValue(soundId(v));
                filterSounds("");
                int cur = soundMatches.indexOf(soundBox.getValue());
                soundBox.moveCursorToEnd(false);
                soundBox.setHighlightPos(0);
                focus(soundBox);
                sMax[SC_POP] = Math.max(0, (soundMatches.size() - POP_ROWS) * POP_ROW_H);
                if (cur >= 0) sPos[SC_POP] = Math.max(0, Math.min(sMax[SC_POP], (cur - 3) * POP_ROW_H));
            }
            case A_POP_ROW -> pickSound((String) o);
            case A_SOUND_PLAY -> {
                switch (v) {
                    case 0 -> PartyFinderJoinSound.playConfiguredSound();
                    case 1 -> PartyFinderJoinSound.playFullPartySound();
                    default -> PartyFinderJoinSound.playKicklistSound();
                }
            }
            case A_PF_KIND -> {
                if (tplBox.isFocused()) { blur(tplBox); saveTemplate(); }
                pfFresh = v == 1;
                syncTemplate();
            }
            case A_PF_FRESH_ON -> {
                s.partyFinderJoinMessageFresh = !s.partyFinderJoinMessageFresh;
                DataStore.saveSettings();
            }
            case A_TPL -> { if (!tplBox.isFocused()) focus(tplBox); }
            case A_TPL_RESET -> {
                tplBox.setValue(pfFresh ? PartyFinderJoinMessage.DEFAULT_FRESH : PartyFinderJoinMessage.DEFAULT_TEXT);
                tplBox.moveCursorToStart(false);
                saveTemplate();
            }
            case A_PH -> {
                if (!tplBox.isFocused()) {
                    focus(tplBox);
                    tplBox.moveCursorToEnd(false);
                }
                tplBox.insertText((String) o);
            }
            case A_PF_CLASS -> pfClass = v;
            case A_PF_STAT -> {
                PartyFinderJoinMessage.toggle(PartyFinderJoinMessage.CLASSES[pfClass], (String) o);
                DataStore.saveSettings();
            }
            case A_PF_TIME -> {
                s.partyFinderJoinMessageTick = v == 1;
                DataStore.saveSettings();
            }
            case A_PF_RESET_CLASS -> {
                String cls = PartyFinderJoinMessage.CLASSES[pfClass];
                PartyFinderJoinMessage.reset(cls);
                DataStore.saveSettings();
                toast(cls + " reset to default");
            }
            case A_PF_NOTE -> {
                s.partyFinderJoinMessageNote = !s.partyFinderJoinMessageNote;
                DataStore.saveSettings();
            }
            case A_KS_MODE -> {
                s.autoKickSoundCustom = v == 1;
                DataStore.saveSettings();
            }
            case A_KB_TOGGLE -> {
                String what;
                boolean now;
                switch (v) {
                    case 0 -> { s.autoKick = !s.autoKick; now = s.autoKick; what = "Autokick"; }
                    case 1 -> { s.autoKickClientMessage = !s.autoKickClientMessage; now = s.autoKickClientMessage; what = "Client side message"; }
                    case 2 -> { s.autoKickClientReason = !s.autoKickClientReason; now = s.autoKickClientReason; what = "Client side reason"; }
                    default -> { s.autoKickPartyMessage = !s.autoKickPartyMessage; now = s.autoKickPartyMessage; what = "Party chat message"; }
                }
                DataStore.saveSettings();
                toast(what + " " + (now ? "on" : "off"));
            }
            case A_KICK_ROW -> {
                if (!o.equals(kickSel)) {
                    kickSel = (String) o;
                    sPos[SC_KDETAIL] = 0;
                }
            }
            case A_KICK_SEARCH -> { if (!kickBox.isFocused()) focus(kickBox); }
            case A_KICK_SUBMIT -> submitKick();
            case A_KICK_PROFILE -> {
                TrackerPlayer p = TrackerStore.get((String) o);
                openPlayer(((String) o).toLowerCase(Locale.ROOT), p == null ? null : topFloor(p));
            }
            case A_KICK_REMOVE -> {
                String uuid = (String) o;
                String name = s.kickList.get(uuid);
                if (AutoKick.remove(uuid)) toast("Removed " + name + " from your kicklist");
                kickSel = null;
            }
            case A_KNOTE -> {
                if (editingKickNote || kickSel == null) return;
                String name = s.kickList.get(kickSel);
                TrackerPlayer p = name == null ? null : TrackerStore.get(name);
                editingKickNote = true;
                kickNoteBox.setValue(p == null || p.note == null ? "" : p.note);
                kickNoteBox.moveCursorToEnd(false);
                focus(kickNoteBox);
            }
            default -> {}
        }
    }

    private void setTab(int t) {
        if (tab == t) return;
        tab = t;
        DataStore.settings.trackerTab = t;
        DataStore.saveSettings();
        if (t == TAB_LOOT) {
            lootRefreshedAt = System.currentTimeMillis();
            CroesusPrices.refresh();
        }
        if (t == TAB_PARTY_FINDER) syncTemplate();
    }

    private void setFloor(int idx) {
        if (idx == floorIdx) return;
        floorIdx = idx;
        sPos[SC_ROSTER] = 0;
        DataStore.settings.trackerFloorIdx = idx;
        DataStore.saveSettings();
        TrackerPlayer p = selected == null ? null : TrackerStore.get(selected);
        if (p != null && p.runsOn(floor()) > 0) return;
        List<TrackerPlayer> v = visible();
        if (v.isEmpty()) return;
        selected = v.get(0).name;
        sPos[SC_PROFILE] = 0;
    }

    private void step(int id, int dir) {
        var s = DataStore.settings;
        switch (id) {
            case ST_IDLE -> {
                int i = 0;
                for (int k = 0; k < IDLE_STEPS.length; k++) if (IDLE_STEPS[k] <= s.trackerSessionIdleMins) i = k;
                s.trackerSessionIdleMins = IDLE_STEPS[GuiUtil.clamp(i + dir, 0, IDLE_STEPS.length - 1)];
            }
            case ST_JVOL   -> s.partyFinderJoinSoundVolume = stepF(s.partyFinderJoinSoundVolume, 0.1f, 0f, 1f, dir);
            case ST_JPITCH -> s.partyFinderJoinSoundPitch = stepF(s.partyFinderJoinSoundPitch, 0.1f, 0.5f, 2f, dir);
            case ST_JDELAY -> s.partyFinderJoinSoundDelay = stepF(s.partyFinderJoinSoundDelay, 0.25f, 0f, 5f, dir);
            case ST_FVOL   -> s.partyFinderFullPartyVolume = stepF(s.partyFinderFullPartyVolume, 0.1f, 0f, 1f, dir);
            case ST_FPITCH -> s.partyFinderFullPartyPitch = stepF(s.partyFinderFullPartyPitch, 0.1f, 0.5f, 2f, dir);
            case ST_FREPS  -> s.partyFinderFullPartyRepeats = GuiUtil.clamp(s.partyFinderFullPartyRepeats + dir, 1, 10);
            case ST_FGAP   -> s.partyFinderFullPartyRepeatDelay = stepF(s.partyFinderFullPartyRepeatDelay, 0.05f, 0.05f, 2f, dir);
            case ST_KVOL   -> s.autoKickSoundVolume = stepF(s.autoKickSoundVolume, 0.1f, 0f, 1f, dir);
            case ST_KPITCH -> s.autoKickSoundPitch = stepF(s.autoKickSoundPitch, 0.1f, 0.5f, 2f, dir);
            default -> {}
        }
        DataStore.saveSettings();
    }

    private static float stepF(float v, float step, float min, float max, int dir) {
        float n = Math.round(v / step + dir) * step;
        return Math.max(min, Math.min(max, Math.round(n * 100f) / 100f));
    }

    private void copyPb(int v) {
        String f = TrackerSplits.FLOORS[floorSel];
        List<String> names = pbRows(f);
        if (v < 0) {
            long rs = 0, ts = 0;
            for (String n : names) {
                if (!DungeonSplits.inBestSplits(n)) continue;
                long[] pb = DataStore.getSplitPB(f, n);
                if (pb != null) { rs += pb[0]; ts += pb[1]; }
            }
            copy(f + " Best Splits " + t(rs) + " (" + t(ts) + " tick)");
        } else if (v < names.size()) {
            long[] pb = DungeonSplits.splitPb(f, names.get(v));
            copy(f + " " + names.get(v) + " PB " + t(pb == null ? 0 : pb[0]) + " (" + t(pb == null ? 0 : pb[1]) + " tick)");
        }
    }

    private void copyBest(int v) {
        String f = TrackerSplits.FLOORS[floorSel];
        TrackerStore.BestRun br = TrackerStore.bestRun(f, partySize);
        if (br == null) return;
        if (v == -1) copy(f + " best run " + t(br.real) + " (" + t(br.tick) + " tick)");
        else if (v == -3) copy(f + " best run " + DungeonSplits.SCORE_300 + " " + t(br.score300Real) + " (" + t(br.score300Tick) + " tick)");
        else if (v == -2) copy(f + " best run " + BOSS_ENTRY + " " + t(bestEntry(br.reals)) + " (" + t(bestEntry(br.ticks)) + " tick)");
        else {
            String[] names = runNames(f);
            if (v < names.length) copy(f + " best run " + names[v] + " " + t(runPart(br, names, br.reals, v)) + " (" + t(runPart(br, names, br.ticks, v)) + " tick)");
        }
    }

    private void copy(String text) {
        minecraft.keyboardHandler.setClipboard(text);
        toast("Copied ", text);
    }

    private void openPlayer(String name, String f) {
        if (f != null) floorIdx = floorIndex(f);
        setTab(TAB_PLAYERS);
        selected = name;
        searchBox.setValue("");
        sPos[SC_PROFILE] = 0;
        List<TrackerPlayer> v = visible();
        for (int i = 0; i < v.size(); i++) {
            if (v.get(i).name.equals(name)) { sPos[SC_ROSTER] = Math.max(0, i * ROW_H - ROW_H * 3); break; }
        }
    }

    private void commitNote() {
        editingNote = false;
        blur(noteBox);
        TrackerPlayer p = TrackerStore.get(selected);
        if (p == null) return;
        String text = noteBox.getValue().trim();
        String next = text.isEmpty() ? null : text;
        if (next == null ? p.note == null : next.equals(p.note)) return;
        p.note = next;
        TrackerStore.markPlayersDirty();
        toast(next == null ? "Cleared note for " + p.shown() : "Saved note for " + p.shown());
    }

    private void commitKickNote() {
        editingKickNote = false;
        blur(kickNoteBox);
        String name = kickSel == null ? null : DataStore.settings.kickList.get(kickSel);
        if (name == null) return;
        String text = kickNoteBox.getValue().trim();
        String next = text.isEmpty() ? null : text;
        TrackerPlayer p = TrackerStore.get(name);
        if (p == null) {
            if (next == null) return;
            p = TrackerStore.getOrCreate(name);
        }
        if (next == null ? p.note == null : next.equals(p.note)) return;
        p.note = next;
        if (next == null && p.runs == 0) TrackerStore.players.remove(name.toLowerCase(Locale.ROOT));
        TrackerStore.markPlayersDirty();
        toast(next == null ? "Cleared reason for " + name : "Saved reason for " + name);
    }

    private void saveTemplate() {
        if (!tplDirty) return;
        tplDirty = false;
        DataStore.saveSettings();
    }

    private static String soundId(int which) {
        var s = DataStore.settings;
        return which == 0 ? s.partyFinderJoinSoundId : which == 1 ? s.partyFinderFullPartySoundId : s.autoKickSoundId;
    }

    private void pickSound(String id) {
        var s = DataStore.settings;
        int which = soundOpen;
        switch (which) {
            case 0 -> s.partyFinderJoinSoundId = id;
            case 1 -> s.partyFinderFullPartySoundId = id;
            default -> s.autoKickSoundId = id;
        }
        DataStore.saveSettings();
        closeSound();
        float vol = which == 0 ? s.partyFinderJoinSoundVolume : which == 1 ? s.partyFinderFullPartyVolume : s.autoKickSoundVolume;
        float pit = which == 0 ? s.partyFinderJoinSoundPitch : which == 1 ? s.partyFinderFullPartyPitch : s.autoKickSoundPitch;
        SoundUtil.play(id, vol, pit, SoundEvents.NOTE_BLOCK_PLING.value());
    }

    private void closeSound() {
        soundOpen = -1;
        popW = 0;
        blur(soundBox);
    }

    private void submitKick() {
        String name = kickBox.getValue().trim();
        if (!name.matches("\\w{1,16}")) {
            toast("Type a name first: 1-16 letters, numbers or underscores");
            return;
        }
        String uuid = AutoKick.uuidOf(name);
        if (uuid != null) {
            toast(DataStore.settings.kickList.get(uuid) + " is already on your kicklist");
            kickSel = uuid;
        } else {
            pendingKickSelect = name;
            toast("Adding " + name + " to your kicklist");
            AutoKick.addPlayer(name, msg -> toast(ChatUtil.stripColor(msg)));
        }
        kickBox.setValue("");
        blur(kickBox);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sxv, double syv) {
        int x = (int) Math.floor((mx - ox) / scale), y = (int) Math.floor((my - oy) / scale);
        if (soundOpen >= 0 && sOn[SC_POP] && x >= popX && x < popX + popW && y >= popY && y < popY + popH) {
            sPos[SC_POP] = Math.max(0, Math.min(sMax[SC_POP], sPos[SC_POP] - GuiUtil.scrollSteps(syv) * POP_ROW_H));
            return true;
        }
        for (int i = scCount - 1; i >= 0; i--) {
            int id = scOrder[i];
            if (id == SC_POP || sMax[id] <= 0 || x < sx[id] || x >= sx[id] + sw[id] || y < sy[id] || y >= sy[id] + sh[id]) continue;
            sPos[id] = Math.max(0, Math.min(sMax[id], sPos[id] - GuiUtil.scrollSteps(syv) * 20));
            return true;
        }
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (barDrag < 0) return super.mouseDragged(event, dx, dy);
        int my = (int) Math.floor((event.y() - oy) / scale);
        ErrorReport.run("E1111", "Tracker Scrollbar", () -> dragBar(my));
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        barDrag = -1;
        return super.mouseReleased(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        boolean enter = key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER, esc = key == InputConstants.KEY_ESCAPE;
        if (key == InputConstants.KEY_TAB) return true;
        if (soundOpen >= 0) {
            if (esc) { closeSound(); return true; }
            if (enter) {
                String v = soundBox.getValue().trim();
                if (soundMatches.contains(v)) pickSound(v);
                else if (!soundMatches.isEmpty()) pickSound(soundMatches.get(0));
                return true;
            }
            return super.keyPressed(event);
        }
        if (editingNote) {
            if (enter) { commitNote(); return true; }
            if (esc) { editingNote = false; blur(noteBox); return true; }
            return super.keyPressed(event);
        }
        if (editingKickNote) {
            if (enter) { commitKickNote(); return true; }
            if (esc) { editingKickNote = false; blur(kickNoteBox); return true; }
            return super.keyPressed(event);
        }
        if (tplBox.isFocused()) {
            if (enter || esc) { blur(tplBox); saveTemplate(); return true; }
            return super.keyPressed(event);
        }
        if (kickBox.isFocused()) {
            if (enter) { submitKick(); return true; }
            if (esc) { blur(kickBox); return true; }
            return super.keyPressed(event);
        }
        if (searchBox.isFocused()) {
            if (esc || enter) {
                blur(searchBox);
                if (enter) {
                    List<TrackerPlayer> v = visible();
                    if (!v.isEmpty()) selected = v.get(0).name;
                }
                return true;
            }
            return super.keyPressed(event);
        }
        if (lootBox.isFocused()) {
            if (esc || enter) { blur(lootBox); return true; }
            return super.keyPressed(event);
        }
        if (esc) { onClose(); return true; }
        return true;
    }

    @Override
    public void onClose() {
        if (editingNote) commitNote();
        if (editingKickNote) commitKickNote();
        saveTemplate();
        DataStore.saveSettings();
        TrackerStore.flushNow();
        minecraft.gui.setScreen(parent);
    }
}
