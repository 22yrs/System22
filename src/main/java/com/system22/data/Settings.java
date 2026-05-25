package com.system22.data;

import java.util.LinkedHashMap;
import java.util.Map;

public class Settings {

    public boolean composterTracker = true;
    public boolean puzzleOverlay          = true;
    public boolean puzzleOverlayAfterMort = false;
    public boolean clockDisplay     = true;
    public boolean clock24Hour      = false;
    public boolean dungeonSplits    = true;
    public boolean terminalTracker   = false;
    public boolean explosiveShot     = false;
    public boolean explosiveShotShowTotal = false;

    public int clockColor          = 0xFFFFFFFF;
    public int explosiveShotColor  = 0xFFFFFFFF;

    public boolean autoKick = false;
    public Map<String, String> kickList = new LinkedHashMap<>(); // uuid → cached name

    public boolean chatCommands   = false;
    public boolean partyCommands  = false; // party chat
    public boolean partyTime      = false; // !time / !clock
    public boolean partyInstance  = false; // !f0-!f7, !e, !m1-!m7, !t1-!t5
    public boolean partyAllInvite = false; // !ai / !allinv
    public boolean partyDisband   = false; // !disband / !d / !dis
    public boolean partyKick      = false; // !kick / !k / .kick / .k
    public boolean partyFps       = false; // !fps
    public boolean partyTps       = false; // !tps
    public boolean partyPing      = false; // !ping
    public boolean partyInvite    = false; // !inv <names>
    public boolean partyPb        = false; // !pb <ign> <floor>
    public boolean partyStats     = false; // !stats <ign>
    public boolean partyRtca     = false; // !rtca <target> / !rtca <ign> <target>
    public boolean partyCata     = false; // !cata / !c <ign>
    public boolean partyRtc      = false; // !rtc <level> / !rtc <ign> <level>
    public boolean partySecrets         = false; // !secrets / !s / !s/r <ign>
    public boolean partyMp             = false; // !mp <ign>
    public boolean partyClassAverage   = false; // !class / !classaverage / !ca / !cl <ign>
    public boolean partyRuns           = false; // !runs <floor> <ign>
    public boolean partyPrivateMessages = false; // reply to whispers

    public boolean cosmeticName     = false;
    public String  cosmeticNameText = "";

    public boolean devMode = false;

    public boolean dungeonBreaker          = false;
    public boolean dungeonBreakerBlacklist = false;

    public boolean simonSaysPractice = false;
    public int ssSolverColor1 = 0x9900FF00; // first  (active)
    public int ssSolverColor2 = 0x99FF8000; // second (one after)
    public int ssSolverColor3 = 0x99FF0000; // third  (slots 3, 4, 5)
    public boolean ssPracticeSolverSound      = true;
    public String  ssPracticeSolverSoundId    = "minecraft:entity.experience_orb.pickup";
    public float   ssPracticeSolverVolume     = 1.0f;
    public float   ssPracticeSolverPitch      = 1.0f;
    public boolean ssPracticeCompletionSound   = true;
    public String  ssPracticeCompletionSoundId = "minecraft:entity.experience_orb.pickup";
    public float   ssPracticeCompletionVolume  = 1.0f;
    public float   ssPracticeCompletionPitch   = 1.0f;

    public boolean simonSaysProgress     = false;
    public int ssProgressResetColor      = 0xFFFF5555; // "SS RESET!"
    public int ssProgressProgressColor   = 0xFFFFFFFF; // "SS at X/5"
    public int ssProgressCompletedColor  = 0xFF55FF55; // "SS Completed"

    public boolean simonSaysChatAnnounce = false; // master gate
    public boolean simon1Enabled         = false; public String simon1Message   = "SS 1/5";
    public boolean simon2Enabled         = false; public String simon2Message   = "SS 2/5";
    public boolean simon3Enabled         = false; public String simon3Message   = "SS 3/5";
    public boolean simon4Enabled         = false; public String simon4Message   = "SS 4/5";
    public boolean simon5Enabled         = false; public String simon5Message   = "SS Done!";
    public boolean simonBreakEnabled     = false; public String simonBreakMessage = "SS Broke!";

    public boolean coreTimes = false;

    public boolean petSwapTitle           = false;
    public float   petSwapTitleTime       = 1.0f;
    public boolean petSwapTitleUseRarity  = true; // when true, color comes from pet rarity
    public int     petSwapTitleColor      = 0xFFFFFFFF; // custom color when rarity off
    public boolean petSwapTitleSound      = false; // play sound
    public String  petSwapTitleSoundId    = "minecraft:block.note_block.bit";
    public float   petSwapTitleVolume     = 1.0f;
    public float   petSwapTitlePitch      = 1.0f;

    public boolean m7BlockOverlay = true;

    public boolean hideAbsorption = false;

    public boolean oldMasterStar = false;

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
    public int     terminalSplitsMode = 0; // 0=Entire Boss  1=Terminals Only  2=Terminals to End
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

    public int     activeTab      = 0;     // 0=General  1=Dungeon  2=F7/M7  3=Misc  (4=Dev when active)
    public boolean timeFormatAmPm = false;
    public boolean guiFullscreen  = false;
    public int     guiW           = -1;
    public int     guiH           = -1;
    public int     guiX           = -1;
    public int     guiY           = -1;
}
