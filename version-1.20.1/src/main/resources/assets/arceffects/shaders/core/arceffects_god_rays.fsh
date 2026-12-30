#version 330

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform mat4 TextureMat;
uniform vec4 ColorModulator;
uniform vec3 ModelOffset;
uniform float FogStart;
uniform float FogEnd;
uniform int FogShape;



in vec2 vTexCoord;
out vec4 fragColor;

// Real scene depth buffer (Forward-Z: sky = 1.0, solid geometry < 1.0)
uniform sampler2D Sampler0;

// DynamicTransforms packing:
// TextureMat[0] = (sunScreenX, sunScreenY, sunFacingWeight, intensity)
// TextureMat[1] = (density, weight, decay, exposure)
// ColorModulator = (rayR, rayG, rayB, 1.0)

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

void main() {
    vec2 sunPos = TextureMat[0].xy;
    float sunFacing = TextureMat[0].z;
    float intensity = TextureMat[0].w;

    if (sunFacing <= 0.002 || intensity <= 0.002) {
        discard;
    }

    float density = TextureMat[1].x;
    float weight = TextureMat[1].y;
    float decay = TextureMat[1].z;
    float exposure = TextureMat[1].w;

    vec2 uv = vTexCoord;
    const int SAMPLES = 48;

    // GPU Gems 3: radial light scattering ray-march from pixel toward sun/moon screen position
    vec2 deltaUV = (uv - sunPos) * (density / float(SAMPLES));
    // Subtle per-pixel jitter eliminates discrete radial stepping bands
    float jitter = hash12(gl_FragCoord.xy);
    vec2 sampleUV = uv - deltaUV * jitter;

    float illuminationDecay = 1.0;
    float accum = 0.0;

    for (int i = 0; i < SAMPLES; i++) {
        sampleUV -= deltaUV;
        if (sampleUV.x < 0.0 || sampleUV.x > 1.0 || sampleUV.y < 0.0 || sampleUV.y > 1.0) {
            break;
        }
        float depth = texture(Sampler0, sampleUV).r;
        // Forward-Z: sky pixels sit at ~1.0; solid terrain, trees, buildings, and window frames are < 1.0
        float isSky = depth > 0.99975 ? 1.0 : 0.0;

        // Soft angular glow centered on the actual sun/moon disc so rays fade smoothly across the sky
        vec2 toSun = sampleUV - sunPos;
        float distSq = dot(toSun, toSun);
        float sourceGlow = exp(-distSq * 6.5) * 1.15 + exp(-distSq * 1.4) * 0.25;

        accum += isSky * sourceGlow * illuminationDecay * weight;
        illuminationDecay *= decay;
    }

    float energy = accum * exposure * sunFacing * intensity;
    if (energy <= 0.002) {
        discard;
    }

    // Additive blending outputs pure light (RGB * alpha): black/zero is 100% invisible!
    vec3 col = ColorModulator.rgb;
    fragColor = vec4(col, clamp(energy, 0.0, 0.78));
}
