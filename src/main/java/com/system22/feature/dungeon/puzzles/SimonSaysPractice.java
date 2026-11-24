package com.system22.feature.dungeon.puzzles;

import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.system22.data.DataStore;
import com.system22.util.ErrorReport;
import com.system22.util.RenderUtil;
import com.system22.util.ChatUtil;
import com.system22.util.SoundUtil;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class SimonSaysPractice {

    private static final int    COLS         = 4;
    private static final int    ROWS         = 4;
    private static final double DISTANCE     = 4.0;
    private static final double CLOSE_DIST   = 12.0;

    private static final int    TICKS_PER             = 8;
    private static final int    START_WAIT            = 6;
    private static final int    LAST_FLASH_BONUS      = 9;
    private static final int    LAST_FLASH_BONUS_LOW  = 4;
    private static final int    PRESS_TICKS           = 10;

    private static final int    SKIP_WINDOW_TICKS     = 10;
    private static final int    SKIP_CLICKS_REQUIRED  = 3;

    private static final double BTN_HALF_W        = 0.375 / 2.0;
    private static final double BTN_HALF_H        = 0.25  / 2.0;
    private static final double BTN_DEPTH         = 0.125;
    private static final double CLICK_PAD         = 0.025;
    private static final double HIGHLIGHT_INFLATE = 0.012;

    private static final RenderPipeline OVERLAY_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
            .withVertexShader("core/position_color")
            .withFragmentShader("core/position_color")
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true))
            .withCull(false)
            .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withLocation(Identifier.fromNamespaceAndPath("system22", "pipeline/simon_overlay"))
            .build()
    );

    private static final RenderType OVERLAY_FILL = RenderType.create(
        "system22:simon_overlay",
        RenderSetup.builder(OVERLAY_PIPELINE)
            .setOitPipelines(RenderPipelines.OIT_DEBUG_QUADS)
            .createRenderSetup()
    );

    private enum BlockKind { OBSIDIAN, SEA_LANTERN, LANTERN_TRAPDOOR, QUARTZ, EMERALD, GRID_BUTTON, START_BUTTON }
    private record Placement(BlockPos pos, BlockKind kind, int gridIdx) {}

    private static boolean   active          = false;
    private static boolean   waitingForStart = false;
    private static Vec3      activatedAt     = null;
    private static ClientLevel activatedLevel = null;
    private static Direction facing          = null;
    private static Direction structureFront  = null;

    private static final List<Placement> structure         = new ArrayList<>();
    private static BlockModelRenderState[] renderStates    = new BlockModelRenderState[0];
    private static BlockState[]            renderSources   = new BlockState[0];
    private static BlockModelResolver      blockModels;
    private static final List<AABB>      clickBoxes        = new ArrayList<>();
    private static final List<BlockPos>  gridWallPositions = new ArrayList<>();
    private static AABB                  startClickbox     = null;
    private static AABB                  structureBox      = null;
    private static final List<Integer>   fullSequence      = new ArrayList<>();

    private static int stage      = 0;
    private static int stageEnd   = 0;
    private static int clickIndex = 0;

    private static boolean showingPattern   = false;
    private static int     patternTick      = 0;
    private static int     patternTotal     = 0;
    private static int     patternStartWait = 0;

    private static boolean skipRequested      = false;
    private static int     skipWindowDeadline = 0;
    private static int     startClicks        = 0;

    private static long    startTime     = 0L;
    private static int     hoveredButton = -1;
    private static boolean hoveredStart  = false;

    private static int ageTicks = 0;
    private static final int[] pressedUntil = new int[COLS * ROWS];
    private static int startPressedUntil = 0;

    private static final boolean[] gridValid = new boolean[COLS * ROWS];

    public static void register() {
        ClientTickEvents.START_CLIENT_TICK.register(ErrorReport.startTick("E724", "Simon Says Practice", SimonSaysPractice::tick));
        LevelRenderEvents.COLLECT_SUBMITS.register(ErrorReport.collectSubmits("E725", "Simon Says Practice Blocks", SimonSaysPractice::renderBlocks));
        LevelRenderEvents.COLLECT_SUBMITS.register(ErrorReport.collectSubmits("E726", "Simon Says Practice Render", SimonSaysPractice::renderHighlights));
    }

    public static void toggle() {
        if (!DataStore.settings.simonSaysPractice) return;
        if (active) deactivate();
        else        activate();
    }

    private static void activate() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        facing         = mc.player.getDirection();
        structureFront = facing.getOpposite();
        activatedAt    = mc.player.position();
        activatedLevel = mc.level;

        buildStructure(mc.player.getEyePosition());

        int blocked = 0;
        for (boolean v : gridValid) if (!v) blocked++;
        if (blocked > 0) {
            ChatUtil.msg("§cIncompatible Location. Move your character and try again!");
            structure.clear();
            clickBoxes.clear();
            gridWallPositions.clear();
            Arrays.fill(gridValid, false);
            return;
        }

        reshuffleSequence();

        active            = true;
        waitingForStart   = true;
        ageTicks          = 0;
        Arrays.fill(pressedUntil, 0);
        startPressedUntil = 0;
        skipRequested     = false;
    }

    private static void deactivate() {
        active = false;
        waitingForStart = false;
        showingPattern = false;
        hoveredButton = -1;
        hoveredStart = false;
        stage = 0;
        skipRequested = false;
        structure.clear();
        clickBoxes.clear();
        gridWallPositions.clear();
        fullSequence.clear();
        startClickbox = null;
        structureBox = null;
    }

    private static void buildStructure(Vec3 eye) {
        structure.clear();
        Arrays.fill(renderSources, null);
        clickBoxes.clear();
        gridWallPositions.clear();
        Arrays.fill(gridValid, false);

        ClientLevel level = Minecraft.getInstance().level;

        Direction rightDir = facing.getClockWise();
        BlockPos anchor = BlockPos.containing(
            eye.x + facing.getStepX() * DISTANCE,
            eye.y + 1.0,
            eye.z + facing.getStepZ() * DISTANCE
        );

        for (int row = -2; row <= 1; row++) {
            for (int col = -2; col <= 1; col++) {
                BlockPos obsidianPos = offset(anchor, rightDir, col, row);
                int gridIdx = (row + 2) * COLS + (col + 2);

                structure.add(new Placement(obsidianPos, BlockKind.OBSIDIAN, gridIdx));
                structure.add(new Placement(obsidianPos.relative(structureFront), BlockKind.GRID_BUTTON, gridIdx));

                gridWallPositions.add(obsidianPos);
                clickBoxes.add(buttonClickAABB(obsidianPos));

                gridValid[gridIdx] = (level == null) || level.getBlockState(obsidianPos).isAir();
            }
        }

        for (int row = -3; row <= 2; row++) {
            for (int col = -3; col <= 2; col++) {
                boolean onPerimeter = (row == -3 || row == 2 || col == -3 || col == 2);
                if (!onPerimeter) continue;
                BlockPos pos = offset(anchor, rightDir, col, row);
                BlockKind kind = frameKind(col, row);
                structure.add(new Placement(pos, kind, -1));
                if (kind == BlockKind.SEA_LANTERN) {
                    structure.add(new Placement(pos.relative(structureFront), BlockKind.LANTERN_TRAPDOOR, -1));
                }
            }
        }

        BlockPos startWall = offset(anchor, rightDir, -3, -1);
        structure.add(new Placement(startWall.relative(structureFront), BlockKind.START_BUTTON, -1));
        startClickbox = buttonClickAABB(startWall);

        AABB box = null;
        for (Placement p : structure) box = box == null ? new AABB(p.pos()) : box.minmax(new AABB(p.pos()));
        structureBox = box;
    }

    private static BlockPos offset(BlockPos anchor, Direction right, int col, int row) {
        return anchor.relative(right, col).above(row);
    }

    private static BlockKind frameKind(int col, int row) {
        boolean topRow   = row == 2;
        boolean botRow   = row == -3;
        boolean leftCol  = col == -3;
        boolean rightCol = col == 2;
        if ((topRow || botRow) && (leftCol || rightCol)) return BlockKind.SEA_LANTERN;
        if (topRow   && (col == -1 || col == 0)) return BlockKind.EMERALD;
        if (leftCol  && (row == -1 || row == 0)) return BlockKind.EMERALD;
        if (rightCol && (row == -1 || row == 0)) return BlockKind.EMERALD;
        return BlockKind.QUARTZ;
    }

    private static AABB buttonClickAABB(BlockPos wall)     { return buttonAABB(wall, CLICK_PAD); }
    private static AABB buttonHighlightAABB(BlockPos wall) { return buttonAABB(wall, HIGHLIGHT_INFLATE); }

    private static AABB buttonAABB(BlockPos wall, double pad) {
        double wx = wall.getX() + 0.5 + structureFront.getStepX() * 0.5;
        double wy = wall.getY() + 0.5;
        double wz = wall.getZ() + 0.5 + structureFront.getStepZ() * 0.5;
        double halfW = BTN_HALF_W + pad;
        double halfH = BTN_HALF_H + pad;
        double depth = BTN_DEPTH  + pad;
        double dx = structureFront.getStepX() * depth;
        double dz = structureFront.getStepZ() * depth;
        if (facing.getAxis() == Direction.Axis.X) {
            double xMin = Math.min(wx, wx + dx);
            double xMax = Math.max(wx, wx + dx);
            return new AABB(xMin, wy - halfH, wz - halfW, xMax, wy + halfH, wz + halfW);
        } else {
            double zMin = Math.min(wz, wz + dz);
            double zMax = Math.max(wz, wz + dz);
            return new AABB(wx - halfW, wy - halfH, zMin, wx + halfW, wy + halfH, zMax);
        }
    }

    private static void startStage(int s) {
        stage            = s;
        stageEnd         = s;
        clickIndex       = 0;
        patternTick      = 0;
        patternStartWait = (s >= 3) ? START_WAIT : 0;
        int lastBonus    = (s <= 2) ? LAST_FLASH_BONUS_LOW : LAST_FLASH_BONUS;
        patternTotal     = patternStartWait + s * TICKS_PER + lastBonus;
        showingPattern   = true;
    }

    private static int currentPatternButton() {
        if (!showingPattern || fullSequence.isEmpty()) return -1;
        int t = patternTick - patternStartWait;
        if (t < 0) return -1;
        return fullSequence.get(Math.min(t / TICKS_PER, stageEnd - 1));
    }

    private static int revealedHighlights() {
        if (!showingPattern) return stageEnd;
        int t = patternTick - patternStartWait;
        if (t < 1) return 0;
        return Math.min((t - 1) / TICKS_PER + 1, stageEnd);
    }

    private static void tick(Minecraft mc) {
        if (!active || mc.player == null) return;
        if (!DataStore.settings.simonSaysPractice || mc.level != activatedLevel) {
            deactivate();
            return;
        }
        ageTicks++;

        if (activatedAt != null && mc.player.position().distanceTo(activatedAt) > CLOSE_DIST) {
            deactivate();
            return;
        }

        Vec3 eye  = mc.player.getEyePosition();
        Vec3 look = mc.player.getLookAngle();
        Vec3 far  = eye.add(look.scale(8.0));
        boolean hoverStart = startClickbox != null && startClickbox.clip(eye, far).isPresent();
        boolean onWall     = structureBox != null && structureBox.clip(eye, far).isPresent();

        if (showingPattern) {
            patternTick++;
            if (onWall && mc.options.keyUse.consumeClick() && hoverStart) {
                handleRunningStartClick(mc);
                if (!showingPattern) return;
            }
            if (patternTick >= patternTotal) {
                showingPattern = false;
                if (skipRequested) applySkip();
            }
            return;
        }

        hoveredButton = -1;
        hoveredStart  = hoverStart;

        if (!hoveredStart && !waitingForStart) {
            for (int i = 0; i < clickBoxes.size(); i++) {
                if (!gridValid[i]) continue;
                if (clickBoxes.get(i).clip(eye, far).isPresent()) { hoveredButton = i; break; }
            }
        }

        if (onWall && mc.options.keyUse.consumeClick()) {
            if (hoveredStart) {
                if (waitingForStart) {
                    waitingForStart    = false;
                    startPressedUntil  = ageTicks + PRESS_TICKS;
                    skipWindowDeadline = ageTicks + SKIP_WINDOW_TICKS;
                    skipRequested      = false;
                    startClicks        = 1;
                    startTime          = System.currentTimeMillis();
                    clientSwing(mc);
                    startStage(1);
                } else {
                    handleRunningStartClick(mc);
                }
            } else if (!waitingForStart && hoveredButton >= 0) {
                pressedUntil[hoveredButton] = ageTicks + PRESS_TICKS;
                clientSwing(mc);
                handleClick(mc, hoveredButton);
            }
        }
    }

    private static void handleRunningStartClick(Minecraft mc) {
        startPressedUntil = ageTicks + PRESS_TICKS;
        clientSwing(mc);
        if (stage == 1 && !skipRequested && ageTicks <= skipWindowDeadline) {
            startClicks++;
            skipWindowDeadline = ageTicks + SKIP_WINDOW_TICKS;
            if (startClicks >= SKIP_CLICKS_REQUIRED) {
                skipRequested = true;
                if (!showingPattern) applySkip();
            }
        } else {
            resetForNewRound();
        }
    }

    private static void applySkip() {
        skipRequested = false;
        reshuffleSequence();
        startStage(2);
    }

    private static void clientSwing(Minecraft mc) {
        if (mc.player == null) return;
        ItemStack held = mc.player.getMainHandItem();
        SwingAnimation anim = held.isEmpty() ? SwingAnimation.DEFAULT : held.getInteractAnimation();
        mc.player.swingState.start(InteractionHand.MAIN_HAND, anim, mc.player.getModifiedSwingDuration(anim));
    }

    public static void playSolverSound() {
        SoundUtil.play(DataStore.settings.ssPracticeSolverSoundId,
                DataStore.settings.ssPracticeSolverVolume,
                DataStore.settings.ssPracticeSolverPitch, SoundEvents.EXPERIENCE_ORB_PICKUP);
    }

    public static void playCompletionSound() {
        SoundUtil.play(DataStore.settings.ssPracticeCompletionSoundId,
                DataStore.settings.ssPracticeCompletionVolume,
                DataStore.settings.ssPracticeCompletionPitch, SoundEvents.EXPERIENCE_ORB_PICKUP);
    }

    private static void handleClick(Minecraft mc, int idx) {
        if (clickIndex >= stageEnd) return;
        int expected = fullSequence.get(clickIndex);

        if (idx == expected) {
            clickIndex++;
            if (DataStore.settings.ssPracticeSolverSound) playSolverSound();
            if (clickIndex >= stageEnd) {
                if (stage >= 4) {
                    long ms = System.currentTimeMillis() - startTime;
                    if (ms <= 0) ErrorReport.alert("E1310", "Simon Says Practice", "run time=" + ms + "ms start=" + startTime + " pb=" + DataStore.simonSaysPB);
                    long prevPB = DataStore.simonSaysPB;
                    boolean isNewPB = prevPB < 0 || ms < prevPB;
                    if (isNewPB) {
                        DataStore.simonSaysPB = ms;
                        DataStore.savePbs();
                    }
                    long best = isNewPB ? ms : prevPB;
                    String message = "§fSimon Says Completed In §b" + formatTime(ms, false) + " §fseconds";
                    if (isNewPB) message += " §d§lPB!";
                    ChatUtil.msgHover(message, "§bPersonal Best §a" + formatTime(best, true));
                    if (DataStore.settings.ssPracticeCompletionSound) playCompletionSound();
                    resetForNewRound();
                } else {
                    startStage(stage + 1);
                }
            }
        } else {
            ChatUtil.msg("§cSimon Says Failed");
            resetForNewRound();
        }
    }

    private static void resetForNewRound() {
        showingPattern  = false;
        stage           = 0;
        stageEnd        = 0;
        clickIndex      = 0;
        waitingForStart = true;
        skipRequested   = false;
        reshuffleSequence();
        Arrays.fill(pressedUntil, 0);
        startPressedUntil = 0;
    }

    private static void reshuffleSequence() {
        List<Integer> pool = new ArrayList<>();
        for (int i = 0; i < COLS * ROWS; i++) if (gridValid[i]) pool.add(i);
        Collections.shuffle(pool);
        fullSequence.clear();
        fullSequence.addAll(pool.subList(0, Math.min(4, pool.size())));
    }

    private static String formatTime(long ms, boolean withSuffix) {
        return String.format(Locale.US, withSuffix ? "%d.%02ds" : "%d.%02d", ms / 1000, (ms % 1000) / 10);
    }

    private static void renderBlocks(LevelRenderContext ctx) {
        if (!active || structure.isEmpty()) return;

        Minecraft mc = Minecraft.getInstance();
        Vec3 cam = mc.gameRenderer.mainCamera().position();
        PoseStack ps = ctx.poseStack();
        ClientLevel level = mc.level;
        if (level == null) return;

        int n = structure.size();
        if (renderStates.length != n) {
            renderStates  = new BlockModelRenderState[n];
            renderSources = new BlockState[n];
        }
        BlockDisplayContext displayContext = null;
        for (int i = 0; i < n; i++) {
            Placement p = structure.get(i);
            BlockState state = stateFor(p);
            if (state.isAir()) continue;
            if (!level.getBlockState(p.pos).isAir()) continue;
            BlockModelRenderState renderState = renderStates[i];
            if (renderState == null) renderState = renderStates[i] = new BlockModelRenderState();
            if (renderSources[i] != state) {
                if (displayContext == null) displayContext = BlockDisplayContext.create();
                if (blockModels == null) blockModels = new BlockModelResolver(mc.getModelManager());
                blockModels.update(renderState, state, displayContext);
                renderSources[i] = state;
            }
            ps.pushPose();
            ps.translate(p.pos.getX() - cam.x, p.pos.getY() - cam.y, p.pos.getZ() - cam.z);
            renderState.submit(ps, ctx.submitNodeCollector(), 15728880, OverlayTexture.NO_OVERLAY, 0);
            ps.popPose();
        }
    }

    private static void renderHighlights(LevelRenderContext ctx) {
        if (!active || structure.isEmpty()) return;
        if (waitingForStart) return;
        SubmitNodeCollector out = ctx.submitNodeCollector();
        if (out == null) {
            ErrorReport.alert("E1315", "Simon Says Practice", "render collector is missing");
            return;
        }

        Vec3 cam = Minecraft.getInstance().gameRenderer.mainCamera().position();
        PoseStack ps = ctx.poseStack();
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);

        int max = Math.min(stageEnd, revealedHighlights());
        int c1 = DataStore.settings.ssSolverColor1;
        int c2 = DataStore.settings.ssSolverColor2;
        int c3 = DataStore.settings.ssSolverColor3;
        int at = clickIndex;
        RenderUtil.submit(out, ps, OVERLAY_FILL, "E726", "Simon Says Practice Render", (pose, vc) -> {
            Matrix4f matrix = pose.pose();
            if (at     < max) highlight(vc, matrix, fullSequence.get(at),     c1);
            if (at + 1 < max) highlight(vc, matrix, fullSequence.get(at + 1), c2);
            if (at + 2 < max) highlight(vc, matrix, fullSequence.get(at + 2), c3);
            if (at + 3 < max) highlight(vc, matrix, fullSequence.get(at + 3), c3);
        });
        ps.popPose();
    }

    private static void highlight(VertexConsumer vc, Matrix4f m, int gridIdx, int argb) {
        if (gridIdx < 0 || gridIdx >= gridWallPositions.size()) return;
        drawButtonWrap(vc, m, buttonHighlightAABB(gridWallPositions.get(gridIdx)), argb);
    }

    private static void drawButtonWrap(VertexConsumer vc, Matrix4f m, AABB box, int argb) {
        float a = ((argb >> 24) & 0xFF) / 255f;
        float r = ((argb >> 16) & 0xFF) / 255f;
        float g = ((argb >>  8) & 0xFF) / 255f;
        float b = ( argb        & 0xFF) / 255f;
        float x0 = (float) box.minX, y0 = (float) box.minY, z0 = (float) box.minZ;
        float x1 = (float) box.maxX, y1 = (float) box.maxY, z1 = (float) box.maxZ;

        vc.addVertex(m, x0, y0, z0).setColor(r, g, b, a);
        vc.addVertex(m, x1, y0, z0).setColor(r, g, b, a);
        vc.addVertex(m, x1, y0, z1).setColor(r, g, b, a);
        vc.addVertex(m, x0, y0, z1).setColor(r, g, b, a);
        vc.addVertex(m, x0, y1, z0).setColor(r, g, b, a);
        vc.addVertex(m, x0, y1, z1).setColor(r, g, b, a);
        vc.addVertex(m, x1, y1, z1).setColor(r, g, b, a);
        vc.addVertex(m, x1, y1, z0).setColor(r, g, b, a);
        if (facing != Direction.NORTH) {
            vc.addVertex(m, x0, y0, z0).setColor(r, g, b, a);
            vc.addVertex(m, x0, y1, z0).setColor(r, g, b, a);
            vc.addVertex(m, x1, y1, z0).setColor(r, g, b, a);
            vc.addVertex(m, x1, y0, z0).setColor(r, g, b, a);
        }
        if (facing != Direction.SOUTH) {
            vc.addVertex(m, x1, y0, z1).setColor(r, g, b, a);
            vc.addVertex(m, x1, y1, z1).setColor(r, g, b, a);
            vc.addVertex(m, x0, y1, z1).setColor(r, g, b, a);
            vc.addVertex(m, x0, y0, z1).setColor(r, g, b, a);
        }
        if (facing != Direction.WEST) {
            vc.addVertex(m, x0, y0, z1).setColor(r, g, b, a);
            vc.addVertex(m, x0, y1, z1).setColor(r, g, b, a);
            vc.addVertex(m, x0, y1, z0).setColor(r, g, b, a);
            vc.addVertex(m, x0, y0, z0).setColor(r, g, b, a);
        }
        if (facing != Direction.EAST) {
            vc.addVertex(m, x1, y0, z0).setColor(r, g, b, a);
            vc.addVertex(m, x1, y1, z0).setColor(r, g, b, a);
            vc.addVertex(m, x1, y1, z1).setColor(r, g, b, a);
            vc.addVertex(m, x1, y0, z1).setColor(r, g, b, a);
        }
    }

    private static BlockState stateFor(Placement p) {
        return switch (p.kind) {
            case OBSIDIAN         -> (showingPattern && p.gridIdx == currentPatternButton())
                                        ? Blocks.SEA_LANTERN.defaultBlockState()
                                        : Blocks.OBSIDIAN.defaultBlockState();
            case SEA_LANTERN      -> Blocks.SEA_LANTERN.defaultBlockState();
            case LANTERN_TRAPDOOR -> Blocks.IRON_TRAPDOOR.defaultBlockState()
                                        .setValue(BlockStateProperties.HORIZONTAL_FACING, structureFront)
                                        .setValue(BlockStateProperties.OPEN, true)
                                        .setValue(BlockStateProperties.HALF, Half.BOTTOM);
            case QUARTZ           -> Blocks.QUARTZ_BLOCK.defaultBlockState();
            case EMERALD          -> Blocks.EMERALD_BLOCK.defaultBlockState();
            case GRID_BUTTON      -> (showingPattern || p.gridIdx < 0 || !gridValid[p.gridIdx])
                                        ? Blocks.AIR.defaultBlockState()
                                        : wallButton(pressedUntil[p.gridIdx] > ageTicks);
            case START_BUTTON     -> wallButton(startPressedUntil > ageTicks);
        };
    }

    private static BlockState wallButton(boolean pressed) {
        return Blocks.STONE_BUTTON.defaultBlockState()
            .setValue(BlockStateProperties.ATTACH_FACE,       AttachFace.WALL)
            .setValue(BlockStateProperties.HORIZONTAL_FACING, structureFront)
            .setValue(BlockStateProperties.POWERED,           pressed);
    }
}
