package com.system22.feature.dev;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.vertex.*;
import com.system22.util.DevMode;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.OutputTarget;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public class WaypointTest {

    public static boolean enabled    = false;
    public static boolean espEnabled = false;

    private static final float[][] COLORS = {
        { 1.00f, 0.00f, 0.00f }, // red
        { 1.00f, 0.50f, 0.00f }, // orange
        { 1.00f, 1.00f, 0.00f }, // yellow
        { 0.00f, 1.00f, 0.00f }, // green
        { 0.00f, 0.30f, 1.00f }, // blue
        { 0.60f, 0.00f, 1.00f }, // purple
        { 0.60f, 0.60f, 0.60f }, // grey
        { 0.15f, 0.15f, 0.15f }, // black
    };

    private static final float[] OPACITIES = { 0.10f, 0.25f, 0.50f, 0.75f, 1.00f };

    private static final RenderPipeline ESP_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder()
            .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
            .withUniform("Projection",        UniformType.UNIFORM_BUFFER)
            .withVertexShader("core/position_color")
            .withFragmentShader("core/position_color")
            .withBlend(BlendFunction.TRANSLUCENT)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS)
            .withLocation(Identifier.fromNamespaceAndPath("system22", "pipeline/esp_fill"))
            .build()
    );

    private static final RenderType ESP_FILL = RenderType.create(
        "system22:esp_fill",
        RenderSetup.builder(ESP_PIPELINE)
            .setOutputTarget(OutputTarget.MAIN_TARGET)
            .createRenderSetup()
    );

    private static final RenderPipeline ESP_OUTLINE_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder()
            .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
            .withUniform("Projection",        UniformType.UNIFORM_BUFFER)
            .withVertexShader("core/position_color")
            .withFragmentShader("core/position_color")
            .withBlend(BlendFunction.TRANSLUCENT)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .withCull(false)
            .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.DEBUG_LINES)
            .withLocation(Identifier.fromNamespaceAndPath("system22", "pipeline/esp_outline"))
            .build()
    );

    private static final RenderType ESP_OUTLINE = RenderType.create(
        "system22:esp_outline",
        RenderSetup.builder(ESP_OUTLINE_PIPELINE)
            .setOutputTarget(OutputTarget.MAIN_TARGET)
            .createRenderSetup()
    );

    public static void register() {
        WorldRenderEvents.BEFORE_DEBUG_RENDER.register(WaypointTest::renderHighlight);
        WorldRenderEvents.AFTER_ENTITIES.register(WaypointTest::renderEsp);
    }

    private static void renderHighlight(WorldRenderContext ctx) {
        if (!enabled || !DevMode.isActive()) return;
        if (Minecraft.getInstance().level == null) return;

        for (int ci = 0; ci < COLORS.length; ci++) {
            float r = COLORS[ci][0], g = COLORS[ci][1], b = COLORS[ci][2];
            for (int oi = 0; oi < OPACITIES.length; oi++) {
                float a    = OPACITIES[oi];
                int fill   = ARGB.colorFromFloat(a,    r, g, b);
                int stroke = ARGB.colorFromFloat(1.0f, r, g, b);

                // Y=100 — highlight fill
                AABB box100 = new AABB(ci * 3, 100, oi * 3, ci * 3 + 1, 101, oi * 3 + 1);
                Gizmos.cuboid(box100, GizmoStyle.fill(fill));
                Gizmos.cuboid(box100, GizmoStyle.stroke(stroke));

                // Y=95 — highlight fill only
                AABB box95 = new AABB(ci * 3, 95, oi * 3, ci * 3 + 1, 96, oi * 3 + 1);
                Gizmos.cuboid(box95, GizmoStyle.fill(fill));
            }
        }
    }

    private static void renderEsp(WorldRenderContext ctx) {
        if (!espEnabled || !DevMode.isActive()) return;
        if (Minecraft.getInstance().level == null) return;
        if (!(ctx.consumers() instanceof MultiBufferSource.BufferSource buffers)) return;

        Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().position();
        PoseStack ps = ctx.matrices();
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);

        Matrix4f matrix = ps.last().pose();
        VertexConsumer fill    = buffers.getBuffer(ESP_FILL);
        VertexConsumer outline = buffers.getBuffer(ESP_OUTLINE);

        for (int ci = 0; ci < COLORS.length; ci++) {
            float r = COLORS[ci][0], g = COLORS[ci][1], b = COLORS[ci][2];
            for (int oi = 0; oi < OPACITIES.length; oi++) {
                float a = OPACITIES[oi];

                // Y=105 ESP fill only, no outline
                AABB box105 = new AABB(ci * 3, 105, oi * 3, ci * 3 + 1, 106, oi * 3 + 1);
                fillBox(fill, matrix, box105, r, g, b, a);

                // Y=110 — ESP fill + outline
                AABB box110 = new AABB(ci * 3, 110, oi * 3, ci * 3 + 1, 111, oi * 3 + 1);
                fillBox(fill,    matrix, box110, r, g, b, a);
                outlineBox(outline, matrix, box110, r, g, b, 1.0f);
            }
        }

        buffers.endBatch(ESP_FILL);
        buffers.endBatch(ESP_OUTLINE);
        ps.popPose();
    }

    private static void fillBox(VertexConsumer vc, Matrix4f m, AABB box,
                                 float r, float g, float b, float a) {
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
        vc.addVertex(m, x0, y0, z0).setColor(r, g, b, a);
        vc.addVertex(m, x0, y1, z0).setColor(r, g, b, a);
        vc.addVertex(m, x1, y1, z0).setColor(r, g, b, a);
        vc.addVertex(m, x1, y0, z0).setColor(r, g, b, a);
        vc.addVertex(m, x1, y0, z1).setColor(r, g, b, a);
        vc.addVertex(m, x1, y1, z1).setColor(r, g, b, a);
        vc.addVertex(m, x0, y1, z1).setColor(r, g, b, a);
        vc.addVertex(m, x0, y0, z1).setColor(r, g, b, a);
        vc.addVertex(m, x0, y0, z1).setColor(r, g, b, a);
        vc.addVertex(m, x0, y1, z1).setColor(r, g, b, a);
        vc.addVertex(m, x0, y1, z0).setColor(r, g, b, a);
        vc.addVertex(m, x0, y0, z0).setColor(r, g, b, a);
        vc.addVertex(m, x1, y0, z0).setColor(r, g, b, a);
        vc.addVertex(m, x1, y1, z0).setColor(r, g, b, a);
        vc.addVertex(m, x1, y1, z1).setColor(r, g, b, a);
        vc.addVertex(m, x1, y0, z1).setColor(r, g, b, a);
    }

    private static void outlineBox(VertexConsumer vc, Matrix4f m, AABB box,
                                    float r, float g, float b, float a) {
        float x0 = (float) box.minX, y0 = (float) box.minY, z0 = (float) box.minZ;
        float x1 = (float) box.maxX, y1 = (float) box.maxY, z1 = (float) box.maxZ;
        line(vc, m, x0,y0,z0, x1,y0,z0, r,g,b,a);
        line(vc, m, x1,y0,z0, x1,y0,z1, r,g,b,a);
        line(vc, m, x1,y0,z1, x0,y0,z1, r,g,b,a);
        line(vc, m, x0,y0,z1, x0,y0,z0, r,g,b,a);
        line(vc, m, x0,y1,z0, x1,y1,z0, r,g,b,a);
        line(vc, m, x1,y1,z0, x1,y1,z1, r,g,b,a);
        line(vc, m, x1,y1,z1, x0,y1,z1, r,g,b,a);
        line(vc, m, x0,y1,z1, x0,y1,z0, r,g,b,a);
        line(vc, m, x0,y0,z0, x0,y1,z0, r,g,b,a);
        line(vc, m, x1,y0,z0, x1,y1,z0, r,g,b,a);
        line(vc, m, x1,y0,z1, x1,y1,z1, r,g,b,a);
        line(vc, m, x0,y0,z1, x0,y1,z1, r,g,b,a);
    }

    private static void line(VertexConsumer vc, Matrix4f m,
                              float x0, float y0, float z0,
                              float x1, float y1, float z1,
                              float r, float g, float b, float a) {
        vc.addVertex(m, x0, y0, z0).setColor(r, g, b, a);
        vc.addVertex(m, x1, y1, z1).setColor(r, g, b, a);
    }
}
