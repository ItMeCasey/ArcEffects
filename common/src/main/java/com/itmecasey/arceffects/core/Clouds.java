package com.itmecasey.arceffects.core;

import java.util.Map;
import java.util.Random;

/** A generated cloud layer. What it looks like is a {@link Style}; {@link #draw} fills the sky around the camera. */
public final class Clouds {
    private Clouds() {
    }

    /**
     * @param height altitude of the layer, in blocks
     * @param coverage 0 is clear sky, 1 is solid cloud
     * @param size width of an average cloud, in blocks
     * @param color color of the clouds in fair weather
     * @param rainColor what they turn as rain sets in
     * @param stormColor what they turn in a thunderstorm
     * @param speed drift, in blocks per second
     * @param swirl 0 is still; higher makes each cloud churn and turn faster
     * @param flicker 0 is none; higher lights clouds up from inside now and then
     */
    public record Style(double height, double coverage, double size, int color, int rainColor, int stormColor,
                        double speed, double swirl, double flicker) {
        public Style height(double v) {
            return new Style(v, coverage, size, color, rainColor, stormColor, speed, swirl, flicker);
        }

        public Style coverage(double v) {
            return new Style(height, v, size, color, rainColor, stormColor, speed, swirl, flicker);
        }

        public Style size(double v) {
            return new Style(height, coverage, v, color, rainColor, stormColor, speed, swirl, flicker);
        }

        public Style colors(int fair, int rain, int storm) {
            return new Style(height, coverage, size, fair, rain, storm, speed, swirl, flicker);
        }

        public Style speed(double v) {
            return new Style(height, coverage, size, color, rainColor, stormColor, v, swirl, flicker);
        }

        public Style swirl(double v) {
            return new Style(height, coverage, size, color, rainColor, stormColor, speed, v, flicker);
        }

        public Style flicker(double v) {
            return new Style(height, coverage, size, color, rainColor, stormColor, speed, swirl, v);
        }
    }

    public static final Map<String, Style> PRESETS = Map.of(
            "fluffy", new Style(150, 0.38, 46, 0xFFFFFF, 0x8E98A6, 0x4A505C, 1.6, 0.4, 0),
            "overcast", new Style(140, 0.78, 64, 0xD9DEE5, 0x767F8C, 0x3C414C, 2.2, 0.6, 0),
            "storm", new Style(135, 0.72, 70, 0x596070, 0x454B58, 0x2B2F39, 4.5, 2.2, 1),
            "sunset", new Style(150, 0.42, 52, 0xFFB08A, 0xA0788C, 0x54424F, 1.4, 0.5, 0),
            "swirl", new Style(145, 0.5, 58, 0xF2F4FF, 0x8089A0, 0x3E4354, 2.0, 3.5, 0),
            "wispy", new Style(195, 0.24, 82, 0xF7FAFF, 0x9BA6B8, 0x525A6B, 1.2, 1.1, 0));

    /**
     * @param ticks world time in ticks, with the partial tick
     * @param phase the clock the clouds churn on, in ticks
     * @param drift how far the clouds have blown, in blocks
     * @param opacity 0 to 1, less than 1 while the clouds ease in or out
     * @param rain 0 to 1, how hard it is raining
     * @param thunder 0 to 1, how much of a thunderstorm it is
     * @param daylight 0 at night to 1 at noon
     * @param range how far out to draw individual clouds, in blocks; the deck behind them always reaches the horizon
     */
    public static void draw(Canvas g, Style s, double ticks, double phase, double drift, double opacity, double rain, double thunder, double daylight, double range) {
        V cam = g.camera();
        double cell = s.size * 1.35, t = phase * 0.004 * s.swirl;
        int base = Colors.mix(Colors.mix(s.color, s.rainColor, clamp(rain)), s.stormColor, clamp(thunder));
        double coverage = clamp(s.coverage + 0.3 * rain + 0.15 * thunder);
        double light = 0.12 + 0.88 * clamp(daylight);
        deck(g, s, ticks, phase, drift, opacity, base, coverage, light, range * 1.15);
        // individual clouds only add depth overhead; past that the deck does the job for a fraction of the cost
        range = Math.min(range, 150);
        int x0 = (int) Math.floor((cam.x() - drift - range) / cell), x1 = (int) Math.floor((cam.x() - drift + range) / cell);
        int z0 = (int) Math.floor((cam.z() - range) / cell), z1 = (int) Math.floor((cam.z() + range) / cell);
        for (int cx = x0; cx <= x1; cx++) {
            for (int cz = z0; cz <= z1; cz++) {
                Random r = new Random(cx * 341873128712L + cz * 132897987541L);
                double roll = r.nextDouble();
                double presence = Ctx.smooth((coverage - roll) / 0.12);
                if (presence <= 0.01) {
                    continue;
                }
                double px = (cx + r.nextDouble()) * cell + drift, pz = (cz + r.nextDouble()) * cell;
                double far = Math.hypot(px - cam.x(), pz - cam.z());
                double alpha = opacity * presence * (1 - Ctx.smooth((far - range * 0.62) / (range * 0.38)));
                if (alpha <= 0.02) {
                    continue;
                }
                double size = s.size * (0.65 + 0.8 * r.nextDouble());
                double glow = 0;
                if (s.flicker > 0) {
                    double clock = ticks / 70 + r.nextDouble() * 9, p = clock - Math.floor(clock);
                    Random strike = new Random((long) Math.floor(clock) * 7919 + cx * 31L + cz);
                    if (strike.nextDouble() < 0.14 * s.flicker && p < 0.16) {
                        glow = Math.pow(1 - p / 0.16, 2) * (0.6 + 0.4 * Math.sin(p * 190));
                    }
                }
                int puffs = 9;
                double turn = t * (r.nextBoolean() ? 1 : -1);
                for (int i = 0; i < puffs; i++) {
                    double tier = i == 0 ? 0.55 : i < 5 ? 0.12 + 0.18 * r.nextDouble() : 0.42 + 0.48 * r.nextDouble();
                    double spread = tier > 0.45 ? 0.22 : 0.36;
                    double out = i == 0 ? 0 : size * (0.10 + spread * r.nextDouble());
                    double ang = r.nextDouble() * 2 * Math.PI + turn * (1.4 - out / size);
                    double churn = Math.min(1, s.swirl) * size * 0.05;
                    V pos = new V(px + Math.cos(ang) * out + churn * Math.sin(t * 2.1 + i),
                            s.height + size * (0.04 + 0.62 * tier * (1 - 0.45 * out / size)) + churn * 0.5 * Math.sin(t * 1.6 + i * 2),
                            pz + Math.sin(ang) * out + churn * Math.cos(t * 1.7 + i));
                    double rad = size * (0.28 + 0.22 * r.nextDouble()) * (i == 0 ? 1.28 : tier > 0.45 ? 0.88 : 1.04);
                    double shadeAmount = (0.64 + 0.36 * tier) * (0.86 + 0.14 * r.nextDouble());
                    int inner = Colors.mix(0x000000, base, clamp(light * shadeAmount));
                    int outer = Colors.mix(0x000000, base, clamp(light * shadeAmount * 0.78));
                    g.puff(g.sky, pos, rad, inner, outer, alpha * 0.74, ang + t, false);
                    if (glow > 0 && i < 4) {
                        g.puff(g.sky, pos, rad * 0.9, 0xDDE6FF, 0x7A8CFF, alpha * glow * 0.7, ang, false);
                    }
                }
            }
        }
    }

    private static final int SECTORS = 96, RINGS = 44;
    private static final V[][][] AT = new V[2][RINGS + 1][SECTORS];
    private static final int[][][] RGB = new int[2][RINGS + 1][SECTORS];
    private static final double[][][] ALPHA = new double[2][RINGS + 1][SECTORS];
    private static Style sampledStyle;
    private static double sampledTicks, sampledX, sampledZ, sampledCoverage, sampledLight;
    private static int sampledBase;
    private static final double HORIZON = 5200;

    /**
     * The layer that fills the sky to the horizon. It is a disc of rings around the camera that get wider with distance, so
     * detail is spent overhead where it can be seen and the whole thing is a few thousand quads. Density comes from noise
     * sampled in world space, so it drifts over the player instead of following them.
     */
    private static void deck(Canvas g, Style s, double ticks, double phase, double drift, double opacity, int base, double coverage, double light, double maxDistance) {
        V cam = g.camera();
        // lightning inside the clouds is short, so it is followed every tick; everything else drifts slowly
        double every = s.flicker > 0 && ticks / 55 - Math.floor(ticks / 55) < 0.22 ? 1 : 5;
        boolean fresh = !s.equals(sampledStyle) || Math.abs(ticks - sampledTicks) >= every
                || Math.abs(cam.x() - sampledX) > 4 || Math.abs(cam.z() - sampledZ) > 4
                || base != sampledBase || Math.abs(coverage - sampledCoverage) > 0.01 || Math.abs(light - sampledLight) > 0.01;
        if (fresh) {
            sampledStyle = s;
            sampledTicks = ticks;
            sampledX = cam.x();
            sampledZ = cam.z();
            sampledBase = base;
            sampledCoverage = coverage;
            sampledLight = light;
            sample(s, ticks, phase, drift, base, coverage, light, cam);
        }
        V[] corners = new V[4];
        int[] colors = new int[4];
        double[] alphas = new double[4];
        for (int layer = 0; layer < 2; layer++) {
            V[][] at = AT[layer];
            int[][] rgb = RGB[layer];
            double[][] alpha = ALPHA[layer];
            for (int i = 0; i < RINGS; i++) {
                for (int j = 0; j < SECTORS; j++) {
                    int k = (j + 1) % SECTORS;
                    int i1 = i + 1;
                    corners[0] = at[i][j];
                    corners[1] = at[i1][j];
                    corners[2] = at[i1][k];
                    corners[3] = at[i][k];
                    colors[0] = rgb[i][j];
                    colors[1] = rgb[i1][j];
                    colors[2] = rgb[i1][k];
                    colors[3] = rgb[i][k];
                    alphas[0] = opacity * alpha[i][j];
                    alphas[1] = opacity * alpha[i1][j];
                    alphas[2] = opacity * alpha[i1][k];
                    alphas[3] = opacity * alpha[i][k];
                    g.skyFace(corners, colors, alphas, maxDistance);
                }
            }
        }
    }

    private static void sample(Style s, double ticks, double phase, double drift, int base, double coverage, double light, V cam) {
        double t = phase * 0.0016 * (0.3 + s.swirl), scale = 1 / (s.size * 4.2);
        for (int layer = 0; layer < 2; layer++) {
            double y = s.height + layer * s.size * 0.62;
            V[][] at = AT[layer];
            int[][] rgb = RGB[layer];
            double[][] alpha = ALPHA[layer];
            for (int i = 0; i <= RINGS; i++) {
                double f = i / (double) RINGS, r = HORIZON * Math.pow(f, 2.4);
                for (int j = 0; j < SECTORS; j++) {
                    double ang = 2 * Math.PI * j / SECTORS, x = cam.x() + Math.cos(ang) * r, z = cam.z() + Math.sin(ang) * r;
                    double nx = (x - drift) * scale + layer * 5.3, nz = z * scale + layer * 2.9;
                    double wx = noise(nx * 0.7 + t, nz * 0.7 + 4.1), wz = noise(nx * 0.7 + 8.7, nz * 0.7 - t);
                    double warp = 0.5 + 0.55 * s.swirl;
                    nx += warp * wx;
                    nz += warp * wz;
                    double n = 0.57 * noise(nx, nz) + 0.29 * noise(nx * 2.1 + 3, nz * 2.1) + 0.14 * noise(nx * 4.3, nz * 4.3 + 7);
                    double edge = 0.72 - 0.5 * coverage;
                    double density = Ctx.smooth((n - edge) / 0.17);
                    double fade = 1 - Ctx.smooth((f - 0.82) / 0.18);
                    double shade = light * (0.98 - 0.3 * Ctx.smooth((n - edge - 0.1) / 0.3)) * (layer == 0 ? 0.88 : 1);
                    int color = Colors.mix(0x000000, base, clamp(shade));
                    if (s.flicker > 0) {
                        double clock = ticks / 55, p = clock - Math.floor(clock);
                        double spot = noise(nx * 0.8 + Math.floor(clock) * 13.7, nz * 0.8);
                        if (p < 0.2) {
                            color = Colors.mix(color, 0xC8D4FF, clamp((spot - 0.66) * 5 * s.flicker) * Math.pow(1 - p / 0.2, 2));
                        }
                    }
                    at[i][j] = new V(x, y, z);
                    rgb[i][j] = color;
                    alpha[i][j] = density * fade * (layer == 0 ? 0.82 : 0.6);
                }
            }
        }
    }

    private static double noise(double x, double z) {
        int ix = (int) Math.floor(x), iz = (int) Math.floor(z);
        double fx = Ctx.smooth(x - ix), fz = Ctx.smooth(z - iz);
        double top = hash(ix, iz) + (hash(ix + 1, iz) - hash(ix, iz)) * fx;
        double bottom = hash(ix, iz + 1) + (hash(ix + 1, iz + 1) - hash(ix, iz + 1)) * fx;
        return top + (bottom - top) * fz;
    }

    private static double hash(int x, int z) {
        int h = x * 374761393 + z * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xFFFF) / 65535.0;
    }

    private static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }
}
