package com.itmecasey.arceffects.client;

import com.itmecasey.arceffects.core.ForcefieldConfig;
import com.itmecasey.arceffects.core.ForcefieldMesh;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPassLayouts;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * Client-side shader renderer for continuous multi-block Energy Forcefields.
 * Each forcefield builds its culled vertex buffer once (cached on the GPU) and draws every frame
 * using a single {@code DynamicTransforms} uniform upload — zero per-frame mesh rebuilds.
 */
public final class ForcefieldShader {
    public static final RenderPipeline PIPELINE = RenderPipeline.builder()
            .withBindGroupLayout(BindGroupLayouts.GLOBALS)
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withBindGroupLayout(BindGroupLayouts.FOG)
            .withLocation(Identifier.fromNamespaceAndPath("arceffects", "pipeline/forcefield"))
            .withVertexShader(Identifier.fromNamespaceAndPath("arceffects", "core/forcefield"))
            .withFragmentShader(Identifier.fromNamespaceAndPath("arceffects", "core/forcefield"))
            .withVertexBinding(0, DefaultVertexFormat.ENTITY)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withCull(false)
            .build();

    private static final int STRIDE = 36;
    private static final Map<UUID, Entry> FIELDS = new LinkedHashMap<>();
    private static ClientLevel lastLevel;
    private static final Vector3f SCRATCH_SECONDARY = new Vector3f();
    private static final Vector4f SCRATCH_COLOR_MOD = new Vector4f();
    private static final Matrix4f SCRATCH_UNIFORMS = new Matrix4f();
    private static final Matrix4f SCRATCH_MODEL_VIEW = new Matrix4f();
    private static final java.util.Set<Integer> SCRATCH_SEEN_IDS = new java.util.HashSet<>();
    private static final float[] SCRATCH_PARAMS = new float[6];

    private static final class Entry {
        final List<ForcefieldMesh.Quad> quads;
        final double originX, originY, originZ;
        final double minX, minY, minZ, maxX, maxY, maxZ;
        ForcefieldConfig config;
        GpuBuffer vertices;
        int quadCount;
        boolean dirty = true;
        com.mojang.renderpearl.api.buffers.GpuBufferSlice preparedTransforms;
        boolean visibleThisFrame;
        // Walk-through ripple state
        final ForcefieldMesh.Orientation orientation;
        final Map<Integer, Float> lastEntitySide = new java.util.HashMap<>();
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
                    ax = Math.min(ax, p[i]);
                    ay = Math.min(ay, p[i + 1]);
                    az = Math.min(az, p[i + 2]);
                    bx = Math.max(bx, p[i]);
                    by = Math.max(by, p[i + 1]);
                    bz = Math.max(bz, p[i + 2]);
                }
            }
            if (quads.isEmpty()) {
                originX = originY = originZ = 0;
                minX = minY = minZ = maxX = maxY = maxZ = 0;
            } else {
                originX = Math.floor(ax);
                originY = Math.floor(ay);
                originZ = Math.floor(az);
                minX = ax; minY = ay; minZ = az;
                maxX = bx; maxY = by; maxZ = bz;
            }
        }

        void close() {
            if (vertices != null) {
                vertices.close();
                vertices = null;
            }
        }

        void ensureUploaded() {
            if (!dirty) {
                return;
            }
            dirty = false;
            close();
            quadCount = quads.size();
            if (quadCount == 0) {
                return;
            }
            int bytes = quadCount * 4 * STRIDE;
            ByteBuffer buf = ByteBuffer.allocateDirect(bytes).order(ByteOrder.nativeOrder());
            int edgeRgb = config.edgeColor() & 0xFFFFFF;
            int edgeAbgr = 0xFF000000 | (edgeRgb >> 16 & 0xFF) | (edgeRgb & 0xFF00) | ((edgeRgb & 0xFF) << 16);
            int[] cornerBits = {0, 1, 3, 2}; // (0,0), (1,0), (1,1), (0,1)
            for (ForcefieldMesh.Quad q : quads) {
                float[] pos = q.positions();
                float[] uv = q.planeUVs();
                short w16 = (short) Math.max(1, Math.min(32767, Math.round(q.width() * 16f)));
                short h16 = (short) Math.max(1, Math.min(32767, Math.round(q.height() * 16f)));
                int normalPacked = packNormal(q.nx(), q.ny(), q.nz());
                for (int i = 0; i < 4; i++) {
                    buf.putFloat((float) (pos[i * 3] - originX));
                    buf.putFloat((float) (pos[i * 3 + 1] - originY));
                    buf.putFloat((float) (pos[i * 3 + 2] - originZ));
                    buf.putInt(edgeAbgr);
                    buf.putFloat(uv[i * 2]);
                    buf.putFloat(uv[i * 2 + 1]);
                    buf.putShort((short) q.edgeMask());
                    buf.putShort((short) cornerBits[i]);
                    buf.putShort(w16);
                    buf.putShort(h16);
                    buf.putInt(normalPacked);
                }
            }
            buf.flip();
            var device = RenderSystem.getDevice();
            vertices = device.createBuffer(() -> "Arc Effects forcefield", 40, bytes);
            device.createCommandEncoder().writeToBuffer(vertices.slice(), buf);
        }
    }

    private ForcefieldShader() {
    }

    /** Registers or replaces a forcefield built from connected block cells. */
    public static synchronized void put(UUID id, Collection<ForcefieldMesh.Cell> cells,
                                        ForcefieldMesh.Orientation orientation, ForcefieldConfig config) {
        Entry old = FIELDS.remove(id);
        if (old != null) {
            old.close();
        }
        List<ForcefieldMesh.Quad> quads = ForcefieldMesh.build(cells, orientation, config.thickness());
        FIELDS.put(id, new Entry(quads, orientation, config));
    }

    /** Registers or replaces a rectangular multi-block forcefield wall/pane/sheet. */
    public static synchronized void putBox(UUID id, int minX, int minY, int minZ, int maxX, int maxY, int maxZ,
                                           ForcefieldMesh.Orientation orientation, ForcefieldConfig config) {
        Entry old = FIELDS.remove(id);
        if (old != null) {
            old.close();
        }
        List<ForcefieldMesh.Quad> quads = ForcefieldMesh.buildBox(minX, minY, minZ, maxX, maxY, maxZ, orientation, config.thickness());
        FIELDS.put(id, new Entry(quads, orientation, config));
    }

    /** Registers or replaces a hemispherical dome forcefield sharing all 4 styles, edge glow, and ripple effects. */
    public static synchronized void putDome(UUID id, float cx, float baseY, float cz, float radius, ForcefieldConfig config) {
        Entry old = FIELDS.remove(id);
        if (old != null) {
            old.close();
        }
        List<ForcefieldMesh.Quad> quads = ForcefieldMesh.buildDome(cx, baseY, cz, radius, 36, 16);
        FIELDS.put(id, new Entry(quads, ForcefieldMesh.Orientation.VOLUME, config));
    }

    /** Registers or replaces a circular horizontal hard-light landing pad. */
    public static synchronized void putPad(UUID id, int cx, int y, int cz, int radius, ForcefieldConfig config) {
        Entry old = FIELDS.remove(id);
        if (old != null) {
            old.close();
        }
        List<ForcefieldMesh.Quad> quads = ForcefieldMesh.buildPad(cx, y, cz, radius);
        FIELDS.put(id, new Entry(quads, ForcefieldMesh.Orientation.HORIZONTAL, config));
    }

    /** Updates only the visual config (colors, style, speed, intensity, per-style settings) without rebuilding geometry. */
    public static synchronized boolean updateConfig(UUID id, ForcefieldConfig config) {
        Entry e = FIELDS.get(id);
        if (e == null) {
            return false;
        }
        if (e.config.edgeColor() != config.edgeColor()) {
            e.dirty = true;
        }
        e.config = config;
        return true;
    }

    public static synchronized void remove(UUID id) {
        Entry old = FIELDS.remove(id);
        if (old != null) {
            old.close();
        }
    }

    public static synchronized void clear() {
        for (Entry e : FIELDS.values()) {
            e.close();
        }
        FIELDS.clear();
    }

    public static synchronized int count() {
        return FIELDS.size();
    }

    public static synchronized boolean hasVisible() {
        for (Entry e : FIELDS.values()) {
            if (e.visibleThisFrame && e.quadCount > 0) {
                return true;
            }
        }
        return false;
    }

    /** Uploads dirty vertex buffers and prepares per-frame uniforms. Must be called outside an active RenderPass. */
    public static synchronized void upload(Matrix4fc viewRotation, Vec3 camera) {
        if (FIELDS.isEmpty()) {
            return;
        }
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
            lastLevel = level;
            clear();
            return;
        }
        float partial = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float time = (float) ((level.getGameTime() + partial) / 20.0);

        int maxQuads = 0;
        for (Entry e : FIELDS.values()) {
            e.ensureUploaded();
            e.visibleThisFrame = false;
            if (e.quadCount == 0 || e.vertices == null) {
                continue;
            }
            double cx = (e.minX + e.maxX) * 0.5 - camera.x;
            double cy = (e.minY + e.maxY) * 0.5 - camera.y;
            double cz = (e.minZ + e.maxZ) * 0.5 - camera.z;
            if (cx * cx + cy * cy + cz * cz > 192 * 192) {
                continue;
            }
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
                double midX = (e.minX + e.maxX) * 0.5;
                double midY = (e.minY + e.maxY) * 0.5;
                double midZ = (e.minZ + e.maxZ) * 0.5;
                SCRATCH_SEEN_IDS.clear();

                for (Entity ent : nearby) {
                    int eid = ent.getId();
                    SCRATCH_SEEN_IDS.add(eid);
                    Vec3 ep = ent.getPosition(partial).add(0, ent.getBbHeight() * 0.5, 0);
                    double clampedX = Math.max(e.minX, Math.min(e.maxX, ep.x));
                    double clampedY = Math.max(e.minY, Math.min(e.maxY, ep.y));
                    double clampedZ = Math.max(e.minZ, Math.min(e.maxZ, ep.z));
                    double dSq = ep.distanceToSqr(clampedX, clampedY, clampedZ);
                    if (dSq < bestSq) {
                        bestSq = dSq;
                        nearest = ent;
                    }

                    // Detect plane crossing for walk-through shockwave ripple
                    float side = switch (e.orientation) {
                        case NORTH_SOUTH -> (float) (ep.z - midZ);
                        case EAST_WEST -> (float) (ep.x - midX);
                        case HORIZONTAL -> (float) (ep.y - midY);
                        case VOLUME -> (float) Math.sqrt(dSq);
                    };
                    Float prev = e.lastEntitySide.put(eid, side);
                    if (e.orientation != ForcefieldMesh.Orientation.VOLUME && prev != null && prev * side < 0f && dSq < 0.75) {
                        e.rippleOriginX = (float) clampedX;
                        e.rippleOriginY = (float) clampedY;
                        e.rippleOriginZ = (float) clampedZ;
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
                    ripPacked = radSteps + prog; // positive = walk-through shockwave
                } else if (nearest != null && bestSq < 0.65 * 0.65) {
                    Vec3 ep = nearest.getPosition(partial).add(0, nearest.getBbHeight() * 0.5, 0);
                    ripX = (float) (Math.max(e.minX, Math.min(e.maxX, ep.x)) - e.originX);
                    ripY = (float) (Math.max(e.minY, Math.min(e.maxY, ep.y)) - e.originY);
                    ripZ = (float) (Math.max(e.minZ, Math.min(e.maxZ, ep.z)) - e.originZ);
                    float strengthFrac = Math.max(0.01f, Math.min(0.999f, cfg.rippleStrength() / 4.0f));
                    ripPacked = -(radSteps + strengthFrac); // negative = tight contact glow
                }
            }

            int sec = cfg.secondaryColor() & 0xFFFFFF;
            SCRATCH_SECONDARY.set((sec >> 16 & 255) / 255f, (sec >> 8 & 255) / 255f, (sec & 255) / 255f);
            SCRATCH_COLOR_MOD.set(ripX, ripY, ripZ, ripPacked);

            SCRATCH_UNIFORMS.set(
                    time, cfg.opacity(), cfg.intensity(), cfg.speed(),
                    cfg.scale(), cfg.edgeWidth(), cfg.edgeIntensity(), cfg.fresnelStrength(),
                    p[0], p[1], p[2], p[3],
                    p[4], p[5], (float) cfg.style().id(), (float) (cfg.color() & 0xFFFFFF)
            );
            SCRATCH_MODEL_VIEW.set(viewRotation).translate(
                    (float) (e.originX - camera.x),
                    (float) (e.originY - camera.y),
                    (float) (e.originZ - camera.z)
            );
            e.preparedTransforms = RenderSystem.getDynamicUniforms().writeTransform(SCRATCH_MODEL_VIEW, SCRATCH_COLOR_MOD, SCRATCH_SECONDARY, SCRATCH_UNIFORMS);
            e.visibleThisFrame = true;
            maxQuads = Math.max(maxQuads, e.quadCount);
        }
        if (maxQuads > 0) {
            var indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
            indices.requestIndexCount(maxQuads * 6);
            indices.getBuffer(maxQuads * 6);
        }
    }

    public static synchronized void draw(RenderPass pass) {
        if (FIELDS.isEmpty()) {
            return;
        }
        int maxQuads = 0;
        for (Entry e : FIELDS.values()) {
            if (e.visibleThisFrame && e.preparedTransforms != null && e.vertices != null) {
                maxQuads = Math.max(maxQuads, e.quadCount);
            }
        }
        if (maxQuads == 0) {
            return;
        }
        var indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        var indexBuffer = indices.getBuffer(maxQuads * 6);

        pass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE, pass.activeSubpass()));
        RenderSystem.bindDefaultUniforms(pass);
        pass.setIndexBuffer(indexBuffer, indices.type());

        for (Entry e : FIELDS.values()) {
            if (!e.visibleThisFrame || e.preparedTransforms == null || e.vertices == null) {
                continue;
            }
            pass.setUniform("DynamicTransforms", e.preparedTransforms);
            pass.setVertexBuffer(0, e.vertices.slice());
            pass.drawIndexed(e.quadCount * 6, 1, 0, 0, 0);
        }
    }

    private static int packNormal(float nx, float ny, float nz) {
        int bx = Math.max(-127, Math.min(127, Math.round(nx * 127f))) & 0xFF;
        int by = Math.max(-127, Math.min(127, Math.round(ny * 127f))) & 0xFF;
        int bz = Math.max(-127, Math.min(127, Math.round(nz * 127f))) & 0xFF;
        return bx | (by << 8) | (bz << 16);
    }
}
