package com.system22.gui.dungeon;

import com.system22.data.DataStore;
import com.system22.feature.dungeon.croesus.CroesusIcons;
import com.system22.feature.dungeon.croesus.CroesusPrices;
import com.system22.util.GuiUtil;
import com.system22.util.OpenAnim;
import com.system22.util.SmoothShapes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class CroesusScreen extends Screen {

    private static final int C_BG        = 0xFF060A13;
    private static final int C_PANEL     = 0xFF0B1120;
    private static final int C_PANEL_TOP = 0xFF0F1729;
    private static final int C_LOGO      = 0xFF140D2A;
    private static final int C_LINE      = 0xFF1A2540;
    private static final int C_LINE2     = 0xFF24324F;
    private static final int C_TEXT      = 0xFFDBE3F4;
    private static final int C_SUB       = 0xFFB9C6E6;
    private static final int C_DIM       = 0xFF7B8AA8;
    private static final int C_FAINT     = 0xFF4A5877;
    private static final int C_ACC       = 0xFFA66BFF;
    private static final int C_ACC_DEEP  = 0xFF6D4BFF;
    private static final int C_GOOD      = 0xFF35D07F;
    private static final int C_BAD       = 0xFFFF5A6E;
    private static final int C_COIN      = 0xFFF5B83D;
    private static final int C_COIN_RIM  = 0xFFA86E12;
    private static final int C_COIN_LIT  = 0xFFFFE29A;
    private static final int C_HOVER     = 0x0CFFFFFF;
    private static final int C_OTHER     = 0xFF4A5877;
    private static final int C_GLOW      = 0x662A1466;
    private static final int C_LOGO_GLOW = 0x40A66BFF;
    private static final int C_ACC_BG     = mix(C_BG, C_ACC, 0.18f);
    private static final int C_ACC_BG_HOV = mix(C_BG, C_ACC, 0.30f);
    private static final int C_TAB_ON     = mix(C_PANEL, C_ACC, 0.15f);
    private static final int C_TAB_EDGE   = mix(C_PANEL, C_ACC, 0.40f);
    private static final int C_TILE       = mix(C_PANEL, 0xFF000000, 0.20f);
    private static final int[] SLICES     = {0xFFA66BFF, 0xFF4F7CFF, 0xFFE056FD, 0xFFFF9F43, 0xFF2ED8C3};

    private static final String[] CATS = {
            "DIVINE", "MYTHIC", "LEGENDARY", "EPIC", "RARE", "UNCOMMON", "COMMON",
            "SPECIAL", "VERY_SPECIAL", "BOOK", "SHARD", "ESSENCE", "OTHER"};
    private static final String[] CAT_LABELS = {
            "DIVINE", "MYTHIC", "LEGENDARY", "EPIC", "RARE", "UNCOMMON", "COMMON",
            "SPECIAL", "VERY SPECIAL", "BOOK", "SHARD", "ESSENCE", "OTHER"};
    private static final int[] CAT_COLORS = {
            0xFF55FFFF, 0xFFFF55FF, 0xFFFFAA00, 0xFFC24FE0, 0xFF7A7AFF, 0xFF55FF55, 0xFFD0D6E2,
            0xFFFF5555, 0xFFFF5555, 0xFF8FB4FF, 0xFF5CE1D0, 0xFF9AA7C2, 0xFF7B8AA8};
    private static final int ESSENCE = 11;
    private static final int OTHER   = 12;

    private static final String[] SKULL = {".XXXXX.", "XXXXXXX", "X..X..X", "X..X..X", "XXXXXXX", ".XX.XX.", ".X.X.X."};
    private static final String TITLE     = "§lSKYBLOCK DUNGEONS ";
    private static final String TITLE_TAG = "§l/loot";
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.US);

    private static final float TOP = (float) (-Math.PI / 2);
    private static final float TAU = (float) (Math.PI * 2);
    private static final float[] PIE_FROM     = {0f};
    private static final float[] PIE_TO       = {(float) (1.5 * Math.PI)};
    private static final float[] PIE_CUT_FROM = {TOP};
    private static final float[] PIE_CUT_TO   = {0f};
    private static final int[] ACC_ONLY       = {C_ACC};
    private static final int[] ACC_FADED      = {0x99A66BFF};

    private static final int W = 780, H = 440, PAD = 12, GAP = 8;
    private static final int LOGO = 40, TITLE_X = PAD + LOGO + 10;
    private static final int KPI_RUNS_W = 76, KPI_VALUE_W = 104, KPI_W = KPI_RUNS_W + KPI_VALUE_W, KPI_X = W - PAD - KPI_W, KPI_H = 40;
    private static final int BAR_Y = 68, BAR_H = 16, RESET_W = 64;
    private static final int MAIN_Y = 92, MAIN_H = 311;
    private static final int FOOT_LINE = MAIN_Y + MAIN_H + 8, FOOT_ROW = FOOT_LINE + 5, DONE_W = 44, DONE_X = W - PAD - DONE_W;
    private static final int SIDE_W = 220, MARKET_W = W - 2 * PAD - GAP - SIDE_W, SIDE_X = PAD + MARKET_W + GAP, SIDE_R = SIDE_X + SIDE_W - 10;
    private static final int SEARCH_W = 160, SEARCH_H = 14, SEARCH_X = PAD + MARKET_W - 10 - SEARCH_W, SEARCH_Y = MAIN_Y + 7;
    private static final int TABS_Y = MAIN_Y + 27, TAB_H = 13;
    private static final int HEAD_Y = MAIN_Y + 47, LIST_TOP = MAIN_Y + 60, ROW_H = 22, VISIBLE_ROWS = 11;
    private static final int ICON_X = PAD + 10, NAME_X = ICON_X + 26;
    private static final int PER_R = PAD + MARKET_W - 16, SHARE_R = PER_R - 62, VALUE_R = SHARE_R - 78, PRICE_R = VALUE_R - 62, QTY_R = PRICE_R - 62;
    private static final int NAME_W = QTY_R - 42 - NAME_X;
    private static final int PORT_H = 108, STATS_Y = MAIN_Y + PORT_H + GAP, STATS_H = MAIN_Y + MAIN_H - STATS_Y;
    private static final int DONUT_R = 34, DONUT_IN = 25, DONUT_X = SIDE_X + 10 + DONUT_R, DONUT_Y = MAIN_Y + 28 + DONUT_R;
    private static final int LEGEND_X = SIDE_X + 10 + 2 * DONUT_R + 10, LEGEND_H = 11;
    private static final int POP_W = 240, POP_H = 64;

    private static final String[] HEADS = {"ITEM", "QTY", "PRICE", "VALUE", "SHARE", "PER RUN"};
    private static final int[] HEAD_L = {ICON_X, QTY_R - 40, PRICE_R - 56, VALUE_R - 56, SHARE_R - 72, PER_R - 56};
    private static final int[] HEAD_R = {QTY_R - 42, QTY_R, PRICE_R, VALUE_R, SHARE_R, PER_R};

    private record Row(String name, String display, int count, double unit, double value, double share, int cat,
                       ItemStack icon, String initial, String label, boolean cut, String countText, String unitText,
                       String valueText, String shareText, String perText) {}

    private record Label(String[] glyphs, int[] offsets, int width) {}

    private final Screen parent;
    private final OpenAnim openAnim = new OpenAnim();

    private float scale = 1f, tTitle = 2f, tKpi = 1.5f, tSmall = 0.5f;
    private int ox, oy;
    private int scroll, maxScroll;
    private boolean resetArmed;
    private long refreshedAt;

    private List<Row> all = List.of();
    private List<Row> rows = List.of();
    private boolean dirty = true;
    private int pricesSeen = -1;
    private long pricedSeen = -1;
    private int downSeen = -1;
    private String status = "";
    private int statusColor = C_DIM;

    private int sortKey = 3;
    private boolean sortDesc = true;
    private int cat = -1;
    private int[] tabCats = {-1}, tabX = {0}, tabW = {0};
    private double maxShare = 1;

    private String kpiRuns = "0", kpiTotal = "0", donutTotal = "0";
    private String[] statLabels = {}, statValues = {};
    private int[] statColors = {};
    private String[] legendNames = {}, legendPcts = {};
    private Component[] legendTips = {};
    private int[] legendColors = {};
    private float[] sliceFrom = {}, sliceTo = {};

    private final int[] segX = new int[CroesusPrices.MODES.length];
    private final int[] segW = new int[CroesusPrices.MODES.length];
    private final int[] pillW = new int[CATS.length];
    private final int[] pillBg = new int[CATS.length];
    private final int[] pillEdge = new int[CATS.length];
    private final Label[] headL = new Label[HEADS.length];
    private Label subL, runsL, lootL, marketL, portL, statsL, totalL, sysL, numL;
    private int titleW;

    private EditBox searchBox;
    private EditBox countBox;
    private boolean editRuns;

    public CroesusScreen(Screen parent) {
        super(Component.literal("Croesus Tracker"));
        this.parent = parent;
    }

    @Override public boolean isPauseScreen()    { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override
    protected void init() {
        CroesusPrices.refresh();
        refreshedAt = System.currentTimeMillis();
        editRuns = false;
        dirty = true;

        int gs = minecraft.getWindow().getGuiScale();
        float fit = Math.min(1f, Math.min((width - 16f) / W, (height - 16f) / H));
        float snapped = (float) Math.floor(fit * gs * 2f + 1e-4f) / 2f;
        scale = snapped >= 0.5f ? snapped / gs : fit;
        float base = gs * scale;
        tTitle = snap(2f, base);
        tKpi = snap(1.5f, base);
        tSmall = snap(0.5f, base);
        ox = Math.round((width - W * scale) / 2f);
        oy = Math.round((height - H * scale) / 2f);

        int x = W - PAD;
        for (int i = segW.length - 1; i >= 0; i--) {
            segW[i] = font.width(CroesusPrices.MODES[i]) + 16;
            x -= segW[i];
            segX[i] = x;
        }
        for (int i = 0; i < CATS.length; i++) {
            pillW[i] = (int) Math.ceil(font.width(CAT_LABELS[i]) * tSmall) + 6;
            pillBg[i] = mix(C_PANEL, CAT_COLORS[i], 0.12f);
            pillEdge[i] = mix(C_PANEL, CAT_COLORS[i], 0.55f);
        }
        titleW = Math.round(font.width(TITLE) * tTitle);
        subL = label("CHEST LOOT TRACKER", 1, false);
        runsL = label("RUNS", 1, false);
        lootL = label("LOOT VALUE", 1, false);
        marketL = label("MARKET", 1, true);
        portL = label("PORTFOLIO", 1, true);
        statsL = label("STATS", 1, true);
        totalL = label("TOTAL VALUE", 1, false);
        sysL = label("SYSTEM", 1, false);
        numL = label("22", 1, false);
        for (int i = 0; i < HEADS.length; i++) headL[i] = label(HEADS[i], 1, false);

        String query = searchBox == null ? "" : searchBox.getValue();
        searchBox = new EditBox(font, SEARCH_X + 5, SEARCH_Y + 3, SEARCH_W - 10, 8, Component.empty());
        searchBox.setBordered(false);
        searchBox.setMaxLength(32);
        searchBox.setValue(query);
        searchBox.setResponder(s -> { scroll = 0; dirty = true; });
        addWidget(searchBox);

        countBox = new EditBox(font, 0, 0, 10, 10, Component.empty());
        countBox.setBordered(false);
        countBox.setMaxLength(9);
        countBox.setResponder(s -> {
            String digits = s.replaceAll("\\D", "");
            if (!digits.equals(s)) countBox.setValue(digits);
        });
        addWidget(countBox);
    }

    private static float snap(float size, float base) {
        return Math.max(1f, Math.round(base * size * 2f)) / (2f * base);
    }

    private double lx(double mx) { return (mx - ox) / scale; }
    private double ly(double my) { return (my - oy) / scale; }

    private static boolean in(double x, double y, int bx, int by, int bw, int bh) {
        return x >= bx && x < bx + bw && y >= by && y < by + bh;
    }

    private static int mix(int base, int color, float t) {
        int r = Math.round((base >> 16 & 0xFF) + ((color >> 16 & 0xFF) - (base >> 16 & 0xFF)) * t);
        int g = Math.round((base >> 8 & 0xFF) + ((color >> 8 & 0xFF) - (base >> 8 & 0xFF)) * t);
        int b = Math.round((base & 0xFF) + ((color & 0xFF) - (base & 0xFF)) * t);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    private static int alpha(int color, int a) {
        return (color & 0xFFFFFF) | (a << 24);
    }

    private static int catIndex(String c) {
        for (int i = 0; i < CATS.length; i++) if (CATS[i].equals(c)) return i;
        return OTHER;
    }

    private String fit(String s, int max) {
        if (font.width(s) <= max) return s;
        return font.plainSubstrByWidth(s, Math.max(0, max - font.width("..."))) + "...";
    }

    private static String pct(double v) {
        return String.format(Locale.US, "%.1f%%", v * 100);
    }

    private static String grouped(long v) {
        return String.format(Locale.US, "%,d", v);
    }

    private Label label(String s, int gap, boolean bold) {
        String[] glyphs = new String[s.length()];
        int[] offsets = new int[s.length()];
        int x = 0;
        for (int i = 0; i < s.length(); i++) {
            glyphs[i] = bold ? "§l" + s.charAt(i) : String.valueOf(s.charAt(i));
            offsets[i] = x;
            x += font.width(glyphs[i]) + gap;
        }
        return new Label(glyphs, offsets, s.isEmpty() ? 0 : x - gap);
    }

    private void rebuild() {
        dirty = false;
        pricesSeen = CroesusPrices.version();
        int runs = DataStore.croesusRuns, per = Math.max(1, runs);

        List<Map.Entry<String, Integer>> loot = new ArrayList<>(DataStore.croesusLoot.entrySet());
        int n = loot.size();
        double[] unit = new double[n];
        int[] cats = new int[n];
        boolean[] present = new boolean[CATS.length];
        double total = 0, essence = 0;
        long drops = 0;
        int unpriced = 0;
        for (int i = 0; i < n; i++) {
            String name = loot.get(i).getKey();
            int count = loot.get(i).getValue();
            unit[i] = CroesusPrices.value(name);
            double v = unit[i] * count;
            total += v;
            if (name.endsWith(" Essence")) essence += v;
            else drops += count;
            if (unit[i] <= 0) unpriced++;
            cats[i] = catIndex(CroesusPrices.category(name));
            present[cats[i]] = true;
        }

        List<Row> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            String name = loot.get(i).getKey();
            String display = CroesusPrices.displayName(name);
            int count = loot.get(i).getValue();
            double v = unit[i] * count, share = total > 0 ? v / total : 0;
            String label = fit(display, NAME_W);
            out.add(new Row(name, display, count, unit[i], v, share, cats[i], CroesusIcons.icon(name),
                    display.substring(0, 1), label, !label.equals(display), grouped(count),
                    CroesusPrices.fmt(unit[i]), CroesusPrices.fmt(v), pct(share), CroesusPrices.fmt(v / per)));
        }
        all = out;

        int tabs = 1;
        for (boolean p : present) if (p) tabs++;
        tabCats = new int[tabs];
        tabX = new int[tabs];
        tabW = new int[tabs];
        tabCats[0] = -1;
        for (int i = 0, t = 1; i < CATS.length; i++) if (present[i]) tabCats[t++] = i;
        if (cat >= 0 && !present[cat]) cat = -1;
        for (int i = 0, x = PAD + 10; i < tabs; i++) {
            tabW[i] = font.width(tabCats[i] < 0 ? "ALL" : CAT_LABELS[tabCats[i]]) + 12;
            tabX[i] = x;
            x += tabW[i] + 3;
        }

        String q = searchBox == null ? "" : searchBox.getValue().strip().toLowerCase(Locale.ROOT);
        List<Row> vis = new ArrayList<>();
        for (Row r : all) {
            if ((cat < 0 || r.cat() == cat) && r.name().toLowerCase(Locale.ROOT).contains(q)) vis.add(r);
        }
        Comparator<Row> byValue = Comparator.comparingDouble(Row::value);
        Comparator<Row> c = switch (sortKey) {
            case 0  -> Comparator.comparing(Row::display, String.CASE_INSENSITIVE_ORDER);
            case 1  -> Comparator.comparingInt(Row::count);
            case 2  -> Comparator.comparingDouble(Row::unit);
            default -> byValue;
        };
        vis.sort((sortDesc ? c.reversed() : c).thenComparing(byValue.reversed()));
        rows = vis;
        maxShare = 0;
        for (Row r : vis) maxShare = Math.max(maxShare, r.share());
        if (maxShare <= 0) maxShare = 1;
        maxScroll = Math.max(0, rows.size() - VISIBLE_ROWS);
        scroll = Math.min(scroll, maxScroll);

        Row best = null, common = null;
        for (Row r : all) {
            if (r.unit() > 0 && (best == null || r.unit() > best.unit())) best = r;
            if (r.cat() != ESSENCE && (common == null || r.count() > common.count())) common = r;
        }
        List<String> labels = new ArrayList<>(List.of("Total runs", "Value per run", "Drops", "Best drop", "Most common", "Essence share", "Total value"));
        List<String> values = new ArrayList<>(List.of(
                grouped(runs),
                CroesusPrices.fmt(total / per),
                grouped(drops),
                best == null ? "-" : fit(best.display(), statRoom("Best drop")),
                common == null ? "-" : mostCommon(common),
                total > 0 ? pct(essence / total) : "-",
                CroesusPrices.fmt(total)));
        if (unpriced > 0) {
            labels.add("Unpriced");
            values.add(String.valueOf(unpriced));
        }
        statLabels = labels.toArray(String[]::new);
        statValues = values.toArray(String[]::new);
        statColors = new int[statLabels.length];
        for (int i = 0; i < statColors.length; i++) statColors[i] = i == 6 ? C_GOOD : C_TEXT;

        List<Row> byVal = new ArrayList<>();
        for (Row r : all) if (r.value() > 0) byVal.add(r);
        byVal.sort(byValue.reversed());
        int k = Math.min(5, byVal.size());
        double rest = 0;
        for (int i = k; i < byVal.size(); i++) rest += byVal.get(i).value();
        int m = k + (rest > 0 ? 1 : 0);
        legendNames = new String[m];
        legendPcts = new String[m];
        legendTips = new Component[m];
        legendColors = new int[m];
        sliceFrom = new float[m];
        sliceTo = new float[m];
        float a = TOP, gap = m > 1 ? 0.035f : 0f;
        for (int i = 0; i < m; i++) {
            double v = i < k ? byVal.get(i).value() : rest;
            String name = i < k ? byVal.get(i).display() : "Other";
            legendColors[i] = i < k ? SLICES[i] : C_OTHER;
            legendPcts[i] = pct(v / total);
            legendNames[i] = fit(name, SIDE_R - LEGEND_X - 14 - font.width(legendPcts[i]));
            legendTips[i] = Component.literal(name + ": " + CroesusPrices.fmt(v) + " (" + legendPcts[i] + ")");
            float span = (float) (v / total * TAU);
            float trim = span > gap * 2 ? gap / 2 : 0f;
            sliceFrom[i] = a + trim;
            sliceTo[i] = a + span - trim;
            a += span;
        }

        kpiRuns = grouped(runs);
        kpiTotal = CroesusPrices.fmt(total);
        donutTotal = "§l" + kpiTotal;
    }

    private int statRoom(String label) {
        return SIDE_W - 28 - font.width(label);
    }

    private String mostCommon(Row r) {
        String count = " x" + grouped(r.count());
        return fit(r.display(), statRoom("Most common") - font.width(count)) + count;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        long now = System.currentTimeMillis();
        if (now - refreshedAt > 30_000L) {
            refreshedAt = now;
            CroesusPrices.refresh();
        }
        if (dirty || CroesusPrices.version() != pricesSeen) rebuild();
        long at = CroesusPrices.pricedAt();
        int down = CroesusPrices.down();
        if (at != pricedSeen || down != downSeen) {
            pricedSeen = at;
            downSeen = down;
            if (down != 0) {
                status = "Couldn't reach " + CroesusPrices.downNames(down) + " - retrying";
                statusColor = C_BAD;
            } else {
                status = at == 0 ? "Loading prices..." : "Prices updated " + TIME.format(Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()));
                statusColor = C_DIM;
            }
        }

        g.fill(0, 0, width, height, 0x80000000);
        openAnim.push(g, width / 2f, height / 2f);
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(ox, oy);
        pose.scale(scale, scale);

        int hx = resetArmed ? -1 : (int) Math.floor(lx(mx));
        int hy = resetArmed ? -1 : (int) Math.floor(ly(my));
        drawHeader(g, hx, hy, delta);
        drawToolbar(g, hx, hy, now);
        drawMarket(g, hx, hy, mx, my, delta);
        drawPortfolio(g, hx, hy, mx, my);
        drawStats(g);
        drawFooter(g, hx, hy);
        if (resetArmed) drawResetPopup(g, (int) Math.floor(lx(mx)), (int) Math.floor(ly(my)));

        pose.popMatrix();
        openAnim.pop(g);
        super.extractRenderState(g, mx, my, delta);
    }

    private void text(GuiGraphicsExtractor g, String s, int x, int y, int color) {
        g.text(font, s, x, y, color, false);
    }

    private void right(GuiGraphicsExtractor g, String s, int r, int y, int color) {
        g.text(font, s, r - font.width(s), y, color, false);
    }

    private void centered(GuiGraphicsExtractor g, String s, int cx, int y, int color) {
        g.text(font, s, cx - font.width(s) / 2, y, color, false);
    }

    private void scaled(GuiGraphicsExtractor g, String s, float x, float y, float size, int color) {
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(size, size);
        g.text(font, s, 0, 0, color, false);
        pose.popMatrix();
    }

    private void draw(GuiGraphicsExtractor g, Label l, float x, float y, float size, int color) {
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        if (size != 1f) pose.scale(size, size);
        for (int i = 0; i < l.glyphs().length; i++) {
            String c = l.glyphs()[i];
            if (c.equals(" ")) continue;
            g.text(font, c, l.offsets()[i], 0, c.equals("·") ? C_ACC : color, false);
        }
        pose.popMatrix();
    }

    private static void box(GuiGraphicsExtractor g, float x, float y, float w, float h, float r, int border, int fill) {
        SmoothShapes.rect(g, x, y, x + w, y + h, r, border);
        SmoothShapes.rect(g, x + 1, y + 1, x + w - 1, y + h - 1, r - 1, fill);
    }

    private static void panel(GuiGraphicsExtractor g, float x, float y, float w, float h) {
        SmoothShapes.rect(g, x, y, x + w, y + h, 6, C_LINE);
        SmoothShapes.gradient(g, x + 1, y + 1, x + w - 1, y + h - 1, 5, C_PANEL_TOP, C_PANEL, false);
    }

    private static void coin(GuiGraphicsExtractor g, float cx, float cy) {
        SmoothShapes.disc(g, cx, cy, 3f, C_COIN_RIM);
        SmoothShapes.disc(g, cx - 0.35f, cy - 0.35f, 2.35f, C_COIN);
        SmoothShapes.disc(g, cx - 1f, cy - 1f, 0.9f, C_COIN_LIT);
    }

    private static void arrow(GuiGraphicsExtractor g, int x, int y, boolean down, int color) {
        for (int i = 0; i < 3; i++) {
            int row = down ? i : 2 - i;
            g.fill(x + i, y + row, x + 5 - i, y + row + 1, color);
        }
    }

    private void button(GuiGraphicsExtractor g, int x, int y, int w, String s, int mx, int my,
                        int edge, int color, boolean lit, int fill) {
        boolean hov = lit || in(mx, my, x, y, w, BAR_H);
        box(g, x, y, w, BAR_H, 4, hov ? edge : C_LINE2, fill);
        centered(g, s, x + w / 2, y + 4, hov ? edge : color);
    }

    private void drawHeader(GuiGraphicsExtractor g, int mx, int my, float delta) {
        SmoothShapes.rect(g, -1, -1, W + 1, H + 1, 11, C_LINE2);
        SmoothShapes.rect(g, 0, 0, W, H, 10, C_BG);
        SmoothShapes.rect(g, 1, 1, W - 1, 64, 9, 9, 0, 0, C_GLOW, C_GLOW & 0xFFFFFF, false, 0f);

        SmoothShapes.glow(g, PAD, PAD, PAD + LOGO, PAD + LOGO, 7, C_LOGO_GLOW, 14);
        SmoothShapes.rect(g, PAD, PAD, PAD + LOGO, PAD + LOGO, 7, C_ACC);
        SmoothShapes.rect(g, PAD + 2, PAD + 2, PAD + LOGO - 2, PAD + LOGO - 2, 5, C_LOGO);
        for (int y = 0; y < SKULL.length; y++) {
            for (int x = 0; x < SKULL[y].length(); x++) {
                if (SKULL[y].charAt(x) != 'X') continue;
                int px = PAD + 6 + x * 4, py = PAD + 6 + y * 4;
                g.fill(px, py, px + 4, py + 4, C_ACC);
            }
        }

        scaled(g, TITLE, TITLE_X, 18, tTitle, C_TEXT);
        scaled(g, TITLE_TAG, TITLE_X + titleW, 18, tTitle, C_ACC);
        draw(g, subL, TITLE_X, 38, 1f, C_SUB);

        box(g, KPI_X, PAD, KPI_W, KPI_H, 6, C_LINE2, C_PANEL);
        int vx = KPI_X + KPI_RUNS_W;
        g.fill(vx, PAD + 7, vx + 1, PAD + KPI_H - 7, C_LINE2);
        boolean runsHov = in(mx, my, KPI_X, PAD, KPI_RUNS_W, KPI_H);
        draw(g, runsL, KPI_X + 10, PAD + 8, 1f, runsHov || editRuns ? C_ACC : C_DIM);
        if (editRuns) drawCountBox(g, KPI_X + 10, PAD + 24, KPI_RUNS_W - 20, mx, my, delta);
        else scaled(g, kpiRuns, KPI_X + 10, PAD + 21, tKpi, C_TEXT);
        draw(g, lootL, vx + 10, PAD + 8, 1f, C_DIM);
        scaled(g, kpiTotal, vx + 10, PAD + 21, tKpi, C_GOOD);

        g.fill(PAD, 60, W - PAD, 61, C_LINE);
    }

    private void drawToolbar(GuiGraphicsExtractor g, int mx, int my, long now) {
        button(g, PAD, BAR_Y, RESET_W, "Reset All", mx, my, C_BAD, C_DIM, resetArmed, C_BG);

        float dx = PAD + RESET_W + 15, dy = BAR_Y + 8;
        int dot = downSeen != 0 ? C_BAD : pricedSeen > 0 ? C_GOOD : C_FAINT;
        if (dot == C_GOOD) {
            float t = (now % 2000L) / 1400f;
            if (t < 1f) SmoothShapes.ring(g, dx, dy, 2.5f, 2.5f + 4.5f * t, alpha(dot, Math.round(0x80 * (1f - t))));
        }
        SmoothShapes.disc(g, dx, dy, 2.5f, dot);
        text(g, status, (int) dx + 7, BAR_Y + 4, statusColor);

        int mode = Math.floorMod(DataStore.settings.croesusPriceMode, segW.length);
        int last = segW.length - 1;
        int gx = segX[0], gw = segX[last] + segW[last] - gx;
        box(g, gx, BAR_Y, gw, BAR_H, 4, C_LINE2, C_BG);
        for (int i = 0; i < segW.length; i++) {
            boolean on = i == mode, hov = in(mx, my, segX[i], BAR_Y, segW[i], BAR_H);
            if (on) {
                float l = i == 0 ? 3 : 0, r = i == last ? 3 : 0;
                SmoothShapes.rect(g, segX[i] + (i == 0 ? 1 : 0), BAR_Y + 1, segX[i] + segW[i] - (i == last ? 1 : 0),
                        BAR_Y + BAR_H - 1, l, r, r, l, C_ACC_BG, C_ACC_BG, false, 0f);
            }
            if (i > 0) g.fill(segX[i], BAR_Y + 1, segX[i] + 1, BAR_Y + BAR_H - 1, C_LINE2);
            centered(g, CroesusPrices.MODES[i], segX[i] + segW[i] / 2, BAR_Y + 4, on || hov ? C_TEXT : C_DIM);
        }
    }

    private void drawMarket(GuiGraphicsExtractor g, int mx, int my, int rawX, int rawY, float delta) {
        panel(g, PAD, MAIN_Y, MARKET_W, MAIN_H);
        int tx = PAD + 10;
        SmoothShapes.rect(g, tx, MAIN_Y + 14, tx + 3, MAIN_Y + 18, 1, C_ACC);
        SmoothShapes.rect(g, tx + 4, MAIN_Y + 11, tx + 7, MAIN_Y + 18, 1, C_ACC);
        SmoothShapes.rect(g, tx + 8, MAIN_Y + 8, tx + 11, MAIN_Y + 18, 1, C_ACC);
        draw(g, marketL, tx + 16, MAIN_Y + 10, 1f, C_TEXT);

        boolean focused = searchBox.isFocused();
        box(g, SEARCH_X, SEARCH_Y, SEARCH_W, SEARCH_H, 4, focused ? C_ACC : C_LINE2, C_BG);
        searchBox.extractRenderState(g, mx, my, delta);
        if (searchBox.getValue().isEmpty() && !focused) text(g, "Search drops...", SEARCH_X + 5, SEARCH_Y + 3, C_FAINT);

        int limit = PAD + MARKET_W - 10;
        for (int i = 0; i < tabCats.length && tabX[i] + tabW[i] <= limit; i++) {
            boolean on = tabCats[i] == cat, hov = in(mx, my, tabX[i], TABS_Y, tabW[i], TAB_H);
            if (on) box(g, tabX[i], TABS_Y, tabW[i], TAB_H, 3, C_TAB_EDGE, C_TAB_ON);
            text(g, tabCats[i] < 0 ? "ALL" : CAT_LABELS[tabCats[i]], tabX[i] + 6, TABS_Y + 3, on || hov ? C_TEXT : C_DIM);
        }

        for (int i = 0; i < HEADS.length; i++) {
            boolean on = i == sortKey, hov = in(mx, my, HEAD_L[i], HEAD_Y - 3, HEAD_R[i] - HEAD_L[i], 14);
            int color = on || hov ? C_TEXT : C_DIM;
            int w = headL[i].width();
            int x = i == 0 ? HEAD_L[0] : HEAD_R[i] - w - (on ? 8 : 0);
            draw(g, headL[i], x, HEAD_Y, 1f, color);
            if (on) arrow(g, x + w + 3, HEAD_Y + 2, sortDesc, color);
        }
        g.fill(PAD + 10, LIST_TOP - 2, PAD + MARKET_W - 10, LIST_TOP - 1, C_LINE2);

        int listH = VISIBLE_ROWS * ROW_H;
        g.enableScissor(PAD + 2, LIST_TOP, PAD + MARKET_W - 2, LIST_TOP + listH);
        for (int i = 0; i < VISIBLE_ROWS; i++) {
            int idx = scroll + i;
            if (idx >= rows.size()) break;
            drawRow(g, rows.get(idx), LIST_TOP + i * ROW_H, mx, my, rawX, rawY);
        }
        g.disableScissor();

        if (rows.isEmpty()) {
            String hint = all.isEmpty() ? "Open a Croesus chest to start tracking loot" : "No drops match";
            centered(g, hint, PAD + MARKET_W / 2, LIST_TOP + listH / 2 - 4, C_DIM);
        }

        if (maxScroll > 0) {
            int bx = PER_R + 3;
            int thumbH = Math.max(12, listH * VISIBLE_ROWS / rows.size());
            int thumbY = LIST_TOP + (listH - thumbH) * scroll / maxScroll;
            SmoothShapes.rect(g, bx, LIST_TOP, bx + 3, LIST_TOP + listH, 1.5f, C_LINE);
            SmoothShapes.rect(g, bx, thumbY, bx + 3, thumbY + thumbH, 1.5f, C_LINE2);
        }
    }

    private void drawRow(GuiGraphicsExtractor g, Row r, int y, int mx, int my, int rawX, int rawY) {
        boolean hov = in(mx, my, PAD + 2, y, MARKET_W - 4, ROW_H);
        if (hov) g.fill(PAD + 2, y, PAD + MARKET_W - 2, y + ROW_H, C_HOVER);
        g.fill(ICON_X, y + ROW_H - 1, PER_R, y + ROW_H, C_LINE);

        int c = CAT_COLORS[r.cat()];
        box(g, ICON_X, y + 1, 20, 20, 4, c, C_TILE);
        if (r.icon().isEmpty()) centered(g, r.initial(), ICON_X + 10, y + 7, c);
        else g.item(r.icon(), ICON_X + 2, y + 3);

        text(g, r.label(), NAME_X, y + 3, C_TEXT);
        box(g, NAME_X, y + 13, pillW[r.cat()], 7, 2, pillEdge[r.cat()], pillBg[r.cat()]);
        scaled(g, CAT_LABELS[r.cat()], NAME_X + 3, y + 15, tSmall, c);

        int ty = y + 7;
        right(g, r.countText(), QTY_R, ty, C_TEXT);
        money(g, r.unitText(), PRICE_R, ty, r.unit() > 0);
        money(g, r.valueText(), VALUE_R, ty, r.value() > 0);

        float bx = SHARE_R - 70;
        SmoothShapes.rect(g, bx, ty + 1.5f, bx + 32, ty + 5.5f, 2, C_LINE);
        float fw = (float) (32 * r.share() / maxShare);
        if (fw > 0.5f) SmoothShapes.gradient(g, bx, ty + 1.5f, bx + Math.max(fw, 4f), ty + 5.5f, 2, C_ACC_DEEP, C_ACC, true);
        right(g, r.shareText(), SHARE_R, ty, C_TEXT);
        money(g, r.perText(), PER_R, ty, r.value() > 0);

        if (hov && r.cut() && mx >= NAME_X && mx < NAME_X + NAME_W) {
            g.setTooltipForNextFrame(font, Component.literal(r.display()), rawX, rawY);
        }
    }

    private void money(GuiGraphicsExtractor g, String s, int r, int y, boolean priced) {
        if (!priced) {
            right(g, "-", r, y, C_FAINT);
            return;
        }
        int w = font.width(s);
        text(g, s, r - w, y, C_TEXT);
        coin(g, r - w - 5.5f, y + 3.5f);
    }

    private void drawPortfolio(GuiGraphicsExtractor g, int mx, int my, int rawX, int rawY) {
        panel(g, SIDE_X, MAIN_Y, SIDE_W, PORT_H);
        float ix = SIDE_X + 15, iy = MAIN_Y + 14;
        SmoothShapes.ring(g, ix, iy, 0f, 5f, PIE_FROM, PIE_TO, ACC_ONLY);
        SmoothShapes.ring(g, ix + 1.2f, iy - 1.2f, 0f, 5f, PIE_CUT_FROM, PIE_CUT_TO, ACC_FADED);
        draw(g, portL, SIDE_X + 26, MAIN_Y + 10, 1f, C_TEXT);

        if (legendColors.length == 0) SmoothShapes.ring(g, DONUT_X, DONUT_Y, DONUT_IN, DONUT_R, C_LINE);
        else SmoothShapes.ring(g, DONUT_X, DONUT_Y, DONUT_IN, DONUT_R, sliceFrom, sliceTo, legendColors);
        centered(g, donutTotal, DONUT_X, DONUT_Y - 6, C_TEXT);
        draw(g, totalL, DONUT_X - totalL.width() * tSmall / 2f, DONUT_Y + 5, tSmall, C_DIM);

        if (legendNames.length == 0) {
            text(g, "Nothing priced yet", LEGEND_X, DONUT_Y - 4, C_DIM);
            return;
        }

        int hovered = -1;
        float dx = mx - DONUT_X, dy = my - DONUT_Y;
        float dist = (float) Math.sqrt(dx * dx + dy * dy);
        if (dist >= DONUT_IN && dist <= DONUT_R) {
            float a = (float) Math.atan2(dy, dx);
            if (a < TOP) a += TAU;
            for (int i = 0; i < sliceFrom.length; i++) if (a >= sliceFrom[i] && a < sliceTo[i]) hovered = i;
        }

        int ly = DONUT_Y - legendNames.length * LEGEND_H / 2;
        for (int i = 0; i < legendNames.length; i++, ly += LEGEND_H) {
            if (in(mx, my, LEGEND_X - 2, ly - 1, SIDE_R - LEGEND_X + 2, LEGEND_H)) hovered = i;
            SmoothShapes.rect(g, LEGEND_X, ly + 1, LEGEND_X + 6, ly + 7, 1.5f, legendColors[i]);
            text(g, legendNames[i], LEGEND_X + 10, ly, C_TEXT);
            right(g, legendPcts[i], SIDE_R, ly, C_DIM);
        }
        if (hovered >= 0) g.setTooltipForNextFrame(font, legendTips[hovered], rawX, rawY);
    }

    private void drawStats(GuiGraphicsExtractor g) {
        panel(g, SIDE_X, STATS_Y, SIDE_W, STATS_H);
        float ix = SIDE_X + 15.5f, iy = STATS_Y + 15.5f;
        SmoothShapes.ring(g, ix, iy, 3.5f, 5f, C_ACC);
        SmoothShapes.rect(g, ix - 0.5f, iy - 3f, ix + 0.5f, iy + 0.5f, 0, C_ACC);
        SmoothShapes.rect(g, ix - 0.5f, iy - 7.5f, ix + 0.5f, iy - 4.5f, 0, C_ACC);
        SmoothShapes.rect(g, ix - 2.5f, iy - 9f, ix + 2.5f, iy - 7.5f, 0.75f, C_ACC);
        draw(g, statsL, SIDE_X + 26, STATS_Y + 10, 1f, C_TEXT);

        int x = SIDE_X + 10, top = STATS_Y + 26;
        int rh = Math.min(26, (STATS_Y + STATS_H - 8 - top) / Math.max(1, statLabels.length));
        for (int i = 0; i < statLabels.length; i++, top += rh) {
            int ty = top + (rh - 9) / 2;
            text(g, statLabels[i], x, ty, C_DIM);
            right(g, statValues[i], SIDE_R, ty, statColors[i]);
            if (i < statLabels.length - 1) g.fill(x, top + rh - 1, SIDE_R, top + rh, C_LINE);
        }
    }

    private void drawFooter(GuiGraphicsExtractor g, int mx, int my) {
        g.fill(PAD, FOOT_LINE, W - PAD, FOOT_LINE + 1, C_LINE);
        int ty = FOOT_ROW + 4;
        int sx = DONE_X - 12 - sysL.width() - 1 - numL.width();
        draw(g, sysL, sx, ty, 1f, C_DIM);
        draw(g, numL, sx + sysL.width() + 1, ty, 1f, C_ACC);
        boolean doneHov = in(mx, my, DONE_X, FOOT_ROW, DONE_W, BAR_H);
        box(g, DONE_X, FOOT_ROW, DONE_W, BAR_H, 4, C_ACC, doneHov ? C_ACC_BG_HOV : C_ACC_BG);
        centered(g, "Done", DONE_X + DONE_W / 2, FOOT_ROW + 4, C_TEXT);
    }

    private int popX()    { return (W - POP_W) / 2; }
    private int popY()    { return (H - POP_H) / 2; }
    private int popBtnW() { return (POP_W - 30) / 2; }
    private int popBtnY() { return popY() + POP_H - BAR_H - 8; }

    private void drawResetPopup(GuiGraphicsExtractor g, int mx, int my) {
        int x = popX(), y = popY(), bw = popBtnW(), by = popBtnY();
        g.nextStratum();
        SmoothShapes.rect(g, 0, 0, W, H, 10, 0xA0000000);
        box(g, x, y, POP_W, POP_H, 6, C_BAD, C_PANEL);
        centered(g, "Are you sure?", x + POP_W / 2, y + 9, C_TEXT);
        centered(g, "This wipes all Croesus loot and runs.", x + POP_W / 2, y + 21, C_DIM);
        button(g, x + 10, by, bw, "Cancel", mx, my, C_ACC, C_TEXT, false, C_PANEL);
        button(g, x + 20 + bw, by, bw, "Confirm", mx, my, C_BAD, C_BAD, false, C_PANEL);
    }

    private void drawCountBox(GuiGraphicsExtractor g, int x, int y, int w, int mx, int my, float delta) {
        box(g, x - 3, y - 3, w + 6, 14, 3, C_ACC, C_BG);
        countBox.setX(x);
        countBox.setY(y);
        countBox.setWidth(w);
        countBox.extractRenderState(g, mx, my, delta);
    }

    private void startEdit() {
        editRuns = true;
        countBox.setValue(String.valueOf(DataStore.croesusRuns));
        countBox.setFocused(true);
        setFocused(countBox);
    }

    private void commitEdit() {
        String v = countBox.getValue();
        DataStore.croesusRuns = v.isEmpty() ? 0 : Integer.parseInt(v);
        DataStore.saveCroesus();
        dirty = true;
        stopEdit();
    }

    private void stopEdit() {
        editRuns = false;
        countBox.setFocused(false);
        if (getFocused() == countBox) setFocused(null);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        if (event.button() != 0) return super.mouseClicked(event, isDoubleClick);
        double x = lx(event.x()), y = ly(event.y());
        if (editRuns) commitEdit();

        if (resetArmed) {
            resetArmed = false;
            if (in(x, y, popX() + 20 + popBtnW(), popBtnY(), popBtnW(), BAR_H)) {
                DataStore.croesusLoot.clear();
                DataStore.croesusRuns = 0;
                DataStore.saveCroesus();
                dirty = true;
            }
            return true;
        }

        if (x < 0 || x >= W || y < 0 || y >= H || in(x, y, DONE_X, FOOT_ROW, DONE_W, BAR_H)) {
            onClose();
            return true;
        }
        if (in(x, y, PAD, BAR_Y, RESET_W, BAR_H)) {
            resetArmed = !DataStore.croesusLoot.isEmpty() || DataStore.croesusRuns > 0;
            return true;
        }
        for (int i = 0; i < segW.length; i++) {
            if (!in(x, y, segX[i], BAR_Y, segW[i], BAR_H)) continue;
            if (DataStore.settings.croesusPriceMode != i) {
                DataStore.settings.croesusPriceMode = i;
                DataStore.saveSettings();
                dirty = true;
            }
            return true;
        }

        if (in(x, y, SEARCH_X, SEARCH_Y, SEARCH_W, SEARCH_H)) {
            searchBox.setFocused(true);
            setFocused(searchBox);
            return true;
        }
        if (searchBox.isFocused()) {
            searchBox.setFocused(false);
            if (getFocused() == searchBox) setFocused(null);
        }

        if (in(x, y, KPI_X, PAD, KPI_RUNS_W, KPI_H)) {
            startEdit();
            return true;
        }

        int limit = PAD + MARKET_W - 10;
        for (int i = 0; i < tabCats.length && tabX[i] + tabW[i] <= limit; i++) {
            if (!in(x, y, tabX[i], TABS_Y, tabW[i], TAB_H)) continue;
            cat = tabCats[i];
            scroll = 0;
            dirty = true;
            return true;
        }

        for (int i = 0; i < HEADS.length; i++) {
            if (!in(x, y, HEAD_L[i], HEAD_Y - 3, HEAD_R[i] - HEAD_L[i], 14)) continue;
            sortDesc = sortKey == i ? !sortDesc : i != 0;
            sortKey = i;
            dirty = true;
            return true;
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (resetArmed) {
            if (key == GLFW.GLFW_KEY_ESCAPE) resetArmed = false;
            return true;
        }
        if (editRuns) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) { commitEdit(); return true; }
            if (key == GLFW.GLFW_KEY_ESCAPE) { stopEdit(); return true; }
            return super.keyPressed(event);
        }
        if (searchBox.isFocused()) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_ESCAPE) {
                searchBox.setFocused(false);
                if (getFocused() == searchBox) setFocused(null);
                return true;
            }
            return super.keyPressed(event);
        }
        if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_ENTER) {
            onClose();
            return true;
        }
        if (key == GLFW.GLFW_KEY_UP   && scroll > 0)         { scroll--; return true; }
        if (key == GLFW.GLFW_KEY_DOWN && scroll < maxScroll) { scroll++; return true; }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (resetArmed) return true;
        if (maxScroll > 0) {
            scroll = Math.max(0, Math.min(maxScroll, scroll - GuiUtil.scrollSteps(sy)));
            return true;
        }
        return super.mouseScrolled(mx, my, sx, sy);
    }

    @Override
    public void onClose() {
        if (editRuns) commitEdit();
        Minecraft.getInstance().setScreen(parent);
    }
}
