package com.system22.feature.dev;

import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.blaze3d.vertex.*;
import com.system22.util.ErrorReport;
import com.system22.util.DevMode;
import com.system22.util.RenderUtil;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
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

    public static boolean enabled = false;

    private static final float[][] COLORS = {
        { 1.00f, 0.00f, 0.00f },
        { 1.00f, 0.50f, 0.00f },
        { 1.00f, 1.00f, 0.00f },
        { 0.00f, 1.00f, 0.00f },
        { 0.00f, 0.30f, 1.00f },
        { 0.60f, 0.00f, 1.00f },
        { 0.60f, 0.60f, 0.60f },
        { 0.15f, 0.15f, 0.15f },
    };

    private static final float[] OPACITIES = { 0.10f, 0.25f, 0.50f, 0.75f, 1.00f };

    public static final RenderType ESP_FILL = RenderType.create(
        "system22:esp_fill",
        RenderSetup.builder(RenderUtil.ESP_FILL_PIPELINE)
            .setOitPipelines(RenderUtil.ESP_FILL_OIT)
            .createRenderSetup()
    );

    private static final RenderPipeline ESP_OUTLINE_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
            .withVertexShader("core/position_color")
            .withFragmentShader("core/position_color")
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
            .withCull(false)
            .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.DEBUG_LINES)
            .withLocation(Identifier.fromNamespaceAndPath("system22", "pipeline/esp_outline"))
            .build()
    );

    public static final RenderType ESP_OUTLINE = RenderType.create(
        "system22:esp_outline",
        RenderSetup.builder(ESP_OUTLINE_PIPELINE)
            .setOitPipelines(RenderUtil.oitFill("system22_esp_outline", PrimitiveTopology.DEBUG_LINES, false, false))
            .createRenderSetup()
    );

    public static void register() {
        LevelRenderEvents.BEFORE_GIZMOS.register(ErrorReport.beforeGizmos("E707", "Waypoint Test Highlight", WaypointTest::renderHighlight));
        LevelRenderEvents.COLLECT_SUBMITS.register(ErrorReport.collectSubmits("E708", "Waypoint Test Render", WaypointTest::renderEsp));
    }

    private static void renderHighlight(LevelRenderContext ctx) {
        if (!enabled || !DevMode.isActive()) return;
        if (Minecraft.getInstance().level == null) return;

        for (int ci = 0; ci < COLORS.length; ci++) {
            float r = COLORS[ci][0], g = COLORS[ci][1], b = COLORS[ci][2];
            for (int oi = 0; oi < OPACITIES.length; oi++) {
                float a    = OPACITIES[oi];
                int fill   = ARGB.colorFromFloat(a,    r, g, b);
                int stroke = ARGB.colorFromFloat(1.0f, r, g, b);

                AABB box100 = new AABB(ci * 3, 100, oi * 3, ci * 3 + 1, 101, oi * 3 + 1);
                Gizmos.cuboid(box100, GizmoStyle.fill(fill));
                Gizmos.cuboid(box100, GizmoStyle.stroke(stroke));

                AABB box95 = new AABB(ci * 3, 95, oi * 3, ci * 3 + 1, 96, oi * 3 + 1);
                Gizmos.cuboid(box95, GizmoStyle.fill(fill));
            }
        }
    }

    private static void renderEsp(LevelRenderContext ctx) {
        if (!enabled || !DevMode.isActive()) return;
        if (Minecraft.getInstance().level == null) return;
        SubmitNodeCollector out = ctx.submitNodeCollector();
        if (out == null) {
            ErrorReport.alert("E1709", "Waypoint Test", "render collector is missing");
            return;
        }

        Vec3 cam = Minecraft.getInstance().gameRenderer.mainCamera().position();
        PoseStack ps = ctx.poseStack();
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);

        RenderUtil.submit(out, ps, ESP_FILL, "E708", "Waypoint Test Render", (pose, fill) -> {
            Matrix4f matrix = pose.pose();
            for (int ci = 0; ci < COLORS.length; ci++) {
                float r = COLORS[ci][0], g = COLORS[ci][1], b = COLORS[ci][2];
                for (int oi = 0; oi < OPACITIES.length; oi++) {
                    float a = OPACITIES[oi];
                    RenderUtil.fillBox(fill, matrix, new AABB(ci * 3, 105, oi * 3, ci * 3 + 1, 106, oi * 3 + 1), ARGB.colorFromFloat(a, r, g, b));
                    RenderUtil.fillBox(fill, matrix, new AABB(ci * 3, 110, oi * 3, ci * 3 + 1, 111, oi * 3 + 1), ARGB.colorFromFloat(a, r, g, b));
                }
            }
        });
        RenderUtil.submit(out, ps, ESP_OUTLINE, "E708", "Waypoint Test Render", (pose, outline) -> {
            Matrix4f matrix = pose.pose();
            for (int ci = 0; ci < COLORS.length; ci++) {
                float r = COLORS[ci][0], g = COLORS[ci][1], b = COLORS[ci][2];
                for (int oi = 0; oi < OPACITIES.length; oi++) {
                    outlineBox(outline, matrix, new AABB(ci * 3, 110, oi * 3, ci * 3 + 1, 111, oi * 3 + 1), r, g, b, 1.0f);
                }
            }
        });
        ps.popPose();
    }

    public static void outlineBox(VertexConsumer vc, Matrix4f m, AABB box,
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
