package com.system22.gui;

import com.system22.DevMode;
import com.system22.data.DataStore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public class NewSettingsScreen extends Screen {

    // ── Panel geometry ─────────────────────────────────────────────────────
    private static final int W      = 640;
    private static final int TH     = 32;   // title bar
    private static final int TAB_H  = 24;   // tab row (taller to match HTML)
    private static final int BH     = 300;  // body
    private static final int SB_H   = 24;   // status bar
    private static final int H      = TH + TAB_H + BH + SB_H;  // 380

    private static final int TAB_COUNT  = 4;
    private static final String[] TAB_LABELS = { "general", "dungeon", "placeholder", "misc" };

    private static final int ROW_H = 14;
    private static final int SEC_H = 18;
    private static final int SBW   = 180;  // search box width
    private static final int SBH   = 18;   // search box height

    // ── Colors ─────────────────────────────────────────────────────────────
    private static final int C_BG     = 0xFF0D0D0D;
    private static final int C_BORDER = 0xFF1C1C1C;
    private static final int C_VAL_ON  = 0xFFD8D8D8;
    private static final int C_VAL_OFF = 0xFF3A1818;

    // Tab accent colors [general, dungeon, placeholder, misc]
    private static final int[] C_ACCENT = {
        0xFF4AF068, 0xFF8BE9FD, 0xFFFFB86C, 0xFFBD93F9
    };
    // Dim dollar-sign colors per tab
    private static final int[] C_DOLLAR_DIM = {
        0xFF1E3D26, 0xFF1A3040, 0xFF3D2E14, 0xFF2A1F40
    };
    // Depth key colors per tab [tab][d0, d1, d2]
    private static final int[][] C_DEPTH = {
        { 0xFF4AF068, 0xFF8BE9FD, 0xFFFFB86C },  // general
        { 0xFF8BE9FD, 0xFF4AF068, 0xFFFFB86C },  // dungeon
        { 0xFFFFB86C, 0xFF4AF068, 0xFF8BE9FD },  // placeholder
        { 0xFFBD93F9, 0xFF8BE9FD, 0xFF4AF068 }   // misc
    };

    // ── State ──────────────────────────────────────────────────────────────
    private int     activeTab    = 0;
    private int     scrollOffset = 0;
    private boolean positionSet  = false;
    private boolean ampm         = DataStore.settings.timeFormatAmPm;
    private int     timeHitX     = 0;  // left edge of time area, updated each frame
    private int     timeHitX2    = 0;  // right edge of time area, updated each frame

    private List<BodyItem>    cachedItems;
    private int               cachedTotalH;
    private int               cacheTab     = -1;
    private String            cacheSearch;
    private EditBox           searchBox;

    private int px, py, bodyY, statusY, sbX, sbY;

    @SuppressWarnings("unchecked")
    private List<Section>[] tabSections;

    public NewSettingsScreen() {
        super(Component.literal("system22"));
    }

    // ── Init ───────────────────────────────────────────────────────────────

    @Override
    protected void init() {
        super.init();
        activeTab = 0;
        if (!positionSet) {
            positionSet  = true;
            px           = (width  - W) / 2;
            py           = (height - H) / 2;
            scrollOffset = 0;
        }
        recalcPositions();
        invalidateCache();

        searchBox = new EditBox(font, sbX + 14, sbY + (SBH - 8) / 2, SBW - 17, 8, Component.empty());
        searchBox.setHint(Component.literal("search settings..."));
        searchBox.setBordered(false);
        searchBox.setMaxLength(64);
        searchBox.setResponder(s -> { scrollOffset = 0; invalidateCache(); });
        addWidget(searchBox);

        buildTabs();
    }

    private void recalcPositions() {
        bodyY   = py + TH + TAB_H;
        statusY = bodyY + BH;
        int hudBtnW = 68;
        sbX = px + W - hudBtnW - 10 - SBW - 4;
        sbY = py + (TH - SBH) / 2;
        if (searchBox != null) {
            searchBox.setX(sbX + 14);
            searchBox.setY(sbY + (SBH - 8) / 2);
        }
    }

    @SuppressWarnings("unchecked")
    private void buildTabs() {
        tabSections = new List[TAB_COUNT];

        // ── General ──────────────────────────────────────────────────────────
        tabSections[0] = List.of(
            new Section("composter", List.of(
                te("Composter Tracker",
                    () -> DataStore.settings.composterTracker, v -> DataStore.settings.composterTracker = v)
            )),
            new Section("clock", List.of(
                te("Clock Display",
                    () -> DataStore.settings.clockDisplay, v -> DataStore.settings.clockDisplay = v)
            )),
            new Section("placeholder", List.of(
                te("Placeholder", () -> DataStore.settings.ph_gen_b1, v -> DataStore.settings.ph_gen_b1 = v),
                te("Placeholder", () -> DataStore.settings.ph_gen_b2, v -> DataStore.settings.ph_gen_b2 = v),
                te("Placeholder", () -> DataStore.settings.ph_gen_b3, v -> DataStore.settings.ph_gen_b3 = v)
            ))
        );

        // ── Dungeon ───────────────────────────────────────────────────────────
        tabSections[1] = List.of(
            new Section("puzzle overlay", List.of(
                te("Puzzle Overlay",
                    () -> DataStore.settings.puzzleOverlay, v -> DataStore.settings.puzzleOverlay = v),
                te("Show Puzzles After Dungeon Starts",
                    () -> DataStore.settings.puzzleOverlayAfterMort, v -> DataStore.settings.puzzleOverlayAfterMort = v,
                    null, 1)
            )),
            new Section("splits", List.of(
                te("Estimated Run Time",
                    () -> DataStore.settings.dungeonSplits, v -> DataStore.settings.dungeonSplits = v)
            )),
            new Section("terminal tracker", List.of(
                te("Terminal Tracker",
                    () -> DataStore.settings.terminalTracker, v -> DataStore.settings.terminalTracker = v)
            )),
            new Section("simon says", List.of(
                te("SS Progress Display",
                    () -> DataStore.settings.simonSaysProgress, v -> DataStore.settings.simonSaysProgress = v),
                te("SS Chat Announce",
                    () -> DataStore.settings.simonSaysChatAnnounce, v -> DataStore.settings.simonSaysChatAnnounce = v),
                te("1/5 Message",
                    () -> DataStore.settings.simon1Enabled, v -> DataStore.settings.simon1Enabled = v,
                    () -> DataStore.settings.simonSaysChatAnnounce, 1),
                te("2/5 Message",
                    () -> DataStore.settings.simon2Enabled, v -> DataStore.settings.simon2Enabled = v,
                    () -> DataStore.settings.simonSaysChatAnnounce, 1),
                te("3/5 Message",
                    () -> DataStore.settings.simon3Enabled, v -> DataStore.settings.simon3Enabled = v,
                    () -> DataStore.settings.simonSaysChatAnnounce, 1),
                te("4/5 Message",
                    () -> DataStore.settings.simon4Enabled, v -> DataStore.settings.simon4Enabled = v,
                    () -> DataStore.settings.simonSaysChatAnnounce, 1),
                te("5/5 Message",
                    () -> DataStore.settings.simon5Enabled, v -> DataStore.settings.simon5Enabled = v,
                    () -> DataStore.settings.simonSaysChatAnnounce, 1),
                te("Break Message",
                    () -> DataStore.settings.simonBreakEnabled, v -> DataStore.settings.simonBreakEnabled = v,
                    () -> DataStore.settings.simonSaysChatAnnounce, 1)
            )),
            new Section("terminal splits", List.of(
                te("Terminal Splits",
                    () -> DataStore.settings.terminalSplits, v -> DataStore.settings.terminalSplits = v),
                te("Mode — Entire Boss",
                    () -> DataStore.settings.terminalSplitsMode == 0,
                    v -> { if (v) DataStore.settings.terminalSplitsMode = 0; },
                    () -> DataStore.settings.terminalSplits, 1),
                te("Mode — Terminals Only",
                    () -> DataStore.settings.terminalSplitsMode == 1,
                    v -> { if (v) DataStore.settings.terminalSplitsMode = 1; },
                    () -> DataStore.settings.terminalSplits, 1),
                te("Mode — Terminals to End",
                    () -> DataStore.settings.terminalSplitsMode == 2,
                    v -> { if (v) DataStore.settings.terminalSplitsMode = 2; },
                    () -> DataStore.settings.terminalSplits, 1)
            )),
            new Section("explosive shot", List.of(
                te("Explosive Shot Per Enemy",
                    () -> DataStore.settings.explosiveShot, v -> DataStore.settings.explosiveShot = v),
                te("Shows All Enemies",
                    () -> DataStore.settings.explosiveShotShowTotal, v -> DataStore.settings.explosiveShotShowTotal = v,
                    () -> DataStore.settings.explosiveShot, 1)
            )),
            new Section("auto kick", List.of(
                te("Auto Kick",
                    () -> DataStore.settings.autoKick, v -> DataStore.settings.autoKick = v)
            )),
            new Section("placeholder", List.of(
                te("Placeholder", () -> DataStore.settings.ph_dng_b1, v -> DataStore.settings.ph_dng_b1 = v),
                te("Placeholder", () -> DataStore.settings.ph_dng_b2, v -> DataStore.settings.ph_dng_b2 = v),
                te("Placeholder", () -> DataStore.settings.ph_dng_b3, v -> DataStore.settings.ph_dng_b3 = v)
            )),
            new Section("dungeon breaker", List.of(
                te("0 Ping Breaker",
                    () -> DataStore.settings.dungeonBreaker, v -> DataStore.settings.dungeonBreaker = v,
                    DevMode::isActive, 0),
                te("Prevent Mining Secrets",
                    () -> DataStore.settings.dungeonBreakerBlacklist, v -> DataStore.settings.dungeonBreakerBlacklist = v,
                    DevMode::isActive, 0)
            ))
        );

        // ── Placeholder ───────────────────────────────────────────────────────
        tabSections[2] = List.of(
            new Section("section a", List.of(
                te("Placeholder", () -> DataStore.settings.ph_plc_a1, v -> DataStore.settings.ph_plc_a1 = v),
                te("Placeholder", () -> DataStore.settings.ph_plc_a2, v -> DataStore.settings.ph_plc_a2 = v),
                te("Placeholder", () -> DataStore.settings.ph_plc_a3, v -> DataStore.settings.ph_plc_a3 = v)
            )),
            new Section("section b", List.of(
                te("Placeholder", () -> DataStore.settings.ph_plc_b1, v -> DataStore.settings.ph_plc_b1 = v),
                te("Placeholder", () -> DataStore.settings.ph_plc_b2, v -> DataStore.settings.ph_plc_b2 = v),
                te("Placeholder", () -> DataStore.settings.ph_plc_b3, v -> DataStore.settings.ph_plc_b3 = v)
            )),
            new Section("section c", List.of(
                te("Placeholder", () -> DataStore.settings.ph_plc_c1, v -> DataStore.settings.ph_plc_c1 = v),
                te("Placeholder", () -> DataStore.settings.ph_plc_c2, v -> DataStore.settings.ph_plc_c2 = v),
                te("Placeholder", () -> DataStore.settings.ph_plc_c3, v -> DataStore.settings.ph_plc_c3 = v)
            ))
        );

        // ── Misc ──────────────────────────────────────────────────────────────
        tabSections[3] = List.of(
            new Section("chat commands", List.of(
                te("Chat Commands",
                    () -> DataStore.settings.chatCommands, v -> DataStore.settings.chatCommands = v),
                te("Party Commands",
                    () -> DataStore.settings.partyCommands, v -> DataStore.settings.partyCommands = v,
                    () -> DataStore.settings.chatCommands, 1),
                te("Private Commands",
                    () -> DataStore.settings.partyPrivateMessages, v -> DataStore.settings.partyPrivateMessages = v,
                    () -> DataStore.settings.chatCommands, 1),
                te("All Invite",
                    () -> DataStore.settings.partyAllInvite, v -> DataStore.settings.partyAllInvite = v,
                    () -> DataStore.settings.chatCommands && DataStore.settings.partyCommands, 2),
                te("Disband",
                    () -> DataStore.settings.partyDisband, v -> DataStore.settings.partyDisband = v,
                    () -> DataStore.settings.chatCommands && DataStore.settings.partyCommands, 2),
                te("FPS",
                    () -> DataStore.settings.partyFps, v -> DataStore.settings.partyFps = v,
                    () -> DataStore.settings.chatCommands && DataStore.settings.partyCommands, 2),
                te("TPS",
                    () -> DataStore.settings.partyTps, v -> DataStore.settings.partyTps = v,
                    () -> DataStore.settings.chatCommands && DataStore.settings.partyCommands, 2),
                te("Ping",
                    () -> DataStore.settings.partyPing, v -> DataStore.settings.partyPing = v,
                    () -> DataStore.settings.chatCommands && DataStore.settings.partyCommands, 2),
                te("Instance Commands",
                    () -> DataStore.settings.partyInstance, v -> DataStore.settings.partyInstance = v,
                    () -> DataStore.settings.chatCommands && DataStore.settings.partyCommands, 2),
                te("Invite",
                    () -> DataStore.settings.partyInvite, v -> DataStore.settings.partyInvite = v,
                    () -> DataStore.settings.chatCommands && DataStore.settings.partyCommands, 2),
                te("Time / Clock",
                    () -> DataStore.settings.partyTime, v -> DataStore.settings.partyTime = v,
                    () -> DataStore.settings.chatCommands && DataStore.settings.partyCommands, 2),
                te("Personal Best",
                    () -> DataStore.settings.partyPb, v -> DataStore.settings.partyPb = v,
                    () -> DataStore.settings.chatCommands && DataStore.settings.partyCommands, 2),
                te("Stats",
                    () -> DataStore.settings.partyStats, v -> DataStore.settings.partyStats = v,
                    () -> DataStore.settings.chatCommands && DataStore.settings.partyCommands, 2),
                te("Runs Til Class Average",
                    () -> DataStore.settings.partyRtca, v -> DataStore.settings.partyRtca = v,
                    () -> DataStore.settings.chatCommands && DataStore.settings.partyCommands, 2),
                te("Cata Level",
                    () -> DataStore.settings.partyCata, v -> DataStore.settings.partyCata = v,
                    () -> DataStore.settings.chatCommands && DataStore.settings.partyCommands, 2),
                te("Runs Til Cata",
                    () -> DataStore.settings.partyRtc, v -> DataStore.settings.partyRtc = v,
                    () -> DataStore.settings.chatCommands && DataStore.settings.partyCommands, 2),
                te("Secrets",
                    () -> DataStore.settings.partySecrets, v -> DataStore.settings.partySecrets = v,
                    () -> DataStore.settings.chatCommands && DataStore.settings.partyCommands, 2),
                te("Magic Power",
                    () -> DataStore.settings.partyMp, v -> DataStore.settings.partyMp = v,
                    () -> DataStore.settings.chatCommands && DataStore.settings.partyCommands, 2),
                te("Runs",
                    () -> DataStore.settings.partyRuns, v -> DataStore.settings.partyRuns = v,
                    () -> DataStore.settings.chatCommands && DataStore.settings.partyCommands, 2)
            )),
            new Section("placeholder", List.of(
                te("Placeholder", () -> DataStore.settings.ph_misc_a1, v -> DataStore.settings.ph_misc_a1 = v),
                te("Placeholder", () -> DataStore.settings.ph_misc_a2, v -> DataStore.settings.ph_misc_a2 = v),
                te("Placeholder", () -> DataStore.settings.ph_misc_a3, v -> DataStore.settings.ph_misc_a3 = v)
            ))
        );
    }

    private static ToggleEntry te(String label, BooleanSupplier get, Consumer<Boolean> set) {
        return new ToggleEntry(label, get, set, null, 0);
    }

    private static ToggleEntry te(String label, BooleanSupplier get, Consumer<Boolean> set,
                                  BooleanSupplier showWhen, int depth) {
        return new ToggleEntry(label, get, set, showWhen, depth);
    }

    // ── Render ─────────────────────────────────────────────────────────────

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        recalcPositions();
        super.render(g, mx, my, delta);

        g.fill(0, 0, width, height, 0xAA000000);
        g.fill(px, py, px + W, py + H, C_BG);

        renderTitleBar(g, mx, my);
        renderTabBar(g, mx, my);
        renderBody(g, mx, my);
        renderScrollbar(g);
        renderStatusBar(g, mx, my);

        // Outer border
        g.fill(px,         py,         px + W,     py + 1,     C_BORDER);
        g.fill(px,         py + H - 1, px + W,     py + H,     C_BORDER);
        g.fill(px,         py,         px + 1,     py + H,     C_BORDER);
        g.fill(px + W - 1, py,         px + W,     py + H,     C_BORDER);
    }

    private void renderTitleBar(GuiGraphics g, int mx, int my) {
        g.fill(px, py, px + W, py + TH, C_BG);
        g.fill(px, py + TH - 1, px + W, py + TH, 0xFF1C1C1C);

        // Traffic light dots
        int dy = py + TH / 2;
        drawCircle(g, px + 12, dy, 0xFFFF5F56);
        drawCircle(g, px + 26, dy, 0xFFFFBD2E);
        drawCircle(g, px + 40, dy, 0xFF27C93F);

        // Title label
        g.drawString(font, "system22", px + 54, py + (TH - 8) / 2, 0xFF666666, false);

        // Search box
        boolean sf  = searchBox != null && searchBox.isFocused();
        int     bdr = sf ? 0xFF2A2A2A : 0xFF1E1E1E;
        g.fill(sbX, sbY, sbX + SBW, sbY + SBH, 0xFF111111);
        g.fill(sbX,           sbY,            sbX + SBW,     sbY + 1,       bdr);
        g.fill(sbX,           sbY + SBH - 1,  sbX + SBW,     sbY + SBH,     bdr);
        g.fill(sbX,           sbY,            sbX + 1,       sbY + SBH,     bdr);
        g.fill(sbX + SBW - 1, sbY,            sbX + SBW,     sbY + SBH,     bdr);
        // Search icon
        int ic = sf ? 0xFF555555 : 0xFF333333;
        int ix = sbX + 4, iy = sbY + (SBH - 6) / 2;
        g.fill(ix+1,iy,   ix+3,iy+1, ic); g.fill(ix+1,iy+3, ix+3,iy+4, ic);
        g.fill(ix,  iy+1, ix+1,iy+3, ic); g.fill(ix+3,iy+1, ix+4,iy+3, ic);
        g.fill(ix+3,iy+3, ix+5,iy+5, ic);
        if (searchBox != null) searchBox.render(g, mx, my, 0);

        // HUD Editor button
        int hudW = 68, hudH = 16;
        int hudX = px + W - hudW - 8, hudY = py + (TH - hudH) / 2;
        boolean hh  = mx >= hudX && mx < hudX + hudW && my >= hudY && my < hudY + hudH;
        int     hbr = hh ? 0xFF333333 : 0xFF1E1E1E;
        g.fill(hudX, hudY, hudX + hudW, hudY + hudH, C_BG);
        g.fill(hudX,            hudY,             hudX + hudW,    hudY + 1,        hbr);
        g.fill(hudX,            hudY + hudH - 1,  hudX + hudW,    hudY + hudH,     hbr);
        g.fill(hudX,            hudY,             hudX + 1,       hudY + hudH,     hbr);
        g.fill(hudX + hudW - 1, hudY,             hudX + hudW,    hudY + hudH,     hbr);
        g.drawString(font, "HUD Editor",
            hudX + (hudW - font.width("HUD Editor")) / 2,
            hudY + (hudH - 8) / 2,
            hh ? 0xFF666666 : 0xFF444444, false);
    }

    private void renderTabBar(GuiGraphics g, int mx, int my) {
        int tabY = py + TH;
        g.fill(px, tabY, px + W, tabY + TAB_H, C_BG);
        g.fill(px, tabY + TAB_H - 1, px + W, tabY + TAB_H, 0xFF161616);

        int tx = px + 14;
        for (int i = 0; i < TAB_COUNT; i++) {
            int    lw = tabWidth(i);
            tabXCache[i] = tx;
            tabWCache[i] = lw;

            String  label  = TAB_LABELS[i];
            int     accent = C_ACCENT[i];
            boolean act    = (i == activeTab);
            int     textY  = tabY + (TAB_H - 8) / 2;
            boolean tHov   = !act && mx >= tx && mx < tx + lw && my >= tabY && my < tabY + TAB_H;

            if (act) {
                // Active tab background — lighter than panel, with side borders
                g.fill(tx, tabY + 2,              tx + lw,     tabY + TAB_H - 2, 0xFF111111);
                g.fill(tx, tabY + 2,              tx + 1,      tabY + TAB_H - 2, 0xFF1E1E1E);
                g.fill(tx + lw - 1, tabY + 2,     tx + lw,     tabY + TAB_H - 2, 0xFF1E1E1E);
                // 2px accent underline
                g.fill(tx, tabY + TAB_H - 2,      tx + lw,     tabY + TAB_H,     accent);
            } else if (tHov) {
                g.fill(tx, tabY + 2, tx + lw, tabY + TAB_H - 2, 0xFF0A0A0A);
            }

            // Dollar sign + label, with internal padding
            int labelX = tx + 12;
            g.drawString(font, "$", labelX, textY, act ? accent : C_DOLLAR_DIM[i], false);
            g.drawString(font, label, labelX + font.width("$ "), textY,
                act ? accent : (tHov ? 0xFF555555 : 0xFF2E2E2E), false);

            if (act) {
                int dotX = labelX + font.width("$ " + label) + 5;
                g.fill(dotX, textY + 2, dotX + 3, textY + 5, accent);
            }

            tx += lw;
        }
    }

    private int tabWidth(int i) {
        int base = font.width("$ " + TAB_LABELS[i]) + 24;  // 12px padding on each side
        if (i == activeTab) base += 8;  // extra space for the active dot
        return base;
    }

    private final int[] tabXCache = new int[TAB_COUNT];
    private final int[] tabWCache = new int[TAB_COUNT];

    private void renderBody(GuiGraphics g, int mx, int my) {
        List<BodyItem> items     = getItems();
        int            maxScroll = Math.max(0, cachedTotalH - BH);
        scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset));

        g.enableScissor(px + 1, bodyY, px + W - 5, statusY);

        int ry = bodyY - scrollOffset + 4;
        for (BodyItem item : items) {
            if (item instanceof SecItem s) {
                if (ry + SEC_H > bodyY && ry < statusY) {
                    int ty     = ry + (SEC_H - 8) / 2;
                    String lbl = "// " + s.name();
                    g.drawString(font, ">",  px + 6,  ty, 0xFF1E1E1E, false);
                    g.drawString(font, lbl,  px + 16, ty, 0xFF2E2E2E, false);
                    int lx = px + 16 + font.width(lbl) + 4;
                    g.fill(lx, ty + 3, px + W - 8, ty + 4, 0xFF141414);
                }
                ry += SEC_H;
            } else if (item instanceof RowItem r) {
                if (ry + ROW_H > bodyY && ry < statusY) {
                    int[]   depths   = C_DEPTH[r.tabIdx()];
                    int     keyColor = depths[Math.min(r.entry().depth(), depths.length - 1)];
                    boolean on       = r.entry().get().getAsBoolean();
                    boolean hov      = mx >= px + 2 && mx < px + W - 6
                                    && my >= Math.max(ry, bodyY)
                                    && my < Math.min(ry + ROW_H, statusY);

                    if (hov) g.fill(px + 2, ry, px + W - 6, ry + ROW_H, 0xFF111111);

                    int indent   = r.entry().depth() * 14;
                    int caretX   = px + 6 + indent;
                    int textY    = ry + (ROW_H - 8) / 2;

                    g.drawString(font, ">", caretX, textY,
                        hov ? C_ACCENT[r.tabIdx()] : 0xFF1E1E1E, false);

                    int keyX = caretX + 10;
                    g.drawString(font, r.entry().label(), keyX, textY, keyColor, false);

                    String valStr = on ? "ON" : "OFF";
                    int    valX   = px + W - 14 - font.width(valStr);
                    int    keyEnd = keyX + font.width(r.entry().label());
                    drawDots(g, keyEnd + 3, valX - 3, textY + 4, 0xFF181818);
                    g.drawString(font, valStr, valX, textY, on ? C_VAL_ON : C_VAL_OFF, false);
                }
                ry += ROW_H;
            }
        }

        g.disableScissor();
    }

    private void renderScrollbar(GuiGraphics g) {
        int maxScroll = Math.max(0, cachedTotalH - BH);
        if (maxScroll <= 0) return;
        int trX  = px + W - 3;
        int trY1 = bodyY + 2, trY2 = statusY - 2;
        int trH  = trY2 - trY1;
        int thH  = Math.max(12, trH * BH / cachedTotalH);
        int thY  = trY1 + (trH - thH) * scrollOffset / maxScroll;
        g.fill(trX, trY1, trX + 2, trY2,       0xFF1A1A1A);
        g.fill(trX, thY,  trX + 2, thY + thH,  0xFF333333);
    }

    private void renderStatusBar(GuiGraphics g, int mx, int my) {
        g.fill(px, statusY, px + W, py + H, C_BG);
        g.fill(px, statusY, px + W, statusY + 1, 0xFF161616);

        int sy = statusY + (SB_H - 8) / 2;
        g.drawString(font, "v0.0.1", px + 10, sy, 0xFF252525, false);

        Minecraft mc = Minecraft.getInstance();

        // Time
        LocalTime now = LocalTime.now();
        String timeStr;
        if (ampm) {
            int h = now.getHour() % 12;
            if (h == 0) h = 12;
            timeStr = h + ":" + String.format("%02d:%02d", now.getMinute(), now.getSecond())
                    + (now.getHour() >= 12 ? " pm" : " am");
        } else {
            timeStr = String.format("%02d:%02d:%02d", now.getHour(), now.getMinute(), now.getSecond());
        }

        int   fps      = mc.getFps();
        int   ping     = getPing();
        float tps      = 20.0f;
        String server  = mc.getCurrentServer() != null ? mc.getCurrentServer().ip
                       : mc.getSingleplayerServer() != null ? "singleplayer"
                       : "—";

        String fpsStr  = String.valueOf(fps);
        String tpsStr  = String.format("%.1f", tps);
        String pingStr = ping + "ms";

        int fpsColor  = fps  >= 90  ? 0xFF4AF068 : fps  >= 60  ? 0xFFFFB86C : 0xFFFF5F56;
        int tpsColor  = tps  >= 19f ? 0xFF4AF068 : tps  >= 16f ? 0xFFFFB86C : 0xFFFF5F56;
        int pingColor = ping <= 60 && ping > 0 ? 0xFF4AF068
                      : ping <= 120 ? 0xFFFFB86C : 0xFFFF5F56;
        int lblColor  = 0xFFD8D8D8;
        int srvColor  = 0xFFD8D8D8;

        // ── Evenly distribute the 5 stat items across the bar ────────────────
        String[] labels    = { "time ",   "tps ",   "fps ",  "ping ",   "server " };
        String[] values    = { timeStr,   tpsStr,   fpsStr,  pingStr,   server   };
        int[]    valColors = { 0xFFD8D8D8, tpsColor, fpsColor, pingColor, srvColor };

        int leftPad  = px + 10 + font.width("v0.0.1") + 16;
        int rightPad = px + W - 10;
        int availW   = rightPad - leftPad;
        int cellW    = availW / labels.length;

        for (int i = 0; i < labels.length; i++) {
            int cellStart = leftPad + i * cellW;
            int itemW     = font.width(labels[i]) + font.width(values[i]);
            int itemX     = cellStart + (cellW - itemW) / 2;

            int valColor = valColors[i];
            if (i == 0) {
                // Time is clickable — track hit area and apply hover color
                timeHitX  = itemX;
                timeHitX2 = itemX + itemW;
                boolean hov = mx >= timeHitX && mx < timeHitX2
                           && my >= statusY && my < statusY + SB_H;
                if (hov) valColor = 0xFFFFFFFF;
            }

            g.drawString(font, labels[i], itemX, sy, lblColor, false);
            g.drawString(font, values[i], itemX + font.width(labels[i]), sy, valColor, false);
        }
    }

    // ── Draw helpers ───────────────────────────────────────────────────────

    private void drawCircle(GuiGraphics g, int cx, int cy, int color) {
        g.fill(cx - 2, cy - 1, cx + 3, cy + 2, color);
        g.fill(cx - 1, cy - 2, cx + 2, cy + 3, color);
    }

    private void drawDots(GuiGraphics g, int x1, int x2, int y, int color) {
        for (int x = x1; x < x2 - 1; x += 4)
            g.fill(x, y, x + 2, y + 1, color);
    }

    private int getPing() {
        int p = com.system22.feature.general.ClientStatsTracker.getCurrentPing();
        return Math.max(0, p);
    }

    // ── Body item cache ────────────────────────────────────────────────────

    private List<BodyItem> getItems() {
        String q = searchBox == null ? "" : searchBox.getValue();
        if (cachedItems == null || activeTab != cacheTab || !q.equals(cacheSearch)) {
            cachedItems  = buildItems(q);
            cachedTotalH = totalH(cachedItems);
            cacheTab     = activeTab;
            cacheSearch  = q;
        }
        return cachedItems;
    }

    private void invalidateCache() { cachedItems = null; }

    private List<BodyItem> buildItems(String rawQ) {
        String         q   = rawQ.toLowerCase().trim();
        List<BodyItem> out = new ArrayList<>();
        if (!q.isEmpty()) {
            // Search across all tabs
            for (int t = 0; t < TAB_COUNT; t++) {
                for (Section sec : tabSections[t]) {
                    List<RowItem> hits = new ArrayList<>();
                    for (ToggleEntry e : sec.entries())
                        if (e.label().toLowerCase().contains(q))
                            hits.add(new RowItem(e, t));
                    if (!hits.isEmpty()) { out.add(new SecItem(sec.name())); out.addAll(hits); }
                }
            }
        } else {
            for (Section sec : tabSections[activeTab]) {
                out.add(new SecItem(sec.name()));
                for (ToggleEntry e : sec.entries()) {
                    if (e.showWhen() != null && !e.showWhen().getAsBoolean()) continue;
                    out.add(new RowItem(e, activeTab));
                }
            }
        }
        return out;
    }

    private int totalH(List<BodyItem> items) {
        int h = 4;
        for (BodyItem b : items) h += (b instanceof SecItem) ? SEC_H : ROW_H;
        return h;
    }

    // ── Input ──────────────────────────────────────────────────────────────

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        if (event.button() != 0) return super.mouseClicked(event, isDoubleClick);
        int mx = (int) event.x(), my = (int) event.y();

        // Tab bar
        int tabBarY = py + TH;
        if (my >= tabBarY && my < tabBarY + TAB_H) {
            for (int i = 0; i < TAB_COUNT; i++) {
                if (mx >= tabXCache[i] && mx < tabXCache[i] + tabWCache[i]) {
                    if (i != activeTab) switchTab(i);
                    return true;
                }
            }
        }

        // HUD Editor button
        int hudW = 68, hudH = 16;
        int hudX = px + W - hudW - 8, hudY = py + (TH - hudH) / 2;
        if (mx >= hudX && mx < hudX + hudW && my >= hudY && my < hudY + hudH) {
            Minecraft.getInstance().setScreen(new HudEditScreen(this));
            return true;
        }

        // Status bar — time click toggles AM/PM (persisted)
        if (my >= statusY && my < statusY + SB_H && mx >= timeHitX && mx < timeHitX2) {
            ampm = !ampm;
            DataStore.settings.timeFormatAmPm = ampm;
            DataStore.saveSettings();
            return true;
        }

        // Search box
        if (mx >= sbX && mx < sbX + SBW && my >= sbY && my < sbY + SBH) {
            if (searchBox != null) { searchBox.setFocused(true); setFocused(searchBox); }
            return true;
        }

        // Body rows
        if (my >= bodyY && my < statusY) {
            List<BodyItem> items = getItems();
            int ry = bodyY - scrollOffset + 4;
            for (BodyItem item : items) {
                if (item instanceof RowItem r) {
                    if (mx >= px + 2 && mx < px + W - 6
                     && my >= Math.max(ry, bodyY) && my < Math.min(ry + ROW_H, statusY)) {
                        r.entry().set().accept(!r.entry().get().getAsBoolean());
                        DataStore.saveSettings();
                        invalidateCache();
                        return true;
                    }
                    ry += ROW_H;
                } else {
                    ry += SEC_H;
                }
            }
        }

        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (searchBox != null && searchBox.isFocused()) {
            if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
                searchBox.setValue(""); searchBox.setFocused(false); invalidateCache(); return true;
            }
            return super.keyPressed(event);
        }
        if (event.key() == GLFW.GLFW_KEY_ESCAPE || event.key() == GLFW.GLFW_KEY_E) {
            onClose(); return true;
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (mx >= px && mx < px + W && my >= bodyY && my < statusY) {
            int maxScroll = Math.max(0, cachedTotalH - BH);
            scrollOffset  = (int) Math.max(0, Math.min(maxScroll, scrollOffset - sy * 16));
            return true;
        }
        return super.mouseScrolled(mx, my, sx, sy);
    }

    private void switchTab(int idx) {
        activeTab = idx; scrollOffset = 0; invalidateCache();
        if (searchBox != null) { searchBox.setValue(""); searchBox.setFocused(false); }
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float delta) {
        g.fill(0, 0, width, height, 0x28000000);
    }

    // ── Inner types ────────────────────────────────────────────────────────

    private interface BodyItem {}
    private record SecItem(String name)                      implements BodyItem {}
    private record RowItem(ToggleEntry entry, int tabIdx)    implements BodyItem {}
    private record ToggleEntry(String label, BooleanSupplier get, Consumer<Boolean> set,
                               BooleanSupplier showWhen, int depth) {}
    private record Section(String name, List<ToggleEntry> entries) {}
}
