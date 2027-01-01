package com.itmecasey.arceffects.client;

import com.itmecasey.arceffects.core.ForcefieldConfig;
import com.itmecasey.arceffects.core.ForcefieldMesh;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.io.IOException;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

/** Classic ShaderInstance renderer for continuous multi-block Energy Forcefields (1.20.1 / 1.21.1). */
public final class ForcefieldShader {
    private static boolean tried;
    private static ShaderInstance shader;
    private static final Map<UUID, Entry> FIELDS = new LinkedHashMap<>();
    private static ClientLevel lastLevel;
    private static final Matrix4f SCRATCH_UNIFORMS = new Matrix4f();
    private static final Matrix4f SCRATCH_MODEL_VIEW = new Matrix4f();
    private static final Set<Integer> SCRATCH_SEEN_IDS = new HashSet<>();
    private static final float[] SCRATCH_PARAMS = new float[6];

    private static final class Entry {
        final List<ForcefieldMesh.Quad> quads;
        final ForcefieldMesh.Orientation orientation;
        final double originX, originY, originZ;
        final double minX, minY, minZ, maxX, maxY, maxZ;
        ForcefieldConfig config;
        VertexBuffer vbo;
        boolean dirty = true;
        final Map<Integer, Float> lastEntitySide = new HashMap<>();
        float rippleOriginX, rippleOriginY, rippleOriginZ;
        float rippleStartTime = -999f;

        Entry(List<ForcefieldMesh.Quad> quads, ForcefieldMesh.Orientation orientation, ForcefieldConfig config) {
            this.quads = quads;
            this.orientation = orientation;
            this.config = config;
            float ax = Float.POSITIVE_INFINITY, ay = Float.POSITIVE_INFINITY, az = Float.POSITIVE_INFINITY;
            float bx = Float.NEGATIVE_INFINITY, by = Float.NEGATIVE_INFINITY, bz = Float.NEGATIVE_INFINITY;
            for (ForcefieldMesh.Quad q : quads) {
                float[] p = q.positions();
                for (int i = 0; i < 12; i += 3) {
                    ax = Math.min(ax, p[i]); ay = Math.min(ay, p[i + 1]); az = Math.min(az, p[i + 2]);
                    bx = Math.max(bx, p[i]); by = Math.max(by, p[i + 1]); bz = Math.max(bz, p[i + 2]);
                }
            }
            if (quads.isEmpty()) {
                originX = originY = originZ = 0;
                minX = minY = minZ = maxX = maxY = maxZ = 0;
            } else {
                originX = Math.floor(ax); originY = Math.floor(ay); originZ = Math.floor(az);
                minX = ax; minY = ay; minZ = az; maxX = bx; maxY = by; maxZ = bz;
            }
        }

        void close() {
            if (vbo != null) {
                vbo.close();
                vbo = null;
            }
        }

        void ensureUploaded() {
            if (!dirty) return;
            dirty = false;
            close();
            if (quads.isEmpty()) return;
            int edgeRgb = config.edgeColor() & 0xFFFFFF;
            int r = (edgeRgb >> 16) & 255, g = (edgeRgb >> 8) & 255, b = edgeRgb & 255;
            int[] cornerBits = {0, 1, 3, 2};
            BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
            for (ForcefieldMesh.Quad q : quads) {
                float[] pos = q.positions();
                float[] uv = q.planeUVs();
                int w16 = Math.max(1, Math.min(32767, Math.round(q.width() * 16f)));
                int h16 = Math.max(1, Math.min(32767, Math.round(q.height() * 16f)));
                float nx = q.nx(), ny = q.ny(), nz = q.nz();
                int u1 = q.edgeMask();
                for (int i = 0; i < 4; i++) {
                    float x = (float) (pos[i * 3] - originX);
                    float y = (float) (pos[i * 3 + 1] - originY);
                    float z = (float) (pos[i * 3 + 2] - originZ);
                    float u = uv[i * 2], v = uv[i * 2 + 1];
                    int v1 = cornerBits[i];
                    buf.addVertex(x, y, z).setColor(r, g, b, 255).setUv(u, v).setUv1(u1, v1).setUv2(w16, h16).setNormal(nx, ny, nz);
                }
            }
            vbo = new VertexBuffer(VertexBuffer.Usage.STATIC);
            vbo.bind();
            vbo.upload(buf.buildOrThrow());
            VertexBuffer.unbind();
        }
    }

    private ForcefieldShader() {
    }

    private static ShaderInstance load() {
        if (!tried) {
            tried = true;
            try {
                shader = SoftRenderer.load("arceffects_forcefield", DefaultVertexFormat.NEW_ENTITY);
            } catch (IOException e) {
                shader = null;
            }
        }
        return shader;
    }

    public static synchronized void put(UUID id, Collection<ForcefieldMesh.Cell> cells,
                                        ForcefieldMesh.Orientation orientation, ForcefieldConfig config) {
        remove(id);
        FIELDS.put(id, new Entry(ForcefieldMesh.build(cells, orientation, config.thickness()), orientation, config));
    }

    public static synchronized void putBox(UUID id, int minX, int minY, int minZ, int maxX, int maxY, int maxZ,
                                           ForcefieldMesh.Orientation orientation, ForcefieldConfig config) {
        remove(id);
        FIELDS.put(id, new Entry(ForcefieldMesh.buildBox(minX, minY, minZ, maxX, maxY, maxZ, orientation, config.thickness()), orientation, config));
    }

    public static synchronized void putDome(UUID id, float cx, float baseY, float cz, float radius, ForcefieldConfig config) {
        remove(id);
        FIELDS.put(id, new Entry(ForcefieldMesh.buildDome(cx, baseY, cz, radius, 36, 16), ForcefieldMesh.Orientation.VOLUME, config));
    }

    public static synchronized void putPad(UUID id, int cx, int y, int cz, int radius, ForcefieldConfig config) {
        remove(id);
        FIELDS.put(id, new Entry(ForcefieldMesh.buildPad(cx, y, cz, radius), ForcefieldMesh.Orientation.HORIZONTAL, config));
    }

    public static synchronized boolean updateConfig(UUID id, ForcefieldConfig config) {
        Entry e = FIELDS.get(id);
        if (e == null) return false;
        if (e.config.edgeColor() != config.edgeColor()) e.dirty = true;
        e.config = config;
        return true;
    }

    public static synchronized void remove(UUID id) {
        Entry old = FIELDS.remove(id);
        if (old != null) old.close();
    }

    public static synchronized void clear() {
        for (Entry e : FIELDS.values()) e.close();
        FIELDS.clear();
        pendingDraw = false;
        pendingCamera = null;
    }

    private static boolean pendingDraw;
    private static final org.joml.Matrix4f pendingView = new org.joml.Matrix4f();
    private static Vec3 pendingCamera;

    public static synchronized void defer(Matrix4fc viewRotation, Vec3 camera) {
        if (FIELDS.isEmpty()) {
            pendingDraw = false;
            return;
        }
        pendingView.set(viewRotation);
        pendingCamera = camera;
        pendingDraw = true;
    }

    public static synchronized boolean hasPending() {
        return pendingDraw && pendingCamera != null;
    }

    public static synchronized void drawPending() {
        if (!pendingDraw || pendingCamera == null) {
            return;
        }
        pendingDraw = false;
        Vec3 cam = pendingCamera;
        pendingCamera = null;
        draw(pendingView, cam);
    }

    public static synchronized boolean hasVisible() {
        return !FIELDS.isEmpty();
    }

    public static synchronized void draw(Matrix4fc viewRotation, Vec3 camera) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            if (lastLevel != null) {
                lastLevel = null;
                clear();
            }
            return;
        }
        if (level != lastLevel) {
            if (lastLevel != null) {
                clear();
            }
            lastLevel = level;
        }
        if (FIELDS.isEmpty()) return;
        ShaderInstance sh = load();
        if (sh == null) return;

        float partial = minecraft.getTimer().getGameTimeDeltaPartialTick(false);
        float time = (float) ((level.getGameTime() + partial) / 20.0);
        Matrix4f proj = RenderSystem.getProjectionMatrix();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();

        for (Entry e : FIELDS.values()) {
            e.ensureUploaded();
            if (e.vbo == null || e.quads.isEmpty()) continue;
            double cx = (e.minX + e.maxX) * 0.5 - camera.x;
            double cy = (e.minY + e.maxY) * 0.5 - camera.y;
            double cz = (e.minZ + e.maxZ) * 0.5 - camera.z;
            if (cx * cx + cy * cy + cz * cz > 192 * 192) continue;

            ForcefieldConfig cfg = e.config;
            cfg.copyActiveStyleParams(SCRATCH_PARAMS);
            float[] p = SCRATCH_PARAMS;

            float ripX = 0f, ripY = 0f, ripZ = 0f, ripPacked = 0f;
            if (cfg.rippleEnabled() && cfg.rippleStrength() > 0.001f) {
                double r = cfg.rippleRadius();
                AABB search = new AABB(e.minX - r, e.minY - r, e.minZ - r, e.maxX + r, e.maxY + r, e.maxZ + r);
                List<Entity> nearby = level.getEntities(null, search);
                double bestSq = r * r;
                Entity nearest = null;
                double midX = (e.minX + e.maxX) * 0.5, midY = (e.minY + e.maxY) * 0.5, midZ = (e.minZ + e.maxZ) * 0.5;
                SCRATCH_SEEN_IDS.clear();
                for (Entity ent : nearby) {
                    int eid = ent.getId();
                    SCRATCH_SEEN_IDS.add(eid);
                    Vec3 ep = ent.getPosition(partial).add(0, ent.getBbHeight() * 0.5, 0);
                    double clX = Math.max(e.minX, Math.min(e.maxX, ep.x));
                    double clY = Math.max(e.minY, Math.min(e.maxY, ep.y));
                    double clZ = Math.max(e.minZ, Math.min(e.maxZ, ep.z));
                    double dSq = ep.distanceToSqr(clX, clY, clZ);
                    if (dSq < bestSq) { bestSq = dSq; nearest = ent; }
                    float side = e.orientation == ForcefieldMesh.Orientation.NORTH_SOUTH ? (float) (ep.z - midZ)
                            : e.orientation == ForcefieldMesh.Orientation.EAST_WEST ? (float) (ep.x - midX)
                            : e.orientation == ForcefieldMesh.Orientation.HORIZONTAL ? (float) (ep.y - midY)
                            : (float) Math.sqrt(dSq);
                    Float prev = e.lastEntitySide.put(eid, side);
                    if (e.orientation != ForcefieldMesh.Orientation.VOLUME && prev != null && prev * side < 0f && dSq < 0.75) {
                        e.rippleOriginX = (float) clX; e.rippleOriginY = (float) clY; e.rippleOriginZ = (float) clZ;
                        e.rippleStartTime = time;
                    }
                }
                e.lastEntitySide.keySet().retainAll(SCRATCH_SEEN_IDS);
                float ripDuration = 1.25f;
                float age = time - e.rippleStartTime;
                int radSteps = Math.max(2, Math.min(64, Math.round((float) (r * 4.0))));
                if (age >= 0f && age < ripDuration) {
                    float prog = Math.max(0.001f, Math.min(0.999f, age / ripDuration));
                    ripX = (float) (e.rippleOriginX - e.originX);
                    ripY = (float) (e.rippleOriginY - e.originY);
                    ripZ = (float) (e.rippleOriginZ - e.originZ);
                    ripPacked = radSteps + prog;
                } else if (nearest != null && bestSq < 0.65 * 0.65) {
                    Vec3 ep = nearest.getPosition(partial).add(0, nearest.getBbHeight() * 0.5, 0);
                    ripX = (float) (Math.max(e.minX, Math.min(e.maxX, ep.x)) - e.originX);
                    ripY = (float) (Math.max(e.minY, Math.min(e.maxY, ep.y)) - e.originY);
                    ripZ = (float) (Math.max(e.minZ, Math.min(e.maxZ, ep.z)) - e.originZ);
                    ripPacked = -(radSteps + Math.max(0.01f, Math.min(0.999f, cfg.rippleStrength() / 4.0f)));
                }
            }

            int sec = cfg.secondaryColor() & 0xFFFFFF;
            sh.safeGetUniform("ModelOffset").set((sec >> 16 & 255) / 255f, (sec >> 8 & 255) / 255f, (sec & 255) / 255f);
            sh.safeGetUniform("AeColor").set(ripX, ripY, ripZ, ripPacked);
            SCRATCH_UNIFORMS.set(
                    time, cfg.opacity(), cfg.intensity(), cfg.speed(),
                    cfg.scale(), cfg.edgeWidth(), cfg.edgeIntensity(), cfg.fresnelStrength(),
                    p[0], p[1], p[2], p[3],
                    p[4], p[5], (float) cfg.style().id(), (float) (cfg.color() & 0xFFFFFF));
            sh.safeGetUniform("AeParams").set(SCRATCH_UNIFORMS);
            sh.safeGetUniform("FogStart").set(RenderSystem.getShaderFogStart());
            sh.safeGetUniform("FogEnd").set(RenderSystem.getShaderFogEnd());
            sh.safeGetUniform("FogShape").set(RenderSystem.getShaderFogShape().getIndex());
            SCRATCH_MODEL_VIEW.set(viewRotation).translate((float) (e.originX - camera.x), (float) (e.originY - camera.y), (float) (e.originZ - camera.z));
            e.vbo.bind();
            e.vbo.drawWithShader(SCRATCH_MODEL_VIEW, proj, sh);
            VertexBuffer.unbind();
        }
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }
}
