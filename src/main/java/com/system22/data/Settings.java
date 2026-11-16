package com.system22.data;

import com.google.gson.annotations.SerializedName;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class Settings {

    public boolean clockDisplay     = false;
    public boolean clock24Hour      = false;
    public int clockColor          = 0xFFFFFFFF;

    public boolean actionbarParser     = false;
    public boolean abHideHealth        = false; public boolean abCustomHealth       = false;
    public boolean abHideDefense       = false; public boolean abCustomDefense      = false;
    public boolean abHideTrueDefense   = false; public boolean abCustomTrueDefense  = false;
    public boolean abHideMana          = false; public boolean abCustomMana         = false;
    public boolean abHideVitality      = false; public boolean abCustomVitality     = false;
    public boolean abHideManaUse       = false; public boolean abCustomManaUse      = false;
    public boolean abHideSkillXp       = false; public boolean abCustomSkillXp      = false;
    public boolean abHideTermLaser     = false; public boolean abCustomTermLaser    = false;
    public boolean abHideArmorStacks   = false; public boolean abCustomArmorStacks  = false;
    public boolean abHideRagAxe        = false; public boolean abCustomRagAxe       = false;
    public boolean abHideBits          = false; public boolean abCustomBits         = false;
    public boolean abHideSecrets       = false;

    public boolean hideXpBar      = false;
    public boolean hideAbsorption = false;
    public boolean hideMountHealth = false;

    public boolean compactTabList        = false;
    public boolean compactTabPlayerHeads = true;
    public int     compactTabMaxLines    = 22;

    public boolean easierWarps = false;
    public boolean easierCalls = false;

    public boolean petSwapTitle           = false;
    public float   petSwapTitleTime       = 1.0f;
    public boolean petSwapTitleUseRarity  = true;
    public int     petSwapTitleColor      = 0xFFFFFFFF;
    public boolean petSwapTitleSound      = false;
    public String  petSwapTitleSoundId    = "minecraft:block.note_block.bit";
    public float   petSwapTitleVolume     = 1.0f;
    public float   petSwapTitlePitch      = 1.0f;

    public boolean timerDisplay      = false;
    public String  timerPopupText    = "Timer Done";
    public float   timerPopupTime    = 2.0f;
    public int     timerColor        = 0xFFFFFFFF;
    public int     timerPopupColor   = 0xFFFFFFFF;
    public boolean timerPopupSound   = true;
    public String  timerPopupSoundId = "minecraft:entity.player.levelup";
    public float   timerPopupVolume  = 1.0f;
    public float   timerPopupPitch   = 1.0f;

    public boolean bestiaryHud             = false;
    public float   bestiaryHudTimeout      = 1.0f;
    public boolean bestiaryHudActiveOnly   = true;
    public boolean bestiaryHudResetOnWorld = false;

    public boolean oldMasterStar = false;
    public boolean oldGemstones = false;

    public boolean mapEnabled    = false;
    public boolean mapLegitMode  = false;
    public boolean mapInsightLegit = false;
    public int     mapBackgroundColor = 0x46000000;
    public float   mapBackgroundSize  = 5.0f;
    public int     mapBorderColor     = 0xFFFFFFFF;
    public int     mapBorderWidth     = 1;
    public String  mapImageSelection  = "";
    public int     mapImageAlpha      = 255;
    public float   mapTextScaling      = 0.45f;
    public boolean mapTextCenter       = true;
    public boolean mapUglyQuestionMarks = false;
    public int     mapPlayerHeadBackground     = 0xB2000000;
    public int     mapPlayerHeadOwnBackground  = 0xB2FF0000;
    public int     mapPlayerHeadBackgroundSize = 1;
    public boolean mapPlayerHeadDrawOwnLast    = false;
    public boolean mapPlayerUglyPointer        = false;
    public float   mapPlayerNamesScaling       = 0.75f;
    public int     mapPlayerNameColor          = 0xFF464646;
    public boolean mapRoomAdditionsPrince = false;
    public boolean mapRoomAdditionsMimic  = true;
    public boolean mapMimicOnInsight      = true;
    public float   mapDarkenMultiplier    = 0.4f;
    public int mapUnopenedRoomColor = 0xFF1E1E1E;
    public int mapBloodRoomColor    = 0xFFFF0000;
    public int mapNormalRoomColor   = 0xFF6B3A11;
    public int mapPuzzleRoomColor   = 0xFF750085;
    public int mapChampionRoomColor = 0xFFFEDF00;
    public int mapTrapRoomColor     = 0xFFD87F33;
    public int mapEntranceRoomColor = 0xFF148500;
    public int mapFairyRoomColor    = 0xFFF4138B;
    public int mapRareRoomColor     = 0xFFFFCB59;
    public int mapMimicRoomColor    = 0xFFBA4234;
    public float   mapDoorThickness       = 9.0f;
    public boolean mapDoorGay             = false;
    public int mapUnopenedDoorColor = 0xFF1E1E1E;
    public int mapBloodDoorColor    = 0xFFFF0000;
    public int mapWitherDoorColor   = 0xFF000000;
    public int mapNormalDoorColor   = 0xFF6B3A11;
    public int mapPuzzleDoorColor   = 0xFF750085;
    public int mapChampionDoorColor = 0xFFFEDF00;
    public int mapTrapDoorColor     = 0xFFD87F33;
    public int mapEntranceDoorColor = 0xFF148500;
    public int mapFairyDoorColor    = 0xFFF4138B;
    public int mapRareDoorColor     = 0xFFFFCB59;

    public Boolean mapInfoEnabled                 = null;
    public boolean mapInfoWords                   = false;
    public boolean mapInfoNoWords                 = false;
    public boolean mapInfoMapTied                 = false;
    public boolean mapScoreStandaloneHideInBoss   = true;
    public int     mapScorePaul                   = 0;
    public boolean mapScoreMaxBonusMissing        = false;
    public boolean mapScoreNeededInsteadOfMissing = false;
    public boolean mapInfoShowSecrets             = true;
    public boolean mapInfoShowScore               = true;
    public boolean mapInfoShowDeaths              = true;
    public boolean mapInfoShowMimic               = true;
    public boolean mapInfoShowPrince              = true;
    public boolean mapInfoShowBat                 = true;
    public boolean mapInfoShowCrypts              = true;

    public boolean doorEsp               = false;
    public boolean mapDoorEspNormal            = false;
    public int   mapDoorEsp              = 1;
    public float mapDoorEspWidth         = 5.0f;
    public int   mapDoorEspColor         = 0xFFFF0000;
    public int   mapDoorEspColorFilled   = 0x33FF0000;
    public int   mapDoorOpenableColor    = 0xFF00FF00;
    public int   mapDoorOpenableColorFilled = 0x3300FF00;
    public int   mapDoorFairyColor       = 0xFFF4138B;
    public int   mapDoorFairyColorFilled = 0x33F4138B;
    public float mapDoorEspNormalWidth         = 8.0f;
    public int   mapDoorEspNormalColor         = 0xFFFFFFFF;
    public int   mapDoorEspNormalColorFilled   = 0x00FFFFFF;

    public boolean mimicEsp             = false;
    public boolean mimicEspThroughWalls = true;
    public boolean mimicEspMob          = true;
    public boolean mimicEspOutline      = true;
    public int     mimicEspOutlineColor = 0xFFBA4234;
    public boolean mimicEspFill         = true;
    public int     mimicEspFillColor    = 0x55BA4234;
    public boolean mimicEspLine         = true;
    public int     mimicEspLineColor    = 0xFFFF0000;
    public boolean mimicEspMobLine      = true;

    public boolean secretDisplay     = false;
    public String  secretDisplayText = "<color><found>&f/&a<total>";
    public int     secretColorLow  = 0xFFAAAAAA;
    public int     secretColorMid  = 0xFFFFFF55;
    public int     secretColorFull = 0xFF55FF55;

    public boolean roomSecretsTimer          = false;
    public boolean roomSecretsAnnouncePbOnly = false;

    public boolean puzzleOverlay          = false;
    public boolean puzzleMapTied          = false;
    public int     puzzleMapAnchor        = 6;
    public boolean puzzleOverlayBeforeMort = false;
    public boolean puzzleOverlayAfterMort = false;
    public boolean puzzleUnloadOnBoss     = true;
    public boolean puzzleOverlayBossHold  = false;
    public boolean puzzleSolver         = false;
    public boolean blazeEnabled         = true;
    public boolean blazeSendComplete   = false;
    public String  blazeCompleteMessage = "Blaze Done!";
    public boolean blazeNoRender        = false;
    public int     blazeFirstWidthCount = 3;
    public float   blazeFirstWidth      = 0.5f;
    public float   blazeOtherWidth      = 0.5f;
    public boolean blazeShowLines       = true;
    public float   blazeLineWidth       = 5.0f;
    public int     blazeFirstColor      = 0xFF00FF00;
    public int     blazeSecondColor     = 0xFFFFA500;
    public int     blazeThirdColor      = 0xFFFF0000;
    public int     blazeOtherColor      = 0xFF000000;
    public boolean ticTacToeEnabled             = true;
    public boolean ticTacToeSendComplete        = false;
    public String  ticTacToeCompleteMessage     = "Tic Tac Toe Done!";
    public boolean ticTacToeBlockWrongClicks    = true;
    public boolean ticTacToeShowGuesses         = false;
    public int     ticTacToeCorrectColor        = 0xFF00FF00;
    public int     ticTacToeCorrectBgColor      = 0x7F00FF00;
    public int     ticTacToeGambleColor         = 0xFFFFC800;
    public int     ticTacToeGambleBgColor       = 0x7FFFC800;

    public boolean dungeonSplits    = false;
    public boolean splitsShowTotal    = true;
    public boolean splitsShowEst      = true;
    public boolean splitsAnnounceChat = false;
    public boolean splitsAnnouncePb   = false;
    public boolean splitsThornBowAnnounce   = false;
    public boolean splitsThornBowAnnouncePb = false;
    public boolean splitsAnnounceTotal = false;
    public boolean splitsAnnounceAllEnd = false;
    public boolean splitsOnlyActive   = false;
    public boolean splitsShowSecond   = true;
    public boolean splitsShowTermSections = true;
    public int     splitsTickType     = 0;
    public int     splitsTerminalMode = 0;
    public boolean splitsShowThornBows = true;
    public int     splitsThornBowMode  = 0;
    public int     splitsRealCompleted = 0xFF55FF55;
    public int     splitsRealOngoing   = 0xFFFFFF55;
    public int     splitsRealInactive  = 0xFF555555;
    public int     splitsTickCompleted = 0xFFAAAAAA;
    public int     splitsTickOngoing   = 0xFFFFAA00;
    public int     splitsTickInactive  = 0xFF555555;
    public boolean terminalSplits     = false;
    public boolean terminalSplitsShowEst = true;
    public int     terminalSplitsMode = 2;
    public boolean terminalSplitsAnnounce   = false;
    public boolean terminalSplitsAnnouncePb = false;
    public Map<String, Integer> splitsNameColors = new LinkedHashMap<>();
    public int     splitsPbColor       = 0xFFFFD700;
    public boolean bloodRushSplits     = false;
    public int     bloodRushHideAt     = 0;
    public boolean bloodRushChat       = true;
    public boolean bloodRushLegit      = true;
    public boolean bloodRushArcher     = true;
    public boolean bloodRushBerserk    = false;
    public boolean bloodRushHealer     = false;
    public boolean bloodRushMage       = true;
    public boolean bloodRushTank       = false;

    public boolean mapScoreMessages               = false;
    public boolean mapScore270MessageEnabled      = false;
    public String  mapScore270Message             = "270 Score";
    public boolean mapScore270Title               = false;
    public String  mapScore270TitleText           = "270 Score";
    public boolean mapScore270ClientEnabled       = false;
    public String  mapScore270ClientMessage       = "&f270 Score Reached! &b<time>";
    public boolean mapScore300MessageEnabled      = false;
    public String  mapScore300Message             = "300 Score";
    public boolean mapScore300Title               = false;
    public String  mapScore300TitleText           = "300 Score";
    public boolean mapScore300ClientEnabled       = false;
    public String  mapScore300ClientMessage       = "&f300 Score Reached! &b<time>";
    public boolean mapScoreTitleSound             = false;
    public String  mapScoreTitleSoundId           = "minecraft:entity.player.levelup";
    public float   mapScoreTitleVolume            = 1.0f;
    public float   mapScoreTitlePitch             = 1.0f;

    public boolean coreTimes = false;

    public boolean tracker            = false;
    public boolean trackerAutoSession = true;
    public int     trackerSessionIdleMins = 30;
    public int     trackerKeepDays    = 60;

    public boolean croesusTracker   = false;
    public int     croesusPriceMode = 0;

    public boolean potionTracker = false;

    public boolean autoKick = false;
    public Map<String, String> kickList = new LinkedHashMap<>();
    public Map<String, Long>   kickListAdded = new LinkedHashMap<>();
    public boolean autoKickClientMessage = true;
    public boolean autoKickClientReason  = true;
    public boolean autoKickPartyMessage  = false;
    public boolean autoKickSound         = false;
    public boolean autoKickSoundCustom   = false;
    public String  autoKickSoundId       = "minecraft:entity.villager.no";
    public float   autoKickSoundVolume   = 1.0f;
    public float   autoKickSoundPitch    = 1.0f;

    public boolean partyFinderJoinSound       = false;
    public String  partyFinderJoinSoundId     = "minecraft:block.note_block.pling";
    public float   partyFinderJoinSoundVolume = 1.0f;
    public float   partyFinderJoinSoundPitch  = 1.0f;
    public float   partyFinderJoinSoundDelay  = 2.0f;
    public boolean partyFinderFullPartySound       = false;
    public String  partyFinderFullPartySoundId     = "minecraft:entity.player.levelup";
    public float   partyFinderFullPartyVolume      = 1.0f;
    public float   partyFinderFullPartyPitch       = 1.0f;
    public int     partyFinderFullPartyRepeats     = 3;
    public float   partyFinderFullPartyRepeatDelay = 0.3f;
    public boolean partyFinderJoinMessage          = false;
    public String  partyFinderJoinMessageText      = "&b{name} &8| &f{runs} {class} {floor} Runs";
    public boolean partyFinderJoinMessageFresh     = true;
    public String  partyFinderJoinMessageFreshText = "&fNo runs tracked with &b{name}";
    public boolean partyFinderJoinMessageNote      = true;
    public boolean partyFinderJoinMessageTick      = false;
    public Map<String, List<String>> partyFinderJoinMessageStats = new LinkedHashMap<>();

    public boolean deathMessage            = false;
    public String  deathMessageText        = "";
    public boolean deathMessageExcludeOwn  = true;

    public boolean explosiveShot     = false;
    public boolean explosiveShotShowTotal = false;
    public boolean explosiveShotChat = false;
    public int explosiveShotColor  = 0xFFFFFFFF;

    public boolean stormDeathTime      = false;
    public boolean stormDeathTimeHud   = false;
    public int     stormDeathTimeColor = 0xFFFFFFFF;

    public boolean terminalTracker   = false;
    public String  terminalTrackerTerminalText        = "Terminal";
    public int     terminalTrackerTerminalColor       = 0xFF55FFFF;
    public String  terminalTrackerDeviceText          = "Device";
    public int     terminalTrackerDeviceColor         = 0xFFFFFFFF;
    public String  terminalTrackerLeverText           = "Lever";
    public int     terminalTrackerLeverColor          = 0xFFFF5555;
    public String  terminalTrackerGateText            = "Gate Destroyed";
    public int     terminalTrackerGateColor           = 0xFFFF5555;
    public String  terminalTrackerCountText           = "(<current>/<max>)";
    public int     terminalTrackerCountColor          = 0xFFFFFFFF;
    public boolean terminalTrackerCountProgressColors = true;
    public String  terminalTrackerBreakGateText       = "Break Gate";
    public int     terminalTrackerBreakGateColor      = 0xFFAA00AA;
    public String  terminalTrackerPhaseDoneText       = "Phase Done!";
    public int     terminalTrackerPhaseDoneColor      = 0xFF55FF55;
    public boolean terminalTrackerPhaseDoneSound      = true;
    public String  terminalTrackerPhaseDoneSoundId    = "minecraft:block.note_block.pling";
    public float   terminalTrackerPhaseDoneVolume     = 1.0f;
    public float   terminalTrackerPhaseDonePitch      = 2.0f;
    public String  terminalTrackerCoreText            = "Core Open!";
    public int     terminalTrackerCoreColor           = 0xFFAA00AA;
    public boolean terminalTrackerCoreSound           = true;
    public String  terminalTrackerCoreSoundId         = "minecraft:block.note_block.bit";
    public float   terminalTrackerCoreVolume          = 1.0f;
    public float   terminalTrackerCorePitch           = 1.0f;
    public int     terminalTrackerCoreRepeats         = 5;
    public float   terminalTrackerCoreRepeatDelay     = 0.1f;

    public boolean positionalAlerts      = false;
    public boolean positionalAlertsClass = false;
    public String  positionalAlertsSoundId         = "minecraft:block.note_block.pling";
    public int     positionalAlertsRepeats         = 3;
    public float   positionalAlertsRepeatDelay     = 0.1f;
    public float   positionalAlertsVolume          = 1.0f;
    public float   positionalAlertsPitch           = 1.0f;
    public boolean positionalAlertsSafeSound       = true;
    public String  positionalAlertsSafeSoundId     = "minecraft:block.note_block.bit";
    public int     positionalAlertsSafeRepeats     = 5;
    public float   positionalAlertsSafeRepeatDelay = 0.1f;
    public float   positionalAlertsSafeVolume      = 1.0f;
    public float   positionalAlertsSafePitch       = 1.0f;
    public List<String> positionalAlertsOff = new ArrayList<>();

    public boolean simonSaysPractice = false;
    public int ssSolverColor1 = 0x9900FF00;
    public int ssSolverColor2 = 0x99FF8000;
    public int ssSolverColor3 = 0x99FF0000;
    public boolean ssPracticeSolverSound      = true;
    public String  ssPracticeSolverSoundId    = "minecraft:entity.experience_orb.pickup";
    public float   ssPracticeSolverVolume     = 1.0f;
    public float   ssPracticeSolverPitch      = 1.0f;
    public boolean ssPracticeCompletionSound   = true;
    public String  ssPracticeCompletionSoundId = "minecraft:entity.experience_orb.pickup";
    public float   ssPracticeCompletionVolume  = 1.0f;
    public float   ssPracticeCompletionPitch   = 1.0f;
    public boolean simonSaysProgress     = false;
    public boolean ssProgressShowProgress  = true;
    public String  ssProgressProgressText  = "SS at <progress>/4";
    public int ssProgressProgressColor   = 0xFFFFFFFF;
    public boolean ssProgressShowCompleted = true;
    public String  ssProgressCompletedText = "SS Completed";
    public int ssProgressCompletedColor  = 0xFF55FF55;
    public boolean ssProgressShowReset     = true;
    public String  ssProgressResetText     = "SS RESET!";
    public int ssProgressResetColor      = 0xFFFF5555;
    public boolean simonSaysChatAnnounce = false;
    public boolean simon1Enabled         = false; public String simon1Message   = "SS 1/4";
    public boolean simon2Enabled         = false; public String simon2Message   = "SS 2/4";
    public boolean simon3Enabled         = false; public String simon3Message   = "SS 3/4";
    public boolean simon4Enabled         = true;  public String simon4Message   = "SS 4/4";
    public boolean simonBreakEnabled     = true;  public String simonBreakMessage = "SIMON SAYS RESET SIMON SAYS RESET SIMON SAYS RESET SIMON SAYS RESET SIMON SAYS RESET SIMON SAYS RESET SIMON SAYS RESET SIMON SAYS RESET SIMON SAYS RESET SIMON SAYS RESET SIMON SAYS RESET SIMON SAYS RESET SIMON SAYS RESET SIMON SAYS RESET";
    public boolean classMessage            = false;
    public String  classMessageText        = "";
    public int     classMessageKey         = -1;

    public boolean m7BlockOverlay = false;
    public String[] m7BlockIds = new String[9];

    public boolean chatCommands   = false;
    public boolean partyAllInvite    = false; public boolean privAllInvite    = false;
    public boolean partyDisband      = false; public boolean privDisband      = false;
    public boolean partyKick         = false; public boolean privKick         = false;
    public boolean partyInvite       = false; public boolean privInvite       = false;
    public boolean partyInstance     = false; public boolean privInstance     = false;
    public boolean partyTime         = false; public boolean privTime         = false;
    public boolean partyFps          = false; public boolean privFps          = false;
    public boolean partyTps          = false; public boolean privTps          = false;
    public boolean partyPing         = false; public boolean privPing         = false;
    public boolean partyPb           = false; public boolean privPb           = false;
    public boolean partyStats        = false; public boolean privStats        = false;
    public boolean partyCata         = false; public boolean privCata         = false;
    public boolean partyRtc          = false; public boolean privRtc          = false;
    public boolean partyRtca         = false; public boolean privRtca         = false;
    public boolean partyClassAverage = false; public boolean privClassAverage = false;
    public boolean partySecrets      = false; public boolean privSecrets      = false;
    public boolean partyMp           = false; public boolean privMp           = false;
    public boolean partyRuns         = false; public boolean privRuns         = false;
    public boolean partyGay          = false; public boolean privGay          = false;
    public boolean partyCookie       = false; public boolean privCookie       = false;
    public boolean partyRacism       = false; public boolean privRacism       = false;

    public boolean gyroWandOverlay = false;
    public boolean gyroWandShowCd  = true;
    public int     gyroWandColor      = 0x8055FF55;
    public int     gyroWandCdColor    = 0x80FF5555;
    public boolean gyroWandDepth   = true;
    public boolean gyroWandBlock      = true;
    public boolean gyroWandBlockDepth = false;
    public int     gyroWandBlockColor = 0x1A55FF55;
    public boolean gyroWandFillArea   = false;
    public float   gyroWandLineThick  = 0.1f;
    public float   gyroWandRingHeight = 0.1f;

    public boolean tacticalInsertionTimer = false;
    public boolean nowPlaying             = false;
    public boolean notchArt               = true;
    public boolean notchWave              = true;
    public boolean notchTitle             = true;
    public boolean notchLyrics            = true;
    public boolean notchClock             = true;
    public boolean notch24h               = false;
    public boolean notchDate              = true;
    public boolean notchFps               = true;
    public boolean notchTps               = true;
    public boolean notchPing              = true;
    public int     notchBossMode          = 0;
    public boolean notchTabHide           = true;
    public boolean notchExpand            = true;
    public boolean notchVolSlider         = true;
    public boolean notchPopups            = true;
    public int     notchVolStep           = 0;
    public boolean notchHidden            = false;
    public boolean notchTheme             = false;
    public float   notchLyricOffset       = 0f;
    public boolean notchCensor            = false;
    public boolean lavaColor               = false;
    public int     lavaColorValue          = 0xFF2234A8;
    public boolean waterColor              = false;
    public int     waterColorValue         = 0xFF2234A8;
    public boolean clearSwampWater         = false;
    public boolean classicPauseMenu        = true;

    public boolean screenImage          = false;
    public String  screenImageSelection = "";
    public int     screenImageAlpha     = 255;
    public boolean screenText           = false;
    public String  screenTextValue      = "";

    public boolean cosmeticName     = false;
    public String  cosmeticNameText = "";
    public boolean cosmeticNameGlobal = false;
    public boolean cosmeticNameShare  = false;
    public List<String> cosmeticNamePresets = new ArrayList<>();

    public boolean chatPeek = false;
    public boolean chatStacking = false;
    public boolean chatTabs = false;
    public boolean chatTabsCoop = false;
    public boolean ircChat = false;
    public boolean ircNameColorCustom = false;
    public int ircNameColor = 0xFF8BE9FD;
    public boolean ircSwearFilter = true;
    public boolean ircCommands = true;
    public boolean hideBossDialogue  = false;
    public boolean chatFilters = false;
    public boolean chatFiltersHideBlank = false;
    public boolean compactTreeMessages = false;

    public boolean pestTimer            = false;
    public int     pestTimerCooldown    = 300;
    public int     pestTimerWarning     = 30;
    public String  pestTimerText        = "Swap Loadouts! <time>";
    public int     pestTimerColor       = 0xFFFFFF55;
    public float   pestTimerTime        = 3.0f;
    public boolean pestTimerSound       = true;
    public String  pestTimerSoundId     = "minecraft:block.note_block.pling";
    public float   pestTimerVolume      = 1.0f;
    public float   pestTimerPitch       = 1.0f;
    public int     pestTimerRepeats     = 1;
    public float   pestTimerRepeatDelay = 0.5f;
    public boolean mouseLock          = false;
    public boolean mouseLockIndicator = true;
    public int     mouseLockColor     = 0xFFFF5555;

    public boolean composterTracker          = false;
    public int     composterRefillKey        = -1;
    public boolean composterReminder         = false;
    public String  composterReminderInterval = "5m";
    public boolean composterLoginReminder    = false;

    public boolean dungeonBreakerBlacklist = false;

    public boolean trapperEsp = false;
    public int trapperBoxColor      = 0x6600FF00;
    public int trapperLineColor     = 0xFF00FF00;
    public int trapperLastBoxColor  = 0x66FFFF00;
    public int trapperLastLineColor = 0xFFFFFF00;

    public boolean pestEsp = false;
    public boolean pestShowLine = true;
    public boolean pestShowBox  = true;
    public int   pestNearBoxColor  = 0x6600FF00;
    public int   pestNearLineColor = 0xFF00FF00;
    public int   pestBoxColor      = 0x66FF0000;
    public int   pestLineColor     = 0xFFFF0000;
    public float pestLineWidth     = 3f;

    public boolean customEsp = false;
    @SerializedName(value = "customEspMobs", alternate = {"customEspBoxMobs", "customEspLineMobs"})
    public List<String> customEspMobs = new ArrayList<>();
    public int     customEspMaxMobs  = 5;
    public int     customEspMaxLines = 3;
    public int     customEspRenderType = 0;
    public boolean customEspShowLine = true;
    public int customEspNearBoxColor  = 0x6600FF00;
    public int customEspNearOutlineColor = 0xFF00FF00;
    public int customEspNearLineColor = 0xFF00FF00;
    public int customEspBoxColor      = 0x66FFFFFF;
    public int customEspOutlineColor  = 0xFFFFFFFF;
    public int customEspLineColor     = 0xFFFFFFFF;

    public LegitSaved legitSaved;
    public boolean legitOff = false;
    public LegitPrev legitPrev;

    public boolean p3SimEnabled      = false;
    public boolean devMode = false;

    public int     activeTab      = 0;
    public boolean timeFormatAmPm = true;
    public boolean guiFullscreen  = false;
    public int     guiW           = -1;
    public int     guiH           = -1;
    public int     guiX           = -1;
    public int     guiY           = -1;
    public int     uiTheme        = 2;
    public int     uiAutoMode     = 0;
    public int     uiLightAt      = 14;
    public int     uiDarkAt       = 38;
    public int     uiGlass        = 0;
    public int     uiAccent       = 0;
    public int     uiIconSize     = 1;
    public int     trackerTab         = 0;
    public int     trackerFloorIdx    = 13;
    public int     trackerPartySize   = 5;
    public boolean trackerTickMode    = false;
    public boolean firstInstall = false;
    public boolean keysScancodes = true;

    public static final class LegitSaved {}

    public static final class LegitPrev {
        public boolean mapLegitMode;
        public boolean mapInsightLegit;
        public int     mapDoorEsp;
        public boolean mimicEspThroughWalls;
        public boolean trapperEsp;
        public boolean pestEsp;
        public boolean customEsp;
        public boolean dungeonBreakerBlacklist;
        public boolean mapRoomAdditionsMimic;
        public boolean mapMimicOnInsight;
        public boolean bloodRushLegit = true;
    }
}
