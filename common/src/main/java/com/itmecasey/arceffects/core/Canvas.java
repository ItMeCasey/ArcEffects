package com.itmecasey.arceffects.core;

import java.util.List;
import java.util.function.DoubleUnaryOperator;

/**
 * Collects soft quads for one frame, relative to the camera. {@link #glow} vertices are drawn additively and {@link #shade}
 * vertices with normal blending. Seven floats per vertex: x, y, z, r, g, b, a.
 */
public final class Canvas {
    /** A growable list of vertices. */
    public static final class Buffer {
        private float[] data = new float[4096];
        private int size;

        void put(V p, int rgb, double a) {
            if (size + 7 > data.length) {
                data = java.util.Arrays.copyOf(data, data.length * 2);
            }
            data[size++] = (float) p.x();
            data[size++] = (float) p.y();
            data[size++] = (float) p.z();
            data[size++] = (rgb >> 16 & 255) / 255f;
            data[size++] = (rgb >> 8 & 255) / 255f;
            data[size++] = (rgb & 255) / 255f;
            data[size++] = (float) Math.max(0, Math.min(1, a));
        }

        public float[] data() {
            return data;
        }

        public int vertices() {
            return size / 7;
        }
    }

    // the cross-section of every stroke: offsets across the width and how bright each is (a Gaussian that reaches 0)
    private static final double[] ACROSS = {-1, -0.7, -0.45, -0.22, 0, 0.22, 0.45, 0.7, 1};
    private static final double[] FALLOFF = falloff(ACROSS);
    // the same for a stroke about a pixel wide, where the steps in between cannot be seen
    private static final double[] THIN_ACROSS = {-1, -0.45, 0, 0.45, 1};
    private static final double[] THIN_FALLOFF = falloff(THIN_ACROSS);
    /** Half-widths and radii under this many radians from the camera (a pixel or two) are drawn with fewer quads. */
    private static final double SMALL = 0.002, TINY = 0.001;
    /** Under this many radians (a third of a pixel) a stroke or a glow is not drawn at all. */
    private static final double UNSEEN = 0.0005;

    private static double[] falloff(double[] across) {
        double[] out = new double[across.length];
        for (int i = 0; i < across.length; i++) {
            out[i] = profile(Math.abs(across[i]));
        }
        return out;
    }

    static double profile(double u) {
        double edge = Math.exp(-4.0);
        return Math.max(0, (Math.exp(-4 * u * u) - edge) / (1 - edge));
    }

    public final Buffer glow = new Buffer();
    public final Buffer shade = new Buffer();
    /** Depth only, never seen: clouds are drawn after effects, and this is what stops them painting over the thick parts. */
    public final Buffer occluder = new Buffer();
    /** Normal-blend geometry far up in the sky, drawn without fog: clouds. */
    public final Buffer sky = new Buffer();
    private final V camera;

    private final boolean culled;

    public Canvas(V camera) {
        this(camera, true);
    }

    /** {@code culled}: false for render types that draw both sides of a face, which get every quad in both windings. */
    public Canvas(V camera, boolean culled) {
        this.camera = camera;
        this.culled = culled;
    }

    public V camera() {
        return camera;
    }

    private void quad(Buffer out, V a, int ca, double aa, V b, int cb, double ab, V c, int cc, double ac, V d, int cd, double ad) {
        if (aa + ab + ac + ad < 0.002) {
            return;
        }
        // the pipelines cull back faces, so the quad is wound toward the camera (the origin here). Only a quad folded so
        // that its two triangles face opposite ways needs both windings
        double one = culled ? facing(a, b, c) : 0, two = culled ? facing(c, d, a) : 0;
        if (!culled) {
            one = 1;
            two = -1;
        }
        if (one >= 0 || two >= 0) {
            out.put(a, ca, aa);
            out.put(b, cb, ab);
            out.put(c, cc, ac);
            out.put(d, cd, ad);
        }
        if (one < 0 || two < 0) {
            out.put(d, cd, ad);
            out.put(c, cc, ac);
            out.put(b, cb, ab);
            out.put(a, ca, aa);
        }
    }

    /** Positive if the camera sees this triangle from its front, negative from behind, 0 if it has no area. */
    private static double facing(V a, V b, V c) {
        double ux = b.x() - a.x(), uy = b.y() - a.y(), uz = b.z() - a.z(), vx = c.x() - a.x(), vy = c.y() - a.y(), vz = c.z() - a.z();
        return -((uy * vz - uz * vy) * a.x() + (uz * vx - ux * vz) * a.y() + (ux * vy - uy * vx) * a.z());
    }

    /**
     * A quad of far-off sky, in world coordinates, with a color and alpha per corner. Corners beyond {@code maxDistance} are
     * pulled toward the camera along their own line of sight: they stay in the same place on screen and inside the far plane.
     */
    public void skyFace(V[] corners, int[] rgb, double[] alpha, double maxDistance) {
        V[] p = new V[4];
        for (int i = 0; i < 4; i++) {
            V rel = corners[i].sub(camera);
            double d = rel.len();
            p[i] = d > maxDistance ? rel.mul(maxDistance / d) : rel;
        }
        quad(sky, p[0], rgb[0], alpha[0], p[1], rgb[1], alpha[1], p[2], rgb[2], alpha[2], p[3], rgb[3], alpha[3]);
    }

    /** An additive quad already relative to the camera, one color, an alpha per corner. */
    void local(V a, double aa, V b, double ab, V c, double ac, V d, double ad, int rgb) {
        quad(glow, a, rgb, aa, b, rgb, ab, c, rgb, ac, d, rgb, ad);
    }

    private double widthFrom = 1, widthTo = 1;
    private int halo = -1, body = -1, core = -1;

    /** Until reset: strokes get wider or thinner along their length, and may take explicit layer colors. */
    void shape(double from, double to, int halo, int body, int core) {
        widthFrom = from;
        widthTo = to;
        this.halo = halo;
        this.body = body;
        this.core = core;
    }

    /** A flat quad in the world with one color and an alpha per corner. */
    public void face(V a, V b, V c, V d, int rgb, double aa, double ab, double ac, double ad) {
        quad(glow, a.sub(camera), rgb, aa, b.sub(camera), rgb, ab, c.sub(camera), rgb, ac, d.sub(camera), rgb, ad);
    }

    public void shadeFace(V a, V b, V c, V d, int rgb, double aa, double ab, double ac, double ad) {
        quad(shade, a.sub(camera), rgb, aa, b.sub(camera), rgb, ab, c.sub(camera), rgb, ac, d.sub(camera), rgb, ad);
    }

    /**
     * A camera-facing stroke along a path, soft across its width and round at both ends. {@code width} and {@code alpha}
     * take the position along the path, 0 to 1; width is the half-width in blocks.
     */
    public void line(Buffer out, List<V> path, DoubleUnaryOperator width, int rgb, DoubleUnaryOperator alpha) {
        int n = path.size();
        if (n < 2) {
            return;
        }
        V[] p = new V[n];
        double[] at = new double[n];
        for (int i = 0; i < n; i++) {
            p[i] = path.get(i).sub(camera);
            at[i] = i == 0 ? 0 : at[i - 1] + p[i].sub(p[i - 1]).len();
        }
        double total = at[n - 1];
        if (total < 1e-6) {
            return;
        }
        V[] side = new V[n];
        double[] w = new double[n];
        double[] a = new double[n];
        V last = null;
        double widest = 0;
        for (int i = 0; i < n; i++) {
            V tangent = p[Math.min(n - 1, i + 1)].sub(p[Math.max(0, i - 1)]);
            V s = tangent.cross(p[i]);
            if (s.len() < 1e-7 * (1 + p[i].len())) {
                s = last != null ? last : tangent.side();
            }
            s = s.norm();
            // keep the same side of the path all the way along, or the strip folds over itself when seen end-on
            if (last != null && s.dot(last) < 0) {
                s = s.mul(-1);
            }
            side[i] = last = s;
            double t = at[i] / total;
            w[i] = Math.min(width.applyAsDouble(t), 0.004 + 0.045 * p[i].len());
            a[i] = alpha.applyAsDouble(t);
            widest = Math.max(widest, w[i] / Math.max(1e-6, p[i].len()));
        }
        if (widest < UNSEEN) {
            return;
        }
        double[] across = widest < TINY ? THIN_ACROSS : ACROSS, falloff = widest < TINY ? THIN_FALLOFF : FALLOFF;
        for (int i = 0; i + 1 < n; i++) {
            for (int k = 0; k + 1 < across.length; k++) {
                quad(out,
                        p[i].add(side[i].mul(across[k] * w[i])), rgb, a[i] * falloff[k],
                        p[i].add(side[i].mul(across[k + 1] * w[i])), rgb, a[i] * falloff[k + 1],
                        p[i + 1].add(side[i + 1].mul(across[k + 1] * w[i + 1])), rgb, a[i + 1] * falloff[k + 1],
                        p[i + 1].add(side[i + 1].mul(across[k] * w[i + 1])), rgb, a[i + 1] * falloff[k]);
            }
        }
        cap(out, p[0], p[0].sub(p[1]), side[0], w[0], rgb, a[0]);
        cap(out, p[n - 1], p[n - 1].sub(p[n - 2]), side[n - 1], w[n - 1], rgb, a[n - 1]);
    }

    private void cap(Buffer out, V c, V outward, V side, double w, int rgb, double a) {
        if (a < 0.004 || w < 1e-5) {
            return;
        }
        V fwd = c.cross(side).norm();
        if (fwd.dot(outward) < 0) {
            fwd = fwd.mul(-1);
        }
        boolean small = w < TINY * c.len();
        int steps = small ? 3 : 6;
        double[] radii = small ? new double[] {0, 0.45, 1} : new double[] {0, 0.22, 0.45, 0.7, 1};
        for (int s = 0; s < steps; s++) {
            double a0 = -Math.PI / 2 + Math.PI * s / steps, a1 = -Math.PI / 2 + Math.PI * (s + 1) / steps;
            V d0 = side.mul(Math.sin(a0)).add(fwd.mul(Math.cos(a0))), d1 = side.mul(Math.sin(a1)).add(fwd.mul(Math.cos(a1)));
            for (int r = 0; r + 1 < radii.length; r++) {
                double in = a * profile(radii[r]), ex = a * profile(radii[r + 1]);
                quad(out, c.add(d0.mul(radii[r] * w)), rgb, in, c.add(d0.mul(radii[r + 1] * w)), rgb, ex,
                        c.add(d1.mul(radii[r + 1] * w)), rgb, ex, c.add(d1.mul(radii[r] * w)), rgb, in);
            }
        }
    }

    /**
     * The standard stroke: a faint shade so it holds up against a bright sky, then halo, body and a near-white core.
     * {@code width} is the half-width of the body.
     */
    public void stroke(List<V> path, int color, DoubleUnaryOperator given, DoubleUnaryOperator alpha) {
        DoubleUnaryOperator width = t -> given.applyAsDouble(t) * (widthFrom + (widthTo - widthFrom) * t);
        int outer = halo >= 0 ? halo : Colors.deep(color), mid = body >= 0 ? body : color, hot = core >= 0 ? core : Colors.hot(color);
        line(shade, path, t -> width.applyAsDouble(t) * 2.1, outer, t -> alpha.applyAsDouble(t) * 0.22);
        line(glow, path, t -> width.applyAsDouble(t) * 3.2, outer, t -> alpha.applyAsDouble(t) * 0.38);
        line(glow, path, width, mid, t -> alpha.applyAsDouble(t) * 0.8);
        line(glow, path, t -> width.applyAsDouble(t) * 0.38, hot, alpha);
    }

    /** A round camera-facing glow. */
    public void orb(V center, double radius, int rgb, double alpha) {
        orb(glow, center, radius, rgb, alpha);
    }

    public void orb(Buffer out, V center, double radius, int rgb, double alpha) {
        V c = center.sub(camera);
        double dist = c.len();
        if (dist < 0.05 || alpha < 0.004) {
            return;
        }
        double r = Math.min(radius, 0.01 + 0.085 * dist);
        if (r < UNSEEN * dist) {
            return;
        }
        V u = c.side(), v = c.norm().cross(u);
        int segs = r < SMALL * dist ? 6 : r < 2.5 * SMALL * dist ? 10 : 20;
        double[] radii = r < SMALL * dist ? new double[] {0, 0.45, 1} : r < 2.5 * SMALL * dist ? new double[] {0, 0.32, 0.6, 1}
                : new double[] {0, 0.16, 0.32, 0.5, 0.72, 1};
        for (int s = 0; s < segs; s++) {
            double a0 = 2 * Math.PI * s / segs, a1 = 2 * Math.PI * (s + 1) / segs;
            V d0 = u.mul(Math.cos(a0)).add(v.mul(Math.sin(a0))), d1 = u.mul(Math.cos(a1)).add(v.mul(Math.sin(a1)));
            for (int k = 0; k + 1 < radii.length; k++) {
                double in = alpha * profile(radii[k]), ex = alpha * profile(radii[k + 1]);
                quad(out, c.add(d0.mul(radii[k] * r)), rgb, in, c.add(d0.mul(radii[k + 1] * r)), rgb, ex,
                        c.add(d1.mul(radii[k + 1] * r)), rgb, ex, c.add(d1.mul(radii[k] * r)), rgb, in);
            }
        }
    }

    /** A camera-facing puff with a lumpy outline, for fire and smoke. {@code phase} picks the shape and turns it over as it changes. */
    public void puff(Buffer out, V center, double radius, int inner, int outer, double alpha, double phase) {
        puff(out, center, radius, inner, outer, alpha, phase, true);
    }

    public void puff(Buffer out, V center, double radius, int inner, int outer, double alpha, double phase, boolean occludes) {
        V c = center.sub(camera);
        double dist = c.len();
        if (dist < 0.05 || alpha < 0.004) {
            return;
        }
        double r = Math.min(radius, 0.01 + 0.3 * dist);
        V u = c.side(), v = c.norm().cross(u);
        if (occludes && out == shade && alpha > 0.38) {
            occlude(c, u, v, r, phase);
        }
        int segs = 18;
        double[] radii = {0, 0.35, 0.62, 0.84, 1};
        double[] solid = {1, 0.92, 0.66, 0.28, 0};
        for (int s = 0; s < segs; s++) {
            double a0 = 2 * Math.PI * s / segs, a1 = 2 * Math.PI * (s + 1) / segs;
            double l0 = r * lump(a0, phase), l1 = r * lump(a1, phase);
            V d0 = u.mul(Math.cos(a0)).add(v.mul(Math.sin(a0))), d1 = u.mul(Math.cos(a1)).add(v.mul(Math.sin(a1)));
            for (int k = 0; k + 1 < radii.length; k++) {
                int ci = Colors.mix(inner, outer, radii[k]), ce = Colors.mix(inner, outer, radii[k + 1]);
                quad(out, c.add(d0.mul(radii[k] * l0)), ci, alpha * solid[k], c.add(d0.mul(radii[k + 1] * l0)), ce, alpha * solid[k + 1],
                        c.add(d1.mul(radii[k + 1] * l1)), ce, alpha * solid[k + 1], c.add(d1.mul(radii[k] * l1)), ci, alpha * solid[k]);
            }
        }
    }

    private void occlude(V c, V u, V v, double r, double phase) {
        // pushed well behind the whole effect (and grown to match on screen): far enough to cut none of it, still nearer than the clouds
        double back = (c.len() + 24) / c.len();
        V far = c.mul(back);
        for (int s = 0; s < 12; s++) {
            double a0 = 2 * Math.PI * s / 12, a1 = 2 * Math.PI * (s + 1) / 12;
            double l0 = 0.7 * back * r * lump(a0, phase), l1 = 0.7 * back * r * lump(a1, phase);
            V p = far.add(u.mul(Math.cos(a0) * l0)).add(v.mul(Math.sin(a0) * l0));
            V q = far.add(u.mul(Math.cos(a1) * l1)).add(v.mul(Math.sin(a1) * l1));
            quad(occluder, far, 0, 1, p, 0, 1, q, 0, 1, far, 0, 1);
        }
    }

    private static double lump(double angle, double phase) {
        return 0.78 + 0.14 * Math.sin(3 * angle + phase) + 0.09 * Math.sin(5 * angle - 1.7 * phase) + 0.06 * Math.sin(8 * angle + 2.3 * phase);
    }

    /** The standard hot spot: wide halo, colored middle, white center. */
    public void spark(V center, double radius, int color, double alpha) {
        orb(shade, center, radius * 0.8, Colors.deep(color), alpha * 0.2);
        orb(glow, center, radius, Colors.deep(color), alpha * 0.55);
        orb(glow, center, radius * 0.5, color, alpha * 0.75);
        orb(glow, center, radius * 0.2, Colors.hot(color), alpha);
    }

    /** A soft ring lying in the plane spanned by the unit vectors {@code u} and {@code v}. */
    public void ring(V center, V u, V v, double radius, double halfWidth, int color, double alpha) {
        int segs = Math.max(32, Math.min(128, (int) (radius * 24)));
        for (int s = 0; s < segs; s++) {
            double a0 = 2 * Math.PI * s / segs, a1 = 2 * Math.PI * (s + 1) / segs;
            V d0 = u.mul(Math.cos(a0)).add(v.mul(Math.sin(a0))), d1 = u.mul(Math.cos(a1)).add(v.mul(Math.sin(a1)));
            for (int k = 0; k + 1 < ACROSS.length; k++) {
                double r0 = Math.max(0, radius + ACROSS[k] * halfWidth), r1 = Math.max(0, radius + ACROSS[k + 1] * halfWidth);
                face(center.add(d0.mul(r0)), center.add(d0.mul(r1)), center.add(d1.mul(r1)), center.add(d1.mul(r0)),
                        color, alpha * FALLOFF[k], alpha * FALLOFF[k + 1], alpha * FALLOFF[k + 1], alpha * FALLOFF[k]);
            }
        }
    }
}
