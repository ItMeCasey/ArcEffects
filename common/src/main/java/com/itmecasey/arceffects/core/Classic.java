package com.itmecasey.arceffects.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.DoubleUnaryOperator;

/**
 * The beams Arc Driller and Arc Rifle were built with, reproduced exactly: the same ribbons, waves, bolts, seeds and clocks.
 * They run on world time rather than the effect's age, and do their own fading. Every color comes from {@link Tune}.
 */
final class Classic {
    private Classic() {
    }

    static void register(Map<String, Catalog.Effect> effects, Map<String, Spec> presets) {
        effects.put("drill", Classic::drill);
        effects.put("drill_fan", Classic::fan);
        effects.put("rifle", Classic::rifle);
        effects.put("rifle_jump", Classic::jump);
        Tune drill = new Tune(0x7A1FB8, 0xFF2E5C, 0xFFC9C0, 0xFF2E5C, 0x16B8E8, 0xD8FFFF, 1, 0, 1);
        Tune rifle = new Tune(0xC25200, 0xFFA21F, 0xFFF1C2, 0xFF7A00, 0x16B8E8, 0xD8FFFF, 1, 0, 1);
        presets.put("drill", Spec.of("drill", 0xFF2E5C).life(0).tune(drill));
        presets.put("drill_fan", Spec.of("drill_fan", 0x16B8E8).life(0).tune(drill));
        presets.put("rifle", Spec.of("rifle", 0xFFA21F).life(10).tune(rifle));
        presets.put("rifle_jump", Spec.of("rifle_jump", 0x16B8E8).life(10).count(1).tune(rifle));
    }

    static boolean is(String effect) {
        return switch (effect) {
            case "drill", "drill_fan", "rifle", "rifle_jump" -> true;
            default -> false;
        };
    }

    /** 1 while a held effect runs, falling to 0 over its last ticks once it is stopped. */
    private static double held(Ctx c) {
        return Math.min(1, Math.max(0, c.left() / 6)) * c.spec().intensity();
    }

    private static void drill(Canvas g, Ctx c) {
        if (c.points().size() < 2) {
            return;
        }
        Tune k = c.spec().tune();
        V from = c.a(), to = c.b();
        double time = c.clock(), spread = k.spread(), power = k.power(), on = held(c);
        double flicker = 0.92 + 0.08 * Math.sin(time * 2.3);
        List<V> stream = stream(from, to, time, 0.0), second = stream(from, to, time, 2.4);
        ribbon(g, stream, k.halo(), t -> 0.36 * taper(t) * flicker * (1 + (spread - 1) * t), t -> on * 0.6 * pulse(t, time), 0.0);
        ribbon(g, stream, k.body(), t -> 0.13 * taper(t) * flicker * (1 + (spread - 1) * t), t -> on * 0.9 * pulse(t, time), 0.004);
        ribbon(g, stream, k.core(), t -> 0.045 * taper(t) * (1 + (spread - 1) * t), t -> on * pulse(t, time), 0.008);
        ribbon(g, second, k.second(), t -> 0.08 * taper(t) * (1 + (spread - 1) * t), t -> on * 0.6 * pulse(t, time + 5), 0.002);

        double size = Math.min(1.0, to.sub(from).len() / 3.0);
        for (int arc = 0; arc < 3; arc++) {
            double clock = time / (1.5 + arc * 0.45) + arc * 0.37;
            long strike = c.seed() + (long) Math.floor(clock) * 31 + arc * 977L;
            double strength = on * (1.0 - 0.45 * (clock - Math.floor(clock))) * (arc == 2 ? 0.55 : 1.0);
            double weight = (arc == 2 ? 0.6 : 1.0) * (1.0 + 0.8 * power);
            List<V> bolt = bolt(from, to, strike, 5, (0.26 + 0.07 * arc) * size);
            arcStreak(g, k, bolt, t -> taper(t) * weight, strength);
            Random random = new Random(strike);
            for (List<V> fork : forks(bolt, strike, arc == 2 ? 1 : 3, 0.75 * size)) {
                arcStreak(g, k, fork, t -> (1.0 - 0.85 * t) * 0.65 * weight, strength * 0.8);
            }
            if (arc < 2) {
                V knot = bolt.get(6 + random.nextInt(bolt.size() - 12));
                glow(g, knot, k.arc(), 0.14, 0.7 * strength);
                glow(g, knot, k.arcCore(), 0.045, 0.95 * strength);
            }
        }
        glow(g, to, k.halo(), 0.55 * flicker * spread, on * 0.7);
        glow(g, to, k.arc(), 0.3 * flicker * (1.0 + 0.8 * power), on * 0.75);
        glow(g, to, k.arcCore(), 0.11, on * 0.95);
        glow(g, from, k.arc(), 0.07, on * 0.8);
    }

    /** Thinner bolts from the first anchor to the others, each keeping to its own stretch of them. */
    private static void fan(Canvas g, Ctx c) {
        List<V> face = c.points().subList(1, c.points().size());
        V from = c.a();
        Tune k = c.spec().tune();
        double time = c.clock(), power = k.power(), on = held(c);
        int bolts = Math.min(face.size(), c.count(14));
        for (int i = 0; i < bolts; i++) {
            double clock = time / (1.6 + (i % 3) * 0.4) + i * 0.29;
            long strike = c.seed() + (long) Math.floor(clock) * 31 + i * 7919L;
            double strength = on * (1.0 - 0.45 * (clock - Math.floor(clock)));
            int first = i * face.size() / bolts, count = (i + 1) * face.size() / bolts - first;
            V end = face.get(first + new Random(strike).nextInt(count));
            double size = Math.min(1.0, end.sub(from).len() / 3.0);
            arcStreak(g, k, bolt(from, end, strike, 5, 0.22 * size), t -> taper(t) * (0.7 + 0.5 * power), strength * 0.85);
            glow(g, end, k.arc(), 0.2 + 0.1 * power, 0.7 * strength);
            glow(g, end, k.arcCore(), 0.06, 0.95 * strength);
        }
    }

    private static double shotFade(Ctx c) {
        return Math.pow(Math.max(0.0, 1.0 - c.age() / Math.max(1, c.spec().life())), 0.8) * c.spec().intensity();
    }

    private static void rifle(Canvas g, Ctx c) {
        if (c.points().size() < 2) {
            return;
        }
        V from = c.a(), to = c.b();
        if (to.sub(from).len() < 0.05) {
            return;
        }
        Tune k = c.spec().tune();
        double time = c.clock(), w = k.strength(), fade = shotFade(c) * (0.6 + 0.4 * w);
        double flicker = 0.92 + 0.08 * Math.sin(time * 2.3);
        List<V> main = stream(from, to, time, 0), second = stream(from, to, time, 2.4);
        ribbon(g, main, k.halo(), t -> 0.36 * w * taper(t) * flicker, t -> 0.6 * pulse(t, time) * fade, 0.0);
        ribbon(g, main, k.body(), t -> 0.13 * w * taper(t) * flicker, t -> 0.9 * pulse(t, time) * fade, 0.004);
        ribbon(g, main, k.core(), t -> 0.045 * w * taper(t), t -> fade, 0.008);
        ribbon(g, second, k.second(), t -> 0.08 * w * taper(t), t -> 0.6 * pulse(t, time + 5) * fade, 0.002);
        glow(g, to, k.halo(), 0.55 * w * flicker, 0.7 * fade);
        glow(g, to, k.body(), 0.3 * w * flicker, 0.75 * fade);
        glow(g, to, k.core(), 0.11 * w, 0.95 * fade);
        glow(g, from, k.body(), 0.07, 0.8 * fade);
    }

    /** One chain jump. The count is which jump it is, from 1, which keeps neighboring jumps from striking alike. */
    private static void jump(Canvas g, Ctx c) {
        if (c.points().size() < 2) {
            return;
        }
        V from = c.a(), to = c.b();
        double length = to.sub(from).len();
        if (length < 0.05) {
            return;
        }
        Tune k = c.spec().tune();
        int index = Math.max(1, c.spec().count());
        double time = c.clock(), fade = shotFade(c), s = k.strength(), w = 0.55 + 0.45 * s;
        double size = Math.min(1.0, length / 3.0);
        for (int arc = 0; arc < 3; arc++) {
            double clock = time / (1.5 + arc * 0.45) + arc * 0.37 + index * 0.21;
            long strike = index * 7919L + (long) Math.floor(clock) * 31 + arc * 977L;
            double strength = (1.0 - 0.45 * (clock - Math.floor(clock))) * (arc == 2 ? 0.55 : 1.0) * fade * s;
            double weight = (arc == 2 ? 0.6 : 1.0) * w;
            List<V> bolt = bolt(from, to, strike, 5, (0.26 + 0.07 * arc) * size);
            arcStreak(g, k, bolt, t -> weight, strength);
            Random random = new Random(strike);
            for (List<V> fork : forks(bolt, strike, arc == 2 ? 1 : 3, 0.75 * size)) {
                arcStreak(g, k, fork, t -> (1.0 - 0.85 * t) * 0.65 * weight, strength * 0.8);
            }
            if (arc < 2) {
                V knot = bolt.get(6 + random.nextInt(bolt.size() - 12));
                glow(g, knot, k.arc(), 0.14, 0.7 * strength);
                glow(g, knot, k.arcCore(), 0.045, 0.95 * strength);
            }
        }
        glow(g, to, k.arc(), 0.3 * w, 0.75 * fade * s);
        glow(g, to, k.arcCore(), 0.1, 0.95 * fade * s);
    }

    private static void arcStreak(Canvas g, Tune k, List<V> path, DoubleUnaryOperator width, double strength) {
        streak(g, path, k.arc(), t -> 0.05 * width.applyAsDouble(t), 0.55 * strength, 0.006);
        streak(g, path, k.arcCore(), t -> 0.012 * width.applyAsDouble(t), strength, 0.012);
    }

    private static double taper(double t) {
        return Math.min(1.0, 0.2 + t * 2.2);
    }

    private static double pulse(double t, double time) {
        return 0.8 + 0.2 * Math.sin(t * 22.0 + time * 0.9);
    }

    // ---- shapes

    private static V[] frame(V from, V to) {
        V axis = to.sub(from).norm();
        V side = axis.cross(Math.abs(axis.y()) > 0.95 ? new V(1, 0, 0) : V.UP).norm();
        return new V[] {side, side.cross(axis).norm()};
    }

    static List<V> stream(V from, V to, double time, double phase) {
        List<V> points = new ArrayList<>(41);
        for (int i = 0; i <= 40; i++) {
            points.add(wave(from, to, i / 40.0, time, phase));
        }
        return points;
    }

    static V wave(V from, V to, double t, double time, double phase) {
        V[] frame = frame(from, to);
        double angle = t * to.sub(from).len() * 0.42 * Math.PI * 2.0 + time * 0.55 + phase;
        double edge = Math.min(t, 1.0 - t) / 0.2;
        double envelope = edge >= 1.0 ? 1.0 : edge <= 0.0 ? 0.0 : edge * edge * (3.0 - 2.0 * edge);
        double reach = 0.16 * envelope;
        return from.lerp(to, t).add(frame[0].mul(Math.sin(angle) * reach)).add(frame[1].mul(Math.sin(angle * 0.63 + 1.7) * reach * 0.6));
    }

    private static List<V> bolt(V from, V to, long seed, int generations, double spread) {
        Random random = new Random(seed);
        V[] frame = frame(from, to);
        List<V> points = new ArrayList<>(List.of(from, to));
        double offset = spread;
        for (int gen = 0; gen < generations; gen++) {
            List<V> next = new ArrayList<>(points.size() * 2);
            for (int i = 0; i < points.size() - 1; i++) {
                V a = points.get(i), b = points.get(i + 1);
                next.add(a);
                next.add(a.lerp(b, 0.5).add(frame[0].mul((random.nextDouble() * 2.0 - 1.0) * offset))
                        .add(frame[1].mul((random.nextDouble() * 2.0 - 1.0) * offset)));
            }
            next.add(points.get(points.size() - 1));
            points = next;
            offset *= 0.62;
        }
        return points;
    }

    private static List<List<V>> forks(List<V> main, long seed, int count, double reach) {
        Random random = new Random(seed * 31 + 7);
        V first = main.get(0), last = main.get(main.size() - 1), axis = last.sub(first).norm();
        V[] frame = frame(first, last);
        List<List<V>> forks = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            V start = main.get(2 + random.nextInt(main.size() - 4));
            double angle = random.nextDouble() * Math.PI * 2.0, length = reach * (0.5 + random.nextDouble() * 0.5);
            V end = start.add(axis.mul(length * 0.8)).add(frame[0].mul(Math.cos(angle) * length * 0.6)).add(frame[1].mul(Math.sin(angle) * length * 0.6));
            forks.add(bolt(start, end, seed + i * 7919L, 3, length * 0.22));
        }
        return forks;
    }

    // ---- quads, relative to the camera

    private static void ribbon(Canvas g, List<V> path, int rgb, DoubleUnaryOperator width, DoubleUnaryOperator alpha, double toward) {
        int count = path.size();
        V[] center = new V[count], side = new V[count];
        for (int i = 0; i < count; i++) {
            V point = path.get(i).sub(g.camera());
            V along = path.get(Math.min(i + 1, count - 1)).sub(path.get(Math.max(i - 1, 0)));
            center[i] = point.sub(point.norm().mul(toward));
            side[i] = along.cross(point).norm();
        }
        for (int i = 0; i < count - 1; i++) {
            double t0 = i / (double) (count - 1), t1 = (i + 1) / (double) (count - 1);
            V s0 = side[i].mul(width.applyAsDouble(t0)), s1 = side[i + 1].mul(width.applyAsDouble(t1));
            double a0 = alpha.applyAsDouble(t0), a1 = alpha.applyAsDouble(t1);
            g.local(center[i].sub(s0), 0, center[i], a0, center[i + 1], a1, center[i + 1].sub(s1), 0, rgb);
            g.local(center[i], a0, center[i].add(s0), 0, center[i + 1].add(s1), 0, center[i + 1], a1, rgb);
        }
    }

    private static void streak(Canvas g, List<V> path, int rgb, DoubleUnaryOperator width, double alpha, double toward) {
        int count = path.size();
        for (int i = 0; i < count - 1; i++) {
            V a = path.get(i).sub(g.camera()), b = path.get(i + 1).sub(g.camera());
            a = a.sub(a.norm().mul(toward));
            b = b.sub(b.norm().mul(toward));
            double w0 = width.applyAsDouble(i / (double) (count - 1)), w1 = width.applyAsDouble((i + 1) / (double) (count - 1));
            V along = b.sub(a).norm(), side = along.cross(a.lerp(b, 0.5)).norm();
            a = a.sub(along.mul(w0 * 0.35));
            b = b.add(along.mul(w1 * 0.35));
            V s0 = side.mul(w0), s1 = side.mul(w1);
            g.local(a.sub(s0), 0, a, alpha, b, alpha, b.sub(s1), 0, rgb);
            g.local(a, alpha, a.add(s0), 0, b.add(s1), 0, b, alpha, rgb);
        }
    }

    private static void glow(Canvas g, V world, int rgb, double radius, double alpha) {
        V at = world.sub(g.camera());
        V toCamera = at.mul(-1).norm();
        V right = toCamera.cross(Math.abs(toCamera.y()) > 0.95 ? new V(1, 0, 0) : V.UP).norm().mul(radius);
        V up = right.cross(toCamera);
        V middle = at.add(toCamera.mul(0.02));
        for (int i = 0; i < 16; i += 2) {
            g.local(middle, alpha, rim(middle, right, up, i), 0, rim(middle, right, up, i + 1), 0, rim(middle, right, up, i + 2), 0, rgb);
        }
    }

    private static V rim(V middle, V right, V up, int i) {
        double angle = i * Math.PI * 2.0 / 16;
        return middle.add(right.mul(Math.cos(angle))).add(up.mul(Math.sin(angle)));
    }
}
