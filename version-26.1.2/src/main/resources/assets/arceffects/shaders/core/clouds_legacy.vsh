#version 330

// The same shader as core/clouds.vsh, for the older shader format.

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

in vec3 Position;
out vec4 ray;

void main() {
    // just inside the far plane
    gl_Position = vec4(Position.xy, 0.999999, 1.0);
    ray = inverse(ProjMat * ModelViewMat) * vec4(Position.xy, 0.5, 1.0);
}
