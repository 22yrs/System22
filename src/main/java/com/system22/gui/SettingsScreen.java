package com.system22.gui;

import com.system22.util.DevMode;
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
import java.util.function.IntSupplier;

public class SettingsScreen extends Screen {

    // ── Panel geometry ─────────────────────────────────────────────────────
    private static final int DEFAULT_W = 640;
    private static final int TH     = 32;   // title bar
    private static final int TAB_H  = 24;   // tab row (taller to match HTML)
    private static final int DEFAULT_BH = 300;  // body
    private static final int SB_H   = 24;   // status bar
    private static final int DEFAULT_H = TH + TAB_H + DEFAULT_BH + SB_H;  // 380

    private int W  = DEFAULT_W;
    private int H  = DEFAULT_H;
    private int BH = DEFAULT_BH;
    private boolean fullscreen = DataStore.settings.guiFullscreen;

    private static final int MIN_W = 420;
    private static final int MIN_H = 240;
    private static final int EDGE = 4;   // edge resize thickness
    private static final int CORNER = 8; // corner resize size

    private static final int DRAG_NONE  = 0;
    private static final int DRAG_MOVE  = 1;
    private static final int DRAG_RESIZE = 2;
    // resize edge bitmask
    private static final int E_L = 1, E_R = 2, E_T = 4, E_B = 8;

    private int dragMode = DRAG_NONE;
    private int resizeEdges = 0;
    private int dragOffX, dragOffY;
    // anchors for resizing
    private int anchorPx, anchorPy, anchorW, anchorH, anchorMx, anchorMy;

    // Animation state
    private static final long ANIM_MS = 80;
    private boolean animating = false;
    private long    animStart = 0L;
    private int     animFromW, animFromH, animFromPx, animFromPy;
    private int     animToW,   animToH,   animToPx,   animToPy;

    // Open animation (scale-in from center, exp smoothed)
    private float openAnim   = 0.85f;
    private long  openLastNs = 0L;

    // Tab definitions are built dynamically per render — Dev tab appears
    // only when DevMode.isActive(). All per-tab visuals are looked up by
    // index against the active TabDef list, so adding/removing the Dev tab
    // does not require renumbering anything.
    private record TabDef(String label, int accent, int dollarDim, int[] depth, List<Section> sections) {}

    private static final int ROW_H = 14;
    private static final int SEC_H = 18;
    private static final int SBW   = 180;  // search box width
    private static final int SBH   = 18;   // search box height

    // ── Colors ─────────────────────────────────────────────────────────────
    private static final int C_BG     = 0xFF0D0D0D;
    private static final int C_BORDER = 0xFF1C1C1C;
    private static final int C_VAL_ON  = 0xFFD8D8D8;
    private static final int C_VAL_OFF = 0xFF3A1818;

    // Accent palette — picked by tab key
    private static final int ACC_GREEN  = 0xFF4AF068;
    private static final int ACC_CYAN   = 0xFF8BE9FD;
    private static final int ACC_ORANGE = 0xFFFFB86C;
    private static final int ACC_PURPLE = 0xFFBD93F9;
    private static final int ACC_PINK   = 0xFFFF79C6;

    private static final int DIM_GREEN  = 0xFF1E3D26;
    private static final int DIM_CYAN   = 0xFF1A3040;
    private static final int DIM_ORANGE = 0xFF3D2E14;
    private static final int DIM_PURPLE = 0xFF2A1F40;
    private static final int DIM_PINK   = 0xFF3D1E33;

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
    private boolean           cacheDev;
    private EditBox           searchBox;

    private int px, py, bodyY, statusY, sbX, sbY;

    // Rebuilt every render via buildTabs() so the Dev tab can appear/disappear
    // mid-session when the user types /22 dev.
    private List<TabDef> tabs = java.util.Collections.emptyList();

    public SettingsScreen() {
        super(Component.literal("system22"));
    }

    // ── Init ───────────────────────────────────────────────────────────────

    @Override
    protected void init() {
        super.init();
        buildTabs();
        activeTab = Math.max(0, Math.min(tabs.size() - 1, DataStore.settings.activeTab));
        if (fullscreen) {
            applyFullscreenImmediate();
        } else if (!positionSet) {
            positionSet = true;
            restoreSavedOrStandard();
        } else {
            px = Math.max(0, Math.min(px, width  - W));
            py = Math.max(0, Math.min(py, height - H));
        }
        recalcPositions();
        invalidateCache();

        openAnim = 0.85f;
        openLastNs = 0L;

        searchBox = new EditBox(font, sbX + 14, sbY + (SBH - 8) / 2, SBW - 17, 8, Component.empty());
        searchBox.setHint(Component.literal("search settings..."));
        searchBox.setBordered(false);
        searchBox.setMaxLength(64);
        searchBox.setResponder(s -> { scrollOffset = 0; invalidateCache(); });
        addWidget(searchBox);
    }

    private void applyStandard() {
        fullscreen = false;
        DataStore.settings.guiFullscreen = false;
        int tW = DEFAULT_W, tH = DEFAULT_H;
        int tPx = (width - tW) / 2, tPy = (height - tH) / 2;
        animateTo(tW, tH, tPx, tPy);
        scrollOffset = 0;
        persistBounds();
    }

    private void applyStandardImmediate() {
        fullscreen = false;
        DataStore.settings.guiFullscreen = false;
        W = DEFAULT_W; H = DEFAULT_H; BH = DEFAULT_BH;
        px = (width - W) / 2; py = (height - H) / 2;
        scrollOffset = 0;
        animating = false;
        recalcPositions();
        invalidateCache();
        persistBounds();
    }

    private void restoreSavedOrStandard() {
        int sW = DataStore.settings.guiW;
        int sH = DataStore.settings.guiH;
        int sX = DataStore.settings.guiX;
        int sY = DataStore.settings.guiY;
        if (sW > 0 && sH > 0) {
            W = Math.min(width,  Math.max(MIN_W, sW));
            H = Math.min(height, Math.max(MIN_H, sH));
            BH = Math.max(40, H - TH - TAB_H - SB_H);
            px = (sX >= 0) ? Math.max(0, Math.min(width  - W, sX)) : (width  - W) / 2;
            py = (sY >= 0) ? Math.max(0, Math.min(height - H, sY)) : (height - H) / 2;
            scrollOffset = 0;
            recalcPositions();
            invalidateCache();
        } else {
            applyStandardImmediate();
        }
    }

    private void animateTo(int tW, int tH, int tPx, int tPy) {
        W = tW; H = tH; px = tPx; py = tPy;
        BH = Math.max(40, H - TH - TAB_H - SB_H);
        animating = false;
        recalcPositions();
        invalidateCache();
    }

    private void tickAnimation() {
        if (!animating) return;
        long now = System.currentTimeMillis();
        float t = (now - animStart) / (float) ANIM_MS;
        if (t >= 1f) {
            W = animToW; H = animToH; px = animToPx; py = animToPy;
            animating = false;
        } else {
            // ease-out cubic
            float e = 1f - (float) Math.pow(1f - t, 3);
            W  = Math.round(animFromW  + (animToW  - animFromW)  * e);
            H  = Math.round(animFromH  + (animToH  - animFromH)  * e);
            px = Math.round(animFromPx + (animToPx - animFromPx) * e);
            py = Math.round(animFromPy + (animToPy - animFromPy) * e);
        }
        BH = Math.max(40, H - TH - TAB_H - SB_H);
        recalcPositions();
    }

    private void persistBounds() {
        DataStore.settings.guiW = W;
        DataStore.settings.guiH = H;
        DataStore.settings.guiX = px;
        DataStore.settings.guiY = py;
        DataStore.settings.guiFullscreen = fullscreen;
        DataStore.saveSettings();
    }

    private void applyFullscreen() {
        fullscreen = true;
        DataStore.settings.guiFullscreen = true;
        DataStore.saveSettings();
        animateTo(width, height, 0, 0);
        scrollOffset = 0;
    }

    private void applyFullscreenImmediate() {
        fullscreen = true;
        DataStore.settings.guiFullscreen = true;
        DataStore.saveSettings();
        W = width; H = height; BH = Math.max(40, H - TH - TAB_H - SB_H);
        px = 0; py = 0;
        scrollOffset = 0;
        animating = false;
        recalcPositions();
        invalidateCache();
    }

    private void applyHalfSnap(boolean left) {
        fullscreen = false;
        DataStore.settings.guiFullscreen = false;
        int tW = width / 2, tH = height;
        int tPx = left ? 0 : width - tW, tPy = 0;
        animateTo(tW, tH, tPx, tPy);
        persistBounds();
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

    private void buildTabs() {
        // ── General ──────────────────────────────────────────────────────────
        List<Section> general = List.of(
            new Section("composter", List.of(
                te("Composter Tracker",
                    () -> DataStore.settings.composterTracker, v -> DataStore.settings.composterTracker = v)
            )),
            new Section("clock", List.of(
                te("Clock Display",
                    () -> DataStore.settings.clockDisplay, v -> DataStore.settings.clockDisplay = v),
                te("24 Hour Clock",
                    () -> DataStore.settings.clock24Hour, v -> DataStore.settings.clock24Hour = v,
                    () -> DataStore.settings.clockDisplay, 1),
                color("Clock Color",
                    () -> DataStore.settings.clockColor,
                    () -> openPicker("Clock Color",
                            () -> DataStore.settings.clockColor,
                            v -> DataStore.settings.clockColor = v,
                            0xFFFFFFFF, true),
                    () -> DataStore.settings.clockDisplay, 1)
            )),
            new Section("pet swap", List.of(
                te("Pet Swap Title",
                    () -> DataStore.settings.petSwapTitle, v -> DataStore.settings.petSwapTitle = v),
                action("Configure Pet Swap Title",
                    () -> Minecraft.getInstance().setScreen(new PetSwapTitleConfigScreen(this)),
                    () -> DataStore.settings.petSwapTitle, 1)
            )),
            new Section("actionbar customizer", List.of(
                te("Actionbar Customizer",
                    () -> DataStore.settings.actionbarParser, v -> DataStore.settings.actionbarParser = v),
                action("Configure Actionbar Customizer",
                    () -> Minecraft.getInstance().setScreen(new ActionbarParserConfigScreen(this)),
                    () -> DataStore.settings.actionbarParser, 1)
            )),
            new Section("hide absorption", List.of(
                te("Hide Absorption Hearts",
                    () -> DataStore.settings.hideAbsorption, v -> DataStore.settings.hideAbsorption = v)
            ))
        );

        // ── Dungeon ───────────────────────────────────────────────────────────
        List<Section> dungeon = List.of(
            new Section("gyro wand", List.of(
                te("Gyro Wand Overlay",
                    () -> DataStore.settings.gyroWandOverlay, v -> DataStore.settings.gyroWandOverlay = v),
                action("Configure Gyro Wand",
                    () -> Minecraft.getInstance().setScreen(new GyroWandConfigScreen(this)),
                    () -> DataStore.settings.gyroWandOverlay, 1)
            )),
            new Section("puzzle overlay", List.of(
                te("Puzzle Overlay",
                    () -> DataStore.settings.puzzleOverlay, v -> DataStore.settings.puzzleOverlay = v),
                te("Show Puzzles After Dungeon Starts",
                    () -> DataStore.settings.puzzleOverlayAfterMort, v -> DataStore.settings.puzzleOverlayAfterMort = v,
                    () -> DataStore.settings.puzzleOverlay, 1)
            )),
            new Section("auto kick", List.of(
                te("Auto Kick",
                    () -> DataStore.settings.autoKick, v -> {
                        DataStore.settings.autoKick = v;
                        if (v) com.system22.feature.misc.partycommands.PartyTracker.requestSeed(1);
                    }),
                action("Configure Auto Kick List",
                    () -> Minecraft.getInstance().setScreen(new AutoKickScreen(this)),
                    null, 1)
            )),
            new Section("splits", List.of(
                te("Estimated Run Time",
                    () -> DataStore.settings.dungeonSplits, v -> DataStore.settings.dungeonSplits = v)
            )),
            new Section("old master star", List.of(
                te("Old Master Star",
                    () -> DataStore.settings.oldMasterStar, v -> DataStore.settings.oldMasterStar = v)
            )),
            new Section("tactical insertion", List.of(
                te("Tactical Insertion Timer",
                    () -> DataStore.settings.tacticalInsertionTimer, v -> DataStore.settings.tacticalInsertionTimer = v)
            )),
            new Section("death message", List.of(
                te("Custom Death Message",
                    () -> DataStore.settings.deathMessage, v -> DataStore.settings.deathMessage = v),
                action("Configure Death Message",
                    () -> Minecraft.getInstance().setScreen(new DeathMessageScreen(this)),
                    () -> DataStore.settings.deathMessage, 1)
            ))
        );

        // ── F7/M7 ─────────────────────────────────────────────────────────────
        List<Section> f7m7 = List.of(
            new Section("terminal tracker", List.of(
                te("Terminal Tracker",
                    () -> DataStore.settings.terminalTracker, v -> DataStore.settings.terminalTracker = v)
            )),
            new Section("terminal splits", List.of(
                te("Terminal Splits",
                    () -> DataStore.settings.terminalSplits, v -> DataStore.settings.terminalSplits = v),
                te("Show for Entire Boss",
                    () -> DataStore.settings.terminalSplitsMode == 0,
                    v -> { if (v) DataStore.settings.terminalSplitsMode = 0; },
                    () -> DataStore.settings.terminalSplits, 1),
                te("Show for Terminals Only",
                    () -> DataStore.settings.terminalSplitsMode == 1,
                    v -> { if (v) DataStore.settings.terminalSplitsMode = 1; },
                    () -> DataStore.settings.terminalSplits, 1),
                te("Show for Terminals to End of Run",
                    () -> DataStore.settings.terminalSplitsMode == 2,
                    v -> { if (v) DataStore.settings.terminalSplitsMode = 2; },
                    () -> DataStore.settings.terminalSplits, 1),
                te("Show Est Term Time",
                    () -> DataStore.settings.terminalSplitsShowEst,
                    v -> DataStore.settings.terminalSplitsShowEst = v,
                    () -> DataStore.settings.terminalSplits, 1)
            )),
            new Section("simon says", List.of(
                te("Simon Says Practice",
                    () -> DataStore.settings.simonSaysPractice,
                    v  -> DataStore.settings.simonSaysPractice = v),
                action("Configure Simon Says Practice",
                    () -> Minecraft.getInstance().setScreen(new SimonSaysPracticeConfigScreen(this)),
                    () -> DataStore.settings.simonSaysPractice, 1),
                te("SS Progress Display",
                    () -> DataStore.settings.simonSaysProgress, v -> DataStore.settings.simonSaysProgress = v),
                color("SS Reset Color",
                    () -> DataStore.settings.ssProgressResetColor,
                    () -> openPicker("SS Reset Color",
                            () -> DataStore.settings.ssProgressResetColor,
                            v -> DataStore.settings.ssProgressResetColor = v,
                            0xFFFF5555, true),
                    () -> DataStore.settings.simonSaysProgress, 1),
                color("SS Progress Color",
                    () -> DataStore.settings.ssProgressProgressColor,
                    () -> openPicker("SS Progress Color",
                            () -> DataStore.settings.ssProgressProgressColor,
                            v -> DataStore.settings.ssProgressProgressColor = v,
                            0xFFFFFFFF, true),
                    () -> DataStore.settings.simonSaysProgress, 1),
                color("SS Completed Color",
                    () -> DataStore.settings.ssProgressCompletedColor,
                    () -> openPicker("SS Completed Color",
                            () -> DataStore.settings.ssProgressCompletedColor,
                            v -> DataStore.settings.ssProgressCompletedColor = v,
                            0xFF55FF55, true),
                    () -> DataStore.settings.simonSaysProgress, 1),
                te("SS Chat Announce",
                    () -> DataStore.settings.simonSaysChatAnnounce, v -> DataStore.settings.simonSaysChatAnnounce = v),
                action("Config SS Chat Announce",
                    () -> Minecraft.getInstance().setScreen(new SimonSaysAnnounceScreen(this)),
                    () -> DataStore.settings.simonSaysChatAnnounce, 1)
            )),
            new Section("explosive shot", List.of(
                te("Explosive Shot Per Enemy",
                    () -> DataStore.settings.explosiveShot, v -> DataStore.settings.explosiveShot = v),
                te("Shows All Enemies",
                    () -> DataStore.settings.explosiveShotShowTotal, v -> DataStore.settings.explosiveShotShowTotal = v,
                    () -> DataStore.settings.explosiveShot, 1),
                color("Explosive Shot Color",
                    () -> DataStore.settings.explosiveShotColor,
                    () -> openPicker("Explosive Shot Color",
                            () -> DataStore.settings.explosiveShotColor,
                            v -> DataStore.settings.explosiveShotColor = v,
                            0xFFFFFFFF, true),
                    () -> DataStore.settings.explosiveShot, 1)
            )),
            new Section("core times", List.of(
                te("Core Entry Times",
                    () -> DataStore.settings.coreTimes, v -> DataStore.settings.coreTimes = v)
            ))
        );

        // ── Misc ──────────────────────────────────────────────────────────────
        boolean isOwner = com.system22.util.CosmeticName.isOwner(
            Minecraft.getInstance().player == null ? null : Minecraft.getInstance().player.getUUID());
        List<Section> miscBase = new ArrayList<>();
        if (isOwner) {
            miscBase.add(new Section("cosmetic name", List.of(
                te("Cosmetic Name",
                    () -> DataStore.settings.cosmeticName, v -> DataStore.settings.cosmeticName = v),
                action("Configure Cosmetic Name",
                    () -> Minecraft.getInstance().setScreen(new CosmeticNameScreen(this)),
                    () -> DataStore.settings.cosmeticName, 1)
            )));
        }
        miscBase.add(new Section("chat commands", List.of(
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
                te("Kick",
                    () -> DataStore.settings.partyKick, v -> DataStore.settings.partyKick = v,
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
            ))
        );

        // ── Dev (visible only when DevMode is active) ────────────────────────
        List<Section> dev = List.of(
            new Section("dungeon breaker", List.of(
                te("Dungeon Breaker",
                    () -> DataStore.settings.dungeonBreaker, v -> DataStore.settings.dungeonBreaker = v),
                te("Prevent Mining Secrets",
                    () -> DataStore.settings.dungeonBreakerBlacklist, v -> DataStore.settings.dungeonBreakerBlacklist = v)
            )),
            new Section("M7 block overlay", List.of(
                te("M7 Block Replace",
                    () -> DataStore.settings.m7BlockOverlay,
                    v -> {
                        DataStore.settings.m7BlockOverlay = v;
                        com.system22.feature.dungeon.render.M7BlockOverlay.onToggle();
                    })
            ))
        );

        List<TabDef> built = new ArrayList<>();
        built.add(new TabDef("general", ACC_GREEN,  DIM_GREEN,
            new int[]{ ACC_GREEN, ACC_CYAN, ACC_ORANGE }, general));
        built.add(new TabDef("dungeon", ACC_CYAN,   DIM_CYAN,
            new int[]{ ACC_CYAN, ACC_GREEN, ACC_ORANGE }, dungeon));
        built.add(new TabDef("F7/M7",   ACC_ORANGE, DIM_ORANGE,
            new int[]{ ACC_ORANGE, ACC_GREEN, ACC_CYAN }, f7m7));
        built.add(new TabDef("misc",    ACC_PURPLE, DIM_PURPLE,
            new int[]{ ACC_PURPLE, ACC_CYAN, ACC_GREEN }, miscBase));
        if (DevMode.isActive()) {
            built.add(new TabDef("dev", ACC_PINK,   DIM_PINK,
                new int[]{ ACC_PINK, ACC_PURPLE, ACC_CYAN }, dev));
        }
        tabs = built;
        if (activeTab >= tabs.size()) activeTab = 0;
    }

    private void openPicker(String label, IntSupplier getter,
                            java.util.function.IntConsumer setter, int defaultColor) {
        openPicker(label, getter, setter, defaultColor, false);
    }

    private void openPicker(String label, IntSupplier getter,
                            java.util.function.IntConsumer setter, int defaultColor, boolean lockAlpha) {
        Minecraft.getInstance().setScreen(
            new ColorPickerScreen(this, label, getter, setter, defaultColor, lockAlpha));
    }

    private static ToggleEntry te(String label, BooleanSupplier get, Consumer<Boolean> set) {
        return new ToggleEntry(label, get, set, null, 0, null, null);
    }

    private static ToggleEntry te(String label, BooleanSupplier get, Consumer<Boolean> set,
                                  BooleanSupplier showWhen, int depth) {
        return new ToggleEntry(label, get, set, showWhen, depth, null, null);
    }

    /** Action entry — clicking invokes onClick instead of toggling. Right side shows a color swatch. */
    private static ToggleEntry color(String label, IntSupplier swatch, Runnable onClick,
                                     BooleanSupplier showWhen, int depth) {
        return new ToggleEntry(label, () -> false, v -> {}, showWhen, depth, onClick, swatch);
    }

    /** Action entry — right side shows "CLICK" instead of ON/OFF. */
    private static ToggleEntry action(String label, Runnable onClick,
                                       BooleanSupplier showWhen, int depth) {
        return new ToggleEntry(label, () -> false, v -> {}, showWhen, depth, onClick, null);
    }

    // ── Render ─────────────────────────────────────────────────────────────

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        boolean devNow = DevMode.isActive();
        if (devNow != cacheDev || tabs.isEmpty()) {
            buildTabs();
            cacheDev = devNow;
            if (activeTab >= tabs.size()) activeTab = 0;
            invalidateCache();
        }
        tickAnimation();
        recalcPositions();
        super.render(g, mx, my, delta);

        g.fill(0, 0, width, height, 0xAA000000);

        // ── Open animation: exp-smooth scale toward 1.0 from center ──
        long now = System.nanoTime();
        float dt = (openLastNs == 0L) ? 0.016f
                : Math.max(0.001f, Math.min(0.05f, (now - openLastNs) / 1_000_000_000f));
        openLastNs = now;
        openAnim += (1.0f - openAnim) * (1.0f - (float) Math.exp(-14.0f * dt));
        float cx = px + W / 2f, cy = py + H / 2f;
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(cx, cy);
        pose.scale(openAnim, openAnim);
        pose.translate(-cx, -cy);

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

        pose.popMatrix();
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
        int n  = tabs.size();
        if (tabXCache.length < n) { tabXCache = new int[n]; tabWCache = new int[n]; }
        for (int i = 0; i < n; i++) {
            TabDef td = tabs.get(i);
            int    lw = tabWidth(i);
            tabXCache[i] = tx;
            tabWCache[i] = lw;

            String  label  = td.label();
            int     accent = td.accent();
            boolean act    = (i == activeTab);
            int     textY  = tabY + (TAB_H - 8) / 2;
            boolean tHov   = !act && mx >= tx && mx < tx + lw && my >= tabY && my < tabY + TAB_H;

            if (act) {
                g.fill(tx, tabY + 2,              tx + lw,     tabY + TAB_H - 2, 0xFF111111);
                g.fill(tx, tabY + 2,              tx + 1,      tabY + TAB_H - 2, 0xFF1E1E1E);
                g.fill(tx + lw - 1, tabY + 2,     tx + lw,     tabY + TAB_H - 2, 0xFF1E1E1E);
                g.fill(tx, tabY + TAB_H - 2,      tx + lw,     tabY + TAB_H,     accent);
            } else if (tHov) {
                g.fill(tx, tabY + 2, tx + lw, tabY + TAB_H - 2, 0xFF0A0A0A);
            }

            int labelX = tx + 12;
            g.drawString(font, "$", labelX, textY, act ? accent : td.dollarDim(), false);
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
        int base = font.width("$ " + tabs.get(i).label()) + 24;
        if (i == activeTab) base += 8;
        return base;
    }

    private int[] tabXCache = new int[8];
    private int[] tabWCache = new int[8];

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
                    g.drawString(font, "#",  px + 6,  ty, 0xFF1E1E1E, false);
                    g.drawString(font, lbl,  px + 16, ty, 0xFF2E2E2E, false);
                    int lx = px + 16 + font.width(lbl) + 4;
                    g.fill(lx, ty + 3, px + W - 8, ty + 4, 0xFF141414);
                }
                ry += SEC_H;
            } else if (item instanceof RowItem r) {
                if (ry + ROW_H > bodyY && ry < statusY) {
                    int[]   depths   = tabs.get(Math.min(r.tabIdx(), tabs.size() - 1)).depth();
                    int     keyColor = depths[Math.min(r.entry().depth(), depths.length - 1)];
                    boolean on       = r.entry().get().getAsBoolean();
                    boolean hov      = mx >= px + 2 && mx < px + W - 6
                                    && my >= Math.max(ry, bodyY)
                                    && my < Math.min(ry + ROW_H, statusY);

                    if (hov) g.fill(px + 2, ry, px + W - 6, ry + ROW_H, 0xFF111111);

                    int indent   = r.entry().depth() * 14;
                    int caretX   = px + 6 + indent;
                    int textY    = ry + (ROW_H - 8) / 2;

                    g.drawString(font, "*", caretX, textY,
                        hov ? tabs.get(Math.min(r.tabIdx(), tabs.size() - 1)).accent() : 0xFF1E1E1E, false);

                    int keyX = caretX + 10;
                    g.drawString(font, r.entry().label(), keyX, textY, keyColor, false);

                    int keyEnd = keyX + font.width(r.entry().label());
                    if (r.entry().swatch() != null) {
                        // Solid color swatch, alpha composites over the row background.
                        int argb = r.entry().swatch().getAsInt();
                        int swW  = 9, swH = 9;
                        int swX2 = px + W - 14;
                        int swX1 = swX2 - swW;
                        int sy   = textY - 1;
                        drawDots(g, keyEnd + 3, swX1 - 3, textY + 4, 0xFF181818);
                        g.fill(swX1, sy, swX2, sy + swH, argb);
                    } else if (r.entry().onClick() != null) {
                        String valStr = "Click";
                        int    valX   = px + W - 14 - font.width(valStr);
                        drawDots(g, keyEnd + 3, valX - 3, textY + 4, 0xFF181818);
                        g.drawString(font, valStr, valX, textY, hov ? tabs.get(Math.min(r.tabIdx(), tabs.size() - 1)).accent() : C_VAL_ON, false);
                    } else {
                        String valStr = on ? "ON" : "OFF";
                        int    valX   = px + W - 14 - font.width(valStr);
                        drawDots(g, keyEnd + 3, valX - 3, textY + 4, 0xFF181818);
                        g.drawString(font, valStr, valX, textY, on ? C_VAL_ON : C_VAL_OFF, false);
                    }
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
        g.enableScissor(px + 1, statusY, px + W - 1, py + H);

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

        // ── Evenly distribute items; drop trailing ones if they don't fit ────
        String[] labels    = { "",         "time ",   "tps ",   "fps ",  "Ping ",   "server " };
        String[] values    = { "v0.0.1",   timeStr,   tpsStr,   fpsStr,  pingStr,   server   };
        int[]    valColors = { 0xFFFFFFFF, 0xFFD8D8D8, tpsColor, fpsColor, pingColor, srvColor };
        final int TIME_IDX = 1;

        int leftPad  = px + 10;
        int rightPad = px + W - 10;
        int availW   = Math.max(0, rightPad - leftPad);
        int gap      = 10;

        int[] itemW = new int[labels.length];
        for (int i = 0; i < labels.length; i++) itemW[i] = font.width(labels[i]) + font.width(values[i]);

        int count = labels.length;
        while (count > 1) {
            int sum = 0;
            for (int i = 0; i < count; i++) sum += itemW[i];
            if (sum + gap * (count - 1) <= availW) break;
            count--;
        }

        int cellW = count > 0 ? availW / count : availW;
        timeHitX = timeHitX2 = -1;
        for (int i = 0; i < count; i++) {
            int cellStart = leftPad + i * cellW;
            int itemX     = cellStart + (cellW - itemW[i]) / 2;

            int valColor = valColors[i];
            if (i == TIME_IDX) {
                timeHitX  = itemX;
                timeHitX2 = itemX + itemW[i];
                boolean hov = mx >= timeHitX && mx < timeHitX2
                           && my >= statusY && my < statusY + SB_H;
                if (hov) valColor = 0xFFFFFFFF;
            }

            g.drawString(font, labels[i], itemX, sy, lblColor, false);
            g.drawString(font, values[i], itemX + font.width(labels[i]), sy, valColor, false);
        }
        g.disableScissor();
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
            for (int t = 0; t < tabs.size(); t++) {
                for (Section sec : tabs.get(t).sections()) {
                    List<RowItem> hits = new ArrayList<>();
                    for (ToggleEntry e : sec.entries())
                        if (e.label().toLowerCase().contains(q))
                            hits.add(new RowItem(e, t));
                    if (!hits.isEmpty()) { out.add(new SecItem(sec.name())); out.addAll(hits); }
                }
            }
        } else {
            for (Section sec : tabs.get(activeTab).sections()) {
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

        // Traffic light dots (close / fullscreen / standard)
        int dy = py + TH / 2;
        if (my >= dy - 4 && my <= dy + 4) {
            if (mx >= px + 8  && mx <= px + 17) { onClose(); return true; }
            if (mx >= px + 22 && mx <= px + 31) { applyStandard();   return true; }
            if (mx >= px + 36 && mx <= px + 45) { applyFullscreen(); return true; }
        }

        // Resize edges/corners
        {
            int edges = hitEdges(mx, my);
            if (edges != 0) {
                if (fullscreen) {
                    fullscreen = false;
                    DataStore.settings.guiFullscreen = false;
                }
                dragMode = DRAG_RESIZE;
                resizeEdges = edges;
                anchorPx = px; anchorPy = py;
                anchorW = W; anchorH = H;
                anchorMx = mx; anchorMy = my;
                return true;
            }
        }

        // Title-bar drag (empty area, not on dots / search / HUD button)
        if (my >= py && my < py + TH) {
            int hudW = 68, hudH = 16;
            int hudX = px + W - hudW - 8, hudY = py + (TH - hudH) / 2;
            boolean onSearch = (mx >= sbX && mx < sbX + SBW && my >= sbY && my < sbY + SBH);
            boolean onHud    = (mx >= hudX && mx < hudX + hudW && my >= hudY && my < hudY + hudH);
            boolean onDots   = (mx >= px + 6 && mx <= px + 47 && my >= dy - 5 && my <= dy + 5);
            if (!onSearch && !onHud && !onDots) {
                if (isDoubleClick) {
                    if (fullscreen) {
                        fullscreen = false;
                        DataStore.settings.guiFullscreen = false;
                        restoreSavedOrStandard();
                        persistBounds();
                    } else {
                        applyFullscreen();
                    }
                    return true;
                }
                if (fullscreen) return true; // single click in fullscreen does nothing
                dragOffX = mx - px;
                dragOffY = my - py;
                dragMode = DRAG_MOVE;
                return true;
            }
        }

        // Tab bar
        int tabBarY = py + TH;
        if (my >= tabBarY && my < tabBarY + TAB_H) {
            for (int i = 0; i < tabs.size(); i++) {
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
                        if (r.entry().onClick() != null) {
                            r.entry().onClick().run();
                        } else {
                            r.entry().set().accept(!r.entry().get().getAsBoolean());
                            DataStore.saveSettings();
                            invalidateCache();
                        }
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
    public boolean mouseDragged(MouseButtonEvent event, double mouseX, double mouseY) {
        if (event.button() != 0 || dragMode == DRAG_NONE) return super.mouseDragged(event, mouseX, mouseY);
        int mx = (int) event.x(), my = (int) event.y();
        if (dragMode == DRAG_MOVE) {
            px = Math.max(0, Math.min(width  - W, mx - dragOffX));
            py = Math.max(0, Math.min(height - H, my - dragOffY));
            recalcPositions();
        } else if (dragMode == DRAG_RESIZE) {
            int dx = mx - anchorMx;
            int dy = my - anchorMy;
            int newPx = anchorPx, newPy = anchorPy, newW = anchorW, newH = anchorH;
            if ((resizeEdges & E_R) != 0) newW = anchorW + dx;
            if ((resizeEdges & E_B) != 0) newH = anchorH + dy;
            if ((resizeEdges & E_L) != 0) { newPx = anchorPx + dx; newW = anchorW - dx; }
            if ((resizeEdges & E_T) != 0) { newPy = anchorPy + dy; newH = anchorH - dy; }
            // Clamp min size (adjust px/py if left/top edge active)
            if (newW < MIN_W) {
                if ((resizeEdges & E_L) != 0) newPx -= (MIN_W - newW);
                newW = MIN_W;
            }
            if (newH < MIN_H) {
                if ((resizeEdges & E_T) != 0) newPy -= (MIN_H - newH);
                newH = MIN_H;
            }
            // Clamp to screen
            if (newPx < 0) { if ((resizeEdges & E_L) != 0) newW += newPx; newPx = 0; }
            if (newPy < 0) { if ((resizeEdges & E_T) != 0) newH += newPy; newPy = 0; }
            if (newPx + newW > width)  newW = width  - newPx;
            if (newPy + newH > height) newH = height - newPy;
            newW = Math.max(MIN_W, newW);
            newH = Math.max(MIN_H, newH);
            px = newPx; py = newPy; W = newW; H = newH;
            BH = Math.max(40, H - TH - TAB_H - SB_H);
            int maxScroll = Math.max(0, cachedTotalH - BH);
            scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset));
            recalcPositions();
        }
        return true;
    }

    private int hitEdges(int mx, int my) {
        // Outside panel (with edge buffer)
        if (mx < px - EDGE || mx > px + W + EDGE) return 0;
        if (my < py - EDGE || my > py + H + EDGE) return 0;
        int e = 0;
        if (mx <= px + CORNER) e |= E_L;
        if (mx >= px + W - CORNER) e |= E_R;
        if (my <= py + CORNER) e |= E_T;
        if (my >= py + H - CORNER) e |= E_B;
        // Pure edge (non-corner) requires being within EDGE band on that side only
        if (e == E_L && mx > px + EDGE) e = 0;
        if (e == E_R && mx < px + W - EDGE) e = 0;
        if (e == E_T && my > py + EDGE) e = 0;
        if (e == E_B && my < py + H - EDGE) e = 0;
        return e;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == 0 && dragMode != DRAG_NONE) {
            int mx = (int) event.x(), my = (int) event.y();
            boolean wasMove = (dragMode == DRAG_MOVE);
            dragMode = DRAG_NONE;
            resizeEdges = 0;
            if (wasMove) {
                if (my <= 4)                  applyFullscreen();
                else if (mx <= 4)             applyHalfSnap(true);
                else if (mx >= width - 4)     applyHalfSnap(false);
                else                          persistBounds();
            } else {
                persistBounds();
            }
        }
        return super.mouseReleased(event);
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
        DataStore.settings.activeTab = idx; DataStore.saveSettings();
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
                               BooleanSupplier showWhen, int depth,
                               Runnable onClick, IntSupplier swatch) {}
    private record Section(String name, List<ToggleEntry> entries) {}
}
