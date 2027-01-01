package com.itmecasey.arceffects.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Effects on a thing. The first and last anchors are opposite corners of its box. */
final class Attached {
    private Attached() {
    }

    static void register(Map<String, Catalog.Effect> out) {
        out.put("crackle", Attached::crackle);
        out.put("outline_arcs", Attached::outline);
        out.put("outline_storm", Attached::outlineStorm);
        out.put("outline_scan", Attached::outlineScan);
        out.put("outline_pulse", Attached::outlinePulse);
        out.put("outline_glitch", Attached::outlineGlitch);
        out.put("charge_up", Attached::chargeUp);
        out.put("orbit", Attached::orbit);
        out.put("dissolve", (g, c) -> voxels(g, c, false));
        out.put("materialize", (g, c) -> voxels(g, c, true));
    }

    private static V lo(Ctx c) {
        return new V(Math.min(c.a().x(), c.b().x()), Math.min(c.a().y(), c.b().y()), Math.min(c.a().z(), c.b().z()));
    }

    private static V hi(Ctx c) {
        return new V(Math.max(c.a().x(), c.b().x()), Math.max(c.a().y(), c.b().y()), Math.max(c.a().z(), c.b().z()));
    }

    /** Short arcs that jump between points on the surface of the box. */
    private static void crackle(Canvas g, Ctx c) {
        double a = c.fade();
        V lo = lo(c), size = hi(c).sub(lo);
        int n = c.count(5);
        for (int i = 0; i < n; i++) {
            double clock = c.time() / 2.8 + i / (double) n;
            Random r = c.random(i * 1009L + (long) Math.floor(clock));
            double life = Styles.frac(clock), vis = a * Math.sin(Math.PI * Math.min(1, life * 1.15));
            V p = surface(lo, size, r), q = surface(lo, size, r);
            V out = p.lerp(q, 0.5).sub(lo.add(size.mul(0.5))).norm().mul(0.22);
            List<V> path = new ArrayList<>(Paths.jag(p, p.lerp(q, 0.5).add(out), 0.09, 3, r));
            List<V> rest = Paths.jag(p.lerp(q, 0.5).add(out), q, 0.09, 3, r);
            path.addAll(rest.subList(1, rest.size()));
            g.stroke(path, c.color(), t -> 0.022 * c.spec().width(), t -> vis);
            g.spark(p, 0.13, c.color(), vis);
            g.spark(q, 0.13, c.color(), vis);
        }
    }

    private static V surface(V lo, V size, Random r) {
        double x = r.nextDouble(), y = r.nextDouble(), z = r.nextDouble();
        switch (r.nextInt(3)) {
            case 0 -> x = r.nextBoolean() ? 0 : 1;
            case 1 -> y = r.nextBoolean() ? 0 : 1;
            default -> z = r.nextBoolean() ? 0 : 1;
        }
        return lo.add(x * size.x(), y * size.y(), z * size.z());
    }

    private static V[] corners(V lo, V hi) {
        V[] k = new V[8];
        for (int i = 0; i < 8; i++) {
            k[i] = new V((i & 1) == 0 ? lo.x() : hi.x(), (i & 2) == 0 ? lo.y() : hi.y(), (i & 4) == 0 ? lo.z() : hi.z());
        }
        return k;
    }

    /** The box's twelve edges, faintly lit, with bright runs of current traveling along them. */
    private static void outline(Canvas g, Ctx c) {
        double a = c.fade();
        V lo = lo(c).add(-0.02, -0.02, -0.02), hi = hi(c).add(0.02, 0.02, 0.02);
        V[] k = corners(lo, hi);
        int e = 0;
        for (int i = 0; i < 8; i++) {
            for (int bit = 1; bit < 8; bit <<= 1) {
                if ((i & bit) != 0) {
                    continue;
                }
                V p = k[i], q = k[i | bit];
                g.stroke(Paths.line(p, q, 6), c.color(), t -> 0.012 * c.spec().width(), t -> a * 0.32);
                double clock = c.time() * 0.035 + e * 0.29, head = Styles.frac(clock) * 1.5 - 0.25;
                List<V> run = new ArrayList<>();
                for (int s = 0; s <= 8; s++) {
                    run.add(p.lerp(q, Math.max(0, Math.min(1, head - 0.25 + 0.5 * s / 8))));
                }
                g.stroke(run, c.color(), t -> 0.028 * c.spec().width() * Math.sin(Math.PI * t), t -> a * Math.sin(Math.PI * t));
                e++;
            }
        }
    }

    /** Jagged snapping lightning bolts arcing along all twelve edges of the box with crackling corner sparks. */
    private static void outlineStorm(Canvas g, Ctx c) {
        double a = c.fade(), w = c.spec().width();
        V lo = lo(c).add(-0.025, -0.025, -0.025), hi = hi(c).add(0.025, 0.025, 0.025);
        V[] k = corners(lo, hi);
        int e = 0;
        for (int i = 0; i < 8; i++) {
            double flare = 0.45 + 0.55 * Math.sin(c.time() * 0.38 + i * 1.73);
            g.spark(k[i], 0.14 * w * (0.7 + 0.5 * flare), c.color(), a * (0.4 + 0.6 * flare));
            for (int bit = 1; bit < 8; bit <<= 1) {
                if ((i & bit) != 0) {
                    continue;
                }
                V p = k[i], q = k[i | bit];
                double len = q.sub(p).len();
                double clock = c.time() / 2.2 + e * 0.41;
                Random r = c.random(e * 977L + (long) Math.floor(clock));
                double surge = 1 - 0.42 * Styles.frac(clock);
                double jag = Math.min(0.095, len * 0.14);
                List<V> bolt = Paths.jag(p, q, jag, 3, r);
                g.stroke(bolt, c.color(), t -> 0.024 * w * (0.75 + 0.45 * Math.sin(Math.PI * t)), t -> a * surge);
                if (r.nextDouble() < 0.45) {
                    List<V> branch = Paths.jag(p, q, jag * 1.45, 2, r);
                    g.stroke(branch, Colors.hot(c.color()), t -> 0.011 * w, t -> a * surge * 0.65);
                }
                e++;
            }
        }
    }

    /** Tactical corner brackets framing the box while a horizontal laser scan-plane sweeps smoothly up and down. */
    private static void outlineScan(Canvas g, Ctx c) {
        double a = c.fade(), w = c.spec().width();
        V lo = lo(c).add(-0.024, -0.024, -0.024), hi = hi(c).add(0.024, 0.024, 0.024);
        V span = hi.sub(lo);
        V[] k = corners(lo, hi);
        for (int i = 0; i < 8; i++) {
            V corner = k[i];
            g.spark(corner, 0.095 * w, Colors.hot(c.color()), a * 0.8);
            for (int bit = 1; bit < 8; bit <<= 1) {
                V neighbor = k[i ^ bit];
                V tip = corner.lerp(neighbor, 0.24);
                g.stroke(Paths.line(corner, tip, 2), c.color(), t -> 0.026 * w * (1 - 0.65 * t), t -> a * (0.95 - 0.4 * t));
            }
        }
        double wave = 0.5 - 0.5 * Math.cos(c.time() * 0.085);
        double dir = Math.sin(c.time() * 0.085);
        double y = lo.y() + wave * span.y();
        V p0 = new V(lo.x(), y, lo.z()), p1 = new V(hi.x(), y, lo.z());
        V p2 = new V(hi.x(), y, hi.z()), p3 = new V(lo.x(), y, hi.z());
        g.stroke(List.of(p0, p1, p2, p3, p0), c.color(), t -> 0.03 * w, t -> a * 0.95);
        g.stroke(List.of(p0, p1, p2, p3, p0), Colors.hot(c.color()), t -> 0.012 * w, t -> a);
        g.face(p0, p1, p2, p3, c.color(), a * 0.16, a * 0.16, a * 0.16, a * 0.16);
        double trailY = Math.max(lo.y(), Math.min(hi.y(), y - Math.signum(dir == 0 ? 1 : dir) * span.y() * 0.22));
        for (V base : List.of(p0, p1, p2, p3)) {
            V tail = new V(base.x(), trailY, base.z());
            g.stroke(Paths.line(base, tail, 2), c.color(), t -> 0.02 * w * (1 - 0.7 * t), t -> a * 0.65 * (1 - t));
        }
    }

    /** Double-layered neon wireframe with rhythmic harmonic breathing and synchronized corner flares. */
    private static void outlinePulse(Canvas g, Ctx c) {
        double a = c.fade(), w = c.spec().width();
        double beat = 0.5 + 0.5 * Math.sin(c.time() * 0.12), swell = Math.pow(beat, 2.2);
        double padIn = 0.018, padOut = 0.022 + 0.026 * swell;
        V[] inner = corners(lo(c).add(-padIn, -padIn, -padIn), hi(c).add(padIn, padIn, padIn));
        V[] outer = corners(lo(c).add(-padOut, -padOut, -padOut), hi(c).add(padOut, padOut, padOut));
        int deep = Colors.deep(c.color()), hot = Colors.hot(c.color());
        for (int i = 0; i < 8; i++) {
            g.spark(outer[i], (0.11 + 0.14 * swell) * w, c.color(), a * (0.35 + 0.65 * swell));
            for (int bit = 1; bit < 8; bit <<= 1) {
                if ((i & bit) != 0) {
                    continue;
                }
                g.stroke(Paths.line(outer[i], outer[i | bit], 4), deep,
                        t -> 0.042 * w * (0.75 + 0.55 * swell), t -> a * (0.28 + 0.36 * beat));
                g.stroke(Paths.line(inner[i], inner[i | bit], 4), c.color(),
                        t -> 0.022 * w * (0.85 + 0.3 * beat), t -> a * (0.55 + 0.45 * beat));
                g.stroke(Paths.line(inner[i], inner[i | bit], 2), hot,
                        t -> 0.009 * w, t -> a * (0.45 + 0.55 * swell));
            }
        }
    }

    /** Segmented digital wireframe that quantizes time, drops segments, and jitters displaced glitch echoes outward. */
    private static void outlineGlitch(Canvas g, Ctx c) {
        double a = c.fade(), w = c.spec().width();
        V lo = lo(c).add(-0.022, -0.022, -0.022), hi = hi(c).add(0.022, 0.022, 0.022);
        V center = lo.lerp(hi, 0.5);
        V[] k = corners(lo, hi);
        long step = (long) Math.floor(c.time() / 2.2);
        int hot = Colors.hot(c.color()), shift = Colors.mix(c.color(), 0x38FFF8, 0.55);
        int e = 0;
        for (int i = 0; i < 8; i++) {
            for (int bit = 1; bit < 8; bit <<= 1) {
                if ((i & bit) != 0) {
                    continue;
                }
                V p = k[i], q = k[i | bit];
                V out = p.lerp(q, 0.5).sub(center).norm();
                for (int seg = 0; seg < 3; seg++) {
                    Random r = c.random(step * 173L + e * 31L + seg * 7L);
                    double roll = r.nextDouble();
                    if (roll < 0.14) {
                        continue;
                    }
                    V s0 = p.lerp(q, seg / 3.0), s1 = p.lerp(q, (seg + 0.86) / 3.0);
                    if (roll < 0.76) {
                        double vis = roll < 0.42 ? 0.36 : 0.88;
                        g.stroke(List.of(s0, s1), c.color(), t -> 0.018 * w, t -> a * vis);
                    } else {
                        double jump = 0.045 + 0.075 * r.nextDouble();
                        V off = out.mul(jump).add((r.nextDouble() - 0.5) * 0.05, 0, (r.nextDouble() - 0.5) * 0.05);
                        g.stroke(List.of(s0, s1), c.color(), t -> 0.013 * w, t -> a * 0.35);
                        g.stroke(List.of(s0.add(off), s1.add(off)), shift, t -> 0.026 * w, t -> a * 0.92);
                        g.stroke(List.of(s0.add(off), s1.add(off)), hot, t -> 0.01 * w, t -> a);
                    }
                }
                e++;
            }
        }
        Random barRng = c.random(step * 991L + 5L);
        if (barRng.nextDouble() < 0.65) {
            double y = lo.y() + barRng.nextDouble() * (hi.y() - lo.y());
            double xOff = (barRng.nextDouble() - 0.5) * 0.12;
            V b0 = new V(lo.x() + xOff, y, barRng.nextBoolean() ? lo.z() : hi.z());
            V b1 = new V(hi.x() + xOff, y, b0.z());
            g.stroke(List.of(b0, b1), shift, t -> 0.028 * w, t -> a * 0.85);
        }
    }

    /** Lights falling into a point that swells as it charges. The first anchor is the point. */
    private static void chargeUp(Canvas g, Ctx c) {
        double a = c.fade(), p = c.progress(), R = c.spec().radius();
        int n = c.count(22);
        Random r = c.random(3);
        for (int i = 0; i < n; i++) {
            double y = r.nextDouble() * 2 - 1, ang = r.nextDouble() * 2 * Math.PI, ring = Math.sqrt(1 - y * y);
            V dir = new V(Math.cos(ang) * ring, y, Math.sin(ang) * ring);
            double t = Styles.frac(c.time() * (0.035 + 0.02 * r.nextDouble()) + r.nextDouble());
            double d = R * (1 - t * t), tail = R * (1 - Math.pow(Math.max(0, t - 0.13), 2));
            double vis = a * Ctx.smooth(t * 5) * (0.35 + 0.65 * p);
            g.stroke(Paths.line(c.a().add(dir.mul(d)), c.a().add(dir.mul(tail)), 4), c.color(), u -> 0.022 * (1 - 0.85 * u), u -> vis * (1 - u));
        }
        g.spark(c.a(), (0.18 + 0.55 * p) * (0.95 + 0.05 * Math.sin(c.time() * (0.6 + p))), c.color(), a * (0.45 + 0.55 * p));
    }

    /** Orbs circling the box on tilted paths, each with a tail. */
    private static void orbit(Canvas g, Ctx c) {
        double a = c.fade(), R = c.spec().radius();
        V center = lo(c).lerp(hi(c), 0.5);
        int n = c.count(3);
        for (int i = 0; i < n; i++) {
            double tilt = -0.55 + 1.1 * (n == 1 ? 0.5 : i / (double) (n - 1));
            List<V> tail = new ArrayList<>();
            for (int k = 0; k <= 28; k++) {
                double ang = c.time() * 0.09 + i * 2 * Math.PI / n - k * 0.065;
                double x = Math.cos(ang) * R, z = Math.sin(ang) * R;
                tail.add(center.add(x, x * Math.sin(tilt), z));
            }
            g.stroke(tail, c.color(), t -> 0.05 * c.spec().width() * (1 - 0.9 * t), t -> a * Math.pow(1 - t, 1.4));
            g.spark(tail.get(0), 0.28, c.color(), a);
        }
    }

    /** The box turning into glowing voxels from the top down, or the reverse. */
    private static void voxels(Canvas g, Ctx c, boolean in) {
        double a = c.fade(), p = c.progress();
        V lo = lo(c), size = hi(c).sub(lo);
        int n = 6;
        Random r = c.random(4);
        for (int x = 0; x < n; x++) {
            for (int y = 0; y < n; y++) {
                for (int z = 0; z < n; z++) {
                    double jitter = r.nextDouble(), dx = r.nextDouble() - 0.5, dz = r.nextDouble() - 0.5;
                    double order = 0.6 * (1 - (y + 0.5) / n) + 0.15 * jitter;
                    if (in) {
                        order = 0.6 * ((y + 0.5) / n) + 0.15 * jitter;
                    }
                    double t = (p - order) / 0.25;
                    if (t <= 0 || t >= 1 || jitter > 0.55) {
                        continue;
                    }
                    double away = in ? Math.pow(1 - t, 2) : t * t;
                    V at = lo.add((x + 0.5) / n * size.x() + dx * away, (y + 0.5) / n * size.y() + away * 1.3, (z + 0.5) / n * size.z() + dz * away);
                    double s = 0.055 * (1 - 0.6 * away), vis = a * Math.sin(Math.PI * t);
                    cube(g, at, s, c.color(), vis * 0.75);
                    g.orb(at, s * 3.2, Colors.deep(c.color()), vis * 0.4);
                }
            }
        }
        double plane = in ? p / 0.75 : 1 - p / 0.75;
        if (plane > 0 && plane < 1) {
            double y = lo.y() + plane * size.y();
            V p0 = new V(lo.x(), y, lo.z()), p1 = new V(lo.x() + size.x(), y, lo.z());
            V p2 = new V(lo.x() + size.x(), y, lo.z() + size.z()), p3 = new V(lo.x(), y, lo.z() + size.z());
            g.stroke(List.of(p0, p1, p2, p3, p0), c.color(), t -> 0.025, t -> a * Math.sin(Math.PI * plane));
            g.face(p0, p1, p2, p3, c.color(), a * 0.16, a * 0.16, a * 0.16, a * 0.16);
        }
    }

    private static void cube(Canvas g, V c, double s, int color, double a) {
        V[] k = new V[8];
        for (int i = 0; i < 8; i++) {
            k[i] = c.add((i & 1) == 0 ? -s : s, (i & 2) == 0 ? -s : s, (i & 4) == 0 ? -s : s);
        }
        int[][] faces = {{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 3, 7, 5}};
        for (int[] f : faces) {
            g.face(k[f[0]], k[f[1]], k[f[2]], k[f[3]], Colors.mix(color, 0xFFFFFF, 0.35), a * 0.5, a * 0.5, a * 0.5, a * 0.5);
        }
    }
}
