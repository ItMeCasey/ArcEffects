package com.itmecasey.arceffects.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Beams made of fire and of water, with things that fall off them. Every falling piece is worked out from the effect's age
 * and seed, so nothing is stored between frames: each slot repeats on its own period and picks a new spot each time.
 */
final class Elements {
    private Elements() {
    }

    private static double length(List<V> path) {
        double total = 0;
        for (int i = 1; i < path.size(); i++) {
            total += path.get(i).sub(path.get(i - 1)).len();
        }
        return total;
    }

    /** The height of the first surface below a point, or far below if there is none close. */
    private static double floor(Ctx c, V from) {
        Ctx.Hit hit = c.world().clip(from, from.add(0, -24, 0));
        return hit == null ? from.y() - 24 : hit.at().y();
    }

    static void fire(Canvas g, Ctx c, List<V> path, double w, double a) {
        double time = c.time(), len = length(path);
        if (len < 1e-4) {
            return;
        }
        int color = c.color();
        int red = Colors.flameDeep(color), yellow = Colors.flameLight(color, 0xFFE060, 0.6);
        g.line(g.shade, path, t -> 0.34 * w, red, t -> a * 0.62);
        g.line(g.shade, path, t -> 0.15 * w, color, t -> a * 0.85);
        g.line(g.glow, path, t -> 0.42 * w * (0.88 + 0.12 * Math.sin(t * len * 2.1 - time * 0.7)), red, t -> a * 0.5);
        g.line(g.glow, path, t -> 0.17 * w * (0.8 + 0.2 * Math.sin(t * len * 3.3 - time * 1.05)), color, t -> a * 0.85);
        g.line(g.glow, path, t -> 0.075 * w, yellow, t -> a * 0.95);
        g.line(g.glow, path, t -> 0.03 * w, Colors.hot(yellow), t -> a);

        V dir = path.get(path.size() - 1).sub(path.get(0)).norm();
        // tongues of flame that lick up off the beam and lean the way it is flowing
        int tongues = (int) Math.min(48, 4 + len * 3);
        for (int i = 0; i < tongues; i++) {
            double clock = time / (7 + i % 5) + i * 0.618;
            long cycle = (long) Math.floor(clock);
            double p = clock - cycle;
            Random r = c.random(i * 7919L + cycle);
            V base = Paths.along(path, r.nextDouble());
            V side = dir.side().mul((r.nextDouble() - 0.5) * 0.35);
            double height = (0.22 + 0.38 * r.nextDouble()) * w * (0.35 + 0.65 * Math.sin(Math.PI * p));
            List<V> tongue = new ArrayList<>();
            for (int k = 0; k <= 7; k++) {
                double s = k / 7.0;
                tongue.add(base.add(0, height * s, 0).add(dir.mul(height * 0.55 * s * s)).add(side.mul(s + 0.3 * Math.sin(s * 5 + time * 0.5))));
            }
            double vis = a * Math.sin(Math.PI * p);
            g.line(g.shade, tongue, s -> 0.09 * w * (1 - 0.9 * s), color, s -> vis * 0.75 * (1 - s));
            g.line(g.glow, tongue, s -> 0.11 * w * (1 - 0.92 * s), red, s -> vis * 0.55 * (1 - s));
            g.line(g.glow, tongue, s -> 0.055 * w * (1 - 0.92 * s), color, s -> vis * 0.85 * (1 - s));
            g.line(g.glow, tongue, s -> 0.022 * w * (1 - 0.9 * s), yellow, s -> vis * (1 - s));
        }

        // embers: they break off, drift down, cool from yellow to red and go out
        int embers = (int) Math.min(120, 10 + len * 8);
        for (int i = 0; i < embers; i++) {
            double period = 26 + i % 23;
            double clock = c.age() / period + i * 0.754877;
            long cycle = (long) Math.floor(clock);
            double p = clock - cycle, dt = p * period;
            if (c.age() - dt < 0) {
                continue;
            }
            Random r = c.random(i * 104729L + cycle);
            V start = Paths.along(path, r.nextDouble());
            double vx = (r.nextDouble() - 0.5) * 0.05, vz = (r.nextDouble() - 0.5) * 0.05, vy = 0.015 + 0.03 * r.nextDouble();
            double sway = r.nextDouble() * 6;
            double ground = floor(c, start) + 0.03;
            V now = ember(start, vx, vy, vz, sway, dt, ground), before = ember(start, vx, vy, vz, sway, Math.max(0, dt - 1.6), ground);
            double vis = a * Math.pow(1 - p, 1.3) * (0.75 + 0.25 * Math.sin(dt * 1.3 + sway)) * Ctx.smooth(dt / 2);
            int heat = p < 0.4 ? Colors.mix(yellow, color, p / 0.4) : Colors.mix(color, red, (p - 0.4) / 0.6);
            double size = (0.028 + 0.022 * r.nextDouble()) * w * (1 - 0.55 * p);
            g.line(g.glow, List.of(now, before), s -> size * (1 - 0.7 * s), heat, s -> vis * (1 - s));
            g.orb(now, size * 4.5, heat, vis * 0.5);
            g.orb(now, size * 1.4, Colors.mix(heat, 0xFFFFFF, 0.5 * (1 - p)), vis);
        }
    }

    /** A jet that leaves the nozzle thin and white-hot, opens into rolling fire, lifts, and throws smoke off the top. */
    static void flamethrower(Canvas g, Ctx c, List<V> path, double w, double a) {
        double time = c.time(), len = length(path);
        if (len < 1e-4) {
            return;
        }
        V from = path.get(0), dir = path.get(path.size() - 1).sub(from).norm();
        V u = dir.side(), v = dir.cross(u);
        double travel = 10 + len * 1.25;
        double reach = Ctx.smooth(c.age() / (travel * 0.6));
        int color = c.color(), red = Colors.flameDeep(color), yellow = Colors.flameLight(color, 0xFFD040, 0.72);

        int puffs = (int) Math.min(260, 70 + len * 16);
        for (int i = 0; i < puffs; i++) {
            double clock = time / travel + i / (double) puffs;
            long cycle = (long) Math.floor(clock);
            double p = clock - cycle;
            if (time - p * travel < 0) {
                continue;
            }
            Random r = c.random(i * 15485863L + cycle);
            double t = 1 - Math.pow(1 - p, 1.35);
            double spread = len * (0.006 + 0.105 * Math.pow(t, 1.15)) * w;
            double ang = r.nextDouble() * 2 * Math.PI + p * (r.nextDouble() - 0.5) * 3, rad = spread * Math.sqrt(r.nextDouble());
            V at = Paths.along(path, t).add(u.mul(Math.cos(ang) * rad)).add(v.mul(Math.sin(ang) * rad))
                    .add(0, len * 0.055 * t * t, 0);
            double size = (0.07 + spread * (0.75 + 0.6 * r.nextDouble())) * (0.85 + 0.15 * w);
            double phase = r.nextDouble() * 6 + p * (r.nextBoolean() ? 5 : -5);
            double heat = p + (r.nextDouble() - 0.5) * 0.3;
            int inner = heat < 0.3 ? Colors.mix(Colors.flameWhite(color, 0xFFF6C0), yellow, Math.max(0, heat) / 0.3) : Colors.mix(yellow, color, Math.min(1, (heat - 0.3) / 0.5));
            int outer = Colors.mix(color, red, Math.min(1, Math.max(0, heat)));
            double vis = a * Ctx.smooth(p / 0.04) * Ctx.smooth((1 - p) / 0.25);
            g.puff(g.shade, at, size, inner, outer, vis * 0.82, phase);
            g.puff(g.glow, at, size * 0.62, inner, color, vis * 0.3 * (1 - 0.7 * p), phase + 1);
            if (i % 5 == 0 && p > 0.38) {
                double s = (p - 0.38) / 0.62;
                V smoke = at.add(0, size * 0.8 + len * 0.11 * s, 0);
                g.puff(g.shade, smoke, size * (0.9 + 0.8 * s), 0x2A2422, 0x14110F, a * 0.5 * Math.sin(Math.PI * s), phase + 2);
            }
        }

        List<V> jet = new ArrayList<>();
        for (int k = 0; k <= 20; k++) {
            jet.add(Paths.along(path, 0.55 * reach * k / 20));
        }
        g.line(g.glow, jet, s -> (0.07 + 0.2 * s * len * 0.1) * w, color, s -> a * 0.7 * (1 - s));
        g.line(g.glow, jet, s -> (0.04 + 0.1 * s * len * 0.1) * w, yellow, s -> a * 0.9 * (1 - s));
        g.line(g.glow, jet, s -> 0.022 * w, Colors.flameWhite(color, 0xFFFDE8), s -> a * (1 - s) * (1 - s));
    }

    private static V ember(V start, double vx, double vy, double vz, double sway, double dt, double ground) {
        double y = start.y() + vy * dt - 0.0042 * dt * dt;
        double drift = 0.05 * Math.sin(dt * 0.17 + sway);
        return new V(start.x() + vx * dt + drift, Math.max(ground, y), start.z() + vz * dt + drift * 0.6);
    }

    static void water(Canvas g, Ctx c, List<V> path, double w, double a) {
        double time = c.time(), len = length(path);
        if (len < 1e-4) {
            return;
        }
        int color = c.color();
        int pale = Colors.mix(color, 0xE8FAFF, 0.62);
        // a body with some substance, so it reads as liquid and not as light
        g.line(g.shade, path, t -> 0.135 * w * (0.88 + 0.12 * Math.sin(t * len * 2.4 - time * 0.8)), color, t -> a * 0.62);
        g.line(g.shade, path, t -> 0.07 * w, pale, t -> a * 0.45);
        g.line(g.glow, path, t -> 0.27 * w, Colors.deep(color), t -> a * 0.3);
        g.line(g.glow, path, t -> 0.1 * w, color, t -> a * 0.42);
        g.line(g.glow, path, t -> 0.025 * w, pale, t -> a * 0.55);

        // highlights running down the stream
        V dir = path.get(path.size() - 1).sub(path.get(0));
        V u = dir.side(), v = dir.norm().cross(u);
        int glints = (int) Math.min(40, 3 + len * 2.5);
        for (int i = 0; i < glints; i++) {
            Random r = c.random(i * 31L + 5);
            double head = Styles.frac(time * (0.035 + 0.02 * r.nextDouble()) / Math.max(1, len / 6) + r.nextDouble());
            double ang = r.nextDouble() * 2 * Math.PI, rad = 0.075 * w;
            V off = u.mul(Math.cos(ang) * rad).add(v.mul(Math.sin(ang) * rad));
            List<V> glint = new ArrayList<>();
            for (int k = 0; k <= 5; k++) {
                glint.add(Paths.along(path, head - 0.55 / len * k / 5).add(off));
            }
            double vis = a * Paths.pinned(head);
            g.line(g.glow, glint, s -> 0.026 * w * (1 - 0.7 * s), pale, s -> vis * 0.9 * (1 - s));
        }

        // drips: a bead swells on the underside, lets go, stretches as it falls and rings out where it lands
        int drips = (int) Math.min(90, 6 + len * 5);
        for (int i = 0; i < drips; i++) {
            double period = 34 + i % 19;
            double clock = c.age() / period + i * 0.754877;
            long cycle = (long) Math.floor(clock);
            double dt = (clock - cycle) * period;
            if (c.age() - dt < 0) {
                continue;
            }
            Random r = c.random(i * 130363L + cycle);
            V start = Paths.along(path, r.nextDouble()).add(0, -0.1 * w, 0);
            double size = (0.032 + 0.02 * r.nextDouble()) * w;
            double hang = 7;
            if (dt < hang) {
                double grow = Ctx.smooth(dt / hang);
                drop(g, start.add(0, -0.07 * grow, 0), 0.02 + 0.07 * grow, size * grow, color, pale, a);
                continue;
            }
            double ground = floor(c, start);
            double fall = dt - hang, y = start.y() - 0.07 - 0.016 * fall * fall;
            if (y > ground + 0.02) {
                drop(g, new V(start.x(), y, start.z()), Math.min(y - ground, 0.09 + 0.032 * fall), size, color, pale, a);
            } else {
                double landed = fall - Math.sqrt(Math.max(0, start.y() - 0.07 - ground) / 0.016);
                double p = landed / 9;
                if (p >= 0 && p < 1) {
                    V at = new V(start.x(), ground + 0.02, start.z());
                    g.ring(at, new V(1, 0, 0), new V(0, 0, 1), 0.04 + 0.34 * (1 - Math.pow(1 - p, 2)), 0.035, pale, a * 0.8 * (1 - p));
                    for (int k = 0; k < 4; k++) {
                        double ang = k * Math.PI / 2 + r.nextDouble(), out = 0.2 * p;
                        V bit = at.add(Math.cos(ang) * out, 0.5 * p * (1 - p), Math.sin(ang) * out);
                        g.orb(bit, size * 1.5, pale, a * (1 - p));
                    }
                }
            }
        }
    }

    private static void drop(Canvas g, V bottom, double stretch, double size, int color, int pale, double a) {
        List<V> body = List.of(bottom, bottom.add(0, stretch * 0.5, 0), bottom.add(0, stretch, 0));
        g.line(g.shade, body, s -> size * (1 - 0.75 * s), color, s -> a * 0.8 * (1 - 0.6 * s));
        g.line(g.glow, body, s -> size * (1 - 0.75 * s), color, s -> a * 0.75 * (1 - 0.7 * s));
        g.orb(bottom, size * 0.85, pale, a * 0.95);
    }
}
