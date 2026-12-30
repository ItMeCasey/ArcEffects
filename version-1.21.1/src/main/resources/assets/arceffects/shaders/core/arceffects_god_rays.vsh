#version 330

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform mat4 TextureMat;
uniform vec4 ColorModulator;
uniform vec3 ModelOffset;
uniform float FogStart;
uniform float FogEnd;
uniform int FogShape;


in vec3 Position;
out vec2 vTexCoord;

void main() {
    gl_Position = vec4(Position.xy, 0.0, 1.0);
    vTexCoord = Position.xy * 0.5 + 0.5;
}
