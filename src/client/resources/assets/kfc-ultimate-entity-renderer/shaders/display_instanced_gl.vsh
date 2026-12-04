#version 150

// 1.21.5 variant of display_instanced.vsh: plain uniforms instead of vanilla's uniform blocks, drawn
// with raw GL (the pass API of that version has no instanced draw). The defines are put in front of
// this source by GlBackend. The vanilla helpers it would #include are inlined, copied from 1.21.5.

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 CapturedUV2;
in vec3 Normal;
in vec4 M0;
in vec4 M1;
in vec4 M2;
in vec4 M3;
in vec3 N0;
in vec3 N1;
in vec3 N2;
in ivec4 LightOverlay;
in vec4 Tint;

uniform sampler2D Sampler1;
uniform sampler2D Sampler2;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
// 1.21.4 and older: the "view offset" layering, a uniform scale of the model-view matrix. 1 otherwise.
uniform float ViewScale;
uniform int FogShape;
uniform vec3 Light0_Direction;
uniform vec3 Light1_Direction;
#ifdef GLINT_PASS
uniform mat4 TextureMat;
#endif

// A glint pass is another program with the same transform, and draws only where its depth is equal.
invariant gl_Position;

out float vertexDistance;
out vec4 vertexColor;
out vec4 vertexColorBack;
out vec4 lightMapColor;
out vec4 overlayColor;
out vec2 texCoord0;

float fog_distance(vec3 pos, int shape) {
    if (shape == 0) {
        return length(pos);
    }
    return max(length(pos.xz), abs(pos.y));
}

vec4 mix_light(vec3 l0, vec3 l1, vec3 normal, vec4 color) {
    float a = max(0.0, dot(l0, normal));
    float b = max(0.0, dot(l1, normal));
    return vec4(color.rgb * min(1.0, (a + b) * 0.6 + 0.4), color.a);
}

void main() {
    vec3 pos = (mat4(M0, M1, M2, M3) * vec4(Position, 1.0)).xyz;
    gl_Position = ProjMat * ModelViewMat * vec4(pos * ViewScale, 1.0);
    vertexDistance = fog_distance(pos, FogShape);

    vec4 baseColor = Color * Tint;
#ifdef PER_FACE_LIGHTING
    vec3 normal = normalize(mat3(N0, N1, N2) * Normal);
    vertexColor = mix_light(Light0_Direction, Light1_Direction, normal, baseColor);
    vertexColorBack = mix_light(Light0_Direction, Light1_Direction, -normal, baseColor);
#elif defined(CARDINAL_LIGHTING)
    vec3 normal = normalize(mat3(N0, N1, N2) * Normal);
    vertexColor = mix_light(Light0_Direction, Light1_Direction, normal, baseColor);
    vertexColorBack = vertexColor;
#else
    vertexColor = baseColor;
    vertexColorBack = baseColor;
#endif

    ivec2 uv2 = max(LightOverlay.xy, CapturedUV2);
    lightMapColor = texelFetch(Sampler2, uv2 / 16, 0);
    overlayColor = texelFetch(Sampler1, LightOverlay.zw, 0);
#ifdef GLINT_PASS
    texCoord0 = (TextureMat * vec4(UV0, 0.0, 1.0)).xy;
#else
    texCoord0 = UV0;
#endif
}
