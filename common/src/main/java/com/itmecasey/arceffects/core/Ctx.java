package com.itmecasey.arceffects.core;

import java.util.List;
import java.util.Random;

/**
 * One effect at one moment. {@code points} are its resolved anchors: beams use first and last (and all of them for chains
 * and webs), box effects use first and last as opposite corners, area effects use the first as the center and the second,
 * if there is one, as a point along the surface normal.
 *
 * @param age ticks since the effect began, with the partial tick
 * @param left ticks until it ends, or a large number if it lasts until stopped
 */
public record Ctx(Spec spec, List<V> points, double age, double left, long seed, World world, double clock) {
    /** For callers with no world clock: the clock is the age. */
    public Ctx(Spec spec, List<V> points, double age, double left, long seed, World world) {
        this(spec, points, age, left, seed, world, age);
    }

    /** What an effect may ask about the blocks around it. */
    public interface World {
        /** The first block surface between the two points, or null. */
        Hit clip(V from, V to);

        World EMPTY = (from, to) -> null;
    }

    public record Hit(V at, V normal) {
    }

    public V a() {
        return points.get(0);
    }

    public V b() {
        return points.get(points.size() - 1);
    }

    public int color() {
        return spec.color();
    }

    public double time() {
        return age * spec.speed();
    }

    /** 0 to 1 over the effect's life; an effect that lasts until stopped stays at 0.5. */
    public double progress() {
        return spec.life() <= 0 ? 0.5 : Math.min(1, age / spec.life());
    }

    /** The fade every effect gets: in over 2 ticks, out over its last third (at most 8 ticks). */
    public double fade() {
        double out = spec.life() <= 0 ? 6 : Math.min(8, spec.life() / 3.0);
        double f = smooth(age / 2) * smooth(left / out) * spec.intensity();
        if (spec.has(Spec.FLICKER)) {
            f *= 0.82 + 0.18 * Math.sin(age * 2.3) * Math.sin(age * 0.71);
        }
        return f;
    }

    public int count(int fallback) {
        return spec.count() > 0 ? Math.min(spec.count(), 64) : fallback;
    }

    public Random random(long salt) {
        return new Random(seed * 0x9E3779B97F4A7C15L + salt * 0xC2B2AE3D27D4EB4FL);
    }

    public static double smooth(double t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }
}
