#version 330

in vec3 Position;
out vec2 vTexCoord;

void main() {
    gl_Position = vec4(Position.xy, 0.0, 1.0);
    vTexCoord = Position.xy * 0.5 + 0.5;
}
