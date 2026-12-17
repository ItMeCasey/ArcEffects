package com.itmecasey.arceffects.client;

import com.itmecasey.arceffects.core.CloudFade;
import com.itmecasey.arceffects.core.Clouds;
import com.itmecasey.arceffects.core.Colors;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.io.IOException;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

/** Generated clouds as a volume, marched through by a shader over the sky. */
public final class CloudShader {
    private static boolean tried;
    private static ShaderInstance shader, baker, viewer;
    private static VertexBuffer quad;

    private static final int WIDTH = 3072, HEIGHT_PX = 1536;
    /** How long one new sky takes to make, in seconds. It is made a strip per frame, so this also spreads the cost. */
    private static final double CYCLE = 0.9;

    /** One baked sky, and where and when it was seen from. */
    private static final class Sky {
        TextureTarget target;
        Vec3 from = Vec3.ZERO;
        double drift;
        Matrix4f settings = new Matrix4f();
        float[] tint, horizon;
    }

    private static Sky previous, shown, making;
    private static int baked = -1;
    private static int column;
    private static long lastFrame;

    private static Sky newSky() {
        Sky sky = new Sky();
        sky.target = new TextureTarget(WIDTH, HEIGHT_PX, false, Minecraft.ON_OSX);
        GlStateManager._bindTexture(sky.target.getColorTextureId());
        // linear, and wrapping around in azimuth
        GlStateManager._texParameter(3553, 10241, 9729);
        GlStateManager._texParameter(3553, 10240, 9729);
        GlStateManager._texParameter(3553, 10242, 10497);
        GlStateManager._texParameter(3553, 10243, 33071);
        GlStateManager._bindTexture(0);
        return sky;
    }

    private static void snapshot(Sky sky, Vec3 camera, double drift, Matrix4f settings, float[] tint, float[] horizon) {
        sky.from = camera;
        sky.drift = drift;
        sky.settings = new Matrix4f(settings);
        sky.tint = tint;
        sky.horizon = horizon;
    }

    /** Renders columns [from, to) of a sky's texture, and puts back whatever was being drawn into. */
    private static void bake(Sky sky, int from, int to) {
        int framebuffer = GL11.glGetInteger(36006);
        int[] viewport = new int[4];
        GL11.glGetIntegerv(2978, viewport);
        sky.target.bindWrite(true);
        quad.bind();
        RenderSystem.enableScissor(from, 0, to - from, HEIGHT_PX);
        baker.safeGetUniform("Settings").set(sky.settings);
        baker.safeGetUniform("Tint").set(sky.tint[0], sky.tint[1], sky.tint[2], 1F);
        baker.safeGetUniform("Horizon").set(sky.horizon[0], sky.horizon[1], sky.horizon[2]);
        RenderSystem.disableBlend();
        quad.drawWithShader(new Matrix4f(), new Matrix4f(), baker);
        VertexBuffer.unbind();
        RenderSystem.disableScissor();
        GlStateManager._glBindFramebuffer(36160, framebuffer);
        GlStateManager._viewport(viewport[0], viewport[1], viewport[2], viewport[3]);
    }

    private CloudShader() {
    }

    /** Whether clouds are drawn by the shader. If it will not load, they stay the older geometry. */
    static boolean enabled() {
        if (!tried && RenderSystem.isOnRenderThread()) {
            tried = true;
            try {
                shader = SoftRenderer.load("arceffects_clouds", DefaultVertexFormat.POSITION);
            } catch (IOException | RuntimeException e) {
                org.slf4j.LoggerFactory.getLogger("Arc Effects").error("Could not load the cloud shader, drawing clouds without it", e);
            }
            try {
                baker = SoftRenderer.load("arceffects_clouds_bake", DefaultVertexFormat.POSITION);
                viewer = SoftRenderer.load("arceffects_clouds_view", DefaultVertexFormat.POSITION);
            } catch (IOException | RuntimeException e) {
                baker = viewer = null;
                org.slf4j.LoggerFactory.getLogger("Arc Effects").error("Could not load the cloud sky shaders, marching clouds every frame", e);
            }
        }
        return shader != null;
    }

    /** How far a storm style should pull the world's fog toward its own dark sky, 0 to 1. */
    public static float fogStorm() {
        Clouds.Style s = ArcClouds.style();
        return s == null || !enabled() ? 0 : (float) Math.min(1, s.flicker() * 0.95) * ArcClouds.amount();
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

    private static boolean skyHidden(Camera camera) {
        FogType fog = camera.getFluidInCamera();
        if (fog == FogType.LAVA || fog == FogType.POWDER_SNOW) {
            return true;
        }
        return camera.getEntity() instanceof LivingEntity living && (living.hasEffect(MobEffects.BLINDNESS) || living.hasEffect(MobEffects.DARKNESS));
    }

    private static void makeQuad() {
        quad = new VertexBuffer(VertexBuffer.Usage.STATIC);
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        b.vertex(-1, -1, 0).endVertex();
        b.vertex(1, -1, 0).endVertex();
        b.vertex(1, 1, 0).endVertex();
        b.vertex(-1, 1, 0).endVertex();
        quad.bind();
        quad.upload(b.end());
        VertexBuffer.unbind();
    }

    /** Draws the clouds over the sky that has just been drawn, before any of the world. */
    public static void draw(Matrix4f viewRotation, Matrix4f projection, Camera view) {
        Clouds.Style s = ArcClouds.style();
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (s == null || level == null || !level.dimensionType().hasSkyLight() || !enabled() || skyHidden(view)) {
            return;
        }
        if (quad == null) {
            makeQuad();
        }
        Vec3 camera = view.getPosition();
        float partial = partialTick();
        double ticks = level.getGameTime() + partial;
        double day = (level.getDayTime() % 24000 + partial) / 24000.0;
        double sunAngle = day * 2 * Math.PI;
        float daylight = (float) Math.max(0, Math.min(1, 0.5 + 1.6 * Math.sin(sunAngle)));
        CloudFade fade = ArcClouds.fade();
        fade.follow(ticks, camera.x, camera.z);
        double drift = fade.drift(ticks);
        float opacity = (float) fade.amount();
        float rain = level.getRainLevel(partial), thunder = level.getThunderLevel(partial);
        int color = Colors.mix(Colors.mix(s.color(), s.rainColor(), Math.min(1, rain)), s.stormColor(), Math.min(1, thunder));
        float coverage = (float) Math.min(1, s.coverage() + 0.3 * rain + 0.15 * thunder);
        Matrix4f settings = new Matrix4f(
                (float) ((camera.x + fade.shiftX()) % 100000), (float) camera.y, (float) ((camera.z + fade.shiftZ()) % 100000), (float) fade.time(ticks),
                (float) s.height(), coverage, (float) s.size(), (float) s.swirl(),
                (float) Math.cos(sunAngle), (float) Math.sin(sunAngle), 0.22F, daylight,
                rain, thunder, (float) s.flicker(), (float) (drift % 100000));
        float gray = Math.max(rain, thunder), bright = 0.06F + 0.94F * daylight;
        float[] tint = {(color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F, (color & 255) / 255F};
        float[] horizon = {(0.70F + (0.45F - 0.70F) * gray) * bright, (0.79F + (0.48F - 0.79F) * gray) * bright,
                (0.92F + (0.53F - 0.92F) * gray) * bright};
        // up in or above the layer there is no single sky to bake, so it is marched directly
        boolean direct = baker == null || viewer == null || (camera.y > s.height() - 6 && camera.y < s.height() + s.size() * (1.15 + 0.55 * Math.max(0, s.coverage() - 0.4)) * (1 + 0.62 * Math.min(1, s.flicker())));
        ShaderInstance program = direct ? shader : viewer;
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        int texture0 = RenderSystem.getShaderTexture(0), texture1 = RenderSystem.getShaderTexture(1);
        if (direct) {
            shader.safeGetUniform("Settings").set(settings);
            shader.safeGetUniform("Tint").set(tint[0], tint[1], tint[2], opacity);
            shader.safeGetUniform("Horizon").set(horizon[0], horizon[1], horizon[2]);
        } else {
            if (previous == null) {
                previous = newSky();
                shown = newSky();
                making = newSky();
                minecraft.getMainRenderTarget().bindWrite(true);
            }
            long now = System.nanoTime();
            double dt = Math.min(0.1, (now - lastFrame) / 1e9);
            lastFrame = now;
            if (baked != ArcClouds.fade().generation() || shown.from.distanceToSqr(camera) > 96 * 96 || (shown.from.y > s.height()) != (camera.y > s.height())) {
                // a new style, or a long jump: make the whole sky now
                baked = ArcClouds.fade().generation();
                column = 0;
                for (Sky sky : new Sky[] {previous, shown}) {
                    snapshot(sky, camera, drift, settings, tint, horizon);
                    bake(sky, 0, WIDTH);
                }
            }
            if (column == 0) {
                snapshot(making, camera, drift, settings, tint, horizon);
            }
            int next = Math.min(WIDTH, column + Math.max(4, (int) (WIDTH * dt / CYCLE)));
            bake(making, column, next);
            column = next;
            if (column >= WIDTH) {
                Sky done = making;
                making = previous;
                previous = shown;
                shown = done;
                column = 0;
            }
            viewer.safeGetUniform("Settings").set(new Matrix4f(
                    (float) (camera.x - previous.from.x - (drift - previous.drift)), (float) (camera.y - previous.from.y), (float) (camera.z - previous.from.z), column / (float) WIDTH,
                    (float) (camera.x - shown.from.x - (drift - shown.drift)), (float) (camera.y - shown.from.y), (float) (camera.z - shown.from.z), (float) (s.height() + s.size() * 0.5 - camera.y),
                    (float) Math.min(1, Math.max(thunder, s.flicker() * 0.95)), (float) s.flicker(), (float) (ticks % 200000), daylight,
                    (float) (camera.x - drift), (float) s.size(), (float) camera.z, opacity));
            RenderSystem.setShaderTexture(0, previous.target.getColorTextureId());
            RenderSystem.setShaderTexture(1, shown.target.getColorTextureId());
        }
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        quad.bind();
        quad.drawWithShader(viewRotation, projection, program);
        VertexBuffer.unbind();
        RenderSystem.setShaderTexture(0, texture0);
        RenderSystem.setShaderTexture(1, texture1);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
    }

    private static float partialTick() {
        return Minecraft.getInstance().getFrameTime();
    }
}
