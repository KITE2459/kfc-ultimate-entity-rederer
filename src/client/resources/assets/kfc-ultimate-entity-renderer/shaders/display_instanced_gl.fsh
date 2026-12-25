#version 150

// Fragment half of display_instanced_gl.vsh; the switches are the ones of display_instanced.fsh.

uniform sampler2D Sampler0;

uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
#ifdef GLINT_PASS
uniform float GlintAlpha;
#endif

in float vertexDistance;
in vec4 vertexColor;
in vec4 vertexColorBack;
in vec4 lightMapColor;
in vec4 overlayColor;
in vec2 texCoord0;

out vec4 fragColor;

vec4 linear_fog(vec4 inColor, float dist, float fogStart, float fogEnd, vec4 fogColor) {
    if (dist <= fogStart) {
        return inColor;
    }
    float fogValue = dist < fogEnd ? smoothstep(fogStart, fogEnd, dist) : 1.0;
    return vec4(mix(inColor.rgb, fogColor.rgb, fogValue * fogColor.a), inColor.a);
}

void main() {
#ifdef GLINT_PASS
    // Vanilla's rendertype_glint: the scrolling texture, faded by fog and the glint strength option.
    vec4 glint = texture(Sampler0, texCoord0);
    if (glint.a < 0.1) {
        discard;
    }
    float fade = vertexDistance <= FogStart ? 1.0 : 1.0 - smoothstep(FogStart, FogEnd, min(vertexDistance, FogEnd));
    fragColor = vec4(glint.rgb * (fade * GlintAlpha), glint.a);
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

    fragColor = linear_fog(color, vertexDistance, FogStart, FogEnd, FogColor);
}
