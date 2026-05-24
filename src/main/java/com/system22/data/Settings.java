package com.system22.data;

import java.util.LinkedHashMap;
import java.util.Map;

public class Settings {

    // ── Real features ──────────────────────────────────────────────────────
    public boolean composterTracker = true;
    public boolean puzzleOverlay          = true;
    public boolean puzzleOverlayAfterMort = false;
    public boolean clockDisplay     = true;
    public boolean clock24Hour      = false;
    public boolean dungeonSplits    = true;
    public boolean terminalTracker   = false;
    public boolean explosiveShot     = false;
    public boolean explosiveShotShowTotal = false;

    // ── HUD colors (ARGB, alpha = opacity) ────────────────────────────────
    public int clockColor          = 0xFFFFFFFF;
    public int explosiveShotColor  = 0xFFFFFFFF;

    // ── Auto Kick ──────────────────────────────────────────────────────────
    public boolean autoKick = false;
    public Map<String, String> kickList = new LinkedHashMap<>(); // uuid → cached name

    // ── Chat Commands — Misc tab ──────────────────────────────────────────
    public boolean chatCommands   = false; // top-level master gate
    public boolean partyCommands  = false; // party chat sub-toggle
    public boolean partyTime      = false; // !time / !clock
    public boolean partyInstance  = false; // !f0-!f7, !e, !m1-!m7, !t1-!t5
    public boolean partyAllInvite = false; // !ai / !allinv
    public boolean partyDisband   = false; // !disband / !d / !dis
    public boolean partyKick      = false; // !kick / !k / .kick / .k  (force-on when autoKick is on)
    public boolean partyFps       = false; // !fps
    public boolean partyTps       = false; // !tps
    public boolean partyPing      = false; // !ping
    public boolean partyInvite    = false; // !inv <names>
    public boolean partyPb        = false; // !pb [ign] [floor]
    public boolean partyStats     = false; // !stats [ign]
    public boolean partyRtca     = false; // !rtca [target] / !rtca <ign> [target]
    public boolean partyCata     = false; // !cata / !c [ign]
    public boolean partyRtc      = false; // !rtc <level> / !rtc <ign> <level>
    public boolean partySecrets         = false; // !secrets / !s / !s/r [ign]
    public boolean partyMp             = false; // !mp [ign]
    public boolean partyClassAverage   = false; // !class / !classaverage / !ca / !cl [ign]
    public boolean partyRuns           = false; // !runs [floor] [ign]
    public boolean partyPrivateMessages = false; // reply to whispers

    // ── Cosmetic Name (self-only, UUID-gated) ─────────────────────────────
    public boolean cosmeticName     = false;
    public String  cosmeticNameText = ""; // raw text, & color codes

    // ── Developer ──────────────────────────────────────────────────────────
    public boolean devMode = false;        // persists across relogs, UUID-gated at runtime

    // ── Dungeon Breaker (dev only) ─────────────────────────────────────────
    public boolean dungeonBreaker          = false; // removes attack miss cooldown for instant re-swing
    public boolean dungeonBreakerBlacklist = false; // skip common non-secret blocks

    // ── Simon Says Practice (dev only) ────────────────────────────────────
    // Master gate for the practice feature + its color subcategories.
    public boolean simonSaysPractice = false;
    public int ssSolverColor1 = 0x9900FF00; // first  (active)        — default green
    public int ssSolverColor2 = 0x99FF8000; // second (one after)     — default orange
    public int ssSolverColor3 = 0x99FF0000; // third  (slots 3, 4, 5) — default red
    // Solver sound (plays on correct click)
    public boolean ssPracticeSolverSound      = true;
    public String  ssPracticeSolverSoundId    = "minecraft:entity.experience_orb.pickup";
    public float   ssPracticeSolverVolume     = 1.0f;
    public float   ssPracticeSolverPitch      = 1.0f;
    // Completion sound (plays on 5/5 finish)
    public boolean ssPracticeCompletionSound   = true;
    public String  ssPracticeCompletionSoundId = "minecraft:entity.experience_orb.pickup";
    public float   ssPracticeCompletionVolume  = 1.0f;
    public float   ssPracticeCompletionPitch   = 1.0f;

    // ── Terminal Splits ────────────────────────────────────────────────────
    public boolean simonSaysProgress     = false; // SS at X/5 HUD overlay (hidden when in range)
    public int ssProgressResetColor      = 0xFFFF5555; // "SS RESET!"
    public int ssProgressProgressColor   = 0xFFFFFFFF; // "SS at X/5"
    public int ssProgressCompletedColor  = 0xFF55FF55; // "SS Completed"

    // ── Simon Says chat announce ───────────────────────────────────────────
    public boolean simonSaysChatAnnounce = false; // master gate
    public boolean simon1Enabled         = false; public String simon1Message   = "SS 1/5";
    public boolean simon2Enabled         = false; public String simon2Message   = "SS 2/5";
    public boolean simon3Enabled         = false; public String simon3Message   = "SS 3/5";
    public boolean simon4Enabled         = false; public String simon4Message   = "SS 4/5";
    public boolean simon5Enabled         = false; public String simon5Message   = "SS Done!";
    public boolean simonBreakEnabled     = false; public String simonBreakMessage = "SS Broke!";

    // ── Core Times ─────────────────────────────────────────────────────────
    public boolean coreTimes = false; // P3 core entry timer (local chat only)

    // ── Pet Swap Title ─────────────────────────────────────────────────────
    public boolean petSwapTitle           = false;
    public float   petSwapTitleTime       = 1.0f;   // seconds, 0.1–2.0 step 0.1
    public boolean petSwapTitleUseRarity  = true;   // when true, color comes from pet rarity
    public int     petSwapTitleColor      = 0xFFFFFFFF; // custom color when rarity off
    public boolean petSwapTitleSound      = false;      // play sound on pet swap
    public String  petSwapTitleSoundId    = "minecraft:block.note_block.bit";
    public float   petSwapTitleVolume     = 1.0f;       // 0.0–1.0
    public float   petSwapTitlePitch      = 1.0f;       // 0.0–1.0

    // ── M7 Block Overlay ──────────────────────────────────────────────────
    public boolean m7BlockOverlay = true;

    // ── Hide Absorption Hearts ────────────────────────────────────────────
    public boolean hideAbsorption = false;

    // ── Old Master Star ───────────────────────────────────────────────────
    public boolean oldMasterStar = false;

    // ── Tactical Insertion Timer ──────────────────────────────────────────
    public boolean tacticalInsertionTimer = false;

    // ── Custom Death Message ──────────────────────────────────────────────
    public boolean deathMessage            = false;
    public boolean deathMessageExcludeOwn  = true;
    public String  deathMessageText        = "";

    // ── Gyrokinetic Wand Overlay ──────────────────────────────────────────
    public boolean gyroWandOverlay = false;
    public boolean gyroWandShowCd  = true;
    public boolean gyroWandDepth   = true;
    // gyroWandColor doubles as "Gyro Range Color" (when Show Cooldown OFF)
    // and "Active Gyro Range Color" (when Show Cooldown ON). Default green.
    public int     gyroWandColor      = 0x8055FF55; // green ~50%
    public int     gyroWandCdColor    = 0x80FF5555; // red ~50%
    public boolean gyroWandBlock      = true;
    public boolean gyroWandBlockDepth = false;       // off = ESP cube, on = flat decal on face
    public int     gyroWandBlockColor = 0x1A55FF55;  // green @ 10% alpha
    public float   gyroWandLineThick  = 0.1f;        // slider step 1/10 = 0.1 blocks
    public float   gyroWandRingHeight = 0.1f;        // slider step 1/10 = 0.1 blocks tall
    public boolean gyroWandFillArea   = false;

    public boolean terminalSplits     = false; // master on/off
    public int     terminalSplitsMode = 0;     // 0=Entire Boss  1=Terminals Only  2=Terminals to End
    public boolean terminalSplitsShowEst = true; // show "Est Time" row

    // ── Actionbar Parser ──────────────────────────────────────────────────
    // Credit to Devonian (https://github.com/Synnerz/Devonian)
    public boolean actionbarParser     = false; // master gate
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

    // ── GUI state ──────────────────────────────────────────────────────────
    public int     activeTab      = 0;     // 0=General  1=Dungeon  2=F7/M7  3=Misc  (4=Dev when active)
    public boolean timeFormatAmPm = false; // status bar clock format (false = 24h)
    public boolean guiFullscreen  = false; // settings panel fullscreen mode
    public int     guiW           = -1;
    public int     guiH           = -1;
    public int     guiX           = -1;
    public int     guiY           = -1;
}
