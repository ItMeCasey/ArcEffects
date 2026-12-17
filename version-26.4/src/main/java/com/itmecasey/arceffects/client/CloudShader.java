package com.itmecasey.arceffects.client;

import com.itmecasey.arceffects.core.CloudFade;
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
import java.util.Optional;
import java.util.OptionalDouble;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.textures.AddressMode;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.renderer.RenderPassLayouts;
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
    public static final RenderPipeline BAKE_PIPELINE = RenderPipeline.builder()
            .withBindGroupLayout(BindGroupLayouts.GLOBALS)
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withLocation(Identifier.fromNamespaceAndPath("arceffects", "pipeline/clouds_bake"))
            .withVertexShader(Identifier.fromNamespaceAndPath("arceffects", "core/clouds"))
            .withFragmentShader(Identifier.fromNamespaceAndPath("arceffects", "core/clouds"))
            .withShaderDefine("BAKE")
            .withVertexBinding(0, DefaultVertexFormat.POSITION)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withColorTargetState(ColorTargetState.DEFAULT)
            .withCull(false)
            .build();
    public static final RenderPipeline VIEW_PIPELINE = RenderPipeline.builder()
            .withBindGroupLayout(BindGroupLayouts.GLOBALS)
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withBindGroupLayout(BindGroupLayouts.SAMPLER0_SAMPLER1_SAMPLER2)
            .withLocation(Identifier.fromNamespaceAndPath("arceffects", "pipeline/clouds_view"))
            .withVertexShader(Identifier.fromNamespaceAndPath("arceffects", "core/clouds"))
            .withFragmentShader(Identifier.fromNamespaceAndPath("arceffects", "core/clouds_view"))
            .withVertexBinding(0, DefaultVertexFormat.POSITION)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withCull(false)
            .build();
    private static final int WIDTH = 3072, HEIGHT_PX = 1536;
    /** How long one new sky takes to make, in seconds. It is made a strip per frame, so this also spreads the cost. */
    private static final double CYCLE = 0.9;

    /** One baked sky, and where and when it was seen from. */
    private static final class Sky {
        GpuTexture texture;
        GpuTextureView view;
        Vec3 from = Vec3.ZERO;
        double ticks, drift;
        Matrix4f settings = new Matrix4f();
        Vector4f tint = new Vector4f();
        Vector3f horizon = new Vector3f();
    }

    private static Sky previous, shown, making;
    private static GpuSampler sampler;
    private static int baked = -1;
    private static int column;
    private static long lastFrame;
    private static GpuBuffer quad;
    private static boolean enabled;
    /** What {@link #prepare} left for {@link #draw} this frame, or null with nothing to draw. */
    private static GpuBufferSlice ready;
    private static boolean direct;

    private static Sky newSky() {
        Sky sky = new Sky();
        var device = RenderSystem.getDevice();
        sky.texture = device.createTexture(() -> "Arc Effects sky", 15, GpuFormat.RGBA8_UNORM, WIDTH, HEIGHT_PX, 1, 1);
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
    private static void bake(Sky sky, int from, int to, GpuBuffer indexBuffer, RenderSystem.AutoStorageIndexBuffer indices) {
        var transforms = RenderSystem.getDynamicUniforms().writeTransform(new Matrix4f(), sky.tint, sky.horizon, sky.settings);
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Arc Effects cloud bake",
                RenderPassLayouts.COLOR_ONLY, sky.view, Optional.empty())) {
            pass.setPipeline(RenderSystem.getCompiledPipeline(BAKE_PIPELINE, pass.activeSubpass()));
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transforms);
            pass.enableScissor(from, 0, to - from, HEIGHT_PX);
            pass.setVertexBuffer(0, quad.slice());
            pass.setIndexBuffer(indexBuffer, indices.type());
            pass.drawIndexed(6, 1, 0, 0, 0);
        }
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

    /**
     * Gets this frame's clouds ready, including the next strip of the sky texture. Baking takes render passes of its own, so
     * this runs before the pass the sky is drawn in is opened.
     */
    public static void prepare(Matrix4fc viewRotation, Vec3 camera) {
        ready = null;
        Clouds.Style s = ArcClouds.style();
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (!enabled || s == null || level == null || !level.dimensionType().hasSkyLight()) {
            return;
        }
        var device = RenderSystem.getDevice();
        if (quad == null) {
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
        double thick = s.size() * 0.5;
        // up in or above the layer there is no single sky to bake, so it is marched directly
        direct = (camera.y > s.height() - 6 && camera.y < s.height() + s.size() * (1.15 + 0.55 * Math.max(0, s.coverage() - 0.4)) * (1 + 0.62 * Math.min(1, s.flicker())));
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
                sampler = device.createSampler(AddressMode.REPEAT, AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.LINEAR, 1, OptionalDouble.empty());
            }
            long now = System.nanoTime();
            double dt = Math.min(0.1, (now - lastFrame) / 1e9);
            lastFrame = now;
            if (baked != ArcClouds.fade().generation() || shown.from.distanceToSqr(camera) > 96 * 96 || (shown.from.y > s.height()) != (camera.y > s.height())) {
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
        }
        ready = RenderSystem.getDynamicUniforms().writeTransform(new Matrix4f(viewRotation), tint, horizon, uniforms);
    }

    /** Draws into the sky's pass, which is still open: straight into the frame, or into the sky texture with improved fog. */
    public static void draw(RenderPass pass) {
        var transforms = ready;
        if (transforms == null) {
            return;
        }
        ready = null;
        var indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        indices.requestIndexCount(6);
        var indexBuffer = indices.getBuffer(6);
        pass.pushDebugGroup(() -> "Arc Effects clouds");
        pass.setPipeline(RenderSystem.getCompiledPipeline(direct ? PIPELINE : VIEW_PIPELINE, pass.activeSubpass()));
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
        pass.popDebugGroup();
    }
}
