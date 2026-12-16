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

    /** How close a color is to ordinary fire: 1 at orange, 0 once the hue is 60 degrees away or the color is gray. */
    static double warmth(int color) {
        int r = color >> 16 & 255, g = color >> 8 & 255, b = color & 255;
        int max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b));
        if (max == min) {
            return 0;
        }
        double d = max - min;
        double hue = max == r ? (g - b) / d : max == g ? 2 + (b - r) / d : 4 + (r - g) / d;
        hue = (hue * 60 + 360) % 360;
        double away = Math.abs((hue - 25 + 540) % 360 - 180);
        return Math.max(0, Math.min(1, (60 - away) / 35)) * (d / max);
    }

    /** The cool outer part of a flame of this color. Orange fire goes red; any other color goes to a darker shade of itself. */
    public static int flameDeep(int color) {
        return mix(mix(color, 0x000000, 0.5), mix(color, 0xC00800, 0.6), warmth(color));
    }

    /** The hot inner part of a flame. Orange fire goes yellow ({@code warm}); any other color goes to a lighter tint of itself. */
    public static int flameLight(int color, int warm, double amount) {
        return mix(mix(color, 0xFFFFFF, amount * 0.7), mix(color, warm, amount), warmth(color));
    }

    /** The hottest part of a flame: nearly white, with a little of the flame's color left in it. */
    public static int flameWhite(int color, int warm) {
        return mix(mix(color, 0xFFFFFF, 0.82), warm, warmth(color));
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
