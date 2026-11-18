#version 330
#extension GL_ARB_separate_shader_objects : require

// Instanced variant of vanilla's core/entity.fsh. Fog comes from vanilla's own include.
//
// Switches (set per pipeline):
//   ALPHA_CUTOUT             discard below this alpha
//   ALPHA_CUTOUT_AFTER_TINT  test after the vertex colour is applied (text), not on the raw texel
//   INTENSITY_TEXTURE        single channel glyph page, sampled as .rrrr
//   NO_TEXTURE               untextured geometry such as the text background quad
//   PER_FACE_LIGHTING        two vertex colours, front and back; pick by gl_FrontFacing
//   EMISSIVE                 skip the lightmap
//   NO_OVERLAY               skip the hurt/white overlay

#include <minecraft:fog.glsl>

uniform sampler2D Sampler0;

layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 2) in vec4 vertexColor;
#ifdef PER_FACE_LIGHTING
layout(location = 3) in vec4 vertexColorBack;
#endif
layout(location = 4) in vec4 lightMapColor;
layout(location = 5) in vec4 overlayColor;
layout(location = 6) in vec2 texCoord0;

layout(location = 0) out vec4 fragColor;

void main() {
#if defined(NO_TEXTURE)
    vec4 color = vec4(1.0);
#elif defined(INTENSITY_TEXTURE)
    vec4 color = texture(Sampler0, texCoord0).rrrr;
#else
    vec4 color = texture(Sampler0, texCoord0);
#endif

#if defined(ALPHA_CUTOUT) && !defined(ALPHA_CUTOUT_AFTER_TINT)
    if (color.a < ALPHA_CUTOUT) {
        discard;
    }
#endif

#ifdef PER_FACE_LIGHTING
    color *= gl_FrontFacing ? vertexColor : vertexColorBack;
#else
    color *= vertexColor;
#endif

#if defined(ALPHA_CUTOUT) && defined(ALPHA_CUTOUT_AFTER_TINT)
    if (color.a < ALPHA_CUTOUT) {
        discard;
    }
#endif

#ifndef NO_OVERLAY
    color.rgb = mix(overlayColor.rgb, color.rgb, overlayColor.a);
#endif
#ifndef EMISSIVE
    color *= lightMapColor;
#endif

    fragColor = apply_fog(
        color,
        sphericalVertexDistance, cylindricalVertexDistance,
        FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd,
        FogColor);
}
