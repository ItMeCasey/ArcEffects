#version 330
#extension GL_ARB_separate_shader_objects : require

#ifndef NO_FOG
#include <minecraft:fog.glsl>
#endif
#include <minecraft:dynamictransforms.glsl>

layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 2) in vec4 vertexColor;
layout(location = 3) in vec2 shapeCoord;
layout(location = 4) flat in ivec4 extra;
layout(location = 5) flat in vec4 lumps[5];

float lumpAt(int i) {
    return lumps[i / 4][i % 4];
}

layout(location = 0) out vec4 fragColor;

#ifdef PACK
// the world with glass and water, and without them
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
#endif

// These reproduce, point for point, the quads Canvas builds when there is no shader: the same sample positions, the same
// many-sided circles, straight lines between samples and the same rounding to 8 bits at each sample.

// profile() at the sample positions, so no pixel has to compute an exponential
const float ACROSS_F[9] = float[](0.0000000, 0.1248291, 0.4345006, 0.8207035, 1.0000000, 0.8207035, 0.4345006, 0.1248291, 0.0000000);
const float THIN_F[5] = float[](0.0000000, 0.4345006, 1.0000000, 0.4345006, 0.0000000);
const float ORB_FULL_F[6] = float[](1.0000000, 0.9008525, 0.6576453, 0.3560857, 0.1094208, 0.0000000);
const float ORB_SMALL_F[4] = float[](1.0000000, 0.6576453, 0.2226908, 0.0000000);
const float ORB_DOT_F[3] = float[](1.0000000, 0.4345006, 0.0000000);
const float CAP_F[5] = float[](1.0000000, 0.8207035, 0.4345006, 0.1248291, 0.0000000);

float q8(float x) {
    return floor(clamp(x, 0.0, 1.0) * 255.0) / 255.0;
}

float profile(float u) {
    const float edge = 0.018315639;
    return max(0.0, (exp(-4.0 * u * u) - edge) / (1.0 - edge));
}

const float ACROSS[9] = float[](-1.0, -0.7, -0.45, -0.22, 0.0, 0.22, 0.45, 0.7, 1.0);
const float THIN[5] = float[](-1.0, -0.45, 0.0, 0.45, 1.0);
const float ORB_FULL[6] = float[](0.0, 0.16, 0.32, 0.5, 0.72, 1.0);
const float ORB_SMALL[4] = float[](0.0, 0.32, 0.6, 1.0);
const float ORB_DOT[3] = float[](0.0, 0.45, 1.0);
const float CAP_FULL[5] = float[](0.0, 0.22, 0.45, 0.7, 1.0);
const float PUFF_R[5] = float[](0.0, 0.35, 0.62, 0.84, 1.0);
const float PUFF_A[5] = float[](1.0, 0.92, 0.66, 0.28, 0.0);

float stroke(vec2 p, int k) {
    bool thin = k >= 3;
    bool reversed = (k & 1) == 0;
    float A0 = float(extra.x) / 65535.0, A1 = float(extra.y) / 65535.0;
    float w0 = float(extra.z) / 65535.0, w1 = float(extra.w) / 65535.0;
    float t = clamp(p.x, 0.0, 1.0), lat = p.y;
    float s = clamp(lat / max(mix(w0, w1, t), 1e-9), -1.0, 1.0);
    float m = abs(s);
    int i;
    float lo, hi, flo, fhi;
    if (thin) {
        i = s < -0.45 ? 0 : s < 0.0 ? 1 : s < 0.45 ? 2 : 3;
        lo = THIN[i]; hi = THIN[i + 1]; flo = THIN_F[i]; fhi = THIN_F[i + 1];
    } else {
        int j = m < 0.22 ? 0 : m < 0.45 ? 1 : m < 0.7 ? 2 : 3;
        i = s < 0.0 ? 3 - j : 4 + j;
        lo = ACROSS[i]; hi = ACROSS[i + 1]; flo = ACROSS_F[i]; fhi = ACROSS_F[i + 1];
    }
    float va = q8(A0 * flo), vb = q8(A0 * fhi), vc = q8(A1 * fhi), vd = q8(A1 * flo);
    float xa = lo * w0, xb = hi * w0, xc = hi * w1, xd = lo * w1;
    if (!reversed) {
        if (lat > mix(xa, xc, t)) {
            float along = (vc - vb);
            float across = (vb - va) / max(xb - xa, 1e-12);
            return va + across * (lat - xa - t * (xc - xb)) + along * t;
        }
        float along = (vd - va);
        float across = (vc - vd) / max(xc - xd, 1e-12);
        return va + across * (lat - xa - t * (xd - xa)) + along * t;
    }
    if (lat < mix(xb, xd, t)) {
        float along = (vd - va);
        float across = (vb - va) / max(xb - xa, 1e-12);
        return va + across * (lat - xa - t * (xd - xa)) + along * t;
    }
    float along = (vc - vb);
    float across = (vc - vd) / max(xc - xd, 1e-12);
    return vc + across * (lat - xc - (t - 1.0) * (xc - xb)) + along * (t - 1.0);
}

float sided(vec2 p, int sides, float start) {
    float step = 6.28318531 / float(sides);
    float a = atan(p.y, p.x) - start;
    float s = floor(a / step);
    float a0 = start + s * step, a1 = a0 + step;
    vec2 d0 = vec2(cos(a0), sin(a0)), d1 = vec2(cos(a1), sin(a1));
    return (p.x * d1.y - p.y * d1.x + d0.x * p.y - d0.y * p.x) / sin(step);
}



float disc(float r, int k, float A) {
    if (r >= 1.0) return 0.0;
    float lo, hi, flo, fhi;
    if (k == 5) {
        int i = r < 0.16 ? 0 : r < 0.32 ? 1 : r < 0.5 ? 2 : r < 0.72 ? 3 : 4;
        lo = ORB_FULL[i]; hi = ORB_FULL[i + 1]; flo = ORB_FULL_F[i]; fhi = ORB_FULL_F[i + 1];
    } else if (k == 6) {
        int i = r < 0.32 ? 0 : r < 0.6 ? 1 : 2;
        lo = ORB_SMALL[i]; hi = ORB_SMALL[i + 1]; flo = ORB_SMALL_F[i]; fhi = ORB_SMALL_F[i + 1];
    } else if (k == 8) {
        int i = r < 0.22 ? 0 : r < 0.45 ? 1 : r < 0.7 ? 2 : 3;
        lo = CAP_FULL[i]; hi = CAP_FULL[i + 1]; flo = CAP_F[i]; fhi = CAP_F[i + 1];
    } else {
        int i = r < 0.45 ? 0 : 1;
        lo = ORB_DOT[i]; hi = ORB_DOT[i + 1]; flo = ORB_DOT_F[i]; fhi = ORB_DOT_F[i + 1];
    }
    return mix(q8(A * flo), q8(A * fhi), (r - lo) / (hi - lo));
}

void main() {
    vec4 color = vertexColor;
    int k = int(floor((shapeCoord.x + 4.0) / 8.0));
    vec2 p = vec2(shapeCoord.x - 8.0 * float(k), shapeCoord.y);
    float A = float(extra.x) / 65535.0;
    if (k >= 1 && k <= 4) {
        color.a = stroke(p, k);
    } else if (k == 5) {
        color.a = disc(sided(p, 20, 0.0), k, A);
    } else if (k == 6) {
        color.a = disc(sided(p, 10, 0.0), k, A);
    } else if (k == 7) {
        color.a = disc(sided(p, 6, 0.0), k, A);
    } else if (k == 8) {
        color.a = disc(sided(p, 12, -1.57079633), k, A);
    } else if (k == 9) {
        color.a = disc(sided(p, 6, -1.57079633), k, A);
    } else if (k == 10) {
        if (dot(p, p) > 1.16) discard;
        const float step = 0.34906585;
        float s = floor(atan(p.y, p.x) / step);
        float a0 = s * step, a1 = a0 + step;
        int i0 = (int(s) + 18) % 18;
        float l0 = lumpAt(i0), l1 = lumpAt((i0 + 1) % 18);
        vec2 d0 = vec2(cos(a0), sin(a0)), d1 = vec2(cos(a1), sin(a1));
        float r = ((p.x * d1.y - p.y * d1.x) / l0 + (d0.x * p.y - d0.y * p.x) / l1) / sin(step);
        if (r >= 1.0) discard;
        int i = r < 0.35 ? 0 : r < 0.62 ? 1 : r < 0.84 ? 2 : 3;
        float lo = PUFF_R[i], hi = PUFF_R[i + 1], f = (r - lo) / (hi - lo);
        vec3 inner = floor(vertexColor.rgb * 255.0 + 0.5);
        vec3 outer = vec3(float((extra.w >> 8) & 0xFF), float(extra.w & 0xFF), floor(vertexColor.a * 255.0 + 0.5));
        color.rgb = mix(floor(mix(inner, outer, lo) + 0.0001), floor(mix(inner, outer, hi) + 0.0001), f) / 255.0;
        float PA = float(extra.z) / 65535.0;
        color.a = mix(q8(PA * PUFF_A[i]), q8(PA * PUFF_A[i + 1]), f);
    }
    if (k == 11) {
        if (dot(p, p) > 1.16) discard;
        const float step = 0.52359878;
        float s = floor(atan(p.y, p.x) / step);
        float a0 = s * step, a1 = a0 + step;
        int i0 = (int(s) + 12) % 12;
        float l0 = lumpAt(i0), l1 = lumpAt((i0 + 1) % 12);
        vec2 d0 = vec2(cos(a0), sin(a0)), d1 = vec2(cos(a1), sin(a1));
        if (((p.x * d1.y - p.y * d1.x) / l0 + (d0.x * p.y - d0.y * p.x) / l1) / sin(step) > 1.0) discard;
        fragColor = vec4(0.0);
        return;
    }
    if (color.a <= 0.0) {
        discard;
    }
#ifdef PACK
    if (gl_FragCoord.z < texelFetch(Sampler1, ivec2(gl_FragCoord.xy), 0).r - 0.000001) {
        discard;
    }
    if (gl_FragCoord.z < texelFetch(Sampler0, ivec2(gl_FragCoord.xy), 0).r - 0.000001) {
        color.a *= 0.4;
    }
#endif
    color *= ColorModulator;
#ifndef NO_FOG
    color *= (1.0 - total_fog_value(sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd));
#endif
    fragColor = color;
}
