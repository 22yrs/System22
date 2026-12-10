package com.system22.feature.dungeon.puzzles;

import com.system22.data.DataStore;
import com.system22.feature.dungeon.splits.TerminalSplits;
import com.system22.util.ChatUtil;
import com.system22.util.ColorUtil;
import com.system22.util.ErrorReport;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
public class SimonSaysTracker {

    private static final int WALL_X = 111;
    private static final int BTN_X  = 110;
    private static final int GRID_Y_MIN = 120, GRID_Y_MAX = 123;
    private static final int GRID_Z_MIN = 92,  GRID_Z_MAX = 95;
    private static final int START_X = 110, START_Y = 121, START_Z = 91;

    private static final double RANGE_MIN_X = 106.7, RANGE_MAX_X = 110.7;
    private static final double RANGE_MIN_Y = 119.0, RANGE_MAX_Y = 124.0;
    private static final double RANGE_MIN_Z = 92.7,  RANGE_MAX_Z = 95.3;

    private static final int BREAK_DEBOUNCE_TICKS = 12;
    private static final long FALSE_RESET_MS = 3_000L;

    private static final Pattern DEVICE_COMPLETE = Pattern.compile(
            "(\\w+) completed a device.*\\(\\d+/\\d+\\)", Pattern.CASE_INSENSITIVE);

    private static final Pattern OUT_OF_FIVE = Pattern.compile("(\\d)/5\\b");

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
    private static volatile boolean lastInPhase1  = false;
    private static long    resetAtFullMs          = 0;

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
        if (!DataStore.settings.simonSaysChatAnnounce && !DataStore.settings.simonSaysProgress) return;
        if (!TerminalSplits.isInPhase1() && !lastInPhase1) return;
        Minecraft.getInstance().execute(() -> ErrorReport.run("E1311", "Simon Says Tracker", () -> tick(Minecraft.getInstance())));
    }

    public static void onBlockPacket(Packet<?> packet) {
        if (!DataStore.settings.simonSaysChatAnnounce && !DataStore.settings.simonSaysProgress) return;
        if (packet instanceof ClientboundBlockUpdatePacket p) {
            BlockPos pos = p.getPos();
            boolean start = isStartPress(pos, p.getBlockState());
            if (!start && (pos.getX() != WALL_X || !inGrid(pos) || p.getBlockState().getBlock() != Blocks.SEA_LANTERN)) return;
            BlockPos lantern = start ? null : pos.immutable();
            Minecraft.getInstance().execute(() -> ErrorReport.run("E917", "Simon Says Block Updates", () -> {
                if (lantern == null) solution.clear(); else addLantern(lantern);
            }));
        } else if (packet instanceof ClientboundSectionBlocksUpdatePacket p) {
            scanAirButtons = 0;
            scanLanterns   = null;
            scanStart      = false;
            p.runUpdates(SimonSaysTracker::scanCell);
            boolean cleared = scanAirButtons >= GRID_CELLS || scanStart;
            List<BlockPos> lanterns = scanLanterns;
            if (!cleared && lanterns == null) return;
            Minecraft.getInstance().execute(() -> ErrorReport.run("E917", "Simon Says Block Updates", () -> {
                if (cleared) solution.clear();
                if (lanterns != null) for (BlockPos pos : lanterns) addLantern(pos);
            }));
        }
    }

    private static final int GRID_CELLS = (GRID_Y_MAX - GRID_Y_MIN + 1) * (GRID_Z_MAX - GRID_Z_MIN + 1);
    private static int scanAirButtons;
    private static List<BlockPos> scanLanterns;
    private static boolean scanStart;

    private static boolean isStartPress(BlockPos pos, BlockState state) {
        return pos.getX() == START_X && pos.getY() == START_Y && pos.getZ() == START_Z
            && state.getBlock() == Blocks.STONE_BUTTON && state.getValue(BlockStateProperties.POWERED);
    }

    private static void scanCell(BlockPos pos, BlockState state) {
        if (isStartPress(pos, state)) scanStart = true;
        if (!inGrid(pos)) return;
        if (pos.getX() == BTN_X && state.isAir()) {
            scanAirButtons++;
        } else if (pos.getX() == WALL_X && state.getBlock() == Blocks.SEA_LANTERN) {
            if (scanLanterns == null) scanLanterns = new ArrayList<>(2);
            scanLanterns.add(pos.immutable());
        }
    }

    private static boolean inGrid(BlockPos pos) {
        int y = pos.getY(), z = pos.getZ();
        return y >= GRID_Y_MIN && y <= GRID_Y_MAX && z >= GRID_Z_MIN && z <= GRID_Z_MAX;
    }

    private static void addLantern(BlockPos pos) {
        if (!TerminalSplits.isInPhase1()) return;
        if (solution.isEmpty() || !solution.get(solution.size() - 1).equals(pos)) solution.add(pos);
    }

    public static void onDisconnect() { onWorldLoad(); }

    public static void onWorldLoad() {
        resetState();
        resetDisplayActive     = false;
        completedDisplayActive = false;
        lastInPhase1           = false;
    }

    public static void onChatMessage(String raw) {
        if (!DataStore.settings.simonSaysChatAnnounce && !DataStore.settings.simonSaysProgress) return;
        if (raw.indexOf("device") < 0 && raw.indexOf("Device") < 0) return;
        String msg = ColorUtil.stripColors(raw);
        var dm = DEVICE_COMPLETE.matcher(msg);
        if (!dm.find()) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        String who = dm.group(1);
        boolean captured = capturedSolver != null && who.equalsIgnoreCase(capturedSolver);
        boolean meIn = false, otherIn = false, whoIn = false;
        for (var p : mc.level.players()) {
            double x = p.getX(), y = p.getY(), z = p.getZ();
            if (x < RANGE_MIN_X || x > RANGE_MAX_X
             || y < RANGE_MIN_Y || y > RANGE_MAX_Y
             || z < RANGE_MIN_Z || z > RANGE_MAX_Z) continue;
            if (p == mc.player) meIn = true; else otherIn = true;
            if (who.equalsIgnoreCase(p.getName().getString())) whoIn = true;
        }
        if (!captured && !whoIn) return;

        long sinceReset = resetAtFullMs == 0 ? Long.MAX_VALUE : System.currentTimeMillis() - resetAtFullMs;
        resetAtFullMs = 0;
        if (sinceReset < FALSE_RESET_MS)
            ErrorReport.textMissed("E1028", "Simon Says Tracker", "false RESET: reset at " + rounds() + "/" + rounds()
                    + " but the device completed " + sinceReset + "ms later on: " + msg);
        else if (solutionTotal == 0 && isPlayerInSSRange())
            ErrorReport.textMissed("E1029", "Simon Says Tracker", "device completed with you at Simon Says but no round was seen (phase1="
                    + TerminalSplits.isInPhase1() + ", lantern or button blocks changed?) on: " + msg);

        if (captured) {
            suppressNextBreak      = true;
            resetDisplayActive     = false;
            completedDisplayActive = true;
            return;
        }

        if (solutionTotal < rounds()) {
            if (solutionTotal > 0) ErrorReport.textMissed("E1003", "Simon Says Tracker", "device completed at round " + solutionTotal
                    + " but expected " + rounds() + " on: " + msg);
            return;
        }
        suppressNextBreak  = true;
        resetDisplayActive = false;
        completedDisplayActive = !meIn && otherIn;
    }

    public static void onSubtitle(String raw) {
        String text = ColorUtil.stripColors(raw);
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

        boolean hasButtons = !allButtonsAir(mc);
        if (hasButtons && !lastHadButtons) {
            if (firstAppearAfterReset) {
                trimToKept(solution);
                firstAppearAfterReset = false;
            }
            int newRound = Math.min(rounds(), solution.size());
            if (solution.size() > rounds()) ErrorReport.textMissed("E1004", "Simon Says Tracker",
                    "saw round " + solution.size() + " but expected " + rounds() + " rounds, lanterns y/z=" + lanterns());
            if (newRound != solutionTotal && newRound > 0) {
                solutionTotal          = newRound;
                resetDisplayActive     = false;
                completedDisplayActive = false;
                announceRound(newRound);
            }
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
        boolean atFull       = solutionTotal >= rounds();
        if (!suppressed) fireBreak();
        resetState();
        if (wasMidPuzzle && !suppressed) {
            resetDisplayActive = true;
            if (atFull) resetAtFullMs = System.currentTimeMillis();
        }
    }

    private static int keepFor(int size) {
        if (size <= 0) return 0;
        if (size == 1) return 1;
        if (size <= 3) return 2;
        if (size <= 6) return 3;
        if (size <= 9) return 4;
        return 5;
    }

    private static String lanterns() {
        StringBuilder sb = new StringBuilder();
        for (BlockPos p : solution) sb.append(sb.length() > 0 ? " " : "").append(p.getY()).append('/').append(p.getZ());
        return sb.toString();
    }

    private static void trimToKept(List<BlockPos> list) {
        int kept = keepFor(list.size());
        while (list.size() > kept) list.remove(0);
    }

    private static void announceRound(int round) {
        if (!DataStore.settings.simonSaysChatAnnounce) return;
        if (!isPlayerInSSRange()) return;

        boolean enabled;
        String  message;
        switch (round) {
            case 1 -> { enabled = DataStore.settings.simon1Enabled; message = DataStore.settings.simon1Message; }
            case 2 -> { enabled = DataStore.settings.simon2Enabled; message = DataStore.settings.simon2Message; }
            case 3 -> { enabled = DataStore.settings.simon3Enabled; message = DataStore.settings.simon3Message; }
            case 4 -> { enabled = DataStore.settings.simon4Enabled; message = DataStore.settings.simon4Message; }
            default -> { return; }
        }
        if (!enabled) return;
        ChatUtil.partyChat(outOf(message));
    }

    public static int rounds() { return 4; }

    public static String outOf(String text) {
        return text == null ? null : OUT_OF_FIVE.matcher(text).replaceAll("$1/" + rounds());
    }

    private static void fireBreak() {
        if (!DataStore.settings.simonSaysChatAnnounce) return;
        if (!isPlayerInSSRange())                       return;
        if (!DataStore.settings.simonBreakEnabled)      return;
        ChatUtil.partyChat(DataStore.settings.simonBreakMessage);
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
}
