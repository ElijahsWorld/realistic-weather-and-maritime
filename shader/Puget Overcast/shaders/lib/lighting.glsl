// Overcast lighting: no direct sun, just soft light from the whole sky dome,
// brighter on surfaces facing up, plus warm block light.

vec2 normalizeLightmap(vec2 lm) {
    return saturate((lm - 0.03125) / 0.9375);
}

vec3 overcastLighting(vec3 albedo, vec3 nWorld, vec2 lm, bool foliage) {
    float sky = lm.y * lm.y;
    float facing = foliage ? 0.86 : 0.60 + 0.40 * nWorld.y;
    vec3 skyLight = ambientSky() * sky * facing;

    float b = lm.x;
    vec3 block = vec3(1.0, 0.66, 0.36) * (pow(b, 3.2) * 1.5 + pow(b, 1.4) * 0.06) * BLOCKLIGHT_STRENGTH;

    vec3 minLight = vec3(0.010, 0.011, 0.013);
    return albedo * (skyLight + block + minLight);
}

// ---- A lantern in your hand (Puget Drizzle) -------------------------------------------------------
uniform float pugetLanternX, pugetLanternY, pugetLanternZ;   // where its flame is, from the camera
uniform float pugetLantern;                                  // 0 none, about 1 lit (with its flicker)
uniform float pugetLanternSoul;                              // 1 for a soul lantern's blue flame
// The light it throws on a surface at p (from the camera) facing n, on top of the block light already
// there (so it doesn't double up next to torches). Reaches about as far as a placed lantern's light.
vec3 lanternLight(vec3 p, vec3 n, float blockLm) {
    if (pugetLantern <= 0.001) return vec3(0.0);
    vec3 d = vec3(pugetLanternX, pugetLanternY, pugetLanternZ) - p;
    float dist = length(d);
    float b = saturate(1.0 - dist / 15.0) * pugetLantern;
    if (b <= 0.0) return vec3(0.0);
    float facing = 0.35 + 0.65 * saturate(dot(n, d / max(dist, 1e-3)));
    vec3 tint = mix(vec3(1.0, 0.66, 0.36), vec3(0.40, 0.78, 1.0), pugetLanternSoul);
    float have = pow(blockLm, 3.2) * 1.5 + pow(blockLm, 1.4) * 0.06;
    float want = (pow(b, 3.2) * 1.5 + pow(b, 1.4) * 0.06) * facing;
    return tint * max(want - have, 0.0) * BLOCKLIGHT_STRENGTH;
}

// ---- Weathered, damp tone for blocks open to the sky ------------------------------
// Applied to the finished colour of sky-exposed blocks (deferred pass, before fog).
// Always: EXPOSED_DARKEN darker and EXPOSED_SATURATION richer. In rain the ground soaks:
// up to 25% darker again and 15% richer at full wetness (scaled by WET_STRENGTH).
vec3 weatheredToneOpen(vec3 color, float open);
vec3 weatheredTone(vec3 color, float skyLm) {
    return weatheredToneOpen(color, smoothstep(12.5 / 15.0, 14.5 / 15.0, skyLm));
}
// open: 0 sheltered, 1 fully outdoors
vec3 weatheredToneOpen(vec3 color, float open) {    if (open <= 0.0) return color;
    float darken = EXPOSED_DARKEN;
    float sat = EXPOSED_SATURATION;
    #ifdef WET_SURFACES
        float wet = saturate(groundWetness() * 0.5 * WET_STRENGTH);
        darken = 1.0 - (1.0 - darken) * (1.0 - 0.25 * wet);
        sat += 0.15 * wet;
    #endif
    float l = dot(color, vec3(0.2126, 0.7152, 0.0722));
    vec3 c = max(mix(vec3(l), color, sat), 0.0) * (1.0 - darken);
    return mix(color, c, open);
}
