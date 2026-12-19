// Rain and snow: thin, faint drizzle instead of heavy streaks.
// Also draws Puget Drizzle's particle drops, which use the weather pipeline so they
// blend over water without hiding it.
#include "/lib/settings.glsl"
#include "/lib/uniforms.glsl"
#include "/lib/common.glsl"
#include "/lib/lighting.glsl"

#ifdef VERTEX_SHADER
out vec2 texCoord;
out vec2 lmCoord;
out vec4 tint;
void main() {
    texCoord = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    lmCoord = normalizeLightmap((gl_TextureMatrix[1] * gl_MultiTexCoord1).xy);
    tint = gl_Color;
    gl_Position = ftransform();
}
#endif

#ifdef FRAGMENT_SHADER
in vec2 texCoord;
in vec2 lmCoord;
in vec4 tint;
uniform sampler2D gtexture;
uniform ivec2 atlasSize; // nonzero for Puget Drizzle drops (particle atlas), zero for vanilla rain sheets
// The rain goes into its own layer (premultiplied), laid over the finished picture at the end of
// the composite pass: drawn straight into the image, the later fading of the far water into the
// far sea wiped out the drops in front of it, leaving a rainless band along the edge of the world
/* RENDERTARGETS: 5 */
layout(location = 0) out vec4 outColor;
uniform sampler2D depthtex1;     // the depth of the solid world (before water and glass)
uniform sampler2D colortex7;     // the stained glass layer
void main() {
    // The drops do their own depth check: hidden behind solid blocks, but not behind water or stained
    // glass, so rain shows through the clear part of a window at any distance. The glass's solid
    // border still hides it. Then they pass the game's own depth check whatever is in front.
    ivec2 pix = ivec2(gl_FragCoord.xy);
    if (gl_FragCoord.z > texelFetch(depthtex1, pix, 0).r) discard;
    if (texelFetch(colortex7, pix, 0).a > 0.75) discard;
    gl_FragDepth = 0.0;
    vec4 tex = texture(gtexture, texCoord) * tint;
    if (tex.a < 0.02) discard;
    vec3 col = horizonColor() * 1.15 * mix(0.4, 1.0, lmCoord.y) + vec3(1.0, 0.66, 0.36) * pow(lmCoord.x, 3.0) * 0.3;
    // Puget Drizzle's snowflakes (tinted pure white; drops are light gray) are brighter: white flakes
    // against the gray
    if (atlasSize.x > 0 && tint.r > 0.97) col *= 1.55;
    // Vanilla sheets stay faint; the mod's drops already carry their own opacity
    float sheetFade = atlasSize.x > 0 ? 1.0 : DRIZZLE_OPACITY * 0.6;
    float a = tex.a * sheetFade;
    outColor = vec4(col * a, a);
}
#endif
