#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>

layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 2) in vec3 vRelPos;
layout(location = 3) in vec2 vWorldUV;
layout(location = 4) in vec2 vLocalUV;
layout(location = 5) in vec3 vNormal;
layout(location = 6) in vec3 vEdgeColor;
layout(location = 7) flat in int vEdgeMask;
layout(location = 8) in vec2 vQuadSize;
layout(location = 9) in vec3 vViewPos;
layout(location = 10) in vec3 vViewNormal;

layout(location = 0) out vec4 fragColor;

// DynamicTransforms packing:
// TextureMat[0] = (time, opacity, intensity, speed)
// TextureMat[1] = (scale, edgeWidth, edgeIntensity, fresnelStrength)
// TextureMat[2] = (styleP0, styleP1, styleP2, styleP3)
// TextureMat[3] = (styleP4, styleP5, styleId, float(primaryRGB))
// ModelOffset   = secondaryColor (r, g, b in 0..1)
// ColorModulator = (rippleRelX, rippleRelY, rippleRelZ, rippleStrengthAndRadius)
//                  where strength = fract(w) * 4.0 and radius = floor(w) * 0.25 (or w == 0 when disabled)

vec3 unpackRgb(float packedRgb) {
    int c = int(packedRgb + 0.5);
    return vec3(float((c >> 16) & 255), float((c >> 8) & 255), float(c & 255)) / 255.0;
}

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

vec2 hash22(vec2 p) {
    float n = sin(dot(p, vec2(41.1, 289.7)));
    return fract(vec2(262144.0, 32768.0) * n);
}

float valueNoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + vec2(1.0, 0.0));
    float c = hash21(i + vec2(0.0, 1.0));
    float d = hash21(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

float fbm(vec2 p) {
    float v = 0.0;
    float amp = 0.5;
    mat2 rot = mat2(0.80, 0.60, -0.60, 0.80);
    for (int i = 0; i < 4; i++) {
        v += amp * valueNoise(p);
        p = rot * p * 2.03 + vec2(17.1, 31.7);
        amp *= 0.5;
    }
    return v;
}

// Signed edge distance for a flat-top hexagonal honeycomb grid
float hexEdgeDist(vec2 p) {
    const vec2 s = vec2(1.0, 1.7320508);
    vec4 hC = floor(vec4(p, p - vec2(0.5, 1.0)) / s.xyxy) + 0.5;
    vec4 h = vec4(p - hC.xy * s, p - (hC.zw + 0.5) * s);
    vec2 hv = dot(h.xy, h.xy) < dot(h.zw, h.zw) ? h.xy : h.zw;
    hv = abs(hv);
    return 0.5 - max(dot(hv, s * 0.5), hv.x);
}

// Thin-film soap-bubble iridescence palette
vec3 spectral(float t) {
    return 0.62 + 0.38 * cos(6.2831853 * (t + vec3(0.00, 0.33, 0.67)));
}

void main() {
    float uTime = TextureMat[0].x;
    float uOpacity = TextureMat[0].y;
    float uIntensity = TextureMat[0].z;
    float uSpeed = TextureMat[0].w;

    float uScale = max(TextureMat[1].x, 0.05);
    float uEdgeWidth = TextureMat[1].y;
    float uEdgeIntensity = TextureMat[1].z;
    float uFresnel = TextureMat[1].w;

    float p0 = TextureMat[2].x;
    float p1 = TextureMat[2].y;
    float p2 = TextureMat[2].z;
    float p3 = TextureMat[2].w;
    float p4 = TextureMat[3].x;
    float p5 = TextureMat[3].y;
    int uStyle = int(TextureMat[3].z + 0.5);

    vec3 primaryCol = unpackRgb(TextureMat[3].w);
    vec3 secondaryCol = clamp(ModelOffset, 0.0, 1.0);
    vec3 edgeCol = vEdgeColor;

    float t = uTime * uSpeed;
    vec2 wp = vWorldUV * uScale;

    // View-angle Fresnel factor in view space (double-sided so thin barriers look crisp from both sides)
    vec3 V = normalize(-vViewPos);
    vec3 N = normalize(vViewNormal);
    float ndv = abs(dot(N, V));
    float fresnel = pow(1.0 - clamp(ndv, 0.0, 1.0), 2.4);

    // Outer perimeter border glow (ONLY on edges whose neighbor is NOT another forcefield block)
    float edgeDist = 10.0;
    if ((vEdgeMask & 1) != 0) edgeDist = min(edgeDist, vLocalUV.x);
    if ((vEdgeMask & 2) != 0) edgeDist = min(edgeDist, vQuadSize.x - vLocalUV.x);
    if ((vEdgeMask & 4) != 0) edgeDist = min(edgeDist, vLocalUV.y);
    if ((vEdgeMask & 8) != 0) edgeDist = min(edgeDist, vQuadSize.y - vLocalUV.y);

    float edgeCore = uEdgeWidth > 0.001 ? smoothstep(uEdgeWidth * 0.28, 0.0, edgeDist) : 0.0;
    float edgeGlow = uEdgeWidth > 0.001 ? pow(max(0.0, 1.0 - edgeDist / uEdgeWidth), 2.2) : 0.0;
    float borderFactor = clamp(edgeGlow * 0.72 + edgeCore * 0.85, 0.0, 1.6) * uEdgeIntensity;

    // Optional entity proximity & walk-through expanding ripple
    // ColorModulator.w encoding:
    //   0.0         -> off
    //   > 0.0       -> walk-through shockwave: floor(w) = radius*4, fract(w) = progress (0..0.999)
    //   < 0.0       -> tight contact glow (only within ~0.6 blocks of the pane)
    float rippleGlow = 0.0;
    float ripPacked = ColorModulator.w;
    if (abs(ripPacked) > 0.001) {
        bool isShockwave = ripPacked > 0.0;
        float ap = abs(ripPacked);
        float ripRadius = max(floor(ap) * 0.25, 0.5);
        vec3 ripDelta = vRelPos - ColorModulator.xyz;
        float dist3 = length(ripDelta);
        if (dist3 < ripRadius) {
            if (isShockwave) {
                float prog = clamp(fract(ap), 0.0, 1.0);
                float fade = (1.0 - prog) * (1.0 - prog * 0.45);
                float ringR = prog * ripRadius;
                float leadRing = exp(-pow((dist3 - ringR) * 4.5, 2.0));
                float trailRing = exp(-pow((dist3 - max(0.0, ringR - 0.5)) * 5.0, 2.0)) * 0.5;
                float coreFlash = exp(-dist3 * dist3 * 2.8) * max(0.0, 1.0 - prog * 2.5) * 0.85;
                rippleGlow = (leadRing + trailRing + coreFlash) * fade * 1.5;
            } else {
                // Tight contact glow only when practically touching the pane
                float contactR = min(ripRadius, 0.65);
                if (dist3 < contactR) {
                    float ripStrength = fract(ap) * 4.0;
                    float falloff = 1.0 - dist3 / contactR;
                    rippleGlow = (falloff * falloff) * 0.55 * ripStrength;
                }
            }
        }
    }

    vec3 outCol = primaryCol;
    float outAlpha = uOpacity;

    if (uStyle == 0) {
        // 1. HEX_LATTICE: p0=hexScale, p1=lineWidth, p2=pulseSpeed, p3=pulseWidth, p4=pulseAngle, p5=pulseIntensity
        float hDist = hexEdgeDist(wp * max(p0, 0.2));
        float line = smoothstep(p1, p1 * 0.22, hDist);
        float innerBevel = smoothstep(p1 * 2.6, 0.0, hDist) * 0.22;

        vec2 dir = vec2(cos(p4), sin(p4));
        float sweepCoord = dot(wp, dir) * 0.28 - t * p2 * 0.55;
        float sweep = pow(max(0.0, 1.0 - abs(fract(sweepCoord) - 0.5) / max(p3 * 0.5, 0.05)), 2.0);

        float cellShimmer = 0.85 + 0.15 * sin(t * 1.4 + dot(floor(wp * p0), vec2(1.7, 2.3)));
        float energy = line * (0.72 + sweep * p5) * cellShimmer + innerBevel * (0.4 + 0.6 * sweep);
        outCol = mix(primaryCol, secondaryCol, clamp(sweep * 0.65 + line * 0.3, 0.0, 1.0));
        outAlpha = uOpacity * 0.72 + energy * 0.62;
    } else if (uStyle == 1) {
        // 2. AURORA_VEIL (Default): p0=ribbonFreq, p1=warpAmp, p2=softness, p3=flowAngle, p4=colorShift, p5=sparkle
        float ca = cos(p3), sa = sin(p3);
        vec2 rotP = vec2(wp.x * ca - wp.y * sa, wp.x * sa + wp.y * ca);

        float warp1 = fbm(wp * 0.32 + vec2(t * 0.16, -t * 0.12)) - 0.5;
        float warp2 = fbm(wp * 0.55 - vec2(t * 0.11, t * 0.19) + 5.2) - 0.5;

        float phase1 = rotP.x * p0 * 1.85 + warp1 * p1 * 3.1 - t * 0.45;
        float phase2 = (rotP.x + 0.65) * p0 * 1.35 + warp2 * p1 * 2.4 - t * 0.32 + 1.9;
        float r1 = pow(max(0.0, 0.5 + 0.5 * sin(phase1)), mix(6.0, 1.8, clamp(p2, 0.0, 1.0)));
        float r2 = pow(max(0.0, 0.5 + 0.5 * sin(phase2)), mix(5.0, 1.5, clamp(p2, 0.0, 1.0)));

        // Vertical fade softens curtain top/bottom gently
        float curtain = clamp(r1 * 0.88 + r2 * 0.64, 0.0, 1.3);
        float shiftMask = clamp(r2 * 0.85 + 0.22 * sin(wp.x * 0.6 + wp.y * 0.4 + t * 0.4), 0.0, 1.0) * p4;
        vec3 ribbonCol = mix(primaryCol, secondaryCol, shiftMask);
        ribbonCol = mix(ribbonCol, vec3(0.92, 1.0, 1.0), pow(r1, 3.0) * 0.35);

        // Subtle caustic motes inside the ribbons
        vec2 spCell = floor(wp * 5.0 + vec2(0.0, -t * 0.4));
        vec2 spFrac = fract(wp * 5.0 + vec2(0.0, -t * 0.4)) - 0.5;
        float spH = hash21(spCell);
        float spTwinkle = 0.5 + 0.5 * sin(t * 3.2 + spH * 28.0);
        float mote = spH > 0.84 ? smoothstep(0.24, 0.03, length(spFrac)) * spTwinkle * p5 * (0.3 + curtain) : 0.0;

        outCol = ribbonCol + vec3(0.85, 0.98, 1.0) * mote;
        outAlpha = uOpacity * 0.58 + curtain * 0.46 + mote * 0.65;
    } else if (uStyle == 2) {
        // 3. PRISMATIC_SHIMMER: p0=swirlScale, p1=warpStrength, p2=bandFreq, p3=iridescence, p4=fresnelBias, p5=shimmerSpeed
        vec2 q = wp * max(p0, 0.15);
        float st = t * p5;
        vec2 w1 = vec2(fbm(q + vec2(st * 0.14, -st * 0.11)), fbm(q + vec2(4.1, 2.7) - vec2(st * 0.12, st * 0.15)));
        float swirl = fbm(q + (w1 - 0.5) * p1 * 2.2 + vec2(-st * 0.09, st * 0.07));

        float contour = sin((swirl * p2 * 6.2831853) + fresnel * 3.8 + st * 0.35);
        float band = pow(0.5 + 0.5 * contour, 3.0);
        vec3 iris = spectral(swirl * 1.6 + fresnel * 1.15 + st * 0.08);
        vec3 tint = mix(primaryCol, secondaryCol, 0.5 + 0.5 * sin(swirl * 5.0));

        float viewBoost = 0.42 + fresnel * p4 * 1.15;
        outCol = mix(tint, iris, clamp(p3 * (0.35 + 0.65 * fresnel), 0.0, 1.0));
        outAlpha = uOpacity * 0.45 + band * viewBoost * 0.42 + fresnel * 0.22;
    } else {
        // 4. PARTICLE_MATRIX: p0=gridDensity, p1=dotSize, p2=streamDensity, p3=streamSpeed, p4=direction, p5=sparkIntensity
        float dens = max(p0, 1.0);
        vec2 gUV = wp * dens;
        vec2 gCell = floor(gUV);
        vec2 gFrac = fract(gUV) - 0.5;
        float dotShape = smoothstep(p1 + 0.06, max(p1 - 0.04, 0.01), length(gFrac));
        float dotPulse = 0.7 + 0.3 * sin(t * 2.2 + hash21(gCell) * 18.0);
        float gridAlpha = dotShape * dotPulse * 0.42;

        // Vertical data/energy streaks in staggered columns
        float colId = floor(wp.x * dens * 0.5);
        float colX = fract(wp.x * dens * 0.5) - 0.5;
        float colHash = hash21(vec2(colId, 13.7));
        float streamMask = 0.0;
        if (colHash < clamp(p2, 0.0, 1.0)) {
            float spd = (0.45 + 0.95 * fract(colHash * 7.3)) * p3;
            float dirSign = p4 >= 0.0 ? 1.0 : -1.0;
            float sy = fract(wp.y * 0.32 - dirSign * t * spd * 0.45 + colHash * 5.1);
            float head = smoothstep(0.18, 0.0, abs(sy - 0.92));
            float tail = smoothstep(0.0, 0.92, sy) * smoothstep(1.0, 0.92, sy) * 0.85;
            float colWidth = smoothstep(0.24, 0.03, abs(colX));
            streamMask = (tail * 0.75 + head * 1.2) * colWidth;
        }

        // Floating bright motes/sparks
        vec2 mUV = wp * (dens * 0.38) + vec2(0.0, -p4 * t * 0.25);
        vec2 mCell = floor(mUV);
        vec2 mFrac = fract(mUV) - 0.5;
        vec2 mRand = hash22(mCell);
        float spark = 0.0;
        if (mRand.x > 0.72) {
            float d = length(mFrac - (mRand - 0.5) * 0.55);
            float tw = pow(max(0.0, sin(t * (2.5 + mRand.y * 3.0) + mRand.x * 40.0)), 2.0);
            spark = smoothstep(0.22, 0.02, d) * tw * p5;
        }

        outCol = mix(primaryCol, secondaryCol, clamp(streamMask * 0.55 + spark * 0.9, 0.0, 1.0));
        outAlpha = uOpacity * 0.55 + gridAlpha + streamMask * 0.52 + spark * 0.78;
    }

    // Apply Fresnel, outer perimeter border highlight, and entity proximity ripple
    outCol = mix(outCol, edgeCol, clamp(borderFactor * 0.82 + fresnel * uFresnel * 0.28, 0.0, 1.0));
    outCol += secondaryCol * (rippleGlow * 0.65);
    outCol *= uIntensity;

    float finalAlpha = clamp((outAlpha + borderFactor * 0.62 + fresnel * uFresnel * 0.14 + rippleGlow * 0.45) * max(uIntensity, 0.25), 0.0, 0.94);

    if (finalAlpha <= 0.004) {
        discard;
    }

    vec4 result = vec4(outCol, finalAlpha);
    float fog = total_fog_value(sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd);
    result.a *= (1.0 - fog);
    fragColor = result;
}
