package com.itmecasey.arceffects.client;

import com.itmecasey.arceffects.core.EdgeFlash;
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
            double t = now * 0.035;
            double peak = Math.min(1, a.fx.amount()) * Math.min(1, (now - a.start) / 2) * Math.pow(1 - p, 1.3) * 1.15;
            // the game compares each new element with every earlier one in its stratum, so the rectangles get short strata
            int[] placed = new int[1];
            g.nextStratum();
            EdgeFlash.draw(g.guiWidth(), g.guiHeight(), t, peak, a.fx.color(), (x0, y0, x1, y1, argb) -> {
                if (++placed[0] % 256 == 0) {
                    g.nextStratum();
                }
                g.fill(x0, y0, x1, y1, argb);
            });
            g.nextStratum();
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
}
