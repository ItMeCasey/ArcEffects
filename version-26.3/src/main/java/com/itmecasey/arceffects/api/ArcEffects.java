package com.itmecasey.arceffects.api;

import com.itmecasey.arceffects.core.Catalog;
import com.itmecasey.arceffects.core.Spec;
import com.itmecasey.arceffects.net.PlayPayload;
import com.itmecasey.arceffects.net.CarryPayload;
import com.itmecasey.arceffects.core.Tune;
import net.minecraft.world.item.ItemStack;
import com.itmecasey.arceffects.net.StopPayload;
import com.itmecasey.arceffects.server.Lasting;
import com.itmecasey.barelycore.api.network.BarelyCorePayloads;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * The way in for other mods. Build an effect, then play it on the server and every player who can see it gets it:
 *
 * <pre>{@code
 * ArcEffects.preset("helix")
 *         .color(0xFFA21F)
 *         .from(Anchor.hand(player, hand))
 *         .to(Anchor.middle(target))
 *         .life(10)
 *         .play(level);
 * }</pre>
 */
public final class ArcEffects {
    private ArcEffects() {
    }

    /** A beam from a path ({@code straight, wave, helix, bezier, sag, ricochet, chain}) and a style ({@code plasma, lightning, laser, glitch, railgun, tether, motes, rings}). */
    public static Builder beam(String path, String style) {
        return new Builder(Spec.beam(path, style, 0x40C0FF));
    }

    /** A ready-made effect by name; see {@link Catalog#presets()}. */
    public static Builder preset(String name) {
        return new Builder(Catalog.preset(name));
    }

    /**
     * Changes an effect that is already playing: new anchors, colors, width and so on, without restarting it. Build the
     * whole effect again and pass the id {@link Builder#play} returned.
     */
    public static void update(ServerLevel level, Vec3 near, UUID id, Builder effect) {
        PlayPayload changed = new PlayPayload(id, effect.spec, List.copyOf(effect.anchors));
        if (!Lasting.update(changed)) {
            BarelyCorePayloads.sendToTracking(level, BlockPos.containing(near), changed);
        }
    }

    /**
     * Shows items riding a stream back from {@code to} into {@code from}, staggered, speeding up as they arrive. Purely
     * visual: give the items to the player yourself.
     */
    public static void carry(ServerLevel level, Anchor from, Anchor to, Vec3 near, List<ItemStack> items, int ticks) {
        BarelyCorePayloads.sendToTracking(level, BlockPos.containing(near), new CarryPayload(from, to, List.copyOf(items), ticks));
    }

    /** Ends an effect early, fading it out. */
    public static void stop(ServerLevel level, Vec3 near, UUID id) {
        if (!Lasting.stop(id)) {
            BarelyCorePayloads.sendToTracking(level, BlockPos.containing(near), new StopPayload(id));
        }
    }

    public static final class Builder {
        private Spec spec;
        private final List<Anchor> anchors = new ArrayList<>();

        private Builder(Spec spec) {
            this.spec = spec;
        }

        public Builder from(Anchor anchor) {
            anchors.add(0, anchor);
            return this;
        }

        /** The next anchor: a beam's end, a chain's next hop, or the second corner of a box. */
        public Builder to(Anchor anchor) {
            anchors.add(anchor);
            return this;
        }

        public Builder at(Vec3 point) {
            return to(Anchor.at(point));
        }

        public Builder color(int rgb) {
            spec = spec.color(rgb);
            return this;
        }

        public Builder width(float multiplier) {
            spec = spec.width(multiplier);
            return this;
        }

        public Builder radius(float blocks) {
            spec = spec.radius(blocks);
            return this;
        }

        public Builder intensity(float multiplier) {
            spec = spec.intensity(multiplier);
            return this;
        }

        public Builder speed(float multiplier) {
            spec = spec.speed(multiplier);
            return this;
        }

        public Builder count(int n) {
            spec = spec.count(n);
            return this;
        }

        /** Lights up the blocks around the effect in its color, out to this many blocks. Off unless set. */
        public Builder light(float blocks) {
            spec = spec.light(blocks);
            return this;
        }

        /** Sets the outer, middle and center colors separately instead of deriving them from {@link #color}. */
        public Builder colors(int halo, int body, int core) {
            spec = spec.tune(spec.tune().colors(halo, body, core));
            return this;
        }

        /** The color of a stream's thinner second strand. */
        public Builder secondColor(int rgb) {
            spec = spec.tune(spec.tune().second(rgb));
            return this;
        }

        /** The glow and the hot center of lightning arcs. */
        public Builder arcColors(int glow, int core) {
            spec = spec.tune(spec.tune().arcs(glow, core));
            return this;
        }

        /** How much wider the beam is at its far end than the preset: 1 is unchanged. */
        public Builder spread(float multiplier) {
            spec = spec.tune(spec.tune().spread(multiplier));
            return this;
        }

        /** 0 to 1: thickens lightning arcs and their glows without touching the rest of the beam. */
        public Builder power(float amount) {
            spec = spec.tune(spec.tune().power(amount));
            return this;
        }

        /** 0 to 1: a weaker copy, for things like the later jumps of a chain. */
        public Builder strength(float amount) {
            spec = spec.tune(spec.tune().strength(amount));
            return this;
        }

        /** Plays this sound with the effect instead of its own: one of Arc Effects' preset names. */
        public Builder sound(String name) {
            spec = spec.sound(name);
            return this;
        }

        /** Plays the effect without a sound. */
        public Builder silent() {
            spec = spec.sound("");
            return this;
        }

        /** In ticks. 0 lasts until {@link ArcEffects#stop}. */
        public Builder life(int ticks) {
            spec = spec.life(ticks);
            return this;
        }

        /** Modifier flags from {@link Spec}, such as {@code Spec.SPARKS}. */
        public Builder with(int mods) {
            spec = spec.with(mods);
            return this;
        }

        public Builder without(int mods) {
            spec = spec.without(mods);
            return this;
        }

        /** Sends the effect to everyone tracking its first anchor, and returns the id to stop it by. */
        public UUID play(ServerLevel level) {
            if (anchors.isEmpty()) {
                throw new IllegalStateException("An effect needs at least one anchor");
            }
            Anchor first = anchors.get(0);
            Vec3 where = first.offset();
            if (first.kind() != Anchor.Kind.POINT) {
                var entity = level.getEntity(first.entity());
                if (entity == null) {
                    throw new IllegalStateException("The effect's first anchor is an entity that is not in this level");
                }
                where = entity.position();
            }
            PlayPayload payload = message();
            if (spec.life() <= 0) {
                Lasting.start(level, payload, where);
            } else {
                BarelyCorePayloads.sendToTracking(level, BlockPos.containing(where), payload);
            }
            return payload.id();
        }

        /** The effect as a message, for callers that pick their own recipients. */
        public PlayPayload message() {
            return new PlayPayload(UUID.randomUUID(), spec, List.copyOf(anchors));
        }
    }
}
