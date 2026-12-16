package com.itmecasey.arceffects;

import java.util.List;

/** Stand-ins for the Java 21 calls the shared code uses; the build swaps them in (see common-java17.gradle). */
public final class Java17 {
    private Java17() {
    }

    public static int clamp(long value, int min, int max) {
        return (int) Math.min(max, Math.max(min, value));
    }

    public static long clamp(long value, long min, long max) {
        return Math.min(max, Math.max(min, value));
    }

    public static double clamp(double value, double min, double max) {
        return Math.min(max, Math.max(min, value));
    }

    public static float clamp(float value, float min, float max) {
        return Math.min(max, Math.max(min, value));
    }

    public static <T> T first(List<T> list) {
        return list.get(0);
    }

    public static <T> T last(List<T> list) {
        return list.get(list.size() - 1);
    }
}
