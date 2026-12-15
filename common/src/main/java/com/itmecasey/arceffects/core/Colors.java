package com.itmecasey.arceffects.core;

/** Derives a whole palette from the one color a caller picks. */
public final class Colors {
    private Colors() {
    }

    public static int mix(int a, int b, double t) {
        int r = (int) ((a >> 16 & 255) * (1 - t) + (b >> 16 & 255) * t);
        int g = (int) ((a >> 8 & 255) * (1 - t) + (b >> 8 & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return r << 16 | g << 8 | bl;
    }

    /** The near-white center of a stroke. */
    public static int hot(int color) {
        return mix(color, 0xFFFFFF, 0.78);
    }

    /** The saturated, darker outer color of a stroke. */
    public static int deep(int color) {
        int r = color >> 16 & 255, g = color >> 8 & 255, b = color & 255;
        int min = Math.min(r, Math.min(g, b));
        r = (int) ((r - min * 0.6) * 0.82);
        g = (int) ((g - min * 0.6) * 0.82);
        b = (int) ((b - min * 0.6) * 0.82);
        return r << 16 | g << 8 | b;
    }
}
