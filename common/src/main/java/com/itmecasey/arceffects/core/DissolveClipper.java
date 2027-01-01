package com.itmecasey.arceffects.core;

/**
 * Clips 4-vertex quads against a horizontal plane {@code up . v <= cut} and tints vertices near the cut edge toward
 * the effect's hot energy color with emissive fullbright light. Uses fixed scratch arrays for zero per-frame allocations.
 */
public final class DissolveClipper {
    public interface Sink {
        void vertex(float x, float y, float z, int argb, float u, float v, int overlay, int light, float nx, float ny, float nz);
    }

    /** Rim glow band thickness in blocks below the scan plane. */
    public static final float RIM_WIDTH = 0.09f;
    private static final int FULLBRIGHT = 240;

    private final float[] inX = new float[4], inY = new float[4], inZ = new float[4];
    private final float[] inU = new float[4], inV = new float[4];
    private final float[] inNX = new float[4], inNY = new float[4], inNZ = new float[4];
    private final int[] inColor = new int[4], inOverlay = new int[4], inLight = new int[4];
    private final float[] inH = new float[4];

    private final float[] outX = new float[6], outY = new float[6], outZ = new float[6];
    private final float[] outU = new float[6], outV = new float[6];
    private final float[] outNX = new float[6], outNY = new float[6], outNZ = new float[6];
    private final int[] outColor = new int[6], outOverlay = new int[6], outLight = new int[6];

    private float upX = 0f, upY = 1f, upZ = 0f;
    private float cut;
    private int rimRgb;
    private boolean showRim;
    private int count;

    /** Normalized [0..1] height of the solid cut plane, matching {@link Attached}'s scan-plane motion. */
    public static float planeFor(boolean materialize, double progress) {
        double raw = materialize ? progress / 0.75 : 1.0 - progress / 0.75;
        return (float) Math.max(0.0, Math.min(1.0, raw));
    }

    public static int hotRimColor(int effectRgb) {
        return Colors.mix(effectRgb, 0xFFFFFF, 0.45);
    }

    public DissolveClipper configure(float upX, float upY, float upZ, float cut, int rimRgb, boolean showRim) {
        this.upX = upX;
        this.upY = upY;
        this.upZ = upZ;
        this.cut = cut;
        this.rimRgb = rimRgb;
        this.showRim = showRim;
        this.count = 0;
        return this;
    }

    public void resetQuad() {
        this.count = 0;
    }

    public void pushVertex(float x, float y, float z, int argb, float u, float v, int overlay, int light,
                           float nx, float ny, float nz, Sink sink) {
        int i = count;
        inX[i] = x;
        inY[i] = y;
        inZ[i] = z;
        inColor[i] = argb;
        inU[i] = u;
        inV[i] = v;
        inOverlay[i] = overlay;
        inLight[i] = light;
        inNX[i] = nx;
        inNY[i] = ny;
        inNZ[i] = nz;
        inH[i] = upX * x + upY * y + upZ * z - cut;
        if (++count == 4) {
            count = 0;
            flushQuad(sink);
        }
    }

    private void flushQuad(Sink sink) {
        float h0 = inH[0], h1 = inH[1], h2 = inH[2], h3 = inH[3];
        if (h0 > 0f && h1 > 0f && h2 > 0f && h3 > 0f) {
            return;
        }
        if (h0 <= 0f && h1 <= 0f && h2 <= 0f && h3 <= 0f) {
            if (!showRim || (h0 <= -RIM_WIDTH && h1 <= -RIM_WIDTH && h2 <= -RIM_WIDTH && h3 <= -RIM_WIDTH)) {
                for (int i = 0; i < 4; i++) {
                    sink.vertex(inX[i], inY[i], inZ[i], inColor[i], inU[i], inV[i], inOverlay[i], inLight[i], inNX[i], inNY[i], inNZ[i]);
                }
            } else {
                for (int i = 0; i < 4; i++) {
                    float t = h01(inH[i]);
                    sink.vertex(inX[i], inY[i], inZ[i], tintColor(inColor[i], t), inU[i], inV[i],
                            inOverlay[i], tintLight(inLight[i], t), inNX[i], inNY[i], inNZ[i]);
                }
            }
            return;
        }
        int n = 0;
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) & 3;
            float hi = inH[i], hj = inH[j];
            boolean inI = hi <= 0f, inJ = hj <= 0f;
            if (inI) {
                float t = showRim ? h01(hi) : 0f;
                outX[n] = inX[i];
                outY[n] = inY[i];
                outZ[n] = inZ[i];
                outColor[n] = t > 0f ? tintColor(inColor[i], t) : inColor[i];
                outU[n] = inU[i];
                outV[n] = inV[i];
                outOverlay[n] = inOverlay[i];
                outLight[n] = t > 0f ? tintLight(inLight[i], t) : inLight[i];
                outNX[n] = inNX[i];
                outNY[n] = inNY[i];
                outNZ[n] = inNZ[i];
                n++;
            }
            if (inI != inJ) {
                float f = hi / (hi - hj);
                if (f < 0f) f = 0f;
                else if (f > 1f) f = 1f;
                outX[n] = inX[i] + (inX[j] - inX[i]) * f;
                outY[n] = inY[i] + (inY[j] - inY[i]) * f;
                outZ[n] = inZ[i] + (inZ[j] - inZ[i]) * f;
                int lerped = lerpArgb(inColor[i], inColor[j], f);
                outColor[n] = showRim ? tintColor(lerped, 1f) : lerped;
                outU[n] = inU[i] + (inU[j] - inU[i]) * f;
                outV[n] = inV[i] + (inV[j] - inV[i]) * f;
                outOverlay[n] = inOverlay[i];
                int baseLight = f < 0.5f ? inLight[i] : inLight[j];
                outLight[n] = showRim ? tintLight(baseLight, 1f) : baseLight;
                outNX[n] = inNX[i] + (inNX[j] - inNX[i]) * f;
                outNY[n] = inNY[i] + (inNY[j] - inNY[i]) * f;
                outNZ[n] = inNZ[i] + (inNZ[j] - inNZ[i]) * f;
                n++;
            }
        }
        if (n < 3) {
            return;
        }
        if (n == 3) {
            emit(sink, 0);
            emit(sink, 1);
            emit(sink, 2);
            emit(sink, 2);
        } else if (n == 4) {
            emit(sink, 0);
            emit(sink, 1);
            emit(sink, 2);
            emit(sink, 3);
        } else {
            emit(sink, 0);
            emit(sink, 1);
            emit(sink, 2);
            emit(sink, 3);
            emit(sink, 0);
            emit(sink, 3);
            emit(sink, 4);
            emit(sink, 4);
        }
    }

    private void emit(Sink sink, int idx) {
        sink.vertex(outX[idx], outY[idx], outZ[idx], outColor[idx], outU[idx], outV[idx],
                outOverlay[idx], outLight[idx], outNX[idx], outNY[idx], outNZ[idx]);
    }

    private static float h01(float h) {
        if (h <= -RIM_WIDTH) {
            return 0f;
        }
        if (h >= 0f) {
            return 1f;
        }
        return 1f + h / RIM_WIDTH;
    }

    private int tintColor(int baseArgb, float t) {
        if (t <= 0f) {
            return baseArgb;
        }
        float k = t * t;
        int a = baseArgb >>> 24;
        int r = (baseArgb >> 16) & 0xFF;
        int g = (baseArgb >> 8) & 0xFF;
        int b = baseArgb & 0xFF;
        int rr = (rimRgb >> 16) & 0xFF;
        int rg = (rimRgb >> 8) & 0xFF;
        int rb = rimRgb & 0xFF;
        int nr = Math.min(255, Math.round(r + (rr - r) * k));
        int ng = Math.min(255, Math.round(g + (rg - g) * k));
        int nb = Math.min(255, Math.round(b + (rb - b) * k));
        return (a << 24) | (nr << 16) | (ng << 8) | nb;
    }

    private static int tintLight(int baseLight, float t) {
        int boost = Math.min(FULLBRIGHT, Math.round(t * FULLBRIGHT));
        int bl = Math.max(baseLight & 0xFFFF, boost);
        int sl = (baseLight >>> 16) & 0xFFFF;
        return (sl << 16) | bl;
    }

    private static int lerpArgb(int c0, int c1, float f) {
        int a = Math.round(((c0 >>> 24) & 0xFF) + (((c1 >>> 24) & 0xFF) - ((c0 >>> 24) & 0xFF)) * f);
        int r = Math.round(((c0 >> 16) & 0xFF) + (((c1 >> 16) & 0xFF) - ((c0 >> 16) & 0xFF)) * f);
        int g = Math.round(((c0 >> 8) & 0xFF) + (((c1 >> 8) & 0xFF) - ((c0 >> 8) & 0xFF)) * f);
        int b = Math.round((c0 & 0xFF) + ((c1 & 0xFF) - (c0 & 0xFF)) * f);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
