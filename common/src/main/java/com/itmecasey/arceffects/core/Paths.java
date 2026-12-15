package com.itmecasey.arceffects.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** The shapes a beam can take between its anchors. A path gives one or more strands, each a polyline. */
public final class Paths {
    private Paths() {
    }

    @FunctionalInterface
    public interface Path {
        List<List<V>> strands(Ctx c);
    }

    public static final Map<String, Path> ALL = Map.of(
            "straight", c -> List.of(line(c.a(), c.b(), 16)),
            "wave", Paths::wave,
            "helix", Paths::helix,
            "bezier", Paths::bezier,
            "sag", Paths::sag,
            "ricochet", Paths::ricochet,
            "chain", Paths::chain);

    public static List<V> line(V a, V b, int segments) {
        List<V> out = new ArrayList<>(segments + 1);
        for (int i = 0; i <= segments; i++) {
            out.add(a.lerp(b, i / (double) segments));
        }
        return out;
    }

    /** 0 at both ends, 1 through the middle. */
    static double pinned(double t) {
        return Ctx.smooth(t / 0.25) * Ctx.smooth((1 - t) / 0.25);
    }

    private static List<List<V>> wave(Ctx c) {
        V d = c.b().sub(c.a());
        double len = d.len();
        V u = d.side(), v = d.norm().cross(u);
        double amp = Math.min(0.09, len * 0.02);
        List<V> out = new ArrayList<>();
        for (int i = 0; i <= 48; i++) {
            double t = i / 48.0, angle = t * len * 0.3 * 2 * Math.PI - c.time() * 0.5;
            double k = amp * pinned(t);
            out.add(c.a().lerp(c.b(), t).add(u.mul(Math.sin(angle) * k)).add(v.mul(Math.sin(angle * 0.63 + 1.7) * k * 0.6)));
        }
        return List.of(out);
    }

    private static List<List<V>> helix(Ctx c) {
        V d = c.b().sub(c.a());
        double len = d.len();
        V u = d.side(), v = d.norm().cross(u);
        int strands = c.count(3);
        int segs = (int) Math.min(160, 24 + len * 10);
        double radius = Math.min(0.17, len * 0.04);
        List<List<V>> out = new ArrayList<>();
        for (int s = 0; s < strands; s++) {
            List<V> strand = new ArrayList<>();
            for (int i = 0; i <= segs; i++) {
                double t = i / (double) segs, angle = t * len * 1.9 - c.time() * 0.35 + s * 2 * Math.PI / strands;
                double k = radius * pinned(t);
                strand.add(c.a().lerp(c.b(), t).add(u.mul(Math.cos(angle) * k)).add(v.mul(Math.sin(angle) * k)));
            }
            out.add(strand);
        }
        return out;
    }

    private static List<List<V>> bezier(Ctx c) {
        V a = c.a(), b = c.b(), d = b.sub(a);
        double len = d.len();
        V lift = V.UP.mul(len * 0.28).add(d.side().mul(len * 0.16));
        V p1 = a.lerp(b, 0.3).add(lift), p2 = a.lerp(b, 0.7).add(lift);
        List<V> out = new ArrayList<>();
        for (int i = 0; i <= 48; i++) {
            double t = i / 48.0, s = 1 - t;
            out.add(a.mul(s * s * s).add(p1.mul(3 * s * s * t)).add(p2.mul(3 * s * t * t)).add(b.mul(t * t * t)));
        }
        return List.of(out);
    }

    private static List<List<V>> sag(Ctx c) {
        V a = c.a(), b = c.b();
        double len = b.sub(a).len();
        double drop = len * (0.13 + 0.012 * Math.sin(c.time() * 0.09));
        List<V> out = new ArrayList<>();
        for (int i = 0; i <= 40; i++) {
            double t = i / 40.0;
            out.add(a.lerp(b, t).add(0, -drop * 4 * t * (1 - t), 0));
        }
        return List.of(out);
    }

    /** From the first point toward the second, bouncing off blocks up to {@code count} times. */
    private static List<List<V>> ricochet(Ctx c) {
        List<V> out = new ArrayList<>();
        V at = c.a(), dir = c.b().sub(c.a()).norm();
        double remaining = c.b().sub(c.a()).len();
        out.add(at);
        for (int bounce = 0; bounce <= c.count(3) && remaining > 0.05; bounce++) {
            V end = at.add(dir.mul(remaining));
            Ctx.Hit hit = c.world().clip(at, end);
            V to = hit == null ? end : hit.at().add(hit.normal().mul(0.03));
            double run = to.sub(at).len();
            int segs = Math.max(2, (int) (run * 3));
            for (int i = 1; i <= segs; i++) {
                out.add(at.lerp(to, i / (double) segs));
            }
            if (hit == null) {
                break;
            }
            remaining -= run;
            dir = dir.sub(hit.normal().mul(2 * dir.dot(hit.normal()))).norm();
            at = to;
        }
        return List.of(out);
    }

    /** Hops from anchor to anchor, each hop starting a little after the one before. */
    private static List<List<V>> chain(Ctx c) {
        List<List<V>> out = new ArrayList<>();
        List<V> p = c.points();
        for (int i = 0; i + 1 < p.size(); i++) {
            double reach = Ctx.smooth((c.age() - i * 2.0) / 2.0);
            if (reach > 0.001) {
                out.add(line(p.get(i), p.get(i).lerp(p.get(i + 1), reach), 16));
            }
        }
        return out;
    }

    /** Midpoint displacement: the jagged line lightning is made of. Both ends stay exactly where they are. */
    public static List<V> jag(V a, V b, double spread, int generations, Random random) {
        List<V> pts = new ArrayList<>(List.of(a, b));
        double offset = spread;
        for (int g = 0; g < generations; g++) {
            List<V> next = new ArrayList<>(pts.size() * 2);
            for (int i = 0; i + 1 < pts.size(); i++) {
                V p = pts.get(i), q = pts.get(i + 1);
                V d = q.sub(p), u = d.side(), v = d.norm().cross(u);
                next.add(p);
                next.add(p.lerp(q, 0.5).add(u.mul((random.nextDouble() * 2 - 1) * offset)).add(v.mul((random.nextDouble() * 2 - 1) * offset)));
            }
            next.add(pts.get(pts.size() - 1));
            pts = next;
            offset *= 0.52;
        }
        return pts;
    }

    /** The point a fraction of the way along a polyline, by length. */
    public static V along(List<V> path, double t) {
        double total = 0;
        for (int i = 1; i < path.size(); i++) {
            total += path.get(i).sub(path.get(i - 1)).len();
        }
        double want = total * Math.max(0, Math.min(1, t));
        for (int i = 1; i < path.size(); i++) {
            double seg = path.get(i).sub(path.get(i - 1)).len();
            if (want <= seg && seg > 1e-9) {
                return path.get(i - 1).lerp(path.get(i), want / seg);
            }
            want -= seg;
        }
        return path.get(path.size() - 1);
    }
}
