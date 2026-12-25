#version 150

// display_instanced.fsh for 1.21.6 to 26.2; see display_instanced_legacy.vsh for why it imports nothing.

layout(std140) uniform Fog {
    vec4 FogColor;
    float FogEnvironmentalStart;
    float FogEnvironmentalEnd;
    float FogRenderDistanceStart;
    float FogRenderDistanceEnd;
};

float uer_linear_fog_value(float vertexDistance, float fogStart, float fogEnd) {
    if (vertexDistance <= fogStart) {
        return 0.0;
    } else if (vertexDistance >= fogEnd) {
        return 1.0;
    }
    return (vertexDistance - fogStart) / (fogEnd - fogStart);
}

vec4 uer_apply_fog(vec4 inColor, float sphericalVertexDistance, float cylindricalVertexDistance, float environmentalStart, float environmentalEnd, float renderDistanceStart, float renderDistanceEnd, vec4 fogColor) {
    float fogValue = max(uer_linear_fog_value(sphericalVertexDistance, environmentalStart, environmentalEnd),
            uer_linear_fog_value(cylindricalVertexDistance, renderDistanceStart, renderDistanceEnd));
    return vec4(mix(inColor.rgb, fogColor.rgb, fogValue * fogColor.a), inColor.a);
}

uniform sampler2D Sampler0;

#ifdef GLINT_PASS
layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};

layout(std140) uniform Globals {
#ifndef OLD_GLOBALS
    ivec3 CameraBlockPos;
    vec3 CameraOffset;
#endif
    vec2 ScreenSize;
    float GlintAlpha;
};
#endif

in float sphericalVertexDistance;
in float cylindricalVertexDistance;
in vec4 vertexColor;
#ifdef PER_FACE_LIGHTING
in vec4 vertexColorBack;
#endif
in vec4 lightMapColor;
in vec4 overlayColor;
in vec2 texCoord0;

out vec4 fragColor;

void main() {
#ifdef GLINT_PASS
    // Vanilla's core/glint: the scrolling texture, faded by fog and the glint strength option.
    vec4 glint = texture(Sampler0, texCoord0) * ColorModulator;
    if (glint.a < 0.1) {
        discard;
    }
    float fogValue = max(uer_linear_fog_value(sphericalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd),
            uer_linear_fog_value(cylindricalVertexDistance, FogRenderDistanceStart, FogRenderDistanceEnd));
    fragColor = vec4(glint.rgb * ((1.0 - fogValue) * GlintAlpha), glint.a);
    return;
#endif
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

#ifndef NO_OVERLAY
    color.rgb = mix(overlayColor.rgb, color.rgb, overlayColor.a);
#endif
#ifndef EMISSIVE
    color *= lightMapColor;
#endif

    fragColor = uer_apply_fog(
        color,
        sphericalVertexDistance, cylindricalVertexDistance,
        FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd,
        FogColor);
}
