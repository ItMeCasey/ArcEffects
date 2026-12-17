package com.itmecasey.arceffects.client;

import com.itmecasey.arceffects.core.Clouds;
import com.itmecasey.arceffects.core.Colors;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;

/** Generated clouds as a volume, marched through by a shader over the sky. */
public final class CloudShader {
    // no depth state: it is drawn inside the sky's own pass, which may have no depth buffer, and before the world either way
    public static final RenderPipeline PIPELINE = RenderPipeline.builder()
            .withBindGroupLayout(BindGroupLayouts.GLOBALS)
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withLocation(Identifier.fromNamespaceAndPath("arceffects", "pipeline/clouds"))
            .withVertexShader(Identifier.fromNamespaceAndPath("arceffects", "core/clouds"))
            .withFragmentShader(Identifier.fromNamespaceAndPath("arceffects", "core/clouds"))
            .withVertexBinding(0, DefaultVertexFormat.POSITION)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withCull(false)
            .build();
    private static GpuBuffer quad;
    private static boolean enabled;

    /** Called by a loader that draws the sky pass for these. Until then, clouds are the older geometry. */
    public static void enable() {
        enabled = true;
    }

    static boolean enabled() {
        return enabled;
    }

    private CloudShader() {
    }

    /** How far a storm style should pull the world's fog toward its own dark sky, 0 to 1. */
    public static float fogStorm() {
        Clouds.Style s = ArcClouds.style();
        return s == null || !enabled ? 0 : (float) Math.min(1, s.flicker() * 0.95);
    }

    /** The sky's share of the world's lighting, under the current clouds. */
    public static float skyLight(float vanilla, float partialTicks) {
        float storm = fogStorm();
        ClientLevel level = Minecraft.getInstance().level;
        if (storm <= 0 || level == null || !level.dimensionType().hasSkyLight()) {
            return vanilla;
        }
        float lit = Math.min(vanilla, vanilla + (0.30F - vanilla) * storm);
        // lightning in the clouds lights the ground with it
        double ticks = level.getGameTime() + partialTicks;
        double f = ticks / 55 - Math.floor(ticks / 55);
        if (f < 0.2 && !Minecraft.getInstance().options.hideLightningFlash().get()) {
            lit += (float) (0.38 * storm * Math.pow(1 - f / 0.2, 2));
        }
        return lit;
    }

    /** Draws into the sky's pass, which is still open: straight into the frame, or into the sky texture with improved fog. */
    public static void draw(RenderPass pass, Matrix4fc viewRotation, Vec3 camera) {
        Clouds.Style s = ArcClouds.style();
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (!enabled || s == null || level == null || !level.dimensionType().hasSkyLight()) {
            return;
        }
        var device = RenderSystem.getDevice();
        if (quad == null) {
            // created with its contents: nothing may be written through an encoder while the pass is open
            ByteBuffer b = ByteBuffer.allocateDirect(48).order(ByteOrder.nativeOrder());
            float[] corners = {-1, -1, 0, 1, -1, 0, 1, 1, 0, -1, 1, 0};
            for (float f : corners) {
                b.putFloat(f);
            }
            b.flip();
            quad = device.createBuffer(() -> "Arc Effects sky quad", 32, b);
        }
        float partial = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        double ticks = level.getGameTime() + partial;
        double day = (level.getOverworldClockTime() % 24000 + partial) / 24000.0;
        double sunAngle = day * 2 * Math.PI;
        float daylight = (float) Math.max(0, Math.min(1, 0.5 + 1.6 * Math.sin(sunAngle)));
        float rain = level.getRainLevel(partial), thunder = level.getThunderLevel(partial);
        int color = Colors.mix(Colors.mix(s.color(), s.rainColor(), Math.min(1, rain)), s.stormColor(), Math.min(1, thunder));
        float coverage = (float) Math.min(1, s.coverage() + 0.3 * rain + 0.15 * thunder);
        // the settings ride in the texture matrix
        Matrix4f settings = new Matrix4f(
                (float) (camera.x % 100000), (float) camera.y, (float) (camera.z % 100000), (float) (ticks % 200000),
                (float) s.height(), coverage, (float) s.size(), (float) s.swirl(),
                (float) Math.cos(sunAngle), (float) Math.sin(sunAngle), 0.22F, daylight,
                rain, thunder, (float) s.flicker(), (float) ((ticks / 20 * s.speed()) % 100000));
        float gray = Math.max(rain, thunder);
        Vector3f horizon = new Vector3f(0.70F, 0.79F, 0.92F).lerp(new Vector3f(0.45F, 0.48F, 0.53F), gray).mul(0.06F + 0.94F * daylight);
        Vector4f tint = new Vector4f((color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F, (color & 255) / 255F, 1);
        var transforms = RenderSystem.getDynamicUniforms().writeTransform(new Matrix4f(viewRotation), tint, horizon, settings);
        var indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        indices.requestIndexCount(6);
        var indexBuffer = indices.getBuffer(6);
        pass.pushDebugGroup(() -> "Arc Effects clouds");
        pass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE, pass.activeSubpass()));
        RenderSystem.bindDefaultUniforms(pass);
        pass.setUniform("DynamicTransforms", transforms);
        pass.setVertexBuffer(0, quad.slice());
        pass.setIndexBuffer(indexBuffer, indices.type());
        pass.drawIndexed(6, 1, 0, 0, 0);
        pass.popDebugGroup();
    }
}
