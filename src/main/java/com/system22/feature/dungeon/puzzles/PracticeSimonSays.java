package com.system22.feature.dungeon.puzzles;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.system22.data.DataStore;
import com.system22.util.ChatUtil;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.rendertype.OutputTarget;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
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

public class PracticeSimonSays {

    // ── Geometry constants ─────────────────────────────────────────────────
    private static final int    COLS         = 4;
    private static final int    ROWS         = 4;
    private static final double DISTANCE     = 4.0;
    private static final double CLOSE_DIST   = 12.0;

    // Pattern timing (mirrors BladeMasterGabe/blade-addons PracticeSS "realistic" mode)
    private static final int    TICKS_PER             = 8;
    private static final int    START_WAIT            = 6;
    private static final int    LAST_FLASH_BONUS      = 9;
    private static final int    LAST_FLASH_BONUS_LOW  = 4;
    private static final int    PRESS_TICKS           = 10;

    // Triple-skip: pressing start 3 times total within this many ticks (~500ms) jumps to stage 2
    private static final int    SKIP_WINDOW_TICKS     = 10;
    private static final int    SKIP_CLICKS_REQUIRED  = 3;

    // Wall stone-button mesh footprint (vanilla 6×4×2 px)
    private static final double BTN_HALF_W        = 0.375 / 2.0;   // 6 px wide along the wall
    private static final double BTN_HALF_H        = 0.25  / 2.0;   // 4 px tall
    private static final double BTN_DEPTH         = 0.125;          // 2 px out from wall
    private static final double CLICK_PAD         = 0.025;
    private static final double HIGHLIGHT_INFLATE = 0.012;

    // ── Solver highlight colors (ARGB) — pulled live from settings so the dev
    //    color picker can override them on the fly. Defaults: green/orange/red.

    // ── Highlight pipeline: depth-tested, depth-write ON so subsequent block
    //    geometry can't paint over the colored buttons. Same style as Gizmos
    //    highlights in WaypointTest but using our own pipeline so we control
    //    the buffer-flush ordering precisely.
    private static final RenderPipeline OVERLAY_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder()
            .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
            .withUniform("Projection",        UniformType.UNIFORM_BUFFER)
            .withVertexShader("core/position_color")
            .withFragmentShader("core/position_color")
            .withBlend(BlendFunction.TRANSLUCENT)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(true)
            .withCull(false)
            .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS)
            .withLocation(Identifier.fromNamespaceAndPath("system22", "pipeline/simon_overlay"))
            .build()
    );

    private static final RenderType OVERLAY_FILL = RenderType.create(
        "system22:simon_overlay",
        RenderSetup.builder(OVERLAY_PIPELINE)
            .setOutputTarget(OutputTarget.MAIN_TARGET)
            .createRenderSetup()
    );

    // ── Structure description ──────────────────────────────────────────────
    private enum BlockKind { OBSIDIAN, SEA_LANTERN, LANTERN_TRAPDOOR, QUARTZ, EMERALD, GRID_BUTTON, START_BUTTON }
    private record Placement(BlockPos pos, BlockKind kind, int gridIdx) {}

    // ── Runtime state ──────────────────────────────────────────────────────
    private static boolean   active          = false;
    private static boolean   waitingForStart = false;
    private static Vec3      activatedAt     = null;
    private static Direction facing          = null;
    private static Direction structureFront  = null;

    private static final List<Placement> structure         = new ArrayList<>();
    private static final List<AABB>      clickBoxes        = new ArrayList<>();
    private static final List<BlockPos>  gridWallPositions = new ArrayList<>();
    private static AABB                  startClickbox     = null;
    private static final List<Integer>   fullSequence      = new ArrayList<>();

    private static int stage      = 0;
    private static int stageEnd   = 0;
    private static int clickIndex = 0;

    private static boolean showingPattern   = false;
    private static int     patternTick      = 0;
    private static int     patternTotal     = 0;
    private static int     patternStartWait = 0;

    // Triple-skip state — 3 total start clicks within SKIP_WINDOW_TICKS jumps to stage 2
    private static boolean skipRequested      = false;
    private static int     skipWindowDeadline = 0;
    private static int     startClicks        = 0;

    private static long    startTime     = 0L;
    private static int     hoveredButton = -1;
    private static boolean hoveredStart  = false;

    private static int ageTicks = 0;
    private static final int[] pressedUntil = new int[COLS * ROWS];
    private static int startPressedUntil = 0;

    /** Per-grid validity — false when that obsidian position overlaps a real world block. */
    private static final boolean[] gridValid = new boolean[COLS * ROWS];

    // ── Public API ─────────────────────────────────────────────────────────

    public static boolean isActive() { return active; }
    public static int getStage() { return stage; }

    public static void register() {
        ClientTickEvents.START_CLIENT_TICK.register(PracticeSimonSays::tick);
        WorldRenderEvents.AFTER_ENTITIES.register(PracticeSimonSays::renderBlocks);
        WorldRenderEvents.AFTER_ENTITIES.register(PracticeSimonSays::renderHighlights);
    }

    public static void toggle() {
        if (!DataStore.settings.simonSaysPractice) return;
        if (active) deactivate();
        else        activate();
    }

    // ── Activate / deactivate ──────────────────────────────────────────────

    private static void activate() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        facing         = mc.player.getDirection();
        structureFront = facing.getOpposite();
        activatedAt    = mc.player.position();

        buildStructure(mc.player.getEyePosition());

        // Refuse to activate unless ALL 16 grid cells are clear — partial setups
        // would cut off buttons.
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
    }

    // ── Geometry ───────────────────────────────────────────────────────────

    private static void buildStructure(Vec3 eye) {
        structure.clear();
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

                // A grid cell is "valid" only if its obsidian wall position is air.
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

    // ── Stage logic ────────────────────────────────────────────────────────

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

    /**
     * How many sea-lantern flashes have been "revealed" so far.
     * A reveal happens 1 tick AFTER a sea lantern starts flashing, and the highlight
     * stays through the rest of the round. During input phase, all are revealed.
     */
    private static int revealedHighlights() {
        if (!showingPattern) return stageEnd;
        int t = patternTick - patternStartWait;
        if (t < 1) return 0;
        return Math.min((t - 1) / TICKS_PER + 1, stageEnd);
    }

    // ── Tick ───────────────────────────────────────────────────────────────

    private static void tick(Minecraft mc) {
        if (!active || mc.player == null) return;
        ageTicks++;

        if (activatedAt != null && mc.player.position().distanceTo(activatedAt) > CLOSE_DIST) {
            deactivate();
            return;
        }

        Vec3 eye  = mc.player.getEyePosition();
        Vec3 look = mc.player.getLookAngle();
        Vec3 far  = eye.add(look.scale(8.0));
        boolean hoverStart = startClickbox != null && startClickbox.clip(eye, far).isPresent();

        if (showingPattern) {
            patternTick++;
            if (hoverStart && mc.options.keyUse.consumeClick()) {
                handlePatternStartClick(mc);
                if (!showingPattern) return; // reset happened — bail out of pattern bookkeeping
            }
            if (patternTick >= patternTotal) {
                showingPattern = false;
                if (skipRequested) {
                    skipRequested = false;
                    reshuffleSequence();
                    startStage(2);
                }
            }
            return;
        }

        hoveredButton = -1;
        hoveredStart  = hoverStart;

        // Grid button hover only when start isn't being hovered (no overlap in practice,
        // but be defensive in case they ever do).
        if (!hoveredStart && !waitingForStart) {
            for (int i = 0; i < clickBoxes.size(); i++) {
                if (!gridValid[i]) continue;
                if (clickBoxes.get(i).clip(eye, far).isPresent()) { hoveredButton = i; break; }
            }
        }

        if (mc.options.keyUse.consumeClick()) {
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
                    // Mid-round start click — reset back to waiting state.
                    startPressedUntil = ageTicks + PRESS_TICKS;
                    clientSwing(mc);
                    resetForNewRound();
                }
            } else if (!waitingForStart && hoveredButton >= 0) {
                pressedUntil[hoveredButton] = ageTicks + PRESS_TICKS;
                clientSwing(mc);
                handleClick(mc, hoveredButton);
            }
        }
    }

    /** Start-button right-click during showingPattern: either count toward a skip, or reset. */
    private static void handlePatternStartClick(Minecraft mc) {
        startPressedUntil = ageTicks + PRESS_TICKS;
        clientSwing(mc);
        if (stage == 1 && !skipRequested && ageTicks <= skipWindowDeadline) {
            startClicks++;
            if (startClicks >= SKIP_CLICKS_REQUIRED) skipRequested = true;
        } else {
            resetForNewRound();
        }
    }

    /** Local-only swing — no ServerboundSwingPacket is sent. */
    private static void clientSwing(Minecraft mc) {
        if (mc.player == null) return;
        mc.player.swinging    = true;
        mc.player.swingingArm = InteractionHand.MAIN_HAND;
        mc.player.swingTime   = -1;
    }

    // Legacy chat-command helpers — now write to DataStore.settings so the
    // chat command and the in-game config screen stay in sync.
    public static boolean setCustomSound(String id) {
        try {
            Identifier.parse(id);
            DataStore.settings.ssPracticeSolverSoundId = id;
            DataStore.saveSettings();
            return true;
        } catch (Exception e) {
            return false;
        }
    }
    public static void   setCustomPitch(float p)  { DataStore.settings.ssPracticeSolverPitch  = p; DataStore.saveSettings(); }
    public static void   setCustomVolume(float v) { DataStore.settings.ssPracticeSolverVolume = v; DataStore.saveSettings(); }
    public static String getCustomSoundId()       { return DataStore.settings.ssPracticeSolverSoundId; }
    public static float  getCustomPitch()         { return DataStore.settings.ssPracticeSolverPitch; }
    public static float  getCustomVolume()        { return DataStore.settings.ssPracticeSolverVolume; }

    private static SoundEvent resolveSound(String id) {
        try {
            Identifier loc = Identifier.tryParse(id);
            if (loc == null) return null;
            return BuiltInRegistries.SOUND_EVENT.getOptional(loc).orElse(null);
        } catch (Throwable t) {
            return null;
        }
    }

    private static void playSound(Minecraft mc, String id, float vol, float pitch) {
        SoundEvent sound = resolveSound(id);
        if (sound == null) sound = SoundEvents.EXPERIENCE_ORB_PICKUP;
        float v = Math.max(0f, Math.min(1f, vol));
        float p = Math.max(0.1f, Math.min(1f, pitch)); // MC mutes very low pitches
        mc.getSoundManager().play(SimpleSoundInstance.forUI(sound, p, v));
    }

    public static void playSolverSound() {
        playSound(Minecraft.getInstance(),
                DataStore.settings.ssPracticeSolverSoundId,
                DataStore.settings.ssPracticeSolverVolume,
                DataStore.settings.ssPracticeSolverPitch);
    }

    public static void playCompletionSound() {
        playSound(Minecraft.getInstance(),
                DataStore.settings.ssPracticeCompletionSoundId,
                DataStore.settings.ssPracticeCompletionVolume,
                DataStore.settings.ssPracticeCompletionPitch);
    }

    private static void handleClick(Minecraft mc, int idx) {
        if (clickIndex >= stageEnd) return;
        int expected = fullSequence.get(clickIndex);

        if (idx == expected) {
            clickIndex++;
            if (DataStore.settings.ssPracticeSolverSound) playSolverSound();
            if (clickIndex >= stageEnd) {
                if (stage >= 5) {
                    long ms = System.currentTimeMillis() - startTime;
                    long prevPB = DataStore.simonSaysPB;
                    boolean isNewPB = prevPB < 0 || ms < prevPB;
                    if (isNewPB) {
                        DataStore.simonSaysPB = ms;
                        DataStore.saveData();
                    }
                    String message = isNewPB
                        ? "§fSimon Says Completed In §b" + formatTime(ms) + "! §dPB!"
                        : "§fSimon Says Completed In §b" + formatTime(ms) + "! §f(§d" + formatTime(prevPB) + "§f)";
                    ChatUtil.msg(message);
                    if (DataStore.settings.ssPracticeCompletionSound) playCompletionSound();
                    resetForNewRound();
                } else {
                    startStage(stage + 1);
                }
            }
        } else {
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
        fullSequence.addAll(pool.subList(0, Math.min(5, pool.size())));
    }

    private static String formatTime(long ms) {
        return String.format("%d.%02ds", ms / 1000, (ms % 1000) / 10);
    }

    // ── Render ─────────────────────────────────────────────────────────────

    private static void renderBlocks(WorldRenderContext ctx) {
        if (!active || structure.isEmpty()) return;
        if (!(ctx.consumers() instanceof MultiBufferSource.BufferSource buffers)) return;

        Minecraft mc = Minecraft.getInstance();
        BlockRenderDispatcher dispatcher = mc.getBlockRenderer();
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        PoseStack ps = ctx.matrices();
        ClientLevel level = mc.level;

        for (Placement p : structure) {
            BlockState state = stateFor(p);
            if (state.isAir()) continue;
            if (level != null && !level.getBlockState(p.pos).isAir()) continue;
            ps.pushPose();
            ps.translate(p.pos.getX() - cam.x, p.pos.getY() - cam.y, p.pos.getZ() - cam.z);
            dispatcher.renderSingleBlock(state, ps, buffers, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            ps.popPose();
        }
    }

    private static void renderHighlights(WorldRenderContext ctx) {
        if (!active || structure.isEmpty()) return;
        if (waitingForStart) return;
        if (!(ctx.consumers() instanceof MultiBufferSource.BufferSource buffers)) return;

        // Force-flush block batches so the buttons/obsidian are ON SCREEN before our
        // depth-writing overlay claims those pixels. Without this, the overlay would
        // draw first, claim depth, and the later block flush would fail LEQUAL —
        // making the highlight look "see-through to the sky".
        // BlockRenderDispatcher.renderSingleBlock writes to Sheets.cutoutBlockSheet
        // (most blocks) or Sheets.translucentBlockItemSheet (translucent ones).
        buffers.endBatch(Sheets.cutoutBlockSheet());
        buffers.endBatch(Sheets.translucentBlockItemSheet());

        Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().position();
        PoseStack ps = ctx.matrices();
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f matrix = ps.last().pose();
        VertexConsumer vc = buffers.getBuffer(OVERLAY_FILL);

        // Window of up to 3 highlights starting at clickIndex.
        // During the pattern phase the upper bound is the reveal count (sea lanterns
        // flashed so far). After the pattern it caps at stageEnd.
        int max = Math.min(stageEnd, revealedHighlights());
        int c1 = DataStore.settings.ssSolverColor1;
        int c2 = DataStore.settings.ssSolverColor2;
        int c3 = DataStore.settings.ssSolverColor3;
        if (clickIndex     < max) highlight(vc, matrix, fullSequence.get(clickIndex),     c1);
        if (clickIndex + 1 < max) highlight(vc, matrix, fullSequence.get(clickIndex + 1), c2);
        if (clickIndex + 2 < max) highlight(vc, matrix, fullSequence.get(clickIndex + 2), c3);
        if (clickIndex + 3 < max) highlight(vc, matrix, fullSequence.get(clickIndex + 3), c3);
        if (clickIndex + 4 < max) highlight(vc, matrix, fullSequence.get(clickIndex + 4), c3);

        buffers.endBatch(OVERLAY_FILL);
        ps.popPose();
    }

    private static void highlight(VertexConsumer vc, Matrix4f m, int gridIdx, int argb) {
        if (gridIdx < 0 || gridIdx >= gridWallPositions.size()) return;
        drawButtonWrap(vc, m, buttonHighlightAABB(gridWallPositions.get(gridIdx)), argb);
    }

    /**
     * Render 5 faces of the highlight box — every side EXCEPT the one touching the obsidian.
     * That back face direction is {@code facing} (it points away from the player, into the wall).
     */
    private static void drawButtonWrap(VertexConsumer vc, Matrix4f m, AABB box, int argb) {
        float a = ((argb >> 24) & 0xFF) / 255f;
        float r = ((argb >> 16) & 0xFF) / 255f;
        float g = ((argb >>  8) & 0xFF) / 255f;
        float b = ( argb        & 0xFF) / 255f;
        float x0 = (float) box.minX, y0 = (float) box.minY, z0 = (float) box.minZ;
        float x1 = (float) box.maxX, y1 = (float) box.maxY, z1 = (float) box.maxZ;

        // -Y bottom
        vc.addVertex(m, x0, y0, z0).setColor(r, g, b, a);
        vc.addVertex(m, x1, y0, z0).setColor(r, g, b, a);
        vc.addVertex(m, x1, y0, z1).setColor(r, g, b, a);
        vc.addVertex(m, x0, y0, z1).setColor(r, g, b, a);
        // +Y top
        vc.addVertex(m, x0, y1, z0).setColor(r, g, b, a);
        vc.addVertex(m, x0, y1, z1).setColor(r, g, b, a);
        vc.addVertex(m, x1, y1, z1).setColor(r, g, b, a);
        vc.addVertex(m, x1, y1, z0).setColor(r, g, b, a);
        // -Z (skip if back face points NORTH)
        if (facing != Direction.NORTH) {
            vc.addVertex(m, x0, y0, z0).setColor(r, g, b, a);
            vc.addVertex(m, x0, y1, z0).setColor(r, g, b, a);
            vc.addVertex(m, x1, y1, z0).setColor(r, g, b, a);
            vc.addVertex(m, x1, y0, z0).setColor(r, g, b, a);
        }
        // +Z (skip if back face points SOUTH)
        if (facing != Direction.SOUTH) {
            vc.addVertex(m, x1, y0, z1).setColor(r, g, b, a);
            vc.addVertex(m, x1, y1, z1).setColor(r, g, b, a);
            vc.addVertex(m, x0, y1, z1).setColor(r, g, b, a);
            vc.addVertex(m, x0, y0, z1).setColor(r, g, b, a);
        }
        // -X (skip if back face points WEST)
        if (facing != Direction.WEST) {
            vc.addVertex(m, x0, y0, z1).setColor(r, g, b, a);
            vc.addVertex(m, x0, y1, z1).setColor(r, g, b, a);
            vc.addVertex(m, x0, y1, z0).setColor(r, g, b, a);
            vc.addVertex(m, x0, y0, z0).setColor(r, g, b, a);
        }
        // +X (skip if back face points EAST)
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
