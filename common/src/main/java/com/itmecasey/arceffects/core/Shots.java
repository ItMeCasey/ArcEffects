package com.itmecasey.arceffects.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Things that are fired: bullets and energy pulses travel from the first anchor to the last, and hit markers sit on a point. */
final class Shots {
    private Shots() {
    }

    static void register(Map<String, Catalog.Effect> effects, Map<String, Spec> presets) {
        effects.put("bullet", Shots::bullet);
        effects.put("pulse", Shots::pulse);
        effects.put("hit_marker", Shots::hitMarker);
        presets.put("bullet", new Spec("bullet", "", "", 0, 0xFFB030, 1, 1, 1, 1, 0, 22));
        presets.put("pulse", new Spec("pulse", "", "", 0, 0x40D8FF, 1, 1, 1, 1, 0, 30));
        presets.put("hit_marker", new Spec("hit_marker", "", "", 0, 0xFF3030, 1, 1, 1, 1, 0, 18));
    }

    private static void bullet(Canvas g, Ctx c) {
        if (c.points().size() < 2) {
            return;
        }
        V a = c.a(), b = c.b(), d = b.sub(a);
        double len = d.len();
        if (len < 1e-4) {
            return;
        }
        V dir = d.norm();
        double fade = c.fade(), w = c.spec().width();
        double travel = len / 2.4, t = c.time();
        int color = c.color();

        double muzzle = Math.pow(Math.max(0, 1 - t / 3.5), 2) * c.spec().intensity();
        if (muzzle > 0) {
            g.spark(a, 0.55 * w, color, muzzle);
            V u = dir.side(), v = dir.cross(u);
            for (int i = 0; i < 6; i++) {
                double ang = i * Math.PI / 3;
                V out = dir.mul(0.55).add(u.mul(Math.cos(ang) * 0.3)).add(v.mul(Math.sin(ang) * 0.3));
                g.stroke(List.of(a, a.add(out.mul(w))), color, s -> 0.035 * w * (1 - s), s -> muzzle * (1 - s));
            }
        }

        double head = t / travel;
        if (head < 1) {
            V tip = a.lerp(b, head), tail = a.lerp(b, Math.max(0, head - 3.2 / len));
            g.stroke(Paths.line(tip, tail, 8), color, s -> 0.045 * w * (1 - 0.8 * s), s -> fade * (1 - s));
            g.spark(tip, 0.24 * w, color, fade);
        }
        // the air it went through, lit for a moment
        double wake = Math.max(0, 1 - t / (travel + 8)) * fade;
        g.line(g.glow, Paths.line(a, a.lerp(b, Math.min(1, head)), 8), s -> 0.02 * w, color, s -> wake * 0.3);

        double since = t - travel;
        if (since >= 0) {
            double p = Math.min(1, since / 14);
            g.spark(b, (0.35 + 0.5 * Math.sqrt(p)) * w, color, fade * Math.pow(1 - p, 2.2));
            for (int i = 0; i < 16; i++) {
                Random r = c.random(i * 97L + 3);
                V out = dir.mul(-0.6).add(new V(r.nextDouble() * 2 - 1, r.nextDouble() * 2 - 0.6, r.nextDouble() * 2 - 1)).norm().mul(0.1 + 0.16 * r.nextDouble());
                double life = 6 + 9 * r.nextDouble(), q = since / life;
                if (q >= 1) {
                    continue;
                }
                V now = fly(b, out, since), before = fly(b, out, Math.max(0, since - 1.3));
                g.stroke(List.of(now, before), color, s -> 0.022 * w * (1 - 0.8 * s), s -> fade * (1 - q) * (1 - s));
            }
        }
    }

    private static V fly(V from, V v, double t) {
        return from.add(v.mul(t)).add(0, -0.009 * t * t, 0);
    }

    /** A packet of energy that crosses to the target and bursts into rings when it lands. */
    private static void pulse(Canvas g, Ctx c) {
        if (c.points().size() < 2) {
            return;
        }
        V a = c.a(), b = c.b(), d = b.sub(a);
        double len = d.len();
        if (len < 1e-4) {
            return;
        }
        double fade = c.fade(), w = c.spec().width(), t = c.time();
        double travel = Math.min(16, 6 + len * 0.6);
        int color = c.color();
        double head = t / travel;
        if (head < 1) {
            double at = Ctx.smooth(head) * 0.35 + head * 0.65;
            V u = d.side(), v = d.norm().cross(u);
            V tip = a.lerp(b, at);
            List<V> tail = Paths.line(tip, a.lerp(b, Math.max(0, at - 0.38)), 16);
            g.stroke(tail, color, s -> 0.13 * w * Math.pow(1 - s, 1.3), s -> fade * Math.pow(1 - s, 1.2));
            for (int k = 0; k < 2; k++) {
                List<V> strand = new ArrayList<>();
                for (int i = 0; i <= 20; i++) {
                    double s = i / 20.0, ang = s * 9 - t * 0.7 + k * Math.PI, rad = 0.2 * w * Math.sin(Math.PI * Math.min(1, s * 1.6));
                    strand.add(a.lerp(b, Math.max(0, at - 0.3 * s)).add(u.mul(Math.cos(ang) * rad)).add(v.mul(Math.sin(ang) * rad)));
                }
                g.stroke(strand, color, s -> 0.028 * w * (1 - s), s -> fade * 0.8 * (1 - s));
            }
            g.spark(tip, 0.62 * w * (0.92 + 0.08 * Math.sin(t * 1.9)), color, fade);
        }
        double since = t - travel;
        if (since >= 0) {
            V n = d.norm(), u = n.side(), v = n.cross(u);
            g.spark(b, 0.9 * w, color, fade * Math.pow(Math.max(0, 1 - since / 10), 2));
            for (int i = 0; i < 3; i++) {
                double p = (since - i * 2.5) / 12;
                if (p <= 0 || p >= 1) {
                    continue;
                }
                double e = 1 - Math.pow(1 - p, 3), vis = fade * Math.pow(1 - p, 1.3);
                g.ring(b, u, v, 1.5 * w * e, 0.19 * w, Colors.deep(color), vis * 0.5);
                g.ring(b, u, v, 1.5 * w * e, 0.055 * w, Colors.hot(color), vis);
            }
        }
    }

    /** Four ticks of an X, facing the viewer, that snaps outward and fades. */
    private static void hitMarker(Canvas g, Ctx c) {
        V at = c.a(), view = at.sub(g.camera());
        double dist = view.len();
        if (dist < 0.1) {
            return;
        }
        V right = view.cross(V.UP);
        right = right.len() < 1e-6 ? view.side() : right.norm();
        V up = right.cross(view).norm();
        double pop = 1 - Math.pow(1 - Math.min(1, c.age() / 4), 3);
        double size = c.spec().radius() * (0.3 + 0.022 * dist), a = c.fade();
        for (int i = 0; i < 4; i++) {
            V dir = right.mul(i < 2 ? 1 : -1).add(up.mul(i % 2 == 0 ? 1 : -1)).norm();
            V from = at.add(dir.mul(size * (0.2 + 0.25 * pop))), to = at.add(dir.mul(size * (0.62 + 0.38 * pop)));
            g.stroke(Paths.line(from, to, 3), c.color(), s -> size * 0.075 * c.spec().width() * (1 - 0.45 * s), s -> a);
        }
    }
}
