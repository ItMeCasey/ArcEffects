#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>

layout(location = 0) in vec4 ray;
layout(location = 0) out vec4 fragColor;

// TextureMat carries the settings: camera and time, the layer, the sun, the weather
#define CAM      TextureMat[0].xyz
#define TIME     TextureMat[0].w
#define HEIGHT   TextureMat[1].x
#define COVERAGE TextureMat[1].y
#define SIZE     TextureMat[1].z
#define SWIRL    TextureMat[1].w
#define SUN      TextureMat[2].xyz
#define DAY      TextureMat[2].w
#define RAIN     TextureMat[3].x
#define THUNDER  TextureMat[3].y
#define FLICKER  TextureMat[3].z
#define DRIFT    TextureMat[3].w

float hash(vec3 p) {
    p = fract(p * 0.3183099 + vec3(0.11, 0.17, 0.13));
    p *= 17.0;
    return fract(p.x * p.y * p.z * (p.x + p.y + p.z));
}

float noise(vec3 x) {
    vec3 i = floor(x), f = fract(x);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(mix(hash(i), hash(i + vec3(1,0,0)), f.x), mix(hash(i + vec3(0,1,0)), hash(i + vec3(1,1,0)), f.x), f.y),
               mix(mix(hash(i + vec3(0,0,1)), hash(i + vec3(1,0,1)), f.x), mix(hash(i + vec3(0,1,1)), hash(i + vec3(1,1,1)), f.x), f.y), f.z);
}

float fbm(vec3 p, int octaves) {
    float v = 0.0, a = 0.5, total = 0.0;
    for (int i = 0; i < 6; i++) {
        if (i >= octaves) break;
        v += a * noise(p);
        total += a;
        p = p * 2.13 + vec3(7.1, 3.7, 5.3);
        a *= 0.5;
    }
    return v / total;
}

// 0 in fair weather, 1 in a thunderstorm or with the storm style
float storm() {
    return clamp(max(THUNDER, FLICKER * 0.95), 0.0, 1.0);
}

float thickness() {
    float tall = smoothstep(0.22, 0.36, COVERAGE);
    return SIZE * mix(1.05, mix(3.45, 4.35, max(COVERAGE - 0.35, 0.0)), tall) * (1.0 + 0.45 * storm());
}

float density(vec3 world, int octaves) {
    float h = (world.y - HEIGHT) / thickness();
    if (h < 0.0 || h > 1.0) return 0.0;
    vec3 p = world / (SIZE * 2.5);
    p.x -= DRIFT / (SIZE * 2.5);
    float t = TIME * 0.004 * SWIRL;
    vec3 warp = vec3(noise(p * 0.7 + vec3(0, t, 3.1)), noise(p * 0.7 + vec3(5.2, t, 0)), noise(p * 0.7 + vec3(9.4, 1.3, t))) - 0.5;
    p += warp * (0.42 + 0.35 * SWIRL);
    // where the clouds are and how tall each cumulus tower grows
    float weather = fbm(vec3(p.x * 0.78, 1.7, p.z * 0.78), 3);
    float cover = clamp((weather - (0.69 - 0.58 * mix(COVERAGE, 1.0, storm()))) * 3.5, 0.0, 1.0);
    if (cover <= 0.0) return 0.0;
    float turret = fbm(vec3(p.x * 1.65 + 4.1, 2.3, p.z * 1.65 - 1.9), 2);
    float spire = clamp(cover * (0.52 + 0.78 * turret), 0.0, 1.0);
    float top = mix(0.22, 1.0, pow(spire, 0.62));
    // crisp condensation base underneath, proud towering cauliflower domes on top
    // a storm's underside is not flat: it hangs down in heavy lobes
    float hang = storm() * 0.20 * (noise(p * vec3(3.1, 0.0, 3.1) + vec3(0, t, 0)) * 0.7 + noise(p * vec3(7.3, 0.0, 7.3) + 2.9) * 0.3);
    float base = 0.16 * storm() - hang;
    float profile = smoothstep(base, base + 0.055, h) * (1.0 - smoothstep(top * mix(0.74, 0.88, storm()), top, h));
    if (profile <= 0.001) return 0.0;
    // Narrow upper towers slightly above their broader flat bases so each cloud forms a true cumulus pyramid/dome
    float column = mix(cover, spire, smoothstep(0.08, 0.48, h)) * (1.0 - 0.26 * smoothstep(0.18, top, h));
    float shape = fbm(p * vec3(2.05, 2.35, 2.05) + vec3(0, t * 0.5, 0), octaves);
    float d = column * profile - (1.0 - shape) * mix(0.74, 0.56, smoothstep(0.06, 0.45, h));
    if (d > -0.15 && octaves > 3) {
        // billows: stacked round cauliflower domes climbing the flanks and crown
        vec3 q = p * vec3(5.4, 5.8, 5.4) + vec3(t, t * 0.8, 0);
        float billow = 1.0 - abs(noise(q) * 2.0 - 1.0);
        billow = 0.56 * billow + 0.30 * (1.0 - abs(noise(q * 2.2 + 4.7) * 2.0 - 1.0)) + 0.14 * (1.0 - abs(noise(q * 4.8 + 9.2) * 2.0 - 1.0));
        d += (billow - 0.60) * 0.50 * (0.28 + 0.72 * smoothstep(0.05, 0.38, h));
    }
    return clamp(d * 4.0, 0.0, 1.0);
}

float phaseHG(float c, float g) {
    float g2 = g * g;
    return (1.0 - g2) / (12.566 * pow(1.0 + g2 - 2.0 * g * c, 1.5));
}

// nothing here: a baked texel is cleared, a direct one is left alone
#ifdef BAKE
#define EMPTY { fragColor = vec4(0.0); return; }
#define RESULT(c, a) fragColor = vec4((c) * (a), (a))
#else
#define EMPTY discard;
#define RESULT(c, a) fragColor = vec4((c), (a) * ColorModulator.w)
#endif

void main() {
#ifdef BAKE
    float azimuth = (ray.x - 0.5) * 6.28318531, v = ray.y * 2.0 - 1.0, rise = sign(v) * v * v * 1.57079633;
    vec3 dir = vec3(cos(rise) * cos(azimuth), sin(rise), cos(rise) * sin(azimuth));
#else
    vec3 dir = normalize(ray.xyz / ray.w);
#endif
    float low = HEIGHT, high = HEIGHT + thickness();
    float t0, t1;
    // below the horizon a storm still closes off the sky, or a strip of fair weather shows under it
    if (storm() > 0.0 && dir.y < 0.004) {
        vec3 low_sky = vec3(0.215, 0.235, 0.245) * (0.12 + 0.88 * DAY);
        RESULT(low_sky, storm() * 0.97);
        return;
    }
    if (abs(dir.y) < 1e-4) {
        if (CAM.y < low || CAM.y > high) EMPTY
        t0 = 0.0; t1 = 4000.0;
    } else {
        float a = (low - CAM.y) / dir.y, b = (high - CAM.y) / dir.y;
        t0 = max(min(a, b), 0.0);
        t1 = max(a, b);
    }
    if (t1 <= t0 || t0 > 9000.0) {
        if (storm() <= 0.0 || dir.y > 0.2) EMPTY
        RESULT(vec3(0.215, 0.235, 0.245) * (0.12 + 0.88 * DAY), storm() * 0.97);
        return;
    }
    t1 = min(t1, t0 + 2600.0);

    vec3 sun = normalize(SUN.y < -0.08 ? -SUN : SUN);
    float sunUp = clamp(abs(SUN.y) * 3.0, 0.0, 1.0);
    vec3 warm = mix(vec3(1.0, 0.58, 0.32), vec3(1.0, 0.97, 0.91), smoothstep(0.02, 0.42, SUN.y));
    float golden = (1.0 - smoothstep(0.05, 0.40, SUN.y)) * smoothstep(-0.16, -0.01, SUN.y);
    sunUp = max(sunUp, golden);
    float dayGlow = max(DAY, golden * 0.90);
    vec3 lightCol = mix(vec3(0.10, 0.13, 0.22), warm * mix(1.15, 2.35, golden), dayGlow);
    vec3 ambientTop = mix(vec3(0.035, 0.045, 0.08), mix(vec3(0.58, 0.68, 0.84), vec3(1.0, 0.72, 0.58), golden), dayGlow);
    vec3 ambientLow = mix(vec3(0.015, 0.02, 0.04), mix(vec3(0.36, 0.41, 0.50), vec3(0.88, 0.50, 0.40), golden), dayGlow);
    float st = storm();
    lightCol *= mix(1.0, 0.16, st);
    ambientTop = mix(ambientTop, vec3(0.175, 0.190, 0.215) * (0.15 + 0.85 * DAY), st);
    ambientLow = mix(ambientLow, vec3(0.022, 0.026, 0.036) * (0.15 + 0.85 * DAY), st);
    float heavy = max(st, smoothstep(0.55, 0.75, COVERAGE));
    vec3 albedo = ColorModulator.rgb;
    float extinction = mix(0.046, 0.095, max(RAIN, THUNDER));

    float cosSun = dot(dir, sun);
    float phase = mix(phaseHG(cosSun, 0.55), phaseHG(cosSun, -0.2), 0.3) * 12.566;

    float jitter = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
#ifdef BAKE
    const int steps = 52;
    const int shadowSteps = 4;
#else
    const int steps = 24;
    const int shadowSteps = 3;
#endif
    float stepLen = (t1 - t0) / float(steps);
    float t = t0 + stepLen * jitter;
    float through = 1.0;
    vec3 color = vec3(0.0);
    float hitAt = -1.0;
    for (int i = 0; i < steps; i++) {
        vec3 pos = CAM + dir * t;
        float d = density(pos, 5);
        if (d > 0.003) {
            if (hitAt < 0.0) hitAt = t;
            float shadow = 0.0, ls = SIZE * 0.12;
            vec3 lp = pos;
            for (int j = 0; j < shadowSteps; j++) {
                lp += sun * ls;
                shadow += density(lp, 3) * ls;
                ls *= 1.8;
            }
            float tau = shadow * extinction;
            float lit = exp(-tau) + 0.42 * exp(-tau * 0.22);
            float h = (pos.y - low) / thickness();
            vec3 amb = mix(ambientLow * 0.82, ambientTop * 1.14, smoothstep(0.03, 0.72, h));
            if (heavy > 0.0) {
                // thick cover is never one even gray from below: darker bellies and paler seams
                vec3 q = pos / (SIZE * 0.95);
                q.x -= DRIFT / (SIZE * 0.95);
                float mottle = fbm(q, 4);
                amb *= mix(1.0, mix(mix(0.35, 0.16, st), mix(1.75, 2.5, st), smoothstep(0.32, 0.66, mottle)), heavy);
            }
            vec3 s = albedo * (lightCol * lit * mix(phase, max(phase, 0.85), golden) * 0.72 * sunUp * (1.0 - 0.75 * THUNDER) + amb);
#ifndef BAKE
            if (FLICKER > 0.0) {
                float clock = TIME / 55.0, f = fract(clock);
                if (f < 0.2) {
                    float spot = noise(vec3(pos.xz / (SIZE * 5.0), floor(clock) * 3.7));
                    s += vec3(0.75, 0.8, 1.0) * clamp((spot - 0.58) * 5.0 * FLICKER, 0.0, 1.5) * pow(1.0 - f / 0.2, 2.0);
                }
            }
#endif
            float a = 1.0 - exp(-d * extinction * stepLen);
            color += through * a * s;
            through *= 1.0 - a;
            if (through < 0.015) break;
        }
        t += stepLen;
    }
    float alpha = 1.0 - through;
    if (alpha < 0.004 && storm() <= 0.0) EMPTY
    color /= max(alpha, 1e-4);
    // thin out into the haze toward the horizon
    float far = hitAt < 0.0 ? t0 : hitAt;
    float haze = 1.0 - exp(-far / 2600.0);
    vec3 horizon = ModelOffset;
    horizon = mix(horizon, vec3(0.215, 0.235, 0.245) * (0.12 + 0.88 * DAY), st);
    color = mix(color, horizon, haze * 0.85);
    alpha *= 1.0 - smoothstep(2600.0, 7500.0, far) * (1.0 - st);
    if (st > 0.0 && dir.y > 0.0) {
        // no blue sky between storm clouds, only a darker deck behind them
        float veil = st * 0.97;
        vec3 roof = dir / (dir.y + 0.12);
        float churn = fbm(vec3(roof.x * 1.3 - DRIFT / (SIZE * 2.0), TIME * 0.0015 * SWIRL, roof.z * 1.3), 5);
        vec3 deck = vec3(0.105, 0.116, 0.138) * mix(0.25, 2.0, smoothstep(0.30, 0.68, churn)) * (0.15 + 0.85 * DAY);
        vec3 behind = mix(horizon, deck, smoothstep(0.015, 0.20, dir.y));
        float whole = alpha + (1.0 - alpha) * veil;
        color = (color * alpha + behind * (1.0 - alpha) * veil) / max(whole, 1e-4);
        alpha = whole;
    }
    // too bright is scaled down as a whole, or the reds clip first and lit edges turn yellow
    color /= max(1.0, max(color.r, max(color.g, color.b)));
    RESULT(color, alpha);
}
