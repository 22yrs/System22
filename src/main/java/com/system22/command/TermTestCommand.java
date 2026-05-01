package com.system22.command;

import com.mojang.brigadier.CommandDispatcher;
import com.system22.feature.dungeon.TerminalSplits;
import com.system22.feature.dungeon.TerminalTracker;
import com.system22.util.ChatUtil;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;

/**
 * /termtest — fires fake chat events to test the Terminal Splits HUD
 * without being in a real dungeon.
 *
 * Section structure (M7):
 *   S1 — 4 terms + 1 device + 2 levers = 7 total (gate)
 *   S2 — 5 terms + 1 device + 2 levers = 8 total (starts at 1/8 — mage pre-does device in S1 phase)
 *   S3 — 4 terms + 1 device + 2 levers = 7 total (gate)
 *   S4 — 4 terms + 1 device + 2 levers = 7 total (NO gate — Core opens)
 *
 * Typical flow:
 *   /termtest boss   → enter M7 + Maxor fires (boss timer starts)
 *   /termtest goldor → Goldor's entrance line (HUD shows, S1 clock starts)
 *   /termtest next   → complete S1 (7/7 → 1/8) and start S2
 *   /termtest next   → complete S2 (8/8 → 1/7) and start S3
 *   /termtest next   → complete S3 (7/7 → 1/7) and start S4
 *   /termtest core   → S4 finishes (7/7) + core opens (averages saved)
 *   /termtest reset  → hard reset
 */
public class TermTestCommand {

    private static final String FLOOR_ENTRY = "You entered MM  The Catacombs, Floor VII!";
    private static final String MAXOR  = "[BOSS] Maxor: WELL! WELL! WELL! LOOK WHO'S HERE!";
    // Goldor's entrance line → TerminalSplits: terminalPhaseStarted=true + S1 clock starts
    private static final String GOLDOR = "[BOSS] Goldor: Who dares trespass into my domain?";
    // Storm's death line → TerminalTracker only: inGoldorPhase=true
    // (TerminalSplits no longer needs this — it gates on terminalPhaseStarted/Goldor instead)
    private static final String STORM  = "[BOSS] Storm: I should have known that I stood no chance";
    private static final String CORE   = "The Core entrance is opening!";

    // Real section totals: S1=7  S2=8  S3=7  S4=7
    // Section-end messages: fire at max/max to close the section
    // Section-start messages: fire at 1/next-total to open the next (count drop = boundary)
    //   S2 starts at 1/8 — mage pre-completed the device in S1's phase
    //   S3/S4 start at 1/7
    private static final String[] SEC_END   = {
        "[MVP+] TestPlayer activated a terminal! (7/7)",  // end of S1
        "[MVP+] TestPlayer activated a terminal! (8/8)",  // end of S2
        "[MVP+] TestPlayer activated a terminal! (7/7)",  // end of S3
        "[MVP+] TestPlayer activated a terminal! (7/7)",  // end of S4 (before core)
    };
    private static final String[] SEC_START = {
        "[MVP+] TestPlayer activated a terminal! (1/8)",  // start of S2
        "[MVP+] TestPlayer activated a terminal! (1/7)",  // start of S3
        "[MVP+] TestPlayer activated a terminal! (1/7)",  // start of S4
    };
    // A mid-section terminal for /termtest term
    private static final String TERM_MID = "[MVP+] TestPlayer activated a terminal! (3/7)";

    /**
     * Which section we are currently simulating (0=S1, 1=S2, 2=S3, 3=S4).
     * Incremented by /termtest next; reset by /termtest boss/reset/unload.
     */
    private static int fakeSection = 0;

    public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        dispatcher.register(
            ClientCommandManager.literal("termtest")
                .executes(ctx -> { printHelp(); return 1; })

                // ── boss ───────────────────────────────────────────────────────
                .then(ClientCommandManager.literal("boss").executes(ctx -> {
                    fakeSection = 0;
                    fireAll(FLOOR_ENTRY, MAXOR);
                    ChatUtil.msg("§a[TermTest] §fM7 entry + Maxor fired — boss timer started.");
                    return 1;
                }))

                // ── goldor ─────────────────────────────────────────────────────
                // Fires Goldor's entrance line → HUD visible, S1 starts ticking.
                .then(ClientCommandManager.literal("goldor").executes(ctx -> {
                    fakeSection = 0;
                    TerminalSplits.onChatMessage(GOLDOR);
                    ChatUtil.msg("§a[TermTest] §fGoldor entry fired — HUD visible, S1 ticking.");
                    return 1;
                }))

                // ── storm ──────────────────────────────────────────────────────
                // Fires Storm's death line through TerminalTracker only.
                // Not required for TerminalSplits (which gates on Goldor/terminalPhaseStarted).
                .then(ClientCommandManager.literal("storm").executes(ctx -> {
                    TerminalTracker.onChatMessage(STORM);
                    ChatUtil.msg("§a[TermTest] §fStorm death fired — TerminalTracker gate open.");
                    return 1;
                }))

                // ── term ───────────────────────────────────────────────────────
                // Fires a mid-section terminal to populate S1 progress.
                .then(ClientCommandManager.literal("term").executes(ctx -> {
                    TerminalSplits.onChatMessage(TERM_MID);
                    ChatUtil.msg("§a[TermTest] §fTerminal (3/7) fired into current section.");
                    return 1;
                }))

                // ── next ───────────────────────────────────────────────────────
                // Completes the current section (fires max/max) then starts the next
                // (fires 1/next-total — count drop triggers section boundary).
                // Uses real section totals: S1=7, S2=8, S3=7, S4=7.
                .then(ClientCommandManager.literal("next").executes(ctx -> {
                    if (fakeSection >= 3) {
                        ChatUtil.msg("§c[TermTest] §fAlready on S4 — use /termtest core to finish.");
                        return 1;
                    }
                    String endMsg   = SEC_END[fakeSection];
                    String startMsg = SEC_START[fakeSection];
                    TerminalSplits.onChatMessage(endMsg);   // close current section
                    TerminalSplits.onChatMessage(startMsg); // open next (count drop = boundary)
                    fakeSection++;
                    ChatUtil.msg("§a[TermTest] §fS" + fakeSection + " → S" + (fakeSection + 1)
                            + " §7(" + endMsg.replaceAll(".*\\((\\d+/\\d+)\\).*", "$1")
                            + " → " + startMsg.replaceAll(".*\\((\\d+/\\d+)\\).*", "$1") + ")");
                    return 1;
                }))

                // ── gate ───────────────────────────────────────────────────────
                // Fires the gate-destroyed subtitle into the current section.
                .then(ClientCommandManager.literal("gate").executes(ctx -> {
                    TerminalSplits.onSubtitle("The gate has been destroyed");
                    ChatUtil.msg("§a[TermTest] §fGate subtitle fired into S" + (fakeSection + 1) + ".");
                    return 1;
                }))

                // ── core ───────────────────────────────────────────────────────
                .then(ClientCommandManager.literal("core").executes(ctx -> {
                    TerminalSplits.onChatMessage(SEC_END[3]); // finish S4 (7/7)
                    TerminalSplits.onChatMessage(CORE);
                    ChatUtil.msg("§a[TermTest] §fCore opening fired — run complete, averages saved.");
                    return 1;
                }))

                // ── unload / reset ─────────────────────────────────────────────
                .then(ClientCommandManager.literal("unload").executes(ctx -> {
                    TerminalSplits.onWorldLoad();
                    TerminalTracker.onWorldLoad();
                    fakeSection = 0;
                    ChatUtil.msg("§a[TermTest] §fWorld unload simulated — all state reset.");
                    return 1;
                }))
                .then(ClientCommandManager.literal("reset").executes(ctx -> {
                    TerminalSplits.onWorldLoad();
                    TerminalTracker.onWorldLoad();
                    fakeSection = 0;
                    ChatUtil.msg("§a[TermTest] §fFull reset (TerminalSplits + TerminalTracker).");
                    return 1;
                }))

                // ── debug ──────────────────────────────────────────────────────
                .then(ClientCommandManager.literal("debug").executes(ctx -> {
                    TerminalSplits.DEBUG = !TerminalSplits.DEBUG;
                    ChatUtil.msg("§a[TermTest] §fDebug messages: "
                            + (TerminalSplits.DEBUG ? "§aON" : "§cOFF"));
                    return 1;
                }))

                // ── sim ────────────────────────────────────────────────────────
                // Quick-starts through boss + Goldor so S1 is already ticking.
                // Then use /termtest next × 3 and /termtest core to finish.
                .then(ClientCommandManager.literal("sim").executes(ctx -> {
                    fakeSection = 0;
                    fireAll(FLOOR_ENTRY, MAXOR);
                    TerminalSplits.onChatMessage(GOLDOR); // terminalPhaseStarted=true, S1 starts
                    TerminalTracker.onChatMessage(STORM);  // inGoldorPhase=true (TerminalTracker)
                    ChatUtil.msg("§a[TermTest] §fSim: boss + Goldor + Storm — S1 ticking.");
                    ChatUtil.msg("§7Use §e/termtest next §7× 3 then §e/termtest core §7to finish.");
                    return 1;
                }))
        );
    }

    private static void fireAll(String... msgs) {
        for (String m : msgs) TerminalSplits.onChatMessage(m);
    }

    private static void printHelp() {
        ChatUtil.msg("§e[TermTest] §fSubcommands:");
        ChatUtil.msg("  §7boss§f    — M7 entry + Maxor");
        ChatUtil.msg("  §7goldor§f  — Goldor entry → HUD shows, S1 clock starts");
        ChatUtil.msg("  §7storm§f   — Storm death (TerminalTracker gate — optional for splits)");
        ChatUtil.msg("  §7term§f    — mid-section terminal (3/7) into current section");
        ChatUtil.msg("  §7next§f    — complete section + start next  (S1→S2, S2→S3, S3→S4)");
        ChatUtil.msg("  §7gate§f    — fire gate-destroyed subtitle into current section");
        ChatUtil.msg("  §7core§f    — S4 finishes (7/7) + core opens, ends run");
        ChatUtil.msg("  §7sim§f     — quick start (boss+goldor+storm in one shot)");
        ChatUtil.msg("  §7unload§f  — simulate world load / reset");
        ChatUtil.msg("  §7reset§f   — same as unload");
        ChatUtil.msg("  §7debug§f   — toggle debug chat messages (currently: "
                + (TerminalSplits.DEBUG ? "§aON§f" : "§cOFF§f") + ")");
    }
}
