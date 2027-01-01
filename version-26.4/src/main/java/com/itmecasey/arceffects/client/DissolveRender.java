package com.itmecasey.arceffects.client;

import com.itmecasey.arceffects.api.Anchor;
import com.itmecasey.arceffects.core.DissolveClipper;
import com.itmecasey.arceffects.core.V;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Real-time non-destructive mesh slicing for {@code dissolve} and {@code materialize}.
 *
 * <p>Idle cost is zero: every mixin checks a single volatile/static boolean first. Active blocks mark their 16x16x16
 * chunk section dirty only twice (once on start, once on end) while cached block quads are clipped on the CPU in
 * ~150 ns per block. Entities and block entities are skipped completely when {@code plane <= 0.02} and clipped
 * polygon-by-polygon along the sweeping scan plane during {@code 0.02 < plane < 0.99}.
 */
public final class DissolveRender {
    private static final long[] EMPTY_KEYS = new long[0];
    private static final float HIDE_THRESHOLD = 0.02f;
    private static final float FULL_THRESHOLD = 0.992f;
    private static final int MAX_BLOCKS_PER_EFFECT = 64;

    public record ModelSlice(float minCamX, float minCamY, float minCamZ,
                             float maxCamX, float maxCamY, float maxCamZ,
                             float cutCamY, float plane, int rimRgb) {
        boolean contains(float cx, float cy, float cz) {
            return cx >= minCamX && cx <= maxCamX && cz >= minCamZ && cz <= maxCamZ && cy >= minCamY && cy <= maxCamY;
        }
    }

    private static final class BlockSlice {
        final BlockPos pos;
        final BlockState state;
        float plane;
        float cutWorldY;
        int rimRgb;

        BlockSlice(BlockPos pos, BlockState state, float plane, float cutWorldY, int rimRgb) {
            this.pos = pos;
            this.state = state;
            this.plane = plane;
            this.cutWorldY = cutWorldY;
            this.rimRgb = rimRgb;
        }
    }

    private static final class CachedBlock {
        final BlockState state;
        final float[] verts;
        final int[] colors;
        final int[] overlays;
        final int[] lights;
        final int vertexCount;
        final boolean translucent;

        CachedBlock(BlockState state, float[] verts, int[] colors, int[] overlays, int[] lights, int vertexCount, boolean translucent) {
            this.state = state;
            this.verts = verts;
            this.colors = colors;
            this.overlays = overlays;
            this.lights = lights;
            this.vertexCount = vertexCount;
            this.translucent = translucent;
        }
    }

    /** Thread-safe lock-free key array read by background chunk-section compile threads. */
    private static volatile long[] hiddenBlockKeys = EMPTY_KEYS;
    private static volatile boolean anyEntityHidden;
    private static volatile boolean anyBlockFullyHidden;
    private static volatile boolean anyModelSlices;

    private static final Map<Long, CachedBlock> BLOCK_CACHE = new HashMap<>();
    private static final Map<Long, BlockPos> CURRENT_HIDDEN_POS = new HashMap<>();
    private static final List<BlockSlice> SLICED_BLOCKS = new ArrayList<>();
    private static final Set<Long> FULLY_HIDDEN_BLOCKS = new HashSet<>();
    private static final Set<Integer> FULLY_HIDDEN_ENTITIES = new HashSet<>();
    private static final Map<Integer, Float> ENTITY_SHADOW_SCALE = new HashMap<>();
    private static final List<ModelSlice> MODEL_SLICES = new ArrayList<>();

    private static final Map<Long, BlockSlice> NEXT_BLOCKS = new HashMap<>();
    private static final Set<Long> NEXT_HIDDEN_KEYS = new HashSet<>();
    private static Vec3 syncCamera = Vec3.ZERO;

    private static final ThreadLocal<DissolveClipper> CLIPPER = ThreadLocal.withInitial(DissolveClipper::new);

    @FunctionalInterface
    public interface BlockTesselator {
        void tesselate(ModelBlockRenderer renderer, net.minecraft.client.renderer.block.BlockQuadOutput output,
                       ClientLevel level, BlockPos pos, BlockState state, BlockStateModel model, long seed);
    }

    private static BlockTesselator blockTesselator;

    public static void setBlockTesselator(BlockTesselator tesselator) {
        blockTesselator = tesselator;
    }

    private DissolveRender() {
    }

    public static boolean hasActive() {
        return hiddenBlockKeys.length > 0 || anyEntityHidden || anyModelSlices || !SLICED_BLOCKS.isEmpty();
    }

    /** Called on background chunk-compile worker threads as well as the render thread. Zero allocations, lock-free. */
    public static boolean isBlockHidden(BlockPos pos) {
        long[] keys = hiddenBlockKeys;
        if (keys.length == 0) {
            return false;
        }
        long target = pos.asLong();
        for (long key : keys) {
            if (key == target) {
                return true;
            }
        }
        return false;
    }

    public static boolean isBlockFullyHidden(BlockPos pos) {
        return anyBlockFullyHidden && FULLY_HIDDEN_BLOCKS.contains(pos.asLong());
    }

    public static boolean isEntityFullyHidden(int entityId) {
        return anyEntityHidden && FULLY_HIDDEN_ENTITIES.contains(entityId);
    }

    public static float entityShadowScale(int entityId) {
        if (!anyModelSlices) {
            return 1f;
        }
        Float s = ENTITY_SHADOW_SCALE.get(entityId);
        return s != null ? s : 1f;
    }

    public static boolean hasActiveModelSlices() {
        return anyModelSlices;
    }

    public static VertexConsumer wrapPoseConsumer(PoseStack.Pose pose, VertexConsumer delegate) {
        if (!anyModelSlices || delegate instanceof ClippingConsumer) {
            return delegate;
        }
        var m = pose.pose();
        float mx = m.m30(), my = m.m31(), mz = m.m32();
        for (int i = 0, n = MODEL_SLICES.size(); i < n; i++) {
            ModelSlice slice = MODEL_SLICES.get(i);
            if (slice.contains(mx, my, mz)) {
                return new ClippingConsumer(delegate, slice.cutCamY(), slice.rimRgb(), slice.plane() > HIDE_THRESHOLD && slice.plane() < FULL_THRESHOLD);
            }
        }
        return delegate;
    }

    static void beginSync(Vec3 camera) {
        syncCamera = camera;
        NEXT_BLOCKS.clear();
        NEXT_HIDDEN_KEYS.clear();
        SLICED_BLOCKS.clear();
        FULLY_HIDDEN_BLOCKS.clear();
        FULLY_HIDDEN_ENTITIES.clear();
        ENTITY_SHADOW_SCALE.clear();
        MODEL_SLICES.clear();
    }

    static void recordEffect(ClientLevel level, List<Anchor> anchors, List<V> points, float plane, int color, float partialTick) {
        if (points.isEmpty()) {
            return;
        }
        int rimRgb = DissolveClipper.hotRimColor(color);
        if (anchors.size() == 1 && anchors.get(0).kind() == Anchor.Kind.ENTITY) {
            Entity entity = level.getEntity(anchors.get(0).entity());
            if (entity != null) {
                AABB box = entity.getBoundingBox().move(entity.getPosition(partialTick).subtract(entity.position()));
                recordEntity(entity.getId(), box, plane, (float) (box.minY + plane * box.getYsize()), rimRgb);
            }
            return;
        }
        V a = points.get(0), b = points.get(points.size() - 1);
        double minX = Math.min(a.x(), b.x()), minY = Math.min(a.y(), b.y()), minZ = Math.min(a.z(), b.z());
        double maxX = Math.max(a.x(), b.x()), maxY = Math.max(a.y(), b.y()), maxZ = Math.max(a.z(), b.z());
        if (maxY - minY < 1e-4) {
            BlockPos bp = BlockPos.containing(minX, minY, minZ);
            minX = bp.getX();
            minY = bp.getY();
            minZ = bp.getZ();
            maxX = minX + 1;
            maxY = minY + 1;
            maxZ = minZ + 1;
        }
        float cutWorldY = (float) (minY + plane * (maxY - minY));

        int bx0 = (int) Math.floor(minX + 1e-4), bx1 = Math.max(bx0, (int) Math.floor(maxX - 1e-4));
        int by0 = (int) Math.floor(minY + 1e-4), by1 = Math.max(by0, (int) Math.floor(maxY - 1e-4));
        int bz0 = (int) Math.floor(minZ + 1e-4), bz1 = Math.max(bz0, (int) Math.floor(maxZ - 1e-4));
        long volume = (long) (bx1 - bx0 + 1) * (long) (by1 - by0 + 1) * (long) (bz1 - bz0 + 1);
        if (volume <= MAX_BLOCKS_PER_EFFECT) {
            for (int x = bx0; x <= bx1; x++) {
                for (int y = by0; y <= by1; y++) {
                    for (int z = bz0; z <= bz1; z++) {
                        BlockPos pos = new BlockPos(x, y, z);
                        BlockState state = level.getBlockState(pos);
                        if (state.isAir()) {
                            continue;
                        }
                        long key = pos.asLong();
                        if (plane < FULL_THRESHOLD) {
                            NEXT_BLOCKS.put(key, new BlockSlice(pos, state, plane, cutWorldY, rimRgb));
                        }
                    }
                }
            }
        }

        Minecraft mc = Minecraft.getInstance();
        AABB query = new AABB(minX, minY, minZ, maxX, maxY, maxZ).inflate(0.08);
        for (Entity entity : level.getEntities((Entity) null, query)) {
            if (entity == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) {
                continue;
            }
            AABB box = entity.getBoundingBox().move(entity.getPosition(partialTick).subtract(entity.position()));
            recordEntity(entity.getId(), box, plane, cutWorldY, rimRgb);
        }
    }

    private static void recordEntity(int id, AABB box, float plane, float cutWorldY, int rimRgb) {
        if (plane <= HIDE_THRESHOLD) {
            FULLY_HIDDEN_ENTITIES.add(id);
            return;
        }
        if (plane >= FULL_THRESHOLD) {
            return;
        }
        ENTITY_SHADOW_SCALE.put(id, plane);
        float pad = 0.95f;
        MODEL_SLICES.add(new ModelSlice(
                (float) (box.minX - syncCamera.x) - pad, (float) (box.minY - syncCamera.y) - pad, (float) (box.minZ - syncCamera.z) - pad,
                (float) (box.maxX - syncCamera.x) + pad, (float) (box.maxY - syncCamera.y) + pad, (float) (box.maxZ - syncCamera.z) + pad,
                (float) (cutWorldY - syncCamera.y), plane, rimRgb));
    }

    static void endSync(ClientLevel level) {
        for (Map.Entry<Long, BlockSlice> entry : NEXT_BLOCKS.entrySet()) {
            long key = entry.getKey();
            BlockSlice slice = entry.getValue();
            NEXT_HIDDEN_KEYS.add(key);
            if (slice.plane <= HIDE_THRESHOLD) {
                FULLY_HIDDEN_BLOCKS.add(key);
            } else {
                ensureCached(level, key, slice.pos, slice.state);
                SLICED_BLOCKS.add(slice);
                if (level.getBlockEntity(slice.pos) != null) {
                    float pad = 0.65f;
                    float x0 = (float) (slice.pos.getX() - syncCamera.x), y0 = (float) (slice.pos.getY() - syncCamera.y), z0 = (float) (slice.pos.getZ() - syncCamera.z);
                    MODEL_SLICES.add(new ModelSlice(x0 - pad, y0 - pad, z0 - pad, x0 + 1f + pad, y0 + 1f + pad, z0 + 1f + pad,
                            (float) (slice.cutWorldY - syncCamera.y), slice.plane, slice.rimRgb));
                }
            }
        }

        boolean changed = false;
        List<BlockPos> dirtyPositions = new ArrayList<>();
        for (Iterator<Map.Entry<Long, BlockPos>> it = CURRENT_HIDDEN_POS.entrySet().iterator(); it.hasNext();) {
            Map.Entry<Long, BlockPos> prev = it.next();
            if (!NEXT_HIDDEN_KEYS.contains(prev.getKey())) {
                dirtyPositions.add(prev.getValue());
                BLOCK_CACHE.remove(prev.getKey());
                it.remove();
                changed = true;
            }
        }
        for (Map.Entry<Long, BlockSlice> entry : NEXT_BLOCKS.entrySet()) {
            if (!CURRENT_HIDDEN_POS.containsKey(entry.getKey())) {
                BlockPos immutable = entry.getValue().pos.immutable();
                CURRENT_HIDDEN_POS.put(entry.getKey(), immutable);
                dirtyPositions.add(immutable);
                changed = true;
            }
        }
        if (changed) {
            if (CURRENT_HIDDEN_POS.isEmpty()) {
                hiddenBlockKeys = EMPTY_KEYS;
            } else {
                long[] arr = new long[CURRENT_HIDDEN_POS.size()];
                int idx = 0;
                for (Long k : CURRENT_HIDDEN_POS.keySet()) {
                    arr[idx++] = k;
                }
                hiddenBlockKeys = arr;
            }
            Glow.invalidate();
            if (level != null) {
                for (BlockPos pos : dirtyPositions) {
                    markSectionDirty(level, pos);
                }
            }
        }

        anyEntityHidden = !FULLY_HIDDEN_ENTITIES.isEmpty();
        anyBlockFullyHidden = !FULLY_HIDDEN_BLOCKS.isEmpty();
        anyModelSlices = !MODEL_SLICES.isEmpty();
    }

    public static void clear(ClientLevel level) {
        if (CURRENT_HIDDEN_POS.isEmpty() && !anyEntityHidden && !anyModelSlices && SLICED_BLOCKS.isEmpty()) {
            return;
        }
        List<BlockPos> restore = new ArrayList<>(CURRENT_HIDDEN_POS.values());
        CURRENT_HIDDEN_POS.clear();
        BLOCK_CACHE.clear();
        SLICED_BLOCKS.clear();
        FULLY_HIDDEN_BLOCKS.clear();
        FULLY_HIDDEN_ENTITIES.clear();
        ENTITY_SHADOW_SCALE.clear();
        MODEL_SLICES.clear();
        hiddenBlockKeys = EMPTY_KEYS;
        anyEntityHidden = false;
        anyBlockFullyHidden = false;
        anyModelSlices = false;
        Glow.invalidate();
        if (level != null) {
            for (BlockPos pos : restore) {
                markSectionDirty(level, pos);
            }
        }
    }

    private static void markSectionDirty(ClientLevel level, BlockPos pos) {
        BlockState real = level.getBlockState(pos);
        BlockState alt = real.is(Blocks.AIR) ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState();
        level.setBlocksDirty(pos, real, alt);
    }

    private static void ensureCached(ClientLevel level, long key, BlockPos pos, BlockState state) {
        CachedBlock existing = BLOCK_CACHE.get(key);
        if (existing != null && existing.state == state) {
            return;
        }
        if (state.getRenderShape() != RenderShape.MODEL) {
            BLOCK_CACHE.put(key, new CachedBlock(state, new float[0], new int[0], new int[0], new int[0], 0, false));
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        BlockStateModel model = mc.getModelManager().getBlockStateModelSet().get(state);
        ModelBlockRenderer renderer = new ModelBlockRenderer(mc.options.ambientOcclusion().get(), false, mc.getBlockColors());
        QuadRecorder rec = new QuadRecorder();
        if (blockTesselator != null) {
            blockTesselator.tesselate(renderer, (dx, dy, dz, quad, instance) -> {
                var dir = quad.direction();
                float nx = dir.getStepX(), ny = dir.getStepY(), nz = dir.getStepZ();
                int overlay = instance.overlayCoords();
                for (int i = 0; i < 4; i++) {
                    var p = quad.position(i);
                    long uv = quad.packedUV(i);
                    rec.addVertex(dx + p.x(), dy + p.y(), dz + p.z(), instance.getColor(),
                            net.minecraft.client.model.geom.builders.UVPair.unpackU(uv),
                            net.minecraft.client.model.geom.builders.UVPair.unpackV(uv),
                            overlay, instance.getLightCoords(i), nx, ny, nz);
                }
            }, level, pos, state, model, state.getSeed(pos));
        }
        rec.finish();
        boolean translucent = !state.isSolidRender();
        BLOCK_CACHE.put(key, rec.build(state, translucent));
    }

    static void submitBlocks(PoseStack poseStack, SubmitNodeCollector collector, Vec3 camera) {
        if (SLICED_BLOCKS.isEmpty()) {
            return;
        }
        List<BlockSlice> snapshot = List.copyOf(SLICED_BLOCKS);
        Identifier atlas = Identifier.withDefaultNamespace("textures/atlas/blocks.png");
        RenderType cutout = net.minecraft.client.renderer.rendertype.RenderTypes.entityCutout(atlas);
        RenderType trans = net.minecraft.client.renderer.rendertype.RenderTypes.entityTranslucent(atlas);
        boolean anyCutout = false, anyTrans = false;
        for (BlockSlice s : snapshot) {
            CachedBlock cached = BLOCK_CACHE.get(s.pos.asLong());
            if (cached != null && cached.vertexCount > 0) {
                if (cached.translucent) anyTrans = true;
                else anyCutout = true;
            }
        }
        if (anyCutout) {
            collector.order(0).submitCustomGeometry(poseStack, cutout, (pose, out) -> emitBlocks(snapshot, false, camera, pose, out));
        }
        if (anyTrans) {
            collector.order(1).submitCustomGeometry(poseStack, trans, (pose, out) -> emitBlocks(snapshot, true, camera, pose, out));
        }
    }

    private static void emitBlocks(List<BlockSlice> slices, boolean wantTranslucent, Vec3 camera, PoseStack.Pose pose, VertexConsumer out) {
        DissolveClipper clipper = CLIPPER.get();
        DissolveClipper.Sink sink = (x, y, z, argb, u, v, overlay, light, nx, ny, nz) ->
                out.addVertex(pose, x, y, z).setColor(argb).setUv(u, v).setUv1(overlay & 0xFFFF, (overlay >>> 16) & 0xFFFF)
                        .setUv2(light & 0xFFFF, (light >>> 16) & 0xFFFF).setNormal(pose, nx, ny, nz);
        for (BlockSlice slice : slices) {
            CachedBlock cached = BLOCK_CACHE.get(slice.pos.asLong());
            if (cached == null || cached.vertexCount == 0 || cached.translucent != wantTranslucent) {
                continue;
            }
            float dx = (float) (slice.pos.getX() - camera.x);
            float dy = (float) (slice.pos.getY() - camera.y);
            float dz = (float) (slice.pos.getZ() - camera.z);
            float cutCamY = (float) (slice.cutWorldY - camera.y);
            clipper.configure(0f, 1f, 0f, cutCamY, slice.rimRgb, slice.plane > HIDE_THRESHOLD && slice.plane < FULL_THRESHOLD);
            float[] v = cached.verts;
            for (int i = 0, n = cached.vertexCount; i < n; i++) {
                int b = i * 8;
                clipper.pushVertex(v[b] + dx, v[b + 1] + dy, v[b + 2] + dz, cached.colors[i], v[b + 3], v[b + 4],
                        cached.overlays[i], cached.lights[i], v[b + 5], v[b + 6], v[b + 7], sink);
            }
        }
    }

    private static final class QuadRecorder implements VertexConsumer {
        private float[] verts = new float[24 * 8];
        private int[] colors = new int[24];
        private int[] overlays = new int[24];
        private int[] lights = new int[24];
        private int count;

        private boolean pending;
        private float px, py, pz, pu, pv, pnx, pny = 1f, pnz;
        private int pColor = 0xFFFFFFFF, pOverlay = OverlayTexture.NO_OVERLAY, pLight = 0x00F000F0;

        void finish() {
            if (pending) {
                pending = false;
                push(px, py, pz, pColor, pu, pv, pOverlay, pLight, pnx, pny, pnz);
            }
        }

        private void push(float x, float y, float z, int color, float u, float v, int overlay, int light, float nx, float ny, float nz) {
            if (count == colors.length) {
                int next = count * 2;
                verts = java.util.Arrays.copyOf(verts, next * 8);
                colors = java.util.Arrays.copyOf(colors, next);
                overlays = java.util.Arrays.copyOf(overlays, next);
                lights = java.util.Arrays.copyOf(lights, next);
            }
            int b = count * 8;
            verts[b] = x;
            verts[b + 1] = y;
            verts[b + 2] = z;
            verts[b + 3] = u;
            verts[b + 4] = v;
            verts[b + 5] = nx;
            verts[b + 6] = ny;
            verts[b + 7] = nz;
            colors[count] = color;
            overlays[count] = overlay;
            lights[count] = light;
            count++;
        }

        CachedBlock build(BlockState state, boolean translucent) {
            int aligned = count & ~3;
            return new CachedBlock(state, java.util.Arrays.copyOf(verts, aligned * 8), java.util.Arrays.copyOf(colors, aligned),
                    java.util.Arrays.copyOf(overlays, aligned), java.util.Arrays.copyOf(lights, aligned), aligned, translucent);
        }

        @Override
        public void addVertex(float x, float y, float z, int color, float u, float v, int packedOverlay, int packedLight,
                              float normalX, float normalY, float normalZ) {
            finish();
            push(x, y, z, color, u, v, packedOverlay, packedLight, normalX, normalY, normalZ);
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            finish();
            pending = true;
            px = x;
            py = y;
            pz = z;
            pColor = 0xFFFFFFFF;
            pOverlay = OverlayTexture.NO_OVERLAY;
            pLight = 0x00F000F0;
            pnx = 0f;
            pny = 1f;
            pnz = 0f;
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            pColor = ((alpha & 0xFF) << 24) | ((red & 0xFF) << 16) | ((green & 0xFF) << 8) | (blue & 0xFF);
            return this;
        }

        @Override
        public VertexConsumer setColor(int argb) {
            pColor = argb;
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            pu = u;
            pv = v;
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            pOverlay = (u & 0xFFFF) | ((v & 0xFFFF) << 16);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            pLight = (u & 0xFFFF) | ((v & 0xFFFF) << 16);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            pnx = x;
            pny = y;
            pnz = z;
            return this;
        }

        @Override
        public VertexConsumer setUv3(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer setLineWidth(float width) {
            return this;
        }
    }

    private static final class ClippingConsumer implements VertexConsumer, DissolveClipper.Sink {
        private final VertexConsumer delegate;
        private final DissolveClipper clipper = new DissolveClipper();
        private boolean pending;
        private float px, py, pz, pu, pv, pnx, pny = 1f, pnz;
        private int pColor = 0xFFFFFFFF, pOverlay = OverlayTexture.NO_OVERLAY, pLight = 0x00F000F0;

        ClippingConsumer(VertexConsumer delegate, float cutCamY, int rimRgb, boolean showRim) {
            this.delegate = delegate;
            this.clipper.configure(0f, 1f, 0f, cutCamY, rimRgb, showRim);
        }

        @Override
        public void vertex(float x, float y, float z, int argb, float u, float v, int overlay, int light, float nx, float ny, float nz) {
            delegate.addVertex(x, y, z, argb, u, v, overlay, light, nx, ny, nz);
        }

        @Override
        public void addVertex(float x, float y, float z, int color, float u, float v, int packedOverlay, int packedLight,
                              float normalX, float normalY, float normalZ) {
            if (pending) {
                pending = false;
                clipper.pushVertex(px, py, pz, pColor, pu, pv, pOverlay, pLight, pnx, pny, pnz, this);
            }
            clipper.pushVertex(x, y, z, color, u, v, packedOverlay, packedLight, normalX, normalY, normalZ, this);
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            if (pending) {
                clipper.pushVertex(px, py, pz, pColor, pu, pv, pOverlay, pLight, pnx, pny, pnz, this);
            }
            pending = true;
            px = x;
            py = y;
            pz = z;
            pColor = 0xFFFFFFFF;
            pOverlay = OverlayTexture.NO_OVERLAY;
            pLight = 0x00F000F0;
            pnx = 0f;
            pny = 1f;
            pnz = 0f;
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            pColor = ((alpha & 0xFF) << 24) | ((red & 0xFF) << 16) | ((green & 0xFF) << 8) | (blue & 0xFF);
            return this;
        }

        @Override
        public VertexConsumer setColor(int argb) {
            pColor = argb;
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            pu = u;
            pv = v;
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            pOverlay = (u & 0xFFFF) | ((v & 0xFFFF) << 16);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            pLight = (u & 0xFFFF) | ((v & 0xFFFF) << 16);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            pnx = x;
            pny = y;
            pnz = z;
            if (pending) {
                pending = false;
                clipper.pushVertex(px, py, pz, pColor, pu, pv, pOverlay, pLight, pnx, pny, pnz, this);
            }
            return this;
        }

        @Override
        public VertexConsumer setUv3(float u, float v) {
            delegate.setUv3(u, v);
            return this;
        }

        @Override
        public VertexConsumer setLineWidth(float width) {
            delegate.setLineWidth(width);
            return this;
        }
    }
}
