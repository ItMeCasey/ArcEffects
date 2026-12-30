package com.itmecasey.arceffects.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector4f;

/** GPU Gems 3 screen-space sun/moon god rays pass for 1.20.1 / 1.21.1. */
public final class GodRaysShader {
    private static boolean tried;
    private static ShaderInstance shader;
    private static VertexBuffer quad;
    private static boolean enabled;
    private static float intensity = 1.0f;
    private static float density = 0.92f, weight = 0.24f, decay = 0.965f, exposure = 0.42f;
    private static final Matrix4f SCRATCH_UNIFORMS = new Matrix4f();
    private static final Matrix4f SCRATCH_IDENTITY = new Matrix4f();
    private static final Vector4f SCRATCH_SUN = new Vector4f();

    private GodRaysShader() {
    }

    public static void setEnabled(boolean on) { enabled = on; }
    public static boolean isEnabled() { return enabled; }
    public static void setIntensity(float v) { intensity = Math.max(0f, Math.min(3f, v)); }

    public static void setParams(float d, float w, float dc, float e) {
        density = Math.max(0.1f, Math.min(1.5f, d));
        weight = Math.max(0.01f, Math.min(1.0f, w));
        decay = Math.max(0.8f, Math.min(0.999f, dc));
        exposure = Math.max(0.01f, Math.min(2.0f, e));
    }

    private static ShaderInstance load() {
        if (!tried) {
            tried = true;
            try {
                shader = new ShaderInstance(Minecraft.getInstance().getResourceManager(),
                        new ResourceLocation("arceffects", "arceffects_god_rays"), DefaultVertexFormat.POSITION);
            } catch (IOException e) {
                shader = null;
            }
        }
        return shader;
    }

    public static void draw(Matrix4fc viewRotation, Matrix4fc projection) {
        if (!enabled || intensity <= 0.002f) return;
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || !level.dimensionType().hasSkyLight()) return;
        ShaderInstance sh = load();
        if (sh == null) return;

        float partial = minecraft.getFrameTime();
        double day = (level.getDayTime() % 24000 + partial) / 24000.0;
        double sunAngle = day * Math.PI * 2.0;
        float sx = (float) Math.cos(sunAngle), sy = (float) Math.sin(sunAngle), sz = 0f;
        boolean isNight = sy < -0.05f;
        if (isNight) { sx = -sx; sy = -sy; }
        float elev = Math.max(0f, sy);
        if (elev < 0.02f) return;

        Vec3 look = minecraft.gameRenderer.getMainCamera().getLookVector() == null ? Vec3.ZERO
                : new Vec3(minecraft.gameRenderer.getMainCamera().getLookVector());
        float dot = (float) (sx * look.x + sy * look.y + sz * look.z);
        if (dot <= 0.05f) return;

        SCRATCH_SUN.set(sx, sy, sz, 0f);
        viewRotation.transform(SCRATCH_SUN);
        SCRATCH_SUN.w = 1f;
        projection.transform(SCRATCH_SUN);
        if (SCRATCH_SUN.w <= 0.0001f) return;
        float sunU = (SCRATCH_SUN.x / SCRATCH_SUN.w) * 0.5f + 0.5f;
        float sunV = (SCRATCH_SUN.y / SCRATCH_SUN.w) * 0.5f + 0.5f;
        if (sunU < -0.6f || sunU > 1.6f || sunV < -0.6f || sunV > 1.6f) return;

        float rain = level.getRainLevel(partial);
        float facingWeight = (float) Math.pow(Math.min(1f, dot), 1.4) * (1f - rain * 0.8f);
        float r, g, b;
        if (isNight) {
            r = 0.62f; g = 0.78f; b = 1.0f; facingWeight *= 0.65f;
        } else {
            float golden = Math.max(0f, 1f - elev * 2.2f);
            r = 1.0f; g = 0.94f - golden * 0.24f; b = 0.80f - golden * 0.40f;
        }

        if (quad == null) {
            quad = new VertexBuffer(VertexBuffer.Usage.STATIC);
            quad.bind();
            BufferBuilder buf = Tesselator.getInstance().getBuilder();
            buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
            buf.vertex(-1, -1, 0).endVertex(); buf.vertex(1, -1, 0).endVertex(); buf.vertex(1, 1, 0).endVertex(); buf.vertex(-1, 1, 0).endVertex();
            quad.upload(buf.end());
            VertexBuffer.unbind();
        }

        SCRATCH_UNIFORMS.set(sunU, sunV, facingWeight, intensity, density, weight, decay, exposure,
                0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f);
        sh.safeGetUniform("TextureMat").set(SCRATCH_UNIFORMS);
        sh.safeGetUniform("ColorModulator").set(r, g, b, 1.0f);
        sh.setSampler("Sampler0", minecraft.getMainRenderTarget().getDepthTextureId());

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        quad.bind();
        quad.drawWithShader(SCRATCH_IDENTITY, SCRATCH_IDENTITY, sh);
        VertexBuffer.unbind();
        RenderSystem.enableDepthTest();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }
}
