package com.itmecasey.arceffects.client;

import com.mojang.renderpearl.api.pipeline.CompareOp;
import net.minecraft.client.renderer.BindGroupLayouts;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;

/** Additive glow and normal-blend shade. Neither writes depth, so soft edges do not cut notches in each other. */
public final class RenderTypes {
    public static final RenderPipeline GLOW_PIPELINE = fogged("glow", new ColorTargetState(BlendFunction.LIGHTNING), false);
    public static final RenderPipeline SHADE_PIPELINE = fogged("shade", new ColorTargetState(BlendFunction.TRANSLUCENT), false);
    public static final RenderPipeline OCCLUDER_PIPELINE = fogged("occluder",
            new ColorTargetState(java.util.Optional.of(BlendFunction.TRANSLUCENT), ColorTargetState.WRITE_NONE), true);

    /** Like the shade, without fog, or generated clouds would vanish a few chunks away. */
    public static final RenderPipeline SKY_PIPELINE = RenderPipeline.builder()
            .withBindGroupLayout(BindGroupLayouts.GLOBALS)
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withLocation(Identifier.fromNamespaceAndPath("arceffects", "pipeline/sky"))
            .withVertexShader("core/position_color")
            .withFragmentShader("core/position_color")
            .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withCull(true)
            .build();

    public static final RenderType SKY = type("sky", SKY_PIPELINE, true);
    public static final RenderType OCCLUDER = type("occluder", OCCLUDER_PIPELINE, true);
    public static final RenderType GLOW = type("glow", GLOW_PIPELINE, false);
    public static final RenderType SHADE = type("shade", SHADE_PIPELINE, true);

    private RenderTypes() {
    }

    private static RenderPipeline fogged(String name, ColorTargetState color, boolean writeDepth) {
        return RenderPipeline.builder()
                .withBindGroupLayout(BindGroupLayouts.GLOBALS)
                .withBindGroupLayout(BindGroupLayouts.PROJECTION)
                .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
                .withBindGroupLayout(BindGroupLayouts.FOG)
                .withLocation(Identifier.fromNamespaceAndPath("arceffects", "pipeline/" + name))
                .withVertexShader("core/rendertype_lightning")
                .withFragmentShader("core/rendertype_lightning")
                .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
                .withPrimitiveTopology(PrimitiveTopology.QUADS)
                .withColorTargetState(color)
                .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, writeDepth))
                .build();
    }

    private static RenderType type(String name, RenderPipeline pipeline, boolean sorted) {
        return RenderType.create("arceffects_" + name, (sorted ? RenderSetup.nonOitBuilder(pipeline).sortOnUpload() : RenderSetup.nonOitBuilder(pipeline)).createRenderSetup());
    }

    /** Nothing to do: this version compiles a pipeline the first time it is used. */
    public static void register() {
    }
}
