// Shared math, noise, time of day and color helpers.
#define PI 3.14159265

float saturate(float x) { return clamp(x, 0.0, 1.0); }
vec2 saturate(vec2 x) { return clamp(x, 0.0, 1.0); }
vec3 saturate(vec3 x) { return clamp(x, 0.0, 1.0); }
float remap(float x, float a, float b) { return saturate((x - a) / (b - a)); }
float luma(vec3 c) { return dot(c, vec3(0.2126, 0.7152, 0.0722)); }

// Hashes by Dave Hoskins (public domain style hash functions)
float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}
float hash13(vec3 p3) {
    p3 = fract(p3 * 0.1031);
    p3 += dot(p3, p3.zyx + 31.32);
    return fract((p3.x + p3.y) * p3.z);
}

float noise2(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    float a = hash12(i), b = hash12(i + vec2(1, 0)), c = hash12(i + vec2(0, 1)), d = hash12(i + vec2(1, 1));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}
float noise3(vec3 p) {
    vec3 i = floor(p), f = fract(p);
    vec3 u = f * f * (3.0 - 2.0 * f);
    float n000 = hash13(i), n100 = hash13(i + vec3(1,0,0)), n010 = hash13(i + vec3(0,1,0)), n110 = hash13(i + vec3(1,1,0));
    float n001 = hash13(i + vec3(0,0,1)), n101 = hash13(i + vec3(1,0,1)), n011 = hash13(i + vec3(0,1,1)), n111 = hash13(i + vec3(1,1,1));
    return mix(mix(mix(n000, n100, u.x), mix(n010, n110, u.x), u.y),
               mix(mix(n001, n101, u.x), mix(n011, n111, u.x), u.y), u.z);
}
float fbm2(vec2 p, int oct) {
    float s = 0.0, a = 0.5;
    for (int i = 0; i < oct; i++) { s += a * noise2(p); p = p * 2.03 + vec2(17.1, 9.7); a *= 0.5; }
    return s;
}

// Interleaved gradient noise for dithering ray marches
float ign(vec2 px) { return fract(52.9829189 * fract(dot(px, vec2(0.06711056, 0.00583715)))); }
// White-noise dither: no regular pattern, hidden by the film grain
float dither12(vec2 px) { return hash12(px * 1.37 + 17.0); }

// Wind blows from the southwest, like a winter front off the Sound
const vec2 WIND_DIR = vec2(0.80, -0.60);
float windGust(float t) {
    return 0.65 + 0.35 * sin(t * 0.37) * sin(t * 0.23 + 1.3) + 0.15 * sin(t * 1.7);
}

// Time of day. sunAngle: 0 sunrise, 0.25 noon, 0.5 sunset, 0.75 midnight
// Mornings run late: dawn is pushed back by SUNRISE_DELAY minutes (by the ship's clock, where waking up
// is 6 AM), easing back to the real sun by late morning, so you wake in blue twilight and the sun comes up
// just after. Evenings are untouched.
float dayAngle() {
    float x = fract(sunAngle + 0.25) - 0.25;     // -0.25 midnight, 0 sunrise, 0.25 noon, up to 0.75
    float bump = smoothstep(-0.25, -0.12, x) * (1.0 - smoothstep(0.06, 0.22, x));
    return x - float(SUNRISE_DELAY) / 1440.0 * bump;
}
float sunHeight() { return sin(dayAngle() * 2.0 * PI); }
float dayFactor() { return smoothstep(-0.10, 0.12, sunHeight()); }
// Blue hour: on gloomy mornings and evenings the light goes blue for a while around sunrise and
// sunset. Peaks as the sun crosses the horizon and lingers into early dusk; gone by mid-morning.
float blueHour() {
    float h = sunHeight();
    return smoothstep(-0.36, -0.08, h) * (1.0 - smoothstep(0.15, 0.55, h)) * BLUE_HOUR;
}
vec3 blueHourTint() { return mix(vec3(1.0), vec3(0.60, 0.93, 1.30), min(blueHour(), 1.5)); }
// Daylight for the sky palette: the blue glow holds the light up a little into dusk
float skyDay() { return max(dayFactor(), blueHour() * 0.40); }
// 1 at night and morning, falls toward VALLEY_FOG_DAYTIME in the afternoon (radiation fog burns off)
float valleyFogTime() {
    float a = fract(dayAngle());
    float clearing = smoothstep(0.05, 0.20, a) * (1.0 - smoothstep(0.42, 0.56, a));
    return mix(1.0, VALLEY_FOG_DAYTIME, clearing);
}
// Rain comes from the game (or the Puget Drizzle mod); the pack no longer makes its own
float rainAmount() { return rainStrength; }
float wetAmount() { return wetness; }
// How soaked the ground is, 0 (dry) to 1 (soaked). Iris's wetness eases down after rain; this
// reaches exactly 0 about 5 minutes after the rain stops, so everything dries out completely.
// Snow doesn't soak the ground or make puddles
// 1 where it snows: the eased value, or straight from Iris as soon as you're in a snowy place (so no
// puddle lingers while the eased value catches up)
uniform float pugetSnowHere; // Realistic Weather and Maritime: 1 where you stand it's below freezing, so it snows (eased)
uniform float pugetTempOn;   // Realistic Weather and Maritime: 1 while its temperature decides rain or snow
float snowyHere() {
    if (pugetTempOn > 0.5) return pugetSnowHere;
    return max(snowyBiome, biome_precipitation == 2 ? 1.0 : 0.0);
}
float groundWetness() { return smoothstep(0.05, 0.55, wetness) * (1.0 - snowyHere()); }

// ---- Sunny days -------------------------------------------------------------------------
// Puget Drizzle's Salish Sea weather clears the sky on many dry days (pugetClear). 0 is the usual gray
// deck, 1 a clear blue day; rain (a passing squall) always grays it back over. Without the mod it's 0.
// Puget Drizzle sends about 0.5 to 0.65 for a partly sunny day and 1 for a sunny one. Both have the low
// clouds gone and blue sky with full sun (clearSky); partly sunny days keep the high wispy clouds
// (skyClearRaw, used by the high layer), sunny days lose those too.
float skyClearRaw() { return saturate(pugetClear) * (1.0 - rainAmount()); }
float clearSky() { return smoothstep(0.0, 0.45, skyClearRaw()); }
// 1 on a partly sunny day (high clouds veiling the sun), 0 on sunny or gray days
float partlyCloudy() { float r = skyClearRaw(); return smoothstep(0.30, 0.50, r) * (1.0 - smoothstep(0.75, 0.95, r)); }
vec3 sunDirWorld() { return normalize(mat3(gbufferModelViewInverse) * sunPosition); }

// Overcast sky palette (linear light), turning blue as the sky clears
vec3 dayZenith()   { return mix(vec3(0.389, 0.413, 0.428), vec3(0.120, 0.250, 0.600), clearSky()) * DAY_BRIGHTNESS; }
vec3 dayHorizon()  { return mix(vec3(0.646, 0.680, 0.690), vec3(0.500, 0.620, 0.780), clearSky()) * DAY_BRIGHTNESS; }
vec3 nightZenith() { return vec3(0.0037, 0.0046, 0.0068) * NIGHT_BRIGHTNESS; }
vec3 nightHorizon(){ return (vec3(0.0084, 0.0100, 0.0130) + vec3(0.0060, 0.0036, 0.0018) * CITY_GLOW * (1.0 - min(blueHour(), 1.0))) * NIGHT_BRIGHTNESS; }

float weatherDim() { return mix(1.0, 0.52, rainAmount()); }

// The cloud deck. In heavier rain its base comes down (up to about 45 blocks, slowly) and sags.
float stormDeck() { return fogRain * STORM_DECK; }
float cloudBaseY() { return float(CLOUD_BASE) - stormDeck() * 45.0; }
float cloudTopY() { return float(CLOUD_BASE + CLOUD_THICKNESS); }
// Bottom of the ragged scud layer that drifts under the deck
float scudBottomY() { return cloudBaseY() - 75.0; }

// Light along the horizon: far off, the deck thins out and a strip of brighter sky shows beneath
// it, cold silver by day. Toward the sun when it's low, the strip glows pale gold, and so does any
// fog in that direction. Heavy rain closes it up.
float horizonOpen() { return (1.0 - 0.85 * smoothstep(0.15, 0.7, fogRain)) * HORIZON_LIGHT * weatherDim(); }
// Pale gold toward a low sun (also lights fog). `spread` widens it for fog, which scatters the light.
vec3 horizonGold(vec3 dir, float spread) {
    if (HORIZON_LIGHT <= 0.0) return vec3(0.0);
    vec3 sunDir = normalize(mat3(gbufferModelViewInverse) * sunPosition);
    float toward = saturate(dot(normalize(dir.xz + 1e-5), normalize(sunDir.xz + 1e-5)) * 0.5 + 0.5);
    toward = pow(toward, mix(6.0, 3.0, spread));
    float h = sunHeight();
    float low = smoothstep(-0.28, -0.02, h) * (1.0 - smoothstep(0.12, 0.40, h));
    float up = max(dir.y, 0.0);
    return vec3(1.0, 0.78, 0.55) * 0.55 * DAY_BRIGHTNESS * exp(-up / mix(0.040, 0.20, spread)) * toward * low * horizonOpen();
}
vec3 horizonLight(vec3 dir) {
    if (HORIZON_LIGHT <= 0.0) return vec3(0.0);
    float up = max(dir.y, 0.0);
    float edge = smoothstep(-0.05, 0.01, dir.y);
    vec3 silver = dayHorizon() * 0.22 * exp(-up / 0.055) * skyDay() * horizonOpen();
    return (silver * blueHourTint() + horizonGold(dir, 0.0)) * edge;
}

// Direct sunlight on a clear day: warm and weak near the horizon, none once the sun is down
vec3 sunLight() {
    float h = sunHeight();
    float up = smoothstep(-0.02, 0.10, h);
    vec3 warm = mix(vec3(1.0, 0.55, 0.32), vec3(1.0, 0.93, 0.84), smoothstep(0.02, 0.35, h));
    return warm * 1.6 * SUN_STRENGTH * up * DAY_BRIGHTNESS * clearSky();
}
// The sun's disk and the bright glare right around it (sky and reflections only)
vec3 sunDisk(vec3 dir) {
    float m = dot(normalize(dir), sunDirWorld());
    return sunLight() * (smoothstep(0.99955, 0.99980, m) * 30.0 + pow(max(m, 0.0), 400.0) * 1.2);
}
vec3 skyGradient(vec3 dir) {
    float day = skyDay();
    float up = saturate(dir.y);
    float h = pow(1.0 - up, 3.0);
    vec3 dayCol = mix(dayZenith(), dayHorizon(), h);
    vec3 nightCol = mix(nightZenith(), nightHorizon(), pow(1.0 - up, 2.0));
    vec3 c = mix(nightCol, dayCol, day);
    // Below the horizon, settle into the horizon haze
    if (dir.y < 0.0) c = mix(dayHorizon(), nightHorizon(), 1.0 - day) * (1.0 - 0.15 * saturate(-dir.y * 3.0));
    // On a clear day the sky brightens toward the sun
    float m = max(dot(normalize(dir), sunDirWorld()), 0.0);
    vec3 glow = sunLight() * (pow(m, 6.0) * 0.08 + pow(m, 40.0) * 0.18);
    return c * weatherDim() * blueHourTint() + horizonLight(dir) + glow;
}
vec3 horizonColor() {
    return mix(nightHorizon(), dayHorizon(), skyDay()) * weatherDim() * blueHourTint();
}
// Diffuse light from the overcast dome, used to light terrain
vec3 ambientSky() {
    // Under a clear sky the dome's own light is weaker and bluer: the sun does most of the lighting
    vec3 day = mix(vec3(0.70, 0.73, 0.77), vec3(0.36, 0.42, 0.54), clearSky()) * DAY_BRIGHTNESS;
    vec3 night = (vec3(0.030, 0.034, 0.046) + vec3(0.005, 0.003, 0.0015) * CITY_GLOW * (1.0 - min(blueHour(), 1.0))) * NIGHT_BRIGHTNESS;
    return mix(night, day, skyDay()) * weatherDim() * blueHourTint();
}

// Tonemap and grade, shared by final pass and preview
vec3 acesFit(vec3 x) {
    return saturate((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14));
}
vec3 gradeColor(vec3 c) {
    c *= 1.05 * EXPOSURE;
    c = acesFit(c);
    float l = luma(c);
    // Heavy rain drains the color out of everything: a cold, nearly colorless storm grade
    c = mix(vec3(l), c, SATURATION * (1.0 - 0.40 * fogRain) * (1.0 + 0.15 * clearSky()));
    c *= mix(vec3(1.0), vec3(0.95, 0.99, 1.03), fogRain);
    // Cool, slightly blue-green Pacific Northwest cast, stronger in shadows
    vec3 tint = mix(vec3(0.955, 0.995, 1.04), vec3(1.0), smoothstep(0.25, 0.75, l));
    c *= mix(vec3(1.0), tint, COOL_TINT * (1.0 - 0.5 * clearSky()));
    return pow(saturate(c), vec3(1.0 / 2.2));
}

// Raindrop rings (shared by water and the reflective ground patches): each grid cell may get a drop at a random moment; its ring spreads out and
// fades over about a second. Returns xy = how the rings tilt the surface (world x/z), z = ring crest.
vec3 rainRings(vec2 xz, float t, float rain, float aa) {
    vec3 acc = vec3(0.0);
    if (rain <= 0.01 || aa > 0.45) return acc;
    for (int layer = 0; layer < 2; layer++) {
        float scale = layer == 0 ? 1.5 : 2.2;       // drops roughly every 2/3 and 1/2 of a block
        vec2 p = xz * scale + float(layer) * 17.3;
        vec2 cell = floor(p);
        for (int j = -1; j <= 1; j++) {
            for (int i = -1; i <= 1; i++) {
                vec2 c = cell + vec2(i, j);
                float h = hash12(c + float(layer) * 5.1);
                if (hash12(c + 13.7 + float(layer)) > rain * 1.1) continue;   // more drops in heavier rain
                float phase = fract(t * (0.8 + 0.5 * h) + h * 7.0);
                vec2 center = c + 0.5 + (vec2(hash12(c + 3.3), hash12(c + 9.1)) - 0.5) * 0.7;
                vec2 dv = p - center;
                float d = length(dv);
                float r = phase * 0.55;                // ring radius grows as it spreads
                float w = 0.05 + 0.04 * phase;         // and gets softer
                float x = (d - r) / w;
                if (abs(x) > 3.0) continue;
                float amp = (1.0 - phase) * (1.0 - phase);
                float crest = exp(-x * x);
                float slope = -2.0 * x * crest / w;   // how steeply the ring's surface tilts
                acc.xy += (d > 1e-4 ? dv / d : vec2(0.0)) * slope * amp * 0.02;
                acc.z += crest * amp;
            }
        }
    }
    return acc * (1.0 - smoothstep(0.15, 0.45, aa)); // fade where rings would be smaller than a pixel
}


// ---- Roof memory ------------------------------------------------------------------
// Blocks are remembered in a 128 x 64 x 128 grid that wraps around the world. Each entry keeps
// which part of the world it came from (so far-away blocks can't be mistaken for nearby ones)
// and when it was last drawn (so it's forgotten 5 minutes after it was last seen).
ivec3 roofSlot(ivec3 wb) { return ivec3(wb.x & 127, wb.y & 63, wb.z & 127); }
uint roofTag(ivec3 wb) {
    return (uint(wb.x >> 7) & 255u) | ((uint(wb.z >> 7) & 255u) << 8) | ((uint((wb.y + 512) >> 6) & 15u) << 16);
}
uint roofNow() { return uint(frameTimeCounter) % 3600u; }

// ---- Shoreline map anchor -------------------------------------------------------------
// The shoreline map is a block grid around the camera, 64 blocks tall. High up (a lighthouse, a
// cliff) it stays low enough to still hold sea level, so shore foam and swells don't vanish nearby.
ivec3 shoreAnchor(ivec3 camBlock) { return ivec3(camBlock.x, min(camBlock.y, 86), camBlock.z); }

// ---- Glass cover map ---------------------------------------------------------------
// Sky light passes straight through glass, so glass roofs are remembered separately: a top-down
// map, wrapping every 256 blocks, of the height of glass seen in each block column. Each entry is
// tagged with which part of the world it came from and forgotten 5 minutes after last seen.
ivec2 glassSlot(ivec2 xz) { return xz & 255; }
uint glassTag(ivec2 xz) { return (uint(xz.x >> 8) & 31u) | ((uint(xz.y >> 8) & 31u) << 5); }
// Packed as time seen (12 bits) | height (10 bits) | tag (10 bits) and written with an atomic max, so the
// result doesn't depend on draw order: the newest entry wins, and within the same second the highest glass.
uint glassPack(ivec3 wb) {
    return ((roofNow() + 1u) << 20) | ((uint(wb.y + 64) & 1023u) << 10) | glassTag(wb.xz);
}
uint glassAge(uint v) { return (roofNow() + 3600u - ((v >> 20) - 1u)) % 3600u; }
// Writes this glass block into the map: an expired or mismatched entry is replaced outright,
// a live one only by a newer or higher one (atomic max), so draw order never matters.
#define GLASS_WRITE(img, wb) { \
    ivec2 gs_ = glassSlot((wb).xz); uint nv_ = glassPack(wb); uint cur_ = imageLoad(img, gs_).r; \
    if (cur_ == 0u || (cur_ & 1023u) != glassTag((wb).xz) || glassAge(cur_) >= 300u) imageAtomicCompSwap(img, gs_, cur_, nv_); \
    else imageAtomicMax(img, gs_, nv_); }

// ---- Coast map --------------------------------------------------------------------
// A top-down map of where land stands at sea level or above, in 4x4-block cells that wrap
// around the world every 512 blocks. Same tagging and 5-minute memory as the roof memory.
const float SEA_SURFACE = 62.89;            // top of sea-level water (sea level 63)
ivec2 coastCell(ivec2 xz) { return xz >> 2; }
ivec2 coastSlot(ivec2 cell) { return ivec2(cell.x & 127, cell.y & 127); }
uint coastTag(ivec2 cell) { return (uint(cell.x >> 7) & 255u) | ((uint(cell.y >> 7) & 255u) << 8); }
