package com.itmecasey.arceffects.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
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
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * Unified GPU-cached renderer for the 4 world-space procedural shader effects:
 * <ul>
 *   <li>{@code SONAR} — Expanding spherical block scanner pulse highlighting block edges and ores.</li>
 *   <li>{@code LIGHT_SHAFT} — Volumetric diagonal/vertical god rays with floating dust motes.</li>
 *   <li>{@code GROUND_MIST} — Low-lying terrain-hugging fBM mist sheets and rising steam/ember vents.</li>
 *   <li>{@code WATER_FX} — World-space underwater caustic webs and expanding surface splash ripples.</li>
 * </ul>
 * Uploads vertices and uniforms outside the active {@link RenderPass} and reuses scratch math objects.
 */
public final class WorldFxShader {
    public enum Mode {
        SONAR(0),
        LIGHT_SHAFT(1),
        GROUND_MIST(2),
        WATER_FX(3);

        final int id;

        Mode(int id) {
            this.id = id;
        }
    }

    public static final RenderPipeline PIPELINE = RenderPipeline.builder()
            .withBindGroupLayout(BindGroupLayouts.GLOBALS)
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withBindGroupLayout(BindGroupLayouts.FOG)
            .withLocation(Identifier.fromNamespaceAndPath("arceffects", "pipeline/world_fx"))
            .withVertexShader(Identifier.fromNamespaceAndPath("arceffects", "core/world_fx"))
            .withFragmentShader(Identifier.fromNamespaceAndPath("arceffects", "core/world_fx"))
            .withVertexBinding(0, DefaultVertexFormat.ENTITY)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withCull(false)
            .build();

    public static final RenderPipeline ADDITIVE_PIPELINE = RenderPipeline.builder()
            .withBindGroupLayout(BindGroupLayouts.GLOBALS)
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withBindGroupLayout(BindGroupLayouts.FOG)
            .withLocation(Identifier.fromNamespaceAndPath("arceffects", "pipeline/world_fx_additive"))
            .withVertexShader(Identifier.fromNamespaceAndPath("arceffects", "core/world_fx"))
            .withFragmentShader(Identifier.fromNamespaceAndPath("arceffects", "core/world_fx"))
            .withVertexBinding(0, DefaultVertexFormat.ENTITY)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withCull(false)
            .build();

    private static final int STRIDE = 36;
    private static final Map<UUID, Entry> ENTRIES = new LinkedHashMap<>();
    private static ClientLevel lastLevel;
    private static final Vector3f SCRATCH_SECONDARY = new Vector3f();
    private static final Vector4f SCRATCH_COLOR_MOD = new Vector4f(1f, 1f, 1f, 1f);
    private static final Matrix4f SCRATCH_UNIFORMS = new Matrix4f();
    private static final Matrix4f SCRATCH_MODEL_VIEW = new Matrix4f();

    private record Quad(float[] pos, float[] uv, float[] normals, int rgb, int subKind) {
        Quad(float[] pos, float[] uv, float nx, float ny, float nz, int rgb, int subKind) {
            this(pos, uv, new float[] {nx, ny, nz, nx, ny, nz, nx, ny, nz, nx, ny, nz}, rgb, subKind);
        }
    }

    private static final class Entry {
        final Mode mode;
        final List<Quad> quads;
        final double originX, originY, originZ;
        final float radius, opacity, intensity, speed, paramA, paramB;
        final int secondaryColor;
        final float cycleSeconds;
        final boolean loop;
        float startTime = Float.NaN;
        GpuBuffer vertices;
        int quadCount;
        boolean dirty = true;
        GpuBufferSlice preparedTransforms;
        boolean visibleThisFrame;

        Entry(Mode mode, List<Quad> quads, double ox, double oy, double oz, float radius,
              int secondaryColor, float opacity, float intensity, float speed,
              float paramA, float paramB, float cycleSeconds, boolean loop) {
            this.mode = mode;
            this.quads = quads;
            this.originX = ox;
            this.originY = oy;
            this.originZ = oz;
            this.radius = radius;
            this.secondaryColor = secondaryColor;
            this.opacity = opacity;
            this.intensity = intensity;
            this.speed = speed;
            this.paramA = paramA;
            this.paramB = paramB;
            this.cycleSeconds = cycleSeconds;
            this.loop = loop;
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
            int[] cornerBits = {0, 1, 3, 2};
            for (Quad q : quads) {
                int c = q.rgb & 0xFFFFFF;
                int abgr = 0xFF000000 | (c >> 16 & 0xFF) | (c & 0xFF00) | ((c & 0xFF) << 16);
                for (int i = 0; i < 4; i++) {
                    int norm = packNormal(q.normals[i * 3], q.normals[i * 3 + 1], q.normals[i * 3 + 2]);
                    buf.putFloat(q.pos[i * 3]);
                    buf.putFloat(q.pos[i * 3 + 1]);
                    buf.putFloat(q.pos[i * 3 + 2]);
                    buf.putInt(abgr);
                    buf.putFloat(q.uv[i * 2]);
                    buf.putFloat(q.uv[i * 2 + 1]);
                    buf.putShort((short) cornerBits[i]);
                    buf.putShort((short) q.subKind);
                    buf.putShort((short) 16);
                    buf.putShort((short) 16);
                    buf.putInt(norm);
                }
            }
            buf.flip();
            var device = RenderSystem.getDevice();
            vertices = device.createBuffer(() -> "Arc Effects world fx", 40, bytes);
            device.createCommandEncoder().writeToBuffer(vertices.slice(), buf);
        }
    }

    private WorldFxShader() {
    }

    /** Spawns a looping or one-shot spherical sonar scanner pulse across real nearby block faces. */
    public static synchronized void putSonar(UUID id, BlockPos center, int radius, int primaryColor, int oreAccentColor,
                                             float opacity, float intensity, float speed, boolean loop) {
        remove(id);
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        int r = Math.max(4, Math.min(20, radius));
        List<Quad> quads = new ArrayList<>();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos adj = new BlockPos.MutableBlockPos();
        float rSq = (r + 0.5f) * (r + 0.5f);
        double ox = center.getX() + 0.5, oy = center.getY() + 0.5, oz = center.getZ() + 0.5;
        float e = 0.012f;

        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -Math.min(r, 10); dy <= Math.min(r, 10); dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (dx * dx + dy * dy + dz * dz > rSq) {
                        continue;
                    }
                    pos.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                    BlockState state = level.getBlockState(pos);
                    if (!state.isCollisionShapeFullBlock(level, pos)) {
                        continue;
                    }
                    String path = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
                    int subKind = path.contains("_ore") || path.contains("diamond") || path.contains("ancient_debris") ? 1 : 0;
                    float x0 = (float) (pos.getX() - ox), y0 = (float) (pos.getY() - oy), z0 = (float) (pos.getZ() - oz);
                    for (Direction dir : Direction.values()) {
                        adj.setWithOffset(pos, dir);
                        if (level.getBlockState(adj).isCollisionShapeFullBlock(level, adj)) {
                            continue;
                        }
                        quads.add(blockFaceQuad(x0, y0, z0, pos.getX(), pos.getY(), pos.getZ(), dir, e, primaryColor, subKind));
                    }
                }
            }
        }
        ENTRIES.put(id, new Entry(Mode.SONAR, quads, ox, oy, oz, r, oreAccentColor, opacity, intensity, speed, 2.2f, 1.0f, 3.8f, loop));
    }

    /** Spawns layered feathered crepuscular god ray sheets (zero hard cone or rim outline). */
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
        // 5 slightly fanned soft vertical sheets spaced naturally like light breaking through clouds
        for (int i = -2; i <= 2; i++) {
            float spread = width * (0.35f * i);
            Vec3 offset = v.scale(spread * 0.55).add(u.scale(spread * 0.18));
            float hw = width * (1.1f + 0.18f * Math.abs(i));
            float topSpread = hw * 0.62f;
            float botSpread = hw * 1.18f;
            Vec3 t0 = offset.subtract(u.scale(topSpread));
            Vec3 t1 = offset.add(u.scale(topSpread));
            Vec3 b1 = delta.add(offset).add(u.scale(botSpread));
            Vec3 b0 = delta.add(offset).subtract(u.scale(botSpread));
            Vec3 n = u.cross(delta).normalize();
            quads.add(new Quad(
                    new float[] {
                            (float) b0.x, (float) b0.y, (float) b0.z,
                            (float) b1.x, (float) b1.y, (float) b1.z,
                            (float) t1.x, (float) t1.y, (float) t1.z,
                            (float) t0.x, (float) t0.y, (float) t0.z
                    },
                    new float[] {0f, i * 1.7f, 1f, i * 1.7f, 1f, i * 1.7f + 1f, 0f, i * 1.7f + 1f},
                    (float) n.x, (float) n.y, (float) n.z, primaryColor, 0));
        }
        ENTRIES.put(id, new Entry(Mode.LIGHT_SHAFT, quads, top.x, top.y, top.z, length, dustColor, opacity, intensity, speed, width, 1.0f, 10.0f, true));
    }

    /** Spawns a low terrain-hugging mist patch with an optional smooth cylindrical steam/ember vent column. */
    public static synchronized void putMist(UUID id, Vec3 center, float radius, float height, int mistColor,
                                            int emberColor, float opacity, float intensity, float speed, boolean includeVent) {
        remove(id);
        List<Quad> quads = new ArrayList<>();
        // 3 stacked horizontal mist layers for soft depth
        for (int i = 0; i < 3; i++) {
            float y = 0.08f + i * (height * 0.35f);
            float r = radius * (1.0f - i * 0.14f);
            quads.add(new Quad(
                    new float[] {-r, y, -r, r, y, -r, r, y, r, -r, y, r},
                    new float[] {(float) (center.x - r), (float) (center.z - r),
                            (float) (center.x + r), (float) (center.z - r),
                            (float) (center.x + r), (float) (center.z + r),
                            (float) (center.x - r), (float) (center.z + r)},
                    0f, 1f, 0f, mistColor, 0));
        }
        if (includeVent) {
            float rBot = Math.max(0.75f, radius * 0.16f);
            float rTop = Math.max(1.5f, radius * 0.34f);
            float vh = Math.max(2.6f, height * 2.2f);
            quads.addAll(buildConeQuads(new Vec3(0, vh, 0), new Vec3(0, -vh, 0),
                    new Vec3(1, 0, 0), new Vec3(0, 0, 1), rTop, rBot, 32, mistColor, 1));
        }
        ENTRIES.put(id, new Entry(Mode.GROUND_MIST, quads, center.x, center.y, center.z, radius, emberColor, opacity, intensity, speed, 1f, 1f, 10f, true));
    }

    /** Spawns water caustics (subKind 0) and expanding splash ripples (subKind 1) across a horizontal surface. */
    public static synchronized void putWaterFx(UUID id, Vec3 center, float radius, int primaryColor,
                                               int highlightColor, float opacity, float intensity, float speed, boolean ripples) {
        remove(id);
        List<Quad> quads = new ArrayList<>();
        float r = Math.max(1.0f, radius);
        quads.add(new Quad(
                new float[] {-r, 0.04f, -r, r, 0.04f, -r, r, 0.04f, r, -r, 0.04f, r},
                new float[] {(float) (center.x - r), (float) (center.z - r),
                        (float) (center.x + r), (float) (center.z - r),
                        (float) (center.x + r), (float) (center.z + r),
                        (float) (center.x - r), (float) (center.z + r)},
                0f, 1f, 0f, primaryColor, 0));
        if (ripples) {
            float rr = Math.max(1.2f, radius * 0.6f);
            quads.add(new Quad(
                    new float[] {-rr, 0.08f, -rr, rr, 0.08f, -rr, rr, 0.08f, rr, -rr, 0.08f, rr},
                    new float[] {-rr, -rr, rr, -rr, rr, rr, -rr, rr},
                    0f, 1f, 0f, primaryColor, 1));
        }
        ENTRIES.put(id, new Entry(Mode.WATER_FX, quads, center.x, center.y, center.z, r, highlightColor, opacity, intensity, speed, 0f, 1f, 10f, true));
    }

    public static synchronized void remove(UUID id) {
        Entry old = ENTRIES.remove(id);
        if (old != null) {
            old.close();
        }
    }

    public static synchronized void clear() {
        for (Entry e : ENTRIES.values()) {
            e.close();
        }
        ENTRIES.clear();
    }

    public static synchronized boolean hasVisible() {
        for (Entry e : ENTRIES.values()) {
            if (e.visibleThisFrame && e.quadCount > 0) {
                return true;
            }
        }
        return false;
    }

    /** Uploads dirty vertex buffers and prepares per-frame uniforms. Must be called outside an active RenderPass. */
    public static synchronized void upload(Matrix4fc viewRotation, Vec3 camera) {
        if (ENTRIES.isEmpty()) {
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
        var it = ENTRIES.entrySet().iterator();
        while (it.hasNext()) {
            Entry e = it.next().getValue();
            if (Float.isNaN(e.startTime)) {
                e.startTime = time;
            }
            float age = (time - e.startTime) * e.speed;
            float progress;
            if (e.loop) {
                progress = (age / e.cycleSeconds) % 1.0f;
                if (progress < 0f) {
                    progress += 1.0f;
                }
            } else {
                progress = age / e.cycleSeconds;
                if (progress >= 1.0f) {
                    e.close();
                    it.remove();
                    continue;
                }
            }
            e.ensureUploaded();
            e.visibleThisFrame = false;
            if (e.quadCount == 0 || e.vertices == null) {
                continue;
            }
            double dx = e.originX - camera.x;
            double dy = e.originY - camera.y;
            double dz = e.originZ - camera.z;
            if (dx * dx + dy * dy + dz * dz > 192 * 192) {
                continue;
            }
            int sec = e.secondaryColor & 0xFFFFFF;
            SCRATCH_SECONDARY.set((sec >> 16 & 255) / 255f, (sec >> 8 & 255) / 255f, (sec & 255) / 255f);
            SCRATCH_UNIFORMS.set(
                    time, e.opacity, e.intensity, e.speed,
                    e.radius, e.paramA, e.paramB, (float) e.mode.id,
                    0f, 0f, 0f, progress,
                    0f, 0f, 0f, 0f
            );
            SCRATCH_MODEL_VIEW.set(viewRotation).translate((float) dx, (float) dy, (float) dz);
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
        if (ENTRIES.isEmpty()) {
            return;
        }
        int maxQuads = 0;
        for (Entry e : ENTRIES.values()) {
            if (e.visibleThisFrame && e.preparedTransforms != null && e.vertices != null) {
                maxQuads = Math.max(maxQuads, e.quadCount);
            }
        }
        if (maxQuads == 0) {
            return;
        }
        var indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        var indexBuffer = indices.getBuffer(maxQuads * 6);
        RenderSystem.bindDefaultUniforms(pass);
        pass.setIndexBuffer(indexBuffer, indices.type());
        // Translucent pass (sonar, mist, water)
        pass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE, pass.activeSubpass()));
        for (Entry e : ENTRIES.values()) {
            if (!e.visibleThisFrame || e.preparedTransforms == null || e.vertices == null || e.mode == Mode.LIGHT_SHAFT) {
                continue;
            }
            pass.setUniform("DynamicTransforms", e.preparedTransforms);
            pass.setVertexBuffer(0, e.vertices.slice());
            pass.drawIndexed(e.quadCount * 6, 1, 0, 0, 0);
        }
        // Pure additive pass (placeable light shafts never muddy dark skies!)
        pass.setPipeline(RenderSystem.getCompiledPipeline(ADDITIVE_PIPELINE, pass.activeSubpass()));
        for (Entry e : ENTRIES.values()) {
            if (!e.visibleThisFrame || e.preparedTransforms == null || e.vertices == null || e.mode != Mode.LIGHT_SHAFT) {
                continue;
            }
            pass.setUniform("DynamicTransforms", e.preparedTransforms);
            pass.setVertexBuffer(0, e.vertices.slice());
            pass.drawIndexed(e.quadCount * 6, 1, 0, 0, 0);
        }
    }

    private static List<Quad> buildConeQuads(Vec3 top, Vec3 delta, Vec3 u, Vec3 v,
                                             float rTop, float rBot, int segments, int rgb, int subKind) {
        List<Quad> out = new ArrayList<>(segments);
        Vec3 bot = top.add(delta);
        for (int i = 0; i < segments; i++) {
            float u0 = i / (float) segments;
            float u1 = (i + 1) / (float) segments;
            double a0 = u0 * Math.PI * 2.0;
            double a1 = u1 * Math.PI * 2.0;
            double c0 = Math.cos(a0), s0 = Math.sin(a0);
            double c1 = Math.cos(a1), s1 = Math.sin(a1);
            Vec3 d0 = u.scale(c0).add(v.scale(s0));
            Vec3 d1 = u.scale(c1).add(v.scale(s1));
            Vec3 b0 = bot.add(d0.scale(rBot));
            Vec3 b1 = bot.add(d1.scale(rBot));
            Vec3 t1 = top.add(d1.scale(rTop));
            Vec3 t0 = top.add(d0.scale(rTop));
            float[] smoothNormals = {
                    (float) d0.x, (float) d0.y, (float) d0.z,
                    (float) d1.x, (float) d1.y, (float) d1.z,
                    (float) d1.x, (float) d1.y, (float) d1.z,
                    (float) d0.x, (float) d0.y, (float) d0.z
            };
            out.add(new Quad(
                    new float[] {
                            (float) b0.x, (float) b0.y, (float) b0.z,
                            (float) b1.x, (float) b1.y, (float) b1.z,
                            (float) t1.x, (float) t1.y, (float) t1.z,
                            (float) t0.x, (float) t0.y, (float) t0.z
                    },
                    new float[] {u0, 0f, u1, 0f, u1, 1f, u0, 1f},
                    smoothNormals, rgb, subKind));
        }
        return out;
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

    private static int packNormal(float nx, float ny, float nz) {
        int bx = Math.max(-127, Math.min(127, Math.round(nx * 127f))) & 0xFF;
        int by = Math.max(-127, Math.min(127, Math.round(ny * 127f))) & 0xFF;
        int bz = Math.max(-127, Math.min(127, Math.round(nz * 127f))) & 0xFF;
        return bx | (by << 8) | (bz << 16);
    }
}
