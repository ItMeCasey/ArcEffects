package com.itmecasey.arceffects.core;

/**
 * The rectangles of a screen flash: colored light flowing in from the edges of the screen, deeper in some places than
 * others, and always drifting. Every rectangle is a separate GUI element to the game, and some versions compare each new
 * element with all the ones before it, so there must never be many: the grid grows with the screen, and cells in a row
 * that come out the same strength are one rectangle.
 */
public final class EdgeFlash {
    public interface Out {
        void fill(int x0, int y0, int x1, int y1, int argb);
    }

    /** Cells across the short side of the screen. */
    private static final int CELLS = 135;
    /** Alphas are rounded to multiples of this, which is too fine to see and lets neighbors merge. */
    private static final int STEP = 4;

    private EdgeFlash() {
    }

    /**
     * @param w width of the screen in GUI pixels
     * @param h height of the screen in GUI pixels
     * @param t drift of the pattern
     * @param peak strength, 0 is nothing
     */
    public static void draw(int w, int h, double t, double peak, int rgb, Out out) {
        int shorter = Math.min(w, h), cell = Math.max(2, (shorter + CELLS - 1) / CELLS);
        double base = shorter * 0.2, reach = base * 1.75, scale = 5.0 / shorter;
        rgb &= 0xFFFFFF;
        for (int y = 0; y < h; y += cell) {
            int from = 0, run = 0;
            for (int x = 0; x < w; x += cell) {
                int alpha = x > reach && x < w - reach && y > reach && y < h - reach ? 0 : alpha(x, y, w, h, base, scale, t, peak);
                if (alpha != run) {
                    if (run > 0) {
                        out.fill(from, y, x, Math.min(h, y + cell), run << 24 | rgb);
                    }
                    from = x;
                    run = alpha;
                }
            }
            if (run > 0) {
                out.fill(from, y, w, Math.min(h, y + cell), run << 24 | rgb);
            }
        }
    }

    private static int alpha(int x, int y, int w, int h, double base, double scale, double t, double peak) {
        double nx = x * scale, ny = y * scale;
        // the noise is sampled through another noise, which is what makes it swirl instead of slide
        double wx = noise(nx + t, ny + 7.3), wy = noise(nx + 3.1, ny - t);
        double n = 0.65 * noise(nx + 1.6 * wx, ny + 1.6 * wy - t * 0.7) + 0.35 * noise(nx * 2.3 - t * 1.3, ny * 2.3 + 1.6 * wx);
        double edge = smoothMin(smoothMin(x, w - x, base * 0.35), smoothMin(y, h - y, base * 0.35), base * 0.35);
        double depth = base * (0.25 + 1.5 * n);
        double f = 1 - Math.max(0, edge) / depth;
        if (f <= 0) {
            return 0;
        }
        int alpha = (int) (255 * peak * f * f * (3 - 2 * f) * (0.55 + 0.75 * n));
        return Math.min(255, (alpha + STEP / 2) / STEP * STEP);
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
