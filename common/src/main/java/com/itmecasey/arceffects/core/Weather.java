package com.itmecasey.arceffects.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Weather at the first anchor, which is where it touches the ground: a lightning strike and a tornado. The spec's radius is
 * how tall it is, in blocks.
 */
final class Weather {
    private Weather() {
    }

    static void register(Map<String, Catalog.Effect> effects, Map<String, Spec> presets) {
        effects.put("lightning_strike", Weather::strike);
        effects.put("tornado", Weather::tornado);
        effects.put("smoke_column", Weather::smoke);
        presets.put("smoke_column", new Spec("smoke_column", "", "", 0, 0x4A4542, 1, 18, 1, 1, 0, 0));
        presets.put("lightning_strike", new Spec("lightning_strike", "", "", 0, 0x9AB8FF, 1, 48, 1, 1, 0, 40));
        presets.put("tornado", new Spec("tornado", "", "", 0, 0x8C8279, 1, 26, 1, 1, 0, 0));
    }

    /** One channel of the bolt. {@code from} is how far down the main channel it splits off, 0 at the cloud. */
    private record Channel(List<V> path, double from, double weight) {
    }

    private static void strike(Canvas g, Ctx c) {
        double h = c.spec().radius(), t = c.time(), w = c.spec().width() * h / 48;
        V ground = c.a();
        Random r = c.random(1);
        V top = ground.add((r.nextDouble() - 0.5) * h * 0.35, h, (r.nextDouble() - 0.5) * h * 0.35);

        List<Channel> channels = new ArrayList<>();
        List<V> main = Paths.jag(top, ground, h * 0.085, 7, r);
        channels.add(new Channel(main, 0, 1));
        for (int i = 0; i < 11; i++) {
            double from = 0.08 + 0.72 * r.nextDouble();
            V start = main.get((int) (from * (main.size() - 1)));
            double reach = h * (0.14 + 0.3 * r.nextDouble()) * (1 - 0.55 * from), ang = r.nextDouble() * 2 * Math.PI;
            V end = start.add(Math.cos(ang) * reach * 0.75, -reach * (0.45 + 0.55 * r.nextDouble()), Math.sin(ang) * reach * 0.75);
            List<V> branch = Paths.jag(start, end, reach * 0.11, 5, r);
            double weight = 0.2 + 0.25 * r.nextDouble();
            channels.add(new Channel(branch, from, weight));
            for (int k = 0; k < 2; k++) {
                V mid = branch.get(branch.size() / 4 + r.nextInt(branch.size() / 2));
                double twig = reach * (0.25 + 0.25 * r.nextDouble()), a2 = r.nextDouble() * 2 * Math.PI;
                channels.add(new Channel(Paths.jag(mid, mid.add(Math.cos(a2) * twig * 0.8, -twig * 0.7, Math.sin(a2) * twig * 0.8), twig * 0.12, 4, r),
                        from + 0.08, weight * 0.45));
            }
        }

        double leader = 7;
        double a = c.fade();
        if (t < leader) {
            // the stepped leader: dim, growing downward in jerks
            double reached = Math.floor(t / leader * 9 + 1) / 9;
            for (Channel ch : channels) {
                double span = ch.weight == 1 ? 1 : 0.35, grown = Math.min(1, (reached - ch.from) / span);
                if (grown <= 0.02) {
                    continue;
                }
                List<V> part = ch.path.subList(0, Math.max(2, (int) (ch.path.size() * grown)));
                g.line(g.glow, part, s -> 0.16 * w * ch.weight, Colors.deep(c.color()), s -> a * 0.35);
                g.line(g.glow, part, s -> 0.05 * w * ch.weight, c.color(), s -> a * 0.6);
            }
            return;
        }

        // the return stroke, then two weaker strokes down the same channel
        double since = t - leader;
        double power = Math.max(Math.exp(-since / 4.5), Math.max(0.75 * pulse(since, 9), 0.5 * pulse(since, 17)));
        double bright = a * power, glowing = a * Math.max(0, 1 - since / 30);
        for (Channel ch : channels) {
            boolean trunk = ch.weight == 1;
            // branches only really light up on the first stroke
            double b = trunk ? bright : a * Math.exp(-since / 3.2);
            double base = ch.weight;
            java.util.function.DoubleUnaryOperator width = s -> base * w * (trunk ? 1 - 0.25 * s : 1 - 0.85 * s);
            g.line(g.shade, ch.path, s -> 0.75 * width.applyAsDouble(s), Colors.deep(c.color()), s -> b * 0.28);
            g.line(g.glow, ch.path, s -> 1.7 * width.applyAsDouble(s), Colors.deep(c.color()), s -> b * 0.32);
            g.line(g.glow, ch.path, s -> 0.55 * width.applyAsDouble(s), c.color(), s -> b * 0.75);
            g.line(g.glow, ch.path, s -> 0.17 * width.applyAsDouble(s), Colors.hot(c.color()), s -> Math.min(1, b * 1.4));
            if (trunk) {
                g.line(g.glow, ch.path, s -> 0.07 * w, c.color(), s -> glowing * 0.3);
            }
        }
        g.orb(top, h * 0.55, Colors.deep(c.color()), bright * 0.55);
        g.spark(ground.add(0, 0.4, 0), h * 0.16, c.color(), bright);
        V x = new V(1, 0, 0), z = new V(0, 0, 1);
        double e = 1 - Math.pow(1 - Math.min(1, since / 14), 3), ring = a * Math.pow(Math.max(0, 1 - since / 14), 1.5);
        g.ring(ground.add(0, 0.06, 0), x, z, h * 0.2 * e, h * 0.035, c.color(), ring);
        for (int i = 0; i < 40; i++) {
            Random sr = c.random(i * 577L + 9);
            double life = 10 + 16 * sr.nextDouble(), q = since / life;
            if (q >= 1) {
                continue;
            }
            double ang = sr.nextDouble() * 2 * Math.PI, out = 0.12 + 0.4 * sr.nextDouble(), up = 0.15 + 0.5 * sr.nextDouble();
            V now = spark(ground, ang, out, up, since), before = spark(ground, ang, out, up, Math.max(0, since - 1.5));
            g.stroke(List.of(now, before), c.color(), s -> 0.045 * (1 - 0.8 * s), s -> a * (1 - q) * (1 - s));
        }
    }

    private static double pulse(double since, double at) {
        double d = since - at;
        return d < 0 ? 0 : Math.exp(-d / 2.6);
    }

    private static V spark(V from, double ang, double out, double up, double t) {
        return from.add(Math.cos(ang) * out * t, Math.max(0.03, up * t - 0.028 * t * t), Math.sin(ang) * out * t);
    }

    /** Smoke that climbs from a point, rolls over as it rises, spreads and drifts off at the top. */
    private static void smoke(Canvas g, Ctx c) {
        double h = c.spec().radius(), t = c.time(), w = c.spec().width(), a = c.fade();
        int color = c.color(), dark = Colors.mix(color, 0x000000, 0.5), pale = Colors.mix(color, 0xFFFFFF, 0.22);
        double travel = 90 + h * 5;
        int puffs = (int) Math.min(420, 120 + h * 7);
        for (int i = 0; i < puffs; i++) {
            double clock = t / travel + i / (double) puffs;
            long cycle = (long) Math.floor(clock);
            double p = clock - cycle;
            if (t - p * travel < 0) {
                continue;
            }
            Random r = c.random(i * 7723L + cycle);
            double u = 1 - Math.pow(1 - p, 1.5);
            double spread = h * (0.025 + 0.2 * Math.pow(u, 1.3)) * w;
            double ang = r.nextDouble() * 2 * Math.PI + p * (r.nextDouble() - 0.5) * 5, out = spread * Math.sqrt(r.nextDouble());
            double lean = h * 0.22 * u * u;
            V pos = c.a().add(Math.cos(ang) * out + lean * (0.8 + 0.2 * Math.sin(t * 0.013 + u * 4)), u * h,
                    Math.sin(ang) * out + lean * 0.3 * Math.sin(t * 0.017 + u * 3));
            double size = (h * 0.035 + spread * 0.75) * (0.75 + 0.5 * r.nextDouble());
            double vis = a * Ctx.smooth(p / 0.05) * Ctx.smooth((1 - p) / 0.35);
            g.puff(g.shade, pos, size, Colors.mix(dark, pale, r.nextDouble()), dark, vis * 0.6, r.nextDouble() * 6 + p * 4);
        }
    }

    private static void tornado(Canvas g, Ctx c) {
        double h = c.spec().radius(), t = c.time(), w = c.spec().width(), a = c.fade();
        V ground = c.a();
        int color = c.color();
        int dark = Colors.mix(color, 0x0E0D0C, 0.55), pale = Colors.mix(color, 0xD8D2CA, 0.35);

        int puffs = 520;
        for (int i = 0; i < puffs; i++) {
            Random r = c.random(i * 8191L + 1);
            double u = Math.pow(r.nextDouble(), 0.85);
            double rad = funnel(u, h) * w * (0.55 + 0.45 * r.nextDouble());
            double ang = r.nextDouble() * 2 * Math.PI + t * (0.2 - 0.11 * u);
            V pos = axis(ground, u, h, t).add(Math.cos(ang) * rad, 0, Math.sin(ang) * rad);
            double size = h * (0.028 + 0.075 * u) * (0.8 + 0.5 * r.nextDouble()) * Math.sqrt(w);
            double band = 0.5 + 0.5 * Math.sin(u * 26 - ang * 2);
            int inner = Colors.mix(dark, pale, band * (0.35 + 0.5 * r.nextDouble()));
            g.puff(g.shade, pos, size, inner, dark, a * 0.5, r.nextDouble() * 6 + t * 0.02);
        }

        // wind streaks wrapping the funnel
        for (int i = 0; i < 26; i++) {
            Random r = c.random(i * 131L + 7);
            double u0 = r.nextDouble() * 0.82, ang0 = r.nextDouble() * 2 * Math.PI + t * 0.22;
            List<V> streak = new ArrayList<>();
            for (int k = 0; k <= 24; k++) {
                double s = k / 24.0, u = u0 + 0.16 * s, ang = ang0 + s * 2.6, rad = funnel(u, h) * w * 1.06;
                streak.add(axis(ground, u, h, t).add(Math.cos(ang) * rad, 0, Math.sin(ang) * rad));
            }
            g.line(g.shade, streak, s -> h * 0.012 * Math.sin(Math.PI * s), pale, s -> a * 0.42 * Math.sin(Math.PI * s));
        }

        // the cloud it hangs from
        for (int i = 0; i < 90; i++) {
            Random r = c.random(i * 3301L + 3);
            double out = h * 0.85 * Math.sqrt(r.nextDouble()) * w, ang = r.nextDouble() * 2 * Math.PI + t * 0.035;
            V pos = axis(ground, 1, h, t).add(Math.cos(ang) * out, h * (0.01 + 0.13 * r.nextDouble()), Math.sin(ang) * out);
            g.puff(g.shade, pos, h * (0.14 + 0.14 * r.nextDouble()), Colors.mix(dark, color, 0.3 + 0.4 * r.nextDouble()), dark, a * 0.55, i + t * 0.01);
        }

        // dust kicked up where it touches down
        for (int i = 0; i < 80; i++) {
            Random r = c.random(i * 911L + 5);
            double u = r.nextDouble(), ang = r.nextDouble() * 2 * Math.PI + t * 0.13;
            double out = h * (0.07 + 0.3 * u) * w;
            V pos = ground.add(Math.cos(ang) * out, h * (0.015 + 0.1 * r.nextDouble() * (1 - 0.5 * u)), Math.sin(ang) * out);
            g.puff(g.shade, pos, h * (0.05 + 0.06 * u), Colors.mix(pale, 0xA89478, 0.6), Colors.mix(color, 0x6A5B48, 0.6), a * 0.46 * (1 - 0.6 * u), i + t * 0.04);
        }

        // debris in orbit
        for (int i = 0; i < 70; i++) {
            Random r = c.random(i * 6007L + 11);
            double u = Math.pow(r.nextDouble(), 1.5) * 0.75;
            double rad = (funnel(u, h) * (1.15 + 0.9 * r.nextDouble()) + h * 0.03) * w;
            double ang = r.nextDouble() * 2 * Math.PI + t * (0.17 - 0.08 * u);
            V pos = axis(ground, u, h, t).add(Math.cos(ang) * rad, h * 0.03 * Math.sin(t * 0.07 + i), Math.sin(ang) * rad);
            double size = h * (0.006 + 0.011 * r.nextDouble()), spin = t * 0.3 + i;
            V p = new V(Math.cos(spin) * size, Math.sin(spin) * size, 0), q = new V(0, Math.cos(spin) * size * 0.7, Math.sin(spin) * size);
            int chip = r.nextDouble() < 0.5 ? 0x4A3724 : 0x55565A;
            g.shadeFace(pos.add(p), pos.add(q), pos.sub(p), pos.sub(q), chip, a, a, a, a);
        }
    }

    /** Where the middle of the funnel is at a height, 0 at the ground and 1 at the cloud. It leans and snakes. */
    private static V axis(V ground, double u, double h, double t) {
        double sway = h * 0.085 * u;
        return ground.add(sway * (Math.sin(t * 0.021 + u * 3.1) + 0.5 * Math.sin(t * 0.047 + u * 6.3)), u * h,
                sway * (Math.cos(t * 0.017 + u * 2.6) + 0.4 * Math.sin(t * 0.039 + u * 5.1)));
    }

    private static double funnel(double u, double h) {
        return h * (0.035 + 0.075 * u + 0.36 * Math.pow(u, 3));
    }
}
