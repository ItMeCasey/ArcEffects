#version 330
#extension GL_ARB_separate_shader_objects : require

#ifndef NO_FOG
#include <minecraft:fog.glsl>
#endif
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 3) in ivec2 UV1;
layout(location = 4) in ivec2 UV2;
layout(location = 5) in vec3 Normal;

layout(location = 0) out float sphericalVertexDistance;
layout(location = 1) out float cylindricalVertexDistance;
layout(location = 2) out vec4 vertexColor;
layout(location = 3) out vec2 shapeCoord;
layout(location = 4) flat out ivec4 extra;
// a puff's outline, worked out once per corner here instead of twice for every pixel
layout(location = 5) flat out vec4 lumps[5];

float lump(float a, float phase) {
    return 0.78 + 0.14 * sin(3.0 * a + phase) + 0.09 * sin(5.0 * a - 1.7 * phase) + 0.06 * sin(8.0 * a + 2.3 * phase);
}

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
#ifndef NO_FOG
    sphericalVertexDistance = fog_spherical_distance(Position);
    cylindricalVertexDistance = fog_cylindrical_distance(Position);
#else
    sphericalVertexDistance = 0.0;
    cylindricalVertexDistance = 0.0;
#endif
    vertexColor = Color;
    shapeCoord = UV0;
    extra = ivec4(UV1 & 0xFFFF, UV2 & 0xFFFF);
    int kind = int(floor((UV0.x + 4.0) / 8.0));
    for (int i = 0; i < 5; i++) lumps[i] = vec4(1.0);
    if (kind == 10 || kind == 11) {
        float phase = intBitsToFloat(extra.x | (extra.y << 16));
        int sides = kind == 10 ? 18 : 12;
        for (int i = 0; i < 18; i++) {
            if (i >= sides) break;
            lumps[i / 4][i % 4] = lump(float(i) * 6.28318531 / float(sides), phase);
        }
    }
}
