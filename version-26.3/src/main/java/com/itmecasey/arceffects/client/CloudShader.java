package com.itmecasey.arceffects.client;

import com.itmecasey.arceffects.core.CloudFade;
import com.itmecasey.arceffects.core.Clouds;
import com.itmecasey.arceffects.core.Colors;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;

/** Generated clouds as a volume, marched through by a shader over the sky. */
public final class CloudShader {
    public static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.LIGHTNING_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath("arceffects", "pipeline/clouds"))
            .withVertexShader(Identifier.fromNamespaceAndPath("arceffects", "core/clouds"))
            .withFragmentShader(Identifier.fromNamespaceAndPath("arceffects", "core/clouds"))
            .withVertexBinding(0, DefaultVertexFormat.POSITION)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withCull(false)
            .build();
    public static final RenderPipeline BAKE_PIPELINE = RenderPipeline.builder(RenderPipelines.LIGHTNING_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath("arceffects", "pipeline/clouds_bake"))
            .withVertexShader(Identifier.fromNamespaceAndPath("arceffects", "core/clouds"))
            .withFragmentShader(Identifier.fromNamespaceAndPath("arceffects", "core/clouds"))
            .withShaderDefine("BAKE")
            .withVertexBinding(0, DefaultVertexFormat.POSITION)
            .withColorTargetState(ColorTargetState.DEFAULT)
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withCull(false)
            .build();
    public static final RenderPipeline VIEW_PIPELINE = RenderPipeline.builder(RenderPipelines.LIGHTNING_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath("arceffects", "pipeline/clouds_view"))
            .withVertexShader(Identifier.fromNamespaceAndPath("arceffects", "core/clouds"))
            .withFragmentShader(Identifier.fromNamespaceAndPath("arceffects", "core/clouds_view"))
            .withBindGroupLayout(BindGroupLayouts.SAMPLER0_SAMPLER1_SAMPLER2)
            .withVertexBinding(0, DefaultVertexFormat.POSITION)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withCull(false)
            .build();
    private static final int WIDTH = 3072, HEIGHT_PX = 1536;
    /** How long one new sky takes to make, in seconds. It is made a strip per frame, so this also spreads the cost. */
    private static final double CYCLE = 0.9;

    /** One baked sky, and where and when it was seen from. */
    private static final class Sky {
        com.mojang.renderpearl.api.textures.GpuTexture texture;
        com.mojang.renderpearl.api.textures.GpuTextureView view;
        Vec3 from = Vec3.ZERO;
        double ticks, drift;
        Matrix4f settings = new Matrix4f();
        Vector4f tint = new Vector4f();
        Vector3f horizon = new Vector3f();
    }

    private static Sky previous, shown, making;
    private static com.mojang.renderpearl.api.textures.GpuTexture bakeDepth;
    private static com.mojang.renderpearl.api.textures.GpuTextureView bakeDepthView;
    private static com.mojang.renderpearl.api.textures.GpuSampler sampler;
    private static int baked = -1;
    private static int column;
    private static long lastFrame;
    private static GpuBuffer quad;

    private static Sky newSky() {
        Sky sky = new Sky();
        var device = RenderSystem.getDevice();
        sky.texture = device.createTexture(() -> "Arc Effects sky", 15, com.mojang.renderpearl.api.GpuFormat.RGBA8_UNORM, WIDTH, HEIGHT_PX, 1, 1);
        sky.view = device.createTextureView(sky.texture);
        return sky;
    }

    private static void snapshot(Sky sky, Vec3 camera, double ticks, double drift, Matrix4f settings, Vector4f tint, Vector3f horizon) {
        sky.from = camera;
        sky.ticks = ticks;
        sky.drift = drift;
        sky.settings = new Matrix4f(settings);
        sky.tint = new Vector4f(tint);
        sky.horizon = new Vector3f(horizon);
    }

    /** Renders columns [from, to) of a sky's texture. */
    private static void bake(Sky sky, int from, int to, com.mojang.renderpearl.api.buffers.GpuBuffer indexBuffer, RenderSystem.AutoStorageIndexBuffer indices) {
        var transforms = RenderSystem.getDynamicUniforms().writeTransform(new Matrix4f(), sky.tint, sky.horizon, sky.settings);
        try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Arc Effects cloud bake",
                sky.view, Optional.empty(), bakeDepthView, OptionalDouble.of(0.0))) {
            pass.setPipeline(RenderSystem.getCompiledPipeline(BAKE_PIPELINE));
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transforms);
            pass.enableScissor(from, 0, to - from, HEIGHT_PX);
            pass.setVertexBuffer(0, quad.slice());
            pass.setIndexBuffer(indexBuffer, indices.type());
            pass.drawIndexed(6, 1, 0, 0, 0);
        }
    }
    private static boolean enabled;
    private static boolean starsEnabled = true;
    private static boolean hideVanillaStars = true;
    private static float starDensity = 1.0F;
    private static float starSize = 1.0F;
    private static int starColorA = 0xC7DBFF;
    private static int starColorB = 0xFFF2D1;

    public static void setStarsEnabled(boolean on) {
        starsEnabled = on;
    }

    public static boolean starsEnabled() {
        return starsEnabled;
    }

    public static void setHideVanillaStars(boolean hide) {
        hideVanillaStars = hide;
    }

    public static boolean shouldHideVanillaStars() {
        return enabled && starsEnabled && hideVanillaStars && ArcClouds.showing();
    }

    public static void setStarDensity(float density) {
        starDensity = Math.max(0.0F, Math.min(10.0F, density));
    }

    public static float starDensity() {
        return starDensity;
    }

    public static void setStarSize(float size) {
        starSize = Math.max(0.2F, Math.min(4.0F, size));
    }

    public static float starSize() {
        return starSize;
    }

    public static void setStarColors(int colorA, int colorB) {
        starColorA = colorA & 0xFFFFFF;
        starColorB = colorB & 0xFFFFFF;
    }

    public static int starColorA() {
        return starColorA;
    }

    public static int starColorB() {
        return starColorB;
    }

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
        return s == null || !enabled ? 0 : (float) Math.min(1, s.flicker() * 0.95) * ArcClouds.amount();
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

    public static void draw(Matrix4fc viewRotation, Vec3 camera) {
        Clouds.Style s = ArcClouds.style();
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (s == null || level == null || !level.dimensionType().hasSkyLight()) {
            return;
        }
        var device = RenderSystem.getDevice();
        if (quad == null) {
            quad = device.createBuffer(() -> "Arc Effects sky quad", 40, 48L);
            ByteBuffer b = ByteBuffer.allocateDirect(48).order(ByteOrder.nativeOrder());
            float[] corners = {-1, -1, 0, 1, -1, 0, 1, 1, 0, -1, 1, 0};
            for (float f : corners) {
                b.putFloat(f);
            }
            b.flip();
            device.createCommandEncoder().writeToBuffer(quad.slice(), b);
        }
        float partial = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        double ticks = level.getGameTime() + partial;
        double day = (level.getOverworldClockTime() % 24000 + partial) / 24000.0;
        double sunAngle = day * 2 * Math.PI;
        float daylight = (float) Math.max(0, Math.min(1, 0.5 + 1.6 * Math.sin(sunAngle)));
        CloudFade fade = ArcClouds.fade();
        fade.follow(ticks, camera.x, camera.z);
        double drift = fade.drift(ticks);
        float opacity = (float) fade.amount();
        float rain = level.getRainLevel(partial), thunder = level.getThunderLevel(partial);
        int color = Colors.mix(Colors.mix(s.color(), s.rainColor(), Math.min(1, rain)), s.stormColor(), Math.min(1, thunder));
        float coverage = (float) Math.min(1, s.coverage() + 0.3 * rain + 0.15 * thunder);
        // the settings ride in the texture matrix
        Matrix4f settings = new Matrix4f(
                (float) ((camera.x + fade.shiftX()) % 100000), (float) camera.y, (float) ((camera.z + fade.shiftZ()) % 100000), (float) fade.time(ticks),
                (float) s.height(), coverage, (float) s.size(), (float) s.swirl(),
                (float) Math.cos(sunAngle), (float) Math.sin(sunAngle), 0.22F, daylight,
                rain, thunder, (float) s.flicker(), (float) (drift % 100000));
        float gray = Math.max(rain, thunder);
        Vector3f horizon = new Vector3f(0.70F, 0.79F, 0.92F).lerp(new Vector3f(0.45F, 0.48F, 0.53F), gray).mul(0.06F + 0.94F * daylight);
        Vector4f tint = new Vector4f((color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F, (color & 255) / 255F, 1);
        var indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        indices.requestIndexCount(6);
        var indexBuffer = indices.getBuffer(6);
        var target = minecraft.gameRenderer.mainRenderTarget();
        double thick = s.size() * 0.5;
        // up in or above the layer there is no single sky to bake, so it is marched directly
        boolean direct = (camera.y > s.height() - 6 && camera.y < s.height() + s.size() * (1.15 + 0.55 * Math.max(0, s.coverage() - 0.4)) * (1 + 0.62 * Math.min(1, s.flicker())));
        Matrix4f uniforms;
        if (direct) {
            uniforms = settings;
            // marched straight onto the screen, so the fade rides in the tint
            tint.w = opacity;
        } else {
            if (previous == null) {
                previous = newSky();
                shown = newSky();
                making = newSky();
                bakeDepth = device.createTexture(() -> "Arc Effects sky depth", 15, target.getDepthTexture().getFormat(), WIDTH, HEIGHT_PX, 1, 1);
                bakeDepthView = device.createTextureView(bakeDepth);
                sampler = device.createSampler(com.mojang.renderpearl.api.textures.AddressMode.REPEAT, com.mojang.renderpearl.api.textures.AddressMode.CLAMP_TO_EDGE,
                        com.mojang.renderpearl.api.textures.FilterMode.LINEAR, com.mojang.renderpearl.api.textures.FilterMode.LINEAR, 1, OptionalDouble.empty());
            }
            long now = System.nanoTime();
            double dt = Math.min(0.1, (now - lastFrame) / 1e9);
            lastFrame = now;
            if (baked != ArcClouds.fade().generation() || shown.from.distanceToSqr(camera) > 96 * 96) {
                // a new style, or a long jump: make the whole sky now
                baked = ArcClouds.fade().generation();
                column = 0;
                for (Sky sky : new Sky[] {previous, shown}) {
                    snapshot(sky, camera, ticks, drift, settings, tint, horizon);
                    bake(sky, 0, WIDTH, indexBuffer, indices);
                }
                snapshot(making, camera, ticks, drift, settings, tint, horizon);
            }
            if (column == 0) {
                snapshot(making, camera, ticks, drift, settings, tint, horizon);
            }
            int next = Math.min(WIDTH, column + Math.max(4, (int) (WIDTH * dt / CYCLE)));
            bake(making, column, next, indexBuffer, indices);
            column = next;
            if (column >= WIDTH) {
                Sky done = making;
                making = previous;
                previous = shown;
                shown = done;
                column = 0;
            }
            uniforms = new Matrix4f(
                    (float) (camera.x - previous.from.x - (drift - previous.drift)), (float) (camera.y - previous.from.y), (float) (camera.z - previous.from.z), column / (float) WIDTH,
                    (float) (camera.x - shown.from.x - (drift - shown.drift)), (float) (camera.y - shown.from.y), (float) (camera.z - shown.from.z), (float) (s.height() + thick - camera.y),
                    (float) Math.min(1, Math.max(thunder, s.flicker() * 0.95)), (float) s.flicker(), (float) (ticks % 200000), daylight,
                    (float) (camera.x - drift), (float) s.size(), (float) camera.z, opacity);
            tint.set(starsEnabled ? starDensity : 0.0F, starSize, (float) starColorA, (float) starColorB);
        }
        var transforms = RenderSystem.getDynamicUniforms().writeTransform(new Matrix4f(viewRotation), tint, horizon, uniforms);
        try (var pass = device.createCommandEncoder().createRenderPass(() -> "Arc Effects clouds",
                target.getColorTextureView(), Optional.empty(), target.getDepthTextureView(), OptionalDouble.empty())) {
            pass.setPipeline(RenderSystem.getCompiledPipeline(direct ? PIPELINE : VIEW_PIPELINE));
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transforms);
            if (!direct) {
                pass.setUniform("Sampler0", previous.view, sampler);
                pass.setUniform("Sampler1", shown.view, sampler);
                pass.setUniform("Sampler2", shown.view, sampler);
            }
            pass.setVertexBuffer(0, quad.slice());
            pass.setIndexBuffer(indexBuffer, indices.type());
            pass.drawIndexed(6, 1, 0, 0, 0);
        }
    }
}
