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

    /** The box's twelve edges, faintly lit, with bright runs of current traveling along them. */
    private static void outline(Canvas g, Ctx c) {
        double a = c.fade();
        V lo = lo(c).add(-0.02, -0.02, -0.02), hi = hi(c).add(0.02, 0.02, 0.02);
        V[] k = new V[8];
        for (int i = 0; i < 8; i++) {
            k[i] = new V((i & 1) == 0 ? lo.x() : hi.x(), (i & 2) == 0 ? lo.y() : hi.y(), (i & 4) == 0 ? lo.z() : hi.z());
        }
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
