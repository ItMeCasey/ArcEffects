package com.itmecasey.arceffects.client;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;

/** Additive glow and normal-blend shade. Neither writes depth, so soft edges do not cut notches in each other. */
public final class RenderTypes {
    public static final RenderPipeline GLOW_PIPELINE = RenderPipeline.builder(RenderPipelines.LIGHTNING_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath("arceffects", "pipeline/glow"))
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .build();
    public static final RenderPipeline SHADE_PIPELINE = RenderPipeline.builder(RenderPipelines.LIGHTNING_SNIPPET)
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
            RenderSetup.builder(SKY_PIPELINE).setOitPipelines(RenderPipelines.OIT_DEBUG_QUADS).createRenderSetup());

    public static final RenderPipeline OCCLUDER_PIPELINE = RenderPipeline.builder(RenderPipelines.LIGHTNING_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath("arceffects", "pipeline/occluder"))
            .withColorTargetState(new ColorTargetState(java.util.Optional.of(BlendFunction.TRANSLUCENT), GpuFormat.RGBA8_UNORM, ColorTargetState.WRITE_NONE))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true))
            .build();

    public static final RenderType OCCLUDER = RenderType.create("arceffects_occluder",
            RenderSetup.builder(OCCLUDER_PIPELINE).createRenderSetup());
    public static final RenderType GLOW = RenderType.create("arceffects_glow",
            RenderSetup.builder(GLOW_PIPELINE).setOitPipelines(RenderPipelines.OIT_LIGHTNING).createRenderSetup());
    public static final RenderType SHADE = RenderType.create("arceffects_shade",
            RenderSetup.builder(SHADE_PIPELINE).setOitPipelines(RenderPipelines.OIT_DEBUG_QUADS).createRenderSetup());

    private static RenderPipeline soft(String name, RenderPipeline.Snippet base, BlendFunction blend, boolean fog) {
        return soft(name, base, blend, fog, false);
    }

    private static RenderPipeline soft(String name, RenderPipeline.Snippet base, BlendFunction blend, boolean fog, boolean pack) {
        var b = RenderPipeline.builder(base)
                .withLocation(Identifier.fromNamespaceAndPath("arceffects", "pipeline/soft_" + name))
                .withVertexShader(Identifier.fromNamespaceAndPath("arceffects", "core/soft"))
                .withFragmentShader(Identifier.fromNamespaceAndPath("arceffects", "core/soft"))
                .withVertexBinding(0, com.mojang.blaze3d.vertex.DefaultVertexFormat.ENTITY)
                .withColorTargetState(new ColorTargetState(blend))
                .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
                .withCull(true);
        if (pack) {
            b = b.withShaderDefine("PACK").withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.SAMPLER0_SAMPLER1_SAMPLER2);
        }
        return (fog ? b : b.withShaderDefine("NO_FOG")).build();
    }

    public static final RenderPipeline SOFT_GLOW_PIPELINE = soft("glow", RenderPipelines.LIGHTNING_SNIPPET, BlendFunction.LIGHTNING, true);
    public static final RenderPipeline SOFT_SHADE_PIPELINE = soft("shade", RenderPipelines.LIGHTNING_SNIPPET, BlendFunction.TRANSLUCENT, true);
    public static final RenderPipeline SOFT_SKY_PIPELINE = soft("sky", RenderPipelines.DEBUG_FILLED_SNIPPET, BlendFunction.TRANSLUCENT, false);
    public static final RenderPipeline PACK_GLOW_PIPELINE = soft("pack_glow", RenderPipelines.LIGHTNING_SNIPPET, BlendFunction.LIGHTNING, true, true);
    public static final RenderPipeline PACK_SHADE_PIPELINE = soft("pack_shade", RenderPipelines.LIGHTNING_SNIPPET, BlendFunction.TRANSLUCENT, true, true);
    public static final RenderPipeline PACK_SKY_PIPELINE = soft("pack_sky", RenderPipelines.DEBUG_FILLED_SNIPPET, BlendFunction.TRANSLUCENT, false, true);
    public static final RenderType PACK_GLOW = RenderType.create("arceffects_pack_glow", RenderSetup.builder(PACK_GLOW_PIPELINE).createRenderSetup());
    public static final RenderType PACK_SHADE = RenderType.create("arceffects_pack_shade", RenderSetup.builder(PACK_SHADE_PIPELINE).createRenderSetup());
    public static final RenderType PACK_SKY = RenderType.create("arceffects_pack_sky", RenderSetup.builder(PACK_SKY_PIPELINE).createRenderSetup());
    public static final RenderPipeline SOFT_OCCLUDER_PIPELINE = RenderPipeline.builder(RenderPipelines.LIGHTNING_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath("arceffects", "pipeline/soft_occluder"))
            .withVertexShader(Identifier.fromNamespaceAndPath("arceffects", "core/soft"))
            .withFragmentShader(Identifier.fromNamespaceAndPath("arceffects", "core/soft"))
            .withVertexBinding(0, com.mojang.blaze3d.vertex.DefaultVertexFormat.ENTITY)
            .withColorTargetState(new ColorTargetState(java.util.Optional.of(BlendFunction.TRANSLUCENT), GpuFormat.RGBA8_UNORM, ColorTargetState.WRITE_NONE))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true))
            .withShaderDefine("NO_FOG")
            .build();
    public static final RenderType SOFT_OCCLUDER = RenderType.create("arceffects_soft_occluder", RenderSetup.builder(SOFT_OCCLUDER_PIPELINE).createRenderSetup());
    public static final RenderType SOFT_GLOW = RenderType.create("arceffects_soft_glow", RenderSetup.builder(SOFT_GLOW_PIPELINE).createRenderSetup());
    public static final RenderType SOFT_SHADE = RenderType.create("arceffects_soft_shade", RenderSetup.builder(SOFT_SHADE_PIPELINE).createRenderSetup());
    public static final RenderType SOFT_SKY = RenderType.create("arceffects_soft_sky", RenderSetup.builder(SOFT_SKY_PIPELINE).createRenderSetup());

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
            for (RenderPipeline pipeline : new RenderPipeline[] {GLOW_PIPELINE, SHADE_PIPELINE, SKY_PIPELINE, OCCLUDER_PIPELINE,
                    SOFT_GLOW_PIPELINE, SOFT_SHADE_PIPELINE, SOFT_SKY_PIPELINE, SOFT_OCCLUDER_PIPELINE,
                    PACK_GLOW_PIPELINE, PACK_SHADE_PIPELINE, PACK_SKY_PIPELINE, CloudShader.PIPELINE, CloudShader.BAKE_PIPELINE, CloudShader.VIEW_PIPELINE, ForcefieldShader.PIPELINE, WorldFxShader.PIPELINE, WorldFxShader.ADDITIVE_PIPELINE, GodRaysShader.PIPELINE}) {
                all.put(pipeline.getLocation(), pipeline);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Arc Effects could not add its render pipelines", e);
        }
    }
}
