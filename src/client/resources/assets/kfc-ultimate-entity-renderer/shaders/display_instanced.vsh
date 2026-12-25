#version 330
#extension GL_ARB_separate_shader_objects : require

// Instanced variant of vanilla's core/entity.vsh.
//
// The per-vertex half matches vanilla: the mesh is what the vanilla renderer emitted for one display,
// captured with an identity pose. What used to come from the PoseStack is a per-instance input, so one
// draw covers every display that shares a mesh. Projection, fog, lighting and the view matrix come from
// the same uniform blocks vanilla's entity pipeline binds, via #include, so they cannot drift.
//
// Switches (set per pipeline):
//   CARDINAL_LIGHTING  apply the directional entity lighting; text layers do not.
//   PER_FACE_LIGHTING  light the front and the back of a face separately, as vanilla's no-cull entity
//                      pipelines do; the fragment stage picks one by gl_FrontFacing.
//   INSTANCE_UBO       (26.1) the instance records come from a uniform block indexed by gl_InstanceID,
//                      INSTANCES_PER_DRAW of them at most, instead of from a second vertex stream.

#if defined(CARDINAL_LIGHTING) || defined(PER_FACE_LIGHTING)
#include <minecraft:light.glsl>
#endif
#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>
#include <minecraft:sample_lightmap.glsl>

// ---- per vertex (binding 0)
layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
// Light baked into the mesh: an emissive material's own value, or a luminous block's light. Zero when
// the model had none. It is combined with the instance light by taking the larger of the two per
// component, which is what vanilla does (LightCoordsUtil.max) when a display's light meets a block's own.
layout(location = 3) in ivec2 CapturedUV2;
layout(location = 4) in vec3 Normal;

// ---- per instance
#ifdef INSTANCE_UBO
// One record is 112 bytes = 7 uvec4: four matrix columns, then the three normal-matrix columns
// (nine floats, so they straddle uvec4 boundaries), then lightmap/overlay shorts and the tint bytes.
layout(std140) uniform InstanceData {
    uvec4 Instances[INSTANCES_PER_DRAW * 7];
};
#else
// binding 1, step rate 1
layout(location = 5) in vec4 M0;   // model matrix columns, camera relative
layout(location = 6) in vec4 M1;
layout(location = 7) in vec4 M2;
layout(location = 8) in vec4 M3;
layout(location = 9) in vec3 N0;   // normal matrix columns
layout(location = 10) in vec3 N1;
layout(location = 11) in vec3 N2;
layout(location = 12) in ivec4 LightOverlay; // xy lightmap uv, zw overlay uv
layout(location = 13) in vec4 Tint;
#endif

// A pipeline that does not bind a sampler refuses a shader that so much as declares it.
#ifndef OIT_ALPHA_ONLY
uniform sampler2D Sampler1; // overlay
uniform sampler2D Sampler2; // lightmap
#endif

layout(location = 0) out float sphericalVertexDistance;
layout(location = 1) out float cylindricalVertexDistance;
layout(location = 2) out vec4 vertexColor;
#ifdef PER_FACE_LIGHTING
layout(location = 3) out vec4 vertexColorBack;
#endif
layout(location = 4) out vec4 lightMapColor;
layout(location = 5) out vec4 overlayColor;
layout(location = 6) out vec2 texCoord0;
#ifdef GLINT
layout(location = 7) out vec2 texCoordGlint;
#endif

void main() {
#ifdef INSTANCE_UBO
    int base = gl_InstanceID * 7;
    vec4 M0 = uintBitsToFloat(Instances[base]);
    vec4 M1 = uintBitsToFloat(Instances[base + 1]);
    vec4 M2 = uintBitsToFloat(Instances[base + 2]);
    vec4 M3 = uintBitsToFloat(Instances[base + 3]);
    uvec4 r4 = Instances[base + 4];
    uvec4 r5 = Instances[base + 5];
    uvec4 r6 = Instances[base + 6];
    vec3 N0 = uintBitsToFloat(uvec3(r4.x, r4.y, r4.z));
    vec3 N1 = uintBitsToFloat(uvec3(r4.w, r5.x, r5.y));
    vec3 N2 = uintBitsToFloat(uvec3(r5.z, r5.w, r6.x));
    // Four signed shorts packed two to an int, then four bytes of tint.
    ivec4 LightOverlay = ivec4((int(r6.y) << 16) >> 16, int(r6.y) >> 16, (int(r6.z) << 16) >> 16, int(r6.z) >> 16);
    vec4 Tint = vec4(float(r6.w & 255u), float((r6.w >> 8) & 255u), float((r6.w >> 16) & 255u), float(r6.w >> 24)) / 255.0;
#endif
    // ModelOffset is zero except for parked displays, whose records are relative to a chunk section.
    vec3 pos = (mat4(vec4(M0.xyz, 0.0), vec4(M1.xyz, 0.0), vec4(M2.xyz, 0.0), M3) * vec4(Position, 1.0)).xyz + ModelOffset;
#ifndef GLINT
    // Parked displays only: the view range squared, against the entity position kept in the matrix's fourth row.
    float range = TextureMat[3][0];
    if (range > 0.0) {
        vec3 origin = vec3(M0.w, M1.w, M2.w) + ModelOffset;
        if (dot(origin, origin) >= range) {
            gl_Position = vec4(0.0); // every vertex of the instance: nothing is rasterised
            return;
        }
    }
#endif
    gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);

    // The first two Improved Transparency passes only need position, alpha and UV.
#ifndef OIT_ALPHA_ONLY
    sphericalVertexDistance = fog_spherical_distance(pos);
    cylindricalVertexDistance = fog_cylindrical_distance(pos);
#endif

    vec4 baseColor = Color * Tint;
#ifdef PER_FACE_LIGHTING
    vec3 normal = normalize(mat3(N0, N1, N2) * Normal);
    vec2 light = minecraft_compute_light(Light0_Direction, Light1_Direction, normal);
    vertexColorBack = minecraft_mix_light_separate(-light, baseColor);
    vertexColor = minecraft_mix_light_separate(light, baseColor);
#elif defined(CARDINAL_LIGHTING)
    vec3 normal = normalize(mat3(N0, N1, N2) * Normal);
    vertexColor = minecraft_mix_light(Light0_Direction, Light1_Direction, normal, baseColor);
#else
    vertexColor = baseColor;
#endif

#ifndef OIT_ALPHA_ONLY
    ivec2 uv2 = max(LightOverlay.xy, CapturedUV2);
    lightMapColor = sample_lightmap(Sampler2, uv2);
#ifdef SCROLL
    overlayColor = vec4(1.0); // the slot holds the scroll offset; these layers have no overlay
#else
    overlayColor = texelFetch(Sampler1, LightOverlay.zw, 0);
#endif
#endif

#ifdef SCROLL
    texCoord0 = UV0 + vec2(LightOverlay.zw & 0xFFFF) / 65536.0;
#else
    texCoord0 = UV0;
#endif
#ifdef GLINT
    // TextureMat carries the glint's scroll, rotation and scale for this frame.
    texCoordGlint = (TextureMat * vec4(UV0, 0.0, 1.0)).xy;
#endif
}
