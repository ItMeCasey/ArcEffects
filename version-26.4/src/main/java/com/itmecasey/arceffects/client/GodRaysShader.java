package com.itmecasey.arceffects.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.renderer.RenderPassLayouts;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * GPU Gems 3 screen-space crepuscular god rays pass.
 * Samples the real scene depth buffer (Reverse-Z) along radial rays from the actual sun/moon screen position,
 * so light streams cleanly through real trees, cliffs, window arches, and structures using additive blending.
 */
public final class GodRaysShader {
    public static final RenderPipeline PIPELINE = RenderPipeline.builder()
            .withBindGroupLayout(BindGroupLayouts.GLOBALS)
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withLocation(Identifier.fromNamespaceAndPath("arceffects", "pipeline/god_rays"))
            .withVertexShader(Identifier.fromNamespaceAndPath("arceffects", "core/god_rays"))
            .withFragmentShader(Identifier.fromNamespaceAndPath("arceffects", "core/god_rays"))
            .withBindGroupLayout(BindGroupLayouts.SAMPLER0_SAMPLER1_SAMPLER2)
            .withVertexBinding(0, DefaultVertexFormat.POSITION)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
            .withCull(false)
            .build();

    private static boolean enabled;
    private static float intensity = 1.0f;
    private static float density = 0.92f;
    private static float weight = 0.24f;
    private static float decay = 0.965f;
    private static float exposure = 0.42f;

    private static GpuBuffer quad;
    private static GpuTexture blankDepth;
    private static GpuTextureView blankDepthView;

    private static final Matrix4f SCRATCH_UNIFORMS = new Matrix4f();
    private static final Matrix4f SCRATCH_IDENTITY = new Matrix4f();
    private static final Vector4f SCRATCH_COLOR = new Vector4f();
    private static final Vector3f SCRATCH_ZERO = new Vector3f();
    private static final Vector4f SCRATCH_SUN = new Vector4f();

    private GodRaysShader() {
    }

    public static void setEnabled(boolean on) {
        enabled = on;
    }

    public static boolean isEnabled() {
        return enabled;
    }

    public static void setIntensity(float value) {
        intensity = Math.max(0f, Math.min(3f, value));
    }

    public static void setParams(float densityVal, float weightVal, float decayVal, float exposureVal) {
        density = Math.max(0.1f, Math.min(1.5f, densityVal));
        weight = Math.max(0.01f, Math.min(1.0f, weightVal));
        decay = Math.max(0.8f, Math.min(0.999f, decayVal));
        exposure = Math.max(0.01f, Math.min(2.0f, exposureVal));
    }

    private static GpuTextureView blank(GpuTexture like) {
        int w = like.getWidth(0), h = like.getHeight(0);
        if (blankDepth == null || blankDepth.getWidth(0) != w || blankDepth.getHeight(0) != h) {
            if (blankDepth != null) {
                blankDepthView.close();
                blankDepth.close();
            }
            var device = RenderSystem.getDevice();
            blankDepth = device.createTexture(() -> "Arc Effects god rays blank depth", 15, like.getFormat(), w, h, 1, 1);
            blankDepthView = device.createTextureView(blankDepth);
        }
        return blankDepthView;
    }

    public static void draw(Matrix4fc viewRotation, Matrix4fc projection) {
        if (!enabled || intensity <= 0.002f) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || !level.dimensionType().hasSkyLight()) {
            return;
        }
        float partial = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        double day = (level.getOverworldClockTime() % 24000 + partial) / 24000.0;
        double sunAngle = day * Math.PI * 2.0;

        // Real Minecraft sun direction: East (+X) at sunrise (0), Zenith (+Y) at noon (0.25), West (-X) at sunset (0.5)
        float sx = (float) Math.cos(sunAngle);
        float sy = (float) Math.sin(sunAngle);
        float sz = 0f;
        boolean isNight = sy < -0.05f;
        if (isNight) {
            sx = -sx;
            sy = -sy;
        }
        float elev = Math.max(0f, sy);
        if (elev < 0.02f) {
            return;
        }

        // Transform sun/moon direction into clip space using view rotation + projection
        SCRATCH_SUN.set(sx, sy, sz, 0f);
        viewRotation.transform(SCRATCH_SUN);
        org.joml.Vector3fc camFwd = minecraft.gameRenderer.mainCamera().forwardVector();
        float dot = sx * camFwd.x() + sy * camFwd.y() + sz * camFwd.z();
        if (dot <= 0.05f) {
            return;
        }
        SCRATCH_SUN.w = 1f;
        projection.transform(SCRATCH_SUN);
        if (SCRATCH_SUN.w <= 0.0001f) {
            return;
        }
        float sunU = (SCRATCH_SUN.x / SCRATCH_SUN.w) * 0.5f + 0.5f;
        float sunV = (SCRATCH_SUN.y / SCRATCH_SUN.w) * 0.5f + 0.5f;
        if (sunU < -0.6f || sunU > 1.6f || sunV < -0.6f || sunV > 1.6f) {
            return;
        }

        // Time-of-day tint: golden sunset/sunrise, soft warm white midday, cool silver-blue moonlight
        float rain = level.getRainLevel(partial);
        float facingWeight = (float) Math.pow(Math.min(1f, dot), 1.4) * (1f - rain * 0.8f);
        if (isNight) {
            SCRATCH_COLOR.set(0.62f, 0.78f, 1.0f, 1.0f);
            facingWeight *= 0.65f;
        } else {
            float golden = Math.max(0f, 1f - elev * 2.2f);
            SCRATCH_COLOR.set(1.0f, 0.94f - golden * 0.24f, 0.80f - golden * 0.40f, 1.0f);
        }

        var device = RenderSystem.getDevice();
        if (quad == null) {
            quad = device.createBuffer(() -> "Arc Effects god rays quad", 40, 48L);
            ByteBuffer b = ByteBuffer.allocateDirect(48).order(ByteOrder.nativeOrder());
            float[] corners = {-1, -1, 0, 1, -1, 0, 1, 1, 0, -1, 1, 0};
            for (float f : corners) {
                b.putFloat(f);
            }
            b.flip();
            device.createCommandEncoder().writeToBuffer(quad.slice(), b);
        }

        SCRATCH_UNIFORMS.set(
                sunU, sunV, facingWeight, intensity,
                density, weight, decay, exposure,
                0f, 0f, 0f, 0f,
                0f, 0f, 0f, 0f
        );
        var transforms = RenderSystem.getDynamicUniforms().writeTransform(SCRATCH_IDENTITY, SCRATCH_COLOR, SCRATCH_ZERO, SCRATCH_UNIFORMS);
        var indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        indices.requestIndexCount(6);
        var indexBuffer = indices.getBuffer(6);
        var target = minecraft.gameRenderer.mainRenderTarget();
        var nearest = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);

        try (var pass = device.createCommandEncoder().createRenderPass(() -> "Arc Effects god rays",
                RenderPassLayouts.COLOR_DEPTH, target.getColorTextureView(), Optional.empty(), blank(target.getDepthTexture()), OptionalDouble.of(0.0))) {
            pass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE, pass.activeSubpass()));
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transforms);
            pass.setUniform("Sampler0", target.getDepthTextureView(), nearest);
            pass.setUniform("Sampler1", target.getDepthTextureView(), nearest);
            pass.setUniform("Sampler2", target.getDepthTextureView(), nearest);
            pass.setVertexBuffer(0, quad.slice());
            pass.setIndexBuffer(indexBuffer, indices.type());
            pass.drawIndexed(6, 1, 0, 0, 0);
        }
    }
}
