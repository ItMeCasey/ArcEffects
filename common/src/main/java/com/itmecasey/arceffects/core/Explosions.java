package com.itmecasey.arceffects.core;

import java.util.List;
import java.util.Random;

/**
 * An explosion at the first anchor: a flash, a fireball that cools as it swells, thrown debris, a shockwave along the
 * ground and smoke. The "mushroom" kind lifts its fireball on a stem into a cap. The spec's radius is the fireball's size.
 */
final class Explosions {
    private Explosions() {
    }

    static Spec preset(String kind, float radius, int life) {
        return new Spec("explosion", "", kind, 0, 0xFF6A10, 1, radius, 1, 1, 0, life);
    }

    static void draw(Canvas g, Ctx c) {
        boolean mushroom = c.spec().style().equals("mushroom");
        double a = c.fade(), p = c.progress(), R = c.spec().radius();
        V at = c.a();
        int color = c.color();
        int deep = Colors.flameDeep(color), light = Colors.flameLight(color, 0xFFE060, 0.7);
        int white = Colors.flameWhite(color, 0xFFF6C8);

        double flash = Math.pow(Math.max(0, 1 - c.age() / 7), 2);
        if (flash > 0) {
            g.orb(at.add(0, R * 0.3, 0), R * 2.6, color, a * flash * 0.75);
            g.orb(at.add(0, R * 0.3, 0), R * 1.3, white, a * flash);
        }

        double burst = 1 - Math.pow(1 - Math.min(1, p / 0.28), 3);
        double cool = Math.min(1, p / (mushroom ? 0.72 : 0.55));
        double lift = mushroom ? R * 2.5 * Ctx.smooth(p / 0.6) : R * 0.75 * Ctx.smooth(p);
        V heart = at.add(0, R * 0.35 + lift, 0);

        int puffs = mushroom ? 130 : 85;
        for (int i = 0; i < puffs; i++) {
            Random r = c.random(i * 6271L + 11);
            double y = 1 - 2 * (i + 0.5) / puffs, ring = Math.sqrt(1 - y * y), ang = i * 2.399963;
            double depth = Math.cbrt(r.nextDouble());
            double reach = R * depth * (0.18 + 0.82 * burst) * (1 + 0.25 * p);
            V dir = new V(Math.cos(ang) * ring, y * (mushroom ? 0.55 : 0.85), Math.sin(ang) * ring);
            V pos = heart.add(dir.mul(reach * (mushroom ? 1.25 : 1)));
            if (pos.y() < at.y()) {
                pos = new V(pos.x(), at.y() + (at.y() - pos.y()) * 0.3, pos.z());
            }
            double heat = Math.max(0, Math.min(1, cool * (0.55 + 0.75 * depth) + (r.nextDouble() - 0.5) * 0.25));
            int inner = heat < 0.3 ? Colors.mix(white, light, heat / 0.3) : Colors.mix(light, color, Math.min(1, (heat - 0.3) / 0.45));
            int outer = Colors.mix(color, deep, heat);
            double smoky = Ctx.smooth((heat - 0.68) / 0.32);
            inner = Colors.mix(inner, 0x3A3330, smoky);
            outer = Colors.mix(outer, 0x171312, smoky);
            double size = R * (0.2 + 0.3 * burst + 0.22 * p) * (0.75 + 0.5 * r.nextDouble());
            double vis = a * (1 - Ctx.smooth((p - 0.6) / 0.4));
            double phase = r.nextDouble() * 6 + p * (r.nextBoolean() ? 4 : -4);
            g.puff(g.shade, pos, size, inner, outer, vis * (0.85 - 0.3 * smoky), phase);
            if (smoky < 0.6) {
                g.puff(g.glow, pos, size * 0.6, inner, color, vis * 0.35 * (1 - smoky / 0.6), phase + 1);
            }
        }

        if (mushroom) {
            for (int i = 0; i < 55; i++) {
                Random r = c.random(i * 911L + 5);
                double t = Styles.frac(i / 55.0 + c.time() * 0.004), ang = r.nextDouble() * 2 * Math.PI;
                double flare = 0.28 + 0.75 * Math.pow(1 - t, 4);
                double out = R * flare * Math.sqrt(r.nextDouble());
                V pos = at.add(Math.cos(ang) * out, t * (R * 0.35 + lift), Math.sin(ang) * out);
                double heat = Math.min(1, cool + 0.35 * (1 - t));
                double smoky = Ctx.smooth((heat - 0.6) / 0.4);
                int inner = Colors.mix(Colors.mix(light, color, heat), 0x3A3330, smoky);
                double vis = a * Ctx.smooth(p / 0.12) * (1 - Ctx.smooth((p - 0.7) / 0.3));
                g.puff(g.shade, pos, R * (0.28 + 0.2 * r.nextDouble()), inner, Colors.mix(deep, 0x171312, smoky), vis * 0.72, i + p * 3);
            }
        }

        // smoke that keeps rising after the fire is out
        for (int i = 0; i < 26; i++) {
            Random r = c.random(i * 4049L + 3);
            double start = 0.22 + 0.3 * r.nextDouble(), s = (p - start) / (1 - start);
            if (s <= 0 || s >= 1) {
                continue;
            }
            double ang = r.nextDouble() * 2 * Math.PI, out = R * (0.2 + 0.9 * r.nextDouble()) * (1 + 0.5 * s);
            V pos = heart.add(Math.cos(ang) * out, R * (0.2 + 0.9 * r.nextDouble() + 0.9 * s), Math.sin(ang) * out);
            g.puff(g.shade, pos, R * (0.35 + 0.45 * s), 0x342E2B, 0x141110, a * 0.55 * Math.sin(Math.PI * s), i + s * 3);
        }

        // thrown debris on ballistic arcs
        int sparks = mushroom ? 70 : 46;
        double t = c.time();
        for (int i = 0; i < sparks; i++) {
            Random r = c.random(i * 2833L + 17);
            double ang = r.nextDouble() * 2 * Math.PI, up = 0.15 + 0.85 * r.nextDouble();
            double speed = R * (0.075 + 0.085 * r.nextDouble()), side = Math.sqrt(1 - up * up);
            V v = new V(Math.cos(ang) * side * speed, up * speed, Math.sin(ang) * side * speed);
            double life = 16 + 26 * r.nextDouble();
            if (t >= life) {
                continue;
            }
            V now = fly(at, v, t, R), before = fly(at, v, Math.max(0, t - 2), R);
            double q = t / life, vis = a * Math.pow(1 - q, 1.2);
            int heat = Colors.mix(light, deep, q);
            double size = 0.025 * Math.sqrt(R) * (1 - 0.6 * q);
            g.line(g.glow, List.of(now, before), s -> size * (1 - 0.75 * s), heat, s -> vis * (1 - s));
            g.orb(now, size * 4, heat, vis * 0.55);
        }

        double wave = Math.min(1, p / 0.32);
        if (wave < 1) {
            double e = 1 - Math.pow(1 - wave, 3), fadeOut = a * Math.pow(1 - wave, 1.5);
            Ctx.Hit hit = c.world().clip(at.add(0, 0.5, 0), at.add(0, -R - 2, 0));
            V floor = (hit == null ? at : hit.at()).add(0, 0.06, 0);
            V x = new V(1, 0, 0), z = new V(0, 0, 1);
            g.ring(floor, x, z, R * 2.6 * e, R * 0.45, deep, fadeOut * 0.45);
            g.ring(floor, x, z, R * 2.6 * e, R * 0.1, light, fadeOut);
        }
    }

    private static V fly(V from, V v, double t, double R) {
        double drag = (1 - Math.exp(-0.045 * t)) / 0.045;
        double y = from.y() + v.y() * drag - 0.006 * Math.sqrt(R) * t * t;
        return new V(from.x() + v.x() * drag, Math.max(from.y() + 0.03, y), from.z() + v.z() * drag);
    }
}
