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
    }

    private static void reset(ClientLevel now) {
        if (level != now) {
            ACTIVE.forEach(Active::silence);
            ACTIVE.clear();
            level = now;
        }
    }

    public static void submit(PoseStack poseStack, SubmitNodeCollector collector, Vec3 camera, float partialTick) {
        ClientLevel now = Minecraft.getInstance().level;
        if (now == null) {
            return;
        }
        ItemFlights.submit(poseStack, collector, camera, partialTick);
        if (ACTIVE.isEmpty() && !ArcParticles.any() && !ArcClouds.enabled()) {
            return;
        }
        reset(now);
        long tick = now.getGameTime();
        Canvas canvas = CANVAS;
        canvas.reset(v(camera));
        look(canvas);
        canvas.detail(detail);
        Ctx.World world = (from, to) -> clip(now, from, to);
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
            Ctx ctx = new Ctx(active.play.spec(), points, age, left, seed, world, tick + partialTick);
            Catalog.draw(canvas, ctx);
            if (active.play.spec().light() > 0) {
                active.glow.draw(canvas, now, ctx, tick);
            }
        }
        ArcParticles.draw(canvas, partialTick);
        ArcClouds.draw(canvas, now, partialTick);
        budget(canvas);
        canvas.shade.sort();
        canvas.sky.sort();
        emit(poseStack, collector.order(0), RenderTypes.SKY, canvas.sky);
        emit(poseStack, collector.order(1), RenderTypes.SHADE, canvas.shade);
        emit(poseStack, collector.order(2), RenderTypes.GLOW, canvas.glow);
        // after the colors, so it hides clouds without hiding any of the effect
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
            case "crackle", "outline_arcs", "orbit", "dissolve", "materialize" -> true;
            default -> false;
        };
        // one entity anchor on a box effect means the entity's whole box
        if (box && anchors.size() == 1 && anchors.get(0).kind() == Anchor.Kind.ENTITY) {
            Entity entity = now.getEntity(anchors.get(0).entity());
            if (entity != null) {
                AABB b = entity.getBoundingBox().move(entity.getPosition(partialTick).subtract(entity.position()));
                out.add(new V(b.minX, b.minY, b.minZ));
                out.add(new V(b.maxX, b.maxY, b.maxZ));
            }
            return out;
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

    private static V v(Vec3 p) {
        return new V(p.x, p.y, p.z);
    }
}
