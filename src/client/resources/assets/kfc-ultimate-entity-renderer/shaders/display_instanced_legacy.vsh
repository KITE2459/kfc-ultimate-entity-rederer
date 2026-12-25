#version 150
#extension GL_ARB_shader_bit_encoding : enable

// display_instanced.vsh for 1.21.6 to 26.2. These versions import with #moj_import and not #include, some of
// them have no sample_lightmap.glsl and no minecraft_compute_light, and 1.21.6 to 1.21.8 run on a GL 3.2
// context (GLSL 150). So this variant imports nothing: the uniform blocks it reads are declared here with the
// same names and std140 layout as vanilla's (only their leading members, which is all it uses), and the light
// and lightmap helpers are copied in. OLD_LIGHTMAP (before 26.1) samples the lightmap the way those versions'
// entity shader does.

layout(std140) uniform Projection {
    mat4 ProjMat;
};

layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};

// A glint pass is another program with the same transform, and draws only where its depth is equal.
invariant gl_Position;

#if defined(CARDINAL_LIGHTING) || defined(PER_FACE_LIGHTING)
layout(std140) uniform Lighting {
    vec3 Light0_Direction;
    vec3 Light1_Direction;
};

vec2 uer_compute_light(vec3 lightDir0, vec3 lightDir1, vec3 normal) {
    return vec2(dot(lightDir0, normal), dot(lightDir1, normal));
}

vec4 uer_mix_light_separate(vec2 light, vec4 color) {
    vec2 lightValue = max(vec2(0.0), light);
    float lightAccum = min(1.0, (lightValue.x + lightValue.y) * 0.6 + 0.4);
    return vec4(color.rgb * lightAccum, color.a);
}
#endif

float uer_fog_spherical_distance(vec3 pos) {
    return length(pos);
}

float uer_fog_cylindrical_distance(vec3 pos) {
    return max(length(pos.xz), abs(pos.y));
}

vec4 uer_sample_lightmap(sampler2D lightMap, ivec2 uv) {
#ifdef OLD_LIGHTMAP
    return texelFetch(lightMap, uv / 16, 0);
#else
    return texture(lightMap, clamp((uv / 256.0) + 0.5 / 16.0, vec2(0.5 / 16.0), vec2(15.5 / 16.0)));
#endif
}

// ---- per vertex (binding 0)
in vec3 Position;
in vec4 Color;
in vec2 UV0;
// Light baked into the mesh: an emissive material's own value, or a luminous block's light. Zero when
// the model had none. It is combined with the instance light by taking the larger of the two per
// component, which is what vanilla does (LightCoordsUtil.max) when a display's light meets a block's own.
in ivec2 CapturedUV2;
in vec3 Normal;

// ---- per instance
#ifdef INSTANCE_UBO
// One record is 112 bytes = 7 uvec4: four matrix columns, then the three normal-matrix columns
// (nine floats, so they straddle uvec4 boundaries), then lightmap/overlay shorts and the tint bytes.
layout(std140) uniform InstanceData {
    uvec4 Instances[INSTANCES_PER_DRAW * 7];
};
#else
// binding 1, step rate 1
in vec4 M0;   // model matrix columns, camera relative
in vec4 M1;
in vec4 M2;
in vec4 M3;
in vec3 N0;   // normal matrix columns
in vec3 N1;
in vec3 N2;
in ivec4 LightOverlay; // xy lightmap uv, zw overlay uv
in vec4 Tint;
#endif

uniform sampler2D Sampler1; // overlay
uniform sampler2D Sampler2; // lightmap

out float sphericalVertexDistance;
out float cylindricalVertexDistance;
out vec4 vertexColor;
#ifdef PER_FACE_LIGHTING
out vec4 vertexColorBack;
#endif
out vec4 lightMapColor;
out vec4 overlayColor;
out vec2 texCoord0;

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
    // ModelOffset is zero except for parked displays (26.2), whose records are relative to a chunk section.
    vec3 pos = (mat4(vec4(M0.xyz, 0.0), vec4(M1.xyz, 0.0), vec4(M2.xyz, 0.0), M3) * vec4(Position, 1.0)).xyz + ModelOffset;
#ifndef GLINT_PASS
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

    sphericalVertexDistance = uer_fog_spherical_distance(pos);
    cylindricalVertexDistance = uer_fog_cylindrical_distance(pos);

    vec4 baseColor = Color * Tint;
#ifdef PER_FACE_LIGHTING
    vec3 normal = normalize(mat3(N0, N1, N2) * Normal);
    vec2 light = uer_compute_light(Light0_Direction, Light1_Direction, normal);
    vertexColorBack = uer_mix_light_separate(-light, baseColor);
    vertexColor = uer_mix_light_separate(light, baseColor);
#elif defined(CARDINAL_LIGHTING)
    vec3 normal = normalize(mat3(N0, N1, N2) * Normal);
    vertexColor = uer_mix_light_separate(uer_compute_light(Light0_Direction, Light1_Direction, normal), baseColor);
#else
    vertexColor = baseColor;
#endif

    ivec2 uv2 = max(LightOverlay.xy, CapturedUV2);
    lightMapColor = uer_sample_lightmap(Sampler2, uv2);
#ifdef SCROLL
    overlayColor = vec4(1.0); // the slot holds the scroll offset; these layers have no overlay
#else
    overlayColor = texelFetch(Sampler1, LightOverlay.zw, 0);
#endif

#ifdef GLINT_PASS
    texCoord0 = (TextureMat * vec4(UV0, 0.0, 1.0)).xy;
#elif defined(SCROLL)
    texCoord0 = UV0 + vec2(LightOverlay.zw & 0xFFFF) / 65536.0;
#else
    texCoord0 = UV0;
#endif
}
