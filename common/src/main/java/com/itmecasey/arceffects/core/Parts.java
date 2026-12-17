package com.itmecasey.arceffects.core;

import java.util.List;
import java.util.Map;
import java.util.Random;

/** The raw parts effect authors build their own looks from: puffs, sparks, a ring, an orb, and a light with no shape. */
final class Parts {
    private Parts() {
    }

    static void register(Map<String, Catalog.Effect> out) {
        out.put("part_puffs", Parts::puffs);
        out.put("part_sparks", Parts::sparks);
        out.put("part_ring", Parts::ring);
        out.put("part_orb", Parts::orb);
        // nothing to draw: the light it throws is the whole part
        out.put("part_light", (g, c) -> { });
    }

    private static void puffs(Canvas g, Ctx c) {
        double radius = c.spec().radius(), rise = c.spec().tune().power(), a = c.fade();
        int outer = c.spec().tune().halo() >= 0 ? c.spec().tune().halo() : Colors.mix(c.color(), 0x000000, 0.45);
        int n = c.count(14);
        boolean endless = c.spec().life() <= 0;
        for (int i = 0; i < n; i++) {
            Random r = c.random(i + 11);
            double t = endless ? Styles.frac(c.time() / 60 + i / (double) n) : Math.min(1, c.progress() * c.spec().speed());
            double e = 1 - Math.pow(1 - t, 2.5);
            V dir = new V(r.nextDouble() * 2 - 1, r.nextDouble() * 1.2 - 0.2, r.nextDouble() * 2 - 1).norm();
            V at = c.a().add(dir.mul(radius * e * (0.35 + 0.65 * r.nextDouble()))).add(0, rise * radius * 2 * t, 0);
            double size = c.spec().width() * radius * (0.28 + 0.3 * r.nextDouble()) * (0.45 + 0.75 * e);
            double alpha = a * 0.8 * Ctx.smooth(t * 6) * (1 - t * t);
            g.puff(g.shade, at, size, c.color(), outer, alpha, r.nextDouble() * 20 + c.time() * 0.02);
        }
    }

    private static void sparks(Canvas g, Ctx c) {
        double radius = c.spec().radius(), drop = c.spec().tune().power() * radius * 1.6, a = c.fade();
        boolean endless = c.spec().life() <= 0;
        int n = c.count(24);
        for (int i = 0; i < n; i++) {
            double clock = c.time() / 24 + i / (double) n;
            double t = endless ? Styles.frac(clock) : Math.min(1, c.progress() * c.spec().speed());
            Random r = c.random(i * 131L + (endless ? (long) Math.floor(clock) : 0));
            V dir = new V(r.nextDouble() * 2 - 1, r.nextDouble() * 1.6 - 0.3, r.nextDouble() * 2 - 1).norm()
                    .mul(radius * (0.45 + 0.55 * r.nextDouble()));
            V head = flight(c.a(), dir, t, drop), tail = flight(c.a(), dir, Math.max(0, t - 0.09), drop);
            g.stroke(List.of(tail, head), c.color(), u -> 0.028 * c.spec().width() * (0.2 + 0.8 * u), u -> a * (1 - t) * u);
        }
        if (!endless) {
            g.spark(c.a(), radius * 0.45, c.color(), a * Math.pow(1 - c.progress(), 3));
        }
    }

    private static V flight(V from, V dir, double t, double drop) {
        double e = 1 - (1 - t) * (1 - t);
        return from.add(dir.mul(e)).add(0, -drop * t * t, 0);
    }

    private static void ring(Canvas g, Ctx c) {
        V n = c.points().size() > 1 ? c.b().sub(c.a()).norm() : V.UP;
        V u = n.side(), v = n.cross(u), at = c.a().add(n.mul(0.06));
        double r = c.spec().radius(), w = c.spec().width(), a = c.fade();
        if (c.spec().style().equals("static")) {
            a *= 0.85 + 0.15 * Math.sin(c.time() * 0.3);
        } else {
            double p = c.spec().life() <= 0 ? Styles.frac(c.time() / 40) : Math.min(1, c.progress() * c.spec().speed());
            r *= 1 - Math.pow(1 - p, 3);
            a *= 1 - p;
        }
        g.ring(at, u, v, r, 0.42 * w, Colors.deep(c.color()), a * 0.45);
        g.ring(at, u, v, r, 0.19 * w, c.color(), a * 0.85);
        g.ring(at, u, v, r, 0.06 * w, Colors.hot(c.color()), a);
    }

    private static void orb(Canvas g, Ctx c) {
        double breathe = 0.93 + 0.07 * Math.sin(c.time() * 0.35);
        g.spark(c.a(), c.spec().radius() * breathe, c.color(), c.fade());
    }
}
