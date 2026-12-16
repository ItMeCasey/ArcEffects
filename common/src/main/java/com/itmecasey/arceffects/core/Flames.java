package com.itmecasey.arceffects.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Fire that sits on something: a candle, a torch, a campfire, a bonfire. The anchor is the base of the flame and the
 * spec's radius is how tall it burns, in blocks.
 */
final class Flames {
    private Flames() {
    }

    /** How one kind of fire is put together. Sizes are fractions of the flame's height. */
    private record Kind(int tongues, double bed, double width, int embers, boolean smoke, double sway) {
    }

    private static final Map<String, Kind> KINDS = Map.of(
            "candle", new Kind(1, 0, 0.2, 0, false, 0.07),
            "torch", new Kind(4, 0.13, 0.19, 6, false, 0.12),
            "campfire", new Kind(11, 0.33, 0.15, 26, true, 0.17),
            "bonfire", new Kind(20, 0.36, 0.12, 60, true, 0.2));

    static Spec preset(String kind, float height) {
        return new Spec("flame", "", kind, 0, 0xFF6A10, 1, height, 1, 1, 0, 0);
    }

    static void draw(Canvas g, Ctx c) {
        Kind k = KINDS.getOrDefault(c.spec().style(), KINDS.get("campfire"));
        double a = c.fade(), time = c.time(), h = c.spec().radius(), w = c.spec().width();
        V base = c.a();
        int color = c.color();
        int deep = Colors.flameDeep(color), light = Colors.flameLight(color, 0xFFE060, 0.65);
        int white = Colors.flameWhite(color, 0xFFF6C8);
        double breathe = 0.9 + 0.1 * Math.sin(time * 0.31) * Math.sin(time * 0.117 + 1);

        g.orb(base.add(0, h * 0.4, 0), h * 1.25 * breathe, deep, a * 0.3);

        int n = c.count(k.tongues);
        for (int i = 0; i < n; i++) {
            Random r = c.random(i);
            // spread over the bed evenly; the ones near the middle burn tallest
            double out = n == 1 ? 0 : Math.sqrt((i + 0.5) / n), ang = i * 2.399963;
            double p1 = r.nextDouble() * 6, p2 = r.nextDouble() * 6, rate = 0.8 + 0.5 * r.nextDouble();
            double flick = 0.78 + 0.16 * Math.sin(time * 0.33 * rate + p1) + 0.09 * Math.sin(time * 0.87 * rate + p2);
            if (n == 1) {
                flick = 0.93 + 0.05 * Math.sin(time * 0.24 + p1) + 0.03 * Math.sin(time * 0.71 + p2);
            }
            double height = h * flick * (1 - 0.58 * out) * (n == 1 ? 1 : 0.78 + 0.22 * r.nextDouble());
            V foot = base.add(Math.cos(ang) * out * k.bed * h, 0, Math.sin(ang) * out * k.bed * h);
            List<V> spine = new ArrayList<>();
            for (int s = 0; s <= 14; s++) {
                double t = s / 14.0, bend = k.sway * height * t * t;
                spine.add(foot.add(bend * (Math.sin(time * 0.21 * rate + p1 - t * 2.6) + 0.4 * Math.sin(time * 0.53 + p2 - t * 5)),
                        height * t,
                        bend * (Math.sin(time * 0.17 * rate + p2 - t * 2.3) + 0.4 * Math.sin(time * 0.47 + p1 - t * 4.6))));
            }
            double wide = k.width * h * w * (0.85 + 0.3 * r.nextDouble());
            double vis = a * (n == 1 ? 1 : 0.85);
            g.line(g.shade, spine, t -> wide * 1.15 * teardrop(t), color, t -> vis * 0.72 * (1 - t * t));
            g.line(g.glow, spine, t -> wide * 2.0 * teardrop(t), deep, t -> vis * 0.45 * (1 - t));
            g.line(g.glow, spine, t -> wide * teardrop(t), color, t -> vis * 0.7 * (1 - 0.8 * t));
            List<V> inner = spine.subList(0, 10);
            g.line(g.glow, inner, t -> wide * 0.6 * teardrop(t), light, t -> vis * 0.75 * (1 - 0.85 * t));
            g.line(g.glow, spine.subList(0, 6), t -> wide * 0.3 * teardrop(t), white, t -> vis * (n == 1 ? 0.95 : 0.55) * (1 - t));
        }
        if (n == 1) {
            // the dim blue cup a candle flame has around its wick
            g.orb(base.add(0, h * 0.06, 0), h * 0.22, Colors.mix(color, 0x3060FF, 0.85 * Colors.warmth(color)), a * 0.5);
        }

        for (int i = 0; i < k.embers; i++) {
            double period = 30 + i % 27;
            double clock = time / period + i * 0.754877;
            long cycle = (long) Math.floor(clock);
            double p = clock - cycle;
            Random r = c.random(i * 7349L + cycle + 99);
            double ang = r.nextDouble() * 2 * Math.PI, out = Math.sqrt(r.nextDouble()) * (k.bed + 0.05) * h;
            double rise = h * (1.1 + 1.3 * r.nextDouble()), wander = r.nextDouble() * 6;
            V now = ember(base, ang, out, rise, wander, h, p), before = ember(base, ang, out, rise, wander, h, Math.max(0, p - 0.035));
            double vis = a * Ctx.smooth(p / 0.08) * Math.pow(1 - p, 1.4) * (0.7 + 0.3 * Math.sin(p * 40 + wander));
            double size = (0.009 + 0.012 * r.nextDouble()) * Math.sqrt(h) * (1 - 0.5 * p);
            int heat = Colors.mix(light, deep, p);
            g.line(g.glow, List.of(now, before), t -> size * (1 - 0.7 * t), heat, t -> vis * (1 - t));
            g.orb(now, size * 4.5, heat, vis * 0.5);
        }

        if (k.smoke) {
            int puffs = 9;
            for (int i = 0; i < puffs; i++) {
                double clock = time / 85 + i / (double) puffs;
                long cycle = (long) Math.floor(clock);
                double p = clock - cycle;
                if (time - p * 85 < 0) {
                    continue;
                }
                Random r = c.random(i * 3571L + cycle + 7);
                double drift = r.nextDouble() * 6;
                V at = base.add(h * 0.35 * p * Math.sin(drift + p * 2.5), h * (0.95 + 2.3 * p), h * 0.35 * p * Math.cos(drift + p * 2));
                g.puff(g.shade, at, h * (0.22 + 0.55 * p), 0x3A3532, 0x1C1917, a * 0.3 * Math.sin(Math.PI * p), drift + p * 3);
            }
        }
    }

    private static V ember(V base, double ang, double out, double rise, double wander, double h, double p) {
        double sway = h * 0.22 * p * Math.sin(wander + p * 7);
        return base.add(Math.cos(ang) * out + sway, h * 0.25 + rise * (1 - Math.pow(1 - p, 1.6)), Math.sin(ang) * out + sway * 0.7);
    }

    /** Full a fifth of the way up, pointed at the top, drawn in a little at the base. */
    private static double teardrop(double t) {
        double rise = 0.55 + 0.45 * Ctx.smooth(t / 0.22);
        return Math.max(0.04, rise * Math.pow(1 - Ctx.smooth((t - 0.18) / 0.82), 0.85));
    }
}
