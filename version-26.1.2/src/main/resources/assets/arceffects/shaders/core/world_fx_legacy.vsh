#version 330

#moj_import <minecraft:fog.glsl>
#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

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
out vec3 vColor;
flat out int vSubKind;
out vec3 vViewPos;
out vec3 vViewNormal;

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
