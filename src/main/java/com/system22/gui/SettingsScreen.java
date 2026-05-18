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

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public class SettingsScreen extends Screen {

    // ── Panel geometry ─────────────────────────────────────────────────────
    private static final int W         = 530;
    private static final int H         = 330;
    private static final int TH        = 32;  // title bar
    private static final int TAB_H     = 20;  // tab row
    private static final int FH        = 36;  // footer
    private static final int BH        = H - TH - TAB_H - FH; // body = 254
    private static final int TAB_COUNT = 4;
    private static final String[] TAB_LABELS = { "General", "Dungeon", "Placeholder", "Misc" };

    // ── Row heights ────────────────────────────────────────────────────────
    private static final int ROW_H     = 28;
    private static final int LABEL_H   = 22;
    private static final int DIV_H     = 6;

    // ── Search box ─────────────────────────────────────────────────────────
    private static final int SBW = 200;
    private static final int SBH = 20;

    // ── Colors ─────────────────────────────────────────────────────────────
    private static final int C_TITLE  = 0xFF0D0D0D;  // near-black title bar
    private static final int C_BODY   = 0xFF1E1E1E;  // medium dark body (visible contrast)
    private static final int C_BAR    = 0xFF161616;  // tab row / footer (between title+body)
    private static final int C_BORDER = 0xFF2D2D2D;  // subtle border
    private static final int C_GREEN  = 0xFF4CAF50;  // on / accent
    private static final int C_TEXT   = 0xFFE8E8E8;  // primary text
    private static final int C_SUB    = 0xFF888888;  // sublabel / version
    private static final int C_SEC    = 0xFF969696;  // section labels
    private static final int C_HOVER  = 0xFF252525;  // row hover

    // ── Runtime state ──────────────────────────────────────────────────────
    private int     activeTab    = 0;
    private int     scrollOffset = 0;
    private boolean positionSet  = false;

    // ── Body item cache ────────────────────────────────────────────────────
    private List<BodyItem> cachedItems  = null;
    private int            cachedTotalH = 0;
    private int            cacheTab     = -1;
    private String         cacheSearch  = null;
    private EditBox        searchBox;

    // Panel top-left + derived positions
    private int px, py;
    private int bodyY, footerY, sbX, sbY;

    private List<Section>[] tabSections;

    public SettingsScreen() {
        super(Component.literal("System22"));
    }

    // ── Helpers ────────────────────────────────────────────────────────────

    private void updatePositions() {
        bodyY   = py + TH + TAB_H;
        footerY = py + H - FH;
        sbX     = px + W - TH - 6 - SBW; // right-aligned, 6px gap before X button
        sbY     = py + (TH - SBH) / 2;
        if (searchBox != null) {
            searchBox.setX(sbX + 14); // offset past magnifying glass icon
            searchBox.setY(sbY + (SBH - 8) / 2);
        }
    }

    // ── Init ───────────────────────────────────────────────────────────────

    @Override
    protected void init() {
        super.init();
        activeTab = 0; // always open on General tab

        if (!positionSet) {
            positionSet  = true;
            px           = (width  - W) / 2;
            py           = (height - H) / 2;
            scrollOffset = 0;
        }
        invalidateCache();
        updatePositions();

        searchBox = new EditBox(font, sbX + 14, sbY + (SBH - 8) / 2, SBW - 17, 8, Component.empty());
        searchBox.setHint(Component.literal("Search..."));
        searchBox.setBordered(false);
        searchBox.setMaxLength(64);
        searchBox.setResponder(s -> { scrollOffset = 0; invalidateCache(); });
        addWidget(searchBox);

        buildTabs();
    }

    @SuppressWarnings("unchecked")
    private void buildTabs() {
        tabSections = new List[TAB_COUNT];

        // ── General ──────────────────────────────────────────────────────────
        tabSections[0] = List.of(
            new Section("Composter", List.of(
                new ToggleEntry("Composter Tracker", "Tracks Composter and Alerts when it needs to be Refueled",
                    () -> DataStore.settings.composterTracker, v -> DataStore.settings.composterTracker = v)
            )),
            new Section("Clock", List.of(
                new ToggleEntry("Clock Display", "Shows Current Time",
                    () -> DataStore.settings.clockDisplay, v -> DataStore.settings.clockDisplay = v)
            )),
            new Section("Placeholder", List.of(
                new ToggleEntry("Placeholder", "Placeholder", () -> DataStore.settings.ph_gen_b1, v -> DataStore.settings.ph_gen_b1 = v),
                new ToggleEntry("Placeholder", "Placeholder", () -> DataStore.settings.ph_gen_b2, v -> DataStore.settings.ph_gen_b2 = v),
                new ToggleEntry("Placeholder", "Placeholder", () -> DataStore.settings.ph_gen_b3, v -> DataStore.settings.ph_gen_b3 = v)
            ))
        );

        // ── Dungeon ───────────────────────────────────────────────────────────
        tabSections[1] = List.of(
            new Section("Puzzle Overlay", List.of(
                new ToggleEntry("Puzzle Overlay", "Shows Puzzles onscreen as soon as dungeon is detected",
                    () -> DataStore.settings.puzzleOverlay, v -> DataStore.settings.puzzleOverlay = v),
                new ToggleEntry("Show Puzzles After Dungeon Starts", "Only shows puzzles after Mort's opening dialogue",
                    () -> DataStore.settings.puzzleOverlayAfterMort, v -> DataStore.settings.puzzleOverlayAfterMort = v)
            )),
            new Section("Splits", List.of(
                new ToggleEntry("Estimated Run Time", "*Required Blade Splits* Shows Estimated Run Time For Each Floor",
                    () -> DataStore.settings.dungeonSplits, v -> DataStore.settings.dungeonSplits = v)
            )),
            new Section("Terminal Tracker", List.of(
                new ToggleEntry("Terminal Tracker", "Tracks Terminals and Suppresses Hypixels Text During Terminals in F7 and M7",
                    () -> DataStore.settings.terminalTracker, v -> DataStore.settings.terminalTracker = v)
            )),
            new Section("Terminal Splits", List.of(
                new ToggleEntry("Terminal Splits", "Tracks S1-S4 real + tick times and Est Terminal Time in F7/M7",
                    () -> DataStore.settings.terminalSplits, v -> DataStore.settings.terminalSplits = v),
                new ToggleEntry("Entire Boss", "Display from Maxor's first line through world load",
                    () -> DataStore.settings.terminalSplitsMode == 0,
                    v -> { if (v) DataStore.settings.terminalSplitsMode = 0; },
                    () -> DataStore.settings.terminalSplits),
                new ToggleEntry("Terminals Only", "Display only during the terminal phase",
                    () -> DataStore.settings.terminalSplitsMode == 1,
                    v -> { if (v) DataStore.settings.terminalSplitsMode = 1; },
                    () -> DataStore.settings.terminalSplits),
                new ToggleEntry("Terminals to End", "Display from S1 start through world load",
                    () -> DataStore.settings.terminalSplitsMode == 2,
                    v -> { if (v) DataStore.settings.terminalSplitsMode = 2; },
                    () -> DataStore.settings.terminalSplits)
            )),
            new Section("Explosive Shot", List.of(
                new ToggleEntry("Explosive Shot Per Enemy", "Shows Explosive Shots damage per enemy onscreen",
                    () -> DataStore.settings.explosiveShot, v -> DataStore.settings.explosiveShot = v),
                new ToggleEntry("Shows All Enemies",
                    "Replaces damage per enemy with total damage and amount of enemies",
                    "(12,000,000,000 | 5 Enemies)",
                    () -> DataStore.settings.explosiveShotShowTotal, v -> DataStore.settings.explosiveShotShowTotal = v,
                    () -> DataStore.settings.explosiveShot, 1)
            )),
            new Section("Auto Kick", List.of(
                new ToggleEntry("Auto Kick", "Kicks Blacklisted Players when Joining Through Party Finder",
                    () -> DataStore.settings.autoKick, v -> DataStore.settings.autoKick = v)
            )),
            new Section("Placeholder", List.of(
                new ToggleEntry("Placeholder", "Placeholder", () -> DataStore.settings.ph_dng_b1, v -> DataStore.settings.ph_dng_b1 = v),
                new ToggleEntry("Placeholder", "Placeholder", () -> DataStore.settings.ph_dng_b2, v -> DataStore.settings.ph_dng_b2 = v),
                new ToggleEntry("Placeholder", "Placeholder", () -> DataStore.settings.ph_dng_b3, v -> DataStore.settings.ph_dng_b3 = v)
            )),
            new Section("Dungeon Breaker", List.of(
                new ToggleEntry("0 Ping Breaker", "Removes attack miss cooldown for instant re-swing on blocks",
                    () -> DataStore.settings.dungeonBreaker, v -> DataStore.settings.dungeonBreaker = v,
                    DevMode::isActive),
                new ToggleEntry("Prevent Mining Secrets", "Blocks attacks on chests, buttons, trapdoors and other interactables",
                    () -> DataStore.settings.dungeonBreakerBlacklist, v -> DataStore.settings.dungeonBreakerBlacklist = v,
                    DevMode::isActive)
            ))
        );

        // ── Placeholder ───────────────────────────────────────────────────────
        tabSections[2] = List.of(
            new Section("Section A", List.of(
                new ToggleEntry("Placeholder", "Placeholder", () -> DataStore.settings.ph_plc_a1, v -> DataStore.settings.ph_plc_a1 = v),
                new ToggleEntry("Placeholder", "Placeholder", () -> DataStore.settings.ph_plc_a2, v -> DataStore.settings.ph_plc_a2 = v),
                new ToggleEntry("Placeholder", "Placeholder", () -> DataStore.settings.ph_plc_a3, v -> DataStore.settings.ph_plc_a3 = v)
            )),
            new Section("Section B", List.of(
                new ToggleEntry("Placeholder", "Placeholder", () -> DataStore.settings.ph_plc_b1, v -> DataStore.settings.ph_plc_b1 = v),
                new ToggleEntry("Placeholder", "Placeholder", () -> DataStore.settings.ph_plc_b2, v -> DataStore.settings.ph_plc_b2 = v),
                new ToggleEntry("Placeholder", "Placeholder", () -> DataStore.settings.ph_plc_b3, v -> DataStore.settings.ph_plc_b3 = v)
            )),
            new Section("Section C", List.of(
                new ToggleEntry("Placeholder", "Placeholder", () -> DataStore.settings.ph_plc_c1, v -> DataStore.settings.ph_plc_c1 = v),
                new ToggleEntry("Placeholder", "Placeholder", () -> DataStore.settings.ph_plc_c2, v -> DataStore.settings.ph_plc_c2 = v),
                new ToggleEntry("Placeholder", "Placeholder", () -> DataStore.settings.ph_plc_c3, v -> DataStore.settings.ph_plc_c3 = v)
            ))
        );

        // ── Misc ──────────────────────────────────────────────────────────────
        tabSections[3] = List.of(
            new Section("Chat Commands", List.of(
                // Top-level master toggle
                new ToggleEntry("Chat Commands", "Master toggle for all chat-based commands",
                    () -> DataStore.settings.chatCommands, v -> DataStore.settings.chatCommands = v),
                // Party Commands sub-toggle
                new ToggleEntry("Party Commands", "Respond to !commands in party chat",
                    () -> DataStore.settings.partyCommands, v -> DataStore.settings.partyCommands = v,
                    () -> DataStore.settings.chatCommands),
                // Private Commands sub-toggle — depth 1 (same level as Party Commands)
                new ToggleEntry("Private Commands", "Respond to !commands sent via private message",
                    () -> DataStore.settings.partyPrivateMessages, v -> DataStore.settings.partyPrivateMessages = v,
                    () -> DataStore.settings.chatCommands),
                // Individual party commands — depth 2 (under Party Commands)
                new ToggleEntry("All Invite", "!ai / !allinv",
                    () -> DataStore.settings.partyAllInvite, v -> DataStore.settings.partyAllInvite = v,
                    () -> DataStore.settings.chatCommands && DataStore.settings.partyCommands, 2),
                new ToggleEntry("Disband", "!disband / !d / !dis",
                    () -> DataStore.settings.partyDisband, v -> DataStore.settings.partyDisband = v,
                    () -> DataStore.settings.chatCommands && DataStore.settings.partyCommands, 2),
                new ToggleEntry("FPS", "!fps - Current & 5s Average FPS",
                    () -> DataStore.settings.partyFps, v -> DataStore.settings.partyFps = v,
                    () -> DataStore.settings.chatCommands && DataStore.settings.partyCommands, 2),
                new ToggleEntry("TPS", "!tps - Current & 5s Average Server TPS",
                    () -> DataStore.settings.partyTps, v -> DataStore.settings.partyTps = v,
                    () -> DataStore.settings.chatCommands && DataStore.settings.partyCommands, 2),
                new ToggleEntry("Ping", "!ping - Current & 5s Average Ping",
                    () -> DataStore.settings.partyPing, v -> DataStore.settings.partyPing = v,
                    () -> DataStore.settings.chatCommands && DataStore.settings.partyCommands, 2),
                new ToggleEntry("Instance Commands", "!e, !f1-7, !m1-7, !t1-5 - 30s Cooldown",
                    () -> DataStore.settings.partyInstance, v -> DataStore.settings.partyInstance = v,
                    () -> DataStore.settings.chatCommands && DataStore.settings.partyCommands, 2),
                new ToggleEntry("Invite", "!inv <IGN(s)>",
                    () -> DataStore.settings.partyInvite, v -> DataStore.settings.partyInvite = v,
                    () -> DataStore.settings.chatCommands && DataStore.settings.partyCommands, 2),
                new ToggleEntry("Time/Clock", "!time / !clock",
                    () -> DataStore.settings.partyTime, v -> DataStore.settings.partyTime = v,
                    () -> DataStore.settings.chatCommands && DataStore.settings.partyCommands, 2),
                new ToggleEntry("Personal Best", "!pb <ign> <e-m7> - Shows Fastest S+ Time",
                    () -> DataStore.settings.partyPb, v -> DataStore.settings.partyPb = v,
                    () -> DataStore.settings.chatCommands && DataStore.settings.partyCommands, 2),
                new ToggleEntry("Stats", "!stats <ign> - Cata Level, Secrets Per Run, MP, M7 S+ PB",
                    () -> DataStore.settings.partyStats, v -> DataStore.settings.partyStats = v,
                    () -> DataStore.settings.chatCommands && DataStore.settings.partyCommands, 2),
                new ToggleEntry("Runs Til Class Average", "!rtca <ign> <#> / !rtca <#>",
                    () -> DataStore.settings.partyRtca, v -> DataStore.settings.partyRtca = v,
                    () -> DataStore.settings.chatCommands && DataStore.settings.partyCommands, 2),
                new ToggleEntry("Cata", "!cata <ign> - Shows Cata Level",
                    () -> DataStore.settings.partyCata, v -> DataStore.settings.partyCata = v,
                    () -> DataStore.settings.chatCommands && DataStore.settings.partyCommands, 2),
                new ToggleEntry("Runs Til Cata", "!rtc <ign> <#> / !rtc <#>",
                    () -> DataStore.settings.partyRtc, v -> DataStore.settings.partyRtc = v,
                    () -> DataStore.settings.chatCommands && DataStore.settings.partyCommands, 2),
                new ToggleEntry("Secrets", "!s / !s/r, !secrets <ign> - Shows Total Secrets and Secrets Per Run",
                    () -> DataStore.settings.partySecrets, v -> DataStore.settings.partySecrets = v,
                    () -> DataStore.settings.chatCommands && DataStore.settings.partyCommands, 2),
                new ToggleEntry("Magic Power", "!mp <ign> - Shows Current Magic Power",
                    () -> DataStore.settings.partyMp, v -> DataStore.settings.partyMp = v,
                    () -> DataStore.settings.chatCommands && DataStore.settings.partyCommands, 2),
                new ToggleEntry("Class Average", "!class / !ca / !cl <ign> - Shows Individual Class Levels",
                    () -> DataStore.settings.partyClassAverage, v -> DataStore.settings.partyClassAverage = v,
                    () -> DataStore.settings.chatCommands && DataStore.settings.partyCommands, 2),
                new ToggleEntry("Runs", "!runs [floor] [ign] - e.g. !runs m7 22yrs → 22yrs has 100 M7 Runs",
                    () -> DataStore.settings.partyRuns, v -> DataStore.settings.partyRuns = v,
                    () -> DataStore.settings.chatCommands && DataStore.settings.partyCommands, 2)
            )),
            new Section("Placeholder", List.of(
                new ToggleEntry("Placeholder", "Placeholder", () -> DataStore.settings.ph_misc_a1, v -> DataStore.settings.ph_misc_a1 = v),
                new ToggleEntry("Placeholder", "Placeholder", () -> DataStore.settings.ph_misc_a2, v -> DataStore.settings.ph_misc_a2 = v),
                new ToggleEntry("Placeholder", "Placeholder", () -> DataStore.settings.ph_misc_a3, v -> DataStore.settings.ph_misc_a3 = v)
            ))
        );
    }

    // ── Render ─────────────────────────────────────────────────────────────

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        updatePositions();
        super.render(g, mx, my, delta);

        // Dim background
        g.fill(0, 0, width, height, 0xAA000000);

        // ── Panel background ──────────────────────────────────────────────
        g.fill(px, py, px + W, py + H, C_BODY);

        // ── Title bar ─────────────────────────────────────────────────────
        g.fill(px, py, px + W, py + TH, C_TITLE); // full-width, uniform color
        g.fill(px, py + TH - 1, px + W, py + TH, C_BORDER);

        // Diamond + "System22" — scaled 1.4×, centered in left portion (px → sbX)
        float  titleScale = 2.0f;
        String diamond    = "◆";
        String titleStr   = "System22";
        int    groupW     = (int)((font.width(diamond) + 4 + font.width(titleStr)) * titleScale);
        int    groupX     = px + (sbX - px - groupW) / 2;
        int    groupY     = py + (int)((TH - 8 * titleScale) / 2);
        var    tp         = g.pose();
        tp.pushMatrix();
        tp.translate(groupX, groupY);
        tp.scale(titleScale, titleScale);
        g.drawString(font, diamond,   0,                          0, C_GREEN, false);
        g.drawString(font, titleStr,  font.width(diamond) + 4,   0, C_TEXT,  true);
        tp.popMatrix();

        // Search box (right-aligned in title bar, gap before X button)
        boolean sf       = searchBox != null && searchBox.isFocused();
        int     sbBorder = sf ? 0xFFAAAAAA : 0xFF383838;  // grey focus, not green
        int     sbBg     = sf ? 0xFF252525 : 0xFF111111;
        g.fill(sbX, sbY, sbX + SBW, sbY + SBH, sbBg);
        g.fill(sbX,           sbY,           sbX + SBW,     sbY + 1,        sbBorder);
        g.fill(sbX,           sbY + SBH - 1, sbX + SBW,     sbY + SBH,      sbBorder);
        g.fill(sbX,           sbY,           sbX + 1,       sbY + SBH,      sbBorder);
        g.fill(sbX + SBW - 1, sbY,           sbX + SBW,     sbY + SBH,      sbBorder);

        // Magnifying glass icon — circle outline + handle
        int iconColor = sf ? 0xFFAAAAAA : 0xFF666666;
        int ix = sbX + 4;
        int iy = sbY + (SBH - 8) / 2;
        g.fill(ix + 1, iy,     ix + 4, iy + 1, iconColor); // circle top
        g.fill(ix + 1, iy + 4, ix + 4, iy + 5, iconColor); // circle bottom
        g.fill(ix,     iy + 1, ix + 1, iy + 4, iconColor); // circle left
        g.fill(ix + 4, iy + 1, ix + 5, iy + 4, iconColor); // circle right
        g.fill(ix + 4, iy + 4, ix + 6, iy + 6, iconColor); // handle upper
        g.fill(ix + 5, iy + 5, ix + 7, iy + 7, iconColor); // handle lower

        if (searchBox != null) searchBox.render(g, mx, my, delta);

        // X close button — same header color, subtle hover, red text
        int     cBtnX = px + W - TH;
        boolean cHov  = mx >= cBtnX && mx < px + W && my >= py && my < py + TH;
        if (cHov) g.fill(cBtnX, py, px + W, py + TH, 0x22FFFFFF); // subtle highlight on hover
        g.fill(cBtnX - 1, py + 4, cBtnX, py + TH - 4, C_BORDER); // separator line
        String xLabel = "X";
        g.drawString(font, xLabel, cBtnX + (TH - font.width(xLabel)) / 2, py + (TH - 8) / 2,
                0xFFFF5555);

        // ── Tab row ────────────────────────────────────────────────────────
        int tabY = py + TH;
        int tabW = W / TAB_COUNT;
        g.fill(px, tabY, px + W, tabY + TAB_H, C_BAR);
        g.fill(px, tabY + TAB_H - 1, px + W, tabY + TAB_H, C_BORDER);
        for (int i = 0; i < TAB_COUNT; i++) {
            int     tx     = px + i * tabW;
            boolean active = (i == activeTab);
            boolean tHov   = mx >= tx && mx < tx + tabW && my >= tabY && my < tabY + TAB_H;
            if (active) {
                g.fill(tx, tabY, tx + tabW, tabY + TAB_H - 1, C_BODY);
                g.fill(tx, tabY + TAB_H - 2, tx + tabW, tabY + TAB_H, C_GREEN);
            }
            int lx = tx + (tabW - font.width(TAB_LABELS[i])) / 2;
            g.drawString(font, TAB_LABELS[i], lx, tabY + (TAB_H - 8) / 2,
                    active ? C_GREEN : (tHov ? C_TEXT : C_SUB));
        }

        // ── Scrollable body ────────────────────────────────────────────────
        List<BodyItem> items     = getItems();
        int            totalH    = cachedTotalH;
        int            maxScroll = Math.max(0, totalH - BH);
        scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset));

        g.enableScissor(px + 1, bodyY, px + W - 8, footerY);
        drawBodyItems(g, items, mx, my, delta);
        g.disableScissor();

        // ── Scrollbar (right side) ─────────────────────────────────────────
        if (maxScroll > 0) {
            int sbTrackX  = px + W - 6;
            int sbTrackY1 = bodyY + 3;
            int sbTrackY2 = footerY - 3;
            int trackH    = sbTrackY2 - sbTrackY1;
            int thumbH    = Math.max(18, trackH * BH / totalH);
            int thumbY    = sbTrackY1 + (trackH - thumbH) * scrollOffset / maxScroll;
            g.fill(sbTrackX, sbTrackY1, sbTrackX + 3, sbTrackY2,        0xFF1A1A1A);
            g.fill(sbTrackX, thumbY,    sbTrackX + 3, thumbY + thumbH,  0xFF555555);
        }

        // ── Footer ────────────────────────────────────────────────────────
        g.fill(px, footerY, px + W, py + H, C_BAR);
        g.fill(px, footerY, px + W, footerY + 1, C_BORDER);

        // Modify HUD button
        int     modBtnW = 110, modBtnH = 22;
        int     modBtnX = px + 12;
        int     modBtnY = footerY + (FH - modBtnH) / 2;
        boolean modHov  = mx >= modBtnX && mx < modBtnX + modBtnW
                       && my >= modBtnY && my < modBtnY + modBtnH;
        int     modBg   = modHov ? 0xFF2A3A2A : 0xFF1F2B1F;
        int     modBdr  = modHov ? 0xFF5DBF61 : 0xFF3A7A3D;
        g.fill(modBtnX, modBtnY, modBtnX + modBtnW, modBtnY + modBtnH, modBg);
        g.fill(modBtnX,               modBtnY,               modBtnX + modBtnW,    modBtnY + 1,         modBdr);
        g.fill(modBtnX,               modBtnY,               modBtnX + 1,          modBtnY + modBtnH,   modBdr);
        g.fill(modBtnX + modBtnW - 1, modBtnY,               modBtnX + modBtnW,    modBtnY + modBtnH,   modBdr);
        g.fill(modBtnX,               modBtnY + modBtnH - 1, modBtnX + modBtnW,    modBtnY + modBtnH,   modBdr);
        String modLabel = "Modify HUD";
        g.drawString(font, modLabel,
                modBtnX + (modBtnW - font.width(modLabel)) / 2,
                modBtnY + (modBtnH - 8) / 2,
                modHov ? C_TEXT : C_GREEN);

        // Version — right-aligned, vertically centered
        String verStr = "v0.0.1";
        g.drawString(font, verStr, px + W - font.width(verStr) - 12, footerY + (FH - 8) / 2, C_SUB);

        // ── White border — drawn last so nothing paints over it ───────────
        g.fill(px,         py,         px + W,     py + 1,     0xFFFFFFFF);
        g.fill(px,         py + H - 1, px + W,     py + H,     0xFFFFFFFF);
        g.fill(px,         py,         px + 1,     py + H,     0xFFFFFFFF);
        g.fill(px + W - 1, py,         px + W,     py + H,     0xFFFFFFFF);
    }

    private void drawBodyItems(GuiGraphics g, List<BodyItem> items, int mx, int my, float ignored) {
        int ry = bodyY - scrollOffset + 2;
        // collect entry indices so we can skip drawing separator after last entry in a group
        for (int idx = 0; idx < items.size(); idx++) {
            BodyItem item = items.get(idx);
            if (item instanceof TabHeaderItem(var tabName)) {
                if (ry + LABEL_H > bodyY && ry < footerY) {
                    // full-width dark band — clearly signals "this is a tab group"
                    g.fill(px + 1, ry, px + W - 8, ry + LABEL_H, 0xFF0D0D0D);
                    g.fill(px + 1, ry + LABEL_H - 1, px + W - 8, ry + LABEL_H, C_BORDER);
                    g.drawString(font, tabName, px + 8, ry + 7, C_TEXT);
                }
                ry += LABEL_H;
            } else if (item instanceof LabelItem(var name)) {
                if (ry + LABEL_H > bodyY && ry < footerY) {
                    // subtle bg for the section label row
                    g.fill(px + 1, ry, px + W - 8, ry + LABEL_H, 0xFF111111);
                    // 2px green accent bar
                    g.fill(px + 6, ry + 5, px + 9, ry + LABEL_H - 5, C_GREEN);
                    g.drawString(font, name, px + 14, ry + 7, C_SEC);
                }
                ry += LABEL_H;
            } else if (item instanceof DividerItem) {
                if (ry + DIV_H > bodyY && ry < footerY)
                    g.fill(px + 6, ry + 2, px + W - 6, ry + 3, C_BORDER);
                ry += DIV_H;
            } else if (item instanceof EntryItem(var e)) {
                int rh = e.rowH();
                if (ry + rh > bodyY && ry < footerY) {
                    boolean on  = e.get().getAsBoolean();
                    boolean hov = mx >= px + 4 && mx < px + W - 4
                               && my >= Math.max(ry, bodyY)
                               && my < Math.min(ry + rh - 2, footerY);
                    if (hov) g.fill(px + 4, ry, px + W - 4, ry + rh - 2, C_HOVER);
                    int indent = e.depth() * 12;
                    if (e.depth() > 0)
                        g.fill(px + 10 + (e.depth() - 1) * 12, ry + 4, px + 11 + (e.depth() - 1) * 12, ry + rh - 6, C_BORDER);
                    g.drawString(font, on ? "◆" : "◇", px + 7 + indent, ry + (rh - 8) / 2, on ? C_GREEN : 0xFF555555, false);
                    g.drawString(font, e.label(), px + 22 + indent, ry + 5, C_TEXT);
                    if (e.hasTwoLines()) {
                        g.drawString(font, e.sublabel(),  px + 22 + indent, ry + 14, C_SUB);
                        g.drawString(font, e.sublabel2(), px + 22 + indent, ry + 23, C_SUB);
                    } else {
                        g.drawString(font, e.sublabel(), px + 22 + indent, ry + 15, C_SUB);
                    }
                    drawTogglePill(g, px + W - 62, ry + rh / 2 - 9, on);
                    boolean nextIsEntry = (idx + 1 < items.size()) && (items.get(idx + 1) instanceof EntryItem);
                    if (nextIsEntry)
                        g.fill(px + 22, ry + rh - 2, px + W - 14, ry + rh - 1, 0xFF1E1E1E);
                }
                ry += rh;
            }
        }
    }

    private void drawTogglePill(GuiGraphics g, int x, int y, boolean on) {
        // Rectangular track (44×18)
        int c      = on ? C_GREEN : 0xFF484848;
        int border = on ? 0xFF358038 : 0xFF333333;
        g.fill(x, y, x + 44, y + 18, c);
        // 1px border
        g.fill(x,      y,      x + 44, y + 1,  border);
        g.fill(x,      y + 17, x + 44, y + 18, border);
        g.fill(x,      y,      x + 1,  y + 18, border);
        g.fill(x + 43, y,      x + 44, y + 18, border);
        // Square knob (14×14, 2px inset all sides)
        int kx = on ? x + 28 : x + 2;
        g.fill(kx, y + 2, kx + 14, y + 16, 0xFFFFFFFF);
    }

    // ── Body item helpers ──────────────────────────────────────────────────

    private List<BodyItem> getItems() {
        String q = searchBox == null ? "" : searchBox.getValue();
        if (cachedItems == null || activeTab != cacheTab || !q.equals(cacheSearch)) {
            cachedItems  = buildBodyItems(q);
            cachedTotalH = totalHeight(cachedItems);
            cacheTab     = activeTab;
            cacheSearch  = q;
        }
        return cachedItems;
    }

    private void invalidateCache() { cachedItems = null; }

    private List<BodyItem> buildBodyItems(String rawQuery) {
        if (searchBox == null) return List.of();
        String q = rawQuery.toLowerCase().trim();
        if (!q.isEmpty()) {
            List<BodyItem> results = new ArrayList<>();
            for (List<Section> secs : tabSections) {
                for (Section sec : secs) {
                    List<EntryItem> secMatches = new ArrayList<>();
                    for (ToggleEntry e : sec.entries())
                        if (e.label().toLowerCase().contains(q)
                         || e.sublabel().toLowerCase().contains(q))
                            secMatches.add(new EntryItem(e));
                    if (!secMatches.isEmpty()) {
                        if (!results.isEmpty()) results.add(new DividerItem());
                        results.add(new LabelItem(sec.name()));
                        results.addAll(secMatches);
                    }
                }
            }
            return results;
        }
        List<BodyItem> items = new ArrayList<>();
        List<Section>  secs  = tabSections[activeTab];
        boolean firstSection = true;
        for (Section sec : secs) {
            // Count entries that will actually be visible
            long visible = sec.entries().stream()
                .filter(e -> e.showWhen() == null || e.showWhen().getAsBoolean())
                .count();
            if (visible == 0) continue; // hide the entire section (header + entries)
            if (!firstSection) items.add(new DividerItem());
            firstSection = false;
            items.add(new LabelItem(sec.name()));
            for (ToggleEntry e : sec.entries()) {
                if (e.showWhen() != null && !e.showWhen().getAsBoolean()) continue;
                items.add(new EntryItem(e));
            }
        }
        return items;
    }

    private int totalHeight(List<BodyItem> items) {
        int h = 4;
        for (BodyItem item : items) {
            if      (item instanceof LabelItem)     h += LABEL_H;
            else if (item instanceof TabHeaderItem) h += LABEL_H;
            else if (item instanceof DividerItem)   h += DIV_H;
            else if (item instanceof EntryItem(var e)) h += e.rowH();
        }
        return h;
    }

    // ── Input ──────────────────────────────────────────────────────────────

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        if (event.button() != 0) return super.mouseClicked(event, isDoubleClick);
        double mx = event.x(), my = event.y();

        // Red X close button
        int cBtnX = px + W - TH;
        if (mx >= cBtnX && mx < px + W && my >= py && my < py + TH) { onClose(); return true; }

        // Modify HUD button
        int modBtnW = 110, modBtnH = 22;
        int modBtnX = px + 12;
        int modBtnY = footerY + (FH - modBtnH) / 2;
        if (mx >= modBtnX && mx < modBtnX + modBtnW && my >= modBtnY && my < modBtnY + modBtnH) {
            Minecraft.getInstance().setScreen(new HudEditScreen(this));
            return true;
        }

        // Tab row
        int tabY = py + TH;
        if (my >= tabY && my < tabY + TAB_H) {
            int tabW = W / TAB_COUNT;
            for (int i = 0; i < TAB_COUNT; i++) {
                int tx = px + i * tabW;
                if (mx >= tx && mx < tx + tabW) {
                    if (searchBox != null) { searchBox.setFocused(false); setFocused(null); }
                    switchTab(i);
                    return true;
                }
            }
        }

        // Body rows
        if (my >= bodyY && my < footerY) {
            List<BodyItem> items = getItems();
            int ry = bodyY - scrollOffset + 2;
            for (BodyItem item : items) {
                if (item instanceof EntryItem(var e)) {
                    int rh = e.rowH();
                    if (mx >= px + 4 && mx < px + W - 4
                     && my >= Math.max(ry, (double) bodyY)
                     && my < Math.min(ry + rh - 2, (double) footerY)) {
                        e.set().accept(!e.get().getAsBoolean());
                        DataStore.saveSettings();
                        invalidateCache();
                        return true;
                    }
                    ry += rh;
                } else if (item instanceof LabelItem)     ry += LABEL_H;
                  else if (item instanceof TabHeaderItem) ry += LABEL_H;
                  else if (item instanceof DividerItem)   ry += DIV_H;
            }
        }

        // Search box — set focus at both widget AND screen level.
        // Screen-level setFocused() is required so charTyped events reach the EditBox.
        // We bypass super.mouseClicked() because the EditBox's own bounds check would
        // call setFocused(false) if clicking anywhere outside the text widget (e.g. icon area).
        if (mx >= sbX && mx < sbX + SBW && my >= sbY && my < sbY + SBH) {
            if (searchBox != null) {
                searchBox.setFocused(true);
                setFocused(searchBox);
            }
            return true;
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (searchBox != null && searchBox.isFocused()) {
            if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
                searchBox.setValue(""); searchBox.setFocused(false); invalidateCache(); return true;
            }
            return super.keyPressed(event); // let search box handle typing/backspace
        }
        // ESC or E (inventory key) → close
        if (event.key() == GLFW.GLFW_KEY_ESCAPE || event.key() == GLFW.GLFW_KEY_E) {
            onClose(); return true;
        }
        return true; // swallow all other keys (prevent T/chat etc.)
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (mx >= px && mx < px + W && my >= bodyY && my < footerY) {
            int maxScroll = Math.max(0, cachedTotalH - BH);
            scrollOffset  = (int) Math.max(0, Math.min(maxScroll, scrollOffset - sy * 20));
            return true;
        }
        return super.mouseScrolled(mx, my, sx, sy);
    }

    private void switchTab(int idx) {
        activeTab = idx;
        DataStore.settings.activeTab = idx;
        DataStore.saveSettings();
        scrollOffset = 0;
        invalidateCache();
        if (searchBox != null) { searchBox.setValue(""); searchBox.setFocused(false); }
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float delta) {
        // Replace Minecraft's default ~50% black overlay with a very light dim
        // Blur shader runs separately; this just controls the dark fill behind the panel
        g.fill(0, 0, width, height, 0x28000000); // ~16% black — world stays clearly visible
    }

    // ── Inner types ────────────────────────────────────────────────────────

    private interface BodyItem { }
    private record LabelItem(String name)        implements BodyItem { }
    private record DividerItem()                 implements BodyItem { }
    private record EntryItem(ToggleEntry entry)  implements BodyItem { }
    private record TabHeaderItem(String tabName) implements BodyItem { }

    private record ToggleEntry(
            String label, String sublabel, String sublabel2,
            BooleanSupplier get, Consumer<Boolean> set,
            BooleanSupplier showWhen, int depth) {
        /** Normal entry — always visible, no second line. */
        ToggleEntry(String label, String sublabel, BooleanSupplier get, Consumer<Boolean> set) {
            this(label, sublabel, null, get, set, null, 0);
        }
        /** Child entry (depth 1) — shown when showWhen returns true, no second line. */
        ToggleEntry(String label, String sublabel, BooleanSupplier get, Consumer<Boolean> set, BooleanSupplier showWhen) {
            this(label, sublabel, null, get, set, showWhen, 1);
        }
        /** Explicit-depth entry — shown when showWhen returns true, no second line. */
        ToggleEntry(String label, String sublabel, BooleanSupplier get, Consumer<Boolean> set, BooleanSupplier showWhen, int depth) {
            this(label, sublabel, null, get, set, showWhen, depth);
        }
        boolean isChild()    { return depth > 0; }
        boolean hasTwoLines(){ return sublabel2 != null; }
        int rowH()           { return hasTwoLines() ? ROW_H + 10 : ROW_H; }
    }

    private record Section(String name, List<ToggleEntry> entries) { }
}
