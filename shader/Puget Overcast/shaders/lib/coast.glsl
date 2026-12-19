// Coast map lookups and the ocean-shore test, shared by the water and the pass that builds the
// ocean map. Needs SHORE_FOAM_ENABLED (the coast map is written with the shoreline map).
#ifndef COAST_GLSL
#define COAST_GLSL
uniform usampler2D coastSampler;
bool coastLand(ivec2 cell) {
    uint v = texelFetch(coastSampler, coastSlot(cell), 0).r;
    if (v == 0u || (v >> 12) != coastTag(cell)) return false;
    uint seen = (v & 4095u) - 1u;
    return (roofNow() + 3600u - seen) % 3600u < 300u;
}
// Ocean shores only: sea-level water that opens up straight out from the shore. Looks out in
// eight directions across the coast map, works out which way the nearby land lies, and asks
// whether the water facing away from it runs on for 40+ blocks. Across a river you hit the far
// bank and a pond is closed all round; out from a beach, cove or island you reach the open sea.
float oceanShore(vec3 surf) {
    if (abs(surf.y - SEA_SURFACE) > 0.6) return 0.0;               // puddles, ponds, hill lakes
    float reach[8];
    vec2 landVec = vec2(0.0);
    float farOpen = 0.0;
    for (int k = 0; k < 8; k++) {
        float a = float(k) * 0.7854;
        vec2 dir = vec2(cos(a), sin(a));
        float r = 44.0, rf = 52.0;
        bool hitNear = false;
        for (int st = 1; st <= 13; st++) {
            vec2 p = surf.xz + dir * (float(st) * 4.0);
            if (coastLand(coastCell(ivec2(floor(p))))) {
                if (!hitNear) { r = min(float(st) * 4.0 - 4.0, 44.0); hitNear = true; }
                if (st >= 3) { rf = float(st) * 4.0 - 4.0; break; }
            }
        }
        reach[k] = r;
        landVec += dir * (44.0 - r);
        // Past the nearby docks, piers and rocks: does this direction open onto open water?
        farOpen += smoothstep(36.0, 50.0, rf);
    }
    // Tucked in among docks and rocks but open to the sea beyond: still the sea. A river is only
    // open along its channel (two directions), a pond in none.
    float pocket = smoothstep(2.2, 3.2, farOpen);
    float L = length(landVec);
    if (L < 0.001) return pocket;
    vec2 away = -landVec / L;
    float open = 0.0;
    for (int k = 0; k < 8; k++) {
        float a = float(k) * 0.7854;
        float facing = clamp(dot(vec2(cos(a), sin(a)), away) * 1.4, 0.0, 1.0);
        open = max(open, smoothstep(24.0, 40.0, reach[k]) * facing);
    }
    return max(open * smoothstep(10.0, 30.0, L), pocket);
}

#endif
