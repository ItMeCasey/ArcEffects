#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>

layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 2) in vec3 vRelPos;
layout(location = 3) in vec2 vWorldUV;
layout(location = 4) in vec2 vLocalUV;
layout(location = 5) in vec3 vColor;
layout(location = 6) flat in int vSubKind;
layout(location = 7) in vec3 vViewPos;
layout(location = 8) in vec3 vViewNormal;

layout(location = 0) out vec4 fragColor;

// DynamicTransforms packing:
// TextureMat[0] = (time, opacity, intensity, speed)
// TextureMat[1] = (radius, paramA, paramB, mode)
//                 mode: 0=SONAR, 1=LIGHT_SHAFT, 2=GROUND_MIST, 3=WATER_FX
// TextureMat[2] = (centerRelX, centerRelY, centerRelZ, progress)
// ModelOffset   = secondaryColor (r, g, b in 0..1)

float hash21(vec2 p) {
    p = fract(p * vec2(127.1, 311.7));
    p += dot(p, p + 34.5);
    return fract(p.x * p.y);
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
    float a = 0.5;
    mat2 rot = mat2(0.8, 0.6, -0.6, 0.8);
    for (int i = 0; i < 4; i++) {
        v += a * valueNoise(p);
        p = rot * p * 2.02 + vec2(11.3, 27.9);
        a *= 0.5;
    }
    return v;
}

// Smooth Voronoi edge distance for water caustics
float caustics(vec2 p, float t) {
    vec2 n = floor(p);
    vec2 f = fract(p);
    float md = 8.0;
    for (int j = -1; j <= 1; j++) {
        for (int i = -1; i <= 1; i++) {
            vec2 g = vec2(float(i), float(j));
            float h = hash21(n + g);
            vec2 o = 0.5 + 0.42 * sin(t * 0.9 + 6.2831 * vec2(h, fract(h * 17.3)));
            vec2 r = g + o - f;
            md = min(md, dot(r, r));
        }
    }
    return pow(clamp(sqrt(md), 0.0, 1.0), 3.0);
}

void main() {
    float uTime = TextureMat[0].x;
    float uOpacity = TextureMat[0].y;
    float uIntensity = TextureMat[0].z;
    float uSpeed = TextureMat[0].w;

    float uRadius = max(TextureMat[1].x, 0.5);
    float uParamA = TextureMat[1].y;
    float uParamB = TextureMat[1].z;
    int uMode = int(TextureMat[1].w + 0.5);

    vec3 center = TextureMat[2].xyz;
    float uProgress = clamp(TextureMat[2].w, 0.0, 1.0);

    vec3 primaryCol = vColor;
    vec3 secondaryCol = clamp(ModelOffset, 0.0, 1.0);
    float t = uTime * uSpeed;

    vec3 V = normalize(-vViewPos);
    vec3 N = normalize(vViewNormal);
    float ndv = abs(dot(N, V));

    vec3 outCol = primaryCol;
    float outAlpha = 0.0;

    if (uMode == 0) {
        // 0. SONAR / BLOCK SCANNER PULSE
        float dist = length(vRelPos - center);
        float waveR = uProgress * uRadius;
        float bandW = max(uParamA, 0.8);
        float wave = exp(-pow((dist - waveR) / (bandW * 0.45), 2.0));
        float trail = smoothstep(waveR, max(0.0, waveR - bandW * 2.4), dist) * step(dist, waveR) * 0.35;
        float fade = (1.0 - uProgress * 0.65) * smoothstep(uRadius, uRadius * 0.8, dist);

        // Crisp block wireframe edge highlight
        float ex = min(vLocalUV.x, 1.0 - vLocalUV.x);
        float ey = min(vLocalUV.y, 1.0 - vLocalUV.y);
        float edgeDist = min(ex, ey);
        float wire = smoothstep(0.09, 0.012, edgeDist);
        float grid = smoothstep(0.06, 0.01, min(fract(vWorldUV.x * 2.0), 1.0 - fract(vWorldUV.x * 2.0)));
        grid = max(grid, smoothstep(0.06, 0.01, min(fract(vWorldUV.y * 2.0), 1.0 - fract(vWorldUV.y * 2.0))));

        bool isAccent = (vSubKind == 1);
        float signal = (wire * 1.15 + grid * 0.25 + 0.14) * (wave * 1.35 + trail);
        if (isAccent) {
            signal = max(signal, (wire * 1.2 + 0.35) * smoothstep(waveR + 0.3, waveR - 1.5, dist) * (1.0 - uProgress * 0.45));
            outCol = mix(primaryCol, secondaryCol, 0.9);
        } else {
            outCol = mix(primaryCol, secondaryCol, clamp(wave * 0.55 + wire * 0.35, 0.0, 1.0));
        }
        outAlpha = signal * fade * uOpacity;
    } else if (uMode == 1) {
        // 1. VOLUMETRIC LIGHT SHAFTS / GOD RAYS
        // vLocalUV.x = across beam [0..1], vLocalUV.y = bottom [0] to top [1]
        float across = abs(vLocalUV.x - 0.5) * 2.0;
        float edgeFade = pow(max(0.0, 1.0 - across), 1.85);
        float heightFade = smoothstep(0.0, 0.22, vLocalUV.y) * smoothstep(1.0, 0.72, vLocalUV.y);
        float streak = 0.65 + 0.35 * fbm(vec2(vLocalUV.x * 4.5 + t * 0.04, vLocalUV.y * 1.2 - t * 0.06));
        float viewSoft = pow(clamp(ndv, 0.0, 1.0), 0.75);

        // Floating golden dust motes catching the shaft
        vec2 mUV = vec2(vLocalUV.x * 7.0, vLocalUV.y * 9.0) + vec2(sin(t * 0.2) * 0.3, -t * 0.18);
        vec2 mc = floor(mUV);
        vec2 mf = fract(mUV) - 0.5;
        float mh = hash21(mc);
        float mote = 0.0;
        if (mh > 0.80) {
            float tw = 0.5 + 0.5 * sin(t * 2.8 + mh * 35.0);
            mote = smoothstep(0.22, 0.02, length(mf)) * tw * edgeFade;
        }
        outCol = mix(primaryCol, secondaryCol, clamp(vLocalUV.y * 0.45 + mote * 0.8, 0.0, 1.0));
        outAlpha = (edgeFade * heightFade * streak * viewSoft * uOpacity + mote * 0.55 * heightFade);
    } else if (uMode == 2) {
        // 2. GROUND MIST & STEAM VENTS
        float radial = length((vLocalUV - 0.5) * 2.0);
        float softDisc = pow(max(0.0, 1.0 - clamp(radial, 0.0, 1.0)), 1.55);
        if (vSubKind == 0) {
            // Low terrain-hugging mist sheet
            vec2 mp = vWorldUV * 0.28 + vec2(t * 0.09, t * 0.04);
            float n1 = fbm(mp);
            float n2 = fbm(mp * 1.7 - vec2(t * 0.06, -t * 0.05) + 4.1);
            float cloud = smoothstep(0.26, 0.82, n1 * 0.65 + n2 * 0.45);
            outCol = mix(primaryCol, secondaryCol, n2 * 0.35);
            outAlpha = softDisc * cloud * uOpacity;
        } else {
            // Rising steam wisp / vent plume (vLocalUV.y = 0 at vent, 1 at top)
            float across = abs(vLocalUV.x - 0.5) * 2.0;
            float plume = pow(max(0.0, 1.0 - across), 1.6) * smoothstep(0.0, 0.2, vLocalUV.y) * smoothstep(1.0, 0.15, vLocalUV.y);
            float billow = fbm(vec2(vWorldUV.x * 0.9 + sin(t * 0.4) * 0.3, vWorldUV.y * 0.9 - t * 0.55));
            float ember = 0.0;
            vec2 ec = floor(vec2(vLocalUV.x * 6.0, vLocalUV.y * 8.0 - t * 1.4));
            vec2 ef = fract(vec2(vLocalUV.x * 6.0, vLocalUV.y * 8.0 - t * 1.4)) - 0.5;
            float eh = hash21(ec);
            if (eh > 0.88 && vLocalUV.y < 0.7) {
                ember = smoothstep(0.22, 0.02, length(ef)) * (1.0 - vLocalUV.y);
            }
            outCol = mix(primaryCol, secondaryCol, clamp(ember * 1.2 + (1.0 - vLocalUV.y) * 0.15, 0.0, 1.0));
            outAlpha = (plume * (0.45 + 0.7 * billow) * uOpacity + ember * 0.85);
        }
    } else {
        // 3. WATER CAUSTICS & SPLASH RIPPLES
        float radial = length((vLocalUV - 0.5) * 2.0);
        float edgeMask = smoothstep(1.0, 0.55, radial);
        if (vSubKind == 0) {
            // Underwater caustic light web
            float c1 = caustics(vWorldUV * 1.15 + vec2(t * 0.14, -t * 0.09), t);
            float c2 = caustics(vWorldUV * 1.75 - vec2(t * 0.11, t * 0.13) + 3.7, t * 1.1);
            float web = clamp((c1 + c2 * 0.75) * 0.82, 0.0, 1.4);
            outCol = mix(primaryCol, secondaryCol, clamp(web * 0.55, 0.0, 1.0));
            outAlpha = web * edgeMask * uOpacity;
        } else {
            // Expanding concentric surface splash ripples
            float rp = fract(t * 0.42 + uParamA);
            float ringR = rp * 0.92;
            float r1 = exp(-pow((radial - ringR) * 9.5, 2.0)) * (1.0 - rp);
            float r2 = exp(-pow((radial - fract(rp + 0.5) * 0.92) * 10.5, 2.0)) * (1.0 - fract(rp + 0.5)) * 0.75;
            outCol = mix(primaryCol, secondaryCol, 0.55);
            outAlpha = (r1 + r2) * edgeMask * uOpacity * 1.4;
        }
    }

    outCol *= uIntensity;
    float finalAlpha = clamp(outAlpha * max(uIntensity, 0.25), 0.0, 0.92);
    if (finalAlpha <= 0.004) {
        discard;
    }
    vec4 result = vec4(outCol, finalAlpha);
    float fog = total_fog_value(sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd);
    result.a *= (1.0 - fog);
    fragColor = result;
}
