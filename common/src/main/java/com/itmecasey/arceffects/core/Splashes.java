package com.itmecasey.arceffects.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** A water explosion at the first anchor: a geyser that climbs and collapses, a crown, droplets, ripples and mist. */
final class Splashes {
    private Splashes() {
    }

    static Spec preset(float radius, int life) {
        return new Spec("water_explosion", "", "", 0, 0x2F8FFF, 1, radius, 1, 1, 0, life);
    }

    static void draw(Canvas g, Ctx c) {
        double a = c.fade(), p = c.progress(), R = c.spec().radius(), t = c.time();
        V at = c.a();
        int color = c.color();
        int pale = Colors.mix(color, 0xF0FBFF, 0.68), foam = Colors.mix(color, 0xFFFFFF, 0.88);

        double flash = Math.pow(Math.max(0, 1 - c.age() / 6), 2);
        if (flash > 0) {
            g.orb(at.add(0, R * 0.3, 0), R * 1.8, pale, a * flash * 0.8);
        }

        // the geyser: shoots up fast, hangs, falls back
        double rise = Math.sin(Math.PI * Math.min(1, Math.pow(p / 0.82, 0.6)));
        for (int i = 0; i < 90; i++) {
            Random r = c.random(i * 5113L + 1);
            double h = Math.pow(r.nextDouble(), 0.8), ang = r.nextDouble() * 2 * Math.PI;
            double out = R * (0.14 + 0.3 * Math.pow(1 - h, 3) + 0.28 * Math.pow(h, 3)) * Math.sqrt(r.nextDouble()) * (1 + 0.7 * p);
            V pos = at.add(Math.cos(ang) * out, R * 2.7 * rise * h, Math.sin(ang) * out);
            double size = R * (0.13 + 0.16 * r.nextDouble()) * (0.8 + 0.8 * h);
            double vis = a * Math.min(1, rise * 3) * (1 - Ctx.smooth((p - 0.6) / 0.3));
            int inner = Colors.mix(pale, foam, r.nextDouble());
            g.puff(g.shade, pos, size, inner, color, vis * 0.66, r.nextDouble() * 6 + p * 4);
            if (i % 3 == 0) {
                g.puff(g.glow, pos, size * 0.55, pale, color, vis * 0.2, i + p * 3);
            }
        }

        // the crown: sheets of water thrown outward in a ring
        double open = Math.min(1, p / 0.5);
        int spikes = 16;
        for (int i = 0; i < spikes; i++) {
            Random r = c.random(i * 1871L + 9);
            double ang = 2 * Math.PI * (i + 0.5 * r.nextDouble()) / spikes, reach = R * (1 + 0.5 * r.nextDouble());
            List<V> jet = new ArrayList<>();
            for (int k = 0; k <= 10; k++) {
                double s = Math.max(0, open - 0.38 * k / 10);
                double out = R * 0.3 + reach * 1.5 * s;
                jet.add(at.add(Math.cos(ang) * out, reach * 3.4 * s * (1 - s) + 0.03, Math.sin(ang) * out));
            }
            double vis = a * (1 - Ctx.smooth((open - 0.7) / 0.3)) * Ctx.smooth(open * 8);
            g.line(g.shade, jet, s -> R * 0.1 * (1 - 0.8 * s), pale, s -> vis * 0.75 * (1 - s));
            g.line(g.glow, jet, s -> R * 0.13 * (1 - 0.8 * s), color, s -> vis * 0.4 * (1 - s));
        }

        // droplets on ballistic arcs
        for (int i = 0; i < 90; i++) {
            Random r = c.random(i * 3319L + 23);
            double ang = r.nextDouble() * 2 * Math.PI, up = 0.45 + 0.55 * r.nextDouble();
            double speed = Math.sqrt(R) * (0.14 + 0.19 * r.nextDouble()), side = Math.sqrt(1 - up * up);
            V v = new V(Math.cos(ang) * side * speed, up * speed, Math.sin(ang) * side * speed);
            V now = fall(at, v, t), before = fall(at, v, Math.max(0, t - 1.5));
            if (t > 2 && now.y() <= at.y() + 0.001) {
                continue;
            }
            double vis = a * (1 - Ctx.smooth((p - 0.75) / 0.25));
            double size = (0.03 + 0.03 * r.nextDouble()) * Math.sqrt(R);
            g.line(g.shade, List.of(now, before), s -> size * (1 - 0.7 * s), color, s -> vis * 0.85 * (1 - s));
            g.line(g.glow, List.of(now, before), s -> size * (1 - 0.7 * s), pale, s -> vis * 0.7 * (1 - s));
            g.orb(now, size * 1.3, foam, vis * 0.9);
        }

        // ripples, one after another
        Ctx.Hit hit = c.world().clip(at.add(0, 0.5, 0), at.add(0, -R - 2, 0));
        V floor = (hit == null ? at : hit.at()).add(0, 0.04, 0);
        V x = new V(1, 0, 0), z = new V(0, 0, 1);
        for (int i = 0; i < 4; i++) {
            double s = (p - i * 0.13) / 0.6;
            if (s <= 0 || s >= 1) {
                continue;
            }
            double e = 1 - Math.pow(1 - s, 2), vis = a * Math.pow(1 - s, 1.4);
            g.ring(floor, x, z, R * 2.9 * e, R * 0.24, color, vis * 0.35);
            g.ring(floor, x, z, R * 2.9 * e, R * 0.07, foam, vis * 0.9);
        }

        // mist left hanging
        for (int i = 0; i < 22; i++) {
            Random r = c.random(i * 757L + 31);
            double start = 0.2 + 0.25 * r.nextDouble(), s = (p - start) / (1 - start);
            if (s <= 0 || s >= 1) {
                continue;
            }
            double ang = r.nextDouble() * 2 * Math.PI, out = R * (0.3 + 1.3 * r.nextDouble()) * (1 + 0.5 * s);
            V pos = at.add(Math.cos(ang) * out, R * (0.3 + 1.2 * r.nextDouble() + 0.4 * s), Math.sin(ang) * out);
            g.puff(g.shade, pos, R * (0.4 + 0.5 * s), foam, pale, a * 0.26 * Math.sin(Math.PI * s), i + s * 2);
        }
    }

    private static V fall(V from, V v, double t) {
        return new V(from.x() + v.x() * t, Math.max(from.y(), from.y() + v.y() * t - 0.011 * t * t), from.z() + v.z() * t);
    }
}
