// Pass 2: upsample the half-resolution clouds, put them over sky and terrain,
// then add mist and valley fog
#include "/lib/settings.glsl"
#include "/lib/uniforms.glsl"
#include "/lib/common.glsl"
#include "/lib/lighting.glsl"
#include "/lib/fog.glsl"
#include "/lib/clouds.glsl"
#include "/lib/nightsky.glsl"

#ifdef VERTEX_SHADER
out vec2 uv;
void main() { uv = gl_MultiTexCoord0.xy; gl_Position = ftransform(); }
#endif

#ifdef FRAGMENT_SHADER
in vec2 uv;
uniform sampler2D colortex0;
uniform sampler2D colortex1;
uniform sampler2D colortex2;
uniform sampler2D depthtex0;
#include "/lib/reflect.glsl"
#include "/lib/water.glsl"
#include "/lib/farsea.glsl"

/* RENDERTARGETS: 0,4 */
layout(location = 0) out vec4 outColor;
// The clouds, scud and squall rain in front of the opaque world at this pixel, kept so the water
// (drawn later, over the top) can be hazed by the same rain
layout(location = 1) out vec4 outHaze;

// Clouds were computed at half resolution in the lower-left quarter of colortex2. Each sample says
// whether it came from sky or terrain (alpha 2 and up = sky), and is read exactly, not blended
vec4 cloudTexel(vec2 screenUV, out bool fromSky) {
    ivec2 halfRes = ivec2(vec2(viewWidth, viewHeight) * 0.5);
    ivec2 p = clamp(ivec2(screenUV * vec2(halfRes)), ivec2(0), halfRes - 1);
    vec4 c = texelFetch(colortex2, p, 0);
    fromSky = c.a < 0.0;
    if (fromSky) c.a = -c.a - 0.0005;
    return c;
}

// Smooth upscaling that keeps sky and land apart: blends the four nearest samples (like ordinary
// smooth scaling), using only the ones of the same kind, then softens over a few more of them
uniform sampler2D colortex3;
float sqPixDist = 0.0;   // this pixel's own distance (land), for depth-aware upscaling
vec4 bilinearSameKind(vec2 uv, bool isSky, out float w) {
    vec2 halfRes = vec2(viewWidth, viewHeight) * 0.5;
    vec2 p = uv * halfRes - 0.5;
    vec2 f = fract(p);
    vec2 p0 = floor(p);
    vec4 sum = vec4(0.0); w = 0.0;
    for (int i = 0; i < 4; i++) {
        vec2 o = vec2(i & 1, i >> 1);
        bool kind;
        vec4 c = cloudTexel((p0 + o + 0.5) / halfRes, kind);
        if (kind != isSky) continue;
        float wi = (o.x > 0.5 ? f.x : 1.0 - f.x) * (o.y > 0.5 ? f.y : 1.0 - f.y) + 1e-4;
        // On land, only samples taken at about this pixel's own distance: mixing in ones from the land
        // far behind a block's edge (or from the block in front) smeared rain across the edge
        if (!isSky) {
            ivec2 hp = clamp(ivec2(p0 + o), ivec2(0), ivec2(halfRes) - 1);
            float sd = texelFetch(colortex3, hp, 0).r;
            wi *= exp(-abs(sd - sqPixDist) / (0.04 * sqPixDist + 0.5)) + 1e-6;
        }
        sum += c * wi; w += wi;
    }
    return w > 0.0 ? sum / w : sum;
}

vec4 smoothClouds(vec2 uv, bool isSky, float radiusPx) {
    vec2 px = vec2(1.0 / viewWidth, 1.0 / viewHeight);
    float w0;
    vec4 c = bilinearSameKind(uv, isSky, w0);
    vec4 sum = w0 > 0.0 ? c * 2.0 : vec4(0.0); float wsum = w0 > 0.0 ? 2.0 : 0.0;
    for (int i = 0; i < 4; i++) {
        float fi = float(i) + 0.5;
        float r = sqrt(fi / 4.0) * radiusPx;
        float a = fi * 2.39996;
        float wi;
        vec4 sc = bilinearSameKind(uv + vec2(cos(a), sin(a)) * r * px, isSky, wi);
        if (wi <= 0.0) continue;
        float w = exp(-r * r / (radiusPx * radiusPx * 0.6));
        sum += sc * w; wsum += w;
    }
    // Nothing of the same kind nearby: no clouds in front of it
    if (wsum <= 0.0) return vec4(0.0, 0.0, 0.0, 1.0);
    return sum / wsum;
}

layout(r32f) uniform image2D fogState;
uniform float frameTime;
float fogMatchState() {
    float prev = imageLoad(fogState, ivec2(0)).r;
    if (prev <= 0.0) prev = -1.0;                    // not measured yet
    if (all(lessThan(gl_FragCoord.xy, vec2(1.0)))) {
        float rSum = 0.0, rN = 0.0;
        bool fromSkyG;
        for (int gy = 0; gy < 3; gy++) {
            for (int gx = 0; gx < 5; gx++) {
                vec2 guv = vec2(0.1 + 0.2 * float(gx), 0.55 + 0.17 * float(gy));
                vec4 gc = cloudTexel(guv, fromSkyG);
                if (!fromSkyG) continue;
                vec4 gvp = gbufferProjectionInverse * vec4(vec3(guv, 1.0) * 2.0 - 1.0, 1.0);
                vec3 gdir = normalize(mat3(gbufferModelViewInverse) * (gvp.xyz / gvp.w));
                vec3 gClear = skyGradient(gdir);
                rSum += clamp(luma(gClear * gc.a + gc.rgb) / max(luma(gClear), 1e-4), 0.3, 1.0);
                rN += 1.0;
            }
        }
        float next = prev;
        if (rN >= 3.0) {                             // enough open sky in view to trust a reading
            float target = rSum / rN;
            next = prev < 0.0 ? target : mix(prev, target, 1.0 - exp(-frameTime * 1.5));
        }
        imageStore(fogState, ivec2(0), vec4(max(next, 0.0), 0.0, 0.0, 0.0));
        return next < 0.0 ? 1.0 : next;
    }
    return prev < 0.0 ? 1.0 : prev;
}

void main() {
    vec3 color = texture(colortex0, uv).rgb;
    float depth = texture(depthtex0, uv).r;
    vec4 vp = gbufferProjectionInverse * vec4(vec3(uv, depth) * 2.0 - 1.0, 1.0);
    vec3 playerPos = mat3(gbufferModelViewInverse) * (vp.xyz / vp.w);
    float dist = length(playerPos);
    vec3 dir = playerPos / max(dist, 1e-4);
    float dither = ign(gl_FragCoord.xy);
    vec3 origin = cameraPosition;
    bool isSky = texture(colortex1, uv).b < 0.5;

    // Smoothing grows toward the horizon, where distant clouds have no fine detail anyway
    float graze = 1.0 - smoothstep(0.03, 0.40, abs(dir.y));
    float radius = mix(2.6, 5.5, graze) * (viewHeight / 1080.0);
    sqPixDist = dist;
    // Land gets only a light softening (with the depth-aware weights, block edges stay crisp)
    vec4 cl = smoothClouds(uv, isSky, isSky ? radius : radius * 0.35);

    if (isEyeInWater == 1) {
        if (isSky) color = skyGradient(dir) * 0.6;
        color = applyWaterFog(color, isSky ? far : dist);
    } else if (isSky) {
        vec3 skyBase = skyGradient(dir);
        // The sun itself on a clear day (the clouds in front still hide it)
        if (dir.y > -0.01) skyBase += sunDisk(dir);
        skyBase += nightSky(dir, dither);   // stars, the Milky Way, the aurora (clear nights only)
        if (dir.y < 0.0) {
            // The strip of sky between eye level and the sea's horizon (seen from up high) is distant
            // haze under the cloud deck: as dark as the clouds make it, not the bright clear-sky haze.
            // Only the sky behind is darkened: rain and scud in front of it stay as they are
            fogSkyMatch = fogMatchState();
            skyBase *= mix(1.0, fogSkyMatch, smoothstep(0.0, 0.01, -dir.y));
        }
        color = skyBase * cl.a + cl.rgb;
        color = applyAirFog(color, origin, dir, 420.0, 1.0, dither, true);
        // Below the horizon past the edge of the world: the sea carries on (over the ocean)
        {
            float below = seaBelow(origin, dir);
            if (below > 0.0) {
                color = mix(color, farSeaSeen(origin, dir, dither, cl.a) * cl.a + cl.rgb, below);
            }
        }
        // Past the edge of the loaded world: the explored land carries on as hazy hills (Puget Drizzle)
        {
            float tL = farLandHit(origin, dir, farLandStart(dir));
            if (tL > 0.0) {
                fogSkyMatch = fogMatchState();
                color = farLandSeen(origin, dir, tL, dither, cl.a) * cl.a + cl.rgb;
            }
        }
    } else {
        vec4 gdata = texture(colortex1, uv);
        float skyLm = gdata.r;
        if (gdata.a > 0.75) {                       // blocks only, not mobs or items
            // How open to the rain this spot is, from the sky light that reaches it (stored as level / 15).
            // Sky light drops one level per block in under a roof (and under leaves), and smooth lighting
            // blends it across each block: 14.5 right at the drip line, 14.25 half a block in.
            // toneOpen: the damp tone, fading gently over about a block and a half (so ground under
            //           trees still looks damp)
            // rainOpen: puddles and their rings, reaching only half a block in under an eave
            float toneOpen = smoothstep(12.5 / 15.0, 14.5 / 15.0, skyLm);
            float rainOpen = smoothstep(14.25 / 15.0, 14.5 / 15.0, skyLm);
            #ifdef REFLECT_PATCHES
                // Walls catch wind-blown rain: a block sticking out above, or a shallow eave, drops the
                // sky light on the wall below by a level, but the wall still gets wet. Vertical faces
                // stay damp until about a block and a half under cover.
                if (skyLm > 12.5 / 15.0 && skyLm < 14.5 / 15.0) {
                    vec3 nW = mat3(gbufferModelViewInverse) * viewNormalAt(uv, vp.xyz / vp.w);
                    float wall = 1.0 - smoothstep(0.3, 0.6, abs(nW.y));
                    toneOpen = max(toneOpen, wall * smoothstep(13.0 / 15.0, 14.0 / 15.0, skyLm));
                }
            #endif
            #ifdef SHORE_FOAM_ENABLED
                // Glass overhead keeps the rain off too, fading over about a block at its edge
                if (skyLm > 12.5 / 15.0) {
                    vec3 surfWorld = (gbufferModelViewInverse * vec4(vp.xyz / vp.w, 1.0)).xyz + cameraPosition - dir * 0.02;
                    vec2 gn = glassNear(surfWorld);
                    if (gn.y < 8.0) {
                        // Wet reaches half a block in under the edge of the glass, then fades
                        float g = 1.0 - smoothstep(0.5, 1.0, gn.x);
                        // Sky light shines straight through glass, so around a skylight the floor reads as
                        // nearly open sky. Within two blocks of glass overhead, only truly open sky counts
                        // as wet: no damp ring indoors around a skylight, while open ground next to a glass
                        // roof (full sky light) stays wet.
                        float strict = smoothstep(14.75 / 15.0, 14.95 / 15.0, skyLm);
                        float w = 1.0 - smoothstep(1.5, 2.0, gn.y);
                        toneOpen = mix(toneOpen, strict, w) * g;
                        rainOpen = mix(rainOpen, strict, w) * g;
                    }
                }
            #endif
            color = weatheredToneOpen(color, toneOpen);
            #ifdef WET_SURFACES
            #ifdef REFLECT_PATCHES
                if (gdata.g > 0.9) color = applyReflectPatches(color, uv, rainOpen, dither);
            #endif
            #endif
        }
        // Distant land fades into the sky as it really looks (clouds and storms included), not the
        // clear sky: find the nearest sky straight up the screen and read its cloud-darkened color
        vec3 clearSky = skyGradient(vec3(dir.x, max(dir.y, 0.0) * 0.5, dir.z));
        // How much the clouds have darkened the sky: measured from a fixed spread of sky samples by one
        // pixel only, eased over about a second and kept as it was while trees hide the sky, so the fog
        // and horizon don't flash as leaves pass in front of the samples (read by every pixel)
        fogSkyMatch = fogMatchState();
        vec3 realSky = clearSky * fogSkyMatch;
        // (The edge used to fade into the sky found straight up the screen from each pixel. Every column
        // found it at a different height behind trees and hills, and the sky changes fast just above the
        // horizon, so the fog showed vertical gray streaks. Now it fades into one smooth sky color.)
        // The squall's shadow sweeping across the land
        color *= squallGloom(cameraPosition.xz + dir.xz * dist);
        float eyeSky = float(eyeBrightnessSmooth.y) / 240.0;
        // Inside a building (no sky light where you stand or on what you're looking at), the outdoor
        // fog and the squall's rain stay outside; looking out a window, or in through a door from
        // outside, the weather between is still there
        fogOutdoors = min(smoothstep(0.15, 0.6, max(skyLm, eyeSky)), indoorsNear(dist));
        color = applyAirFog(color, origin, dir, dist, smoothstep(0.2, 0.9, max(skyLm, eyeSky * 0.5)), dither, false);
        // Only the last stretch before the world ends fades into the sky (a long fade left trees near the
        // edge half see-through, like ghosts); the fog already turns far land into dark shapes
        float edgeFade = smoothstep(far * 0.88, far * 0.99, dist);
        if (edgeFade > 0.0) {
            // The edge of the world fades into the far land carrying on behind it, if it's been explored;
            // otherwise, over the ocean, into the far sea instead of the pale sky
            float tL = farLandHit(origin, dir, dist);
            if (tL > 0.0) realSky = farLandSeen(origin, dir, tL, dither, cl.a);
            else {
                float o = seaBelow(origin, dir);
                if (o > 0.0) realSky = mix(realSky, farSeaSeen(origin, dir, dither, cl.a), o);
            }
        }
        color = mix(color, realSky, edgeFade);
        // Clouds, scud, rain curtains and squall shafts in front of the terrain, laid over the fog so
        // a squall's rain really swallows the land behind it (the cloud pass stops each ray at the
        // terrain, so only what's in front shows)
        color = mix(color, color * cl.a + cl.rgb, fogOutdoors);
        // At the edge of the loaded world the sea's surface stops, and the cut-off sides of the seabed
        // stand up bare against the sky. Anything below sea level out near the edge is really under the
        // sea: show the sea carrying on there. (Where the water's surface does exist, it's drawn over
        // this anyway; and the rain is drawn after, on top.)
        if (cameraPosition.y > SEA_SURFACE + 0.5 && origin.y + playerPos.y < SEA_SURFACE - 0.1 && dir.y < 0.0) {
            float tSea = (SEA_SURFACE - origin.y) / dir.y;        // where the ray crosses sea level
            float w = smoothstep(far * 0.70, far * 0.82, tSea);
            if (w > 0.0) w *= oceanTowardEdge(dir);
            if (w > 0.0) color = mix(color, farSeaSeen(origin, dir, dither, cl.a) * cl.a + cl.rgb, w);
        }
    }

    #if DBG_RAIN_FULL_RES == 1
        // Troubleshooting: the squall rain wall drawn here per pixel instead of in the half-res cloud pass
        if (isEyeInWater != 1) {
            float mD = isSky ? (dir.y < -0.002 ? max(cameraPosition.y - 63.0, 1.0) / -dir.y : 1e6) : dist;
            vec4 sh = squallShafts(cameraPosition, dir, mD, dither);
            color = color * sh.a + sh.rgb;
        }
    #endif
    float blind = max(blindness, darknessFactor);
    if (blind > 0.0 && !isSky) color *= mix(1.0, exp(-dist * 0.25), blind);
    if (blind > 0.0 && isSky) color *= 1.0 - blind;

    outColor = vec4(color, 1.0);
    outHaze = cl;      // also where only sky is behind (water at the world's edge with no seabed drawn)
}
#endif
