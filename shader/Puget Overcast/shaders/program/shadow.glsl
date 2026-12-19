// The sun's shadow map: every solid thing drawn from the sun's side (see lib/shadow.glsl)
#define SHADOW_PASS
#include "/lib/settings.glsl"
#include "/lib/shadow.glsl"

#ifdef VERTEX_SHADER
out vec2 texCoord;
out vec4 tint;
void main() {
    texCoord = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    tint = gl_Color;
    gl_Position = ftransform();
    gl_Position.xyz = distortShadow(gl_Position.xyz);
}
#endif

#ifdef FRAGMENT_SHADER
in vec2 texCoord;
in vec4 tint;
uniform sampler2D gtexture;
/* RENDERTARGETS: 0 */
layout(location = 0) out vec4 outColor;
void main() {
    vec4 c = texture(gtexture, texCoord) * tint;
    if (c.a < 0.1) discard;     // leaves and grass cast their real holes
    outColor = c;
}
#endif
