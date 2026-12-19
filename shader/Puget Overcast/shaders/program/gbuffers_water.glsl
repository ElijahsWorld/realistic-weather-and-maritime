// Water and other translucent blocks (glass, ice, slime)
#include "/lib/settings.glsl"
#include "/lib/uniforms.glsl"
#include "/lib/common.glsl"
#include "/lib/lighting.glsl"
#include "/lib/water.glsl"

#ifdef VERTEX_SHADER
out vec2 texCoord;
out vec2 lmCoord;
out vec4 tint;
out vec3 worldNormal;
out vec3 playerPos;
flat out int isWater;
flat out int isGlass;   // stained glass (and other glass drawn with the water)
flat out int seaSide;
flat out int raisedTop;   // a top of water a block above the sea (no foam, whatever the waves do)
flat out int raisedSide;  // a side wall of water raised a block above the sea (shaded like the surface)   // a side face of the sea's own top layer of water (left out on the sea)
out float swellAmt;
out float swellFlat;     // how much the swell was flattened here (near a lone block at sea level)
in vec4 mc_Entity;
#ifdef SHORE_FOAM_ENABLED
in vec3 at_midBlock;
layout(r32ui) uniform uimage2D glassMap;
#endif

#ifdef SWELLS_ACTIVE
// How far the swells lift the sea surface at wp (a point on the sea's surface), with the crests easing
// off next to anything at sea level. flatOut: how much the swell was flattened there
float seaLift(vec3 wp, float amt, out float flatOut) {
    flatOut = 0.0;
    float lift = swellHeight(wp.xz, frameTimeCounter) * amt;
    #ifdef SHORE_FOAM_ENABLED
        // Next to anything at sea level (the shore, rocks, a lone block; not a post under a
        // dock) the sea can still drop away but never rises over it: crests ease off just
        // under its top, tapering out over two and a half blocks, so no holes or water
        // climbing up onto the land
        if (lift > 0.0 && abs(wp.y - SEA_SURFACE) < 0.5) {
            float tame = 0.0;
            float hd = length(wp.xz - cameraPosition.xz);
            if (hd < 56.0) {
                ivec3 cb = ivec3(floor(cameraPosition));
                ivec2 c0 = ivec2(floor(wp.xz + 0.001));
                for (int dz = -3; dz <= 2; dz++) {
                    for (int dx = -3; dx <= 2; dx++) {
                        ivec3 bk = ivec3(c0.x + dx, 62, c0.y + dz);
                        if (!shoreSolid(bk, cb)) continue;      // most of the sea: nothing here
                        vec2 off = max(abs(wp.xz - (vec2(bk.xz) + 0.5)) - 0.5, 0.0);
                        float near = 1.0 - smoothstep(0.0, 2.5, length(off));
                        if (near > tame && tamesSwell(bk, cb)) tame = near;
                    }
                }
            }
            if (hd > 48.0) {
                // Farther out: the coast map's 4x4 cells (lone cells are posts: skipped)
                ivec2 cc = coastCell(ivec2(floor(wp.xz)));
                float farT = 0.0;
                for (int dz = -1; dz <= 1; dz++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        ivec2 cell = cc + ivec2(dx, dz);
                        if (!coastLand(cell)) continue;
                        if (!coastLand(cell + ivec2(1, 0)) && !coastLand(cell - ivec2(1, 0))
                         && !coastLand(cell + ivec2(0, 1)) && !coastLand(cell - ivec2(0, 1))) continue;
                        float dd = max(length(wp.xz - (vec2(cell * 4) + 2.0)) - 2.3, 0.0);
                        farT = max(farT, 1.0 - smoothstep(0.0, 2.5, dd));
                    }
                }
                tame = max(tame * (1.0 - smoothstep(48.0, 56.0, hd)), farT * smoothstep(48.0, 56.0, hd));
            }
            if (tame > 0.0) {
                // Rising water slows smoothly as it nears the top and never passes it (a gentle
                // ceiling, so it never stops dead and starts again)
                float cap = max(62.97 - wp.y, 0.02);
                float capped = cap * tanh(lift / cap);
                float newLift = mix(lift, capped, tame);
                flatOut = saturate((lift - newLift) / max(lift, 0.05));
                lift = newLift;
            }
        }
    #endif
    return lift;
}
#endif

void main() {
    texCoord = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    lmCoord = normalizeLightmap((gl_TextureMatrix[1] * gl_MultiTexCoord1).xy);
    tint = gl_Color;
    worldNormal = normalize(mat3(gbufferModelViewInverse) * normalize(gl_NormalMatrix * gl_Normal));
    isWater = int(mc_Entity.x + 0.5) == 10010 ? 1 : 0;
    isGlass = int(mc_Entity.x + 0.5) == 10011 ? 1 : 0;
    vec4 viewPos = gl_ModelViewMatrix * gl_Vertex;
    playerPos = (gbufferModelViewInverse * viewPos).xyz;
    #ifdef SHORE_FOAM_ENABLED
        // Stained glass remembers itself as cover from the rain
        if (int(mc_Entity.x + 0.5) == 10011 && worldNormal.y > 0.5 && lmCoord.y > 14.75 / 15.0) {   // top faces only: roofs, not windows
            ivec3 wb = ivec3(floor(playerPos + fract(cameraPosition) + at_midBlock / 64.0)) + ivec3(floor(cameraPosition));
            GLASS_WRITE(glassMap, wb)
        }
    #endif
    swellAmt = 0.0;
    swellFlat = 0.0;
    seaSide = 0;
    raisedSide = 0;
    raisedTop = 0;
    #ifdef SWELLS_ACTIVE
        // Lift the open-water surface into rolling swells (only the flat top of the water)
        #ifdef SHORE_FOAM_ENABLED
        // Side faces of water on the sea. The sea's own top layer (blocks at y 62): left out, the
        // swelling surface takes their place. Water a block higher (spilled over an ocean ruin or a rock
        // poking out of the sea): the bottom of its side walls follows the swelling sea and the top
        // follows the raised water's own surface, so the walls always join the two
        if (isWater == 1 && abs(worldNormal.y) <= 0.5) {
            vec3 wp = playerPos + cameraPosition;
            int by = int(floor(playerPos.y + fract(cameraPosition.y) + at_midBlock.y / 64.0)) + int(floor(cameraPosition.y));
            if (by == 62) seaSide = 1;
            else if (by == 63) {
                raisedSide = 1;
                if (wp.y < 63.02) {
                    // Bottom of the wall: down to the swelling sea beside it
                    vec3 sp = vec3(wp.x, SEA_SURFACE, wp.z);
                    float amt = swellFactorAll(sp, cameraPosition);
                    float fl;
                    float lift = amt > 0.0 ? seaLift(sp, amt, fl) : 0.0;
                    playerPos.y += SEA_SURFACE + lift - wp.y;
                } else {
                    // Top of the wall: rises and falls exactly as the raised water's surface does
                    // (a wall reaching the full block height is water falling from above, like the
                    // foot of a waterfall: that edge joins the still water above and stays put)
                    float amt = swellFactorAll(wp, cameraPosition);
                    float fl;
                    if (amt > 0.0) playerPos.y += seaLift(wp, amt, fl) * smoothstep(63.97, 63.92, wp.y);   // same as the top
                }
                viewPos = gbufferModelView * vec4(playerPos, 1.0);
            }
        }
        #endif
        // Water walls overlap their neighbours by a hair (pushed out from the block's centre by about a
        // thousandth of a block): where two meet at an inside corner they left a pixel-thin crack that,
        // depending on the angle, showed the dark rock behind as a solid or dashed black line
        if (isWater == 1 && abs(worldNormal.y) <= 0.5) {
            playerPos -= (at_midBlock.xyz / 64.0) * 0.003;
            viewPos = gbufferModelView * vec4(playerPos, 1.0);
        }
        // Only the sea's own surface and the water a block above it swell (their walls follow along);
        // higher water, like a waterfall by the shore, stays put so its tops and sides still meet
        int byTop = int(floor(playerPos.y + fract(cameraPosition.y) + at_midBlock.y / 64.0)) + int(floor(cameraPosition.y));
        if (isWater == 1 && abs(worldNormal.y) > 0.5 && byTop >= 63) raisedTop = 1;
        if (isWater == 1 && abs(worldNormal.y) > 0.5 && byTop <= 63) {
            vec3 wp = playerPos + cameraPosition;
            swellAmt = swellFactorAll(wp, cameraPosition);
            if (swellAmt > 0.0) {
                float lift = seaLift(wp, swellAmt, swellFlat);
                // Water a block above the sea that rises to the full block height there (sloping up to
                // meet water above it): those corners stay put so it joins that water; the rest waves
                if (byTop == 63) lift *= smoothstep(63.97, 63.92, wp.y);   // (a still surface sits at 63.89)
                playerPos.y += lift;
                viewPos = gbufferModelView * vec4(playerPos, 1.0);
            }
        }
    #endif
    gl_Position = gl_ProjectionMatrix * viewPos;
}
#endif

#ifdef FRAGMENT_SHADER
in vec2 texCoord;
in vec2 lmCoord;
in vec4 tint;
in vec3 worldNormal;
in vec3 playerPos;
flat in int isWater;
flat in int isGlass;
in float swellAmt;
in float swellFlat;
flat in int seaSide;
flat in int raisedTop;
flat in int raisedSide;
uniform sampler2D gtexture;
uniform sampler2D depthtex1;
uniform sampler2D colortex1;

/* RENDERTARGETS: 0,6,7 */
layout(location = 0) out vec4 outColor;
// Marks where the water's surface was drawn, with its distance (green = 1 on water). Glass in front
// of water records the depth behind it, so the fog pass can't tell from depth alone that water is there
layout(location = 1) out vec4 outWater;
// Stained glass draws into its own layer, laid over the finished scene at the end of the composite
// pass, so it tints the water and everything else behind it whatever order they were drawn in
layout(location = 2) out vec4 outGlass;

void main() {
    outWater = vec4(0.0);
    outGlass = vec4(0.0);
    float dist = length(playerPos);
    vec3 viewDir = playerPos / max(dist, 1e-4);
    vec3 n = normalize(worldNormal);

    if (isWater == 1) outWater = vec4(dist, 1.0, 0.0, 1.0);
    if (isWater == 1) {
        if (raisedSide == 1) {
            // The walls of water raised a block above the sea: the same color and overcast reflection as
            // the surface, as if seeing the surface's edge, but without its bubbles and raindrop rings
            // (drawn by position on the flat surface, they'd stretch into streaks down a wall)
            vec3 r = reflect(viewDir, vec3(0.0, 1.0, 0.0));
            float cosT = saturate(-viewDir.y);
            float fres = 0.02 + 0.98 * pow(1.0 - cosT, 5.0);
            float skyVis = smoothstep(0.3, 0.95, lmCoord.y);
            vec3 refl = reflectedSky(r, frameTimeCounter) * mix(0.15, 1.0, skyVis);
            vec3 body = vec3(0.022, 0.040, 0.040) * ambientSky() * mix(0.3, 1.0, lmCoord.y);
            vec3 c = mix(body, refl, fres) + vec3(1.0, 0.66, 0.36) * pow(lmCoord.x, 3.2) * 0.25 * BLOCKLIGHT_STRENGTH;
            outColor = vec4(c, mix(0.80, 0.97, fres));
        } else if (n.y > 0.5 || n.y < -0.5) {
            vec2 swellG = vec2(0.0);
            #ifdef SWELLS_ACTIVE
                if (swellAmt > 0.001) swellG = swellSlope((playerPos + cameraPosition).xz, frameTimeCounter) * swellAmt * (1.0 - swellFlat);
            #endif
            vec4 w = shadeWater(playerPos + cameraPosition, viewDir, dist, lmCoord.y, 0.0, swellG);
            if (isEyeInWater == 0) {
                // How much water lies between the surface and whatever is under it
                vec2 suv = gl_FragCoord.xy / vec2(viewWidth, viewHeight);
                float d1 = texture(depthtex1, suv).r;
                vec4 vp = gbufferProjectionInverse * vec4(vec3(suv, d1) * 2.0 - 1.0, 1.0);
                float floorDist = d1 >= 1.0 ? 1e4 : length(vp.xyz / vp.w);
                float waterDepth = max(floorDist - dist, 0.0);
                w.a = max(w.a, 1.0 - exp(-waterDepth * 0.55));
                w.a = mix(0.55, w.a, smoothstep(0.0, 1.5, waterDepth)); // clear at the shoreline

                // Shore foam: how far this spot is from the edge of the land beside it (shoreline map).
                // If the map isn't available, fall back to how deep the water is over solid ground.
                vec3 surfWorld = playerPos + cameraPosition;
                // The swells lift and drop the sea surface, but the shore is wherever it is at calm sea
                // level: look up land there, or a crest would find the dock deck and a trough nothing
                vec3 surfLook = surfWorld;
                if (swellAmt > 0.001) surfLook.y = SEA_SURFACE;
                bool useMap = false;
                #ifdef SHORE_FOAM_ENABLED
                    useMap = shoreMapReady();
                #endif
                float shallow = 1e4;
                if (useMap) {
                    #ifdef SHORE_FOAM_ENABLED
                        // Detailed map close up, coast map beyond it (the detailed map ends at 64 blocks)
                        float hd = length(surfWorld.xz - cameraPosition.xz);
                        float handoff = smoothstep(50.0, 60.0, hd);
                        float nearS = handoff < 1.0 ? min(shoreDistance(surfLook, cameraPosition), 40.0) : 40.0;
                        float farS = handoff > 0.0 ? min(shoreDistanceFar(surfLook), 40.0) : 40.0;
                        shallow = mix(nearS, farS, handoff);
                    #endif
                } else if (d1 < 1.0 && texture(colortex1, suv).g > 0.5) {
                    vec3 floorWorld = (gbufferModelViewInverse * vec4(vp.xyz / vp.w, 1.0)).xyz + cameraPosition;
                    shallow = max(surfWorld.y - floorWorld.y, 0.0);
                    shallow += max(length(floorWorld.xz - surfWorld.xz) - 4.0, 0.0) * 0.08;
                }
                vec2 foamB = shoreFoam(surfWorld.xz, shallow, dist, frameTimeCounter);
                #ifdef SHORE_FOAM_ENABLED
                    if (foamB.x > 0.001) foamB.x *= oceanShoreSmooth(surfLook);  // not rivers, ponds or puddles
                #endif
                #ifdef SWELLS_ACTIVE
                    // Whitecaps riding the swell crests
                    float crest = swellHeight(surfWorld.xz, frameTimeCounter) / (0.9 * SWELL_HEIGHT);
                    vec2 capB = swellWhitecaps(surfWorld.xz, crest, swellAmt, frameTimeCounter);
                    if (capB.x > foamB.x) foamB = capB;
                #endif
                // Foam only on the sea's own surface: on water a block above it (spilling over a ruin,
                // or the foot of a stream running into the sea) it looked like bubbles stuck to the slope
                if (raisedTop == 1) foamB = vec2(0.0);   // by its block, not its height (a trough lowers it)
                float foam = foamB.x;
                // Foam is a white, matte surface lit by the whole overcast sky, brighter than the
                // sky reflected in the water around it at any viewing angle
                vec3 foamCol = ambientSky() * 1.45 * mix(0.30, 1.0, smoothstep(0.5, 0.95, lmCoord.y))
                             + vec3(1.0, 0.66, 0.36) * pow(lmCoord.x, 3.2) * 0.3 * BLOCKLIGHT_STRENGTH;
                w.rgb = mix(w.rgb, foamCol * foamB.y, foam);
                w.a = max(w.a, foam * 0.9);
            }
            // A little block light still reflects off the surface
            w.rgb += vec3(1.0, 0.66, 0.36) * pow(lmCoord.x, 3.2) * 0.25 * BLOCKLIGHT_STRENGTH;
            outColor = w;
        } else {
            // At the edge of the loaded world the sea is cut off, and the sides of its water blocks
            // stand there like dark walls (drawn over the rain, too). Nobody can see a sea-level
            // water side out there for any other reason, so leave them out and let the far sea show
            if (isEyeInWater == 0 && playerPos.y + cameraPosition.y < SEA_SURFACE + 0.2 && dist > far * 0.6) discard;
            // On the sea itself, the sides of the top layer of water (where it meets air or a stair or
            // slab, as in ocean ruins) don't move with the swells, so they'd stand up as walls on a crest
            // and poke out of a trough. The swelling surface does their job: leave them out
            if (isEyeInWater == 0 && seaSide == 1) {
                vec3 wpos = playerPos + cameraPosition;
                if (oceanShoreSmooth(vec3(wpos.x, SEA_SURFACE, wpos.z)) > 0.3) discard;
            }
            // Waterfalls and the sides of flowing water: the same dark water as the walls just above the
            // sea, so a waterfall looks like one sheet of water all the way down, but its reflection goes
            // by the way the sheet actually faces (as if it were flat water it reflected the whole sky
            // when you looked up at it): face on you see through it to the cliff, more sky at a slant
            vec3 r = reflect(viewDir, n);
            float cosT = saturate(dot(-viewDir, n));
            // Falling water is broken and rough, not a mirror: even seen at a slant from below or at eye
            // level it reflects at most about 40%, so the cliff behind it still shows
            float fres = min(0.02 + 0.98 * pow(1.0 - cosT, 5.0), 0.40);
            float skyVis = smoothstep(0.3, 0.95, lmCoord.y);
            vec3 refl = reflectedSky(vec3(r.x, abs(r.y) + 0.05, r.z), frameTimeCounter) * mix(0.15, 1.0, skyVis);
            vec3 body = vec3(0.022, 0.040, 0.040) * ambientSky() * mix(0.3, 1.0, lmCoord.y);
            vec3 c = mix(body, refl, fres) + vec3(1.0, 0.66, 0.36) * pow(lmCoord.x, 3.2) * 0.25 * BLOCKLIGHT_STRENGTH;
            outColor = vec4(c, mix(0.50, 0.70, fres / 0.40));
        }
        return;
    }

    vec4 albedo = texture(gtexture, texCoord) * tint;
    if (albedo.a < 0.01) discard;
    vec3 lin = pow(albedo.rgb, vec3(2.2));
    vec3 col = overcastLighting(lin, n, lmCoord, false);
    col += lin * lanternLight(playerPos, n, lmCoord.x);
    if (isGlass == 1) {
        outGlass = vec4(col, albedo.a);
        outColor = vec4(0.0);       // nothing in the main image here (fully transparent)
    } else {
        outColor = vec4(col, albedo.a);
    }
}
#endif
