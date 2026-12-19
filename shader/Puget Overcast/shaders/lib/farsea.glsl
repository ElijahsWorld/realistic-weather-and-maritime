#ifdef FRAGMENT_SHADER
#include "/lib/farland.glsl"
// ---- The sea beyond the edge of the world ------------------------------------------------
// From up high (a lighthouse, a cliff), the ocean stops where the loaded chunks end, and the gap
// down to the horizon used to show the pale sky. Instead, below the horizon over the ocean, draw the
// sea carrying on to the horizon: a flat, overcast-reflecting sea with the same fog as the real water,
// and fade the edge of the world into it, so neither the edge nor the chunk steps show.
#ifndef OCEAN_SAMPLER_DECLARED
uniform sampler2D oceanSampler;
#endif
// How much the world is ocean out toward the edge in this direction (from the ocean map), 0 to 1
float oceanTowardEdge(vec3 dir) {
    vec2 h = dir.xz / max(length(dir.xz), 1e-4);
    ivec2 camCell = coastCell(ivec2(floor(cameraPosition.xz)));
    float acc = 0.0;
    for (int k = 0; k < 3; k++) {
        float d = min(far, 250.0) * (0.70 + 0.12 * float(k));
        vec2 p = (cameraPosition.xz + h * d) / 4.0 - 0.5;
        ivec2 c0 = ivec2(floor(p));
        vec2 f = p - vec2(c0);
        float v[4];
        for (int i = 0; i < 4; i++) {
            ivec2 idx = c0 + ivec2(i & 1, i >> 1) - camCell + 64;
            v[i] = (any(lessThan(idx, ivec2(0))) || any(greaterThanEqual(idx, ivec2(128))))
                 ? 1.0 : texelFetch(oceanSampler, idx, 0).r;
        }
        acc += mix(mix(v[0], v[1], f.x), mix(v[2], v[3], f.x), f.y);
    }
    return acc / 3.0;
}
// The world past the loaded chunks carries on flat all the way to eye level, sea or land, and simply
// fades into the haze with distance. (A curved sea left a pale ring of sky between its horizon and eye
// level that grew the higher you flew.)
// Distance along dir to the sea-level plane, or -1 if dir doesn't go down
float seaHit(vec3 origin, vec3 dir) {
    if (dir.y >= 0.0) return -1.0;
    return max(origin.y - SEA_SURFACE, 0.5) / -dir.y;
}
// How much of this direction is the far world (sea or land): everything below eye level
float seaBelow(vec3 origin, vec3 dir) {
    if (dir.y >= 0.0 || origin.y <= SEA_SURFACE + 0.5) return 0.0;
    return smoothstep(0.0, 0.003, -dir.y);
}
// The fogged far world seen in direction dir (only where seaBelow > 0): sea where the map is ocean
// that way, dark wet land elsewhere
vec3 farSea(vec3 origin, vec3 dir, float dither) {
    float t = min(seaHit(origin, dir), 1e6);
    if (t < 0.0) t = 1e6;
    // Distant waves tilt the surface a little, so it mirrors sky a bit above the horizon (and the
    // reflection is mottled by the cloud pattern, here averaged out)
    vec3 r = normalize(vec3(dir.x, max(-dir.y, 0.0) + 0.07, dir.z));
    float fres = 0.02 + 0.98 * pow(1.0 - saturate(-dir.y + 0.07), 5.0);
    vec3 body = vec3(0.022, 0.040, 0.040) * ambientSky();
    vec3 sea = mix(body, skyGradient(r) * 0.71, fres);
    // Wet land far off still mirrors some of the gray sky, so it's only a little darker and greener than
    // the sea, and how much is sea is blended over a wide arc (judged direction by direction, the coast
    // and islands near the edge of the map made fixed wedges of sea and land: gray streaks on the horizon)
    vec3 land = mix(body, skyGradient(r) * 0.71, fres * 0.75) * vec3(0.85, 0.92, 0.82);
    vec2 h0 = dir.xz / max(length(dir.xz), 1e-4);
    float ocean = 0.0;
    for (int k = -3; k <= 3; k++) {
        float an = float(k) * 0.17;                      // about 10 degrees apart, 60 degrees in all
        vec2 hk = vec2(h0.x * cos(an) - h0.y * sin(an), h0.x * sin(an) + h0.y * cos(an));
        ocean += oceanTowardEdge(vec3(hk.x, 0.0, hk.y));
    }
    vec3 ground = mix(land, sea, smoothstep(0.0, 1.0, ocean / 7.0));
    return applyAirFog(ground, origin, dir, t, 1.0, dither, false);
}
// The far sea as seen through whatever rain is in front of it. hazeT is how much light gets through
// that rain (1 = none in the way). In heavy rain the distant sea and sky run together into one gray
// with no horizon, so the sea fades toward the haze-dark sky the thicker the rain gets.
vec3 farSeaSeen(vec3 origin, vec3 dir, float dither, float hazeT) {
    vec3 sea = farSea(origin, dir, dither);
    vec3 strip = skyGradient(dir) * mix(1.0, fogSkyMatch, smoothstep(0.0, 0.01, -dir.y));
    // (1 - T squared, not a square root: the root blew the faint grain of the half-res scud, where hazeT
    // sits just under 1, up into white static over the whole far sea)
    float merge = 1.0 - saturate(hazeT) * saturate(hazeT);
    return mix(sea, strip, merge);
}
// The far land (see lib/farland.glsl) as it looks at distance t: overcast-lit ground or sea, under the
// squall's shadow and the air's fog, fading into the hazy sky with distance (the 4 km haze thickens
// in rain). Needs fogSkyMatch set.
vec3 farLandColor(vec3 origin, vec3 dir, float t, float dither) {
    vec3 p = origin + dir * t;
    vec3 albedo, n;
    float water;
    farLandSurface(p.xz, albedo, n, water);
    // Gray by default: far off, the land reads as shades of slate in the haze (Far Land Color brings
    // its own colors back)
    albedo = mix(vec3(luma(albedo)), albedo, FAR_LAND_COLOR);
    vec3 lin = pow(albedo, vec3(2.2));
    // Like the near land outdoors: lit by the whole sky, brighter facing up, weathered darker
    vec3 land = lin * (ambientSky() * (0.60 + 0.40 * n.y) + vec3(0.010, 0.011, 0.013)
                     + sunLight() * max(dot(n, sunDirWorld()), 0.0)) * (1.0 - EXPOSED_DARKEN);
    // Like the far sea: dark water mirroring the gray sky at a low angle
    vec3 r = normalize(vec3(dir.x, max(-dir.y, 0.0) + 0.07, dir.z));
    float fres = 0.02 + 0.98 * pow(1.0 - saturate(-dir.y + 0.07), 5.0);
    vec3 sea = mix(vec3(0.022, 0.040, 0.040) * ambientSky(), skyGradient(r) * 0.71, fres);
    vec3 c = mix(land, sea, water);
    c *= squallGloom(p.xz);
    c = applyAirFog(c, origin, dir, t, 1.0, dither, false);
    float hd = length(dir.xz) * t;
    // Clear days see much farther
    float hazeDist = float(FAR_LAND_HAZE) * (1.0 + 1.5 * clearSky()) / ((1.0 + 2.0 * fogRain) * (1.0 + 3.0 * pugetFog));
    // Already a little hazy where it starts (so its rough shapes never show crisp), then thickening
    float haze = 1.0 - (1.0 - 0.30) * exp(-max(hd - far * 0.85, 0.0) / hazeDist);
    haze = max(haze, smoothstep(FL_RANGE * 0.80, FL_RANGE, hd));      // the map's edge melts away
    vec3 hz = skyGradient(vec3(dir.x, max(dir.y, 0.0) * 0.5, dir.z)) * fogSkyMatch;
    return mix(c, hz, haze);
}
// The far land seen through whatever rain is in front of it (hazeT: light getting through it), merging
// into the haze-dark sky in heavy rain like the far sea does
vec3 farLandSeen(vec3 origin, vec3 dir, float t, float dither, float hazeT) {
    vec3 c = farLandColor(origin, dir, t, dither);
    vec3 strip = skyGradient(vec3(dir.x, max(dir.y, 0.0) * 0.5, dir.z)) * fogSkyMatch;
    return mix(c, strip, 1.0 - saturate(hazeT) * saturate(hazeT));
}
#endif
