package com.system22.feature.dungeon.render;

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
import com.system22.util.ChatUtil;
import com.system22.util.CosmeticName;
import com.system22.util.ItemUtil;
import com.system22.util.RenderUtil;
import com.system22.util.Roman;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.oit.OitPipelineSet;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix4f;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class GyroWandOverlay {

    private static final Pattern GRAVITY_STORM = Pattern.compile("-\\d+ Mana \\(Gravity Storm\\)");
    private static final Pattern MAGE_LEVEL    = Pattern.compile("\\(Mage ([IVXLCDM]+)\\)");
    private static final long    BASE_CD_MS    = 30_000L;
    private static final float   RADIUS        = 10f;
    private static final int     SEGMENTS      = 96;

    private static final float[] COS = new float[SEGMENTS + 1];
    private static final float[] SIN = new float[SEGMENTS + 1];

    static {
        for (int i = 0; i <= SEGMENTS; i++) {
            double t = (Math.PI * 2.0) * (i / (double) SEGMENTS);
            COS[i] = (float) Math.cos(t);
            SIN[i] = (float) Math.sin(t);
        }
    }

    private static long cooldownStart = 0L;

    private GyroWandOverlay() {}

    private static RenderPipeline buildFillPipeline(String name, DepthStencilState depth, boolean cull) {
        return RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
                .withVertexShader("core/position_color")
                .withFragmentShader("core/position_color")
                .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
                .withDepthStencilState(depth)
                .withCull(cull)
                .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
                .withPrimitiveTopology(PrimitiveTopology.QUADS)
                .withLocation(Identifier.fromNamespaceAndPath("system22", "pipeline/" + name))
                .build()
        );
    }

    private static RenderType makeType(String name, RenderPipeline pipeline, OitPipelineSet oit) {
        return RenderType.create("system22:" + name,
            RenderSetup.builder(pipeline).setOitPipelines(oit).createRenderSetup());
    }

    private static final DepthStencilState DEPTH_TEST    = new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false);
    private static final DepthStencilState NO_DEPTH_TEST = new DepthStencilState(CompareOp.ALWAYS_PASS, false);

    private static final RenderType GYRO_FILL_DEPTH        = makeType("gyro_fill_d",    buildFillPipeline("gyro_fill_d",    DEPTH_TEST,    false),
            RenderPipelines.OIT_DEBUG_QUADS);
    private static final RenderType GYRO_FILL_NODEPTH      = makeType("gyro_fill_nd",   RenderUtil.ESP_FILL_PIPELINE,
            RenderUtil.ESP_FILL_OIT);
    private static final RenderType GYRO_FILL_DEPTH_CULL   = makeType("gyro_fill_dc",   buildFillPipeline("gyro_fill_dc",   DEPTH_TEST,    true),
            RenderUtil.oitFill("system22_gyro_fill_dc", PrimitiveTopology.QUADS, true, true));
    private static final RenderType GYRO_FILL_NODEPTH_CULL = makeType("gyro_fill_ndc",  buildFillPipeline("gyro_fill_ndc",  NO_DEPTH_TEST, true),
            RenderUtil.oitFill("system22_gyro_fill_ndc", PrimitiveTopology.QUADS, true, false));

    public static void register() {
        LevelRenderEvents.COLLECT_SUBMITS.register(ErrorReport.collectSubmits("E729", "Gyro Wand Overlay", GyroWandOverlay::render));
    }

    public static void onChatMessage(String msg) {
        if (!DataStore.settings.gyroWandOverlay || ChatUtil.isPlayerChat(msg)) return;
        if (GRAVITY_STORM.matcher(ChatUtil.stripColor(msg)).find()) {
            cooldownStart = System.currentTimeMillis();
        }
    }

    public static void onWorldLoad()  { cooldownStart = 0L; }
    public static void onDisconnect() { cooldownStart = 0L; }

    private static boolean isHoldingWand() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return false;
        return "GYROKINETIC_WAND".equals(ItemUtil.skyblockId(mc.player.getMainHandItem()));
    }

    private static int cachedMageLevel = 0;
    private static long mageLevelAt = 0;

    private static int getMageLevel() {
        long now = System.currentTimeMillis();
        if (now - mageLevelAt >= 1000) {
            mageLevelAt = now;
            cachedMageLevel = scanMageLevel();
        }
        return cachedMageLevel;
    }

    private static int scanMageLevel() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.connection == null) return 0;
        for (PlayerInfo info : mc.player.connection.getOnlinePlayers()) {
            var comp = CosmeticName.rawTabName(info);
            String display = comp != null ? comp.getString() : info.getProfile().name();
            Matcher m = MAGE_LEVEL.matcher(ChatUtil.stripColor(display));
            if (m.find()) {
                int lvl = Roman.toInt(m.group(1));
                if (lvl > 0) return lvl;
            }
        }
        return 0;
    }

    private static long currentCooldownMs() {
        int level = getMageLevel();
        int reductionPct = Math.min(level, 50) / 2 + (level >= 50 ? 25 : 0);
        double mult = 1.0 - (reductionPct / 100.0);
        return (long) (BASE_CD_MS * mult);
    }

    private static BlockHitResult cachedHit;
    private static int cachedHitTick = Integer.MIN_VALUE;

    private static BlockHitResult raycastCached(double maxDist) {
        Minecraft mc = Minecraft.getInstance();
        int tick = mc.gui == null ? 0 : mc.gui.hud.getGuiTicks();
        if (tick != cachedHitTick) {
            cachedHitTick = tick;
            cachedHit = raycastBlock(maxDist);
        }
        return cachedHit;
    }

    private static BlockHitResult raycastBlock(double maxDist) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return null;
        Vec3 eye = mc.player.getEyePosition();
        Vec3 look = mc.player.getViewVector(1.0f);
        Vec3 end = eye.add(look.x * maxDist, look.y * maxDist, look.z * maxDist);
        ClipContext ctx = new ClipContext(eye, end,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player);
        BlockHitResult hit = mc.level.clip(ctx);
        if (hit.getType() != HitResult.Type.BLOCK) return null;
        return hit;
    }

    private static void render(LevelRenderContext ctx) {
        if (!DataStore.settings.gyroWandOverlay) return;
        if (!isHoldingWand()) return;
        SubmitNodeCollector out = ctx.submitNodeCollector();
        if (out == null) {
            ErrorReport.alert("E1414", "Gyro Wand Overlay", "render collector is missing");
            return;
        }
        BlockHitResult hit = raycastCached(25.0);
        if (hit == null) return;
        BlockPos block = hit.getBlockPos();
        Vec3 center = new Vec3(block.getX() + 0.5, block.getY() + 1.0, block.getZ() + 0.5);

        boolean onCd = (System.currentTimeMillis() - cooldownStart) < currentCooldownMs();
        int ringArgb = (DataStore.settings.gyroWandShowCd && onCd)
                ? DataStore.settings.gyroWandCdColor
                : DataStore.settings.gyroWandColor;
        int blockArgb = DataStore.settings.gyroWandBlockColor;

        Vec3 cam = Minecraft.getInstance().gameRenderer.mainCamera().position();
        PoseStack ps = ctx.poseStack();

        if (DataStore.settings.gyroWandBlock) {
            drawBlockHighlight(ps, out, cam, block, blockArgb,
                    DataStore.settings.gyroWandBlockDepth);
        }

        if (DataStore.settings.gyroWandFillArea) {
            drawFillDisc(ps, out, center.subtract(cam),
                    DataStore.settings.gyroWandColor, DataStore.settings.gyroWandDepth);
        }
        drawRing(ps, out, center.subtract(cam), ringArgb, DataStore.settings.gyroWandDepth);
    }

    private static void drawFillDisc(PoseStack ps, SubmitNodeCollector out,
                                     Vec3 offset, int argb, boolean depth) {
        ps.pushPose();
        ps.translate(offset.x, offset.y + 0.01, offset.z);
        RenderType type = depth ? GYRO_FILL_DEPTH : GYRO_FILL_NODEPTH;
        RenderUtil.submit(out, ps, type, "E729", "Gyro Wand Overlay", (pose, vc) -> {
            Matrix4f m = pose.pose();

            int a = (argb >> 24) & 0xFF;
            int r = (argb >> 16) & 0xFF;
            int g = (argb >>  8) & 0xFF;
            int b =  argb        & 0xFF;

            for (int i = 0; i < SEGMENTS; i++) {
                float x1 = COS[i] * RADIUS;
                float z1 = SIN[i] * RADIUS;
                float x2 = COS[i + 1] * RADIUS;
                float z2 = SIN[i + 1] * RADIUS;
                vc.addVertex(m, 0f, 0f, 0f).setColor(r, g, b, a);
                vc.addVertex(m, x1, 0f, z1).setColor(r, g, b, a);
                vc.addVertex(m, x2, 0f, z2).setColor(r, g, b, a);
                vc.addVertex(m, 0f, 0f, 0f).setColor(r, g, b, a);
            }
        });
        ps.popPose();
    }

    private static void drawRing(PoseStack ps, SubmitNodeCollector out,
                                 Vec3 offset, int argb, boolean depth) {
        ps.pushPose();
        ps.translate(offset.x, offset.y, offset.z);
        RenderType type = depth ? GYRO_FILL_DEPTH : GYRO_FILL_NODEPTH;
        RenderUtil.submit(out, ps, type, "E729", "Gyro Wand Overlay", (pose, vc) -> {
            Matrix4f m = pose.pose();

            int a = (argb >> 24) & 0xFF;
            int r = (argb >> 16) & 0xFF;
            int g = (argb >>  8) & 0xFF;
            int b =  argb        & 0xFF;

            float h  = DataStore.settings.gyroWandRingHeight;
            float tk = DataStore.settings.gyroWandLineThick;
            float rOut = RADIUS + tk * 0.5f;
            float rIn  = RADIUS - tk * 0.5f;
            for (int i = 0; i < SEGMENTS; i++) {
                float c1 = COS[i],     s1 = SIN[i];
                float c2 = COS[i + 1], s2 = SIN[i + 1];
                if (tk < 0.01f) {
                    vc.addVertex(m, c1 * RADIUS, 0f, s1 * RADIUS).setColor(r, g, b, a);
                    vc.addVertex(m, c2 * RADIUS, 0f, s2 * RADIUS).setColor(r, g, b, a);
                    vc.addVertex(m, c2 * RADIUS, h,  s2 * RADIUS).setColor(r, g, b, a);
                    vc.addVertex(m, c1 * RADIUS, h,  s1 * RADIUS).setColor(r, g, b, a);
                } else {
                    float x1o = c1 * rOut, z1o = s1 * rOut;
                    float x2o = c2 * rOut, z2o = s2 * rOut;
                    float x1i = c1 * rIn,  z1i = s1 * rIn;
                    float x2i = c2 * rIn,  z2i = s2 * rIn;
                    vc.addVertex(m, x1o, 0f, z1o).setColor(r, g, b, a);
                    vc.addVertex(m, x2o, 0f, z2o).setColor(r, g, b, a);
                    vc.addVertex(m, x2o, h,  z2o).setColor(r, g, b, a);
                    vc.addVertex(m, x1o, h,  z1o).setColor(r, g, b, a);
                    vc.addVertex(m, x1i, h,  z1i).setColor(r, g, b, a);
                    vc.addVertex(m, x2i, h,  z2i).setColor(r, g, b, a);
                    vc.addVertex(m, x2i, 0f, z2i).setColor(r, g, b, a);
                    vc.addVertex(m, x1i, 0f, z1i).setColor(r, g, b, a);
                    vc.addVertex(m, x1i, h, z1i).setColor(r, g, b, a);
                    vc.addVertex(m, x1o, h, z1o).setColor(r, g, b, a);
                    vc.addVertex(m, x2o, h, z2o).setColor(r, g, b, a);
                    vc.addVertex(m, x2i, h, z2i).setColor(r, g, b, a);
                    vc.addVertex(m, x2i, 0f, z2i).setColor(r, g, b, a);
                    vc.addVertex(m, x2o, 0f, z2o).setColor(r, g, b, a);
                    vc.addVertex(m, x1o, 0f, z1o).setColor(r, g, b, a);
                    vc.addVertex(m, x1i, 0f, z1i).setColor(r, g, b, a);
                }
            }
        });
        ps.popPose();
    }

    private static void drawBlockHighlight(PoseStack ps, SubmitNodeCollector out,
                                           Vec3 cam, BlockPos pos, int argb, boolean depth) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        VoxelShape shape =
                mc.level.getBlockState(pos).getCollisionShape(mc.level, pos);
        double x0, y0, z0, x1, y1, z1;
        if (shape.isEmpty()) {
            x0 = 0; y0 = 0; z0 = 0; x1 = 1; y1 = 1; z1 = 1;
        } else {
            AABB bb = shape.bounds();
            x0 = bb.minX; y0 = bb.minY; z0 = bb.minZ;
            x1 = bb.maxX; y1 = bb.maxY; z1 = bb.maxZ;
        }
        double inflate = 0.002;
        x0 -= inflate; y0 -= inflate; z0 -= inflate;
        x1 += inflate; y1 += inflate; z1 += inflate;

        ps.pushPose();
        ps.translate(pos.getX() - cam.x, pos.getY() - cam.y, pos.getZ() - cam.z);
        RenderType type = depth ? GYRO_FILL_DEPTH_CULL : GYRO_FILL_NODEPTH_CULL;
        AABB bb = new AABB(x0, y0, z0, x1, y1, z1);
        RenderUtil.submit(out, ps, type, "E729", "Gyro Wand Overlay", (pose, vc) -> {
            Matrix4f m = pose.pose();
            RenderUtil.fillBox(vc, m, bb, argb);
            outlineBarsBB(vc, m, (float) bb.minX, (float) bb.minY, (float) bb.minZ,
                                  (float) bb.maxX, (float) bb.maxY, (float) bb.maxZ, argb | 0xFF000000);
        });
        ps.popPose();
    }

    private static final float BLOCK_OUTLINE_THICK = 0.02f;

    private static void outlineBarsBB(VertexConsumer vc, Matrix4f m,
                                      float x0, float y0, float z0,
                                      float x1, float y1, float z1, int argb) {
        float t = BLOCK_OUTLINE_THICK;
        RenderUtil.fillBox(vc, m, x0,   y0,   z0,   x1,   y0+t, z0+t, argb);
        RenderUtil.fillBox(vc, m, x0,   y0,   z1-t, x1,   y0+t, z1, argb);
        RenderUtil.fillBox(vc, m, x0,   y0,   z0,   x0+t, y0+t, z1, argb);
        RenderUtil.fillBox(vc, m, x1-t, y0,   z0,   x1,   y0+t, z1, argb);
        RenderUtil.fillBox(vc, m, x0,   y1-t, z0,   x1,   y1,   z0+t, argb);
        RenderUtil.fillBox(vc, m, x0,   y1-t, z1-t, x1,   y1,   z1, argb);
        RenderUtil.fillBox(vc, m, x0,   y1-t, z0,   x0+t, y1,   z1, argb);
        RenderUtil.fillBox(vc, m, x1-t, y1-t, z0,   x1,   y1,   z1, argb);
        RenderUtil.fillBox(vc, m, x0,   y0,   z0,   x0+t, y1,   z0+t, argb);
        RenderUtil.fillBox(vc, m, x1-t, y0,   z0,   x1,   y1,   z0+t, argb);
        RenderUtil.fillBox(vc, m, x0,   y0,   z1-t, x0+t, y1,   z1, argb);
        RenderUtil.fillBox(vc, m, x1-t, y0,   z1-t, x1,   y1,   z1, argb);
    }
}
