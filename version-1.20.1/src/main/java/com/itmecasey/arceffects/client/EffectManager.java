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
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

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
    private static volatile boolean anyDissolveActive;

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
    private static ClientLevel level;
    private static final Canvas CANVAS = new Canvas(V.ZERO);
    /** Vertices a frame may hold before round shapes start losing detail. */
    private static final int BUDGET = 400_000;
    private static double detail = 1;

    static final int THREADS = Math.max(1, Math.min(6, Runtime.getRuntime().availableProcessors() - 2));
    private static final java.util.concurrent.ExecutorService WORKERS = java.util.concurrent.Executors.newFixedThreadPool(THREADS, task -> {
        Thread thread = new Thread(task, "Arc Effects builder");
        thread.setDaemon(true);
        return thread;
    });
    private static final List<Canvas> PARTS = new ArrayList<>();
    /** The canvases that make up this frame, in drawing order. */
    private static final List<Canvas> FRAME = new ArrayList<>();
    /** Whether this frame is drawn with Arc Effects' own shader. */
    private static boolean shader;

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
        if (share != null) {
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
        await(tasks);
        for (int p = 0; p < parts; p++) {
            if (shader) {
                FRAME.add(PARTS.get(p));
            } else {
                canvas.append(PARTS.get(p));
            }
        }
    }

    private static void await(List<java.util.concurrent.Callable<Object>> tasks) {
        try {
            for (var done : WORKERS.invokeAll(tasks)) {
                done.get();
            }
        } catch (InterruptedException | java.util.concurrent.ExecutionException e) {
            throw new IllegalStateException("Arc Effects could not build its effects", e);
        }
    }

    static void inParallel(int count, java.util.function.IntConsumer work) {
        if (THREADS < 2 || count < 2) {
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
        await(tasks);
    }

    private static void budget(Canvas canvas) {
        int used = canvas.glow.vertices() + canvas.shade.vertices() + canvas.sky.vertices();
        // eased, so detail settles instead of flipping between two levels
        double want = used > BUDGET ? detail * Math.sqrt(BUDGET / (double) used) : used < BUDGET * 0.7 ? detail * 1.15 : detail;
        detail = Math.max(0.25, Math.min(1, detail + (want - detail) * 0.1));
    }

    private static void look(Canvas canvas) {
        Minecraft minecraft = Minecraft.getInstance();
        var f = minecraft.gameRenderer.getMainCamera().getLookVector();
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
                noteDissolve(now, payload);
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
            syncDissolves(now, Minecraft.getInstance().gameRenderer.getMainCamera().getPosition(), 0f);
        }
    }

    public static void prepareFrame(float partialTick, float upX, float upY, float upZ) {
        if (!anyDissolveActive && !DissolveRender.hasActive()) {
            return;
        }
        DissolveRender.setViewUp(upX, upY, upZ);
        Minecraft mc = Minecraft.getInstance();
        ClientLevel now = mc.level;
        if (now == null) {
            anyDissolveActive = false;
            DissolveRender.clear(null);
            return;
        }
        reset(now);
        anyDissolveActive = syncDissolves(now, mc.gameRenderer.getMainCamera().getPosition(), partialTick);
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

    public static void submit(PoseStack poseStack, MultiBufferSource.BufferSource buffers, Vec3 camera, float partialTick) {
        ClientLevel now = Minecraft.getInstance().level;
        if (now == null) {
            return;
        }
        if (ShaderPacks.active()) {
            ForcefieldShader.defer(poseStack.last().pose(), camera);
        } else {
            ForcefieldShader.draw(poseStack.last().pose(), camera);
        }
        WorldFxShader.draw(poseStack.last().pose(), camera);
        GodRaysShader.draw(poseStack.last().pose(), com.mojang.blaze3d.systems.RenderSystem.getProjectionMatrix());
        ItemFlights.submit(poseStack, buffers, camera, partialTick);
        DissolveRender.submitBlocks(poseStack, buffers, camera);
        if (ACTIVE.isEmpty() && !ArcParticles.any() && !ArcClouds.showing()) {
            return;
        }
        reset(now);
        long tick = now.getGameTime();
        Canvas canvas = CANVAS;
        canvas.reset(v(camera));
        look(canvas);
        shader = SoftRenderer.ready();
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
            // beams that leave an entity strike the same way on every client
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
        if (!jobs.isEmpty() || ArcParticles.any()) {
            CloudOrder.first(camera, partialTick);
        }
        if (shader) {
            SoftRenderer.draw(FRAME, new org.joml.Matrix4f(com.mojang.blaze3d.systems.RenderSystem.getModelViewMatrix()).mul(poseStack.last().pose()));
            return;
        }
        budget(canvas);
        canvas.shade.sort();
        canvas.sky.sort();
        emit(poseStack, buffers, RenderTypes.SKY, canvas.sky);
        emit(poseStack, buffers, RenderTypes.SHADE, canvas.shade);
        emit(poseStack, buffers, RenderTypes.GLOW, canvas.glow);
        // after the colors, so it hides clouds without hiding any of the effect
        emit(poseStack, buffers, RenderTypes.OCCLUDER, canvas.occluder);
    }

    private static void emit(PoseStack poseStack, MultiBufferSource.BufferSource buffers, RenderType type, Canvas.Buffer buffer) {
        if (buffer.vertices() == 0) {
            return;
        }
        write(poseStack.last(), buffers.getBuffer(type), buffer);
        buffers.endBatch(type);
    }

    private static void write(PoseStack.Pose pose, VertexConsumer out, Canvas.Buffer buffer) {
        float[] d = buffer.data();
        int[] colors = buffer.colors();
        for (int q = 0, quads = buffer.vertices() / 4; q < quads; q++) {
            int first = buffer.quad(q);
            for (int n = first, i = n * 3; n < first + 4; n++, i += 3) {
                out.vertex(pose.pose(), d[i], d[i + 1], d[i + 2]).color(colors[n]).endVertex();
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
            return block.getLocation().add(Vec3.atLowerCornerOf(block.getDirection().getNormal()).scale(0.03));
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
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, Minecraft.getInstance().player));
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
