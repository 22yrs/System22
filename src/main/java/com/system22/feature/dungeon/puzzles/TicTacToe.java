package com.system22.feature.dungeon.puzzles;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.system22.data.DataStore;
import com.system22.feature.dungeon.map.DungeonMap;
import com.system22.feature.dungeon.map.DungeonState;
import com.system22.feature.dungeon.map.Room;
import com.system22.util.ChatUtil;
import com.system22.util.RenderUtil;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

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

    private static Move[] newEmptyBoard() {
        Move[] m = new Move[9];
        Arrays.fill(m, Move.None);
        return m;
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(TicTacToe::tick);
        LevelRenderEvents.END_MAIN.register(TicTacToe::render);
    }

    public static void reset() {
        enteredAt = 0L;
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
            if (enteredAt != 0L || !blockHighlights.isEmpty() || !solutionButtons.isEmpty()) reset();
            return;
        }

        Room.Tile playerTile = DungeonMap.roomPlayerIn();
        Room playerRoom = playerTile == null ? null : playerTile.getOwner();
        if (playerRoom == null || playerRoom.getData() == null
                || !ROOM_NAME.equals(playerRoom.getData().getName())) {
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
        Room room = roomAt(pos);
        BlockPos local = room == null ? null : room.getOffset(pos);
        if (local == null || local.getX() != 8) return;
        int row = 72 - local.getY();
        int col = 17 - local.getZ();
        if (row < 0 || row > 2 || col < 0 || col > 2) return;
        if (board[row * 3 + col] == Move.None) clickedIndex = row * 3 + col;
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

    private static void solve(Room room) {
        clearHighlights();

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
        if (movesMade == 1) {
            if (board[4] == Move.None) addButton(room, 4);
            else for (int i : new int[] {0, 2, 6, 8}) addButton(room, i);
            return;
        }

        if (movesMade % 2 == 1) {
            for (int i : bestMoves(board, Move.O)) addButton(room, i);
            return;
        }

        prefire(room);
    }

    private static void prefire(Room room) {
        int[] hits = new int[9];
        int predicted = 0;
        for (int ai : bestMoves(board, Move.X)) {
            Move[] afterAi = withMove(board, ai, Move.X);
            if (winnerOf(afterAi) != Move.None) continue;
            predicted++;
            for (int i : bestMoves(afterAi, Move.O)) hits[i]++;
        }

        int top = 0;
        for (int h : hits) top = Math.max(top, h);
        if (top == 0) return;
        for (int i = 0; i < 9; i++) if (hits[i] == top) addButton(room, i);
        if (top == predicted) certainCount = solutionButtons.size();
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
            long prev = DataStore.ticTacToePB;
            boolean isPb = took > 0 && (prev <= 0 || took < prev);
            if (isPb) { DataStore.ticTacToePB = took; DataStore.saveData(); }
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
        double res = maximizing ? Double.NEGATIVE_INFINITY : Double.POSITIVE_INFINITY;
        boolean any = false;
        for (int i = 0; i < 9; i++) {
            if (p[i] != Move.None) continue;
            any = true;
            double s = minimax(withMove(p, i, toMove), opposite(toMove), !maximizing, depth + 1);
            res = maximizing ? Math.max(res, s) : Math.min(res, s);
        }
        return any ? res : 0.0;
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
        if (!(ctx.bufferSource() instanceof MultiBufferSource.BufferSource buffers)) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;

        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        PoseStack ps = ctx.poseStack();
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f matrix = ps.last().pose();
        RenderType fill = RenderTypes.debugQuads();
        VertexConsumer vc = buffers.getBuffer(fill);

        var s = DataStore.settings;
        double o = BLOCK_OUTSET;

        for (int i = 0; i < solutionButtons.size(); i++) {
            BlockPos button = solutionButtons.get(i);
            if (!level.getBlockState(button).is(Blocks.STONE_BUTTON)) continue;
            boolean gamble = i >= certainCount;
            int buttonColor = gamble ? s.ticTacToeGambleColor   : s.ticTacToeCorrectColor;
            int blockColor  = gamble ? s.ticTacToeGambleBgColor : s.ticTacToeCorrectBgColor;
            BlockPos block = blockHighlights.get(i);
            RenderUtil.fillBox(vc, matrix, block.getX() - o, block.getY() - o, block.getZ() - o,
                                block.getX() + 1 + o, block.getY() + 1 + o, block.getZ() + 1 + o, blockColor);
            fillBlockOverlay(vc, matrix, level, button, buttonColor);
        }

        buffers.endBatch(fill);
        ps.popPose();
    }

    private static void fillBlockOverlay(VertexConsumer vc, Matrix4f m, ClientLevel level, BlockPos pos, int argb) {
        VoxelShape shape = level.getBlockState(pos).getShape(level, pos);
        if (shape.isEmpty()) return;
        double i = BUTTON_INFLATE;
        shape.forAllBoxes((minX, minY, minZ, maxX, maxY, maxZ) -> RenderUtil.fillBox(vc, m,
            pos.getX() + minX - i, pos.getY() + minY - i, pos.getZ() + minZ - i,
            pos.getX() + maxX + i, pos.getY() + maxY + i, pos.getZ() + maxZ + i, argb));
    }
}
