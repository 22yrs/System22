package com.system22.feature.dungeon.puzzles;

import com.system22.data.DataStore;
import com.system22.feature.dungeon.splits.TerminalSplits;
import com.system22.util.Background;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
public class SimonSaysTracker {

    private static final int WALL_X = 111;
    private static final int BTN_X  = 110;
    private static final int GRID_Y_MIN = 120, GRID_Y_MAX = 123;
    private static final int GRID_Z_MIN = 92,  GRID_Z_MAX = 95;

    private static final double RANGE_MIN_X = 106.7, RANGE_MAX_X = 110.7;
    private static final double RANGE_MIN_Y = 119.0, RANGE_MAX_Y = 124.0;
    private static final double RANGE_MIN_Z = 92.7,  RANGE_MAX_Z = 95.3;

    private static final int BREAK_DEBOUNCE_TICKS = 12;

    private static final Pattern DEVICE_COMPLETE = Pattern.compile(
            "(\\w+) completed a device.*\\(\\d+/\\d+\\)", Pattern.CASE_INSENSITIVE);

    private static final BlockPos.MutableBlockPos SCAN_POS = new BlockPos.MutableBlockPos();

    private static final List<BlockPos> solution = new ArrayList<>(8);
    private static int     solutionTotal         = 0;
    private static int     breakTicks            = 0;
    private static boolean canBreak              = false;
    private static boolean lastHadButtons        = false;
    private static boolean firstAppearAfterReset = true;
    private static boolean suppressNextBreak     = false;
    private static String  capturedSolver        = null;

    private static boolean resetDisplayActive     = false;
    private static boolean completedDisplayActive = false;
    private static boolean lastInPhase1           = false;

    public static int     getSolutionTotal()         { return solutionTotal; }
    public static boolean isResetDisplayActive()     { return resetDisplayActive; }
    public static boolean isCompletedDisplayActive() { return completedDisplayActive; }

    public static boolean isPlayerInSSRange() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return false;
        double x = mc.player.getX(), y = mc.player.getY(), z = mc.player.getZ();
        return x >= RANGE_MIN_X && x <= RANGE_MAX_X
            && y >= RANGE_MIN_Y && y <= RANGE_MAX_Y
            && z >= RANGE_MIN_Z && z <= RANGE_MAX_Z;
    }

    public static void onServerTick() {
        Minecraft.getInstance().execute(() -> tick(Minecraft.getInstance()));
    }

    public static void onDisconnect() { onWorldLoad(); }

    public static void onWorldLoad() {
        resetState();
        resetDisplayActive     = false;
        completedDisplayActive = false;
        lastInPhase1           = false;
    }

    public static void onChatMessage(String msg) {
        var dm = DEVICE_COMPLETE.matcher(msg);
        if (!dm.find()) return;

        if (capturedSolver != null && dm.group(1).equalsIgnoreCase(capturedSolver)) {
            suppressNextBreak      = true;
            resetDisplayActive     = false;
            completedDisplayActive = true;
            return;
        }

        if (solutionTotal < 5) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        boolean meIn = false, otherIn = false;
        for (var p : mc.level.players()) {
            double x = p.getX(), y = p.getY(), z = p.getZ();
            if (x < RANGE_MIN_X || x > RANGE_MAX_X
             || y < RANGE_MIN_Y || y > RANGE_MAX_Y
             || z < RANGE_MIN_Z || z > RANGE_MAX_Z) continue;
            if (p == mc.player) meIn = true; else otherIn = true;
        }
        if (!meIn && !otherIn) return;
        suppressNextBreak  = true;
        resetDisplayActive = false;
        completedDisplayActive = !meIn && otherIn;
    }

    public static void onSubtitle(String text) {
        if (text.contains("The gate has been destroyed")) {
            completedDisplayActive = false;
        }
    }

    private static void tick(Minecraft mc) {
        if (mc.level == null) return;

        boolean inPhase1 = TerminalSplits.isInPhase1();
        if (lastInPhase1 && !inPhase1) {
            resetState();
            completedDisplayActive = false;
        }
        lastInPhase1 = inPhase1;
        if (!inPhase1) return;
        if (!mc.level.getChunkSource().hasChunk(WALL_X >> 4, GRID_Z_MIN >> 4)) return;
        for (int y = GRID_Y_MIN; y <= GRID_Y_MAX; y++) {
            for (int z = GRID_Z_MIN; z <= GRID_Z_MAX; z++) {
                SCAN_POS.set(WALL_X, y, z);
                if (mc.level.getBlockState(SCAN_POS).getBlock() != Blocks.SEA_LANTERN) continue;
                BlockPos pos = SCAN_POS.immutable();
                if (!solution.contains(pos)) solution.add(pos);
            }
        }

        boolean hasButtons = !allButtonsAir(mc);
        if (hasButtons && !lastHadButtons) {
            if (firstAppearAfterReset) {
                trimToKept(solution);
                firstAppearAfterReset = false;
            }
            int newRound = Math.min(5, solution.size());
            if (newRound != solutionTotal && newRound > 0) {
                solutionTotal          = newRound;
                resetDisplayActive     = false;
                completedDisplayActive = false;
                announceRound(mc, newRound);
            }
        } else if (!hasButtons && lastHadButtons) {
            solution.clear();
        }
        lastHadButtons = hasButtons;

        if (solutionTotal >= 4) {
            String inBox = findPlayerInBox(mc);
            if (inBox != null) capturedSolver = inBox;
        }

        if (wallHasLantern(mc)) {
            breakTicks = BREAK_DEBOUNCE_TICKS;
            canBreak   = true;
            return;
        }
        if (breakTicks > 0) { breakTicks--; return; }
        if (!canBreak) return;
        if (hasButtons) return;

        boolean suppressed   = suppressNextBreak;
        boolean wasMidPuzzle = solutionTotal > 0;
        if (!suppressed) fireBreak(mc);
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

        boolean enabled;
        String  message;
        switch (round) {
            case 1 -> { enabled = DataStore.settings.simon1Enabled; message = DataStore.settings.simon1Message; }
            case 2 -> { enabled = DataStore.settings.simon2Enabled; message = DataStore.settings.simon2Message; }
            case 3 -> { enabled = DataStore.settings.simon3Enabled; message = DataStore.settings.simon3Message; }
            case 4 -> { enabled = DataStore.settings.simon4Enabled; message = DataStore.settings.simon4Message; }
            case 5 -> { enabled = DataStore.settings.simon5Enabled; message = DataStore.settings.simon5Message; }
            default -> { return; }
        }
        if (!enabled) return;
        sendPartyChat(mc, message);
    }

    private static void fireBreak(Minecraft mc) {
        if (!DataStore.settings.simonSaysChatAnnounce) return;
        if (!isPlayerInSSRange())                       return;
        if (!DataStore.settings.simonBreakEnabled)      return;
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
        capturedSolver        = null;
    }

    private static String findPlayerInBox(Minecraft mc) {
        if (mc.level == null) return null;
        for (var p : mc.level.players()) {
            double x = p.getX(), y = p.getY(), z = p.getZ();
            if (x < RANGE_MIN_X || x > RANGE_MAX_X
             || y < RANGE_MIN_Y || y > RANGE_MAX_Y
             || z < RANGE_MIN_Z || z > RANGE_MAX_Z) continue;
            return p.getName().getString();
        }
        return null;
    }

    private static boolean wallHasLantern(Minecraft mc) {
        for (int y = GRID_Y_MIN; y <= GRID_Y_MAX; y++) {
            for (int z = GRID_Z_MIN; z <= GRID_Z_MAX; z++) {
                SCAN_POS.set(WALL_X, y, z);
                if (mc.level.getBlockState(SCAN_POS).getBlock() == Blocks.SEA_LANTERN) return true;
            }
        }
        return false;
    }

    private static boolean allButtonsAir(Minecraft mc) {
        for (int y = GRID_Y_MIN; y <= GRID_Y_MAX; y++) {
            for (int z = GRID_Z_MIN; z <= GRID_Z_MAX; z++) {
                SCAN_POS.set(BTN_X, y, z);
                BlockState s = mc.level.getBlockState(SCAN_POS);
                if (s.getBlock() != Blocks.AIR) return false;
            }
        }
        return true;
    }

    private static void sendPartyChat(Minecraft mc, String message) {
        if (mc.player == null || message.isBlank()) return;
        long delayMs = ThreadLocalRandom.current().nextLong(50, 251);
        for (String line : message.split("\\R")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) continue;
            String text = "pc " + trimmed;
            Background.SCHEDULER.schedule(() -> mc.execute(() -> {
                if (mc.player != null) mc.player.connection.sendCommand(text);
            }), delayMs, TimeUnit.MILLISECONDS);
            delayMs += ThreadLocalRandom.current().nextLong(120, 261);
        }
    }
}
