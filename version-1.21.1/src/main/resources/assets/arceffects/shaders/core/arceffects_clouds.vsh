#version 330

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform int Bake;

in vec3 Position;
out vec4 ray;

void main() {
    gl_Position = vec4(Position.xy, 0.0, 1.0);
    if (Bake > 0) {
        ray = vec4(Position.xy * 0.5 + 0.5, 0.0, 1.0);
    } else {
        ray = inverse(ProjMat * ModelViewMat) * vec4(Position.xy, 0.5, 1.0);
    }
}
