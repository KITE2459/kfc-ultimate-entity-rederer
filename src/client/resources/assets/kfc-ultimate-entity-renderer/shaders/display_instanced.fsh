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
//   GLINT                    add the enchant glint, as vanilla's item and entity shaders do

#ifdef GLINT
#include <minecraft:globals.glsl>
#endif
#include <minecraft:fog.glsl>
#include <minecraft:oit.glsl>

uniform sampler2D Sampler0;
#ifdef GLINT
uniform sampler2D GlintSampler;
layout(location = 7) in vec2 texCoordGlint;
#endif

layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 2) in vec4 vertexColor;
#ifdef PER_FACE_LIGHTING
layout(location = 3) in vec4 vertexColorBack;
#endif
layout(location = 4) in vec4 lightMapColor;
layout(location = 5) in vec4 overlayColor;
layout(location = 6) in vec2 texCoord0;

#ifndef OIT_ALPHA_ONLY
layout(location = 0) out vec4 fragColor;
#endif

void main() {
#if defined(NO_TEXTURE)
    vec4 color = vec4(1.0);
#elif defined(INTENSITY_TEXTURE)
    vec4 color = texture(Sampler0, texCoord0).rrrr;
#else
    vec4 color = texture(Sampler0, texCoord0);
#endif
#ifdef ALPHA_CUTOUT_AFTER_TINT
    // A see-through text's background, batched with the glyphs: untextured and never cut out.
    bool plain = texCoord0.x < -4.0;
    if (plain) color = vec4(1.0);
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
    if (!plain && color.a < ALPHA_CUTOUT) {
        discard;
    }
#endif

#ifdef GLINT
    color.a = max(color.a, GlintAlpha);
#endif

#ifdef OIT_ALPHA_ONLY
    executeAlphaOnlyPhase(gl_FragCoord.z, color.a);
#else
#ifndef NO_OVERLAY
    color.rgb = mix(overlayColor.rgb, color.rgb, overlayColor.a);
#endif
#ifndef EMISSIVE
    color *= lightMapColor;
#endif
#ifdef GLINT
    vec4 glintColor = GlintAlpha * texture(GlintSampler, texCoordGlint);
    color.rgb += glintColor.rgb * glintColor.rgb;
#endif

#ifdef OIT_ACCUMULATE
    color = sampleColorForAccumulation(color);
    vec4 fogColor = vec4(FogColor.rgb * color.a, FogColor.a);
#else
    vec4 fogColor = FogColor;
#endif
    fragColor = apply_fog(
        color,
        sphericalVertexDistance, cylindricalVertexDistance,
        FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd,
        fogColor);
#endif
}
