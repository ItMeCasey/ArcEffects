package com.itmecasey.arceffects.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** How a beam's strands are drawn. */
public final class Styles {
    private Styles() {
    }

    @FunctionalInterface
    public interface Style {
        void draw(Canvas g, Ctx c, List<V> path, double width, double alpha);
    }

    public static final Map<String, Style> ALL = Map.ofEntries(
            Map.entry("flamethrower", Elements::flamethrower),
            Map.entry("fire", Elements::fire),
            Map.entry("water", Elements::water),
            Map.entry("plasma", Styles::plasma),
            Map.entry("lightning", Styles::lightning),
            Map.entry("laser", Styles::laser),
            Map.entry("glitch", Styles::glitch),
            Map.entry("railgun", Styles::railgun),
            Map.entry("tether", Styles::tether),
            Map.entry("motes", Styles::motes),
            Map.entry("rings", Styles::rings));

    private static void plasma(Canvas g, Ctx c, List<V> path, double w, double a) {
        double time = c.time();
        g.stroke(path, c.color(), t -> 0.082 * w * (0.88 + 0.12 * Math.sin(t * 19 - time * 0.9)),
                t -> a * (0.85 + 0.15 * Math.sin(t * 27 - time * 1.1)));
        // a thin second strand that crosses the first
        V from = path.get(0), d = path.get(path.size() - 1).sub(from);
        double len = d.len();
        V u = d.side();
        List<V> strand = new ArrayList<>();
        for (int i = 0; i < path.size(); i++) {
            double t = i / (double) (path.size() - 1);
            strand.add(path.get(i).add(u.mul(0.13 * w * Paths.pinned(t) * Math.sin(t * len * 1.7 - time * 0.62))));
        }
        g.stroke(strand, c.color(), t -> 0.026 * w, t -> a * 0.6);
    }

    private static void laser(Canvas g, Ctx c, List<V> path, double w, double a) {
        g.stroke(path, c.color(), t -> 0.024 * w, t -> a);
    }

    private static void lightning(Canvas g, Ctx c, List<V> path, double w, double a) {
        double len = path.get(path.size() - 1).sub(path.get(0)).len();
        double period = 2.6;
        double clock = c.time() / period;
        long strike = (long) Math.floor(clock);
        double decay = 1 - 0.4 * (clock - strike);
        Random r = c.random(strike);
        int gens = len > 3 ? 5 : 4;
        List<V> main = bolt(path, Math.min(0.32, len * 0.055), gens, r);
        g.stroke(main, c.color(), t -> 0.04 * w, t -> a * decay);
        // one faint companion, then branches that thin to nothing
        g.stroke(bolt(path, Math.min(0.42, len * 0.075), gens, r), c.color(), t -> 0.016 * w, t -> a * decay * 0.45);
        int branches = Math.min(4, 1 + (int) (len / 2));
        for (int i = 0; i < branches; i++) {
            int from = main.size() / 8 + r.nextInt(Math.max(1, main.size() * 3 / 4));
            V start = main.get(from), dir = main.get(main.size() - 1).sub(main.get(0)).norm();
            V out = dir.side();
            out = out.mul(Math.cos(i * 2.4)).add(dir.cross(out).mul(Math.sin(i * 2.4)));
            double reach = Math.min(1.1, len * 0.2) * (0.55 + 0.45 * r.nextDouble());
            V end = start.add(dir.mul(reach * 0.75)).add(out.mul(reach * 0.6));
            g.stroke(Paths.jag(start, end, reach * 0.14, 3, r), c.color(), t -> 0.022 * w * (1 - 0.85 * t),
                    t -> a * decay * 0.75 * (1 - t));
        }
    }

    /** A jagged line that follows a path: straight paths are displaced end to end, curved ones piece by piece. */
    static List<V> bolt(List<V> path, double spread, int generations, Random r) {
        V a = path.get(0), b = path.get(path.size() - 1);
        V mid = Paths.along(path, 0.5);
        if (mid.sub(a.lerp(b, 0.5)).len() < 0.12) {
            return Paths.jag(a, b, spread, generations, r);
        }
        List<V> out = new ArrayList<>();
        int pieces = 6;
        for (int i = 0; i < pieces; i++) {
            List<V> piece = Paths.jag(Paths.along(path, i / (double) pieces), Paths.along(path, (i + 1) / (double) pieces), spread * 0.35, 3, r);
            out.addAll(i == 0 ? piece : piece.subList(1, piece.size()));
        }
        return out;
    }

    private static void glitch(Canvas g, Ctx c, List<V> path, double w, double a) {
        long frame = (long) Math.floor(c.time() / 2);
        Random r = c.random(frame);
        int pieces = 9;
        double t0 = 0;
        for (int i = 0; i < pieces; i++) {
            double t1 = i == pieces - 1 ? 1 : (i + 0.6 + 0.8 * r.nextDouble()) / pieces;
            boolean gap = i > 0 && i < pieces - 1 && r.nextDouble() < 0.22;
            double jump = i > 0 && i < pieces - 1 ? 0.13 : 0;
            V p = Paths.along(path, t0), q = Paths.along(path, t1);
            V off = q.sub(p).side();
            V shift = off.mul((r.nextDouble() * 2 - 1) * jump).add(q.sub(p).norm().cross(off).mul((r.nextDouble() * 2 - 1) * jump));
            double thick = 0.6 + r.nextDouble();
            if (!gap) {
                int color = r.nextDouble() < 0.25 ? Colors.mix(c.color(), 0x30E0FF, 0.6) : c.color();
                V split = off.mul(0.07 + 0.06 * r.nextDouble());
                g.line(g.glow, List.of(p.add(shift).add(split), q.add(shift).add(split)), t -> 0.03 * w, 0x20E8FF, t -> a * 0.55);
                g.line(g.glow, List.of(p.add(shift).sub(split), q.add(shift).sub(split)), t -> 0.03 * w, 0xFF2060, t -> a * 0.55);
                g.stroke(List.of(p.add(shift), q.add(shift)), color, t -> 0.042 * w * thick, t -> a);
            }
            t0 = t1;
        }
    }

    /** A hard flash that decays into a widening spiral. */
    private static void railgun(Canvas g, Ctx c, List<V> path, double w, double a) {
        double p = c.progress();
        double core = Math.pow(1 - p, 1.6);
        g.stroke(path, c.color(), t -> 0.05 * w * (0.35 + 0.65 * core), t -> a * (0.15 + 0.85 * core));
        V from = path.get(0), to = path.get(path.size() - 1), d = to.sub(from);
        double len = d.len();
        V u = d.side(), v = d.norm().cross(u);
        List<V> coil = new ArrayList<>();
        int segs = (int) Math.min(240, 30 + len * 18);
        double radius = 0.06 + 0.22 * Ctx.smooth(p * 1.4);
        for (int i = 0; i <= segs; i++) {
            double t = i / (double) segs, angle = t * len * 4.2;
            double k = radius * Ctx.smooth(t / 0.06) * Ctx.smooth((1 - t) / 0.06);
            coil.add(from.lerp(to, t).add(u.mul(Math.cos(angle) * k)).add(v.mul(Math.sin(angle) * k)));
        }
        g.stroke(coil, c.color(), t -> 0.018 * w, t -> a * 0.8 * Ctx.smooth(p * 8) * (1 - p));
    }

    /** A steady cord with bright pulses running along it. */
    private static void tether(Canvas g, Ctx c, List<V> path, double w, double a) {
        g.stroke(path, c.color(), t -> 0.026 * w, t -> a * 0.6);
        double len = path.get(path.size() - 1).sub(path.get(0)).len();
        int pulses = c.count(Math.max(2, (int) (len / 1.6)));
        for (int i = 0; i < pulses; i++) {
            double t = frac(c.time() * 0.035 + i / (double) pulses);
            g.spark(Paths.along(path, t), 0.17 * w, c.color(), a * Paths.pinned(t));
        }
    }

    /** Loose lights flowing from the far end back to the source, each with a short tail. */
    private static void motes(Canvas g, Ctx c, List<V> path, double w, double a) {
        g.line(g.glow, path, t -> 0.11 * w, Colors.deep(c.color()), t -> a * 0.16 * Paths.pinned(t));
        int n = c.count(14);
        Random r = c.random(7);
        for (int i = 0; i < n; i++) {
            double lane = r.nextDouble() * 2 * Math.PI, rad = 0.06 + 0.16 * r.nextDouble(), rate = 0.022 + 0.018 * r.nextDouble();
            double head = 1 - frac(c.time() * rate + r.nextDouble());
            List<V> tail = new ArrayList<>();
            for (int k = 0; k <= 8; k++) {
                double t = Math.min(1, head + 0.09 * k / 8);
                V at = Paths.along(path, t);
                V dir = path.get(path.size() - 1).sub(path.get(0)), u = dir.side(), v = dir.norm().cross(u);
                double ang = lane + t * 5, k2 = rad * Math.sin(Math.PI * t);
                tail.add(at.add(u.mul(Math.cos(ang) * k2)).add(v.mul(Math.sin(ang) * k2)));
            }
            double vis = a * Ctx.smooth(head / 0.08) * Ctx.smooth((1 - head) / 0.12);
            g.stroke(tail, c.color(), t -> 0.026 * w * (1 - 0.8 * t), t -> vis * (1 - t));
            g.spark(tail.get(0), 0.09 * w, c.color(), vis);
        }
    }

    /** A tractor beam: rings sliding toward the source along a widening cone. */
    private static void rings(Canvas g, Ctx c, List<V> path, double w, double a) {
        V from = path.get(0), to = path.get(path.size() - 1);
        V d = to.sub(from).norm(), u = d.side(), v = d.cross(u);
        g.line(g.glow, path, t -> (0.08 + 0.42 * t) * w, Colors.deep(c.color()), t -> a * 0.2 * Paths.pinned(t));
        int n = c.count(6);
        for (int i = 0; i < n; i++) {
            double t = 1 - frac(c.time() * 0.018 + i / (double) n);
            double vis = a * Paths.pinned(t);
            V at = Paths.along(path, t);
            double radius = (0.1 + 0.55 * t) * w;
            g.ring(at, u, v, radius, 0.075 * w, Colors.deep(c.color()), vis * 0.5);
            g.ring(at, u, v, radius, 0.026 * w, c.color(), vis);
        }
    }

    static double frac(double x) {
        return x - Math.floor(x);
    }
}
