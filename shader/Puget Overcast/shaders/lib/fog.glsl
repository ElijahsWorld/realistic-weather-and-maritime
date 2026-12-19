// Mist, drizzle haze and valley radiation fog.
#include "/lib/squall.glsl"

float valleyFogDensity(vec3 wp, float t) {
    float level = float(VALLEY_FOG_LEVEL);
    float above = max(wp.y - level, 0.0);
    float d = exp(-above / 7.0);
    // Slow drifting wisps pushed by the breeze
    vec2 drift = wp.xz * 0.018 - WIND_DIR * t * 0.06;
    d *= 0.45 + 1.1 * fbm2(drift + wp.y * 0.03, 3);
    return d;
}

// Fog colour from the horizon sky, shaded by FOG_COLOR: below 1 a darker slate gray,
// above 1 brighter and whiter (its faint blue tint fades out as it brightens)
// How much darker the real (cloudy) sky is than the clear sky the fog colors come from. The final
// pass measures it for distant terrain so faded land never comes out brighter than the sky behind it.
float fogSkyMatch = 1.0;

vec3 fogTone(vec3 hz) {
    float l = dot(hz, vec3(0.2126, 0.7152, 0.0722));
    vec3 c = mix(hz, vec3(l), saturate((FOG_COLOR - 1.0) * 1.5));
    return c * FOG_COLOR;
}

// Returns fogged color. skyLight gates valley fog so caves stay clear.
// How outdoors this pixel is (1 outside, 0 deep inside a building). Indoors, the rain's haze, the
// squall's downpour, the marine layer and the morning fog stay outside: only the faint everyday
// mist is left. Set by the caller from sky light; 1 unless set.
float fogOutdoors = 1.0;
// Puget Drizzle's region: how much of the everyday mist and rain haze (Day) and of the morning fog
// (Morning) to take away. 0 keeps it all (and without the mod); deserts take it all away.
uniform float pugetFogCutDay, pugetFogCutMorning;
uniform float pugetRoof;   // Puget Drizzle: 1 when there's a roof over you (glass counts), 0 in the open
// Under a roof, what's close by (your room) is indoors even when sky light comes in through glass;
// farther out (through the windows) the weather starts again
float indoorsNear(float dist) { return 1.0 - pugetRoof * (1.0 - smoothstep(16.0, 40.0, dist)); }

vec3 applyAirFog(vec3 color, vec3 rayOrigin, vec3 dir, float dist, float skyLight, float dither, bool isSky) {
    // Drizzle haze thickens and clears gradually (fogRain is the rain slowed right down), but a squall's
    // closes in the moment you pass its edge, right where its wall of rain stands
    float pourHere = DBG_SQUALL_FOG == 1 ? squallPour(rayOrigin.xz) : 0.0;
    float rain = max(fogRain, pourHere);
    float t = frameTimeCounter;
    vec3 hz = horizonColor();

    // Always-present maritime mist, thicker in drizzle and in the morning
    // A marine layer morning (Puget Drizzle's California Coast) counts as full morning fog all day while it lasts
    float morning = max(valleyFogTime(), pugetFog);
    float fogDayK = 1.0 - saturate(pugetFogCutDay), fogMornK = 1.0 - saturate(pugetFogCutMorning);
    // (Desert air keeps a trace of distance haze, so far hills still sit back, but no fog)
    float mistDens = MIST_DENSITY * (0.0011 * mix(0.25, 1.0, fogDayK) + (0.0075 * rain * fogDayK + 0.0006 * morning * fogMornK) * fogOutdoors);
    // Inside a squall the downpour is its own fog, whatever the Mist setting (which can be 0): you see
    // about 70 to 100 blocks, and the sky is gone
    mistDens += 0.011 * pourHere * clamp(SQUALL_DRAMA, 0.5, 2.0) * fogOutdoors;
    // The sky is far beyond the mist, except inside a squall: there the downpour hides it too, as if
    // the sky were a few hundred blocks off through the rain
    // The marine layer is a fog of its own too: a few hundred blocks of gray, the sky hidden in it
    mistDens += 0.0060 * pugetFog * fogOutdoors * fogMornK;
    float mistDist = isSky ? 420.0 * max(pourHere, pugetFog) : dist;
    float mist = 1.0 - exp(-mistDist * mistDens);
    // Things partway into the fog go dark and shadowy first, then fade out into it completely
    float silhouette = mix(0.72, 1.0, mist * mist);
    color = mix(color, (fogTone(hz) + horizonGold(dir, 1.0) * 0.4) * silhouette * (isSky ? mix(1.0, fogSkyMatch, pourHere) : fogSkyMatch), mist);

    // Valley fog: short volumetric march near the camera
    // Like the real Pacific Northwest: valley fog only forms in still or lightly drizzling air,
    // and is gone once rain passes about 20%
    float drizzleOnly = 1.0 - smoothstep(0.16, 0.22, rain);
    float vf = max(VALLEY_FOG * drizzleOnly, 3.0 * pugetFog) * skyLight * fogOutdoors * fogMornK;
    if (vf * morning > 0.001) {
        float len = min(dist, 420.0);
        const int N = 8;
        float ds = len / float(N);
        float od = 0.0;
        for (int i = 0; i < N; i++) {
            vec3 p = rayOrigin + dir * (ds * (float(i) + 0.5 + (dither - 0.5) * 0.6));
            od += valleyFogDensity(p, t) * ds;
        }
        // Morning fog at full thickness; by midday only the 'Afternoon fog left' share of it still
        // hides anything, however thick the morning fog was
        float fogA = (1.0 - exp(-od * 0.0075 * vf)) * morning;
        // Toward a low sun the fog glows faintly gold, lit from under the far edge of the deck
        vec3 fogCol = (fogTone(hz) * mix(1.02, 0.9, rain) + horizonGold(dir, 1.0) * 0.55) * (isSky ? 1.0 : fogSkyMatch);
        // Land and buildings in the fog read as dark shapes before they vanish (not the sky)
        float silhouetteV = isSky ? 1.0 : mix(0.72, 1.0, fogA * fogA);
        color = mix(color, fogCol * silhouetteV, fogA);
    }
    return color;
}

vec3 applyWaterFog(vec3 color, float dist) {
    vec3 deep = vec3(0.012, 0.030, 0.032) * ambientSky() * 1.6;
    float a = 1.0 - exp(-dist * 0.085);
    return mix(color, deep, a);
}

// Fade terrain at the render distance edge into the horizon sky
vec3 applyBorderFog(vec3 color, vec3 dir, float dist) {
    float edge = smoothstep(far * 0.72, far * 0.98, dist);
    return mix(color, skyGradient(vec3(dir.x, max(dir.y, 0.0) * 0.5, dir.z)), edge);
}
