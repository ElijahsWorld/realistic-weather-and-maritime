// Vanilla sky geometry (dome, sun, moon, stars, clouds) is never drawn.
// The whole sky comes from the deferred pass, so nothing can be layered over it.
#include "/lib/settings.glsl"
#include "/lib/uniforms.glsl"
#include "/lib/common.glsl"

#ifdef VERTEX_SHADER
void main() { gl_Position = ftransform(); }
#endif

#ifdef FRAGMENT_SHADER
/* RENDERTARGETS: 0 */
layout(location = 0) out vec4 outColor;
void main() { discard; }
#endif
