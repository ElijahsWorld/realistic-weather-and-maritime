// Once a frame, before anything is drawn: the squall table (see lib/squall.glsl). A tiny strip of
// pixels each works out one entry; everything else is discarded straight away.
#include "/lib/settings.glsl"
#include "/lib/uniforms.glsl"
#include "/lib/common.glsl"
#define SQUALL_TABLE_WRITER
#include "/lib/squall.glsl"

#ifdef VERTEX_SHADER
void main() { gl_Position = ftransform(); }
#endif

#ifdef FRAGMENT_SHADER
layout(rgba32f) uniform writeonly image2D squallTable;
/* RENDERTARGETS: 3 */
layout(location = 0) out vec4 outDummy;
void main() {
    ivec2 px = ivec2(gl_FragCoord.xy);
    if (px.x >= SQW * SQW || px.y >= 4) discard;
    imageStore(squallTable, px, squallTableEntry(px.x, px.y));
    discard;
}
#endif
