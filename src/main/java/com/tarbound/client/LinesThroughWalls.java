package com.tarbound.client;

import com.tarbound.Tarbound;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;

import net.minecraft.client.renderer.ShapeRenderer;
import net.minecraft.client.renderer.rendertype.OutputTarget;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;

/** Vanilla's outline lines, drawn over everything (no depth test), so a highlighted block shows through walls. */
public final class LinesThroughWalls {
    /** Vanilla's line pipeline with the depth test off. */
    public static final RenderPipeline PIPELINE = RenderPipeline.builder()
            .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
            .withUniform("Projection", UniformType.UNIFORM_BUFFER)
            .withUniform("Fog", UniformType.UNIFORM_BUFFER)
            .withUniform("Globals", UniformType.UNIFORM_BUFFER)
            .withLocation(Tarbound.id("pipeline/lines_through_walls"))
            .withVertexShader("core/rendertype_lines")
            .withFragmentShader("core/rendertype_lines")
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withCull(false)
            .withVertexFormat(DefaultVertexFormat.POSITION_COLOR_NORMAL_LINE_WIDTH, VertexFormat.Mode.LINES)
            .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
            .build();

    public static final RenderType TYPE = RenderType.create("tarbound_lines_through_walls",
            RenderSetup.builder(PIPELINE).setOutputTarget(OutputTarget.ITEM_ENTITY_TARGET).createRenderSetup());

    /** Line width in pixels (vanilla's block outline is about 2.5). */
    private static final float WIDTH = 2.5F;

    private LinesThroughWalls() {}

    static void register(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(PIPELINE);
    }

    /** Submits the 12 edges of {@code box}, in world coordinates, in {@code argb}. */
    static void box(SubmitCustomGeometryEvent event, AABB box, int argb) {
        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        event.getSubmitNodeCollector().submitCustomGeometry(event.getPoseStack(), TYPE, (pose, buffer) -> {
            PoseStack local = new PoseStack();
            local.last().set(pose);
            ShapeRenderer.renderShape(local, buffer, Shapes.create(box), -cam.x, -cam.y, -cam.z, argb, WIDTH);
        });
    }

    static int argb(float r, float g, float b, float a) {
        return net.minecraft.util.ARGB.colorFromFloat(a, r, g, b);
    }
}
