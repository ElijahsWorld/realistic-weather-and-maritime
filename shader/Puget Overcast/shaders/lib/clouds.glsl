#include "/lib/squall.glsl"
// Western Washington stratocumulus: a low, heavy deck with lumpy darker bases,
// lighter tops showing through thin spots, and streets of cells running with the wind.

// The rain's own darkening of the deck. With squalls about it's held back to a softer rainy gray, so the
// heavy black rolls belong to the squalls and sit right over their rain (left at full strength, they
// drifted with the wind wherever, and the darkest cloud was rarely the one actually raining)
// Squalls farther off than the Squall View Distance fade out of sight (rain and dark cloud alike), so
// only the nearer few stand on the horizon
float squallViewFade(vec2 xz) {
    float d = distance(xz, cameraPosition.xz);
    return 1.0 - smoothstep(float(SQUALL_VIEW) * 0.60, float(SQUALL_VIEW), d);
}
float deckStorm() { return stormDeck() * (pugetSqualls > 0.0 ? 0.35 : 1.0); }

float cloudDensity(vec3 wp, bool cheap, float sq) {
    float h = (wp.y - float(CLOUD_BASE)) / float(CLOUD_THICKNESS);
    // In heavier rain, or over a squall, the underside comes down below the usual base in heavy rolls
    float storm = max(deckStorm(), sq);
    float sagMax = storm * 45.0 / float(CLOUD_THICKNESS);
    if (h <= -sagMax || h >= 1.0) return 0.0;

    float t = frameTimeCounter * CLOUD_SPEED;
    vec2 xz = wp.xz - WIND_DIR * t * 3.5;

    // Coordinates along and across the wind, so cells line up into soft rolls
    vec2 aw = vec2(dot(xz, WIND_DIR), dot(xz, vec2(-WIND_DIR.y, WIND_DIR.x)));
    vec2 c2 = vec2(aw.x / 1.5, aw.y) / 115.0;

    // Cell pattern (2D), decides where the underside bulges down and how thick it is
    float cells = fbm2(c2, 3);
    // As the sky clears the low deck breaks up and is gone (partly sunny days only have high clouds)
    float covBase = mix(CLOUD_COVERAGE + 0.10 * rainAmount(), -0.25, clearSky());
    // A squall brings its own storm cloud, towering out of a blue sky on a sunny day
    float cov = covBase + (0.45 + 0.55 * clearSky()) * smoothstep(0.0, 0.7, sq) + (fbm2(xz / 2600.0, 2) - 0.5) * 0.30;
    // Below about 0.5 the cells thin out further, so at 0 the sky is really clear (squalls still bring
    // their own cloud, through cov)
    float lo = 0.62 - cov * 0.55 + 0.45 * (1.0 - smoothstep(0.0, 0.5, cov));
    float thick = remap(cells, lo, max(0.80, lo + 0.05));

    // Underside rises in the thin spots and sags under the thick cores
    float bottom = mix(0.42, 0.02, thick);
    if (storm > 0.0) {
        // Broad rolls lined up across the wind, hanging lowest under the thick cores
        float rolls = fbm2(c2 * 0.32 + 9.1, 2);
        bottom -= sagMax * saturate(thick * 0.75 + (rolls - 0.35) * 1.3);
        // Storm undersides hang in rounded, billowing lumps
        bottom -= storm * 0.12 * noise3(vec3(c2 * 2.2, 3.7));
    }
    float topH = mix(0.45, 1.0, thick);
    float shape = smoothstep(bottom, bottom + 0.12, h) * (1.0 - smoothstep(topH - 0.25, topH, h));

    // 3D detail erodes the edges so the base looks soft and lumpy. The noise's grid is tilted: lined up
    // with the ground, its layers showed as horizontal slices stacked up through the cloud
    const mat3 TILT = mat3(0.00, 0.80, 0.60, -0.80, 0.36, -0.48, -0.60, -0.48, 0.64);
    vec3 q = TILT * (vec3(c2.x, h * 1.4, c2.y) * 4.6);
    float det = noise3(q * 1.0) * 0.6 + noise3(TILT * q * 2.3 + 5.1) * 0.4;
    if (!cheap) det = det * 0.85 + noise3(TILT * q * 5.1 + 2.3) * 0.15;
    float d = shape * saturate(thick * 1.4 + 0.25) - (1.0 - det) * 0.55 * (1.0 - thick * 0.4);
    return saturate(d * 2.2);
}

// Light inside the deck: overcast light comes from the whole sky above,
// so it is mostly about how much cloud sits above a point.
vec3 cloudLight(vec3 wp, float h, float sq) {
    float day = dayFactor();
    float th = float(CLOUD_THICKNESS);
    float above = (cloudDensity(wp + vec3(0.0, th * 0.20, 0.0), true, sq)
                 + cloudDensity(wp + vec3(0.0, th * 0.50, 0.0), true, sq)) * 1.5;
    float S = max(deckStorm(), sq);
    // Storms are all contrast: thick cores go nearly black, thin spots stay silver
    float shade = exp(-above * (1.2 + 1.2 * rainAmount()) * CLOUD_DARKNESS * (1.0 + 1.4 * S));

    vec3 hz = horizonColor();
    // Past 1.4, Cloud Darkness also deepens the darkest the deck can get
    float extra = saturate((CLOUD_DARKNESS - 1.4) / 1.1);
    vec3 dark = hz * 0.42 * mix(1.0, 0.55, extra);
    vec3 lit = hz * 0.88 * mix(1.0, 0.82, extra);
    // Under a squall's storm cloud the thin spots don't go silver: it's dark all through
    float silver = 0.22 * deckStorm() * (1.0 - smoothstep(0.0, 0.3, sq));
    vec3 c = mix(dark * (1.0 - 0.50 * S), lit * (1.0 + silver), shade) * mix(0.85, 1.0, saturate(h));
    // Rain-heavy undersides go darker and more slate-colored
    c *= mix(1.0, 0.52, S * (1.0 - smoothstep(-0.25, 0.75, h)));
    // Thin spots glow silver with light from above, more the stormier it is (faint on calm gray
    // days, strongest in squall weather and heavy rain), never inside a squall's storm cloud
    float stormy = saturate(max(stormDeck(), min(pugetSqualls * 2.0, 1.0)));
    // The cloud over a squall is a darker, heavier gray all the way through (half as bright again as
    // it was)...
    c *= mix(1.0, 0.072, smoothstep(0.02, 0.55, sq));   // (20% lighter than the darkest it was)
    // ...but its thin spots still glow with light from above, bright against the dark (added after the
    // darkening, so they keep their light)
    // Over a squall only the very thinnest spots glow, and softer: at full strength, with a high Cloud
    // Glow, the glow lit the whole storm cloud back up
    float sqG = smoothstep(0.0, 0.6, sq);
    float thinGlow = CLOUD_GLOW * (0.25 + 0.75 * stormy) * mix(1.0, 0.30, sqG);
    c += hz * 0.55 * thinGlow * pow(shade, mix(2.5, 6.0, sqG)) * smoothstep(-0.1, 0.4, h);

    // At night the bases pick up a faint sodium glow from the city below
    // In sunshine the clouds are white, their tops bright with sun and their bases gray
    c = mix(c, c * 1.2 + sunLight() * 0.40 * shade * mix(0.55, 1.0, saturate(h)), clearSky());
    vec3 glow = vec3(0.0070, 0.0042, 0.0022) * CITY_GLOW * NIGHT_BRIGHTNESS * (1.0 - h) * (1.0 - day) * (1.0 - min(blueHour(), 1.0));
    return c + glow * weatherDim();
}

// March the deck along a ray. Returns scattered light (rgb) and transmittance (a).
vec4 marchClouds(vec3 rayOrigin, vec3 dir, float maxDist, float dither) {
    if (DBG_CLOUD_DECK == 0) return vec4(0.0, 0.0, 0.0, 1.0);
    // Room below the usual base for the deck to sag over storms and squalls
    float base = float(CLOUD_BASE) - 45.0 * max(stormDeck(), pugetSqualls > 0.0 ? 1.0 : 0.0), top = cloudTopY();
    float t0, t1;
    if (abs(dir.y) < 1e-4) {
        if (rayOrigin.y < base || rayOrigin.y > top) return vec4(0.0, 0.0, 0.0, 1.0);
        t0 = 0.0; t1 = 1e6;
    } else {
        float ta = (base - rayOrigin.y) / dir.y, tb = (top - rayOrigin.y) / dir.y;
        t0 = max(min(ta, tb), 0.0); t1 = max(ta, tb);
    }
    // Far off, the deck thins out: that's where the light along the horizon shows through.
    // In heavy rain the deck reaches all the way to the horizon.
    float edge = mix(4000.0, 40000.0, smoothstep(0.15, 0.7, fogRain)) * mix(2.0, 1.0, saturate(HORIZON_LIGHT));
    t1 = min(t1, min(maxDist, min(t0 + 2500.0, edge * 1.35)));
    if (t1 <= t0) return vec4(0.0, 0.0, 0.0, 1.0);

    // Rays that skim the deck near the horizon get extra steps
    float graze = 1.0 - smoothstep(0.04, 0.35, abs(dir.y));
    // The step length changes smoothly with the angle (a whole number of steps jumped from one count to
    // the next at fixed angles, drawing straight horizontal lines across the sky), and the loop just
    // runs until the stretch is covered
    float stepsF = float(CLOUD_STEPS) * (1.0 + 1.0 * graze);
    int steps = int(ceil(stepsF)) + 1;
    // Shorter steps where the ray grazes the deck
    float len = t1 - t0;
    float ds = len / stepsF;
    float t = t0 + ds * dither;
    float T = 1.0;
    vec3 col = vec3(0.0);
    // The squalls whose cloud could touch this stretch, looked up exactly at every step (blending
    // between lookups 120 blocks apart drew bands across the squall cloud's sharp edge)
    squallPrepare(rayOrigin, dir, t0, t1);
    for (int i = 0; i < steps; i++) {
        // the last step only counts the part of it still inside the stretch
        float part = clamp((t1 - t) / ds + 0.5, 0.0, 1.0);
        if (part <= 0.0) break;
        vec3 p = rayOrigin + dir * t;
        float sq = DBG_SQUALL_CLOUD == 1 ? squallCloudFast(p.xz) * squallViewFade(p.xz) : 0.0;
        float d = cloudDensity(p, false, sq);
        if (d > 0.002) {
            float a = (1.0 - exp(-d * 0.06 * ds * part)) * (1.0 - smoothstep(edge * 0.8, edge * 1.35, t));
            float h = (p.y - float(CLOUD_BASE)) / float(CLOUD_THICKNESS);
            col += T * a * cloudLight(p, h, sq);
            T *= 1.0 - a;
            if (T < 0.001) break;
        }
        t += ds;
    }
    // Distant cloud fades into the bright haze along the horizon
    float haze = 1.0 - exp(-t0 / 3200.0);
    // A squall's cloud stays dark all the way out instead of fading into the bright horizon
    if (DBG_SQUALL_CLOUD == 1) haze *= 1.0 - 0.95 * squallCloudFast((rayOrigin + dir * t0).xz) * squallViewFade((rayOrigin + dir * t0).xz);
    col = mix(col, horizonColor() * 0.86 * (1.0 - T), haze * 0.9);
    return vec4(col, T);
}

// ---- Scud: low, ragged scraps racing along under the deck -------------------------------
// Torn streamers stretched out along the wind, moving faster than the deck above. A few drift
// by on any gray day; as rain sets in they thicken into a ragged lower layer.
float scudDensity(vec3 wp) {
    float y0 = scudBottomY(), y1 = y0 + 35.0;
    float h = (wp.y - y0) / (y1 - y0);
    if (h <= 0.0 || h >= 1.0) return 0.0;
    float t = frameTimeCounter * CLOUD_SPEED;
    vec2 xz = wp.xz - WIND_DIR * t * 9.0;
    vec2 aw = vec2(dot(xz, WIND_DIR), dot(xz, vec2(-WIND_DIR.y, WIND_DIR.x)));
    vec2 p = vec2(aw.x / 2.4, aw.y) / 48.0;
    float n = fbm2(p, 4);
    float patches = fbm2(xz / 900.0 + 3.1, 2);
    float cov = (0.63 + 0.20 * fogRain) * SCUD_CLOUDS * (1.0 - clearSky());   // gone on sunny days   // scattered on dry gray days, a ragged layer in rain
    float d = (n + (patches - 0.5) * 0.60) - (1.0 - cov * 0.95);
    d -= (1.0 - noise2(p * 3.3 + h * 1.7)) * 0.10;                 // ragged, torn edges
    d *= smoothstep(0.0, 0.35, h) * (1.0 - smoothstep(0.55, 1.0, h));
    return saturate(d * 5.0);
}

vec4 marchScud(vec3 rayOrigin, vec3 dir, float maxDist, float dither) {
    if (SCUD_CLOUDS <= 0.0) return vec4(0.0, 0.0, 0.0, 1.0);
    float y0 = scudBottomY(), y1 = y0 + 35.0;
    float t0, t1;
    if (abs(dir.y) < 1e-4) {
        if (rayOrigin.y < y0 || rayOrigin.y > y1) return vec4(0.0, 0.0, 0.0, 1.0);
        t0 = 0.0; t1 = 1e6;
    } else {
        float ta = (y0 - rayOrigin.y) / dir.y, tb = (y1 - rayOrigin.y) / dir.y;
        t0 = max(min(ta, tb), 0.0); t1 = max(ta, tb);
    }
    t1 = min(t1, min(maxDist, min(t0 + 1400.0, 3500.0)));
    if (t1 <= t0) return vec4(0.0, 0.0, 0.0, 1.0);
    // Steps of about 28 blocks: looking along the layer from inside it (flying at scud height, in rain
    // when it comes down), 10 steps across 1400 blocks turned the scud into white static over the far
    // sea. The count changes smoothly with the length, and the last step only counts its share.
    float stepsF = clamp((t1 - t0) / 28.0, 10.0, 48.0);
    int N = int(ceil(stepsF)) + 1;
    float ds = (t1 - t0) / stepsF;
    float t = t0 + ds * dither;
    float T = 1.0;
    vec3 col = vec3(0.0);
    // Scud sits in the deck's shadow: a darker, flatter gray than the deck above it
    vec3 light = horizonColor() * mix(0.34, 0.26, stormDeck());
    // The squalls near this stretch, looked up exactly per step
    float slen = t1 - t0;
    squallPrepare(rayOrigin, dir, t0, min(t1, t0 + float(SQUALL_VIEW)));
    for (int i = 0; i < N; i++) {
        vec3 sp = rayOrigin + dir * t;
        float d = scudDensity(sp);
        float sqHere = (d > 0.002 && DBG_SQUALL_CLOUD == 1) ? squallCloudFast(sp.xz) * squallViewFade(sp.xz) : 0.0;
        float part = clamp((t1 - t) / ds + 0.5, 0.0, 1.0);
        if (part <= 0.0) break;
        if (d > 0.002) {
            float a = (1.0 - exp(-d * 0.08 * ds * part)) * (1.0 - smoothstep(1200.0, 3500.0, t));
            // Under a squall's storm cloud, scud is dark too
            col += T * a * light * mix(1.0, 0.35, smoothstep(0.0, 0.5, sqHere));
            T *= 1.0 - a;
            if (T < 0.001) break;   // (stopping at 2% left faint rings where neighbouring rays stopped a step apart)
        }
        t += ds;
    }
    float haze = 1.0 - exp(-t0 / 2400.0);
    if (DBG_SQUALL_CLOUD == 1) haze *= 1.0 - 0.95 * squallCloudFast((rayOrigin + dir * t0).xz) * squallViewFade((rayOrigin + dir * t0).xz);
    col = mix(col, horizonColor() * 0.86 * (1.0 - T), haze * 0.9);
    return vec4(col, T);
}

// ---- A thin, higher layer far above the deck, seen through its gaps ----------------------
// Streaky altostratus drifting at an angle to the deck below, which gives the sky depth.
vec4 highClouds(vec3 rayOrigin, vec3 dir) {
    if (HIGH_CLOUDS <= 0.0 || dir.y <= 0.015) return vec4(0.0, 0.0, 0.0, 1.0);
    float H = cloudTopY() + 1100.0;
    vec2 xz = rayOrigin.xz + dir.xz * ((H - rayOrigin.y) / dir.y);
    const vec2 W2 = vec2(0.9928, 0.1197);     // about 40 degrees off the deck's wind
    xz -= W2 * frameTimeCounter * CLOUD_SPEED * 5.0;
    vec2 aw = vec2(dot(xz, W2), dot(xz, vec2(-W2.y, W2.x)));
    float n = fbm2(aw / vec2(1500.0, 380.0), 4);
    float sheet = fbm2(xz / 6000.0 + 1.7, 2);
    float d = smoothstep(0.40, 0.72, n + (sheet - 0.5) * 0.5) * 0.75 * HIGH_CLOUDS;
    d *= smoothstep(0.015, 0.10, dir.y) * (1.0 - 0.6 * fogRain);
    // A partly sunny day's sky: only these high wisps, a little fuller; gone on a fully sunny day
    float raw = skyClearRaw();
    d *= (1.0 + 0.8 * smoothstep(0.30, 0.50, raw)) * (1.0 - smoothstep(0.75, 0.95, raw));
    d = saturate(d);
    // Lit from above, a little brighter than the deck
    // (in sunshine they're bright white)
    return vec4(mix(horizonColor() * 1.02, horizonColor() * 1.3 + sunLight() * 0.35, clearSky()) * d, 1.0 - d);
}

// ---- Rain curtains: shafts of heavier rain hanging under distant cloud ---------------------
// Darker, streaky veils between the deck and the ground, a kilometer or more away, drifting
// with the clouds. A few show on any showery day; more as the rain sets in.
vec4 rainCurtains(vec3 rayOrigin, vec3 dir, float maxDist, float dither) {
    if (RAIN_CURTAINS <= 0.0 || dir.y > 0.16) return vec4(0.0, 0.0, 0.0, 1.0);
    float base = cloudBaseY();
    float t0 = 550.0, t1 = min(maxDist, 6500.0);
    if (dir.y > 0.0) t1 = min(t1, (base - rayOrigin.y) / dir.y);
    if (t1 <= t0) return vec4(0.0, 0.0, 0.0, 1.0);
    float time = frameTimeCounter * CLOUD_SPEED;
    float showery = (0.45 + 0.55 * smoothstep(0.05, 0.5, fogRain)) * RAIN_CURTAINS;
    vec2 perp = normalize(vec2(-dir.z, dir.x) + 1e-5);
    // Fixed steps, the same for every pixel: no screen-locked grain that swims when you look around
    const int N = 14;
    float T = 1.0;
    vec3 col = vec3(0.0);
    vec3 shade = horizonColor() * 0.36;
    float tPrev = t0;
    for (int i = 0; i < N; i++) {
        float f = (float(i) + 0.5) / float(N);
        float t = mix(t0, t1, f * f);
        float ds = max(t - tPrev, 120.0);
        tPrev = t;
        vec3 p = rayOrigin + dir * t;
        vec2 xz = p.xz - WIND_DIR * time * 3.5;
        float cell = fbm2(xz / 1300.0 + 4.7, 3);
        float shower = smoothstep(0.60 - 0.07 * showery, 0.71, cell) * min(showery, 1.5);
        if (shower <= 0.001) continue;
        // Fine vertical streaks, leaning a little with the wind, falling slowly
        float along = dot(xz, perp);
        float streak = noise2(vec2(along * 0.045 + p.y * 0.012, p.y * 0.003 + time * 0.08));
        float d = shower * (0.55 + 0.45 * streak);
        d *= 1.0 - smoothstep(base - 60.0, base, p.y);          // hangs from the cloud base
        d *= smoothstep(30.0, 90.0, p.y - 40.0) * 0.5 + 0.5;     // thins a little near the ground
        float a = 1.0 - exp(-d * 0.0018 * ds);
        col += T * a * shade;
        T *= 1.0 - a;
    }
    // Soft top: fade out above a few degrees instead of stopping at a line
    float fade = 1.0 - smoothstep(0.06, 0.16, dir.y);
    return vec4(col * fade, mix(1.0, T, fade));
}

// ---- Squall shafts: the downpour under a storm cell, a dark wall swallowing land and sea ----
// Seen from up to 6 km off, so you can watch one coming for a quarter of an hour: a slate-blue wall
// hanging from the cloud base, streaked with heavier sheets of rain sweeping down, darkest at its
// heart and paling to a ragged gray veil at its leading edge. SQUALL_DRAMA scales how dark and dense.
vec4 squallShafts(vec3 rayOrigin, vec3 dir, float maxDist, float dither) {
    if (pugetSqualls <= 0.0 || DBG_SQUALL_RAIN == 0) return vec4(0.0, 0.0, 0.0, 1.0);
    // Starts right at the camera so the downpour thickens smoothly with distance (starting farther out
    // left a clear bubble around you with a hard wall at its edge that things popped out of)
    const float RANGE = float(SQUALL_VIEW);   // how far off squalls can be seen (Squall View Distance)
    float t0 = 1.0, t1 = min(maxDist, RANGE);
    if (t1 <= t0) return vec4(0.0, 0.0, 0.0, 1.0);
    // The rain carries on at full strength right up into the cloud's base and fades out inside it, so the
    // wall hangs straight from the cloud (it used to stop 30 blocks short and thin out over the 60 below
    // that, leaving a gap however high the clouds were)
    float base = float(CLOUD_BASE) + 80.0;
    // Find the few squalls whose rain could touch this ray; none: nothing to do (most of the screen)
    // (only the stretch of ray below the top of the rain counts)
    float tTop = dir.y > 1e-4 ? (base - rayOrigin.y) / dir.y : t1;
    if (tTop <= t0) return vec4(0.0, 0.0, 0.0, 1.0);
    t1 = min(t1, tTop);                 // and all the steps go where the rain is
    squallPrepare(rayOrigin, dir, 0.0, t1);
    if (sqCount == 0) return vec4(0.0, 0.0, 0.0, 1.0);
    float time = pugetSquallClock / 20.0;
    // Seen from out in the open: an ominous slate blue-gray wall, darker than the bright haze behind it
    vec3 heart = horizonColor() * vec3(0.080, 0.092, 0.112) / max(SQUALL_DRAMA, 0.5);
    vec3 veil  = horizonColor() * 0.24;            // the paler ragged edge of falling rain
    // Seen from under the storm's cloud, where the sky and land have gone dark: the downpour turns into a
    // pale gray curtain hanging under the black cloud base, whitest where the rain is heaviest, so it
    // still swallows everything behind it instead of fading into the gloom as you get close
    float under = smoothstep(0.15, 0.75, squallCloud(rayOrigin.xz));
    vec3 paleHeart = horizonColor() * vec3(0.32, 0.336, 0.36);
    vec3 paleVeil  = horizonColor() * 0.224;
    // The curtains and sheets are shapes you see from the side. Looking up from under them they'd be
    // seen end-on, as parallel bands across the sky; from below a downpour is just an even gray
    float flatten = smoothstep(0.18, 0.50, dir.y);
    // Thick enough that things just inside the edge are already going
    float density = 0.045 * SQUALL_DRAMA;

    // Coarse steps, the same for every pixel (no screen grain), and wherever the squall's edge falls
    // between two of them, that stretch is measured finely: fixed coarse steps alone made the edge jump
    // from one step to the next, drawing rings around you
    const int N = 26;
    const int SUB = 8;
    float T = 1.0;
    vec3 col = vec3(0.0);
    float tPrev = t0;
    float sPrev = squallFieldFast((rayOrigin + dir * t0).xz);
    for (int i = 0; i < N; i++) {
        float f = (float(i) + 1.0) / float(N);
        // Looking up the stretch to the cloud is short: even steps. Otherwise bunched up close by
        float t = mix(t0, t1, pow(f, mix(2.0, 1.0, smoothstep(0.03, 0.15, dir.y))));
        vec3 pEnd = rayOrigin + dir * t;
        float sEnd = squallFieldFast(pEnd.xz);
        // A look at the middle of the step too: judged by its two ends alone, a corner or lobe of a
        // squall that the step cut across was skipped or smeared on some lines of sight and not their
        // neighbours (tested on my side: up to 39% wrong), which drew thin bright arcs across the wall
        float sMid = squallFieldFast((rayOrigin + dir * (0.5 * (tPrev + t))).xz);
        float sHi = max(max(sEnd, sPrev), sMid), sLo = min(min(sEnd, sPrev), sMid);
        if (sHi > 0.06) {
            bool edge = (sHi - sLo) > 0.03 || sLo < 0.40;
            // Inside the wall the rain changes slowly: three samples blended between the ends (no extra
            // lookups) instead of one, so the shading doesn't step from one ring of distance to the next
            // ...and wherever the step reaches up to where the rain darkens and thins into the cloud,
            // which changes quickly with height (one sample per step there drew horizontal bars)
            float yHi = max(rayOrigin.y + dir.y * tPrev, pEnd.y);
            bool upper = yHi > float(CLOUD_BASE) - 180.0;
            // Every step sampled the same way: mixing 3 and 8 samples per step left hard edges between
            // steps (at fixed heights, so horizontal bands); only the field lookups differ at an edge
            int n = SUB;
            float ds = (t - tPrev) / float(n);
            for (int j = 0; j < SUB; j++) {
                if (j >= n) break;
                float tj = tPrev + ds * (float(j) + 0.5);
                vec3 p = rayOrigin + dir * tj;
                if (p.y > base) continue;
                float sj = edge ? squallFieldFast(p.xz) : mix(sPrev, sEnd, (float(j) + 0.5) / float(n));
                if (sj <= 0.17) continue;
                // Close up, columns of heavier rain fixed in the world, each with sheets sweeping down;
                // past about 100 blocks an even wall (from afar they read as gray stripes)
                // Farther off, broad curtains of heavier and lighter rain hanging from the cloud: fixed in
                // the world, and wider the farther they are (about 110 blocks across at mid range, 600 far
                // out) so they always look a few degrees wide instead of thin stripes
                vec2 driftW = p.xz - SQUALL_VEL * pugetSquallClock * 0.6;
                float wMid = smoothstep(80.0, 250.0, tj) * (1.0 - smoothstep(1500.0, 3000.0, tj));
                float wFar = smoothstep(1500.0, 3000.0, tj);
                float curtain = 0.5;
                if (wMid > 0.0) curtain = mix(curtain, noise2(driftW * vec2(0.009, 0.006)), wMid);
                if (wFar > 0.0) curtain = mix(curtain, noise2(driftW * vec2(0.0016, 0.0011) + 7.3), wFar);
                curtain = mix(curtain, 0.5, flatten);
                float sheets = 0.72 * (0.70 + 0.60 * curtain);
                float tone = 0.86 + 0.28 * curtain;
                if (tj < 160.0) {
                    vec2 drift = p.xz - SQUALL_VEL * pugetSquallClock * 0.6;
                    float column = noise2(drift * 0.045);
                    // (no height in it: varying with height, it stacked into horizontal layers looking up)
                    float fall = noise2(drift * 0.018 + vec2(time * 0.30, -time * 0.22));
                    float bands = noise2(drift * 0.004);
                    float streak = 0.55 * column + 0.45 * fall;
                    float near = mix(0.45, 0.30, under) + mix(0.55, 0.75, under) * streak * (0.6 + 0.8 * bands);
                    sheets = mix(mix(near, 0.72, flatten), sheets, smoothstep(40.0, 160.0, tj));
                }
                // Full downpour a few dozen blocks inside the edge on every side, a little heavier toward the heart
                // The top isn't a flat lid: it reaches up raggedly (with the curtains) into the cloud's
                // sagging underside, thinning out over the last stretch, and darkens toward the cloud's
                // own color as it rises, so the rain pours out of the cloud instead of sitting under it
                // It reaches well up into the cloud (raggedly, with the curtains) and turns the cloud's own
                // near-black as it rises, so there's no top to see and no gap below the cloud
                // Toward the cloud the rain gradually thins away over a long stretch (raggedly, with the
                // curtains), so it dissolves up into whatever is above: dark cloud where there is cloud,
                // and no band or lid where the deck has a gap (darkening it to the cloud's color left a
                // dark band wherever there wasn't actually cloud there)
                float hTop = float(CLOUD_BASE) + 45.0 + 60.0 * (curtain - 0.5);
                float rise = smoothstep(float(CLOUD_BASE) - 110.0, float(CLOUD_BASE) + 10.0, p.y);
                // Full strength until just under the cloud, then thinning raggedly up into it, so the wall
                // stands all the way up and hides the sky behind it
                float thin = 1.0 - smoothstep(float(CLOUD_BASE) - 40.0, hTop, p.y);
                float d = smoothstep(0.20, 0.32, sj) * (0.7 + 0.3 * sj) * sheets * thin;
                // Only drop out at the very end of the range, after far rain has already faded into the
                // horizon haze (below): fading it out over distance drew a ring around you where the
                // shader stops, a round "wall" that had nothing to do with any squall
                float a = (1.0 - exp(-d * density * ds)) * (1.0 - smoothstep(RANGE * 0.60, RANGE, tj));
                // Dark at the heart, paler at the edges where the rain is lighter
                float core = smoothstep(0.25, 0.8, sj);
                vec3 shade = mix(mix(veil, heart, core), mix(paleVeil, paleHeart, core), under) * tone;
                shade = mix(shade, horizonColor() * 0.05, rise * 0.30);
                // Distance: far rain melts into the haze along the horizon, like distant land
                // (only partly: all the way, a distant wall took on the sky's own color and vanished against it)
                shade = mix(shade, horizonColor() * 0.86 * (1.0 - 0.6 * under), 0.55 * smoothstep(1000.0, RANGE * 0.9, tj));
                col += T * a * shade;
                T *= 1.0 - a;
            }
            if (T < 0.001) break;   // (stopping at 2% left faint rings where neighbouring rays stopped a step apart)
        }
        tPrev = t;
        sPrev = sEnd;
    }
    return vec4(col, T);
}

// Full sky for a view direction, including the cloud deck
vec3 overcastSky(vec3 rayOrigin, vec3 dir, float dither) {
    vec3 sky = skyGradient(dir);
    vec4 cl = marchClouds(rayOrigin, dir, 1e6, dither);
    // Drizzle softens the deck into the haze
    cl.rgb = mix(cl.rgb, horizonColor() * (1.0 - cl.a), rainAmount() * 0.35);
    vec4 high = highClouds(rayOrigin, dir);
    vec4 scud = marchScud(rayOrigin, dir, 1e6, dither);
    vec3 c = cl.rgb + cl.a * (high.rgb + high.a * sky);
    return scud.rgb + scud.a * c;
}
