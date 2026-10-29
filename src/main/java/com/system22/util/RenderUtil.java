package com.system22.util;

import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.CustomFeatureRenderer;
import net.minecraft.client.renderer.oit.OitPipelineSet;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;

public final class RenderUtil {

    private RenderUtil() {}

    public static final RenderPipeline ESP_FILL_PIPELINE = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
            .withVertexShader("core/position_color")
            .withFragmentShader("core/position_color")
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
            .withCull(false)
            .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withLocation(Identifier.fromNamespaceAndPath("system22", "pipeline/esp_fill"))
            .build());

    public static final OitPipelineSet ESP_FILL_OIT = oitFill("system22_esp_fill", PrimitiveTopology.QUADS, false, false);

    public static OitPipelineSet oitFill(String name, PrimitiveTopology topology, boolean cull, boolean depthTest) {
        OitPipelineSet.Builder b = OitPipelineSet.builder(name,
                RenderPipeline.builder(RenderPipelines.OIT_DEBUG_FILLED_SNIPPET).withPrimitiveTopology(topology).withCull(cull));
        return RenderPipelines.register((depthTest ? b : b.withoutDepthTest()).build());
    }

    public static OitPipelineSet oitLines(String name, boolean depthTest) {
        OitPipelineSet.Builder b = OitPipelineSet.builder(name, RenderPipeline.builder(RenderPipelines.OIT_LINES_SNIPPET));
        return RenderPipelines.register((depthTest ? b : b.withoutDepthTest()).build());
    }

    public static void submit(SubmitNodeCollector out, PoseStack ps, RenderType type, String code, String feature,
                              SubmitNodeCollector.CustomGeometryRenderer draw) {
        SubmitNodeCollector.CustomGeometryRenderer safe = (pose, vc) -> {
            try {
                draw.render(pose, vc);
            } catch (Throwable t) {
                ErrorReport.send(code, feature, t);
            }
        };
        if (out instanceof SubmitNodeStorage storage) {
            storage.order(0).afterTerrain.submit(new CustomFeatureRenderer.Submit(ps.last().copy(), type, safe));
        } else {
            out.submitCustomGeometry(ps, type, safe);
        }
    }

    public static void fillBox(VertexConsumer vc, Matrix4f m, AABB box, int argb) {
        fillBox(vc, m, box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ, argb);
    }

    public static void fillBox(VertexConsumer vc, Matrix4f m,
                               double minX, double minY, double minZ,
                               double maxX, double maxY, double maxZ, int argb) {
        float x0 = (float) minX, y0 = (float) minY, z0 = (float) minZ;
        float x1 = (float) maxX, y1 = (float) maxY, z1 = (float) maxZ;
        vc.addVertex(m, x0, y0, z0).setColor(argb);
        vc.addVertex(m, x1, y0, z0).setColor(argb);
        vc.addVertex(m, x1, y0, z1).setColor(argb);
        vc.addVertex(m, x0, y0, z1).setColor(argb);
        vc.addVertex(m, x0, y1, z0).setColor(argb);
        vc.addVertex(m, x0, y1, z1).setColor(argb);
        vc.addVertex(m, x1, y1, z1).setColor(argb);
        vc.addVertex(m, x1, y1, z0).setColor(argb);
        vc.addVertex(m, x0, y0, z0).setColor(argb);
        vc.addVertex(m, x0, y1, z0).setColor(argb);
        vc.addVertex(m, x1, y1, z0).setColor(argb);
        vc.addVertex(m, x1, y0, z0).setColor(argb);
        vc.addVertex(m, x1, y0, z1).setColor(argb);
        vc.addVertex(m, x1, y1, z1).setColor(argb);
        vc.addVertex(m, x0, y1, z1).setColor(argb);
        vc.addVertex(m, x0, y0, z1).setColor(argb);
        vc.addVertex(m, x0, y0, z1).setColor(argb);
        vc.addVertex(m, x0, y1, z1).setColor(argb);
        vc.addVertex(m, x0, y1, z0).setColor(argb);
        vc.addVertex(m, x0, y0, z0).setColor(argb);
        vc.addVertex(m, x1, y0, z0).setColor(argb);
        vc.addVertex(m, x1, y1, z0).setColor(argb);
        vc.addVertex(m, x1, y1, z1).setColor(argb);
        vc.addVertex(m, x1, y0, z1).setColor(argb);
    }
}
