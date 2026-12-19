// ---- The night sky: stars, the Milky Way and the aurora -------------------------------------------
// Only on clear nights, and only as dark as the sky gets: the City Glow setting brightens the sky
// near the horizon and washes out the fainter stars and the Milky Way (at 0 you see them all).
// The stars turn with the sky, around the same pole the sun's path turns around.
// The aurora comes from Puget Drizzle (how strong tonight is for the region's latitude, and which
// way the pole lies); it hangs over the poleward horizon, green curtains with purple tops.

uniform float pugetAurora;   // Puget Drizzle: tonight's aurora, 0 none to 1 a strong display
uniform float pugetPole;     // 1 the north pole (toward -Z), -1 the south (toward +Z)
uniform float pugetStarGain; // Puget Drizzle: the region's air, -0.5 damp and hazy to +0.5 bone dry (0 without it)

// The sky's turning frame: u follows the sun, a is the pole its path turns around
void skyFrame(out vec3 u, out vec3 v, out vec3 a) {
    u = sunDirWorld();
    vec3 a0 = normalize(vec3(0.0, 0.5, 0.866));
    a = normalize(a0 - u * dot(a0, u));
    v = cross(a, u);
}

// Stars in a 3D grid of cells around the sky: at most one per cell, at a random spot, of a random
// brightness. limit: the faintest star still seen (0 to 1, higher hides more)
float starField(vec3 p, float scale, float limit) {
    vec3 q = p * scale;
    vec3 c = floor(q);
    float h = hash13(c);
    float mag = hash13(c + 17.3);   // 0 faint, 1 bright
    if (mag < limit) return 0.0;
    vec3 at = c + 0.15 + 0.7 * vec3(h, hash13(c + 5.1), hash13(c + 9.7));
    float d = length(q - at);
    float core = exp(-d * d * 25.0);
    float b = pow((mag - limit) / max(1.0 - limit, 1e-3), 2.0);
    return core * (0.15 + 2.4 * b);
}

vec3 nightSky(vec3 dir, float dither) {
    float night = 1.0 - smoothstep(0.0, 0.25, skyDay());
    if (night <= 0.0 || dir.y <= 0.0) return vec3(0.0);
    float clearNight = smoothstep(0.2, 0.8, skyClearRaw()) * night * weatherDim();
    float aurora = pugetAurora * night * smoothstep(0.1, 0.6, skyClearRaw());
    if (clearNight <= 0.001 && aurora <= 0.001) return vec3(0.0);
    vec3 col = vec3(0.0);
    float up = saturate(dir.y);
    // City glow lights the low sky most: stars fade toward the horizon, more with more glow
    float glow = CITY_GLOW * (1.0 - 0.6 * up);
    float extinction = smoothstep(0.0, 0.18, up);   // thick air at the horizon dims everything
    if (clearNight > 0.001) {
        vec3 u, v, a;
        skyFrame(u, v, a);
        vec3 p = vec3(dot(dir, u), dot(dir, v), dot(dir, a));
        // Stars: the city glow raises the faintest you can see
        float limit = mix(0.55, 0.97, saturate(glow / 2.0));
        float s = starField(p, 220.0, limit) + 0.6 * starField(p + 3.7, 360.0, mix(0.75, 0.995, saturate(glow / 2.0)));
        float twinkle = 0.75 + 0.25 * sin(frameTimeCounter * 3.0 + hash13(floor(p * 220.0)) * 40.0);
        vec3 starCol = mix(vec3(0.75, 0.85, 1.0), vec3(1.0, 0.9, 0.75), hash13(floor(p * 220.0) + 3.0));
        col += starCol * s * twinkle * 0.02;
        // The Milky Way: a soft band across the sky with a dark rift along it, only far from city lights
        vec3 galN = normalize(vec3(0.45, 0.6, -0.66));
        float b = dot(p, galN);
        float band = exp(-b * b / 0.018);
        float n = fbm2(vec2(atan(p.z, p.x) * 6.0, b * 20.0), 4);
        float rift = 1.0 - 0.7 * exp(-pow((b + 0.02) / 0.025, 2.0)) * smoothstep(0.35, 0.7, n);
        float mw = band * (0.45 + 0.75 * n) * rift * (1.0 - smoothstep(0.2, 1.2, glow));
        // and the faint fuzz of countless stars in it
        float fuzz = starField(p + 11.0, 700.0, 0.6) * band;
        col += vec3(0.85, 0.85, 1.0) * (mw * 0.0045 + fuzz * 0.006) * (1.0 - smoothstep(0.3, 1.5, glow));
        col *= clearNight * (1.0 + clamp(pugetStarGain, -0.9, 1.0));   // dry air shows more, damp air less
    }
    if (aurora > 0.001) {
        // Toward the pole: north is -Z in Minecraft
        vec2 h = normalize(dir.xz + 1e-5);
        float toward = -h.y * pugetPole;
        float face = smoothstep(-0.2, 0.7, toward);
        float az = atan(h.x, -h.y * pugetPole);
        float el = asin(saturate(dir.y));
        float t = frameTimeCounter;
        // The curtain's lower edge waves along the horizon and drifts; rays run up from it
        float base = 0.10 + 0.05 * pugetAurora + 0.04 * sin(az * 3.0 + t * 0.05) + 0.025 * sin(az * 7.0 - t * 0.09);
        float above = el - base;
        float curtain = smoothstep(-0.015, 0.01, above) * exp(-max(above, 0.0) / (0.10 + 0.12 * pugetAurora));
        float rays = 0.45 + 0.55 * pow(noise2(vec2(az * 22.0 + t * 0.15, t * 0.05)), 2.0);
        float folds = 0.5 + 0.5 * noise2(vec2(az * 4.0 - t * 0.03, 2.0));
        float shimmer = 0.85 + 0.15 * sin(t * 1.3 + az * 9.0);
        float glowA = curtain * rays * folds * shimmer * face;
        vec3 green = vec3(0.15, 1.0, 0.45), purple = vec3(0.55, 0.20, 0.75);
        vec3 ac = mix(green, purple, smoothstep(0.03, 0.22, above));
        col += ac * glowA * aurora * 0.022 * (1.0 - 0.4 * saturate(CITY_GLOW / 2.0));
    }
    return col * extinction * 1.3;
}
