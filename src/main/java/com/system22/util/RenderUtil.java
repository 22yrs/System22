package com.system22.util;

import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.RenderPipelines;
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
