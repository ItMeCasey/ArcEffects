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
layout(location = 5) out vec3 vColor;
layout(location = 6) flat out int vSubKind;
layout(location = 7) out vec3 vViewPos;
layout(location = 8) out vec3 vViewNormal;

void main() {
    vec4 mvPos = ModelViewMat * vec4(Position, 1.0);
    gl_Position = ProjMat * mvPos;
    sphericalVertexDistance = fog_spherical_distance(Position);
    cylindricalVertexDistance = fog_cylindrical_distance(Position);
    vRelPos = Position;
    vWorldUV = UV0;
    // UV1.x packs local corner bits: bit 0 = U (0/1), bit 1 = V (0/1)
    int cb = UV1.x & 3;
    vLocalUV = vec2((cb & 1) != 0 ? 1.0 : 0.0, (cb & 2) != 0 ? 1.0 : 0.0);
    vSubKind = UV1.y & 255;
    vColor = Color.rgb;
    vViewPos = mvPos.xyz;
    vViewNormal = mat3(ModelViewMat) * Normal;
}
