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
    public boolean clockDisplay     = false;
    public boolean clock24Hour      = false;
    public boolean dungeonSplits    = false;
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

    public boolean dungeonBreaker          = false;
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

    public boolean m7BlockOverlay = false;

    public boolean hideAbsorption = false;
    public boolean hideXpBar      = false;

    public boolean oldMasterStar = false;
    public boolean oldGemstones = false;

    public boolean tacticalInsertionTimer = false;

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

    // Credit to Devonian (https://github.com/Synnerz/Devonian)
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

    public boolean firstInstall = false;
}
