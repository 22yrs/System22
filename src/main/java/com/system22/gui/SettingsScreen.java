package com.system22.gui;

import com.system22.System22;
import com.system22.data.DataStore;
import com.system22.feature.dev.streamchat.StreamChat;
import com.system22.feature.dev.streamchat.StreamChatConfig;
import com.system22.feature.general.PingTracker;
import com.system22.feature.general.TpsTracker;
import com.system22.feature.general.tablist.CompactTabList;
import com.system22.feature.misc.partycommands.PartyTracker;
import com.system22.gui.dungeon.CroesusScreen;
import com.system22.gui.dungeon.DoorConfigScreen;
import com.system22.gui.dungeon.DungeonSplitsConfigScreen;
import com.system22.gui.dungeon.GyroWandConfigScreen;
import com.system22.gui.dungeon.MapConfigScreen;
import com.system22.gui.dungeon.MapInfoConfigScreen;
import com.system22.gui.dungeon.MimicConfigScreen;
import com.system22.gui.dungeon.PuzzleOverlayConfigScreen;
import com.system22.gui.dungeon.PuzzleSolverConfigScreen;
import com.system22.gui.dungeon.RoomPBScreen;
import com.system22.gui.dungeon.ScoreMessageConfigScreen;
import com.system22.gui.dungeon.SecretDisplayConfigScreen;
import com.system22.gui.dungeon.SimonSaysAnnounceScreen;
import com.system22.gui.dungeon.SimonSaysPracticeConfigScreen;
import com.system22.gui.dungeon.SimonSaysProgressConfigScreen;
import com.system22.gui.dungeon.TrackerScreen;
import com.system22.gui.misc.ActionbarParserConfigScreen;
import com.system22.gui.misc.AutoKickScreen;
import com.system22.gui.misc.ChatCommandsConfigScreen;
import com.system22.gui.misc.ChatFiltersScreen;
import com.system22.gui.misc.ClassMessageScreen;
import com.system22.gui.misc.ComposterConfigScreen;
import com.system22.gui.misc.CosmeticNameScreen;
import com.system22.gui.misc.DeathMessageScreen;
import com.system22.gui.misc.FeedbackScreen;
import com.system22.gui.misc.M7BlockConfigScreen;
import com.system22.gui.misc.PartyFinderJoinSoundConfigScreen;
import com.system22.gui.misc.PestTimerConfigScreen;
import com.system22.gui.misc.PetSwapTitleConfigScreen;
import com.system22.gui.misc.StreamChatConfigScreen;
import com.system22.gui.misc.TimerConfigScreen;
import com.system22.gui.misc.TrapperConfigScreen;
import com.system22.util.DevMode;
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

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

public class SettingsScreen extends Screen {

    private static final int DEFAULT_W = 640;
    private static final int TH     = 32;
    private static final int TAB_H  = 24;
    private static final int DEFAULT_BH = 300;
    private static final int SB_H   = 24;
    private static final int DEFAULT_H = TH + TAB_H + DEFAULT_BH + SB_H;

    private int W  = DEFAULT_W;
    private int H  = DEFAULT_H;
    private int BH = DEFAULT_BH;
    private boolean fullscreen = DataStore.settings.guiFullscreen;

    private static final int MIN_W = 420;
    private static final int MIN_H = 240;
    private static final int EDGE = 4;
    private static final int CORNER = 8;

    private static final int DRAG_NONE  = 0;
    private static final int DRAG_MOVE  = 1;
    private static final int DRAG_RESIZE = 2;
    private static final int E_L = 1, E_R = 2, E_T = 4, E_B = 8;

    private int dragMode = DRAG_NONE;
    private int resizeEdges = 0;
    private int dragOffX, dragOffY;
    private int anchorPx, anchorPy, anchorW, anchorH, anchorMx, anchorMy;

    private OpenAnim openAnim = new OpenAnim();

    private record TabDef(String label, int accent, int dollarDim, int[] depth, List<Section> sections) {}

    private static final int ROW_H = 14;
    private static final int SEC_H = 18;
    private static final int SBW   = 180;
    private static final int SBH   = 18;

    private static final int C_BG     = 0xFF0D0D0D;
    private static final int C_BORDER = 0xFF1C1C1C;
    private static final int C_VAL_ON  = 0xFFD8D8D8;
    private static final int C_VAL_OFF = 0xFF3A1818;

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

    private int     activeTab    = 0;
    private int     scrollOffset = 0;
    private boolean positionSet  = false;
    private boolean ampm         = DataStore.settings.timeFormatAmPm;
    private int     timeHitX     = 0;
    private int     timeHitX2    = 0;

    private long statsLastUpdateMs = 0L;
    private int  cachedFps = 0, cachedPing = 0;

    private List<BodyItem>    cachedItems;
    private int               cachedTotalH;
    private int               cacheTab     = -1;
    private String            cacheSearch;
    private boolean           cacheDev;
    private EditBox           searchBox;

    private int px, py, bodyY, statusY, sbX, sbY;

    private List<TabDef> tabs = Collections.emptyList();

    public SettingsScreen() {
        super(Component.literal("system22"));
    }

    @Override
    protected void init() {
        super.init();
        buildTabs();
        activeTab = Math.max(0, Math.min(tabs.size() - 1, DataStore.settings.activeTab));
        if (fullscreen) {
            applyFullscreen();
        } else if (!positionSet) {
            positionSet = true;
            restoreSavedOrStandard();
        } else {
            px = Math.max(0, Math.min(px, width  - W));
            py = Math.max(0, Math.min(py, height - H));
        }
        recalcPositions();
        invalidateCache();

        openAnim = new OpenAnim();

        searchBox = new EditBox(font, sbX + 14, sbY + (SBH - 8) / 2, searchW() - 17, 8, Component.empty());
        searchBox.setHint(Component.literal("search settings..."));
        searchBox.setBordered(false);
        searchBox.setMaxLength(64);
        searchBox.setResponder(s -> { scrollOffset = 0; invalidateCache(); });
        addWidget(searchBox);
    }

    private void applyStandard() {
        fullscreen = false;
        scrollOffset = 0;
        snapTo(DEFAULT_W, DEFAULT_H, (width - DEFAULT_W) / 2, (height - DEFAULT_H) / 2);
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
            applyStandard();
        }
    }

    private void snapTo(int tW, int tH, int tPx, int tPy) {
        W = tW; H = tH; px = tPx; py = tPy;
        BH = Math.max(40, H - TH - TAB_H - SB_H);
        recalcPositions();
        invalidateCache();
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
        scrollOffset = 0;
        snapTo(width, height, 0, 0);
        DataStore.settings.guiFullscreen = true;
        DataStore.saveSettings();
    }

    private void applyHalfSnap(boolean left) {
        fullscreen = false;
        DataStore.settings.guiFullscreen = false;
        int tW = width / 2, tH = height;
        int tPx = left ? 0 : width - tW, tPy = 0;
        snapTo(tW, tH, tPx, tPy);
        persistBounds();
    }

    private static final int SUG_W    = 74;
    private static final int HUD_W    = 68;
    private static final int TB_BTN_H = 16;
    private static final int TB_GAP   = 6;

    private int btnY() { return py + (TH - TB_BTN_H) / 2; }
    private int sugX() { return px + W - SUG_W - 8; }
    private int hudX() { return sugX() - TB_GAP - HUD_W; }

    private boolean inBtn(int mx, int my, int x, int w) {
        int y = btnY();
        return mx >= x && mx < x + w && my >= y && my < y + TB_BTN_H;
    }

    private int searchW() {
        int avail = hudX() - TB_GAP - (px + 110);
        return Math.max(70, Math.min(SBW, avail));
    }

    private void recalcPositions() {
        bodyY   = py + TH + TAB_H;
        statusY = bodyY + BH;
        sbX = hudX() - TB_GAP - searchW();
        sbY = py + (TH - SBH) / 2;
        if (searchBox != null) {
            searchBox.setX(sbX + 14);
            searchBox.setY(sbY + (SBH - 8) / 2);
            searchBox.setWidth(searchW() - 17);
        }
    }

    private void buildTabs() {
        List<Section> general = List.of(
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
            new Section("actionbar customizer", List.of(
                te("Actionbar Customizer",
                    () -> DataStore.settings.actionbarParser, v -> DataStore.settings.actionbarParser = v),
                action("Configure Actionbar Customizer",
                    () -> Minecraft.getInstance().setScreen(new ActionbarParserConfigScreen(this)),
                    () -> DataStore.settings.actionbarParser, 1)
            )),
            new Section("hide hud elements", List.of(
                te("Hide XP Bar",
                    () -> DataStore.settings.hideXpBar, v -> DataStore.settings.hideXpBar = v),
                te("Hide Absorption Hearts",
                    () -> DataStore.settings.hideAbsorption, v -> DataStore.settings.hideAbsorption = v),
                te("Hide Mounting Health Bar",
                    () -> DataStore.settings.hideMountHealth, v -> DataStore.settings.hideMountHealth = v)
            )),
            new Section("tab", List.of(
                te("Compact Tab List",
                    () -> DataStore.settings.compactTabList, v -> {
                        DataStore.settings.compactTabList = v;
                        CompactTabList.reset();
                    }),
                te("Show Player Heads",
                    () -> DataStore.settings.compactTabPlayerHeads, v -> {
                        DataStore.settings.compactTabPlayerHeads = v;
                        CompactTabList.reset();
                    },
                    () -> DataStore.settings.compactTabList, 1)
            )),
            new Section("warps", List.of(
                te("Easier Warps",
                    () -> DataStore.settings.easierWarps, v -> DataStore.settings.easierWarps = v),
                te("Easier Calls",
                    () -> DataStore.settings.easierCalls, v -> DataStore.settings.easierCalls = v)
            )),
            new Section("pet swap", List.of(
                te("Pet Swap Title",
                    () -> DataStore.settings.petSwapTitle, v -> DataStore.settings.petSwapTitle = v),
                action("Configure Pet Swap Title",
                    () -> Minecraft.getInstance().setScreen(new PetSwapTitleConfigScreen(this)),
                    () -> DataStore.settings.petSwapTitle, 1)
            )),
            new Section("timer", List.of(
                te("Timer",
                    () -> DataStore.settings.timerDisplay, v -> DataStore.settings.timerDisplay = v),
                action("Configure Timer",
                    () -> Minecraft.getInstance().setScreen(new TimerConfigScreen(this)),
                    () -> DataStore.settings.timerDisplay, 1)
            )),
            new Section("old item tooltips", List.of(
                te("Old Master Star",
                    () -> DataStore.settings.oldMasterStar, v -> DataStore.settings.oldMasterStar = v),
                te("Old Gemstones",
                    () -> DataStore.settings.oldGemstones, v -> DataStore.settings.oldGemstones = v)
            ))
        );

        List<Section> dungeon = List.of(
            new Section("dungeon map", List.of(
                te("Dungeon Map",
                    () -> DataStore.settings.mapEnabled, v -> DataStore.settings.mapEnabled = v),
                action("Configure Dungeon Map",
                    () -> Minecraft.getInstance().setScreen(new MapConfigScreen(this)),
                    () -> DataStore.settings.mapEnabled, 1)
            )),
            new Section("map info", List.of(
                te("Map Info",
                    () -> Boolean.TRUE.equals(DataStore.settings.mapInfoEnabled),
                    v -> DataStore.settings.mapInfoEnabled = v),
                action("Configure Map Info",
                    () -> Minecraft.getInstance().setScreen(new MapInfoConfigScreen(this)),
                    () -> Boolean.TRUE.equals(DataStore.settings.mapInfoEnabled), 1)
            )),
            new Section("doors", List.of(
                te("Box Doors",
                    () -> DataStore.settings.doorEsp, v -> DataStore.settings.doorEsp = v),
                te("Normal Door Outline",
                    () -> DataStore.settings.mapDoorEspNormal, v -> DataStore.settings.mapDoorEspNormal = v),
                action("Configure Box Doors",
                    () -> Minecraft.getInstance().setScreen(new DoorConfigScreen(this)),
                    () -> DataStore.settings.doorEsp || DataStore.settings.mapDoorEspNormal, 1)
            )),
            new Section("mimic", List.of(
                te("Mimic Chest ESP",
                    () -> DataStore.settings.mimicEsp, v -> DataStore.settings.mimicEsp = v),
                action("Configure Mimic Chest ESP",
                    () -> Minecraft.getInstance().setScreen(new MimicConfigScreen(this)),
                    () -> DataStore.settings.mimicEsp, 1)
            )),
            new Section("secret display", List.of(
                te("Secret Display",
                    () -> DataStore.settings.secretDisplay, v -> DataStore.settings.secretDisplay = v),
                action("Configure Secret Display",
                    () -> Minecraft.getInstance().setScreen(new SecretDisplayConfigScreen(this)),
                    () -> DataStore.settings.secretDisplay, 1)
            )),
            new Section("room secrets timer", List.of(
                te("Room Secrets Timer",
                    () -> DataStore.settings.roomSecretsTimer, v -> DataStore.settings.roomSecretsTimer = v),
                te("Announce PB Only",
                    () -> DataStore.settings.roomSecretsAnnouncePbOnly, v -> DataStore.settings.roomSecretsAnnouncePbOnly = v,
                    () -> DataStore.settings.roomSecretsTimer, 1),
                action("View Room PBs",
                    () -> Minecraft.getInstance().setScreen(new RoomPBScreen(this)),
                    () -> DataStore.settings.roomSecretsTimer, 1)
            )),
            new Section("puzzles", List.of(
                te("Puzzle Overlay",
                    () -> DataStore.settings.puzzleOverlay, v -> DataStore.settings.puzzleOverlay = v),
                action("Configure Puzzle Overlay",
                    () -> Minecraft.getInstance().setScreen(new PuzzleOverlayConfigScreen(this)),
                    () -> DataStore.settings.puzzleOverlay, 1),
                te("Puzzle Solver",
                    () -> DataStore.settings.puzzleSolver, v -> DataStore.settings.puzzleSolver = v),
                action("Configure Puzzle Solver",
                    () -> Minecraft.getInstance().setScreen(new PuzzleSolverConfigScreen(this)),
                    () -> DataStore.settings.puzzleSolver, 1)
            )),
            new Section("splits", List.of(
                te("Dungeon Splits",
                    () -> DataStore.settings.dungeonSplits, v -> DataStore.settings.dungeonSplits = v),
                action("Configure Dungeon Splits",
                    () -> Minecraft.getInstance().setScreen(new DungeonSplitsConfigScreen(this)),
                    () -> DataStore.settings.dungeonSplits, 1)
            )),
            new Section("270/300 score", List.of(
                te("270/300 Score",
                    () -> DataStore.settings.mapScoreMessages, v -> DataStore.settings.mapScoreMessages = v),
                action("Configure 270/300 Score",
                    () -> Minecraft.getInstance().setScreen(new ScoreMessageConfigScreen(this)),
                    () -> DataStore.settings.mapScoreMessages, 1)
            )),
            new Section("core times", List.of(
                te("Core Entry Times",
                    () -> DataStore.settings.coreTimes, v -> DataStore.settings.coreTimes = v)
            )),
            new Section("tracker", List.of(
                te("Dungeon Tracker",
                    () -> DataStore.settings.tracker, v -> DataStore.settings.tracker = v),
                action("Open Tracker",
                    () -> Minecraft.getInstance().setScreen(new TrackerScreen(this)),
                    () -> DataStore.settings.tracker, 1),
                te("Auto Start Session",
                    () -> DataStore.settings.trackerAutoSession, v -> DataStore.settings.trackerAutoSession = v,
                    () -> DataStore.settings.tracker, 1)
            )),
            new Section("croesus", List.of(
                te("Croesus Loot Tracker",
                    () -> DataStore.settings.croesusTracker, v -> DataStore.settings.croesusTracker = v),
                action("Open Croesus Tracker",
                    () -> Minecraft.getInstance().setScreen(new CroesusScreen(this)),
                    () -> DataStore.settings.croesusTracker, 1)
            )),
            new Section("auto kick", List.of(
                te("Auto Kick",
                    () -> DataStore.settings.autoKick, v -> {
                        DataStore.settings.autoKick = v;
                        if (v) PartyTracker.requestSeed(1);
                    }),
                action("Configure Auto Kick List",
                    () -> Minecraft.getInstance().setScreen(new AutoKickScreen(this)),
                    () -> DataStore.settings.autoKick, 1)
            )),
            new Section("party finder join sound", List.of(
                te("Party Finder Join Sound",
                    () -> DataStore.settings.partyFinderJoinSound, v -> DataStore.settings.partyFinderJoinSound = v),
                action("Configure Party Finder Join Sound",
                    () -> Minecraft.getInstance().setScreen(new PartyFinderJoinSoundConfigScreen(this)),
                    () -> DataStore.settings.partyFinderJoinSound, 1)
            )),
            new Section("death message", List.of(
                te("Custom Death Message",
                    () -> DataStore.settings.deathMessage, v -> DataStore.settings.deathMessage = v),
                action("Configure Death Message",
                    () -> Minecraft.getInstance().setScreen(new DeathMessageScreen(this)),
                    () -> DataStore.settings.deathMessage, 1)
            ))
        );

        List<Section> f7m7 = List.of(
            new Section("explosive shot", List.of(
                te("Explosive Shot Per Enemy",
                    () -> DataStore.settings.explosiveShot, v -> DataStore.settings.explosiveShot = v),
                te("Shows All Enemies",
                    () -> DataStore.settings.explosiveShotShowTotal, v -> DataStore.settings.explosiveShotShowTotal = v,
                    () -> DataStore.settings.explosiveShot, 1),
                te("Explosive Shot Chat Message",
                    () -> DataStore.settings.explosiveShotChat, v -> DataStore.settings.explosiveShotChat = v,
                    () -> DataStore.settings.explosiveShot, 1),
                color("Explosive Shot Color",
                    () -> DataStore.settings.explosiveShotColor,
                    () -> openPicker("Explosive Shot Color",
                            () -> DataStore.settings.explosiveShotColor,
                            v -> DataStore.settings.explosiveShotColor = v,
                            0xFFFFFFFF, true),
                    () -> DataStore.settings.explosiveShot, 1)
            )),
            new Section("storm death time", List.of(
                te("Storm Death Time",
                    () -> DataStore.settings.stormDeathTime, v -> DataStore.settings.stormDeathTime = v),
                te("Storm Death Timer HUD",
                    () -> DataStore.settings.stormDeathTimeHud, v -> DataStore.settings.stormDeathTimeHud = v,
                    () -> DataStore.settings.stormDeathTime, 1),
                color("Storm Death Timer Color",
                    () -> DataStore.settings.stormDeathTimeColor,
                    () -> openPicker("Storm Death Timer Color",
                            () -> DataStore.settings.stormDeathTimeColor,
                            v -> DataStore.settings.stormDeathTimeColor = v,
                            0xFFFFFFFF, true),
                    () -> DataStore.settings.stormDeathTime && DataStore.settings.stormDeathTimeHud, 1)
            )),
            new Section("terminal tracker", List.of(
                te("Terminal Tracker",
                    () -> DataStore.settings.terminalTracker, v -> DataStore.settings.terminalTracker = v)
            )),
            new Section("simon says", List.of(
                te("Simon Says Practice",
                    () -> DataStore.settings.simonSaysPractice,
                    v  -> DataStore.settings.simonSaysPractice = v),
                action("Configure Simon Says Practice",
                    () -> Minecraft.getInstance().setScreen(new SimonSaysPracticeConfigScreen(this)),
                    () -> DataStore.settings.simonSaysPractice, 1),
                te("Simon Says Progress Display",
                    () -> DataStore.settings.simonSaysProgress, v -> DataStore.settings.simonSaysProgress = v),
                action("Configure Simon Says Progress Display",
                    () -> Minecraft.getInstance().setScreen(new SimonSaysProgressConfigScreen(this)),
                    () -> DataStore.settings.simonSaysProgress, 1),
                te("Simon Says Chat Announce",
                    () -> DataStore.settings.simonSaysChatAnnounce, v -> DataStore.settings.simonSaysChatAnnounce = v),
                action("Configure Simon Says Chat Announce",
                    () -> Minecraft.getInstance().setScreen(new SimonSaysAnnounceScreen(this)),
                    () -> DataStore.settings.simonSaysChatAnnounce, 1),
                te("SS Reset Custom Message",
                    () -> DataStore.settings.classMessage, v -> DataStore.settings.classMessage = v),
                action("Configure SS Reset Custom Message",
                    () -> Minecraft.getInstance().setScreen(new ClassMessageScreen(this)),
                    () -> DataStore.settings.classMessage, 1)
            )),
            new Section("3x3 platform overlay", List.of(
                te("3x3 Platform Overlay",
                    () -> DataStore.settings.m7BlockOverlay,
                    v -> DataStore.settings.m7BlockOverlay = v),
                action("Configure 3x3 Blocks",
                    () -> Minecraft.getInstance().setScreen(new M7BlockConfigScreen(this)),
                    () -> DataStore.settings.m7BlockOverlay, 1)
            ))
        );

        List<Section> miscBase = new ArrayList<>();
        miscBase.add(new Section("chat commands", List.of(
            te("Chat Commands",
                () -> DataStore.settings.chatCommands, v -> DataStore.settings.chatCommands = v),
            action("Configure Chat Commands",
                () -> Minecraft.getInstance().setScreen(new ChatCommandsConfigScreen(this)),
                () -> DataStore.settings.chatCommands, 1)
        )));
        miscBase.add(new Section("gyro wand", List.of(
            te("Gyro Wand Overlay",
                () -> DataStore.settings.gyroWandOverlay, v -> DataStore.settings.gyroWandOverlay = v),
            action("Configure Gyro Wand",
                () -> Minecraft.getInstance().setScreen(new GyroWandConfigScreen(this)),
                () -> DataStore.settings.gyroWandOverlay, 1)
        )));
        miscBase.add(new Section("tactical insertion", List.of(
            te("Tactical Insertion Timer",
                () -> DataStore.settings.tacticalInsertionTimer, v -> DataStore.settings.tacticalInsertionTimer = v)
        )));
        miscBase.add(new Section("cosmetic name", List.of(
            te("Cosmetic Name",
                () -> DataStore.settings.cosmeticName, v -> DataStore.settings.cosmeticName = v),
            action("Configure Cosmetic Name",
                () -> Minecraft.getInstance().setScreen(new CosmeticNameScreen(this)),
                () -> DataStore.settings.cosmeticName, 1)
        )));
        miscBase.add(new Section("chat", List.of(
            te("Chat Peek",
                () -> DataStore.settings.chatPeek, v -> DataStore.settings.chatPeek = v),
            te("Chat Stacking",
                () -> DataStore.settings.chatStacking, v -> DataStore.settings.chatStacking = v),
            te("Hide Boss Dialogue",
                () -> DataStore.settings.hideBossDialogue, v -> DataStore.settings.hideBossDialogue = v),
            te("Chat Filters",
                () -> DataStore.settings.chatFilters, v -> DataStore.settings.chatFilters = v),
            action("Configure Chat Filters",
                () -> Minecraft.getInstance().setScreen(new ChatFiltersScreen(this)),
                () -> DataStore.settings.chatFilters, 1),
            te("Hide Blank Lines",
                () -> DataStore.settings.chatFiltersHideBlank, v -> DataStore.settings.chatFiltersHideBlank = v,
                () -> DataStore.settings.chatFilters, 1)
        )));
        miscBase.add(new Section("garden", List.of(
            te("Pest Timer",
                () -> DataStore.settings.pestTimer, v -> DataStore.settings.pestTimer = v),
            action("Configure Pest Timer",
                () -> Minecraft.getInstance().setScreen(new PestTimerConfigScreen(this)),
                () -> DataStore.settings.pestTimer, 1),
            te("Mouse Lock",
                () -> DataStore.settings.mouseLock, v -> DataStore.settings.mouseLock = v),
            te("Mouse Lock Indicator",
                () -> DataStore.settings.mouseLockIndicator, v -> DataStore.settings.mouseLockIndicator = v,
                () -> DataStore.settings.mouseLock, 1),
            color("Indicator Color", () -> DataStore.settings.mouseLockColor,
                () -> Minecraft.getInstance().setScreen(new ColorPickerScreen(this, "Indicator Color",
                        () -> DataStore.settings.mouseLockColor,
                        v -> DataStore.settings.mouseLockColor = v,
                        0xFFFF5555, true)),
                () -> DataStore.settings.mouseLock && DataStore.settings.mouseLockIndicator, 1)
        )));

        List<Section> dev = List.of(
            new Section("composter", List.of(
                te("Composter Tracker",
                    () -> DataStore.settings.composterTracker, v -> DataStore.settings.composterTracker = v),
                action("Configure Composter",
                    () -> Minecraft.getInstance().setScreen(new ComposterConfigScreen(this)),
                    () -> DataStore.settings.composterTracker, 1)
            )),
            new Section("dungeon breaker", List.of(
                te("Prevent Mining Secrets",
                    () -> DataStore.settings.dungeonBreakerBlacklist, v -> DataStore.settings.dungeonBreakerBlacklist = v)
            )),
            new Section("trapper", List.of(
                te("Trapper Mob ESP",
                    () -> DataStore.settings.trapperEsp, v -> DataStore.settings.trapperEsp = v),
                action("Configure Trapper Mob ESP",
                    () -> Minecraft.getInstance().setScreen(new TrapperConfigScreen(this)),
                    () -> DataStore.settings.trapperEsp, 1)
            )),
            new Section("stream chat", List.of(
                te("Stream Chat",
                    () -> StreamChatConfig.get().enabled,
                    v -> {
                        StreamChatConfig.get().enabled = v;
                        StreamChat.reload();
                    }),
                action("Configure Stream Chat",
                    () -> Minecraft.getInstance().setScreen(
                            new StreamChatConfigScreen(this)),
                    () -> StreamChatConfig.get().enabled, 1)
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
                            IntConsumer setter, int defaultColor, boolean lockAlpha) {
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

    private static ToggleEntry color(String label, IntSupplier swatch, Runnable onClick,
                                     BooleanSupplier showWhen, int depth) {
        return new ToggleEntry(label, () -> false, v -> {}, showWhen, depth, onClick, swatch);
    }

    private static ToggleEntry action(String label, Runnable onClick,
                                       BooleanSupplier showWhen, int depth) {
        return new ToggleEntry(label, () -> false, v -> {}, showWhen, depth, onClick, null);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        boolean devNow = DevMode.isActive();
        if (devNow != cacheDev || tabs.isEmpty()) {
            buildTabs();
            cacheDev = devNow;
            if (activeTab >= tabs.size()) activeTab = 0;
            invalidateCache();
        }
        recalcPositions();
        super.extractRenderState(g, mx, my, delta);

        g.fill(0, 0, width, height, 0xAA000000);

        openAnim.push(g, px + W / 2f, py + H / 2f);

        if (fullscreen) {
            g.fill(px - 1, py - 1, px + W + 1, py + H + 1, C_BORDER);
            g.fill(px, py, px + W, py + H, C_BG);
        } else {
            GuiUtil.fillRounded(g, px - 1, py - 1, px + W + 1, py + H + 1, 11, C_BORDER);
            GuiUtil.fillRounded(g, px, py, px + W, py + H, 10, C_BG);
        }

        renderTitleBar(g, mx, my);
        renderTabBar(g, mx, my);
        renderBody(g, mx, my);
        renderScrollbar(g);
        renderStatusBar(g, mx, my);

        openAnim.pop(g);
    }

    private void renderTitleBar(GuiGraphicsExtractor g, int mx, int my) {
        if (fullscreen) g.fill(px, py, px + W, py + TH, C_BG);
        else GuiUtil.fillRoundedTop(g, px, py, px + W, py + TH, 10, C_BG);
        g.fill(px, py + TH - 1, px + W, py + TH, 0xFF1C1C1C);

        int dy = py + TH / 2;
        GuiUtil.drawCircle(g, px + 12, dy, 0xFFFF5F56);
        GuiUtil.drawCircle(g, px + 26, dy, 0xFFFFBD2E);
        GuiUtil.drawCircle(g, px + 40, dy, 0xFF27C93F);

        g.text(font, "system22", px + 54, py + (TH - 8) / 2, 0xFF666666, false);

        int     sw  = searchW();
        boolean sf  = searchBox != null && searchBox.isFocused();
        int     bdr = sf ? 0xFF2A2A2A : 0xFF1E1E1E;
        g.fill(sbX, sbY, sbX + sw, sbY + SBH, 0xFF111111);
        g.fill(sbX,          sbY,            sbX + sw,     sbY + 1,       bdr);
        g.fill(sbX,          sbY + SBH - 1,  sbX + sw,     sbY + SBH,     bdr);
        g.fill(sbX,          sbY,            sbX + 1,      sbY + SBH,     bdr);
        g.fill(sbX + sw - 1, sbY,            sbX + sw,     sbY + SBH,     bdr);
        int ic = sf ? 0xFF555555 : 0xFF333333;
        int ix = sbX + 4, iy = sbY + (SBH - 6) / 2;
        g.fill(ix+1,iy,   ix+3,iy+1, ic); g.fill(ix+1,iy+3, ix+3,iy+4, ic);
        g.fill(ix,  iy+1, ix+1,iy+3, ic); g.fill(ix+3,iy+1, ix+4,iy+3, ic);
        g.fill(ix+3,iy+3, ix+5,iy+5, ic);
        if (searchBox != null) searchBox.extractRenderState(g, mx, my, 0);

        titleBarButton(g, hudX(), HUD_W, "HUD Editor",
                       0xFF1E1E1E, 0xFF333333, 0xFF444444, 0xFF666666, mx, my);
        titleBarButton(g, sugX(), SUG_W, "Suggestion",
                       DIM_CYAN, ACC_CYAN, 0xFF4A6470, ACC_CYAN, mx, my);
    }

    private void titleBarButton(GuiGraphicsExtractor g, int x, int w, String label,
                                int border, int borderHover,
                                int text, int textHover, int mx, int my) {
        int y = btnY();
        boolean hov = inBtn(mx, my, x, w);
        int bdr = hov ? borderHover : border;
        g.fill(x, y, x + w, y + TB_BTN_H, C_BG);
        g.fill(x,         y,                x + w, y + 1,        bdr);
        g.fill(x,         y + TB_BTN_H - 1, x + w, y + TB_BTN_H, bdr);
        g.fill(x,         y,                x + 1, y + TB_BTN_H, bdr);
        g.fill(x + w - 1, y,                x + w, y + TB_BTN_H, bdr);
        g.text(font, label, x + (w - font.width(label)) / 2, y + (TB_BTN_H - 8) / 2,
               hov ? textHover : text, false);
    }

    private void renderTabBar(GuiGraphicsExtractor g, int mx, int my) {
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
            g.text(font, "$", labelX, textY, act ? accent : td.dollarDim(), false);
            g.text(font, label, labelX + font.width("$ "), textY,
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

    private void renderBody(GuiGraphicsExtractor g, int mx, int my) {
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
                    g.text(font, "#",  px + 6,  ty, 0xFF1E1E1E, false);
                    g.text(font, lbl,  px + 16, ty, 0xFF2E2E2E, false);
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

                    g.text(font, "*", caretX, textY,
                        hov ? tabs.get(Math.min(r.tabIdx(), tabs.size() - 1)).accent() : 0xFF1E1E1E, false);

                    int keyX = caretX + 10;
                    g.text(font, r.entry().label(), keyX, textY, keyColor, false);

                    int keyEnd = keyX + font.width(r.entry().label());
                    if (r.entry().swatch() != null) {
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
                        g.text(font, valStr, valX, textY, hov ? tabs.get(Math.min(r.tabIdx(), tabs.size() - 1)).accent() : C_VAL_ON, false);
                    } else {
                        String valStr = on ? "ON" : "OFF";
                        int    valX   = px + W - 14 - font.width(valStr);
                        drawDots(g, keyEnd + 3, valX - 3, textY + 4, 0xFF181818);
                        g.text(font, valStr, valX, textY, on ? C_VAL_ON : C_VAL_OFF, false);
                    }
                }
                ry += ROW_H;
            }
        }

        g.disableScissor();
    }

    private void renderScrollbar(GuiGraphicsExtractor g) {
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

    private boolean cachedAmPm;
    private float   cachedTps;
    private String  cachedTimeStr = "";
    private String  cachedTpsStr  = "";
    private String  cachedFpsStr  = "";
    private String  cachedPingStr = "";
    private String  cachedServer  = "";
    private long    lastPingRequestMs = 0L;

    private void renderStatusBar(GuiGraphicsExtractor g, int mx, int my) {
        if (fullscreen) g.fill(px, statusY, px + W, py + H, C_BG);
        else GuiUtil.fillRoundedBottom(g, px, statusY, px + W, py + H, 10, C_BG);
        g.fill(px, statusY, px + W, statusY + 1, 0xFF161616);

        int sy = statusY + (SB_H - 8) / 2;
        int scissorInset = fullscreen ? 1 : 3;
        g.enableScissor(px + scissorInset, statusY, px + W - scissorInset, py + H);

        Minecraft mc = Minecraft.getInstance();

        long nowMs = System.currentTimeMillis();
        if (statsLastUpdateMs == 0L || nowMs - statsLastUpdateMs >= 250 || ampm != cachedAmPm) {
            statsLastUpdateMs = nowMs;
            cachedAmPm = ampm;
            cachedFps  = mc.getFps();
            cachedPing = getPing();

            LocalTime now = LocalTime.now();
            if (ampm) {
                int h = now.getHour() % 12;
                if (h == 0) h = 12;
                cachedTimeStr = h + ":" + String.format(Locale.US, "%02d:%02d", now.getMinute(), now.getSecond())
                        + (now.getHour() >= 12 ? " pm" : " am");
            } else {
                cachedTimeStr = String.format(Locale.US, "%02d:%02d:%02d", now.getHour(), now.getMinute(), now.getSecond());
            }

            cachedTps     = (float) TpsTracker.getCurrentTps();
            cachedTpsStr  = String.format(Locale.US, "%.1f", cachedTps);
            cachedFpsStr  = String.valueOf(cachedFps);
            cachedPingStr = cachedPing + "ms";
            cachedServer  = mc.getCurrentServer() != null ? mc.getCurrentServer().ip
                          : mc.getSingleplayerServer() != null ? "singleplayer"
                          : "—";
        }
        int   fps      = cachedFps;
        int   ping     = cachedPing;
        float tps      = cachedTps;
        String server  = cachedServer;
        String timeStr = cachedTimeStr;

        String fpsStr  = cachedFpsStr;
        String tpsStr  = cachedTpsStr;
        String pingStr = cachedPingStr;

        int fpsColor  = fps  >= 90  ? 0xFF4AF068 : fps  >= 60  ? 0xFFFFB86C : 0xFFFF5F56;
        int tpsColor  = tps  >= 19f ? 0xFF4AF068 : tps  >= 16f ? 0xFFFFB86C : 0xFFFF5F56;
        int pingColor = ping <= 60 && ping > 0 ? 0xFF4AF068
                      : ping <= 120 ? 0xFFFFB86C : 0xFFFF5F56;
        int lblColor  = 0xFFD8D8D8;
        int srvColor  = 0xFFD8D8D8;

        String[] labels    = { "", "Time: ", "TPS: ", "FPS: ", "Ping: ", "Server: " };
        String[] values    = { System22.VERSION, timeStr, tpsStr, fpsStr, pingStr, server };
        int[]    valColors = { 0xFFFFFFFF, 0xFFFFFFFF, tpsColor, fpsColor, pingColor, srvColor };
        final int TIME_IDX = 1;

        int sidePad  = fullscreen ? 10 : 14;
        int leftPad  = px + sidePad;
        int rightPad = px + W - sidePad;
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
            }

            g.text(font, labels[i], itemX, sy, lblColor, false);
            g.text(font, values[i], itemX + font.width(labels[i]), sy, valColor, false);
        }
        g.disableScissor();
    }

    private void drawDots(GuiGraphicsExtractor g, int x1, int x2, int y, int color) {
        for (int x = x1; x < x2 - 1; x += 4)
            g.fill(x, y, x + 2, y + 1, color);
    }

    private int getPing() {
        long now = System.currentTimeMillis();
        if (now - lastPingRequestMs >= 2000L) {
            lastPingRequestMs = now;
            PingTracker.request();
        }
        int p = PingTracker.getCurrentPing();
        return Math.max(0, p);
    }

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
        String         q   = rawQ.toLowerCase(Locale.ROOT).trim();
        List<BodyItem> out = new ArrayList<>();
        if (!q.isEmpty()) {
            for (int t = 0; t < tabs.size(); t++) {
                for (Section sec : tabs.get(t).sections()) {
                    List<RowItem> hits = new ArrayList<>();
                    for (ToggleEntry e : sec.entries())
                        if (e.label().toLowerCase(Locale.ROOT).contains(q))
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

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        if (event.button() != 0) return super.mouseClicked(event, isDoubleClick);
        int mx = (int) event.x(), my = (int) event.y();

        int dy = py + TH / 2;
        if (my >= dy - 4 && my <= dy + 4) {
            if (mx >= px + 8  && mx <= px + 17) { onClose(); return true; }
            if (mx >= px + 22 && mx <= px + 31) { applyStandard();   return true; }
            if (mx >= px + 36 && mx <= px + 45) { applyFullscreen(); return true; }
        }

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

        if (my >= py && my < py + TH) {
            boolean onSearch = (mx >= sbX && mx < sbX + searchW() && my >= sbY && my < sbY + SBH);
            boolean onHud    = inBtn(mx, my, hudX(), HUD_W);
            boolean onSug    = inBtn(mx, my, sugX(), SUG_W);
            boolean onDots   = (mx >= px + 6 && mx <= px + 47 && my >= dy - 5 && my <= dy + 5);
            if (!onSearch && !onHud && !onSug && !onDots) {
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
                if (fullscreen) return true;
                dragOffX = mx - px;
                dragOffY = my - py;
                dragMode = DRAG_MOVE;
                return true;
            }
        }

        int tabBarY = py + TH;
        if (my >= tabBarY && my < tabBarY + TAB_H) {
            for (int i = 0; i < tabs.size(); i++) {
                if (mx >= tabXCache[i] && mx < tabXCache[i] + tabWCache[i]) {
                    if (i != activeTab) switchTab(i);
                    return true;
                }
            }
        }

        if (inBtn(mx, my, hudX(), HUD_W)) {
            Minecraft.getInstance().setScreen(new HudEditScreen(this));
            return true;
        }
        if (inBtn(mx, my, sugX(), SUG_W)) {
            Minecraft.getInstance().setScreen(new FeedbackScreen(this));
            return true;
        }

        if (my >= statusY && my < statusY + SB_H && mx >= timeHitX && mx < timeHitX2) {
            ampm = !ampm;
            DataStore.settings.timeFormatAmPm = ampm;
            DataStore.saveSettings();
            return true;
        }

        if (mx >= sbX && mx < sbX + searchW() && my >= sbY && my < sbY + SBH) {
            if (searchBox != null) { searchBox.setFocused(true); setFocused(searchBox); }
            return true;
        }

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
            if (newW < MIN_W) {
                if ((resizeEdges & E_L) != 0) newPx -= (MIN_W - newW);
                newW = MIN_W;
            }
            if (newH < MIN_H) {
                if ((resizeEdges & E_T) != 0) newPy -= (MIN_H - newH);
                newH = MIN_H;
            }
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
        if (mx < px - EDGE || mx > px + W + EDGE) return 0;
        if (my < py - EDGE || my > py + H + EDGE) return 0;
        int e = 0;
        if (mx <= px + CORNER) e |= E_L;
        if (mx >= px + W - CORNER) e |= E_R;
        if (my <= py + CORNER) e |= E_T;
        if (my >= py + H - CORNER) e |= E_B;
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
            scrollOffset  = Math.max(0, Math.min(maxScroll, scrollOffset - GuiUtil.scrollSteps(sy) * 16));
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
    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float delta) {
        g.fill(0, 0, width, height, 0x28000000);
    }

    private interface BodyItem {}
    private record SecItem(String name)                      implements BodyItem {}
    private record RowItem(ToggleEntry entry, int tabIdx)    implements BodyItem {}
    private record ToggleEntry(String label, BooleanSupplier get, Consumer<Boolean> set,
                               BooleanSupplier showWhen, int depth,
                               Runnable onClick, IntSupplier swatch) {}
    private record Section(String name, List<ToggleEntry> entries) {}
}
