#version 330

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform mat4 TextureMat;
uniform vec4 ColorModulator;
uniform vec3 ModelOffset;
uniform float FogStart;
uniform float FogEnd;
uniform int FogShape;


#moj_import <fog.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;

out float sphericalVertexDistance;
out float cylindricalVertexDistance;
out vec3 vRelPos;
out vec2 vWorldUV;
out vec2 vLocalUV;
out vec3 vNormal;
out vec3 vEdgeColor;
flat out int vEdgeMask;
out vec2 vQuadSize;
out vec3 vViewPos;
out vec3 vViewNormal;

void main() {
    vec4 mvPos = ModelViewMat * vec4(Position, 1.0);
    gl_Position = ProjMat * mvPos;
    sphericalVertexDistance = fog_distance(Position, FogShape);
    cylindricalVertexDistance = fog_distance(Position, FogShape);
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
