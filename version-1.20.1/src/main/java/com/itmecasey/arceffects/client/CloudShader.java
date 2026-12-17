package com.itmecasey.arceffects.client;

import com.itmecasey.arceffects.core.Clouds;
import com.itmecasey.arceffects.core.Colors;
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

/** Generated clouds as a volume, marched through by a shader over the sky. */
public final class CloudShader {
    private static boolean tried;
    private static ShaderInstance shader;
    private static VertexBuffer quad;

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
        }
        return shader != null;
    }

    /** How far a storm style should pull the world's fog toward its own dark sky, 0 to 1. */
    public static float fogStorm() {
        Clouds.Style s = ArcClouds.style();
        return s == null || !enabled() ? 0 : (float) Math.min(1, s.flicker() * 0.95);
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
        float rain = level.getRainLevel(partial), thunder = level.getThunderLevel(partial);
        int color = Colors.mix(Colors.mix(s.color(), s.rainColor(), Math.min(1, rain)), s.stormColor(), Math.min(1, thunder));
        float coverage = (float) Math.min(1, s.coverage() + 0.3 * rain + 0.15 * thunder);
        Matrix4f settings = new Matrix4f(
                (float) (camera.x % 100000), (float) camera.y, (float) (camera.z % 100000), (float) (ticks % 200000),
                (float) s.height(), coverage, (float) s.size(), (float) s.swirl(),
                (float) Math.cos(sunAngle), (float) Math.sin(sunAngle), 0.22F, daylight,
                rain, thunder, (float) s.flicker(), (float) ((ticks / 20 * s.speed()) % 100000));
        float gray = Math.max(rain, thunder), bright = 0.06F + 0.94F * daylight;
        shader.safeGetUniform("Settings").set(settings);
        shader.safeGetUniform("Tint").set((color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F, (color & 255) / 255F, 1F);
        shader.safeGetUniform("Horizon").set((0.70F + (0.45F - 0.70F) * gray) * bright, (0.79F + (0.48F - 0.79F) * gray) * bright,
                (0.92F + (0.53F - 0.92F) * gray) * bright);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        quad.bind();
        quad.drawWithShader(viewRotation, projection, shader);
        VertexBuffer.unbind();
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
