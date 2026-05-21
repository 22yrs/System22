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

    // ── Placeholder toggles — General ──────────────────────────────────────
    public boolean ph_gen_a3 = false;  // Core
    public boolean ph_gen_b1 = false;  // Misc
    public boolean ph_gen_b2 = false;
    public boolean ph_gen_b3 = false;
    public boolean ph_gen_c1 = false;  // Other
    public boolean ph_gen_c2 = false;
    public boolean ph_gen_c3 = false;

    // ── Placeholder toggles — Dungeon ──────────────────────────────────────
    public boolean ph_dng_a3 = false;  // Puzzle Overlays
    public boolean ph_dng_b1 = false;  // Dungeon HUD
    public boolean ph_dng_b2 = false;
    public boolean ph_dng_b3 = false;
    public boolean ph_dng_c1 = false;  // Combat
    public boolean ph_dng_c2 = false;
    public boolean ph_dng_c3 = false;

    // ── Placeholder toggles — Placeholder tab ─────────────────────────────
    public boolean ph_plc_a1 = false;  // Section A
    public boolean ph_plc_a2 = false;
    public boolean ph_plc_a3 = false;
    public boolean ph_plc_b1 = false;  // Section B
    public boolean ph_plc_b2 = false;
    public boolean ph_plc_b3 = false;
    public boolean ph_plc_c1 = false;  // Section C
    public boolean ph_plc_c2 = false;
    public boolean ph_plc_c3 = false;

    // ── Placeholder toggles — Misc ─────────────────────────────────────────
    public boolean ph_misc_a1 = false;  // Rendering
    public boolean ph_misc_a2 = false;
    public boolean ph_misc_a3 = false;
    public boolean ph_misc_b1 = false;  // Visual
    public boolean ph_misc_b2 = false;
    public boolean ph_misc_b3 = false;
    public boolean ph_misc_c1 = false;  // Audio
    public boolean ph_misc_c2 = false;
    public boolean ph_misc_c3 = false;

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
    public String  hypixelApiKey  = "";    // auto-captured from /api new response

    // ── Developer ──────────────────────────────────────────────────────────
    public boolean devMode = false;        // persists across relogs, UUID-gated at runtime

    // ── Dungeon Breaker (dev only) ─────────────────────────────────────────
    public boolean dungeonBreaker          = false; // removes attack miss cooldown for instant re-swing
    public boolean dungeonBreakerBlacklist = false; // skip common non-secret blocks

    // ── Terminal Splits ────────────────────────────────────────────────────
    public boolean simonSaysProgress     = false; // SS at X/5 HUD overlay (hidden when in range)

    // ── Simon Says chat announce (dev only) ────────────────────────────────
    public boolean simonSaysChatAnnounce = false; // master gate
    public boolean simon1Enabled         = false; public String simon1Message   = "SS 1/5";
    public boolean simon2Enabled         = false; public String simon2Message   = "SS 2/5";
    public boolean simon3Enabled         = false; public String simon3Message   = "SS 3/5";
    public boolean simon4Enabled         = false; public String simon4Message   = "SS 4/5";
    public boolean simon5Enabled         = false; public String simon5Message   = "SS Done!";
    public boolean simonBreakEnabled     = false; public String simonBreakMessage = "SS Broke!";

    // ── Core Times ─────────────────────────────────────────────────────────
    public boolean coreTimes = false; // P3 core entry timer (local chat only)

    public boolean terminalSplits     = false; // master on/off
    public int     terminalSplitsMode = 0;     // 0=Entire Boss  1=Terminals Only  2=Terminals to End

    // ── GUI state ──────────────────────────────────────────────────────────
    public int     activeTab      = 0;     // 0=General  1=Dungeon  2=Placeholder  3=Misc
    public boolean timeFormatAmPm = false; // status bar clock format (false = 24h)
    public boolean guiFullscreen  = false; // settings panel fullscreen mode
    public int     guiW           = -1;
    public int     guiH           = -1;
    public int     guiX           = -1;
    public int     guiY           = -1;
}
