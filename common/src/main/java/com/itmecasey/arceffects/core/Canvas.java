package com.itmecasey.arceffects.core;

import java.util.List;
import java.util.function.DoubleUnaryOperator;

/**
 * Collects soft quads for one frame, relative to the camera. {@link #glow} vertices are drawn additively and {@link #shade}
 * vertices with normal blending. A vertex is three floats of position and one ARGB color.
 *
 * <p>Geometry outside the {@link #view view} is left out, and round shapes get fewer quads as they shrink on screen.
 */
public final class Canvas {
    /** A growable list of quads. */
    public static final class Buffer {
        private float[] data = new float[3072];
        private int[] colors = new int[1024];
        private float[] uv = new float[2048];
        private int[] extra = new int[2048];
        private int size;
        // normal blending needs far things first: these mark where each shape begins and how far away it is
        private final boolean sorts;
        private long[] shapes;
        private int count;
        private int[] order;

        Buffer(boolean sorts) {
            this.sorts = sorts;
            shapes = sorts ? new long[256] : null;
        }

        void clear() {
            size = count = 0;
            order = null;
        }

        /** Everything put from here to the next call is one shape, this far (squared) from the camera. */
        void begin(double distanceSquared) {
            if (!sorts) {
                return;
            }
            if (count == shapes.length) {
                shapes = java.util.Arrays.copyOf(shapes, count * 2);
            }
            // a positive float's bits sort like the float; inverted, so ascending is farthest first
            shapes[count++] = (long) (0x7FFFFFFF - Float.floatToRawIntBits((float) distanceSquared)) << 32 | size;
        }

        void put(V p, int rgb, double a) {
            int alpha = a <= 0 ? 0 : a >= 1 ? 255 : (int) (a * 255);
            put(p, alpha << 24 | rgb & 0xFFFFFF, 0, 0, 0, 0);
        }

        void put(V p, int argb, double u, double v, int one, int two) {
            if (size == colors.length) {
                colors = java.util.Arrays.copyOf(colors, size * 2);
                data = java.util.Arrays.copyOf(data, size * 6);
                uv = java.util.Arrays.copyOf(uv, size * 4);
                extra = java.util.Arrays.copyOf(extra, size * 4);
            }
            int i = size * 3;
            data[i] = (float) p.x();
            data[i + 1] = (float) p.y();
            data[i + 2] = (float) p.z();
            uv[size * 2] = (float) u;
            uv[size * 2 + 1] = (float) v;
            extra[size * 2] = one;
            extra[size * 2 + 1] = two;
            colors[size++] = argb;
        }

        /** How many shapes this buffer holds, for sorting several buffers as one. */
        public int shapes() {
            return count;
        }

        /** The sort key of a shape: ascending is farthest first. */
        public int shapeKey(int i) {
            return (int) (shapes[i] >>> 32);
        }

        /** The first vertex of a shape. */
        public int shapeStart(int i) {
            return (int) shapes[i];
        }

        void append(Buffer o) {
            int need = size + o.size;
            if (need > colors.length) {
                int cap = Math.max(need, colors.length * 2);
                colors = java.util.Arrays.copyOf(colors, cap);
                data = java.util.Arrays.copyOf(data, cap * 3);
                uv = java.util.Arrays.copyOf(uv, cap * 2);
                extra = java.util.Arrays.copyOf(extra, cap * 2);
            }
            System.arraycopy(o.data, 0, data, size * 3, o.size * 3);
            System.arraycopy(o.colors, 0, colors, size, o.size);
            System.arraycopy(o.uv, 0, uv, size * 2, o.size * 2);
            System.arraycopy(o.extra, 0, extra, size * 2, o.size * 2);
            if (sorts) {
                if (count + o.count > shapes.length) {
                    shapes = java.util.Arrays.copyOf(shapes, Math.max(count + o.count, shapes.length * 2));
                }
                for (int i = 0; i < o.count; i++) {
                    shapes[count++] = o.shapes[i] + size;
                }
            }
            size = need;
        }

        /** Works out the order to draw the quads in, farthest shape first. Call once, after the last quad. */
        public void sort() {
            if (!sorts || count < 2) {
                return;
            }
            int[] starts = new int[count];
            long[] keys = new long[count];
            for (int i = 0; i < count; i++) {
                starts[i] = (int) shapes[i];
                keys[i] = shapes[i] & 0xFFFFFFFF00000000L | i;
            }
            java.util.Arrays.sort(keys);
            order = new int[size / 4];
            int n = 0;
            for (long key : keys) {
                int i = (int) key, end = i + 1 < count ? starts[i + 1] : size;
                for (int v = starts[i]; v < end; v += 4) {
                    order[n++] = v;
                }
            }
        }

        /** The index of the first vertex of the i-th quad to draw. */
        public int quad(int i) {
            return order == null ? i * 4 : order[i];
        }

        /** Positions, three floats per vertex. */
        public float[] data() {
            return data;
        }

        /** Colors, one ARGB int per vertex. */
        public int[] colors() {
            return colors;
        }

        /** Where each vertex is within its shape, two floats per vertex. Only read by the shader renderer. */
        public float[] uv() {
            return uv;
        }

        /** A second color per vertex, packed for the shader renderer. */
        public int[] extra() {
            return extra;
        }

        public int vertices() {
            return size;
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

    public final Buffer glow = new Buffer(false);
    public final Buffer shade = new Buffer(true);
    /** Depth only, never seen: clouds are drawn after effects, and this is what stops them painting over the thick parts. */
    public final Buffer occluder = new Buffer(false);
    /** Normal-blend geometry far up in the sky, drawn without fog: clouds. */
    public final Buffer sky = new Buffer(true);
    private V camera;
    private V forward;
    private double sin, cos;
    private double detail = 1;
    private boolean soft;
    private double keep = 1, smoke;
    private int puffs, stride = 1;
    private int puffCount, segments;

    /** Draw a long stroke through every n-th of its points, for when there are far too many strokes to fill. */
    public void stride(int every) {
        stride = Math.max(1, every);
        puffCount = segments = 0;
    }

    /** How many puffs and stroke segments this canvas was asked for, before any were thinned. */
    public int puffCount() {
        return puffCount;
    }

    public int segments() {
        return segments;
    }

    /**
     * The share of puffs to draw, for when so many overlap that filling them is what limits the frame rate. The ones that
     * are drawn get denser to make up for the rest.
     */
    public void keep(double share) {
        keep = share;
        smoke = 0;
    }

    /** How much of the view this canvas's puffs covered, before any were left out. */
    public double smoke() {
        return smoke;
    }

    /** Call between effects, so which puffs are left out does not depend on what else is playing. */
    public void nextEffect() {
        puffs = 0;
    }

    /**
     * Soft shapes are one quad each, carrying their position within the shape for a shader to shade. Off, the softness is
     * built out of quads, which any renderer can draw.
     */
    public void soft(boolean on) {
        soft = on;
    }

    // what the shader is to make of a soft quad. A stroke also says which way the quads it stands for were wound.
    private static final int LINE = 1, THIN_LINE = 3, ORB = 5, ORB_SMALLER = 6, ORB_DOTTED = 7, CAP = 8, CAP_SMALL = 9, PUFF = 10;

    private void softQuad(Buffer out, int kind, int reversedKind, int argb, int e1, int e2, V a, double au, double av,
            V b, double bu, double bv, V c, double cu, double cv, V d, double du, double dv) {
        double one = facing(a, b, c), two = facing(c, d, a);
        if (one >= 0 || two >= 0) {
            double k = 8 * kind;
            out.put(a, argb, k + au, av, e1, e2);
            out.put(b, argb, k + bu, bv, e1, e2);
            out.put(c, argb, k + cu, cv, e1, e2);
            out.put(d, argb, k + du, dv, e1, e2);
        }
        if (one < 0 || two < 0) {
            double k = 8 * reversedKind;
            out.put(d, argb, k + du, dv, e1, e2);
            out.put(c, argb, k + cu, cv, e1, e2);
            out.put(b, argb, k + bu, bv, e1, e2);
            out.put(a, argb, k + au, av, e1, e2);
        }
    }

    private static int unit16(double x) {
        return x <= 0 ? 0 : x >= 1 ? 65535 : (int) (x * 65535 + 0.5);
    }
    /** True while a shape that was already checked against the view is putting its quads. */
    private boolean whole;

    public Canvas(V camera) {
        this.camera = camera;
    }

    /** Empties the canvas for another frame, keeping its memory. */
    public void reset(V camera) {
        this.camera = camera;
        glow.clear();
        shade.clear();
        occluder.clear();
        sky.clear();
    }

    /** Adds everything another canvas collected, after what is here. Both must share a camera. */
    public void append(Canvas other) {
        glow.append(other.glow);
        shade.append(other.shade);
        occluder.append(other.occluder);
        sky.append(other.sky);
    }

    /**
     * Where the camera looks. Anything wholly outside a cone of {@code halfAngle} radians around it is not drawn. Until this
     * is called, everything is.
     */
    public void view(V forward, double halfAngle) {
        this.forward = halfAngle < Math.PI * 0.95 ? forward.norm() : null;
        sin = Math.sin(halfAngle);
        cos = Math.cos(halfAngle);
    }

    /** 1 is full detail; lower gives round shapes fewer quads. */
    public void detail(double value) {
        detail = Math.max(0.25, Math.min(1, value));
    }

    /** Whether any of a sphere, relative to the camera, can be on screen. */
    boolean inView(double x, double y, double z, double radius) {
        V f = forward;
        if (f == null) {
            return true;
        }
        double along = x * f.x() + y * f.y() + z * f.z();
        double sq = x * x + y * y + z * z;
        if (sq <= radius * radius) {
            return true;
        }
        double across = Math.sqrt(Math.max(0, sq - along * along));
        return across * cos - along * sin <= radius;
    }

    boolean inView(V rel, double size) {
        return inside(rel, size * 8 + 0.5);
    }

    private boolean inside(V rel, double radius) {
        return inView(rel.x(), rel.y(), rel.z(), radius);
    }

    public V camera() {
        return camera;
    }

    private void quad(Buffer out, V a, int ca, double aa, V b, int cb, double ab, V c, int cc, double ac, V d, int cd, double ad) {
        if (aa + ab + ac + ad < 0.002) {
            return;
        }
        if (!whole && (forward != null || out.sorts)) {
            double x = (a.x() + b.x() + c.x() + d.x()) / 4, y = (a.y() + b.y() + c.y() + d.y()) / 4, z = (a.z() + b.z() + c.z() + d.z()) / 4;
            if (forward != null) {
                double r = Math.max(Math.max(sq(a, x, y, z), sq(b, x, y, z)), Math.max(sq(c, x, y, z), sq(d, x, y, z)));
                if (!inView(x, y, z, Math.sqrt(r))) {
                    return;
                }
            }
            out.begin(x * x + y * y + z * z);
        }
        // the pipelines cull back faces, so the quad is wound toward the camera (the origin here). Only a quad folded so
        // that its two triangles face opposite ways needs both windings
        double one = facing(a, b, c), two = facing(c, d, a);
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

    private static double sq(V p, double x, double y, double z) {
        return (p.x() - x) * (p.x() - x) + (p.y() - y) * (p.y() - y) + (p.z() - z) * (p.z() - z);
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
        segments += n - 1;
        if (stride > 1 && n > 4) {
            int step = Math.min(stride, (n - 1) / 3);
            if (step > 1) {
                List<V> fewer = new java.util.ArrayList<>(n / step + 2);
                for (int i = 0; i < n - 1; i += step) {
                    fewer.add(path.get(i));
                }
                fewer.add(path.get(n - 1));
                path = fewer;
                n = path.size();
            }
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
        boolean thin = widest * (soft ? 1 : detail) < TINY;
        double[] across = thin ? THIN_ACROSS : ACROSS, falloff = thin ? THIN_FALLOFF : FALLOFF;
        for (int i = 0; i + 1 < n; i++) {
            V mid = p[i].lerp(p[i + 1], 0.5);
            if (!inside(mid, (at[i + 1] - at[i]) / 2 + Math.max(w[i], w[i + 1]))) {
                continue;
            }
            out.begin(mid.dot(mid));
            whole = true;
            if (soft) {
                double most = Math.max(1e-12, Math.max(w[i], w[i + 1])), w0 = w[i] / most, w1 = w[i + 1] / most;
                int alphas = unit16(a[i]) | unit16(a[i + 1]) << 16, widths = unit16(w0) | unit16(w1) << 16;
                int kind = thin ? THIN_LINE : LINE;
                softQuad(out, kind, kind + 1, rgb & 0xFFFFFF, alphas, widths,
                        p[i].sub(side[i].mul(w[i])), 0, -w0, p[i].add(side[i].mul(w[i])), 0, w0,
                        p[i + 1].add(side[i + 1].mul(w[i + 1])), 1, w1, p[i + 1].sub(side[i + 1].mul(w[i + 1])), 1, -w1);
                whole = false;
                continue;
            }
            for (int k = 0; k + 1 < across.length; k++) {
                quad(out,
                        p[i].add(side[i].mul(across[k] * w[i])), rgb, a[i] * falloff[k],
                        p[i].add(side[i].mul(across[k + 1] * w[i])), rgb, a[i] * falloff[k + 1],
                        p[i + 1].add(side[i + 1].mul(across[k + 1] * w[i + 1])), rgb, a[i + 1] * falloff[k + 1],
                        p[i + 1].add(side[i + 1].mul(across[k] * w[i + 1])), rgb, a[i + 1] * falloff[k]);
            }
            whole = false;
        }
        cap(out, p[0], p[0].sub(p[1]), side[0], w[0], rgb, a[0]);
        cap(out, p[n - 1], p[n - 1].sub(p[n - 2]), side[n - 1], w[n - 1], rgb, a[n - 1]);
    }

    private void cap(Buffer out, V c, V outward, V side, double w, int rgb, double a) {
        if (a < 0.004 || w < 1e-5 || !inside(c, w)) {
            return;
        }
        out.begin(c.dot(c));
        whole = true;
        V fwd = c.cross(side).norm();
        if (fwd.dot(outward) < 0) {
            fwd = fwd.mul(-1);
        }
        if (soft) {
            V s = side.mul(w), f = fwd.mul(w);
            int kind = w < TINY * c.len() ? CAP_SMALL : CAP;
            softQuad(out, kind, kind, rgb & 0xFFFFFF, unit16(a), 0, c.sub(s), 0, -1, c.sub(s).add(f), 1, -1, c.add(s).add(f), 1, 1, c.add(s), 0, 1);
            whole = false;
            return;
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
        whole = false;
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
        if (r < UNSEEN * dist || !inside(c, r)) {
            return;
        }
        out.begin(dist * dist);
        whole = true;
        V u = c.side(), v = c.norm().cross(u);
        if (soft) {
            V x = u.mul(r), y = v.mul(r);
            int kind = r < SMALL * dist ? ORB_DOTTED : r < 2.5 * SMALL * dist ? ORB_SMALLER : ORB;
            softQuad(out, kind, kind, rgb & 0xFFFFFF, unit16(alpha), 0, c.sub(x).sub(y), -1, -1, c.add(x).sub(y), 1, -1, c.add(x).add(y), 1, 1, c.sub(x).add(y), -1, 1);
            whole = false;
            return;
        }
        double seen = r / dist * detail;
        int segs = seen < SMALL ? 6 : seen < 2.5 * SMALL ? 10 : seen < 0.035 ? 14 : 20;
        double[] radii = seen < SMALL ? ORB_DOT : seen < 2.5 * SMALL ? ORB_SMALL : seen < 0.035 ? ORB_MEDIUM : ORB_FULL;
        for (int s = 0; s < segs; s++) {
            double a0 = 2 * Math.PI * s / segs, a1 = 2 * Math.PI * (s + 1) / segs;
            V d0 = u.mul(Math.cos(a0)).add(v.mul(Math.sin(a0))), d1 = u.mul(Math.cos(a1)).add(v.mul(Math.sin(a1)));
            for (int k = 0; k + 1 < radii.length; k++) {
                double in = alpha * profile(radii[k]), ex = alpha * profile(radii[k + 1]);
                quad(out, c.add(d0.mul(radii[k] * r)), rgb, in, c.add(d0.mul(radii[k + 1] * r)), rgb, ex,
                        c.add(d1.mul(radii[k + 1] * r)), rgb, ex, c.add(d1.mul(radii[k] * r)), rgb, in);
            }
        }
        whole = false;
    }

    private static final double[] ORB_DOT = {0, 0.45, 1}, ORB_SMALL = {0, 0.32, 0.6, 1}, ORB_MEDIUM = {0, 0.22, 0.45, 0.7, 1},
            ORB_FULL = {0, 0.16, 0.32, 0.5, 0.72, 1};
    private static final double[] PUFF_FULL = {0, 0.35, 0.62, 0.84, 1}, PUFF_FULL_SOLID = {1, 0.92, 0.66, 0.28, 0};
    private static final double[] PUFF_MEDIUM = {0, 0.5, 0.8, 1}, PUFF_MEDIUM_SOLID = {1, 0.78, 0.35, 0};
    private static final double[] PUFF_SMALL = {0, 0.65, 1}, PUFF_SMALL_SOLID = {1, 0.6, 0};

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
        // the lumps reach a little past the radius
        if (r < UNSEEN * dist || !inside(c, r * 1.08)) {
            return;
        }
        smoke += (r / dist) * (r / dist) * (out == sky ? 0 : 1);
        puffCount += out == sky ? 0 : 1;
        if (keep < 1 && out != sky) {
            int index = puffs++;
            // spread evenly through the effect's own order, and stable from frame to frame
            double pick = (index * 0.6180339887) % 1.0;
            if (pick >= keep) {
                return;
            }
            alpha = out == glow ? Math.min(1, alpha / keep) : 1 - Math.pow(1 - Math.min(0.98, alpha), 1 / keep);
        }
        V u = c.side(), v = c.norm().cross(u);
        whole = true;
        if (occludes && out == shade && alpha > 0.38) {
            occlude(c, u, v, r, phase);
        }
        out.begin(dist * dist);
        if (soft) {
            double period = 20 * Math.PI, turn = phase - Math.floor(phase / period) * period, e = 1.1;
            V x = u.mul(r * e), y = v.mul(r * e);
            softQuad(out, PUFF, PUFF, (outer & 255) << 24 | inner & 0xFFFFFF, Float.floatToRawIntBits((float) turn),
                    unit16(alpha) | (outer >> 8 & 0xFFFF) << 16,
                    c.sub(x).sub(y), -e, -e, c.add(x).sub(y), e, -e, c.add(x).add(y), e, e, c.sub(x).add(y), -e, e);
            whole = false;
            return;
        }
        double seen = r / dist * detail;
        int segs = seen > 0.06 ? 18 : seen > 0.02 ? 12 : 8;
        double[] radii = seen > 0.06 ? PUFF_FULL : seen > 0.02 ? PUFF_MEDIUM : PUFF_SMALL;
        double[] solid = seen > 0.06 ? PUFF_FULL_SOLID : seen > 0.02 ? PUFF_MEDIUM_SOLID : PUFF_SMALL_SOLID;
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
        whole = false;
    }

    private void occlude(V c, V u, V v, double r, double phase) {
        // pushed well behind the whole effect (and grown to match on screen): far enough to cut none of it, still nearer than the clouds
        double back = (c.len() + 24) / c.len();
        V far = c.mul(back);
        if (soft) {
            double period = 20 * Math.PI, turn = phase - Math.floor(phase / period) * period, e = 0.7 * back * r * 1.1;
            V x = u.mul(e), y = v.mul(e);
            softQuad(occluder, 11, 11, 0xFF000000, Float.floatToRawIntBits((float) turn), 0,
                    far.sub(x).sub(y), -1.1, -1.1, far.add(x).sub(y), 1.1, -1.1, far.add(x).add(y), 1.1, 1.1, far.sub(x).add(y), -1.1, 1.1);
            return;
        }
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
            if (soft) {
                for (int half = -1; half < 1; half++) {
                    double r0 = Math.max(0, radius + half * halfWidth), r1 = Math.max(0, radius + (half + 1) * halfWidth);
                    double v0 = (r0 - radius) / halfWidth, v1 = (r1 - radius) / halfWidth;
                    V p = center.sub(camera);
                    softQuad(glow, LINE, LINE + 1, color & 0xFFFFFF, unit16(alpha) | unit16(alpha) << 16, 0xFFFFFFFF,
                            p.add(d0.mul(r0)), 0, v0, p.add(d0.mul(r1)), 0, v1, p.add(d1.mul(r1)), 1, v1, p.add(d1.mul(r0)), 1, v0);
                }
                continue;
            }
            for (int k = 0; k + 1 < ACROSS.length; k++) {
                double r0 = Math.max(0, radius + ACROSS[k] * halfWidth), r1 = Math.max(0, radius + ACROSS[k + 1] * halfWidth);
                face(center.add(d0.mul(r0)), center.add(d0.mul(r1)), center.add(d1.mul(r1)), center.add(d1.mul(r0)),
                        color, alpha * FALLOFF[k], alpha * FALLOFF[k + 1], alpha * FALLOFF[k + 1], alpha * FALLOFF[k]);
            }
        }
    }
}
