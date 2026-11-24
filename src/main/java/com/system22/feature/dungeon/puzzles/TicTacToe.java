package com.system22.feature.dungeon.puzzles;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.system22.data.DataStore;
import com.system22.feature.dungeon.map.DungeonMap;
import com.system22.feature.dungeon.map.DungeonState;
import com.system22.feature.dungeon.map.Room;
import com.system22.feature.dungeon.map.RoomData;
import com.system22.util.ErrorReport;
import com.system22.util.ChatUtil;
import com.system22.util.RenderUtil;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class TicTacToe {

    private TicTacToe() {}

    public enum Move { X, O, None }

    private static final int[][] WIN_SETS = {
        {0, 1, 2}, {3, 4, 5}, {6, 7, 8},
        {0, 3, 6}, {1, 4, 7}, {2, 5, 8},
        {0, 4, 8}, {6, 4, 2}
    };

    private static final int MAP_CENTRE_PIXEL = 64 * 128 + 64;
    private static final int MAP_COLOUR_X = 114;
    private static final int MAP_COLOUR_O = 33;

    private static final String ROOM_NAME = "Tic Tac Toe";

    private static final double BLOCK_OUTSET = 0.005;
    private static final double BUTTON_INFLATE = 0.012;

    private static Move[] board = newEmptyBoard();
    private static int certainCount;

    private static long enteredAt;
    private static boolean solvedAnnounced;
    private static int clickedIndex = -1;

    private static final List<BlockPos> blockHighlights = new ArrayList<>();
    private static final List<BlockPos> solutionButtons = new ArrayList<>();

    private static final int    ALPHA_SEARCH_TICKS   = 10;
    private static final double ALPHA_SEARCH_RANGE_SQ = 48 * 48;
    private static final long   ALPHA_NO_BOARD_MS    = 30_000L;
    private static final long   ALPHA_UNREAD_MS      = 5_000L;
    private static final int    ALPHA_SHORT_TICKS    = 20;

    private static final Map<Integer, Double> SCORES = new HashMap<>();
    private static final Map<Integer, int[]>  PLANS  = new HashMap<>();
    private static int alphaShortTicks;
    private static final long BLOCK_GIVE_UP_MS = 8_000L;
    private static long boardAt;

    private static BlockPos  gridTop;
    private static Direction gridFacing;
    private static Direction gridCol;
    private static int       searchTick;
    private static Room.Tile alphaWaitTile;
    private static long      alphaWaitSince;
    private static boolean   alphaNoBoardLogged;
    private static long      alphaUnreadSince;

    private static Move[] newEmptyBoard() {
        Move[] m = new Move[9];
        Arrays.fill(m, Move.None);
        return m;
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E727", "Tic Tac Toe Solver", TicTacToe::tick));
        LevelRenderEvents.COLLECT_SUBMITS.register(ErrorReport.collectSubmits("E728", "Tic Tac Toe Solver Render", TicTacToe::render));
    }

    public static void reset() {
        enteredAt = 0L;
        gridTop = null;
        alphaWaitTile = null;
        alphaUnreadSince = 0L;
        alphaShortTicks = 0;
        solvedAnnounced = false;
        resetBoard();
    }

    private static void resetBoard() {
        clearHighlights();
        clickedIndex = -1;
        for (Move m : board) {
            if (m == Move.None) continue;
            board = newEmptyBoard();
            return;
        }
    }

    private static void clearHighlights() {
        blockHighlights.clear();
        solutionButtons.clear();
        certainCount = 0;
    }

    private static void tick(Minecraft mc) {
        if (!DataStore.settings.puzzleSolver || !DataStore.settings.ticTacToeEnabled || mc.level == null || !DungeonState.isInDungeon()) {
            if (enteredAt != 0L || gridTop != null || !blockHighlights.isEmpty() || !solutionButtons.isEmpty()) reset();
            return;
        }

        if (DungeonState.onAlpha()) {
            alphaTick(mc);
            return;
        }

        Room.Tile playerTile = DungeonMap.roomPlayerIn();
        Room playerRoom = playerTile == null ? null : playerTile.getOwner();
        if (playerRoom == null || playerRoom.getData() == null
                || !ROOM_NAME.equals(playerRoom.getData().getName())) {
            if (!blockHighlights.isEmpty() || !solutionButtons.isEmpty()) resetBoard();
            return;
        }

        Move[] next = null;
        Room room = null;
        int framesSeen = 0;
        int marksRead = 0;

        for (var entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof ItemFrame frame)) continue;
            ItemStack stack = frame.getItem();
            if (!stack.is(Items.FILLED_MAP)) continue;

            BlockPos bp = frame.blockPosition();
            Room owner = roomAt(bp);
            if (owner == null) continue;

            int index = indexFromWorldPos(owner, bp);
            if (index < 0) continue;

            framesSeen++;
            room = owner;
            if (next == null) next = newEmptyBoard();

            Move move = readMark(mc.level, stack);
            if (move == Move.None) continue;
            next[index] = move;
            marksRead++;
        }

        if (framesSeen == 0 || next == null) {
            resetBoard();
            return;
        }
        if (enteredAt == 0L) enteredAt = System.currentTimeMillis();

        if (marksRead != framesSeen) return;
        if (Arrays.equals(next, board)) return;

        board = next;
        solve(room);
    }

    public static void onBlockUse(BlockPos pos) {
        if (enteredAt == 0L) return;
        int index = cellIndex(pos);
        if (index >= 0 && board[index] == Move.None) clickedIndex = index;
    }

    public static boolean blocksClick(BlockPos pos) {
        var s = DataStore.settings;
        if (!s.ticTacToeBlockWrongClicks || !s.puzzleSolver || !s.ticTacToeEnabled || enteredAt == 0L) return false;
        int index = cellIndex(pos);
        if (index < 0 || board[index] != Move.None) return false;
        if (certainCount > 0) {
            for (int i = 0; i < certainCount; i++) if (solutionButtons.get(i).equals(pos)) return false;
            return true;
        }
        int movesMade = 0;
        for (Move m : board) if (m != Move.None) movesMade++;
        if (movesMade == 0 || movesMade % 2 != 0 || winnerOf(board) != Move.None || drawLocked(movesMade)) return false;
        if (System.currentTimeMillis() - boardAt > BLOCK_GIVE_UP_MS) {
            ErrorReport.logOnce("E1039", "Tic Tac Toe Block Wrong Clicks", "waited " + BLOCK_GIVE_UP_MS / 1000
                    + "s for the AI's move with no green button, let the click through, board " + Arrays.toString(board));
            return false;
        }
        return true;
    }

    private static int cellIndex(BlockPos pos) {
        if (gridTop != null) {
            for (int i = 0; i < 9; i++) if (cell(i).equals(pos)) return i;
            return -1;
        }
        Room room = roomAt(pos);
        BlockPos local = room == null ? null : room.getOffset(pos);
        if (local == null || local.getX() != 8) return -1;
        int row = 72 - local.getY();
        int col = 17 - local.getZ();
        if (row < 0 || row > 2 || col < 0 || col > 2) return -1;
        return row * 3 + col;
    }

    private static Room roomAt(BlockPos bp) {
        Room.Tile tile = DungeonMap.roomIn(bp.getX(), bp.getZ());
        Room owner = tile == null ? null : tile.getOwner();
        if (owner == null || owner.getRotation() == Room.Rotation.NONE) return null;
        if (owner.getData() == null || !ROOM_NAME.equals(owner.getData().getName())) return null;
        return owner;
    }

    private static Move readMark(ClientLevel level, ItemStack stack) {
        MapId mapId = stack.get(DataComponents.MAP_ID);
        if (mapId == null) return Move.None;
        MapItemSavedData data = level.getMapData(mapId);
        if (data == null || data.colors.length <= MAP_CENTRE_PIXEL) return Move.None;
        return switch (data.colors[MAP_CENTRE_PIXEL] & 0xFF) {
            case MAP_COLOUR_X -> Move.X;
            case MAP_COLOUR_O -> Move.O;
            default -> Move.None;
        };
    }

    private static void alphaTick(Minecraft mc) {
        if (mc.player == null || DungeonState.isInBoss()) {
            if (gridTop != null || !solutionButtons.isEmpty()) reset();
            return;
        }

        if (gridTop == null) {
            watchForMissingBoard();
            if (++searchTick % ALPHA_SEARCH_TICKS != 0 || !findGrid(mc)) return;
        }

        Room.Tile gridTile = DungeonMap.roomIn(gridTop.getX(), gridTop.getZ());
        if (gridTile == null || gridTile != DungeonMap.roomPlayerIn()) return;

        Move[] next = newEmptyBoard();
        int framesSeen = 0, marksRead = 0, buttons = 0;
        for (int i = 0; i < 9; i++) {
            BlockPos cell = cell(i);
            ItemFrame frame = mapFrameAt(mc.level, cell);
            Move move = frame == null ? Move.None : readMark(mc.level, frame.getItem());
            if (move == Move.None) {
                if (mc.level.getBlockState(cell).getBlock() instanceof ButtonBlock) { buttons++; continue; }
                if (frame == null) continue;
                framesSeen++;
                continue;
            }
            framesSeen++;
            next[i] = move;
            marksRead++;
        }

        if (framesSeen + buttons < 9) {
            if (enteredAt != 0L && ++alphaShortTicks < ALPHA_SHORT_TICKS) return;
            if (enteredAt != 0L && !solvedAnnounced)
                ErrorReport.alpha("E1019", "Tic Tac Toe Solver", "board at " + gridTop.toShortString() + " lost mid-puzzle: "
                        + framesSeen + " frames + " + buttons + " buttons of 9 for " + ALPHA_SHORT_TICKS + " ticks, board was " + Arrays.toString(board));
            reset();
            return;
        }
        alphaShortTicks = 0;
        if (enteredAt == 0L) enteredAt = System.currentTimeMillis();

        if (marksRead != framesSeen) {
            if (alphaUnreadSince == 0L) alphaUnreadSince = System.currentTimeMillis();
            else if (alphaUnreadSince > 0L && System.currentTimeMillis() - alphaUnreadSince > ALPHA_UNREAD_MS) {
                ErrorReport.alpha("E1020", "Tic Tac Toe Solver", (framesSeen - marksRead) + " map frame(s) on the board have no readable X/O for "
                        + ALPHA_UNREAD_MS / 1000 + "s (map colours changed?) at " + gridTop.toShortString());
                alphaUnreadSince = -1L;
            }
            return;
        }
        if (alphaUnreadSince > 0L) alphaUnreadSince = 0L;
        if (Arrays.equals(next, board)) return;

        board = next;
        solve(null);
    }

    private static void watchForMissingBoard() {
        Room.Tile tile = DungeonMap.roomPlayerIn();
        Room owner = tile == null ? null : tile.getOwner();
        boolean suspect = owner != null && (owner.getData() == null
                ? owner.getType() == Room.Type.PUZZLE
                : ROOM_NAME.equals(owner.getData().getName()));
        if (!suspect) {
            alphaWaitTile = null;
            return;
        }
        if (tile != alphaWaitTile) {
            alphaWaitTile = tile;
            alphaWaitSince = System.currentTimeMillis();
            alphaNoBoardLogged = false;
            return;
        }
        if (!alphaNoBoardLogged && System.currentTimeMillis() - alphaWaitSince > ALPHA_NO_BOARD_MS) {
            alphaNoBoardLogged = true;
            ErrorReport.alpha("E1018", "Tic Tac Toe Solver", "in a puzzle room at " + tile.getPos() + " for "
                    + ALPHA_NO_BOARD_MS / 1000 + "s with no 3x3 board of buttons and map frames found (room: "
                    + (owner.getData() == null ? "unknown core" : owner.getData().getName()) + ")");
        }
    }

    private static boolean findGrid(Minecraft mc) {
        for (var entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof ItemFrame frame) || !frame.getItem().is(Items.FILLED_MAP)) continue;
            if (frame.distanceToSqr(mc.player) > ALPHA_SEARCH_RANGE_SQ) continue;
            if (readMark(mc.level, frame.getItem()) == Move.None) continue;
            Direction facing = frame.getDirection();
            if (!facing.getAxis().isHorizontal()) continue;
            Direction col = facing.getClockWise();
            BlockPos p = frame.blockPosition();
            for (int r = 0; r < 3; r++) {
                for (int c = 0; c < 3; c++) {
                    BlockPos top = p.above(r).relative(col, -c);
                    if (!isGrid(mc.level, top, facing, col)) continue;
                    gridTop = top;
                    gridFacing = facing;
                    gridCol = col;
                    board = newEmptyBoard();
                    clearHighlights();
                    alphaWaitTile = null;
                    nameUnknownRoom(top);
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isGrid(ClientLevel level, BlockPos top, Direction facing, Direction col) {
        for (int i = 0; i < 9; i++) {
            BlockPos cell = top.below(i / 3).relative(col, i % 3);
            if (level.getBlockState(cell).getBlock() instanceof ButtonBlock) continue;
            ItemFrame frame = mapFrameAt(level, cell);
            if (frame == null || frame.getDirection() != facing) return false;
        }
        return true;
    }

    private static void nameUnknownRoom(BlockPos top) {
        Room.Tile tile = DungeonMap.roomIn(top.getX(), top.getZ());
        Room owner = tile == null ? null : tile.getOwner();
        if (owner == null || owner.getData() != null) return;
        RoomData rd = RoomData.byName(ROOM_NAME);
        if (rd == null) return;
        owner.setData(rd);
        owner.setType(rd.getType());
        ErrorReport.textMissed("E1006", "Tic Tac Toe Solver", "board at " + top.toShortString()
                + " is in a room the scan didn't know, named it Tic Tac Toe");
    }

    private static ItemFrame mapFrameAt(ClientLevel level, BlockPos pos) {
        for (ItemFrame f : level.getEntitiesOfClass(ItemFrame.class, new AABB(pos))) {
            if (f.blockPosition().equals(pos) && f.getItem().is(Items.FILLED_MAP)) return f;
        }
        return null;
    }

    private static BlockPos cell(int index) {
        return gridTop.below(index / 3).relative(gridCol, index % 3);
    }

    private static void solve(Room room) {
        clearHighlights();
        boardAt = System.currentTimeMillis();

        boolean mine = clickedIndex >= 0 && board[clickedIndex] == Move.O;
        if (clickedIndex >= 0 && board[clickedIndex] != Move.None) clickedIndex = -1;

        int movesMade = 0;
        for (Move m : board) if (m != Move.None) movesMade++;

        Move winner = winnerOf(board);
        if (winner != Move.None || drawLocked(movesMade)) {
            if (winner != Move.X && mine) announceSolved();
            return;
        }
        solvedAnnounced = false;

        if (movesMade == 0) return;
        if (movesMade % 2 == 0) {
            prefire(room);
            return;
        }

        int pick = plan(board)[1];
        if (pick >= 0) addButton(room, pick);
        certainCount = solutionButtons.size();
        if (certainCount == 0)
            ErrorReport.alert("E1326", "Tic Tac Toe Solver", "your turn but no safe button lit, board " + Arrays.toString(board));
    }

    private static void prefire(Room room) {
        int[] hits = new int[9];
        int predicted = 0;
        for (int ai : aiMoves(board)) {
            predicted++;
            int reply = plan(withMove(board, ai, Move.X))[1];
            if (reply >= 0) hits[reply]++;
        }

        int top = 0;
        for (int h : hits) top = Math.max(top, h);
        if (top == 0) return;
        for (int i = 0; i < 9; i++) if (hits[i] == top) addButton(room, i);
        if (top == predicted) certainCount = solutionButtons.size();
        else if (!DataStore.settings.ticTacToeShowGuesses) clearHighlights();
    }

    private static boolean drawLocked(int movesMade) {
        if (movesMade < 8) return false;
        for (int i = 0; i < 9; i++) {
            if (board[i] == Move.None && winnerOf(withMove(board, i, Move.X)) == Move.X) return false;
        }
        return true;
    }

    private static Move winnerOf(Move[] p) {
        for (int[] set : WIN_SETS) {
            if (p[set[0]] != Move.None && p[set[0]] == p[set[1]] && p[set[0]] == p[set[2]]) return p[set[0]];
        }
        return Move.None;
    }

    private static void announceSolved() {
        if (solvedAnnounced) return;
        solvedAnnounced = true;

        if (enteredAt != 0L) {
            long took = System.currentTimeMillis() - enteredAt;
            if (took <= 0) ErrorReport.alert("E1314", "Tic Tac Toe Solver", "solve time=" + took + "ms entered=" + enteredAt);
            long prev = DataStore.ticTacToePB;
            boolean isPb = took > 0 && (prev <= 0 || took < prev);
            if (isPb && DungeonState.noSave())
                ErrorReport.alpha("E1010", "Tic Tac Toe Solver", "personal best " + took + "ms shown but not saved (saved: " + prev + "ms)");
            else if (isPb) { DataStore.ticTacToePB = took; DataStore.savePbs(); }
            String line = String.format(Locale.US, "Tic Tac Toe solved in §b%.2fs", took / 1000.0);
            ChatUtil.msgHover(isPb ? line + " §d§lPB!" : line, PuzzlePb.hover(took, prev, isPb));
        } else {
            ChatUtil.msg("Tic Tac Toe solved!");
        }

        String announce = DataStore.settings.ticTacToeCompleteMessage;
        if (!DataStore.settings.ticTacToeSendComplete || announce == null || announce.isBlank()) return;
        ChatUtil.partyChat(announce);
    }

    private static List<Integer> bestMoves(Move[] p, Move player) {
        double[] scores = new double[9];
        double best = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < 9; i++) {
            if (p[i] != Move.None) continue;
            scores[i] = minimax(withMove(p, i, player), opposite(player), false, 1);
            if (scores[i] > best) best = scores[i];
        }
        List<Integer> out = new ArrayList<>();
        if (best == Double.NEGATIVE_INFINITY) return out;
        for (int i = 0; i < 9; i++) if (p[i] == Move.None && scores[i] >= best - 1e-4) out.add(i);
        return out;
    }

    private static double minimax(Move[] p, Move toMove, boolean maximizing, int depth) {
        if (winnerOf(p) != Move.None) return maximizing ? -1.0 / depth : 1.0 / depth;
        int key = boardKey(p) * 20 + depth * 2 + (maximizing ? 1 : 0);
        Double cached = SCORES.get(key);
        if (cached != null) return cached;
        double res = maximizing ? Double.NEGATIVE_INFINITY : Double.POSITIVE_INFINITY;
        boolean any = false;
        for (int i = 0; i < 9; i++) {
            if (p[i] != Move.None) continue;
            any = true;
            double s = minimax(withMove(p, i, toMove), opposite(toMove), !maximizing, depth + 1);
            res = maximizing ? Math.max(res, s) : Math.min(res, s);
        }
        double out = any ? res : 0.0;
        SCORES.put(key, out);
        return out;
    }

    private static int boardKey(Move[] p) {
        int k = 0;
        for (Move m : p) k = k * 3 + m.ordinal();
        return k;
    }

    private static boolean open(Move[] p) {
        if (winnerOf(p) != Move.None) return false;
        for (Move m : p) if (m == Move.None) return true;
        return false;
    }

    private static List<Integer> aiMoves(Move[] p) {
        List<Integer> out = new ArrayList<>();
        for (int ai : bestMoves(p, Move.X)) if (winnerOf(withMove(p, ai, Move.X)) == Move.None) out.add(ai);
        return out;
    }

    private static int[] plan(Move[] p) {
        int key = boardKey(p);
        int[] cached = PLANS.get(key);
        if (cached != null) return cached;
        int[] res = {0, -1};
        if (open(p)) {
            res[0] = Integer.MAX_VALUE;
            for (int m : bestMoves(p, Move.O)) {
                Move[] afterMe = withMove(p, m, Move.O);
                int cost = 0;
                if (open(afterMe)) {
                    int first = -1, deeper = 0;
                    boolean split = false;
                    for (int ai : aiMoves(afterMe)) {
                        int[] next = plan(withMove(afterMe, ai, Move.X));
                        if (next[1] >= 0) {
                            if (first < 0) first = next[1];
                            else if (next[1] != first) split = true;
                        }
                        deeper = Math.max(deeper, next[0]);
                    }
                    cost = (split ? 1 : 0) + deeper;
                }
                if (cost < res[0]) { res[0] = cost; res[1] = m; }
            }
        }
        PLANS.put(key, res);
        return res;
    }

    private static Move opposite(Move m) {
        return m == Move.X ? Move.O : Move.X;
    }

    private static Move[] withMove(Move[] p, int at, Move move) {
        Move[] next = p.clone();
        next[at] = move;
        return next;
    }

    private static int indexFromWorldPos(Room room, BlockPos worldPos) {
        BlockPos local = room.getOffset(worldPos);
        if (local == null) return -1;
        int row = 2 - (local.getY() - 70);
        int col = 2 - (local.getZ() - 15);
        if (row < 0 || row > 2 || col < 0 || col > 2) return -1;
        return col + row * 3;
    }

    private static BlockPos localButton(int index) {
        return new BlockPos(8, 72 - index / 3, 17 - index % 3);
    }

    private static void addButton(Room room, int index) {
        if (room == null) {
            BlockPos button = cell(index);
            solutionButtons.add(button);
            blockHighlights.add(button.relative(gridFacing.getOpposite()));
            return;
        }
        BlockPos localButton = localButton(index);
        BlockPos buttonWorld = room.offset(localButton);
        BlockPos blockWorld  = room.offset(localButton.offset(-1, 0, 0));
        if (buttonWorld == null || blockWorld == null) return;
        solutionButtons.add(buttonWorld);
        blockHighlights.add(blockWorld);
    }

    private static void render(LevelRenderContext ctx) {
        if (!DataStore.settings.puzzleSolver || !DataStore.settings.ticTacToeEnabled) return;
        if (solutionButtons.isEmpty()) return;
        SubmitNodeCollector out = ctx.submitNodeCollector();
        if (out == null) {
            ErrorReport.alert("E1316", "Tic Tac Toe", "render collector is missing");
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;

        Vec3 cam = mc.gameRenderer.mainCamera().position();
        PoseStack ps = ctx.poseStack();
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);
        RenderUtil.submit(out, ps, RenderTypes.debugQuads(), "E728", "Tic Tac Toe Solver Render", (pose, vc) -> draw(vc, pose.pose(), level));
        ps.popPose();
    }

    private static void draw(VertexConsumer vc, Matrix4f matrix, ClientLevel level) {
        var s = DataStore.settings;
        double o = BLOCK_OUTSET;
        boolean alphaGrid = gridTop != null;

        for (int i = 0; i < solutionButtons.size(); i++) {
            BlockPos button = solutionButtons.get(i);
            if (alphaGrid ? !(level.getBlockState(button).getBlock() instanceof ButtonBlock)
                          : !level.getBlockState(button).is(Blocks.STONE_BUTTON)) continue;
            boolean gamble = i >= certainCount;
            int buttonColor = gamble ? s.ticTacToeGambleColor   : s.ticTacToeCorrectColor;
            int blockColor  = gamble ? s.ticTacToeGambleBgColor : s.ticTacToeCorrectBgColor;
            BlockPos block = blockHighlights.get(i);
            RenderUtil.fillBox(vc, matrix, block.getX() - o, block.getY() - o, block.getZ() - o,
                                block.getX() + 1 + o, block.getY() + 1 + o, block.getZ() + 1 + o, blockColor);
            if (alphaGrid) fillButton(vc, matrix, button, buttonColor);
            else           fillBlockOverlay(vc, matrix, level, button, buttonColor);
        }
    }

    private static void fillBlockOverlay(VertexConsumer vc, Matrix4f m, ClientLevel level, BlockPos pos, int argb) {
        VoxelShape shape = level.getBlockState(pos).getShape(level, pos);
        if (shape.isEmpty()) return;
        double i = BUTTON_INFLATE;
        shape.forAllBoxes((minX, minY, minZ, maxX, maxY, maxZ) -> RenderUtil.fillBox(vc, m,
            pos.getX() + minX - i, pos.getY() + minY - i, pos.getZ() + minZ - i,
            pos.getX() + maxX + i, pos.getY() + maxY + i, pos.getZ() + maxZ + i, argb));
    }

    private static final double BUTTON_HALF_W = 3 / 16.0;
    private static final double BUTTON_DEPTH  = 2 / 16.0;

    private static void fillButton(VertexConsumer vc, Matrix4f m, BlockPos pos, int argb) {
        double i = BUTTON_INFLATE;
        double cx = pos.getX() + 0.5, cz = pos.getZ() + 0.5;
        double wallX = cx - gridFacing.getStepX() * 0.5, wallZ = cz - gridFacing.getStepZ() * 0.5;
        double outX = wallX + gridFacing.getStepX() * BUTTON_DEPTH, outZ = wallZ + gridFacing.getStepZ() * BUTTON_DEPTH;
        double sideX = Math.abs(gridCol.getStepX()) * BUTTON_HALF_W, sideZ = Math.abs(gridCol.getStepZ()) * BUTTON_HALF_W;
        RenderUtil.fillBox(vc, m,
            Math.min(wallX, outX) - sideX - i, pos.getY() + 6 / 16.0 - i, Math.min(wallZ, outZ) - sideZ - i,
            Math.max(wallX, outX) + sideX + i, pos.getY() + 10 / 16.0 + i, Math.max(wallZ, outZ) + sideZ + i, argb);
    }
}
