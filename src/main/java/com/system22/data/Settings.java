package com.system22.data;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class Settings {

    public boolean composterTracker          = false;
    public boolean composterAutoDeposit      = false;
    public boolean composterReminder         = false;
    public String  composterReminderInterval = "5m";
    public boolean puzzleOverlay          = false;
    public boolean puzzleOverlayAfterMort = false;
    public boolean puzzleOverlayBeforeMort = false;
    public boolean puzzleOverlayBossHold  = false;
    public boolean clockDisplay     = false;
    public boolean clock24Hour      = false;
    public boolean dungeonSplits    = false;

    public boolean splitsShowTotal    = true;
    public boolean splitsShowEst      = true;
    public boolean splitsAnnounceChat = false;
    public boolean splitsOnlyActive   = false;
    public boolean splitsShowSecond   = true;
    public int     splitsTickType     = 0;
    public int     splitsTerminalMode = 0;
    public int     splitsRealCompleted = 0xFF55FF55;
    public int     splitsRealOngoing   = 0xFFFFFF55;
    public int     splitsRealInactive  = 0xFF555555;
    public int     splitsTickCompleted = 0xFFAAAAAA;
    public int     splitsTickOngoing   = 0xFFFFAA00;
    public int     splitsTickInactive  = 0xFF555555;
    public int     splitsPbColor       = 0xFFFFD700;
    public int     splitsLabelColor    = 0xFF55FFFF;
    public boolean terminalTracker   = false;
    public boolean explosiveShot     = false;
    public boolean explosiveShotShowTotal = false;

    public int clockColor          = 0xFFFFFFFF;
    public int explosiveShotColor  = 0xFFFFFFFF;

    public boolean autoKick = false;
    public Map<String, String> kickList = new LinkedHashMap<>();

    public boolean chatCommands   = false;
    public boolean partyCommands  = false;
    public boolean partyTime      = false;
    public boolean partyInstance  = false;
    public boolean partyAllInvite = false;
    public boolean partyDisband   = false;
    public boolean partyKick      = false;
    public boolean partyFps       = false;
    public boolean partyTps       = false;
    public boolean partyPing      = false;
    public boolean partyInvite    = false;
    public boolean partyPb        = false;
    public boolean partyStats     = false;
    public boolean partyRtca     = false;
    public boolean partyCata     = false;
    public boolean partyRtc      = false;
    public boolean partySecrets         = false;
    public boolean partyMp             = false;
    public boolean partyClassAverage   = false;
    public boolean partyRuns           = false;
    public boolean partyGay            = false;
    public boolean partyCookie         = false;
    public boolean partyRacism         = false;
    public boolean partyPrivateMessages = false;

    public boolean privTime         = false;
    public boolean privInstance     = false;
    public boolean privAllInvite    = false;
    public boolean privDisband      = false;
    public boolean privKick         = false;
    public boolean privFps          = false;
    public boolean privTps          = false;
    public boolean privPing         = false;
    public boolean privInvite       = false;
    public boolean privPb           = false;
    public boolean privStats        = false;
    public boolean privRtca         = false;
    public boolean privCata         = false;
    public boolean privRtc          = false;
    public boolean privSecrets      = false;
    public boolean privMp           = false;
    public boolean privClassAverage = false;
    public boolean privRuns         = false;
    public boolean privGay          = false;
    public boolean privCookie       = false;
    public boolean privRacism       = false;

    public boolean cosmeticName     = false;
    public String  cosmeticNameText = "";
    public List<String> cosmeticNamePresets = new ArrayList<>();

    public boolean devMode = false;

    public boolean dungeonBreakerBlacklist = false;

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
    public int ssProgressResetColor      = 0xFFFF5555;
    public int ssProgressProgressColor   = 0xFFFFFFFF;
    public int ssProgressCompletedColor  = 0xFF55FF55;
    public boolean ssProgressShowProgress  = true;
    public boolean ssProgressShowCompleted = true;
    public boolean ssProgressShowReset     = true;
    public String  ssProgressProgressText  = "SS at (n)/5";
    public String  ssProgressCompletedText = "SS Completed";
    public String  ssProgressResetText     = "SS RESET!";

    public boolean simonSaysChatAnnounce = false;
    public boolean simon1Enabled         = false; public String simon1Message   = "SS 1/5";
    public boolean simon2Enabled         = false; public String simon2Message   = "SS 2/5";
    public boolean simon3Enabled         = false; public String simon3Message   = "SS 3/5";
    public boolean simon4Enabled         = true;  public String simon4Message   = "SS 4/5";
    public boolean simon5Enabled         = true;  public String simon5Message   = "SS 5/5";
    public boolean simonBreakEnabled     = true;  public String simonBreakMessage = "SIMON SAYS RESET SIMON SAYS RESET SIMON SAYS RESET SIMON SAYS RESET SIMON SAYS RESET SIMON SAYS RESET SIMON SAYS RESET SIMON SAYS RESET SIMON SAYS RESET SIMON SAYS RESET SIMON SAYS RESET SIMON SAYS RESET SIMON SAYS RESET SIMON SAYS RESET";

    public boolean coreTimes = false;

    public boolean petSwapTitle           = false;
    public float   petSwapTitleTime       = 1.0f;
    public boolean petSwapTitleUseRarity  = true;
    public int     petSwapTitleColor      = 0xFFFFFFFF;
    public boolean petSwapTitleSound      = false;
    public String  petSwapTitleSoundId    = "minecraft:block.note_block.bit";
    public float   petSwapTitleVolume     = 1.0f;
    public float   petSwapTitlePitch      = 1.0f;

    public boolean partyFinderJoinSound       = false;
    public String  partyFinderJoinSoundId     = "minecraft:block.note_block.pling";
    public float   partyFinderJoinSoundVolume = 1.0f;
    public float   partyFinderJoinSoundPitch  = 1.0f;

    public boolean m7BlockOverlay = false;

    public boolean hideAbsorption = false;
    public boolean hideXpBar      = false;

    public boolean oldMasterStar = false;
    public boolean oldGemstones = false;

    public boolean tacticalInsertionTimer = false;

    public boolean secretDisplay     = false;
    public String  secretDisplayText = "<color><found>&f/&a<total>";
    public int     secretColorLow  = 0xFFAAAAAA;
    public int     secretColorMid  = 0xFFFFFF55;
    public int     secretColorFull = 0xFF55FF55;

    public boolean deathMessage            = false;
    public boolean deathMessageExcludeOwn  = true;
    public String  deathMessageText        = "";

    public boolean gyroWandOverlay = false;
    public boolean gyroWandShowCd  = true;
    public boolean gyroWandDepth   = true;

    public int     gyroWandColor      = 0x8055FF55;
    public int     gyroWandCdColor    = 0x80FF5555;
    public boolean gyroWandBlock      = true;
    public boolean gyroWandBlockDepth = false;
    public int     gyroWandBlockColor = 0x1A55FF55;
    public float   gyroWandLineThick  = 0.1f;
    public float   gyroWandRingHeight = 0.1f;
    public boolean gyroWandFillArea   = false;

    public boolean terminalSplits     = false;
    public int     terminalSplitsMode = 2;
    public boolean terminalSplitsShowEst = true;

    public boolean actionbarParser     = false;
    public boolean abHideHealth        = false; public boolean abCustomHealth       = false;
    public boolean abHideDefense       = false; public boolean abCustomDefense      = false;
    public boolean abHideTrueDefense   = false; public boolean abCustomTrueDefense  = false;
    public boolean abHideMana          = false; public boolean abCustomMana         = false;
    public boolean abHideManaUse       = false; public boolean abCustomManaUse      = false;
    public boolean abHideSkillXp       = false; public boolean abCustomSkillXp      = false;
    public boolean abHideSecrets       = false; public boolean abCustomSecrets      = false;
    public boolean abHideTermLaser     = false; public boolean abCustomTermLaser    = false;
    public boolean abHideArmorStacks   = false; public boolean abCustomArmorStacks  = false;
    public boolean abHideRagAxe        = false; public boolean abCustomRagAxe       = false;
    public boolean abHideBits          = false; public boolean abCustomBits         = false;

    public int     activeTab      = 0;
    public boolean timeFormatAmPm = true;
    public boolean guiFullscreen  = false;
    public int     guiW           = -1;
    public int     guiH           = -1;
    public int     guiX           = -1;
    public int     guiY           = -1;

    public boolean mapEnabled    = false;
    public boolean mapLegitMode  = false;
    public boolean mapInsightLegit = false;
    public int     mapBackgroundColor = 0x46000000;
    public float   mapBackgroundSize  = 5.0f;
    public String  mapImageSelection  = "";
    public int     mapImageAlpha      = 255;

    public int     mapScoreCalc                   = 0;
    public boolean mapInfoWords                   = false;
    public boolean mapInfoNoWords                 = false;
    public boolean mapInfoMapTied                 = false;
    public Boolean mapInfoEnabled                 = null;
    public boolean mapInfo                        = false;
    public boolean mapScoreStandaloneHideInBoss   = true;
    public boolean mapScoreMaxBonusMissing        = false;
    public boolean mapScoreNeededInsteadOfMissing = false;
    public int     mapScorePaul                   = 0;
    public boolean mapInfoShowSecrets             = true;
    public boolean mapInfoShowScore               = true;
    public boolean mapInfoShowDeaths              = true;
    public boolean mapInfoShowMimic               = true;
    public boolean mapInfoShowPrince              = true;
    public boolean mapInfoShowCrypts              = true;

    public boolean mapScoreMessages               = false;
    public String  mapScore270Message             = "270 Score";
    public boolean mapScore270MessageEnabled      = false;
    public String  mapScore270TitleText           = "270 Score";
    public boolean mapScore270Title               = false;
    public boolean mapScore270ClientEnabled       = false;
    public String  mapScore270ClientMessage       = "&f270 Score Reached! &b<time>";
    public String  mapScore300Message             = "300 Score";
    public boolean mapScore300MessageEnabled      = false;
    public String  mapScore300TitleText           = "300 Score";
    public boolean mapScore300Title               = false;
    public boolean mapScore300ClientEnabled       = false;
    public String  mapScore300ClientMessage       = "&f300 Score Reached! &b<time>";
    public boolean mapScoreTitleSound             = false;
    public String  mapScoreTitleSoundId           = "minecraft:entity.player.levelup";
    public float   mapScoreTitleVolume            = 1.0f;
    public float   mapScoreTitlePitch             = 1.0f;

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
    public float   mapDoorThickness       = 9.0f;
    public boolean mapDoorGay             = false;
    public float   mapDarkenMultiplier    = 0.4f;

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

    public boolean mapBloodRushInstaclear = false;

    public boolean doorEsp               = false;
    public int   mapDoorEsp              = 1;
    public float mapDoorEspWidth         = 5.0f;
    public int   mapDoorEspColor         = 0xFFFF0000;
    public int   mapDoorEspColorFilled   = 0x33FF0000;
    public int   mapDoorOpenableColor    = 0xFF00FF00;
    public int   mapDoorOpenableColorFilled = 0x3300FF00;
    public int   mapDoorFairyColor       = 0xFFF4138B;
    public int   mapDoorFairyColorFilled = 0x33F4138B;

    public boolean mapDebug  = false;
    public int     mapDebugX = 500;
    public int     mapDebugY = 500;

    public boolean firstInstall = false;
}
