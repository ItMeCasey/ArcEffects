package com.itmecasey.arceffects.client;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;

/** Additive glow and normal-blend shade. Neither writes depth, so soft edges do not cut notches in each other. */
public final class RenderTypes {
    public static final RenderPipeline GLOW_PIPELINE = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
            .withVertexShader("core/rendertype_lightning")
            .withFragmentShader("core/rendertype_lightning")
            .withVertexBinding(0, com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_COLOR)
            .withPrimitiveTopology(com.mojang.blaze3d.PrimitiveTopology.QUADS)
            .withLocation(Identifier.fromNamespaceAndPath("arceffects", "pipeline/glow"))
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .build();
    public static final RenderPipeline SHADE_PIPELINE = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
            .withVertexShader("core/rendertype_lightning")
            .withFragmentShader("core/rendertype_lightning")
            .withVertexBinding(0, com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_COLOR)
            .withPrimitiveTopology(com.mojang.blaze3d.PrimitiveTopology.QUADS)
            .withLocation(Identifier.fromNamespaceAndPath("arceffects", "pipeline/shade"))
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .build();

    /** Like the shade, without fog, or generated clouds would vanish a few chunks away. */
    public static final RenderPipeline SKY_PIPELINE = RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath("arceffects", "pipeline/sky"))
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withCull(true)
            .build();
    public static final RenderType SKY = RenderType.create("arceffects_sky",
            RenderSetup.builder(SKY_PIPELINE).sortOnUpload().createRenderSetup());

    public static final RenderPipeline OCCLUDER_PIPELINE = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
            .withVertexShader("core/rendertype_lightning")
            .withFragmentShader("core/rendertype_lightning")
            .withVertexBinding(0, com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_COLOR)
            .withPrimitiveTopology(com.mojang.blaze3d.PrimitiveTopology.QUADS)
            .withLocation(Identifier.fromNamespaceAndPath("arceffects", "pipeline/occluder"))
            .withColorTargetState(new ColorTargetState(java.util.Optional.of(BlendFunction.TRANSLUCENT), com.mojang.blaze3d.GpuFormat.RGBA8_UNORM, ColorTargetState.WRITE_NONE))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true))
            .build();

    public static final RenderType OCCLUDER = RenderType.create("arceffects_occluder",
            RenderSetup.builder(OCCLUDER_PIPELINE).sortOnUpload().createRenderSetup());
    public static final RenderType GLOW = RenderType.create("arceffects_glow",
            RenderSetup.builder(GLOW_PIPELINE).sortOnUpload().createRenderSetup());
    public static final RenderType SHADE = RenderType.create("arceffects_shade",
            RenderSetup.builder(SHADE_PIPELINE).sortOnUpload().createRenderSetup());

    private RenderTypes() {
    }

    /**
     * Adds the pipelines to vanilla's list, so they are compiled with the others. NeoForge does this through an event;
     * Forge and Fabric have none, so the list is opened by reflection (call it once on the client, before the first frame).
     */
    @SuppressWarnings("unchecked")
    public static void register() {
        try {
            java.lang.reflect.Field field = RenderPipelines.class.getDeclaredField("PIPELINES_BY_LOCATION");
            field.setAccessible(true);
            java.util.Map<Identifier, RenderPipeline> all = (java.util.Map<Identifier, RenderPipeline>) field.get(null);
            for (RenderPipeline pipeline : new RenderPipeline[] {GLOW_PIPELINE, SHADE_PIPELINE, SKY_PIPELINE, OCCLUDER_PIPELINE}) {
                all.put(pipeline.getLocation(), pipeline);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Arc Effects could not add its render pipelines", e);
        }
    }
}
