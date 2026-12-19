// Wind-driven, choppy water like the Sound on a cold breezy day.

// Rough chop built from layered noise, slightly stretched across the wind so it reads
// as wind-driven, but with no wave trains that could line up into stripes.
// fp: size of one pixel on the water surface, in blocks (used to fade detail that would alias)
float waveHeight(vec2 xz, float t, float gust, float fp) {
    vec2 along = WIND_DIR, across = vec2(-WIND_DIR.y, WIND_DIR.x);
    vec2 p = vec2(dot(xz, along), dot(xz, across) * 0.62);
    float h = 0.0, amp = 0.5, freq = 0.42, total = 0.0;
    float ang = 0.0;
    for (int i = 0; i < 6; i++) {
        float c = cos(ang), s = sin(ang);
        vec2 q = mat2(c, s, -s, c) * p * freq;
        // Bigger chop drifts slower than small ripples
        q.x -= t * 1.35 * sqrt(freq);
        float n = noise2(q + float(i) * 13.7);
        float detailFade = 1.0 - smoothstep(0.22 / freq, 0.75 / freq, fp);
        float g = i < 2 ? 1.0 : gust;
        h += amp * n * detailFade * g;
        total += amp;
        amp *= 0.53; freq *= 1.97; ang += (i % 2 == 0) ? 0.55 : -0.85;
    }
    return h / total;
}

vec3 waveNormal(vec2 xz, float t, float strength, float gust, float fp) {
    const float e = 0.06;
    float h0 = waveHeight(xz, t, gust, fp);
    float hx = waveHeight(xz + vec2(e, 0.0), t, gust, fp);
    float hz = waveHeight(xz + vec2(0.0, e), t, gust, fp);
    vec2 g = vec2(hx - h0, hz - h0) / e;
    return normalize(vec3(-g.x * strength, 1.0, -g.y * strength));
}

// Cheap reflection of the overcast: gradient plus soft cloud mottling
vec3 reflectedSky(vec3 r, float t) {
    r.y = max(r.y, 0.03);
    vec3 c = skyGradient(r);
    vec2 uv = r.xz / (r.y + 0.12) * 1.4 - WIND_DIR * t * 0.004 * CLOUD_SPEED;
    float m = fbm2(uv, 3);
    // On a clear day the sky is blue right across, with only the odd cloud in it, and the sun glitters
    float mottle = mix(mix(0.50, 0.92, smoothstep(0.25, 0.75, m)), 0.95, clearSky());
    float sm = max(dot(normalize(r), sunDirWorld()), 0.0);
    return c * mottle + sunLight() * (pow(sm, 900.0) * 6.0 + pow(sm, 90.0) * 0.25);
}

// worldPos: absolute position, viewDir: normalized camera-to-surface direction
vec4 shadeWater(vec3 worldPos, vec3 viewDir, float dist, float skyLm, float dither, vec2 swellG) {
    float t = frameTimeCounter;
    float gust = windGust(t) * (0.6 + 0.4 * WIND_STRENGTH) * (1.0 + 0.35 * rainAmount());
    // Pixel footprint grows with distance and gets stretched at grazing angles
    float fp = dist * 0.0016 / max(abs(viewDir.y), 0.06);
    float strength = WATER_ROUGHNESS * 1.6 * gust / (1.0 + dist * 0.006);
    vec3 n = waveNormal(worldPos.xz, t, strength, gust, fp);
    n = normalize(n + vec3(-swellG.x, 0.0, -swellG.y));      // ocean swells (0 away from open water)
    // Raindrop rings only where the water is open to the sky, stopping at the drip line of a roof
    // (sky light, stored as level / 15, is 14.5 right at the drip line and 15 out in the open)
    float openSky = smoothstep(14.4 / 15.0, 14.6 / 15.0, skyLm);
    vec3 rings = rainRings(worldPos.xz, t, rainStrength * (1.0 - snowyHere()) * openSky, fp * 1.5);
    n = normalize(n + vec3(rings.x, 0.0, rings.y) * 1.3);
    if (viewDir.y > 0.0) n.y = -n.y; // seen from underwater

    vec3 r = reflect(viewDir, n);
    float cosT = saturate(dot(-viewDir, n));
    float fres = 0.02 + 0.98 * pow(1.0 - cosT, 5.0);

    float skyVis = smoothstep(0.3, 0.95, skyLm);
    vec3 refl = reflectedSky(r, t) * mix(0.15, 1.0, skyVis);
    vec3 body = vec3(0.022, 0.040, 0.040) * ambientSky() * mix(0.3, 1.0, skyLm);
    vec3 c = mix(body, refl, fres);
    c += reflectedSky(vec3(viewDir.x, 0.4, viewDir.z), t) * rings.z * 0.12 * skyVis; // faint light on ring crests

    // Whitecaps on crests when the wind is up
    float crest = waveHeight(worldPos.xz, t, gust, fp * 0.5);
    float foam = smoothstep(0.66, 0.80, crest) * smoothstep(0.35, 0.8, noise2(worldPos.xz * 0.7 - WIND_DIR * t * 0.9));
    foam *= WHITECAPS * saturate(gust - 0.35) * 1.3 / (1.0 + dist * 0.01);
    c = mix(c, ambientSky() * skyLm * 0.62, saturate(foam));

    float alpha = mix(0.80, 0.97, fres);
    alpha = max(alpha, saturate(foam));
    return vec4(c, alpha);
}

#ifdef SHORE_FOAM_ENABLED
uniform usampler3D shoreSampler;
bool shoreSolid(ivec3 worldBlock, ivec3 camBlock) {
    ivec3 idx = worldBlock - shoreAnchor(camBlock) + SHORE_VOXEL_HALF;
    if (any(lessThan(idx, ivec3(1))) || any(greaterThanEqual(idx, SHORE_VOXEL_SIZE))) return false;
    return texelFetch(shoreSampler, idx, 0).r != 0u;
}
// True once the terrain pass has written the map this frame
bool shoreMapReady() {
    return texelFetch(shoreSampler, ivec3(0), 0).r != 0u;
}
// A single block right at sea level with nothing beside it or on top: the sea simply flows over it
bool loneFlatBlock(ivec3 b, ivec3 camBlock) {
    return b.y == 62 && shoreSolid(b, camBlock) && !shoreSolid(b + ivec3(0, 1, 0), camBlock)
        && !shoreSolid(b + ivec3(1, 0, 0), camBlock) && !shoreSolid(b - ivec3(1, 0, 0), camBlock)
        && !shoreSolid(b + ivec3(0, 0, 1), camBlock) && !shoreSolid(b - ivec3(0, 0, 1), camBlock);
}
// Does this block at sea level hold the swells down? Shore, rocks and lone blocks at sea level do;
// a lone post with something on top (a dock) doesn't
bool tamesSwell(ivec3 b, ivec3 camBlock) {
    if (!shoreSolid(b, camBlock)) return false;
    bool lone = !shoreSolid(b + ivec3(1, 0, 0), camBlock) && !shoreSolid(b - ivec3(1, 0, 0), camBlock)
             && !shoreSolid(b + ivec3(0, 0, 1), camBlock) && !shoreSolid(b - ivec3(0, 0, 1), camBlock);
    return !lone || !shoreSolid(b + ivec3(0, 1, 0), camBlock);
}

// ---- Ocean swells -------------------------------------------------------------------
// Choppy seas rolling in mostly from the south, heading north and a little east (their own
// direction, not the breeze's). Five wave trains of different lengths cross at different angles;
// crests are peaked and troughs flatter, and each train swells and fades in slowly drifting
// patches so the sea never settles into even rows. Height in blocks.
const vec2 SWELL_HEADING = vec2(0.2588, -0.9659);          // 15 degrees east of north
const float SWELL_LEN[5] = float[5](29.0, 19.0, 12.5, 8.5, 6.0);    // wavelengths, blocks
const float SWELL_AMP[5] = float[5](0.36, 0.26, 0.17, 0.12, 0.09);  // share of the height
const float SWELL_TURN[5] = float[5](0.0, 0.42, -0.50, 0.78, -0.85); // angle from the heading, radians
vec2 swellDir(int i) {
    float c = cos(SWELL_TURN[i]), s = sin(SWELL_TURN[i]);
    vec2 d = SWELL_HEADING;
    return vec2(d.x * c - d.y * s, d.x * s + d.y * c);
}
// x: height, yz: slope along world x and z
vec3 swellField(vec2 xz, float t) {
    vec3 acc = vec3(0.0);
    for (int i = 0; i < 5; i++) {
        float k = 6.2832 / SWELL_LEN[i];
        float speed = 0.48 * sqrt(SWELL_LEN[i]);                       // longer waves travel faster
        vec2 d = swellDir(i);
        float ph = k * (dot(d, xz) - speed * t) + float(i) * 1.9;
        // Wave groups: each train is stronger in some patches than others, drifting slowly
        float group = 0.45 + 1.1 * noise2(xz * (0.018 + 0.004 * float(i)) + d * t * 0.03 + float(i) * 7.3);
        float a = SWELL_AMP[i] * group;
        // Peaked crests and flatter troughs
        acc.x += a * (sin(ph) - 0.22 * cos(2.0 * ph));
        acc.yz += d * a * k * (cos(ph) + 0.44 * sin(2.0 * ph));
    }
    return acc * 0.9 * SWELL_HEIGHT;
}
float swellHeight(vec2 xz, float t) { return swellField(xz, t).x; }
vec2 swellSlope(vec2 xz, float t) { return swellField(xz, t).yz; }
// Close-up swell strength (fades out where the detailed block map ends)
float swellFactor(vec3 surf, vec3 camPos) {
    if (!shoreMapReady()) return 0.0;
    ivec3 camBlock = ivec3(floor(camPos));
    ivec3 b = ivec3(floor(surf - vec3(0.0, 0.3, 0.0)));
    float inMap = 1.0 - smoothstep(44.0, 60.0, length(surf.xz - camPos.xz));
    if (inMap <= 0.0) return 0.0;
    // Swells run right up to the shore and over shallows alike (crests just ease off under the
    // shore's top, see the water pass; troughs over a shallow bottom dip into the seabed)
    return inMap;
}

// Farther out, beyond the detailed block map: sea-level water (the coast map has no depth). Covers about 250 blocks around you; fades out near its edge.
#include "/lib/coast.glsl"
float swellFactorFar(vec3 surf, vec3 camPos) {
    if (abs(surf.y - SEA_SURFACE) > 0.6) return 0.0;              // only the sea (and lakes at sea level)
    float d = length(surf.xz - camPos.xz);
    float edge = 1.0 - smoothstep(225.0, 250.0, d);
    if (edge <= 0.0) return 0.0;
    return edge;
}

// Ocean shores only (see lib/coast.glsl): worked out once per 4x4 cell before the water is
// drawn, then blended smoothly between cells so borderline channels fade instead of breaking
// into squares
uniform sampler2D oceanSampler;
#define OCEAN_SAMPLER_DECLARED
float oceanShoreSmooth(vec3 surf) {
    if (abs(surf.y - SEA_SURFACE) > 0.6) return 0.0;               // puddles, ponds, hill lakes
    ivec2 camCell = coastCell(ivec2(floor(cameraPosition.xz)));
    vec2 p = surf.xz / 4.0 - 0.5;
    ivec2 c0 = ivec2(floor(p));
    vec2 f = p - vec2(c0);
    float v[4];
    for (int i = 0; i < 4; i++) {
        ivec2 idx = c0 + ivec2(i & 1, i >> 1) - camCell + 64;
        v[i] = (any(lessThan(idx, ivec2(0))) || any(greaterThanEqual(idx, ivec2(128))))
             ? 1.0 : texelFetch(oceanSampler, idx, 0).r;
    }
    return mix(mix(v[0], v[1], f.x), mix(v[2], v[3], f.x), f.y);
}

// Close up the detailed map decides (it also checks depth); farther out the coast map takes over
float swellFactorAll(vec3 surf, vec3 camPos) {
    float d = length(surf.xz - camPos.xz);
    float handoff = smoothstep(40.0, 56.0, d);
    float nearF = handoff < 1.0 ? swellFactor(surf, camPos) : 0.0;
    float farF = handoff > 0.0 ? swellFactorFar(surf, camPos) : 0.0;
    // the near map already fades itself out between 44 and 60 blocks
    float f = max(nearF, farF * handoff);
    // Only the sea: rivers and lakes at sea level stay calm (before, their banks were always near
    // enough to calm them)
    return f > 0.0 ? f * smoothstep(0.3, 0.8, oceanShoreSmooth(vec3(surf.x, SEA_SURFACE, surf.z))) : 0.0;
}
#endif

#ifdef FRAGMENT_SHADER
// ---- Distance to the shoreline, from the shoreline map --------------------------
// Returns how far (in blocks) this spot of water is from the nearest edge of a solid block at
// the water's level. Land to the north and east counts most: the water drifts northeast,
// so foam collects against the south and west faces of the land.
#ifdef SHORE_FOAM_ENABLED
float shoreDistance(vec3 surfWorld, vec3 camPos) {
    ivec3 camBlock = ivec3(floor(camPos));
    ivec3 b = ivec3(floor(surfWorld - vec3(0.0, 0.05, 0.0)));
    vec2 p = surfWorld.xz;
    float width = 0.35 + 0.55 * SHORE_FOAM_WIDTH;
    // Land to the north and east (downwind) counts fully; land on other sides counts as if it were
    // UPWIND_FACTOR times further away. The preference blends smoothly with direction, so there
    // are no seams where the shoreline steps from one row of blocks to the next.
    #ifdef FOAM_ALL_SIDES
        const float UPWIND_FACTOR = 1.0;
    #else
        const float UPWIND_FACTOR = 5.0;
    #endif
    const vec2 DOWNWIND = vec2(0.8, -0.6);            // east and north
    int reachDown = clamp(int(ceil(width)) + 1, 2, 7);
    int reachUp = clamp(int(ceil(width / UPWIND_FACTOR)) + 1, 2, 7);
    float best = 1e4;
    for (int dx = -reachUp; dx <= reachDown; dx++) {
        for (int dn = -reachUp; dn <= reachDown; dn++) {   // dn > 0 means north (-z)
            if (dx == 0 && dn == 0) continue;
            ivec3 nb = b + ivec3(dx, 0, -dn);
            // Only what actually stands in the water at its surface (shore, rocks, pilings);
            // a dock deck or overhang resting above the water doesn't make foam
            if (!shoreSolid(nb, camBlock)) continue;
            // A post or piling standing alone in the water (nothing solid beside it) only gets a
            // thin ring of foam, not a full shoreline band
            bool lone = !shoreSolid(nb + ivec3(1, 0, 0), camBlock) && !shoreSolid(nb - ivec3(1, 0, 0), camBlock)
                     && !shoreSolid(nb + ivec3(0, 0, 1), camBlock) && !shoreSolid(nb - ivec3(0, 0, 1), camBlock);
            // ...and one right at sea level with nothing on top is just under the sea: no foam at all
            if (lone && !shoreSolid(nb + ivec3(0, 1, 0), camBlock)) continue;
            // Exact distance from this point to the block's square footprint
            vec2 lo = vec2(nb.xz), hi = lo + 1.0;
            vec2 nearest = clamp(p, lo, hi);
            vec2 toLand = nearest - p;
            float d = length(toLand);
            float facing = d > 1e-4 ? dot(toLand / d, DOWNWIND) : 1.0;
            float penalty = mix(UPWIND_FACTOR, 1.0, smoothstep(-0.25, 0.55, facing));
            // Water always laps right at the edge, so the first block or so gets foam on every side;
            // the sheltered sides just don't get the wide band beyond it
            // Sheltered sides (north and east faces) get a fainter, thinner rim
            float shelter = (penalty - 1.0) / max(UPWIND_FACTOR - 1.0, 1e-3);
            float e = d + shelter * 1.8 + max(d - 0.8, 0.0) * (penalty - 1.0);
            // A lone post: a small ring all round (not the shoreline's wind-blown band, which
            // trailed off it in a diagonal streak), a little fuller where the swells break on it
            if (lone) e = d * mix(2.4, 1.5, smoothstep(0.0, 0.8, d > 1e-4 ? dot(toLand / d, SWELL_HEADING) : 0.0)) + 0.6;
            best = min(best, e);
        }
    }
    return best;
}
#endif

// Farther out, beyond the detailed block map: the same measure from the coast map (4x4-block
// cells of land at sea level or above). The edge gets a gentle wobble so the cells don't show.
#ifdef SHORE_FOAM_ENABLED
float shoreDistanceFar(vec3 surfWorld) {
    if (abs(surfWorld.y - SEA_SURFACE) > 0.6) return 1e4;
    vec2 p = surfWorld.xz;
    #ifdef FOAM_ALL_SIDES
        const float UPWIND_FACTOR = 1.0;
    #else
        const float UPWIND_FACTOR = 5.0;
    #endif
    const vec2 DOWNWIND = vec2(0.8, -0.6);
    ivec2 c = coastCell(ivec2(floor(p)));
    // Land cells around here (one ring wider than we measure, to count each cell's neighbours)
    bool land[49];
    for (int j = 0; j < 7; j++) for (int i = 0; i < 7; i++) land[j * 7 + i] = coastLand(c + ivec2(i - 3, j - 3));
    // Soft minimum over the cells: neighbouring blobs melt into one smooth coastline instead of
    // a row of bumps
    float acc = 0.0;
    for (int dz = -2; dz <= 2; dz++) {
        for (int dx = -2; dx <= 2; dx++) {
            int k = (dz + 3) * 7 + (dx + 3);
            if (!land[k]) continue;
            ivec2 cell = c + ivec2(dx, dz);
            // A lone cell with no land beside it is a post or a single rock: a thin piling, not a
            // 4-block lump of shore, so it only gets a small ring of foam
            float nb = float(land[k - 1]) + float(land[k + 1]) + float(land[k - 7]) + float(land[k + 7]);
            float radius = mix(0.5, 2.3, smoothstep(0.0, 2.0, nb));
            vec2 toLand = (vec2(cell * 4) + 2.0) - p;
            float d = max(length(toLand) - radius, 0.0);
            float facing = length(toLand) > 1e-4 ? dot(normalize(toLand), DOWNWIND) : 1.0;
            float penalty = mix(UPWIND_FACTOR, 1.0, smoothstep(-0.25, 0.55, facing));
            // Sheltered sides (north and east faces) get a fainter, thinner rim
            float shelter = (penalty - 1.0) / max(UPWIND_FACTOR - 1.0, 1e-3);
            float e = d + shelter * 1.8 + max(d - 0.8, 0.0) * (penalty - 1.0);
            // Posts: a small even ring, fuller where the swells break on them (no wind streak)
            if (nb < 0.5) e = d * mix(2.4, 1.5, smoothstep(0.0, 0.8, dot(normalize(toLand + 1e-5), SWELL_HEADING))) + 1.5;
            acc += exp(-e / 1.2);
        }
    }
    float best = acc > 0.0 ? -1.2 * log(acc) : 1e4;
    if (best > 1e3) return best;
    return max(best + (noise2(p * 0.3) - 0.5) * 1.2 + 0.8, 0.0);
}
#endif

// ---- Shore foam made of bubbles ----------------------------------------------
// One layer of bubbles on a jittered grid. Each cell may hold a bubble (more likely where `density`
// is high) that swells, lives a few seconds, pops and comes back somewhere nearby.
// Returns x = coverage (alpha), y = brightness (bright rims, clearer middles).
vec2 bubbleLayer(vec2 p, float density, float t, float aa) {
    vec2 cell = floor(p);
    vec2 best = vec2(0.0);
    for (int j = -1; j <= 1; j++) {
        for (int i = -1; i <= 1; i++) {
            vec2 c = cell + vec2(i, j);
            float h1 = hash12(c), h2 = hash12(c + 31.7), h3 = hash12(c + 71.3), h4 = hash12(c + 5.9);
            if (h1 > density) continue; // no bubble here
            float life = fract(t * (0.10 + 0.12 * h3) + h4);
            if (life > 0.88) continue; // popped, waiting to re-form
            float grow = smoothstep(0.0, 0.18, life) * (1.0 - 0.15 * life);
            vec2 center = c + 0.5 + (vec2(h2, h3) - 0.5) * 0.6;
            float r = (0.22 + 0.30 * h2) * grow;
            float d = length(p - center);
            if (d > r + aa) continue;
            float inside = 1.0 - smoothstep(r - aa, r + aa, d);
            float rim = inside * smoothstep(r * 0.45, r * 0.88, d);
            // Thin darker outline at the very edge, so bubbles keep their shape against bright water
            float edge = inside * smoothstep(r * 0.86, r * 0.97, d);
            vec2 hl = center + vec2(-0.32, 0.32) * r; // small glint on the upper left
            float glint = 1.0 - smoothstep(r * 0.10, r * 0.24 + aa, length(p - hl));
            vec2 b = vec2(max(rim, inside * 0.50), (0.70 + 0.40 * rim + 0.6 * glint * inside) * (1.0 - 0.45 * edge));
            if (b.x > best.x) best = b;
        }
    }
    return best;
}

// Foam where water meets land. `shallow` is roughly how deep the water is at this spot (blocks).
// Bubbles crowd the very edge, thin out further away, and drift with the breeze in lacy clumps.
// Returns x = coverage, y = brightness.
// Draws bubble foam for a given density (0 to 1). Returns x = coverage, y = brightness.
vec2 bubbleFoam(vec2 xz, float density, vec2 drift, float t) {
    // Bubble sizes: about 1/9 and 1/20 of a block, like small and tiny bubbles
    vec2 pBig = (xz + drift) * 9.0;
    vec2 pSmall = (xz + drift * 1.3) * 20.0;
    // Pixel footprint in bubble-cell units. At low viewing angles it stretches one way only,
    // so use the shorter side: bubbles stay visible across the water instead of turning to haze.
    vec2 fb = fwidth(pBig), fs = fwidth(pSmall);
    float aaBig = clamp(min(fb.x, fb.y) * 1.5, 0.02, 0.5);
    float aaSmall = clamp(min(fs.x, fs.y) * 1.5, 0.02, 0.5);

    vec2 big = bubbleLayer(pBig, density * 0.85, t, aaBig);
    vec2 small = bubbleLayer(pSmall, density, t + 3.7, aaSmall);
    vec2 foam = big.x >= small.x ? big : small;

    // Where bubbles are packed tight they merge into a creamy film
    float film = smoothstep(0.65, 1.0, density) * (0.55 + 0.25 * noise2(pSmall * 0.5));
    foam.x = max(foam.x, film);
    foam.y = max(foam.y, film * 0.85);

    // Only blend to an even foam tone when single bubbles are smaller than a pixel
    float farBlend = saturate((min(fb.x, fb.y) - 1.2) * 0.8);
    foam = mix(foam, vec2(density * 0.6, 0.95), farBlend);
    return vec2(saturate(foam.x), foam.y);
}

vec2 shoreFoam(vec2 xz, float shallow, float dist, float t) {
    #ifdef SHORE_FOAM
        float width = 0.35 + 0.55 * SHORE_FOAM_WIDTH;
        float band = 1.0 - smoothstep(0.0, width, shallow);
        if (band <= 0.0 || SHORE_FOAM <= 0.0) return vec2(0.0);
        float gust = windGust(t) * (0.6 + 0.4 * WIND_STRENGTH);
        vec2 drift = WIND_DIR * t * 0.06;
        // Lacy clumps: bubbles gather in a net-like pattern rather than evenly
        float lace = fbm2(xz * 1.1 + drift, 3);
        float lapping = sin(shallow * 8.0 / width - t * 0.9 + lace * 4.0) * 0.5 + 0.5;
        float density = band * band * 0.9 + band * (lace - 0.35) * 1.2 + band * lapping * 0.25;
        density = saturate(density * SHORE_FOAM * (0.85 + 0.15 * gust + 0.2 * rainStrength));
        return bubbleFoam(xz, density, drift, t);
    #else
        return vec2(0.0);
    #endif
}

// Whitecaps on the swell crests: foam gathers along the top of each crest, torn into streaks
// and patches by the wind, and fades as the crest passes. crest: swell height, -1 (trough) to 1.
vec2 swellWhitecaps(vec2 xz, float crest, float swellAmt, float t) {
    if (swellAmt <= 0.001 || SWELL_WHITECAPS <= 0.0) return vec2(0.0);
    float top = smoothstep(0.35, 0.85, crest) * swellAmt;
    if (top <= 0.0) return vec2(0.0);
    float gust = windGust(t) * (0.6 + 0.4 * WIND_STRENGTH);
    vec2 across = vec2(-WIND_DIR.y, WIND_DIR.x);
    // Streaks run along the crest (across the wind) and slide downwind with it
    vec2 q = vec2(dot(xz, WIND_DIR) * 0.9 - t * 0.6, dot(xz, across) * 0.28);
    float streaks = fbm2(q, 3);
    float patches = noise2(xz * 0.35 + WIND_DIR * t * 0.05);
    float density = top * (top * 0.55 + (streaks - 0.32) * 1.5) * (0.55 + 0.7 * patches);
    density = saturate(density * SWELL_WHITECAPS * (0.75 + 0.25 * gust + 0.2 * rainStrength));
    return bubbleFoam(xz, density, WIND_DIR * t * 0.10, t + 11.0);
}
#endif
