#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;
layout(location = 0) out vec4 ray;

void main() {
    gl_Position = vec4(Position.xy, 0.0, 1.0);
#ifdef BAKE
    ray = vec4(Position.xy * 0.5 + 0.5, 0.0, 1.0);
#else
    ray = inverse(ProjMat * ModelViewMat) * vec4(Position.xy, 0.5, 1.0);
#endif
}
