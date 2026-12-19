// Shared lit geometry program: terrain, entities, particles, hand, block entities.
// Defines from the wrapper: TERRAIN, ENTITIES, EMISSIVE, BASIC (no texture)
#include "/lib/settings.glsl"
#include "/lib/uniforms.glsl"
#include "/lib/common.glsl"
#include "/lib/lighting.glsl"
#include "/lib/shadow.glsl"

#ifdef VERTEX_SHADER
out vec2 texCoord;
out vec2 lmCoord;
out vec4 tint;
out vec3 worldNormal;
out float viewDist;
out vec3 playerPosV;
flat out int foliage;
flat out int foamable;
flat out int absorbs;
flat out int grassy;

#ifdef TERRAIN
in vec4 mc_Entity;
in vec2 mc_midTexCoord;
#ifdef SHORE_FOAM_ENABLED
// Shoreline map: each solid block drawn this frame marks itself, for the water's shore foam
in vec3 at_midBlock;
layout(r8ui) uniform writeonly uimage3D shoreVoxels;
layout(r32ui) uniform writeonly uimage2D coastMap;
layout(r32ui) uniform uimage2D glassMap;
#endif
#endif

void main() {
    texCoord = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    lmCoord = normalizeLightmap((gl_TextureMatrix[1] * gl_MultiTexCoord1).xy);
    tint = gl_Color;
    worldNormal = normalize(mat3(gbufferModelViewInverse) * normalize(gl_NormalMatrix * gl_Normal));
    foliage = 0;
    foamable = 0;
    absorbs = 0;
    grassy = 0;

    vec4 viewPos = gl_ModelViewMatrix * gl_Vertex;
    viewDist = length(viewPos.xyz);

    #ifdef TERRAIN
        int id = int(mc_Entity.x + 0.5);
        // Shore foam only forms against solid ground: not plants, kelp or coral
        foamable = (id >= 10001 && id <= 10005) ? 0 : 1;
        absorbs = id == 10006 ? 1 : 0;
        // Grass and grassy plants (their biome tint turns to dry gold in dry regions)
        grassy = (id == 10001 || id == 10003 || id == 10004 || id == 10006) ? 1 : 0;
        #ifdef SHORE_FOAM_ENABLED
            imageStore(shoreVoxels, ivec3(0), uvec4(1u)); // "the map is being written" marker
            if (foamable == 1 && id != 10010) {
                vec3 pp = (gbufferModelViewInverse * viewPos).xyz;
                ivec3 camB = ivec3(floor(cameraPosition));
                ivec3 idx = ivec3(floor(pp + fract(cameraPosition) + at_midBlock / 64.0)) + camB - shoreAnchor(camB) + SHORE_VOXEL_HALF;
                if (all(greaterThanEqual(idx, ivec3(1))) && all(lessThan(idx, SHORE_VOXEL_SIZE))) {
                    imageStore(shoreVoxels, idx, uvec4(1u));
                }
                ivec3 wb = ivec3(floor(pp + fract(cameraPosition) + at_midBlock / 64.0)) + ivec3(floor(cameraPosition));
                // Glass cover: only glass whose top face is open to the full sky, so a skylight or glass
                // roof counts but a window set into a wall (even under an eave) doesn't
                if (id == 10011 && worldNormal.y > 0.5 && lmCoord.y > 14.75 / 15.0) GLASS_WRITE(glassMap, wb)
                // Coast map: land right at the waterline. Every real shore has a block there; a dock deck,
                // bridge or overhang above the water doesn't count, and neither do sandbars below it.
                if (wb.y == 62) {
                    ivec2 cell = coastCell(wb.xz);
                    imageStore(coastMap, coastSlot(cell), uvec4((coastTag(cell) << 12) | (roofNow() + 1u)));
                }
            }
        #endif
        if (id >= 10001 && id <= 10004) {
            foliage = 1;
            vec3 playerPos = (gbufferModelViewInverse * viewPos).xyz;
            vec3 wp = playerPos + cameraPosition;
            float t = frameTimeCounter;
            float gust = windGust(t + dot(wp.xz, WIND_DIR) * 0.05) * WIND_STRENGTH * (1.0 + 0.5 * rainAmount());
            float exposed = lmCoord.y * lmCoord.y;
            float phase = dot(wp.xz, vec2(0.37, 0.53)) + wp.y * 0.21;
            float sway = sin(t * 2.1 + phase) * 0.6 + sin(t * 3.7 + phase * 1.7) * 0.25 + 0.55;
            vec3 offset = vec3(WIND_DIR.x, 0.0, WIND_DIR.y) * sway;
            float amount = 0.0;
            if (id == 10002) {
                // Leaves: small jitter in all directions
                offset += vec3(sin(t * 4.3 + phase * 2.3), sin(t * 3.1 + phase) * 0.6, cos(t * 3.9 + phase * 1.9)) * 0.35;
                amount = 0.055;
            } else {
                bool topVert = gl_MultiTexCoord0.y < mc_midTexCoord.y;
                // 10001 short plants, 10003 upper half of tall plants, 10004 lower half
                if (id == 10001) amount = topVert ? 0.13 : 0.0;
                if (id == 10003) amount = topVert ? 0.22 : 0.11;
                if (id == 10004) amount = topVert ? 0.11 : 0.0;
            }
            playerPos += offset * amount * gust * exposed;
            viewPos = gbufferModelView * vec4(playerPos, 1.0);
        }
    #endif

    playerPosV = (gbufferModelViewInverse * viewPos).xyz;
    gl_Position = gl_ProjectionMatrix * viewPos;
}
#endif

#ifdef FRAGMENT_SHADER
in vec2 texCoord;
in vec2 lmCoord;
in vec4 tint;
in vec3 worldNormal;
in float viewDist;
in vec3 playerPosV;
flat in int foliage;
flat in int foamable;
flat in int absorbs;
flat in int grassy;
uniform float pugetDryGrass;   // Puget Drizzle: 1 in dry regions (deserts, Mediterranean summers)

uniform sampler2D gtexture;
#ifdef ENTITIES
uniform vec4 entityColor;
#endif

/* RENDERTARGETS: 0,1 */
layout(location = 0) out vec4 outColor;
layout(location = 1) out vec4 outData;

void main() {
    #ifdef BASIC
        vec4 albedo = tint;
    #else
        vec4 tintC = tint;
        // Dry regions: grass and grassy plants are summer-dry and brown. Only the tinted part changes
        // (a grass block's dirt sides and the flowers keep their own colors)
        if (grassy == 1 && pugetDryGrass > 0.0) {
            float tinted = smoothstep(0.03, 0.10, max(tint.r, max(tint.g, tint.b)) - min(tint.r, min(tint.g, tint.b)));
            vec3 dry = vec3(0.76, 0.62, 0.38) * (0.75 + 0.5 * luma(tint.rgb));
            tintC.rgb = mix(tint.rgb, dry, pugetDryGrass * tinted);
        }
        vec4 albedo = texture(gtexture, texCoord) * tintC;
    #endif
    #ifdef ALPHA_TEST
        if (albedo.a < 0.1) discard;
    #endif
    #ifdef ENTITIES
        albedo.rgb = mix(albedo.rgb, entityColor.rgb, entityColor.a);
    #endif
    #ifdef PARTICLES
        float blueness = albedo.b - max(albedo.r, albedo.g);
        float isWaterParticle = smoothstep(0.06, 0.18, blueness);
        vec3 drizzleGray = vec3(0.70 + 0.25 * luma(albedo.rgb));
        albedo.rgb = mix(albedo.rgb, drizzleGray, isWaterParticle);
    #endif

    vec3 lin = pow(albedo.rgb, vec3(2.2));
    vec3 n = normalize(worldNormal);
    #ifdef EMISSIVE
        vec3 col = lin * 2.2;
    #else
        vec3 col = overcastLighting(lin, n, lmCoord, foliage == 1);
        col += lin * lanternLight(playerPosV, n, lmCoord.x);   // a lantern in your hand
        // Sunny days: direct sun, with real shadows from the sun's shadow map
        vec3 sunL = sunLight();
        if (sunL.g > 1e-4) {
            vec3 sd = sunDirWorld();
            float ndl = foliage == 1 ? 0.45 + 0.55 * max(dot(n, sd), 0.0) : max(dot(n, sd), 0.0);
            if (ndl > 0.0) {
                #ifdef HAND
                    float sh = smoothstep(0.80, 0.97, lmCoord.y);     // your held item: sky light only
                #else
                    float sh = sunShadow(playerPosV, n, lmCoord.y);
                #endif
                col += lin * sunL * ndl * sh;
            }
        }
    #endif

    outColor = vec4(col, albedo.a);
    float solid = 1.0;
    #ifdef BASIC
        if (viewDist > far * 1.25) solid = 0.0;
    #endif
    #ifdef TERRAIN
        float isBlock = 1.0;
    #elif defined HAND
        float isBlock = 0.25;                       // your held item: wet ground must not reflect it
    #else
        float isBlock = 0.5;
    #endif
    // r: sky light, g: solid terrain (shore foam), b: real geometry, a: 1 for blocks (weathered tone)
    // g: 1 solid ground, 0.75 solid ground that soaks up rain (grass: no reflective patches), 0 plants
    outData = vec4(lmCoord.y, foamable == 0 ? 0.0 : (absorbs == 1 ? 0.75 : 1.0), solid, isBlock);
}
#endif
