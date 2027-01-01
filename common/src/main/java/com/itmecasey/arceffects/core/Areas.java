package com.itmecasey.arceffects.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Effects that happen at a place. The first anchor is the center; a second one, if given, points along the surface normal. */
final class Areas {
    private Areas() {
    }

    static void register(Map<String, Catalog.Effect> out) {
        out.put("shockwave", Areas::shockwave);
        out.put("burst", Areas::burst);
        out.put("scorch", Areas::scorch);
        out.put("pillar", Areas::pillar);
        out.put("dome", Areas::dome);
        out.put("vortex", Areas::vortex);
        out.put("portal", Areas::portal);
        out.put("web", Areas::web);
        out.put("ground_crawl", Areas::groundCrawl);
        out.put("trail", Areas::trail);
    }

    static Spec preset(String id) {
        return switch (id) {
            case "shockwave" -> Spec.of(id, 0x58B8FF).radius(5).life(24);
            case "burst" -> Spec.of(id, 0xFFB030).radius(2.2f).life(18);
            case "scorch" -> Spec.of(id, 0xFF6A10).radius(1.6f).life(100);
            case "pillar" -> Spec.of(id, 0xFFD860).radius(1.1f).life(50);
            case "dome" -> Spec.of(id, 0x40C8FF).radius(2.6f).life(0);
            case "vortex" -> Spec.of(id, 0xA050FF).radius(2.8f).life(0);
            case "portal" -> Spec.of(id, 0x30FFC0).radius(1.3f).life(0);
            case "web" -> Spec.of(id, 0x50D0FF).life(0);
            case "ground_crawl" -> Spec.of(id, 0x40C0FF).radius(5).life(40);
            case "trail" -> Spec.of(id, 0xFF50C0).life(0);
            case "crackle" -> Spec.of(id, 0x40C0FF).life(0);
            case "outline_arcs" -> Spec.of(id, 0x30E8FF).life(0);
            case "outline_storm" -> Spec.of(id, 0x55CCFF).life(0);
            case "outline_scan" -> Spec.of(id, 0x38FFD4).life(0);
            case "outline_pulse" -> Spec.of(id, 0x9B5CFF).life(0);
            case "outline_glitch" -> Spec.of(id, 0xFF40CC).life(0);
            case "charge_up" -> Spec.of(id, 0xFFC040).radius(1.6f).life(60);
            case "orbit" -> Spec.of(id, 0x80FF60).radius(1.1f).life(0);
            case "dissolve" -> Spec.of(id, 0xC060FF).life(50);
            case "materialize" -> Spec.of(id, 0x50E0FF).life(60);
            default -> Spec.of(id, 0xFFFFFF);
        };
    }

    private static V normal(Ctx c) {
        return c.points().size() > 1 ? c.b().sub(c.a()).norm() : V.UP;
    }

    private static void shockwave(Canvas g, Ctx c) {
        V n = normal(c), u = n.side(), v = n.cross(u), at = c.a().add(n.mul(0.06));
        double p = c.progress(), e = 1 - Math.pow(1 - p, 3), a = c.fade() * (1 - p);
        double r = c.spec().radius() * e, w = c.spec().width();
        g.ring(at, u, v, Math.max(0, r - 0.45 * w), 0.6 * w, Colors.deep(c.color()), a * 0.45);
        g.ring(at, u, v, r, 0.24 * w, c.color(), a * 0.85);
        g.ring(at, u, v, r, 0.07 * w, Colors.hot(c.color()), a);
        g.spark(at, c.spec().radius() * 0.35, c.color(), c.fade() * Math.pow(1 - p, 4));
    }

    private static void burst(Canvas g, Ctx c) {
        double p = c.progress(), e = 1 - Math.pow(1 - p, 3), a = c.fade();
        Random r = c.random(1);
        int n = c.count(18);
        for (int i = 0; i < n; i++) {
            double y = 1 - 2 * (i + 0.5) / n, ring = Math.sqrt(1 - y * y), ang = i * 2.399963;
            V dir = new V(Math.cos(ang) * ring, y, Math.sin(ang) * ring);
            double reach = c.spec().radius() * (0.55 + 0.45 * r.nextDouble());
            V head = c.a().add(dir.mul(0.12 + reach * e)), tail = c.a().add(dir.mul(reach * e * e * 0.85));
            g.stroke(Paths.line(tail, head, 4), c.color(), t -> 0.04 * c.spec().width() * (0.15 + 0.85 * t), t -> a * (1 - p) * t);
        }
        g.spark(c.a(), c.spec().radius() * (0.5 + 0.5 * e), c.color(), a * Math.pow(1 - p, 2));
    }

    /** A burn mark that glows hot, then cools to a dark stain. */
    private static void scorch(Canvas g, Ctx c) {
        V n = normal(c), u = n.side(), v = n.cross(u), at = c.a().add(n.mul(0.015));
        double p = c.progress(), heat = Math.pow(1 - p, 2.2), a = c.fade();
        Random r = c.random(2);
        double[] wob = new double[25];
        for (int i = 0; i < 24; i++) {
            wob[i] = 0.78 + 0.22 * r.nextDouble();
        }
        wob[24] = wob[0];
        cracks(g, c, at, u, v, Math.pow(1 - p, 1.3));
        double R = c.spec().radius();
        double[] rings = {0, 0.3, 0.55, 0.78, 1};
        for (int s = 0; s < 24; s++) {
            double a0 = Math.PI * s / 12, a1 = Math.PI * (s + 1) / 12;
            V d0 = u.mul(Math.cos(a0)).add(v.mul(Math.sin(a0))), d1 = u.mul(Math.cos(a1)).add(v.mul(Math.sin(a1)));
            for (int k = 0; k < 4; k++) {
                V p00 = at.add(d0.mul(rings[k] * R * wob[s])), p01 = at.add(d0.mul(rings[k + 1] * R * wob[s]));
                V p11 = at.add(d1.mul(rings[k + 1] * R * wob[s + 1])), p10 = at.add(d1.mul(rings[k] * R * wob[s + 1]));
                double in = Canvas.profile(rings[k]), ex = Canvas.profile(rings[k + 1]);
                g.shadeFace(p00, p01, p11, p10, 0x0A0604, a * 0.8 * in, a * 0.8 * ex, a * 0.8 * ex, a * 0.8 * in);
                g.face(p00, p01, p11, p10, c.color(), a * heat * in, a * heat * ex, a * heat * ex, a * heat * in);
                g.face(p00, p01, p11, p10, Colors.hot(c.color()), a * heat * in * in, a * heat * ex * ex, a * heat * ex * ex, a * heat * in * in);
            }
        }
    }

    private static void cracks(Canvas g, Ctx c, V at, V u, V v, double heat) {
        Random r = c.random(9);
        double R = c.spec().radius();
        for (int i = 0; i < 9; i++) {
            double ang = 2 * Math.PI * (i + 0.7 * r.nextDouble()) / 9, reach = R * (0.55 + 0.4 * r.nextDouble());
            V end = at.add(u.mul(Math.cos(ang) * reach)).add(v.mul(Math.sin(ang) * reach));
            List<V> line = new ArrayList<>();
            V n = u.cross(v);
            for (V p : Paths.jag(at, end, reach * 0.14, 3, r)) {
                line.add(p.sub(n.mul(p.sub(at).dot(n))).add(n.mul(0.01)));
            }
            g.stroke(line, c.color(), t -> 0.035 * (1 - 0.85 * t), t -> c.fade() * heat * (1 - t));
        }
    }

    private static void pillar(Canvas g, Ctx c) {
        double a = c.fade(), R = c.spec().radius(), grow = Ctx.smooth(c.age() / 6);
        V base = c.a(), top = base.add(0, 40, 0), foot = top.lerp(base, grow);
        List<V> path = Paths.line(foot, top, 24);
        g.line(g.shade, path, t -> R * 1.2, Colors.deep(c.color()), t -> a * 0.2 * (1 - t));
        g.line(g.glow, path, t -> R * 1.5, Colors.deep(c.color()), t -> a * 0.4 * (1 - t));
        g.line(g.glow, path, t -> R * 0.6, c.color(), t -> a * 0.65 * (1 - t));
        g.line(g.glow, path, t -> R * 0.2, Colors.hot(c.color()), t -> a * (1 - t));
        V u = new V(1, 0, 0), v = new V(0, 0, 1);
        for (int i = 0; i < 3; i++) {
            double t = Styles.frac(c.time() * 0.02 + i / 3.0);
            g.ring(base.add(0, 0.06, 0), u, v, R * (0.6 + 2 * t), 0.12, c.color(), a * grow * (1 - t));
        }
        g.spark(base.add(0, 0.3, 0), R * 1.8, c.color(), a * grow);
    }

    /** A shield bubble: bright where it curves away from the viewer, nearly clear head-on, with a band sweeping up it. */
    private static void dome(Canvas g, Ctx c) {
        double a = c.fade(), R = c.spec().radius();
        int lat = 24, lon = 48;
        for (int i = 0; i < lat; i++) {
            for (int j = 0; j < lon; j++) {
                V[] q = {sphere(c.a(), R, i, j, lat, lon), sphere(c.a(), R, i + 1, j, lat, lon),
                        sphere(c.a(), R, i + 1, j + 1, lat, lon), sphere(c.a(), R, i, j + 1, lat, lon)};
                double[] al = new double[4];
                for (int k = 0; k < 4; k++) {
                    V n = q[k].sub(c.a()).norm();
                    double facing = Math.abs(n.dot(q[k].sub(g.camera()).norm()));
                    double band = Math.exp(-Math.pow((n.y() - Math.sin(c.time() * 0.035)) / 0.12, 2));
                    al[k] = a * (0.025 + 0.6 * Math.pow(1 - facing, 2.6) + 0.14 * band);
                }
                g.face(q[0], q[1], q[2], q[3], c.color(), al[0], al[1], al[2], al[3]);
            }
        }
    }

    private static V sphere(V center, double r, int i, int j, int lat, int lon) {
        double theta = Math.PI * i / lat, phi = 2 * Math.PI * j / lon;
        return center.add(r * Math.sin(theta) * Math.cos(phi), r * Math.cos(theta), r * Math.sin(theta) * Math.sin(phi));
    }

    private static void vortex(Canvas g, Ctx c) {
        double a = c.fade(), R = c.spec().radius();
        int arms = c.count(5);
        for (int i = 0; i < arms; i++) {
            List<V> arm = new ArrayList<>();
            for (int k = 0; k <= 48; k++) {
                double t = k / 48.0, r = R * (1 - t) + 0.08;
                double ang = 2 * Math.PI * i / arms + t * 4.2 + c.time() * 0.06;
                arm.add(c.a().add(Math.cos(ang) * r, 0.08 + t * t * R * 0.55, Math.sin(ang) * r));
            }
            g.stroke(arm, c.color(), t -> 0.07 * c.spec().width() * (0.35 + 0.65 * Math.sin(Math.PI * t)), t -> a * Ctx.smooth(t * 4));
        }
        g.spark(c.a().add(0, R * 0.55, 0), R * 0.35, c.color(), a);
    }

    private static void portal(Canvas g, Ctx c) {
        double a = c.fade(), R = c.spec().radius();
        V n = c.points().size() > 1 ? normal(c) : new V(0, 0, 1), u = n.side(), v = n.cross(u);
        g.ring(c.a(), u, v, R * 0.5, R * 0.5, Colors.deep(c.color()), a * 0.3);
        g.ring(c.a(), u, v, R, 0.2, Colors.deep(c.color()), a * 0.6);
        g.ring(c.a(), u, v, R, 0.055, Colors.hot(c.color()), a);
        for (int i = 0; i < 3; i++) {
            double rr = R * (0.78 - i * 0.22), spin = c.time() * 0.035 * (i % 2 == 0 ? 1 : -1.4);
            for (int seg = 0; seg < 3; seg++) {
                List<V> arc = new ArrayList<>();
                for (int k = 0; k <= 20; k++) {
                    double ang = spin + seg * 2 * Math.PI / 3 + k / 20.0 * 1.5;
                    arc.add(c.a().add(u.mul(Math.cos(ang) * rr)).add(v.mul(Math.sin(ang) * rr)));
                }
                g.stroke(arc, c.color(), t -> 0.035 * Math.sin(Math.PI * (0.08 + 0.84 * t)), t -> a * Math.sin(Math.PI * t));
            }
        }
    }

    /** Arcs between every pair of anchors that are close enough. */
    private static void web(Canvas g, Ctx c) {
        double a = c.fade();
        List<V> p = c.points();
        double reach = c.spec().radius() > 1 ? c.spec().radius() : 4.5;
        for (int i = 0; i < p.size(); i++) {
            g.spark(p.get(i), 0.28, c.color(), a);
            for (int j = i + 1; j < p.size(); j++) {
                double len = p.get(j).sub(p.get(i)).len();
                if (len > reach) {
                    continue;
                }
                double clock = c.time() / 3 + (i * 7 + j) * 0.37;
                Random r = c.random((long) Math.floor(clock) + i * 911L + j * 71L);
                double decay = 1 - 0.45 * Styles.frac(clock);
                g.stroke(Paths.jag(p.get(i), p.get(j), Math.min(0.24, len * 0.06), 4, r), c.color(), t -> 0.026 * c.spec().width(), t -> a * decay);
            }
        }
    }

    /** Lightning that runs outward along the ground, following steps up and down. */
    private static void groundCrawl(Canvas g, Ctx c) {
        double a = c.fade(), R = c.spec().radius();
        double grow = 1 - Math.pow(1 - Math.min(1, c.progress() * 2.2), 2);
        long strike = (long) Math.floor(c.time() / 5);
        int arms = c.count(7);
        for (int i = 0; i < arms; i++) {
            Random r = c.random(i + strike * 97);
            double ang = 2 * Math.PI * (i + 0.6 * r.nextDouble()) / arms;
            List<V> arm = new ArrayList<>();
            V at = c.a();
            int steps = 14;
            for (int k = 0; k <= steps * grow; k++) {
                Ctx.Hit hit = c.world().clip(at.add(0, 1.2, 0), at.add(0, -2.5, 0));
                arm.add(hit == null ? at.add(0, 0.05, 0) : hit.at().add(0, 0.05, 0));
                ang += (r.nextDouble() - 0.5) * 1.2;
                V base = arm.get(arm.size() - 1);
                at = new V(base.x() + Math.cos(ang) * R / steps, base.y(), base.z() + Math.sin(ang) * R / steps);
            }
            g.stroke(arm, c.color(), t -> 0.04 * c.spec().width() * (1 - 0.8 * t), t -> a * (1 - 0.7 * t));
        }
        g.spark(c.a().add(0, 0.15, 0), 0.8, c.color(), a);
    }

    /** A ribbon through the anchors, newest first: thick and bright at the head, gone at the tail. */
    private static void trail(Canvas g, Ctx c) {
        if (c.points().size() < 2) {
            return;
        }
        double a = c.fade();
        List<V> raw = c.points(), smooth = new ArrayList<>();
        for (int i = 0; i + 1 < raw.size(); i++) {
            V p0 = raw.get(Math.max(0, i - 1)), p1 = raw.get(i), p2 = raw.get(i + 1), p3 = raw.get(Math.min(raw.size() - 1, i + 2));
            for (int k = 0; k < 8; k++) {
                double t = k / 8.0;
                smooth.add(p1.mul(2).add(p2.sub(p0).mul(t)).add(p0.mul(2).sub(p1.mul(5)).add(p2.mul(4)).sub(p3).mul(t * t))
                        .add(p1.mul(3).sub(p0).sub(p2.mul(3)).add(p3).mul(t * t * t)).mul(0.5));
            }
        }
        smooth.add(raw.get(raw.size() - 1));
        g.stroke(smooth, c.color(), t -> 0.11 * c.spec().width() * Math.pow(1 - t, 0.8), t -> a * Math.pow(1 - t, 1.3));
        g.spark(c.a(), 0.4 * c.spec().width(), c.color(), a);
    }
}
