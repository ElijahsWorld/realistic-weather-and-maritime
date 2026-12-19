// Pass 1 after opaque geometry: march the cloud deck into colortex2 (light, transmittance)
#include "/lib/settings.glsl"
#include "/lib/uniforms.glsl"
#include "/lib/common.glsl"
#include "/lib/clouds.glsl"
#include "/lib/farland.glsl"
#ifdef SHORE_FOAM_ENABLED
#include "/lib/coast.glsl"
#endif

#ifdef VERTEX_SHADER
out vec2 uv;
void main() { uv = gl_MultiTexCoord0.xy; gl_Position = ftransform(); }
#endif

#ifdef FRAGMENT_SHADER
in vec2 uv;
uniform sampler2D depthtex0;
uniform sampler2D colortex1;

/*
const int colortex0Format = RGBA16F;
const int colortex1Format = RGBA8;
const int colortex2Format = RGBA16F;
const int colortex3Format = R32F;      // the distance each half-res cloud sample was taken at
const int colortex4Format = RGBA16F;   // the clouds and squall rain in front of the opaque world (for the water pass)
const int colortex5Format = RGBA16F;   // the rain and drizzle drops, laid over everything at the end
const vec4 colortex5ClearColor = vec4(0.0, 0.0, 0.0, 0.0);
const int colortex6Format = RGBA16F;   // where water was drawn, and how far away (for the fog pass)
const vec4 colortex6ClearColor = vec4(0.0, 0.0, 0.0, 0.0);
const int colortex7Format = RGBA16F;   // stained glass, laid over the finished scene in the composite pass
const vec4 colortex7ClearColor = vec4(0.0, 0.0, 0.0, 0.0);
const bool colortex1Clear = true;
const vec4 colortex1ClearColor = vec4(1.0, 0.0, 0.0, 0.0);
*/

/* RENDERTARGETS: 2,3 */
layout(location = 0) out vec4 outClouds;
layout(location = 1) out vec4 outCloudDist;   // how far away each sample's ground was (for upscaling)

#ifdef SHORE_FOAM_ENABLED
layout(r8) uniform writeonly image2D oceanMap;
#endif

void main() {
    #ifdef SHORE_FOAM_ENABLED
        // A 128x128 corner of the screen (unused by the half-resolution clouds) works out, for each
        // 4x4-block cell around you, whether its water opens onto the sea. The water reads this map.
        vec2 corner = gl_FragCoord.xy - vec2(viewWidth, viewHeight) + 128.0;
        if (corner.x >= 0.0 && corner.y >= 0.0) {
            ivec2 ix = ivec2(corner);
            ivec2 cell = coastCell(ivec2(floor(cameraPosition.xz))) + ix - 64;
            vec2 center = vec2(cell * 4) + 2.0;
            float v = oceanShore(vec3(center.x, SEA_SURFACE, center.y));
            imageStore(oceanMap, ix, vec4(v));
            outClouds = vec4(0.0, 0.0, 0.0, 1.0);
            return;
        }
    #endif
    // Half resolution: only the lower-left quarter of the screen does work.
    // Each of those pixels stands in for a 2x2 block of the full image.
    vec2 res = vec2(viewWidth, viewHeight);
    vec2 suv = (floor(gl_FragCoord.xy) * 2.0 + 1.0) / res;
    if (suv.x > 1.0 || suv.y > 1.0) { outClouds = vec4(0.0, 0.0, 0.0, 1.0); outCloudDist = vec4(0.0); return; }
    // Of the 2x2 pixels this sample stands in for, prefer land, so thin far-off things like a
    // lighthouse or a tree always get a land sample of their own. Always the same one, in a fixed
    // order (picking the nearest flipped between pixels as you moved, which shimmered on block edges)
    {
        ivec2 base = ivec2(floor(gl_FragCoord.xy)) * 2;
        for (int i = 0; i < 4; i++) {
            ivec2 q = base + ivec2(i & 1, i >> 1);
            if (texelFetch(colortex1, q, 0).b < 0.5) continue;
            suv = (vec2(q) + 0.5) / res;
            break;
        }
    }
    float depth = texture(depthtex0, suv).r;
    vec4 vp = gbufferProjectionInverse * vec4(vec3(suv, depth) * 2.0 - 1.0, 1.0);
    vec3 playerPos = mat3(gbufferModelViewInverse) * (vp.xyz / vp.w);
    float dist = length(playerPos);
    vec3 dir = playerPos / max(dist, 1e-4);
    float dither = dither12(gl_FragCoord.xy);

    // Sky is wherever no real geometry was drawn (the vanilla sky dome can write depth on 26.4)
    bool isSky = texture(colortex1, suv).b < 0.5;
    vec4 cl = vec4(0.0, 0.0, 0.0, 1.0);
    if (isEyeInWater != 1) {
        // Front to back: scud under the deck, distant rain curtains, the deck, then the high layer
        float maxD = isSky ? 1e6 : dist;
        // Past the edge of the loaded world there's no terrain, but the land really carries on: looking
        // down there, stop at where the ray would reach the ground (about sea level). Otherwise squall
        // rain far beyond the ground showed through, standing as a wall on the rim of the loaded world.
        if (isSky && dir.y < -0.002) maxD = min(maxD, max(cameraPosition.y - 63.0, 1.0) / -dir.y);
        // ...and the explored far land (Puget Drizzle) stops it where its hills are
        if (isSky) {
            float tL = farLandHit(cameraPosition, dir, farLandStart(dir));
            if (tL > 0.0) maxD = min(maxD, tL);
        }
        vec4 deck = marchClouds(cameraPosition, dir, maxD, dither);
        if (isSky) deck.rgb = mix(deck.rgb, horizonColor() * (1.0 - deck.a), rainAmount() * 0.35);
        vec4 scud = marchScud(cameraPosition, dir, maxD, dither);
        vec4 veil = rainCurtains(cameraPosition, dir, maxD, dither);
        vec4 shaft = DBG_RAIN_FULL_RES == 1 ? vec4(0.0, 0.0, 0.0, 1.0) : squallShafts(cameraPosition, dir, maxD, dither);
        vec4 high = isSky ? highClouds(cameraPosition, dir) : vec4(0.0, 0.0, 0.0, 1.0);
        vec3 c = deck.rgb + deck.a * high.rgb;
        float T = deck.a * high.a;
        c = veil.rgb + veil.a * c;  T *= veil.a;
        // The squall's rain goes in front of the scud too: scud far behind a squall was drawn over its
        // wall, so the sky's ragged clouds showed straight through the downpour
        c = scud.rgb + scud.a * c;  T *= scud.a;
        c = shaft.rgb + shaft.a * c;  T *= shaft.a;
        cl = vec4(c, T);
    }
    // Mark sky samples (alpha + 2) so the full-resolution pass never puts a sky's clouds on terrain
    // Sky samples are marked by a negative alpha (it used to be alpha + 2, which in a half-float only
    // keeps steps of 1/512 there: smooth fades in the sky, like a squall's rain thinning out, came out
    // in visible terraces)
    outClouds = vec4(cl.rgb, isSky ? -cl.a - 0.0005 : cl.a);
    outCloudDist = vec4(isSky ? 1e7 : dist, 0.0, 0.0, 1.0);
}
#endif
