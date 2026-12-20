#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>

layout(location = 0) in vec4 ray;
layout(location = 0) out vec4 fragColor;

// two finished skies, faded from one to the other while the next is being made
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

vec4 sky(sampler2D baked, vec3 toward) {
    vec3 d = normalize(toward);
    float rise = asin(clamp(d.y, -1.0, 1.0));
    return texture(baked, vec2(atan(d.z, d.x) / 6.28318531 + 0.5, 0.5 + 0.5 * sign(rise) * sqrt(abs(rise) / 1.57079633)));
}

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

void main() {
    vec3 dir = normalize(ray.xyz / ray.w);
    float storm = TextureMat[2].x, flicker = TextureMat[2].y, time = TextureMat[2].z, day = TextureMat[2].w;
    if (dir.y < 0.0 && TextureMat[1].w > 0.0) {
        if (storm <= 0.0) discard;
        fragColor = vec4(vec3(0.215, 0.235, 0.245) * (0.12 + 0.88 * day), storm * 0.97 * TextureMat[3].w);
        return;
    }
    // where this line of sight meets the cloud layer, seen from where each sky was made
    float slope = abs(dir.y) < 0.02 ? (dir.y < 0.0 ? -0.02 : 0.02) : dir.y;
    vec3 at = dir * max(TextureMat[1].w / slope, 1.0);
    vec4 c = mix(sky(Sampler0, at + TextureMat[0].xyz), sky(Sampler1, at + TextureMat[1].xyz), TextureMat[0].w);
    float starDensity = ColorModulator.x;
    float starSize = max(ColorModulator.y, 0.1);
    float night = smoothstep(0.45, 0.08, day) * (1.0 - storm * 0.85) * smoothstep(0.02, 0.22, dir.y);
    float starAlpha = 0.0;
    vec3 starColor = vec3(0.0);
    if (starDensity > 0.001 && night > 0.005 && c.a < 0.92) {
        vec3 sc = dir * 180.0;
        vec3 cell = floor(sc);
        vec3 f = fract(sc) - 0.5;
        float h = hash(cell);
        float threshold = clamp(1.0 - 0.035 * starDensity, 0.5, 0.999);
        if (h > threshold) {
            vec3 offset = vec3(hash(cell + vec3(1.3, 0.0, 0.0)), hash(cell + vec3(0.0, 2.7, 0.0)), hash(cell + vec3(0.0, 0.0, 4.1))) - 0.5;
            float dist = length(f - offset * 0.55);
            float core = smoothstep(0.18 * starSize, 0.02 * starSize, dist);
            if (core > 0.0) {
                float speed = 0.04 + 0.09 * fract(h * 13.7);
                float phase = h * 62.8318;
                float twinkle = 0.55 + 0.45 * sin(time * speed + phase);
                float tintMix = fract(h * 7.3);
                float cA = ColorModulator.z;
                float cB = ColorModulator.w;
                vec3 colA = vec3(floor(cA / 65536.0), mod(floor(cA / 256.0), 256.0), mod(cA, 256.0)) / 255.0;
                vec3 colB = vec3(floor(cB / 65536.0), mod(floor(cB / 256.0), 256.0), mod(cB, 256.0)) / 255.0;
                starColor = mix(colA, colB, tintMix);
                starAlpha = core * twinkle * night * (1.0 - c.a) * 0.85 * TextureMat[3].w;
            }
        }
    }
    if (c.a < 0.003) {
        if (starAlpha < 0.003) discard;
        fragColor = vec4(starColor, starAlpha);
        return;
    }
    vec3 color = c.rgb / c.a;
    if (flicker > 0.0) {
        float clock = time / 55.0, f = fract(clock);
        if (f < 0.2) {
            float size = TextureMat[3].y;
            vec2 world = TextureMat[3].xz + at.xz;
            float spot = noise(vec3(world / (size * 5.0), floor(clock) * 3.7));
            color += vec3(0.75, 0.8, 1.0) * clamp((spot - 0.58) * 5.0 * flicker, 0.0, 1.5) * pow(1.0 - f / 0.2, 2.0) * 0.55 * smoothstep(0.02, 0.2, abs(dir.y));
        }
    }
    float cloudA = c.a * TextureMat[3].w;
    float outA = max(cloudA, starAlpha);
    vec3 outColor = mix(starColor, min(color, vec3(1.0)), clamp(cloudA / max(outA, 0.0001), 0.0, 1.0));
    fragColor = vec4(outColor, outA);
}
