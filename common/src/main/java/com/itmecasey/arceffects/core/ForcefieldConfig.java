package com.itmecasey.arceffects.core;

/**
 * Full configuration for the continuous multi-block Energy Forcefield effect.
 * Immutable so callers can safely share or derive presets with fluent {@code with*} methods.
 * All four style presets share the base geometry, world-space mapping, perimeter glow,
 * Fresnel brightening, and optional entity proximity ripple.
 */
public record ForcefieldConfig(
        Style style,
        int color,
        int secondaryColor,
        int edgeColor,
        float opacity,
        float intensity,
        float speed,
        float scale,
        float edgeWidth,
        float edgeIntensity,
        float fresnelStrength,
        float thickness,
        boolean rippleEnabled,
        float rippleRadius,
        float rippleStrength,
        HexParams hex,
        AuroraParams aurora,
        PrismaticParams prismatic,
        MatrixParams matrix
) {
    public enum Style {
        HEX_LATTICE(0, "hex_lattice"),
        AURORA_VEIL(1, "aurora_veil"),
        PRISMATIC_SHIMMER(2, "prismatic_shimmer"),
        PARTICLE_MATRIX(3, "particle_matrix");

        private final int id;
        private final String name;

        Style(int id, String name) {
            this.id = id;
            this.name = name;
        }

        public int id() {
            return id;
        }

        public String serializedName() {
            return name;
        }

        public static Style byName(String name) {
            if (name == null) {
                return AURORA_VEIL;
            }
            String lower = name.trim().toLowerCase();
            for (Style s : values()) {
                if (s.name.equals(lower) || s.name().toLowerCase().equals(lower)) {
                    return s;
                }
            }
            throw new IllegalArgumentException("Unknown forcefield style: " + name);
        }
    }

    /** Parameters for {@link Style#HEX_LATTICE}. */
    public record HexParams(
            float hexScale,
            float lineWidth,
            float pulseSpeed,
            float pulseWidth,
            float pulseAngle,
            float pulseIntensity
    ) {
        public static final HexParams DEFAULT = new HexParams(2.2f, 0.08f, 0.9f, 0.35f, 0.35f, 1.35f);

        public HexParams hexScale(float v) { return new HexParams(v, lineWidth, pulseSpeed, pulseWidth, pulseAngle, pulseIntensity); }
        public HexParams lineWidth(float v) { return new HexParams(hexScale, v, pulseSpeed, pulseWidth, pulseAngle, pulseIntensity); }
        public HexParams pulseSpeed(float v) { return new HexParams(hexScale, lineWidth, v, pulseWidth, pulseAngle, pulseIntensity); }
        public HexParams pulseWidth(float v) { return new HexParams(hexScale, lineWidth, pulseSpeed, v, pulseAngle, pulseIntensity); }
        public HexParams pulseAngle(float v) { return new HexParams(hexScale, lineWidth, pulseSpeed, pulseWidth, v, pulseIntensity); }
        public HexParams pulseIntensity(float v) { return new HexParams(hexScale, lineWidth, pulseSpeed, pulseWidth, pulseAngle, v); }
    }

    /** Parameters for {@link Style#AURORA_VEIL}. */
    public record AuroraParams(
            float ribbonFrequency,
            float warpAmplitude,
            float softness,
            float flowAngle,
            float colorShift,
            float sparkle
    ) {
        public static final AuroraParams DEFAULT = new AuroraParams(1.15f, 0.9f, 0.55f, 0.65f, 0.6f, 0.45f);

        public AuroraParams ribbonFrequency(float v) { return new AuroraParams(v, warpAmplitude, softness, flowAngle, colorShift, sparkle); }
        public AuroraParams warpAmplitude(float v) { return new AuroraParams(ribbonFrequency, v, softness, flowAngle, colorShift, sparkle); }
        public AuroraParams softness(float v) { return new AuroraParams(ribbonFrequency, warpAmplitude, v, flowAngle, colorShift, sparkle); }
        public AuroraParams flowAngle(float v) { return new AuroraParams(ribbonFrequency, warpAmplitude, softness, v, colorShift, sparkle); }
        public AuroraParams colorShift(float v) { return new AuroraParams(ribbonFrequency, warpAmplitude, softness, flowAngle, v, sparkle); }
        public AuroraParams sparkle(float v) { return new AuroraParams(ribbonFrequency, warpAmplitude, softness, flowAngle, colorShift, v); }
    }

    /** Parameters for {@link Style#PRISMATIC_SHIMMER}. */
    public record PrismaticParams(
            float swirlScale,
            float warpStrength,
            float bandFrequency,
            float iridescence,
            float fresnelBias,
            float shimmerSpeed
    ) {
        public static final PrismaticParams DEFAULT = new PrismaticParams(0.85f, 1.35f, 2.6f, 0.85f, 1.0f, 0.8f);

        public PrismaticParams swirlScale(float v) { return new PrismaticParams(v, warpStrength, bandFrequency, iridescence, fresnelBias, shimmerSpeed); }
        public PrismaticParams warpStrength(float v) { return new PrismaticParams(swirlScale, v, bandFrequency, iridescence, fresnelBias, shimmerSpeed); }
        public PrismaticParams bandFrequency(float v) { return new PrismaticParams(swirlScale, warpStrength, v, iridescence, fresnelBias, shimmerSpeed); }
        public PrismaticParams iridescence(float v) { return new PrismaticParams(swirlScale, warpStrength, bandFrequency, v, fresnelBias, shimmerSpeed); }
        public PrismaticParams fresnelBias(float v) { return new PrismaticParams(swirlScale, warpStrength, bandFrequency, iridescence, v, shimmerSpeed); }
        public PrismaticParams shimmerSpeed(float v) { return new PrismaticParams(swirlScale, warpStrength, bandFrequency, iridescence, fresnelBias, v); }
    }

    /** Parameters for {@link Style#PARTICLE_MATRIX}. */
    public record MatrixParams(
            float gridDensity,
            float dotSize,
            float streamDensity,
            float streamSpeed,
            float direction,
            float sparkIntensity
    ) {
        public static final MatrixParams DEFAULT = new MatrixParams(8.0f, 0.16f, 0.34f, 1.0f, -1.0f, 0.85f);

        public MatrixParams gridDensity(float v) { return new MatrixParams(v, dotSize, streamDensity, streamSpeed, direction, sparkIntensity); }
        public MatrixParams dotSize(float v) { return new MatrixParams(gridDensity, v, streamDensity, streamSpeed, direction, sparkIntensity); }
        public MatrixParams streamDensity(float v) { return new MatrixParams(gridDensity, dotSize, v, streamSpeed, direction, sparkIntensity); }
        public MatrixParams streamSpeed(float v) { return new MatrixParams(gridDensity, dotSize, streamDensity, v, direction, sparkIntensity); }
        public MatrixParams direction(float v) { return new MatrixParams(gridDensity, dotSize, streamDensity, streamSpeed, v, sparkIntensity); }
        public MatrixParams sparkIntensity(float v) { return new MatrixParams(gridDensity, dotSize, streamDensity, streamSpeed, direction, v); }
    }

    /** Default style is {@link Style#AURORA_VEIL}. */
    public static final ForcefieldConfig DEFAULT = preset(Style.AURORA_VEIL);

    /** Returns the reference-matched default preset for the given style. */
    public static ForcefieldConfig preset(Style style) {
        return switch (style) {
            case HEX_LATTICE -> new ForcefieldConfig(
                    Style.HEX_LATTICE,
                    0x5CE6FF, 0xD2FFFF, 0x9BF6FF,
                    0.18f, 1.0f, 1.0f, 1.0f,
                    0.22f, 1.25f, 0.65f, 0.0f,
                    true, 2.8f, 1.25f,
                    HexParams.DEFAULT, AuroraParams.DEFAULT, PrismaticParams.DEFAULT, MatrixParams.DEFAULT
            );
            case AURORA_VEIL -> new ForcefieldConfig(
                    Style.AURORA_VEIL,
                    0x4CE8D8, 0xB492FF, 0x8EF2FF,
                    0.20f, 1.0f, 1.0f, 1.0f,
                    0.24f, 1.20f, 0.60f, 0.0f,
                    true, 2.8f, 1.25f,
                    HexParams.DEFAULT, AuroraParams.DEFAULT, PrismaticParams.DEFAULT, MatrixParams.DEFAULT
            );
            case PRISMATIC_SHIMMER -> new ForcefieldConfig(
                    Style.PRISMATIC_SHIMMER,
                    0x8EE4FF, 0xFFB8E8, 0xC8F4FF,
                    0.10f, 1.0f, 1.0f, 1.0f,
                    0.20f, 1.10f, 1.15f, 0.0f,
                    true, 2.8f, 1.25f,
                    HexParams.DEFAULT, AuroraParams.DEFAULT, PrismaticParams.DEFAULT, MatrixParams.DEFAULT
            );
            case PARTICLE_MATRIX -> new ForcefieldConfig(
                    Style.PARTICLE_MATRIX,
                    0x52D8FF, 0xE6FFFF, 0x9BF4FF,
                    0.14f, 1.0f, 1.0f, 1.0f,
                    0.22f, 1.25f, 0.55f, 0.0f,
                    true, 2.8f, 1.25f,
                    HexParams.DEFAULT, AuroraParams.DEFAULT, PrismaticParams.DEFAULT, MatrixParams.DEFAULT
            );
        };
    }

    /** Returns the 6 packed float uniforms for the active style. */
    public float[] activeStyleParams() {
        float[] out = new float[6];
        copyActiveStyleParams(out);
        return out;
    }

    /** Writes the 6 packed float uniforms for the active style into {@code out} without allocating. */
    public void copyActiveStyleParams(float[] out) {
        switch (style) {
            case HEX_LATTICE -> {
                out[0] = hex.hexScale(); out[1] = hex.lineWidth(); out[2] = hex.pulseSpeed();
                out[3] = hex.pulseWidth(); out[4] = hex.pulseAngle(); out[5] = hex.pulseIntensity();
            }
            case AURORA_VEIL -> {
                out[0] = aurora.ribbonFrequency(); out[1] = aurora.warpAmplitude(); out[2] = aurora.softness();
                out[3] = aurora.flowAngle(); out[4] = aurora.colorShift(); out[5] = aurora.sparkle();
            }
            case PRISMATIC_SHIMMER -> {
                out[0] = prismatic.swirlScale(); out[1] = prismatic.warpStrength(); out[2] = prismatic.bandFrequency();
                out[3] = prismatic.iridescence(); out[4] = prismatic.fresnelBias(); out[5] = prismatic.shimmerSpeed();
            }
            case PARTICLE_MATRIX -> {
                out[0] = matrix.gridDensity(); out[1] = matrix.dotSize(); out[2] = matrix.streamDensity();
                out[3] = matrix.streamSpeed(); out[4] = matrix.direction(); out[5] = matrix.sparkIntensity();
            }
        }
    }

    public ForcefieldConfig style(Style v) {
        return new ForcefieldConfig(v, color, secondaryColor, edgeColor, opacity, intensity, speed, scale,
                edgeWidth, edgeIntensity, fresnelStrength, thickness, rippleEnabled, rippleRadius, rippleStrength,
                hex, aurora, prismatic, matrix);
    }

    public ForcefieldConfig color(int rgb) {
        return new ForcefieldConfig(style, rgb & 0xFFFFFF, secondaryColor, edgeColor, opacity, intensity, speed, scale,
                edgeWidth, edgeIntensity, fresnelStrength, thickness, rippleEnabled, rippleRadius, rippleStrength,
                hex, aurora, prismatic, matrix);
    }

    public ForcefieldConfig secondaryColor(int rgb) {
        return new ForcefieldConfig(style, color, rgb & 0xFFFFFF, edgeColor, opacity, intensity, speed, scale,
                edgeWidth, edgeIntensity, fresnelStrength, thickness, rippleEnabled, rippleRadius, rippleStrength,
                hex, aurora, prismatic, matrix);
    }

    public ForcefieldConfig edgeColor(int rgb) {
        return new ForcefieldConfig(style, color, secondaryColor, rgb & 0xFFFFFF, opacity, intensity, speed, scale,
                edgeWidth, edgeIntensity, fresnelStrength, thickness, rippleEnabled, rippleRadius, rippleStrength,
                hex, aurora, prismatic, matrix);
    }

    public ForcefieldConfig opacity(float v) {
        return new ForcefieldConfig(style, color, secondaryColor, edgeColor, clamp(v, 0f, 1f), intensity, speed, scale,
                edgeWidth, edgeIntensity, fresnelStrength, thickness, rippleEnabled, rippleRadius, rippleStrength,
                hex, aurora, prismatic, matrix);
    }

    public ForcefieldConfig intensity(float v) {
        return new ForcefieldConfig(style, color, secondaryColor, edgeColor, opacity, Math.max(0f, v), speed, scale,
                edgeWidth, edgeIntensity, fresnelStrength, thickness, rippleEnabled, rippleRadius, rippleStrength,
                hex, aurora, prismatic, matrix);
    }

    public ForcefieldConfig speed(float v) {
        return new ForcefieldConfig(style, color, secondaryColor, edgeColor, opacity, intensity, Math.max(0f, v), scale,
                edgeWidth, edgeIntensity, fresnelStrength, thickness, rippleEnabled, rippleRadius, rippleStrength,
                hex, aurora, prismatic, matrix);
    }

    public ForcefieldConfig scale(float v) {
        return new ForcefieldConfig(style, color, secondaryColor, edgeColor, opacity, intensity, speed, Math.max(0.05f, v),
                edgeWidth, edgeIntensity, fresnelStrength, thickness, rippleEnabled, rippleRadius, rippleStrength,
                hex, aurora, prismatic, matrix);
    }

    public ForcefieldConfig edgeWidth(float v) {
        return new ForcefieldConfig(style, color, secondaryColor, edgeColor, opacity, intensity, speed, scale,
                Math.max(0f, v), edgeIntensity, fresnelStrength, thickness, rippleEnabled, rippleRadius, rippleStrength,
                hex, aurora, prismatic, matrix);
    }

    public ForcefieldConfig edgeIntensity(float v) {
        return new ForcefieldConfig(style, color, secondaryColor, edgeColor, opacity, intensity, speed, scale,
                edgeWidth, Math.max(0f, v), fresnelStrength, thickness, rippleEnabled, rippleRadius, rippleStrength,
                hex, aurora, prismatic, matrix);
    }

    public ForcefieldConfig fresnelStrength(float v) {
        return new ForcefieldConfig(style, color, secondaryColor, edgeColor, opacity, intensity, speed, scale,
                edgeWidth, edgeIntensity, Math.max(0f, v), thickness, rippleEnabled, rippleRadius, rippleStrength,
                hex, aurora, prismatic, matrix);
    }

    public ForcefieldConfig thickness(float v) {
        return new ForcefieldConfig(style, color, secondaryColor, edgeColor, opacity, intensity, speed, scale,
                edgeWidth, edgeIntensity, fresnelStrength, clamp(v, 0f, 1f), rippleEnabled, rippleRadius, rippleStrength,
                hex, aurora, prismatic, matrix);
    }

    public ForcefieldConfig ripple(boolean enabled, float radius, float strength) {
        return new ForcefieldConfig(style, color, secondaryColor, edgeColor, opacity, intensity, speed, scale,
                edgeWidth, edgeIntensity, fresnelStrength, thickness, enabled, Math.max(0.1f, radius), Math.max(0f, strength),
                hex, aurora, prismatic, matrix);
    }

    public ForcefieldConfig hex(HexParams v) {
        return new ForcefieldConfig(style, color, secondaryColor, edgeColor, opacity, intensity, speed, scale,
                edgeWidth, edgeIntensity, fresnelStrength, thickness, rippleEnabled, rippleRadius, rippleStrength,
                v, aurora, prismatic, matrix);
    }

    public ForcefieldConfig aurora(AuroraParams v) {
        return new ForcefieldConfig(style, color, secondaryColor, edgeColor, opacity, intensity, speed, scale,
                edgeWidth, edgeIntensity, fresnelStrength, thickness, rippleEnabled, rippleRadius, rippleStrength,
                hex, v, prismatic, matrix);
    }

    public ForcefieldConfig prismatic(PrismaticParams v) {
        return new ForcefieldConfig(style, color, secondaryColor, edgeColor, opacity, intensity, speed, scale,
                edgeWidth, edgeIntensity, fresnelStrength, thickness, rippleEnabled, rippleRadius, rippleStrength,
                hex, aurora, v, matrix);
    }

    public ForcefieldConfig matrix(MatrixParams v) {
        return new ForcefieldConfig(style, color, secondaryColor, edgeColor, opacity, intensity, speed, scale,
                edgeWidth, edgeIntensity, fresnelStrength, thickness, rippleEnabled, rippleRadius, rippleStrength,
                hex, aurora, prismatic, v);
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
