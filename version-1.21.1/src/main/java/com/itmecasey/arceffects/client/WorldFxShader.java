package com.itmecasey.arceffects.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

/** Classic ShaderInstance renderer for Sonar, Light Shafts, Ground Mist, and Water Caustics (1.20.1 / 1.21.1). */
public final class WorldFxShader {
    public enum Mode {
        SONAR(0), LIGHT_SHAFT(1), GROUND_MIST(2), WATER_FX(3);
        final int id;
        Mode(int id) { this.id = id; }
    }

    private record Quad(float[] pos, float[] uv, float[] normals, int rgb, int subKind) {
        Quad(float[] pos, float[] uv, float nx, float ny, float nz, int rgb, int subKind) {
            this(pos, uv, new float[] {nx, ny, nz, nx, ny, nz, nx, ny, nz, nx, ny, nz}, rgb, subKind);
        }
    }

    private static final class Entry {
        final Mode mode;
        final List<Quad> quads;
        final double originX, originY, originZ;
        final float radius, opacity, intensity, speed, paramA, paramB, cycleSeconds;
        final int secondaryColor;
        final boolean loop;
        float startTime = Float.NaN;
        VertexBuffer vbo;
        boolean dirty = true;

        Entry(Mode mode, List<Quad> quads, double ox, double oy, double oz, float radius,
              int secondaryColor, float opacity, float intensity, float speed,
              float paramA, float paramB, float cycleSeconds, boolean loop) {
            this.mode = mode; this.quads = quads; this.originX = ox; this.originY = oy; this.originZ = oz;
            this.radius = radius; this.secondaryColor = secondaryColor; this.opacity = opacity;
            this.intensity = intensity; this.speed = speed; this.paramA = paramA; this.paramB = paramB;
            this.cycleSeconds = cycleSeconds; this.loop = loop;
        }

        void close() {
            if (vbo != null) { vbo.close(); vbo = null; }
        }

        void ensureUploaded() {
            if (!dirty) return;
            dirty = false;
            close();
            if (quads.isEmpty()) return;
            int[] cornerBits = {0, 1, 3, 2};
            BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
            for (Quad q : quads) {
                int c = q.rgb & 0xFFFFFF;
                int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
                for (int i = 0; i < 4; i++) {
                    buf.addVertex(q.pos[i*3], q.pos[i*3+1], q.pos[i*3+2]).setColor(r, g, b, 255).setUv(q.uv[i*2], q.uv[i*2+1]).setUv1(cornerBits[i], q.subKind).setUv2(16, 16).setNormal(q.normals[i*3], q.normals[i*3+1], q.normals[i*3+2]);
                }
            }
            vbo = new VertexBuffer(VertexBuffer.Usage.STATIC);
            vbo.bind();
            vbo.upload(buf.buildOrThrow());
            VertexBuffer.unbind();
        }
    }

    private static boolean tried;
    private static ShaderInstance shader;
    private static final Map<UUID, Entry> ENTRIES = new LinkedHashMap<>();
    private static ClientLevel lastLevel;
    private static final Matrix4f SCRATCH_UNIFORMS = new Matrix4f();
    private static final Matrix4f SCRATCH_MODEL_VIEW = new Matrix4f();

    private WorldFxShader() {
    }

    private static ShaderInstance load() {
        if (!tried) {
            tried = true;
            try {
                shader = new ShaderInstance(Minecraft.getInstance().getResourceManager(),
                        ResourceLocation.fromNamespaceAndPath("arceffects", "arceffects_world_fx"), DefaultVertexFormat.NEW_ENTITY);
            } catch (IOException e) {
                shader = null;
            }
        }
        return shader;
    }

    public static synchronized void putSonar(UUID id, BlockPos center, int radius, int primaryColor, int oreAccentColor,
                                             float opacity, float intensity, float speed, boolean loop) {
        remove(id);
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        int r = Math.max(4, Math.min(20, radius));
        List<Quad> quads = new ArrayList<>();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(), adj = new BlockPos.MutableBlockPos();
        float rSq = (r + 0.5f) * (r + 0.5f);
        double ox = center.getX() + 0.5, oy = center.getY() + 0.5, oz = center.getZ() + 0.5;
        float e = 0.012f;
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -Math.min(r, 10); dy <= Math.min(r, 10); dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (dx * dx + dy * dy + dz * dz > rSq) continue;
                    pos.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                    BlockState state = level.getBlockState(pos);
                    if (!state.isCollisionShapeFullBlock(level, pos)) continue;
                    String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
                    int subKind = path.contains("_ore") || path.contains("diamond") || path.contains("ancient_debris") ? 1 : 0;
                    float x0 = (float) (pos.getX() - ox), y0 = (float) (pos.getY() - oy), z0 = (float) (pos.getZ() - oz);
                    for (Direction dir : Direction.values()) {
                        adj.setWithOffset(pos, dir);
                        if (level.getBlockState(adj).isCollisionShapeFullBlock(level, adj)) continue;
                        quads.add(blockFaceQuad(x0, y0, z0, pos.getX(), pos.getY(), pos.getZ(), dir, e, primaryColor, subKind));
                    }
                }
            }
        }
        ENTRIES.put(id, new Entry(Mode.SONAR, quads, ox, oy, oz, r, oreAccentColor, opacity, intensity, speed, 2.2f, 1.0f, 3.8f, loop));
    }

    public static synchronized void putLightShaft(UUID id, Vec3 top, float length, float width,
                                                  float tiltX, float tiltZ, int primaryColor, int dustColor,
                                                  float opacity, float intensity, float speed) {
        remove(id);
        Vec3 bot = top.add(tiltX * length, -length, tiltZ * length);
        Vec3 delta = bot.subtract(top);
        Vec3 axis = delta.normalize();
        Vec3 u = Math.abs(axis.x) < 0.8 ? new Vec3(1, 0, 0).cross(axis).normalize() : new Vec3(0, 0, 1).cross(axis).normalize();
        Vec3 v = axis.cross(u).normalize();
        List<Quad> quads = new ArrayList<>(5);
        for (int i = -2; i <= 2; i++) {
            float spread = width * (0.35f * i);
            Vec3 offset = v.scale(spread * 0.55).add(u.scale(spread * 0.18));
            float hw = width * (1.1f + 0.18f * Math.abs(i));
            Vec3 t0 = offset.subtract(u.scale(hw * 0.62f)), t1 = offset.add(u.scale(hw * 0.62f));
            Vec3 b1 = delta.add(offset).add(u.scale(hw * 1.18f)), b0 = delta.add(offset).subtract(u.scale(hw * 1.18f));
            Vec3 n = u.cross(delta).normalize();
            quads.add(new Quad(new float[] {(float) b0.x, (float) b0.y, (float) b0.z, (float) b1.x, (float) b1.y, (float) b1.z,
                    (float) t1.x, (float) t1.y, (float) t1.z, (float) t0.x, (float) t0.y, (float) t0.z},
                    new float[] {0f, i * 1.7f, 1f, i * 1.7f, 1f, i * 1.7f + 1f, 0f, i * 1.7f + 1f},
                    (float) n.x, (float) n.y, (float) n.z, primaryColor, 0));
        }
        ENTRIES.put(id, new Entry(Mode.LIGHT_SHAFT, quads, top.x, top.y, top.z, length, dustColor, opacity, intensity, speed, width, 1.0f, 10.0f, true));
    }

    public static synchronized void putMist(UUID id, Vec3 center, float radius, float height, int mistColor,
                                            int emberColor, float opacity, float intensity, float speed, boolean includeVent) {
        remove(id);
        List<Quad> quads = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            float y = 0.08f + i * (height * 0.35f), r = radius * (1.0f - i * 0.14f);
            quads.add(new Quad(new float[] {-r, y, -r, r, y, -r, r, y, r, -r, y, r},
                    new float[] {(float) (center.x - r), (float) (center.z - r), (float) (center.x + r), (float) (center.z - r),
                            (float) (center.x + r), (float) (center.z + r), (float) (center.x - r), (float) (center.z + r)},
                    0f, 1f, 0f, mistColor, 0));
        }
        ENTRIES.put(id, new Entry(Mode.GROUND_MIST, quads, center.x, center.y, center.z, radius, emberColor, opacity, intensity, speed, 1f, 1f, 10f, true));
    }

    public static synchronized void putWaterFx(UUID id, Vec3 center, float radius, int primaryColor,
                                               int highlightColor, float opacity, float intensity, float speed, boolean ripples) {
        remove(id);
        List<Quad> quads = new ArrayList<>();
        float r = Math.max(1.0f, radius);
        quads.add(new Quad(new float[] {-r, 0.04f, -r, r, 0.04f, -r, r, 0.04f, r, -r, 0.04f, r},
                new float[] {(float) (center.x - r), (float) (center.z - r), (float) (center.x + r), (float) (center.z - r),
                        (float) (center.x + r), (float) (center.z + r), (float) (center.x - r), (float) (center.z + r)},
                0f, 1f, 0f, primaryColor, 0));
        if (ripples) {
            float rr = Math.max(1.2f, radius * 0.6f);
            quads.add(new Quad(new float[] {-rr, 0.08f, -rr, rr, 0.08f, -rr, rr, 0.08f, rr, -rr, 0.08f, rr},
                    new float[] {-rr, -rr, rr, -rr, rr, rr, -rr, rr}, 0f, 1f, 0f, primaryColor, 1));
        }
        ENTRIES.put(id, new Entry(Mode.WATER_FX, quads, center.x, center.y, center.z, r, highlightColor, opacity, intensity, speed, 0f, 1f, 10f, true));
    }

    public static synchronized void remove(UUID id) {
        Entry old = ENTRIES.remove(id);
        if (old != null) old.close();
    }

    public static synchronized void clear() {
        for (Entry e : ENTRIES.values()) e.close();
        ENTRIES.clear();
    }

    public static synchronized boolean hasVisible() {
        return !ENTRIES.isEmpty();
    }

    public static synchronized void draw(Matrix4fc viewRotation, Vec3 camera) {
        if (ENTRIES.isEmpty()) return;
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            if (lastLevel != null) { lastLevel = null; clear(); }
            return;
        }
        if (level != lastLevel) { lastLevel = level; clear(); return; }
        ShaderInstance sh = load();
        if (sh == null) return;

        float partial = minecraft.getTimer().getGameTimeDeltaPartialTick(false);
        float time = (float) ((level.getGameTime() + partial) / 20.0);
        Matrix4f proj = RenderSystem.getProjectionMatrix();

        RenderSystem.enableBlend();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();

        Iterator<Map.Entry<UUID, Entry>> it = ENTRIES.entrySet().iterator();
        while (it.hasNext()) {
            Entry e = it.next().getValue();
            if (Float.isNaN(e.startTime)) e.startTime = time;
            float age = (time - e.startTime) * e.speed;
            float progress = e.loop ? (((age / e.cycleSeconds) % 1.0f) + 1.0f) % 1.0f : age / e.cycleSeconds;
            if (!e.loop && progress >= 1.0f) { e.close(); it.remove(); continue; }
            e.ensureUploaded();
            if (e.vbo == null || e.quads.isEmpty()) continue;
            double dx = e.originX - camera.x, dy = e.originY - camera.y, dz = e.originZ - camera.z;
            if (dx * dx + dy * dy + dz * dz > 192 * 192) continue;
            if (e.mode == Mode.LIGHT_SHAFT) {
                RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            } else {
                RenderSystem.defaultBlendFunc();
            }
            int sec = e.secondaryColor & 0xFFFFFF;
            sh.safeGetUniform("ModelOffset").set((sec >> 16 & 255) / 255f, (sec >> 8 & 255) / 255f, (sec & 255) / 255f);
            sh.safeGetUniform("ColorModulator").set(1f, 1f, 1f, 1f);
            SCRATCH_UNIFORMS.set(time, e.opacity, e.intensity, e.speed, e.radius, e.paramA, e.paramB, (float) e.mode.id,
                    0f, 0f, 0f, progress, 0f, 0f, 0f, 0f);
            sh.safeGetUniform("TextureMat").set(SCRATCH_UNIFORMS);
            sh.safeGetUniform("FogStart").set(RenderSystem.getShaderFogStart());
            sh.safeGetUniform("FogEnd").set(RenderSystem.getShaderFogEnd());
            sh.safeGetUniform("FogShape").set(RenderSystem.getShaderFogShape().getIndex());
            SCRATCH_MODEL_VIEW.set(viewRotation).translate((float) dx, (float) dy, (float) dz);
            e.vbo.bind();
            e.vbo.drawWithShader(SCRATCH_MODEL_VIEW, proj, sh);
            VertexBuffer.unbind();
        }
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }

    private static Quad blockFaceQuad(float x0, float y0, float z0, int wx, int wy, int wz, Direction d, float e, int rgb, int subKind) {
        float x1 = x0 + 1f, y1 = y0 + 1f, z1 = z0 + 1f;
        return switch (d) {
            case UP -> new Quad(new float[] {x0, y1 + e, z0, x1, y1 + e, z0, x1, y1 + e, z1, x0, y1 + e, z1},
                    new float[] {wx, wz, wx + 1, wz, wx + 1, wz + 1, wx, wz + 1}, 0, 1, 0, rgb, subKind);
            case DOWN -> new Quad(new float[] {x0, y0 - e, z1, x1, y0 - e, z1, x1, y0 - e, z0, x0, y0 - e, z0},
                    new float[] {wx, wz, wx + 1, wz, wx + 1, wz + 1, wx, wz + 1}, 0, -1, 0, rgb, subKind);
            case SOUTH -> new Quad(new float[] {x0, y0, z1 + e, x1, y0, z1 + e, x1, y1, z1 + e, x0, y1, z1 + e},
                    new float[] {wx, wy, wx + 1, wy, wx + 1, wy + 1, wx, wy + 1}, 0, 0, 1, rgb, subKind);
            case NORTH -> new Quad(new float[] {x1, y0, z0 - e, x0, y0, z0 - e, x0, y1, z0 - e, x1, y1, z0 - e},
                    new float[] {wx, wy, wx + 1, wy, wx + 1, wy + 1, wx, wy + 1}, 0, 0, -1, rgb, subKind);
            case EAST -> new Quad(new float[] {x1 + e, y0, z1, x1 + e, y0, z0, x1 + e, y1, z0, x1 + e, y1, z1},
                    new float[] {wz, wy, wz + 1, wy, wz + 1, wy + 1, wz, wy + 1}, 1, 0, 0, rgb, subKind);
            case WEST -> new Quad(new float[] {x0 - e, y0, z0, x0 - e, y0, z1, x0 - e, y1, z1, x0 - e, y1, z0},
                    new float[] {wz, wy, wz + 1, wy, wz + 1, wy + 1, wz, wy + 1}, -1, 0, 0, rgb, subKind);
        };
    }
}
