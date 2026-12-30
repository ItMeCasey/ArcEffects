#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:fog.glsl>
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
layout(location = 2) out vec3 vRelPos;
layout(location = 3) out vec2 vWorldUV;
layout(location = 4) out vec2 vLocalUV;
layout(location = 5) out vec3 vNormal;
layout(location = 6) out vec3 vEdgeColor;
layout(location = 7) flat out int vEdgeMask;
layout(location = 8) out vec2 vQuadSize;
layout(location = 9) out vec3 vViewPos;
layout(location = 10) out vec3 vViewNormal;

void main() {
    vec4 mvPos = ModelViewMat * vec4(Position, 1.0);
    gl_Position = ProjMat * mvPos;
    sphericalVertexDistance = fog_spherical_distance(Position);
    cylindricalVertexDistance = fog_cylindrical_distance(Position);
    vRelPos = Position;
    vViewPos = mvPos.xyz;
    vViewNormal = mat3(ModelViewMat) * Normal;
    vWorldUV = UV0;
    vNormal = Normal;
    vEdgeColor = Color.rgb;
    vEdgeMask = UV1.x & 15;
    // UV1.y stores corner bits: bit 0 = maxU, bit 1 = maxV
    int cornerBits = UV1.y & 3;
    float w = max(float(UV2.x) / 16.0, 0.0625);
    float h = max(float(UV2.y) / 16.0, 0.0625);
    vQuadSize = vec2(w, h);
    vLocalUV = vec2((cornerBits & 1) != 0 ? w : 0.0, (cornerBits & 2) != 0 ? h : 0.0);
}
