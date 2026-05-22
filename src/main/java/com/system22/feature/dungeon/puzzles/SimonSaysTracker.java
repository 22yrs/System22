package com.system22.feature.dungeon.puzzles;

import com.system22.data.DataStore;
import com.system22.feature.dungeon.splits.TerminalSplits;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * F7/M7 Simon Says tracker.
 *
 * Round = size of a running "solution" list of revealed lantern positions.
 * Grows as new lanterns light up; clears between rounds when the button
 * grid disappears.
 *
 * Skip handling: on the first button-appear after a reset, applies a
 * keep-table {0→0, 1→1, 2-3→2, 4-6→3, 7-9→4, 10+→5} to translate
 * pre-revealed lanterns into actual clicks-to-make.
 *
 * Break detection: wall non-obsidian = alive (12-tick debounce). Once
 * wall is fully obsidian, debounce expires, and all grid buttons are
 * AIR → reset. Suppressed if a "completed a device! (X/7)" chat fired
 * while at 5/5 (clean finish vs. fail).
 */
public class SimonSaysTracker {

    // World-space coords
    private static final int WALL_X = 111;
    private static final int BTN_X  = 110;
    private static final int GRID_Y_MIN = 120, GRID_Y_MAX = 123;
    private static final int GRID_Z_MIN = 92,  GRID_Z_MAX = 95;

    // SS room bounding box (used to gate chat output to the player doing SS)
    private static final double RANGE_MIN_X = 106.7, RANGE_MAX_X = 110.7;
    private static final double RANGE_MIN_Y = 119.0, RANGE_MAX_Y = 124.0;
    private static final double RANGE_MIN_Z = 92.7,  RANGE_MAX_Z = 95.3;

    private static final int BREAK_DEBOUNCE_TICKS = 12;

    private static final Pattern DEVICE_COMPLETE = Pattern.compile(
            "completed a device.*\\(\\d+/\\d+\\)", Pattern.CASE_INSENSITIVE);

    private static final List<BlockPos> solution = new ArrayList<>();
    private static int     solutionTotal         = 0;
    private static int     breakTicks            = 0;
    private static boolean canBreak              = false;
    private static boolean lastHadButtons        = false;
    private static boolean firstAppearAfterReset = true;
    private static boolean suppressNextBreak     = false;

    private static boolean resetDisplayActive    = false;
    private static boolean completedDisplayActive = false;
    private static boolean lastInPhase1          = false;

    public static int     getSolutionTotal() { return solutionTotal; }
    public static boolean isResetDisplayActive() { return resetDisplayActive; }
    public static boolean isCompletedDisplayActive() { return completedDisplayActive; }

    public static boolean isPlayerInSSRange() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return false;
        double x = mc.player.getX(), y = mc.player.getY(), z = mc.player.getZ();
        return x >= RANGE_MIN_X && x <= RANGE_MAX_X
            && y >= RANGE_MIN_Y && y <= RANGE_MAX_Y
            && z >= RANGE_MIN_Z && z <= RANGE_MAX_Z;
    }

    public static void register() {
        ClientTickEvents.START_CLIENT_TICK.register(SimonSaysTracker::tick);
    }

    public static void onDisconnect() { onWorldLoad(); }

    public static void onWorldLoad() {
        resetState();
        resetDisplayActive = false;
        completedDisplayActive = false;
        lastInPhase1 = false;
    }

    public static void onChatMessage(String msg) {
        if (!DEVICE_COMPLETE.matcher(msg).find()) return;
        // SS was completed by *someone* — suppress the local reset detector
        // either way (the wall fills back in after a finish, not just a fail).
        // Only treat this device-complete as the SS finish if SS itself was at 5/5.
        // Otherwise it's a terminal/lever completion and must not trigger our GUI.
        if (solutionTotal < 5) return;
        suppressNextBreak = true;
        resetDisplayActive = false;
        // Doer is determined by position only: block scans run regardless of
        // who's at the puzzle, so solutionTotal can hit 5 from a teammate.
        if (isPlayerInSSRange()) {
            completedDisplayActive = false;
        } else {
            completedDisplayActive = true;
        }
    }

    public static void onSubtitle(String text) {
        // Phase 1 ends on gate destroyed — clear the completed display.
        if (text.contains("The gate has been destroyed")) {
            completedDisplayActive = false;
        }
    }

    private static void tick(Minecraft mc) {
        if (mc.level == null) return;
        boolean inPhase1 = TerminalSplits.isInPhase1();
        // Phase-1 exit edge — clear tracker state so a re-entry starts fresh.
        if (lastInPhase1 && !inPhase1) {
            resetState();
            completedDisplayActive = false;
        }
        lastInPhase1 = inPhase1;
        if (!inPhase1) return;
        if (!mc.level.getChunkSource().hasChunk(WALL_X >> 4, GRID_Z_MIN >> 4)) return;

        // Grow solution list as new lantern positions light up.
        for (int y = GRID_Y_MIN; y <= GRID_Y_MAX; y++) {
            for (int z = GRID_Z_MIN; z <= GRID_Z_MAX; z++) {
                BlockPos pos = new BlockPos(WALL_X, y, z);
                if (mc.level.getBlockState(pos).getBlock() != Blocks.SEA_LANTERN) continue;
                if (!solution.contains(pos)) solution.add(pos);
            }
        }

        // Update round on the button-grid appearance edge.
        boolean hasButtons = !allButtonsAir(mc);
        if (hasButtons && !lastHadButtons) {
            if (firstAppearAfterReset) {
                trimToKept(solution);
                firstAppearAfterReset = false;
            }
            int newRound = Math.min(5, solution.size());
            if (newRound != solutionTotal && newRound > 0) {
                solutionTotal = newRound;
                resetDisplayActive = false;
                completedDisplayActive = false;
                announceRound(mc, newRound);
            }
        } else if (!hasButtons && lastHadButtons) {
            solution.clear();
        }
        lastHadButtons = hasButtons;

        // Break detection. Use lanterns (not "non-obsidian") to mark active state
        // so a player punching wall obsidian (1-tick air flicker) doesn't arm canBreak.
        if (wallHasLantern(mc)) {
            breakTicks = BREAK_DEBOUNCE_TICKS;
            canBreak   = true;
            return;
        }
        if (breakTicks > 0) { breakTicks--; return; }
        if (!canBreak) return;
        if (hasButtons) return;

        boolean suppressed = suppressNextBreak;
        if (!suppressed) fireBreak(mc);
        boolean wasMidPuzzle = solutionTotal > 0;
        resetState();
        if (wasMidPuzzle && !suppressed) resetDisplayActive = true;
    }

    private static int keepFor(int size) {
        if (size <= 0) return 0;
        if (size == 1) return 1;
        if (size <= 3) return 2;
        if (size <= 6) return 3;
        if (size <= 9) return 4;
        return 5;
    }

    private static void trimToKept(List<BlockPos> list) {
        int kept = keepFor(list.size());
        while (list.size() > kept) list.remove(0);
    }

    private static void announceRound(Minecraft mc, int round) {
        if (!DataStore.settings.simonSaysChatAnnounce) return;
        if (!isPlayerInSSRange()) return;

        boolean enabled = switch (round) {
            case 1 -> DataStore.settings.simon1Enabled;
            case 2 -> DataStore.settings.simon2Enabled;
            case 3 -> DataStore.settings.simon3Enabled;
            case 4 -> DataStore.settings.simon4Enabled;
            case 5 -> DataStore.settings.simon5Enabled;
            default -> false;
        };
        if (!enabled) return;

        String message = switch (round) {
            case 1 -> DataStore.settings.simon1Message;
            case 2 -> DataStore.settings.simon2Message;
            case 3 -> DataStore.settings.simon3Message;
            case 4 -> DataStore.settings.simon4Message;
            case 5 -> DataStore.settings.simon5Message;
            default -> "";
        };
        sendPartyChat(mc, message);
    }

    private static void fireBreak(Minecraft mc) {
        if (!DataStore.settings.simonSaysChatAnnounce) return;
        if (!isPlayerInSSRange()) return;
        if (!DataStore.settings.simonBreakEnabled) return;
        sendPartyChat(mc, DataStore.settings.simonBreakMessage);
    }

    private static void resetState() {
        solution.clear();
        solutionTotal         = 0;
        breakTicks            = 0;
        canBreak              = false;
        lastHadButtons        = false;
        firstAppearAfterReset = true;
        suppressNextBreak     = false;
    }

    private static boolean wallHasLantern(Minecraft mc) {
        for (int y = GRID_Y_MIN; y <= GRID_Y_MAX; y++)
            for (int z = GRID_Z_MIN; z <= GRID_Z_MAX; z++)
                if (mc.level.getBlockState(new BlockPos(WALL_X, y, z)).getBlock() == Blocks.SEA_LANTERN)
                    return true;
        return false;
    }

    private static boolean allButtonsAir(Minecraft mc) {
        for (int y = GRID_Y_MIN; y <= GRID_Y_MAX; y++)
            for (int z = GRID_Z_MIN; z <= GRID_Z_MAX; z++)
                if (mc.level.getBlockState(new BlockPos(BTN_X, y, z)).getBlock() != Blocks.AIR)
                    return false;
        return true;
    }

    // Stagger outgoing party-chat sends with 50–250 ms jitter so consecutive
    // announcements don't look bot-perfect to anti-spam.
    private static final ScheduledExecutorService PARTY_SCHEDULER =
            Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "System22-PartyChat");
                t.setDaemon(true);
                return t;
            });

    private static void sendPartyChat(Minecraft mc, String message) {
        if (mc.player == null || message.isBlank()) return;
        long delayMs = ThreadLocalRandom.current().nextLong(50, 251);
        // Multi-line messages split into separate /pc sends, each with its own jitter.
        for (String line : message.split("\\R")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) continue;
            String text = "pc " + trimmed;
            PARTY_SCHEDULER.schedule(() -> mc.execute(() -> {
                if (mc.player != null) mc.player.connection.sendCommand(text);
            }), delayMs, TimeUnit.MILLISECONDS);
            delayMs += ThreadLocalRandom.current().nextLong(120, 261);
        }
    }
}
