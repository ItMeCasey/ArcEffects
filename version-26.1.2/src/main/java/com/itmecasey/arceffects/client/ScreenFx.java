package com.itmecasey.arceffects.client;

import com.itmecasey.arceffects.net.ScreenPayload;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Camera shake, recoil, FOV kick and edge flashes on this client. The loader's hooks ask it for the current values. */
public final class ScreenFx {
    private record Active(ScreenPayload fx, long start) {
    }

    private static final List<Active> ACTIVE = new ArrayList<>();

    private ScreenFx() {
    }

    public static void add(ScreenPayload fx) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != null && fx.ticks() > 0 && ACTIVE.size() < 64) {
            ACTIVE.add(new Active(fx, minecraft.level.getGameTime()));
            if (fx.kind() == ScreenPayload.HIT_MARKER) {
                int surface = (int) fx.amount();
                EffectSound.ui(surface == 1 ? "hit_marker_cloth" : surface == 2 ? "hit_marker_metal" : surface == 3 ? "hit_marker_shield" : "hit_marker");
            }
        }
    }

    private static double now() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.level == null ? Double.MAX_VALUE : minecraft.level.getGameTime() + minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
    }

    /** Extra yaw, pitch and roll in degrees. */
    public static float[] angles() {
        float[] out = new float[3];
        double now = now();
        ACTIVE.removeIf(a -> now - a.start >= a.fx.ticks());
        for (Active a : ACTIVE) {
            double p = Math.max(0, (now - a.start) / a.fx.ticks());
            float amount = a.fx.amount();
            if (a.fx.kind() == ScreenPayload.SHAKE) {
                double fall = amount * (1 - p) * (1 - p);
                out[0] += (float) (Math.sin(now * 2.7) * fall * 0.6);
                out[1] += (float) (Math.sin(now * 3.9 + 1.3) * fall);
                out[2] += (float) (Math.sin(now * 3.1 + 2.1) * fall * 0.8);
            } else if (a.fx.kind() == ScreenPayload.RECOIL) {
                out[1] -= (float) (amount * Math.sin(Math.PI * Math.sqrt(p)) * (1 - p));
            }
        }
        return out;
    }

    public static float fov() {
        float out = 0;
        double now = now();
        for (Active a : ACTIVE) {
            double p = (now - a.start) / a.fx.ticks();
            if (a.fx.kind() == ScreenPayload.FOV && p >= 0 && p < 1) {
                out += (float) (a.fx.amount() * Math.sin(Math.PI * Math.sqrt(p)));
            }
        }
        return out;
    }

    /** Colored light flowing in from the edges of the screen, deeper in some places than others, and always drifting. */
    public static void draw(GuiGraphicsExtractor g) {
        double now = now();
        for (Active a : ACTIVE) {
            double p = (now - a.start) / a.fx.ticks();
            if (a.fx.kind() == ScreenPayload.HIT_MARKER && p >= 0 && p < 1) {
                hitMarker(g, p, a.fx.color() & 0xFFFFFF);
            }
            if (a.fx.kind() != ScreenPayload.FLASH || p < 0 || p >= 1) {
                continue;
            }
            int w = g.guiWidth(), h = g.guiHeight(), cell = 2;
            double base = Math.min(w, h) * 0.2, reach = base * 1.75, t = now * 0.035;
            double peak = Math.min(1, a.fx.amount()) * Math.min(1, (now - a.start) / 2) * Math.pow(1 - p, 1.3) * 1.15;
            int rgb = a.fx.color() & 0xFFFFFF;
            double scale = 5.0 / Math.min(w, h);
            for (int y = 0; y < h; y += cell) {
                for (int x = 0; x < w; x += cell) {
                    if (x > reach && x < w - reach && y > reach && y < h - reach) {
                        continue;
                    }
                    double nx = x * scale, ny = y * scale;
                    // the noise is sampled through another noise, which is what makes it swirl instead of slide
                    double wx = noise(nx + t, ny + 7.3), wy = noise(nx + 3.1, ny - t);
                    double n = 0.65 * noise(nx + 1.6 * wx, ny + 1.6 * wy - t * 0.7) + 0.35 * noise(nx * 2.3 - t * 1.3, ny * 2.3 + 1.6 * wx);
                    double edge = smoothMin(smoothMin(x, w - x, base * 0.35), smoothMin(y, h - y, base * 0.35), base * 0.35);
                    double depth = base * (0.25 + 1.5 * n);
                    double f = 1 - Math.max(0, edge) / depth;
                    if (f <= 0) {
                        continue;
                    }
                    int alpha = (int) (255 * peak * f * f * (3 - 2 * f) * (0.55 + 0.75 * n));
                    if (alpha > 1) {
                        g.fill(x, y, x + cell, y + cell, Math.min(255, alpha) << 24 | rgb);
                    }
                }
            }
        }
    }

    private static void hitMarker(GuiGraphicsExtractor g, double p, int rgb) {
        int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2;
        double pop = 1 - Math.pow(1 - Math.min(1, p / 0.3), 3);
        int from = 4 + (int) Math.round(2 * pop), to = from + 6;
        int alpha = (int) (255 * (1 - Math.max(0, (p - 0.55) / 0.45)));
        if (alpha < 4) {
            return;
        }
        // the whole outline first, then the color on top of it
        for (int pass = 0; pass < 2; pass++) for (int i = from; i < to; i++) {
            for (int sx = -1; sx <= 1; sx += 2) {
                for (int sy = -1; sy <= 1; sy += 2) {
                    int x = cx + sx * i - (sx < 0 ? 1 : 0), y = cy + sy * i - (sy < 0 ? 1 : 0);
                    if (pass == 0) {
                        g.fill(x - 1, y - 1, x + 2, y + 2, alpha / 6 << 24);
                    } else {
                        g.fill(x, y, x + 1, y + 1, alpha << 24 | rgb);
                    }
                }
            }
        }
    }

    private static double smoothMin(double a, double b, double k) {
        double h = Math.max(0, k - Math.abs(a - b)) / k;
        return Math.min(a, b) - h * h * k * 0.25;
    }

    /** Smooth value noise, 0 to 1. */
    private static double noise(double x, double y) {
        int ix = (int) Math.floor(x), iy = (int) Math.floor(y);
        double fx = x - ix, fy = y - iy;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        double top = hash(ix, iy) + (hash(ix + 1, iy) - hash(ix, iy)) * fx;
        double bottom = hash(ix, iy + 1) + (hash(ix + 1, iy + 1) - hash(ix, iy + 1)) * fx;
        return top + (bottom - top) * fy;
    }

    private static double hash(int x, int y) {
        int h = x * 374761393 + y * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xFFFF) / 65535.0;
    }
}
