package com.system22.feature.dungeon.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.system22.data.DataStore;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.OutputTarget;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class GyroWandOverlay {

    private static final Pattern GRAVITY_STORM = Pattern.compile("-\\d+ Mana \\(Gravity Storm\\)");
    private static final Pattern MAGE_LEVEL    = Pattern.compile("\\[Mage (\\d+)]");
    private static final long    BASE_CD_MS    = 30_000L;
    private static final float   RADIUS        = 10f;
    private static final int     SEGMENTS      = 96;

    private static long cooldownStart = 0L;

    private GyroWandOverlay() {}

    // ── Pipelines ───────────────────────────────────────────────────────────
    private static RenderPipeline buildFillPipeline(String name, DepthTestFunction depth, boolean cull) {
        return RenderPipelines.register(
            RenderPipeline.builder()
                .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
                .withUniform("Projection",        UniformType.UNIFORM_BUFFER)
                .withVertexShader("core/position_color")
                .withFragmentShader("core/position_color")
                .withBlend(BlendFunction.TRANSLUCENT)
                .withDepthTestFunction(depth)
                .withDepthWrite(false)
                .withCull(cull)
                .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS)
                .withLocation(Identifier.fromNamespaceAndPath("system22", "pipeline/" + name))
                .build()
        );
    }

    private static RenderPipeline buildLinesPipeline(String name, DepthTestFunction depth) {
        return RenderPipelines.register(
            RenderPipeline.builder()
                .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
                .withUniform("Projection",        UniformType.UNIFORM_BUFFER)
                .withVertexShader("core/position_color")
                .withFragmentShader("core/position_color")
                .withBlend(BlendFunction.TRANSLUCENT)
                .withDepthTestFunction(depth)
                .withDepthWrite(false)
                .withCull(false)
                .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.DEBUG_LINES)
                .withLocation(Identifier.fromNamespaceAndPath("system22", "pipeline/" + name))
                .build()
        );
    }

    private static RenderType makeType(String name, RenderPipeline pipeline) {
        return RenderType.create("system22:" + name,
            RenderSetup.builder(pipeline).setOutputTarget(OutputTarget.MAIN_TARGET).createRenderSetup());
    }

    // Both-sides versions for ring fence + disc.
    private static final RenderType GYRO_FILL_DEPTH    = makeType("gyro_fill_d",    buildFillPipeline("gyro_fill_d",    DepthTestFunction.LEQUAL_DEPTH_TEST, false));
    private static final RenderType GYRO_FILL_NODEPTH  = makeType("gyro_fill_nd",   buildFillPipeline("gyro_fill_nd",   DepthTestFunction.NO_DEPTH_TEST,     false));
    // Backface-culled versions for the block highlight — prevents overdraw chaos through walls.
    private static final RenderType GYRO_FILL_DEPTH_CULL    = makeType("gyro_fill_dc",  buildFillPipeline("gyro_fill_dc",  DepthTestFunction.LEQUAL_DEPTH_TEST, true));
    private static final RenderType GYRO_FILL_NODEPTH_CULL  = makeType("gyro_fill_ndc", buildFillPipeline("gyro_fill_ndc", DepthTestFunction.NO_DEPTH_TEST,     true));
    private static final RenderType GYRO_LINES_DEPTH   = makeType("gyro_lines_d",   buildLinesPipeline("gyro_lines_d",  DepthTestFunction.LEQUAL_DEPTH_TEST));
    private static final RenderType GYRO_LINES_NODEPTH = makeType("gyro_lines_nd",  buildLinesPipeline("gyro_lines_nd", DepthTestFunction.NO_DEPTH_TEST));

    // ── Registration ────────────────────────────────────────────────────────
    public static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(GyroWandOverlay::render);
    }

    public static void onChatMessage(String msg) {
        if (!DataStore.settings.gyroWandOverlay) return;
        if (GRAVITY_STORM.matcher(stripColors(msg)).find()) {
            cooldownStart = System.currentTimeMillis();
        }
    }

    public static void onWorldLoad()  { cooldownStart = 0L; }
    public static void onDisconnect() { cooldownStart = 0L; }

    private static String stripColors(String s) { return s.replaceAll("§.", ""); }

    private static boolean isHoldingWand() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return false;
        ItemStack stack = mc.player.getMainHandItem();
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        if (cd == null) return false;
        CompoundTag tag = cd.copyTag();
        String id = tag.getString("id")
                .or(() -> tag.getCompound("ExtraAttributes").flatMap(e -> e.getString("id")))
                .orElse("");
        return "GYROKINETIC_WAND".equals(id);
    }

    private static int getMageLevel() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.connection == null) return 0;
        String myName = mc.player.getGameProfile().name();
        for (PlayerInfo info : mc.player.connection.getOnlinePlayers()) {
            if (!myName.equals(info.getProfile().name())) continue;
            String display = info.getTabListDisplayName() != null
                    ? info.getTabListDisplayName().getString()
                    : info.getProfile().name();
            Matcher m = MAGE_LEVEL.matcher(stripColors(display));
            if (m.find()) {
                try { return Integer.parseInt(m.group(1)); } catch (NumberFormatException ignored) {}
            }
            break;
        }
        return 0;
    }

    private static long currentCooldownMs() {
        int level = getMageLevel();
        double reduction = 1.0 - 0.5 * (level / 100.0);
        return (long) (BASE_CD_MS * reduction);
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

    private static void render(WorldRenderContext ctx) {
        if (!DataStore.settings.gyroWandOverlay) return;
        if (!isHoldingWand()) return;
        if (!(ctx.consumers() instanceof MultiBufferSource.BufferSource buffers)) return;
        BlockHitResult hit = raycastBlock(25.0);
        if (hit == null) return;
        BlockPos block = hit.getBlockPos();
        Vec3 center = new Vec3(block.getX() + 0.5, block.getY() + 1.0, block.getZ() + 0.5);

        boolean onCd = (System.currentTimeMillis() - cooldownStart) < currentCooldownMs();
        // Ring color: when Show Cooldown is OFF, always use the single Gyro Range Color.
        // When ON, swap to Inactive while on cooldown, else Active (both live in the same fields).
        int ringArgb = (DataStore.settings.gyroWandShowCd && onCd)
                ? DataStore.settings.gyroWandCdColor
                : DataStore.settings.gyroWandColor;
        int blockArgb = DataStore.settings.gyroWandBlockColor;

        Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().position();
        PoseStack ps = ctx.matrices();

        if (DataStore.settings.gyroWandBlock) {
            drawBlockHighlight(ps, buffers, cam, block, blockArgb,
                    DataStore.settings.gyroWandBlockDepth);
        }

        if (DataStore.settings.gyroWandFillArea) {
            // Fill always uses the "active/only" color, regardless of cooldown state
            drawFillDisc(ps, buffers, center.subtract(cam),
                    DataStore.settings.gyroWandColor, DataStore.settings.gyroWandDepth);
        }
        drawRing(ps, buffers, center.subtract(cam), ringArgb, DataStore.settings.gyroWandDepth);
    }

    // Filled disc on the ground (triangle-fan as degenerate quads).
    private static void drawFillDisc(PoseStack ps, MultiBufferSource.BufferSource buffers,
                                     Vec3 offset, int argb, boolean depth) {
        ps.pushPose();
        ps.translate(offset.x, offset.y + 0.01, offset.z); // tiny lift to avoid z-fight
        RenderType type = depth ? GYRO_FILL_DEPTH : GYRO_FILL_NODEPTH;
        VertexConsumer vc = buffers.getBuffer(type);
        Matrix4f m = ps.last().pose();

        int a = (argb >> 24) & 0xFF;
        int r = (argb >> 16) & 0xFF;
        int g = (argb >>  8) & 0xFF;
        int b =  argb        & 0xFF;

        for (int i = 0; i < SEGMENTS; i++) {
            double t1 = (Math.PI * 2.0) * (i      / (double) SEGMENTS);
            double t2 = (Math.PI * 2.0) * ((i + 1)/ (double) SEGMENTS);
            float x1 = (float) (Math.cos(t1) * RADIUS);
            float z1 = (float) (Math.sin(t1) * RADIUS);
            float x2 = (float) (Math.cos(t2) * RADIUS);
            float z2 = (float) (Math.sin(t2) * RADIUS);
            // Triangle as degenerate quad (centre, p1, p2, centre)
            vc.addVertex(m, 0f, 0f, 0f).setColor(r, g, b, a);
            vc.addVertex(m, x1, 0f, z1).setColor(r, g, b, a);
            vc.addVertex(m, x2, 0f, z2).setColor(r, g, b, a);
            vc.addVertex(m, 0f, 0f, 0f).setColor(r, g, b, a);
        }

        buffers.endBatch(type);
        ps.popPose();
    }

    // Vertical "fence" cylinder shell at the perimeter — avoids z-fighting with uneven terrain.
    private static void drawRing(PoseStack ps, MultiBufferSource.BufferSource buffers,
                                 Vec3 offset, int argb, boolean depth) {
        ps.pushPose();
        ps.translate(offset.x, offset.y, offset.z);
        RenderType type = depth ? GYRO_FILL_DEPTH : GYRO_FILL_NODEPTH;
        VertexConsumer vc = buffers.getBuffer(type);
        Matrix4f m = ps.last().pose();

        int a = (argb >> 24) & 0xFF;
        int r = (argb >> 16) & 0xFF;
        int g = (argb >>  8) & 0xFF;
        int b =  argb        & 0xFF;

        float h  = DataStore.settings.gyroWandRingHeight;  // 0..1 → 0..1 block tall
        float tk = DataStore.settings.gyroWandLineThick;   // 0..1 → 0..1 block radial
        float rOut = RADIUS + tk * 0.5f;
        float rIn  = RADIUS - tk * 0.5f;
        for (int i = 0; i < SEGMENTS; i++) {
            double t1 = (Math.PI * 2.0) * (i      / (double) SEGMENTS);
            double t2 = (Math.PI * 2.0) * ((i + 1)/ (double) SEGMENTS);
            float c1 = (float) Math.cos(t1), s1 = (float) Math.sin(t1);
            float c2 = (float) Math.cos(t2), s2 = (float) Math.sin(t2);
            if (tk < 0.01f) {
                // Degenerate to a single vertical wall when thickness is zero
                vc.addVertex(m, c1 * RADIUS, 0f, s1 * RADIUS).setColor(r, g, b, a);
                vc.addVertex(m, c2 * RADIUS, 0f, s2 * RADIUS).setColor(r, g, b, a);
                vc.addVertex(m, c2 * RADIUS, h,  s2 * RADIUS).setColor(r, g, b, a);
                vc.addVertex(m, c1 * RADIUS, h,  s1 * RADIUS).setColor(r, g, b, a);
            } else {
                // Hollow tube: outer wall, inner wall, top cap, bottom cap
                float x1o = c1 * rOut, z1o = s1 * rOut;
                float x2o = c2 * rOut, z2o = s2 * rOut;
                float x1i = c1 * rIn,  z1i = s1 * rIn;
                float x2i = c2 * rIn,  z2i = s2 * rIn;
                // outer wall
                vc.addVertex(m, x1o, 0f, z1o).setColor(r, g, b, a);
                vc.addVertex(m, x2o, 0f, z2o).setColor(r, g, b, a);
                vc.addVertex(m, x2o, h,  z2o).setColor(r, g, b, a);
                vc.addVertex(m, x1o, h,  z1o).setColor(r, g, b, a);
                // inner wall (reverse wind)
                vc.addVertex(m, x1i, h,  z1i).setColor(r, g, b, a);
                vc.addVertex(m, x2i, h,  z2i).setColor(r, g, b, a);
                vc.addVertex(m, x2i, 0f, z2i).setColor(r, g, b, a);
                vc.addVertex(m, x1i, 0f, z1i).setColor(r, g, b, a);
                // top cap
                vc.addVertex(m, x1i, h, z1i).setColor(r, g, b, a);
                vc.addVertex(m, x1o, h, z1o).setColor(r, g, b, a);
                vc.addVertex(m, x2o, h, z2o).setColor(r, g, b, a);
                vc.addVertex(m, x2i, h, z2i).setColor(r, g, b, a);
                // bottom cap
                vc.addVertex(m, x2i, 0f, z2i).setColor(r, g, b, a);
                vc.addVertex(m, x2o, 0f, z2o).setColor(r, g, b, a);
                vc.addVertex(m, x1o, 0f, z1o).setColor(r, g, b, a);
                vc.addVertex(m, x1i, 0f, z1i).setColor(r, g, b, a);
            }
        }

        buffers.endBatch(type);
        ps.popPose();
    }

    // 3D cube + outline using the block's actual collision shape.
    // depth = true → respects walls; depth = false → ESP (through walls).
    // Outline always at full alpha; picker alpha only affects the fill.
    // Backface culling is enabled so ESP mode doesn't overdraw itself into a noisy blob.
    private static void drawBlockHighlight(PoseStack ps, MultiBufferSource.BufferSource buffers,
                                           Vec3 cam, BlockPos pos, int argb, boolean depth) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        // Pull actual shape bounds — slab = half-height, stairs = lower bbox, etc.
        // Fall back to full block when shape is empty (e.g. air / non-collidable).
        net.minecraft.world.phys.shapes.VoxelShape shape =
                mc.level.getBlockState(pos).getCollisionShape(mc.level, pos);
        double x0, y0, z0, x1, y1, z1;
        if (shape.isEmpty()) {
            x0 = 0; y0 = 0; z0 = 0; x1 = 1; y1 = 1; z1 = 1;
        } else {
            net.minecraft.world.phys.AABB bb = shape.bounds();
            x0 = bb.minX; y0 = bb.minY; z0 = bb.minZ;
            x1 = bb.maxX; y1 = bb.maxY; z1 = bb.maxZ;
        }
        // Tiny outward inflate so the highlight beats z-fighting on the depth path
        // and reads as "around" the block rather than perfectly coincident with it.
        double inflate = 0.002;
        x0 -= inflate; y0 -= inflate; z0 -= inflate;
        x1 += inflate; y1 += inflate; z1 += inflate;

        ps.pushPose();
        ps.translate(pos.getX() - cam.x, pos.getY() - cam.y, pos.getZ() - cam.z);
        Matrix4f m = ps.last().pose();

        int a = (argb >> 24) & 0xFF;
        int r = (argb >> 16) & 0xFF;
        int g = (argb >>  8) & 0xFF;
        int b =  argb        & 0xFF;

        RenderType type = depth ? GYRO_FILL_DEPTH_CULL : GYRO_FILL_NODEPTH_CULL;
        VertexConsumer vc = buffers.getBuffer(type);
        fillBox(vc, m, (float) x0, (float) y0, (float) z0,
                       (float) x1, (float) y1, (float) z1, r, g, b, a);
        outlineBarsBB(vc, m, (float) x0, (float) y0, (float) z0,
                              (float) x1, (float) y1, (float) z1, r, g, b, 0xFF);
        buffers.endBatch(type);
        ps.popPose();
    }

    // Block-outline edge thickness — hardcoded, independent of the slider.
    private static final float BLOCK_OUTLINE_THICK = 0.02f;

    // 12 thin filled boxes — one per edge of an arbitrary AABB.
    private static void outlineBarsBB(VertexConsumer vc, Matrix4f m,
                                      float x0, float y0, float z0,
                                      float x1, float y1, float z1,
                                      int r, int g, int b, int a) {
        float t = BLOCK_OUTLINE_THICK;
        // Bottom ring (y=y0)
        fillBox(vc, m, x0,   y0,   z0,   x1,   y0+t, z0+t, r, g, b, a); // -Z bottom
        fillBox(vc, m, x0,   y0,   z1-t, x1,   y0+t, z1,   r, g, b, a); // +Z bottom
        fillBox(vc, m, x0,   y0,   z0,   x0+t, y0+t, z1,   r, g, b, a); // -X bottom
        fillBox(vc, m, x1-t, y0,   z0,   x1,   y0+t, z1,   r, g, b, a); // +X bottom
        // Top ring (y=y1)
        fillBox(vc, m, x0,   y1-t, z0,   x1,   y1,   z0+t, r, g, b, a); // -Z top
        fillBox(vc, m, x0,   y1-t, z1-t, x1,   y1,   z1,   r, g, b, a); // +Z top
        fillBox(vc, m, x0,   y1-t, z0,   x0+t, y1,   z1,   r, g, b, a); // -X top
        fillBox(vc, m, x1-t, y1-t, z0,   x1,   y1,   z1,   r, g, b, a); // +X top
        // Vertical pillars
        fillBox(vc, m, x0,   y0,   z0,   x0+t, y1,   z0+t, r, g, b, a); // -X -Z
        fillBox(vc, m, x1-t, y0,   z0,   x1,   y1,   z0+t, r, g, b, a); // +X -Z
        fillBox(vc, m, x0,   y0,   z1-t, x0+t, y1,   z1,   r, g, b, a); // -X +Z
        fillBox(vc, m, x1-t, y0,   z1-t, x1,   y1,   z1,   r, g, b, a); // +X +Z
    }

    private static void fillBox(VertexConsumer vc, Matrix4f m,
                                float x0, float y0, float z0,
                                float x1, float y1, float z1,
                                int r, int g, int b, int a) {
        // -Y
        vc.addVertex(m, x0, y0, z0).setColor(r, g, b, a);
        vc.addVertex(m, x1, y0, z0).setColor(r, g, b, a);
        vc.addVertex(m, x1, y0, z1).setColor(r, g, b, a);
        vc.addVertex(m, x0, y0, z1).setColor(r, g, b, a);
        // +Y
        vc.addVertex(m, x0, y1, z0).setColor(r, g, b, a);
        vc.addVertex(m, x0, y1, z1).setColor(r, g, b, a);
        vc.addVertex(m, x1, y1, z1).setColor(r, g, b, a);
        vc.addVertex(m, x1, y1, z0).setColor(r, g, b, a);
        // -Z
        vc.addVertex(m, x0, y0, z0).setColor(r, g, b, a);
        vc.addVertex(m, x0, y1, z0).setColor(r, g, b, a);
        vc.addVertex(m, x1, y1, z0).setColor(r, g, b, a);
        vc.addVertex(m, x1, y0, z0).setColor(r, g, b, a);
        // +Z
        vc.addVertex(m, x1, y0, z1).setColor(r, g, b, a);
        vc.addVertex(m, x1, y1, z1).setColor(r, g, b, a);
        vc.addVertex(m, x0, y1, z1).setColor(r, g, b, a);
        vc.addVertex(m, x0, y0, z1).setColor(r, g, b, a);
        // -X
        vc.addVertex(m, x0, y0, z1).setColor(r, g, b, a);
        vc.addVertex(m, x0, y1, z1).setColor(r, g, b, a);
        vc.addVertex(m, x0, y1, z0).setColor(r, g, b, a);
        vc.addVertex(m, x0, y0, z0).setColor(r, g, b, a);
        // +X
        vc.addVertex(m, x1, y0, z0).setColor(r, g, b, a);
        vc.addVertex(m, x1, y1, z0).setColor(r, g, b, a);
        vc.addVertex(m, x1, y1, z1).setColor(r, g, b, a);
        vc.addVertex(m, x1, y0, z1).setColor(r, g, b, a);
    }

}
