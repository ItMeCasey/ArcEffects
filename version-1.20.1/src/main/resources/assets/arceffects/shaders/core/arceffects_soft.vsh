#version 330

#moj_import <fog.glsl>

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform int FogShape;

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;

out float vertexDistance;
out vec4 vertexColor;
out vec2 shapeCoord;
flat out ivec4 extra;
// a puff's outline, worked out once per corner here instead of twice for every pixel
flat out vec4 lumps[5];

float lump(float a, float phase) {
    return 0.78 + 0.14 * sin(3.0 * a + phase) + 0.09 * sin(5.0 * a - 1.7 * phase) + 0.06 * sin(8.0 * a + 2.3 * phase);
}

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    vertexDistance = FogShape == 0 ? length(Position) : max(length(Position.xz), abs(Position.y));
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
