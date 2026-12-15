package com.itmecasey.arceffects.core;

/** A point or direction. Effects work in world coordinates; {@link Canvas} makes them camera-relative. */
public record V(double x, double y, double z) {
    public static final V ZERO = new V(0, 0, 0);
    public static final V UP = new V(0, 1, 0);

    public V add(V o) {
        return new V(x + o.x, y + o.y, z + o.z);
    }

    public V add(double dx, double dy, double dz) {
        return new V(x + dx, y + dy, z + dz);
    }

    public V sub(V o) {
        return new V(x - o.x, y - o.y, z - o.z);
    }

    public V mul(double s) {
        return new V(x * s, y * s, z * s);
    }

    public double dot(V o) {
        return x * o.x + y * o.y + z * o.z;
    }

    public V cross(V o) {
        return new V(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x);
    }

    public double len() {
        return Math.sqrt(dot(this));
    }

    /** This direction at length 1, or {@link #UP} if it has no length. */
    public V norm() {
        double l = len();
        return l < 1e-9 ? UP : mul(1 / l);
    }

    public V lerp(V o, double t) {
        return new V(x + (o.x - x) * t, y + (o.y - y) * t, z + (o.z - z) * t);
    }

    /** Some unit vector at right angles to this one. */
    public V side() {
        V n = norm();
        return n.cross(Math.abs(n.y) > 0.9 ? new V(1, 0, 0) : UP).norm();
    }
}
