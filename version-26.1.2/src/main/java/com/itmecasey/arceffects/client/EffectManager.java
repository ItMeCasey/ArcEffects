package com.itmecasey.arceffects.client;

import com.itmecasey.arceffects.api.Anchor;
import com.itmecasey.arceffects.core.Canvas;
import com.itmecasey.arceffects.core.Catalog;
import com.itmecasey.arceffects.core.Ctx;
import com.itmecasey.arceffects.core.V;
import com.itmecasey.arceffects.net.PlayPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** The effects playing on this client: keeps them, finds their anchors each frame and draws them. */
public final class EffectManager {
    private static final int MAX_ACTIVE = 512;
    private static final double MAX_DISTANCE = 192;

    private static final class Active {
        PlayPayload play;
        final long start;
        long stopAt = Long.MAX_VALUE;
        /** The last place each anchor was seen, so an effect finishes in place when its entity is gone. */
        Vec3[] last;
        final List<Vec3> history = new ArrayList<>();
        long sampled = -1;
        final Glow glow = new Glow();
        EffectSound sound;

        void silence() {
            if (sound != null) {
                sound.end();
            }
        }

        Active(PlayPayload play, long start) {
            this.play = play;
            this.start = start;
            this.last = new Vec3[play.anchors().size()];
        }
    }

    private static final List<Active> ACTIVE = new ArrayList<>();
    private static ClientLevel level;
    private static final Canvas CANVAS = new Canvas(V.ZERO);
    /** Vertices a frame may hold before round shapes start losing detail. */
    private static final int BUDGET = 400_000;
    private static double detail = 1;
    /** Draw with Arc Effects' own shaders. A loader turns this on once it has hooked up the passes they need. */
    private static boolean shadersAvailable;
    private static boolean shader;
    private static boolean anyDissolveActive;

    static boolean hasFlameNear(double x, double y, double z, double maxDistSq) {
        for (int i = 0, n = ACTIVE.size(); i < n; i++) {
            Active a = ACTIVE.get(i);
            if (!"flame".equals(a.play.spec().effect()) || a.last.length == 0 || a.last[0] == null) {
                continue;
            }
            if (a.last[0].distanceToSqr(x, y, z) <= maxDistSq) {
                return true;
            }
        }
        return false;
    }

    public static void useShaders() {
        shadersAvailable = true;
    }
    private static boolean pending;
    private static com.mojang.blaze3d.textures.GpuTexture blankDepth;
    private static com.mojang.blaze3d.textures.GpuTextureView blankDepthView;

    /** A depth buffer with nothing in it, for when the shader does the depth test itself. */
    private static com.mojang.blaze3d.textures.GpuTextureView blank(com.mojang.blaze3d.textures.GpuTexture like) {
        int w = like.getWidth(0), h = like.getHeight(0);
        if (blankDepth == null || blankDepth.getWidth(0) != w || blankDepth.getHeight(0) != h) {
            if (blankDepth != null) {
                blankDepthView.close();
                blankDepth.close();
            }
            var device = com.mojang.blaze3d.systems.RenderSystem.getDevice();
            blankDepth = device.createTexture(() -> "Arc Effects blank depth", 15, like.getFormat(), w, h, 1, 1);
            blankDepthView = device.createTextureView(blankDepth);
        }
        return blankDepthView;
    }
    private static boolean inLevel;
    /** The game's cloud drawing for this frame, until it has run. */
    private static Runnable clouds;

    /** Wraps the game's cloud pass, so that it can be run early, ahead of the effects, and then not again. */
    public static Runnable cloudPass(Runnable draw) {
        clouds = draw;
        return () -> {
            if (clouds == draw) {
                clouds = null;
                draw.run();
            }
        };
    }
    private static final int THREADS = Math.max(1, Math.min(6, Runtime.getRuntime().availableProcessors() - 2));
    private static final java.util.concurrent.ExecutorService WORKERS = java.util.concurrent.Executors.newFixedThreadPool(THREADS, task -> {
        Thread thread = new Thread(task, "Arc Effects builder");
        thread.setDaemon(true);
        return thread;
    });
    private static final List<Canvas> PARTS = new ArrayList<>();
    /** The canvases that make up this frame, in drawing order. */
    private static final List<Canvas> FRAME = new ArrayList<>();

    /** How much puff coverage a frame may have before puffs start being thinned out. */
    private static final double SMOKE_BUDGET = 18;
    private static double keep = 1;
    private static int stride = 1;
    /** Puffs and stroke segments a frame may ask for before they start being thinned out. */
    private static final int PUFF_BUDGET = 5500, SEGMENT_BUDGET = 52_000;

    /** How many effects may light up the blocks around them at once. Past this their pools of light overlap anyway. */
    private static final int MAX_LIT = 8;
    /** The effects casting light this frame, and how many effects' worth each one casts. */
    private static final java.util.Map<Active, Double> LIT = new java.util.IdentityHashMap<>();

    private static void one(Canvas canvas, ClientLevel now, long tick, Active active, Ctx ctx) {
        canvas.nextEffect();
        Catalog.draw(canvas, ctx);
        Double share = LIT.get(active);
        if (share != null && (!ShaderPacks.active() || shader)) {
            active.glow.draw(canvas, now, ctx, tick, share);
        }
    }

    /** Effects do not depend on each other, so they are built side by side and joined back in order. */
    private static void build(Canvas canvas, ClientLevel now, long tick, List<Active> jobs, List<Ctx> contexts) {
        int n = jobs.size();
        if (n < 4 || THREADS < 2) {
            for (int i = 0; i < n; i++) {
                one(canvas, now, tick, jobs.get(i), contexts.get(i));
            }
            return;
        }
        int parts = Math.min(n, THREADS * 3);
        while (PARTS.size() < parts) {
            PARTS.add(new Canvas(V.ZERO));
        }
        List<java.util.concurrent.Callable<Object>> tasks = new ArrayList<>();
        for (int p = 0; p < parts; p++) {
            Canvas part = PARTS.get(p);
            int from = p * n / parts, to = (p + 1) * n / parts;
            part.reset(canvas.camera());
            look(part);
            part.soft(shader);
            part.keep(keep);
            part.stride(stride);
            tasks.add(java.util.concurrent.Executors.callable(() -> {
                for (int i = from; i < to; i++) {
                    one(part, now, tick, jobs.get(i), contexts.get(i));
                }
            }));
        }
        try {
            for (var done : WORKERS.invokeAll(tasks)) {
                done.get();
            }
        } catch (InterruptedException | java.util.concurrent.ExecutionException e) {
            throw new IllegalStateException("Arc Effects could not build its effects", e);
        }
        for (int p = 0; p < parts; p++) {
            if (shader) {
                FRAME.add(PARTS.get(p));
            } else {
                canvas.append(PARTS.get(p));
            }
        }
    }

    private static final int STRIDE = 36, KINDS = 4;
    private static final com.mojang.blaze3d.buffers.GpuBuffer[][] VERTICES = new com.mojang.blaze3d.buffers.GpuBuffer[3][KINDS];
    private static final com.mojang.blaze3d.buffers.GpuBuffer[][] STAGING = new com.mojang.blaze3d.buffers.GpuBuffer[3][KINDS];
    private static final int[] COUNTS = new int[KINDS];
    private static final com.mojang.blaze3d.pipeline.RenderPipeline[] PIPELINES = new com.mojang.blaze3d.pipeline.RenderPipeline[KINDS];
    private static com.mojang.blaze3d.buffers.GpuBufferSlice transforms;
    private static int ring;
    private static com.mojang.blaze3d.textures.GpuTextureView solidView;

    private static Canvas.Buffer of(Canvas canvas, int kind) {
        return kind == 0 ? canvas.sky : kind == 1 ? canvas.shade : kind == 2 ? canvas.glow : canvas.occluder;
    }

    private static void encode(Canvas.Buffer buffer, int from, int to, java.nio.ByteBuffer out, int at) {
        float[] d = buffer.data(), uv = buffer.uv();
        int[] colors = buffer.colors(), extra = buffer.extra();
        for (int n = from; n < to; n++, at += STRIDE) {
            out.putFloat(at, d[n * 3]).putFloat(at + 4, d[n * 3 + 1]).putFloat(at + 8, d[n * 3 + 2]);
            int c = colors[n];
            out.putInt(at + 12, c & 0xFF00FF00 | (c >> 16 & 0xFF) | (c & 0xFF) << 16);
            out.putFloat(at + 16, uv[n * 2]).putFloat(at + 20, uv[n * 2 + 1]);
            out.putInt(at + 24, extra[n * 2]).putInt(at + 28, extra[n * 2 + 1]);
            out.putInt(at + 32, 0x00007F00);
        }
    }

    private static void inParallel(int count, java.util.function.IntConsumer work) {
        if (count == 0) {
            return;
        }
        if (THREADS < 2 || count == 1) {
            for (int i = 0; i < count; i++) {
                work.accept(i);
            }
            return;
        }
        List<java.util.concurrent.Callable<Object>> tasks = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            int index = i;
            tasks.add(java.util.concurrent.Executors.callable(() -> work.accept(index)));
        }
        try {
            for (var done : WORKERS.invokeAll(tasks)) {
                done.get();
            }
        } catch (InterruptedException | java.util.concurrent.ExecutionException e) {
            throw new IllegalStateException("Arc Effects could not pack its effects", e);
        }
    }

    /** Stable radix sort of shape numbers by their 31-bit keys. */
    private static int[] sortByKey(int[] keys, int n) {
        int[] order = new int[n], next = new int[n];
        for (int i = 0; i < n; i++) {
            order[i] = i;
        }
        int[] count = new int[2049];
        for (int shift = 0; shift < 33; shift += 11) {
            java.util.Arrays.fill(count, 0);
            for (int i = 0; i < n; i++) {
                count[(keys[i] >>> shift & 2047) + 1]++;
            }
            for (int b = 0; b < 2048; b++) {
                count[b + 1] += count[b];
            }
            for (int i = 0; i < n; i++) {
                int shape = order[i];
                next[count[keys[shape] >>> shift & 2047]++] = shape;
            }
            int[] swap = order;
            order = next;
            next = swap;
        }
        return order;
    }

    private static void encodeKind(int kind, java.nio.ByteBuffer out) {
        int frames = FRAME.size();
        if (kind == 2 || kind == 3) {
            int[] offset = new int[frames];
            int at = 0;
            for (int f = 0; f < frames; f++) {
                offset[f] = at;
                at += of(FRAME.get(f), kind).vertices() * STRIDE;
            }
            inParallel(frames, f -> encode(of(FRAME.get(f), kind), 0, of(FRAME.get(f), kind).vertices(), out, offset[f]));
            return;
        }
        int n = 0;
        for (Canvas c : FRAME) {
            n += of(c, kind).shapes();
        }
        int[] keys = new int[n], part = new int[n], from = new int[n], to = new int[n], dest = new int[n];
        int s = 0;
        for (int f = 0; f < frames; f++) {
            Canvas.Buffer b = of(FRAME.get(f), kind);
            for (int i = 0, m = b.shapes(); i < m; i++, s++) {
                keys[s] = b.shapeKey(i);
                part[s] = f;
                from[s] = b.shapeStart(i);
                to[s] = i + 1 < m ? b.shapeStart(i + 1) : b.vertices();
            }
        }
        int[] order = sortByKey(keys, n);
        int at = 0;
        for (int i = 0; i < n; i++) {
            int shape = order[i];
            dest[shape] = at;
            at += (to[shape] - from[shape]) * STRIDE;
        }
        int total = n, chunks = n < 2000 ? 1 : THREADS;
        inParallel(chunks, c -> {
            for (int i = c * total / chunks, end = (c + 1) * total / chunks; i < end; i++) {
                encode(of(FRAME.get(part[i]), kind), from[i], to[i], out, dest[i]);
            }
        });
    }

    /** Puts this frame's quads on the GPU. They are drawn later, once the world is far enough along. */
    private static void upload(Canvas canvas, org.joml.Matrix4fc viewRotation) {
        boolean pack = ShaderPacks.active();
        solidView = pack ? ShaderPacks.solidDepth() : null;
        boolean split = solidView != null;
        com.mojang.blaze3d.pipeline.RenderPipeline[] types = {split ? RenderTypes.PACK_SKY_PIPELINE : RenderTypes.SOFT_SKY_PIPELINE,
                split ? RenderTypes.PACK_SHADE_PIPELINE : RenderTypes.SOFT_SHADE_PIPELINE,
                split ? RenderTypes.PACK_GLOW_PIPELINE : RenderTypes.SOFT_GLOW_PIPELINE, RenderTypes.SOFT_OCCLUDER_PIPELINE};
        var device = com.mojang.blaze3d.systems.RenderSystem.getDevice();
        var encoder = device.createCommandEncoder();
        ring = (ring + 1) % 3;
        transforms = com.mojang.blaze3d.systems.RenderSystem.getDynamicUniforms().writeTransform(new org.joml.Matrix4f(viewRotation), new org.joml.Vector4f(1, 1, 1, 1), new org.joml.Vector3f(), new org.joml.Matrix4f());
        int most = 0;
        for (int k = 0; k < KINDS; k++) {
            int vertices = 0;
            if (!(k == 3 && pack)) {
                for (Canvas c : FRAME) {
                    vertices += of(c, k).vertices();
                }
            }
            int quads = vertices / 4;
            COUNTS[k] = quads;
            if (quads == 0) {
                continue;
            }
            int bytes = vertices * STRIDE;
            var gpu = VERTICES[ring][k];
            var stage = STAGING[ring][k];
            if (gpu == null || gpu.size() < bytes) {
                if (gpu != null) {
                    gpu.close();
                    stage.close();
                }
                int size = Integer.highestOneBit(Math.max(bytes, 1 << 16) - 1) << 1;
                VERTICES[ring][k] = gpu = device.createBuffer(() -> "Arc Effects vertices", 40, size);
                STAGING[ring][k] = stage = device.createBuffer(() -> "Arc Effects staging", 22, size);
            }
            try (var view = encoder.mapBuffer(stage.slice(0L, bytes), false, true)) {
                encodeKind(k, view.data().order(java.nio.ByteOrder.nativeOrder()));
            }
            encoder.copyToBuffer(stage.slice(0L, bytes), gpu.slice(0L, bytes));
            PIPELINES[k] = types[k];
            most = Math.max(most, quads);
        }
        if (most > 0) {
            var indices = com.mojang.blaze3d.systems.RenderSystem.getSequentialBuffer(com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS);
            indices.getBuffer(most * 6);
        }
    }

    private static void draw(com.mojang.blaze3d.systems.RenderPass pass, boolean split) {
        var indices = com.mojang.blaze3d.systems.RenderSystem.getSequentialBuffer(com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS);
        var target = Minecraft.getInstance().getMainRenderTarget();
        for (int k = 0; k < KINDS; k++) {
            if (COUNTS[k] > 0) {
                pass.setPipeline(PIPELINES[k]);
                com.mojang.blaze3d.systems.RenderSystem.bindDefaultUniforms(pass);
                pass.setUniform("DynamicTransforms", transforms);
                if (split && k != 3) {
                    var nearest = com.mojang.blaze3d.systems.RenderSystem.getSamplerCache().getClampToEdge(com.mojang.blaze3d.textures.FilterMode.NEAREST);
                    pass.bindTexture("Sampler0", target.getDepthTextureView(), nearest);
                    pass.bindTexture("Sampler1", solidView, nearest);
                }
                pass.setVertexBuffer(0, VERTICES[ring][k]);
                pass.setIndexBuffer(indices.getBuffer(COUNTS[k] * 6), indices.type());
                pass.drawIndexed(0, 0, COUNTS[k] * 6, 1);
            }
        }
    }

    /** Draws this frame's effects into the level. Called once the level's translucent features are down. */
    public static void drawInLevel() {
        boolean hasEffects = inLevel && (COUNTS[0] + COUNTS[1] + COUNTS[2] + COUNTS[3] > 0);
        boolean hasExtra = ForcefieldShader.hasVisible() || WorldFxShader.hasVisible();
        inLevel = false;
        if (!hasEffects && !hasExtra) {
            return;
        }
        // the game draws its clouds later, where they would paint over anything that lets light through
        Runnable first = clouds;
        clouds = null;
        if (first != null) {
            first.run();
        }
        var target = Minecraft.getInstance().getMainRenderTarget();
        try (var pass = com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Arc Effects",
                target.getColorTextureView(), java.util.OptionalInt.empty(), target.getDepthTextureView(), java.util.OptionalDouble.empty())) {
            if (hasEffects) {
                draw(pass, false);
            }
            if (!ShaderPacks.active()) {
                ForcefieldShader.draw(pass);
            }
            WorldFxShader.draw(pass);
        }
    }

    public static void drawAfterPack(org.joml.Matrix4fc viewRotation) {
        if (ShaderPacks.active() && ForcefieldShader.hasVisible()) {
            var screen = Minecraft.getInstance().getMainRenderTarget();
            var solid = ShaderPacks.solidDepth();
            try (var pass = com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Arc force fields",
                    screen.getColorTextureView(), java.util.OptionalInt.empty(), solid != null ? solid : screen.getDepthTextureView(), java.util.OptionalDouble.empty())) {
                ForcefieldShader.draw(pass);
            }
        }
        if (!pending) {
            return;
        }
        pending = false;
        var target = Minecraft.getInstance().getMainRenderTarget();
        var solid = solidView;
        try (var pass = com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Arc Effects",
                target.getColorTextureView(), java.util.OptionalInt.empty(), solid == null ? target.getDepthTextureView() : blank(target.getDepthTexture()),
                solid == null ? java.util.OptionalDouble.empty() : java.util.OptionalDouble.of(1.0))) {
            draw(pass, solid != null);
        }
    }

    private static void budget(Canvas canvas) {
        int used = canvas.glow.vertices() + canvas.shade.vertices() + canvas.sky.vertices();
        // eased, so detail settles instead of flipping between two levels
        double want = used > BUDGET ? detail * Math.sqrt(BUDGET / (double) used) : used < BUDGET * 0.7 ? detail * 1.15 : detail;
        detail = Math.max(0.25, Math.min(1, detail + (want - detail) * 0.1));
    }

    private static void look(Canvas canvas) {
        Minecraft minecraft = Minecraft.getInstance();
        var f = minecraft.gameRenderer.getMainCamera().forwardVector();
        double aspect = minecraft.getWindow().getWidth() / (double) Math.max(1, minecraft.getWindow().getHeight());
        // wider than the setting, because sprinting, potions and FOV kicks widen the real one
        double fov = Math.min(170, minecraft.options.fov().get() * 1.3 + 15);
        double corner = Math.atan(Math.tan(Math.toRadians(fov / 2)) * Math.sqrt(1 + aspect * aspect));
        canvas.view(new V(f.x(), f.y(), f.z()), corner + Math.toRadians(8));
    }

    private EffectManager() {
    }

    /** Plays an effect on this client only. Also what the server's message ends up calling. */
    public static void play(PlayPayload payload) {
        ClientLevel now = Minecraft.getInstance().level;
        if (now == null || payload.anchors().isEmpty()) {
            return;
        }
        reset(now);
        for (Active running : ACTIVE) {
            if (running.play.id().equals(payload.id())) {
                running.play = payload;
                running.last = new Vec3[payload.anchors().size()];
                running.stopAt = Long.MAX_VALUE;
                return;
            }
        }
        if (ACTIVE.size() >= MAX_ACTIVE) {
            ACTIVE.remove(0).silence();
        }
        Active active = new Active(payload, now.getGameTime());
        active.sound = EffectSound.start(payload.spec().sound(), payload.spec().life(), () -> resolve(now, payload.anchors().get(0), 1));
        ACTIVE.add(active);
        noteDissolve(now, payload);
    }

    private static void noteDissolve(ClientLevel now, PlayPayload payload) {
        String fx = payload.spec().effect();
        if ("dissolve".equals(fx) || "materialize".equals(fx)) {
            anyDissolveActive = true;
            syncDissolves(now, Minecraft.getInstance().gameRenderer.getMainCamera().position(), 0f);
        }
    }

    public static void prepareFrame(float partialTick) {
        if (!anyDissolveActive && !DissolveRender.hasActive()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel now = mc.level;
        if (now == null) {
            anyDissolveActive = false;
            DissolveRender.clear(null);
            return;
        }
        reset(now);
        anyDissolveActive = syncDissolves(now, mc.gameRenderer.getMainCamera().position(), partialTick);
    }

    private static boolean syncDissolves(ClientLevel now, Vec3 camera, float partialTick) {
        long tick = now.getGameTime();
        DissolveRender.beginSync(camera);
        boolean found = false;
        for (int i = 0, n = ACTIVE.size(); i < n; i++) {
            Active active = ACTIVE.get(i);
            String fx = active.play.spec().effect();
            boolean mat = "materialize".equals(fx);
            if (!mat && !"dissolve".equals(fx)) {
                continue;
            }
            int life = active.play.spec().life();
            double age = tick - active.start + partialTick;
            double left = active.stopAt == Long.MAX_VALUE ? 1e6 : active.stopAt - tick - partialTick;
            if (life > 0) {
                left = Math.min(left, life - age);
            }
            if (left <= 0) {
                continue;
            }
            found = true;
            List<V> pts = points(now, active, partialTick, tick);
            double progress = life <= 0 ? 0.0 : Math.max(0.0, Math.min(1.0, age / life));
            float plane = com.itmecasey.arceffects.core.DissolveClipper.planeFor(mat, progress);
            DissolveRender.recordEffect(now, active.play.anchors(), pts, plane, active.play.spec().color(), partialTick);
        }
        DissolveRender.endSync(now);
        return found;
    }

    public static void stop(UUID id) {
        ClientLevel now = Minecraft.getInstance().level;
        if (now == null) {
            return;
        }
        for (Active active : ACTIVE) {
            if (active.play.id().equals(id)) {
                active.stopAt = Math.min(active.stopAt, now.getGameTime() + 6);
            }
        }
    }

    static void remove(UUID id) {
        ACTIVE.removeIf(active -> {
            boolean match = active.play.id().equals(id);
            if (match) {
                active.silence();
            }
            return match;
        });
    }

    public static void clear() {
        ACTIVE.forEach(Active::silence);
        ACTIVE.clear();
        anyDissolveActive = false;
        DissolveRender.clear(Minecraft.getInstance().level);
        ForcefieldShader.clear();
        WorldFxShader.clear();
        GodRaysShader.setEnabled(false);
    }

    private static void reset(ClientLevel now) {
        if (level != now) {
            ACTIVE.forEach(Active::silence);
            ACTIVE.clear();
            anyDissolveActive = false;
            DissolveRender.clear(null);
            level = now;
        }
    }

    public static void submit(PoseStack poseStack, SubmitNodeCollector collector, Vec3 camera, float partialTick) {
        submit(poseStack, collector, camera, new org.joml.Matrix4f(), partialTick);
    }

    public static void submit(PoseStack poseStack, SubmitNodeCollector collector, Vec3 camera, org.joml.Matrix4fc viewRotation, float partialTick) {
        ClientLevel now = Minecraft.getInstance().level;
        if (now == null) {
            return;
        }
        ForcefieldShader.upload(viewRotation, camera);
        WorldFxShader.upload(viewRotation, camera);
        ItemFlights.submit(poseStack, collector, camera, partialTick);
        DissolveRender.submitBlocks(poseStack, collector, camera);
        if (ACTIVE.isEmpty() && !ArcParticles.any() && !ArcClouds.showing()) {
            return;
        }
        reset(now);
        // improved transparency draws translucents in its own passes, which the shaders are not part of
        shader = shadersAvailable && (ShaderPacks.active() || !Minecraft.useShaderTransparency());
        long tick = now.getGameTime();
        Canvas canvas = CANVAS;
        canvas.reset(v(camera));
        look(canvas);
        canvas.detail(detail);
        canvas.soft(shader);
        Ctx.World world = (from, to) -> clip(now, from, to);
        List<Active> jobs = new ArrayList<>();
        List<Ctx> contexts = new ArrayList<>();
        for (Iterator<Active> it = ACTIVE.iterator(); it.hasNext();) {
            Active active = it.next();
            int life = active.play.spec().life();
            double age = tick - active.start + partialTick;
            double left = active.stopAt == Long.MAX_VALUE ? 1e6 : active.stopAt - tick - partialTick;
            if (life > 0) {
                left = Math.min(left, life - age);
            }
            if (left <= 0) {
                active.silence();
                it.remove();
                continue;
            }
            List<V> points = points(now, active, partialTick, tick);
            if (points.isEmpty() || points.get(0).sub(v(camera)).len() > MAX_DISTANCE) {
                continue;
            }
            Anchor first = active.play.anchors().get(0);
            long seed = first.kind() == Anchor.Kind.HAND ? first.entity() * 341873L : active.play.id().getLeastSignificantBits();
            jobs.add(active);
            contexts.add(new Ctx(active.play.spec(), points, age, left, seed, world, tick + partialTick));
        }
        FRAME.clear();
        LIT.clear();
        // past the limit, each kind of light is cast by a few effects spread evenly through it, each as bright as those it stands for
        java.util.Map<String, List<Active>> lights = new java.util.LinkedHashMap<>();
        int lit = 0;
        for (Active job : jobs) {
            var spec = job.play.spec();
            if (spec.light() > 0) {
                lights.computeIfAbsent(spec.effect() + '/' + spec.style() + '/' + spec.color() + '/' + spec.light(), key -> new ArrayList<>()).add(job);
                lit++;
            }
        }
        for (List<Active> alike : lights.values()) {
            int n = alike.size();
            int casting = lit <= MAX_LIT ? n : Math.max(1, Math.min(n, MAX_LIT * n / lit));
            for (int i = 0; i < casting; i++) {
                int from = i * n / casting, to = (i + 1) * n / casting;
                LIT.put(alike.get((from + to) / 2), (double) (to - from));
            }
        }
        canvas.keep(keep);
        canvas.stride(stride);
        build(canvas, now, tick, jobs, contexts);
        FRAME.add(canvas);
        double smoke = 0;
        int puffs = 0, segments = 0;
        for (Canvas c : FRAME) {
            smoke += c.smoke();
            puffs += c.puffCount();
            segments += c.segments();
        }
        stride = Math.min(4, 1 + segments / SEGMENT_BUDGET);
        double want = Math.max(0.12, Math.min(1, Math.min(SMOKE_BUDGET / Math.max(1e-9, smoke), PUFF_BUDGET / Math.max(1.0, puffs))));
        keep = Math.abs(want - keep) < 0.01 ? want : keep + (want - keep) * 0.15;
        ArcParticles.draw(canvas, partialTick);
        ArcClouds.draw(canvas, now, partialTick);
        if (!shader) {
            budget(canvas);
            canvas.shade.sort();
            canvas.sky.sort();
        }
        if (shader) {
            upload(canvas, viewRotation);
            pending = ShaderPacks.active();
            inLevel = !pending;
            return;
        }
        emit(poseStack, collector.order(0), RenderTypes.SKY, canvas.sky);
        emit(poseStack, collector.order(1), RenderTypes.SHADE, canvas.shade);
        emit(poseStack, collector.order(2), RenderTypes.GLOW, canvas.glow);
        if (canvas.occluder.vertices() > 0) {
            collector.order(3).submitCustomGeometry(poseStack, RenderTypes.OCCLUDER, (pose, out) -> write(pose, out, canvas.occluder));
        }
    }

    private static void emit(PoseStack poseStack, OrderedSubmitNodeCollector collector, RenderType type, Canvas.Buffer buffer) {
        if (buffer.vertices() == 0) {
            return;
        }
        collector.submitCustomGeometry(poseStack, type, (pose, out) -> write(pose, out, buffer));
    }

    private static void write(PoseStack.Pose pose, VertexConsumer out, Canvas.Buffer buffer) {
        float[] d = buffer.data();
        int[] colors = buffer.colors();
        for (int q = 0, quads = buffer.vertices() / 4; q < quads; q++) {
            int first = buffer.quad(q);
            for (int n = first, i = n * 3; n < first + 4; n++, i += 3) {
                out.addVertex(pose, d[i], d[i + 1], d[i + 2]).setColor(colors[n]);
            }
        }
    }

    private static List<V> points(ClientLevel now, Active active, float partialTick, long tick) {
        List<Anchor> anchors = active.play.anchors();
        List<V> out = new ArrayList<>();
        String effect = active.play.spec().effect();
        boolean box = switch (effect) {
            case "crackle", "outline_arcs", "outline_storm", "outline_scan", "outline_pulse", "outline_glitch",
                    "orbit", "dissolve", "materialize" -> true;
            default -> false;
        };
        // one anchor on a box effect wraps the target entity or block's bounding box
        if (box && anchors.size() == 1) {
            Anchor single = anchors.get(0);
            if (single.kind() == Anchor.Kind.ENTITY) {
                Entity entity = now.getEntity(single.entity());
                if (entity != null) {
                    AABB b = entity.getBoundingBox().move(entity.getPosition(partialTick).subtract(entity.position()));
                    out.add(new V(b.minX, b.minY, b.minZ));
                    out.add(new V(b.maxX, b.maxY, b.maxZ));
                }
                return out;
            }
            if (single.kind() == Anchor.Kind.LOOK) {
                Entity viewer = now.getEntity(single.entity());
                if (viewer != null && viewer.pick(single.offset().x, partialTick, false) instanceof BlockHitResult hit
                        && hit.getType() == HitResult.Type.BLOCK) {
                    appendBlockBox(now, hit.getBlockPos(), out);
                }
                return out;
            }
            if (single.kind() == Anchor.Kind.POINT) {
                Vec3 at = single.offset();
                net.minecraft.core.BlockPos pos = net.minecraft.core.BlockPos.containing(at);
                if (!now.getBlockState(pos).isAir()) {
                    appendBlockBox(now, pos, out);
                    return out;
                }
                List<Entity> hits = now.getEntities((Entity) null, new AABB(at, at).inflate(0.35));
                for (Entity entity : hits) {
                    if (!entity.isSpectator()) {
                        AABB b = entity.getBoundingBox().move(entity.getPosition(partialTick).subtract(entity.position()));
                        out.add(new V(b.minX, b.minY, b.minZ));
                        out.add(new V(b.maxX, b.maxY, b.maxZ));
                        return out;
                    }
                }
                out.add(new V(at.x - 0.5, at.y - 0.5, at.z - 0.5));
                out.add(new V(at.x + 0.5, at.y + 0.5, at.z + 0.5));
                return out;
            }
        }
        for (int i = 0; i < anchors.size(); i++) {
            Vec3 at = resolve(now, anchors.get(i), partialTick);
            if (at == null && anchors.get(i).kind() == Anchor.Kind.LOOK) {
                return List.of();
            }
            if (at == null) {
                at = active.last[i];
            }
            if (at == null) {
                return List.of();
            }
            active.last[i] = at;
            out.add(v(at));
        }
        // a trail is where its anchor has been, newest first
        if (effect.equals("trail") && anchors.size() == 1) {
            Vec3 head = active.last[0];
            if (active.sampled != tick) {
                active.sampled = tick;
                active.history.add(0, head);
                while (active.history.size() > 16) {
                    active.history.remove(active.history.size() - 1);
                }
            }
            for (Vec3 p : active.history) {
                out.add(v(p));
            }
        }
        return out;
    }

    static Vec3 resolve(ClientLevel now, Anchor anchor, float partialTick) {
        if (anchor.kind() == Anchor.Kind.POINT) {
            return anchor.offset();
        }
        Entity entity = now.getEntity(anchor.entity());
        if (entity == null) {
            return null;
        }
        if (anchor.kind() == Anchor.Kind.LOOK) {
            HitResult hit = entity.pick(anchor.offset().x, partialTick, false);
            if (!(hit instanceof BlockHitResult block) || hit.getType() != HitResult.Type.BLOCK) {
                return null;
            }
            // just short of the face, so the end of the effect is not cut off by the block
            return block.getLocation().add(Vec3.atLowerCornerOf(block.getDirection().getUnitVec3i()).scale(0.03));
        }
        Vec3 pos = entity.getPosition(partialTick);
        if (anchor.kind() == Anchor.Kind.ENTITY) {
            AABB b = entity.getBoundingBox().move(pos.subtract(entity.position()));
            Vec3 f = anchor.offset();
            return new Vec3(b.minX + b.getXsize() * f.x, b.minY + b.getYsize() * f.y, b.minZ + b.getZsize() * f.z);
        }
        return hand(entity, anchor, partialTick);
    }

    private static Vec3 hand(Entity entity, Anchor anchor, float partialTick) {
        Minecraft minecraft = Minecraft.getInstance();
        boolean rightHanded = !(entity instanceof Player p) || p.getMainArm() == HumanoidArm.RIGHT;
        double sign = anchor.mainHand() == rightHanded ? 1 : -1;
        Vec3 look = entity.getViewVector(partialTick);
        // right from the yaw, so it does not collapse when looking straight up or down
        double yaw = Math.toRadians(entity.getViewYRot(partialTick));
        Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vec3 up = right.cross(look);
        double r, u, f;
        if (entity == minecraft.getCameraEntity() && minecraft.options.getCameraType().isFirstPerson()) {
            // the hand is always drawn at 70 degrees, whatever the player's FOV is
            double k = Math.tan(Math.toRadians(minecraft.options.fov().get() / 2.0)) / Math.tan(Math.toRadians(35.0));
            r = anchor.offset().x * sign * k;
            u = anchor.offset().y * k;
            f = anchor.offset().z;
        } else {
            r = anchor.other().x * sign;
            u = anchor.other().y;
            f = anchor.other().z;
        }
        return entity.getEyePosition(partialTick).add(right.scale(r)).add(up.scale(u)).add(look.scale(f));
    }

    private static Ctx.Hit clip(ClientLevel now, V from, V to) {
        BlockHitResult hit = now.clip(new ClipContext(new Vec3(from.x(), from.y(), from.z()), new Vec3(to.x(), to.y(), to.z()),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
        if (hit.getType() != HitResult.Type.BLOCK) {
            return null;
        }
        var d = hit.getDirection();
        return new Ctx.Hit(v(hit.getLocation()), new V(d.getStepX(), d.getStepY(), d.getStepZ()));
    }

    private static void appendBlockBox(ClientLevel now, net.minecraft.core.BlockPos pos, List<V> out) {
        var shape = now.getBlockState(pos).getShape(now, pos);
        if (!shape.isEmpty()) {
            AABB b = shape.bounds().move(pos);
            out.add(new V(b.minX, b.minY, b.minZ));
            out.add(new V(b.maxX, b.maxY, b.maxZ));
        } else {
            out.add(new V(pos.getX(), pos.getY(), pos.getZ()));
            out.add(new V(pos.getX() + 1, pos.getY() + 1, pos.getZ() + 1));
        }
    }

    private static V v(Vec3 p) {
        return new V(p.x, p.y, p.z);
    }
}
