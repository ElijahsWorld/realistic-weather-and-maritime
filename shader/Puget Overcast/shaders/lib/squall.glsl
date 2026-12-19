// Squalls: heavy storm cells drifting across the world from the southwest, from Puget Drizzle.
// The mod runs this exact same math (same hashes, same clock) to rain on you when a cell reaches
// you, so a shaft you watch rolling in is the one that soaks you. Without the mod both values are
// 0 and there are no squalls.
#ifndef SQUALL_GLSL
#define SQUALL_GLSL
uniform float pugetSqualls;      // how stormy it's allowed to get (0 = no squalls)
uniform float pugetSquallClock;  // the storm clock: world game time in ticks, wrapped every 64 days

uint sqH(uint v) {
    v ^= v >> 16u; v *= 0x7feb352du; v ^= v >> 15u; v *= 0x846ca68bu; v ^= v >> 16u;
    return v;
}
uint sqHash(int a, int b, int c, int d) { return sqH(uint(a) ^ sqH(uint(b) ^ sqH(uint(c) ^ sqH(uint(d))))); }
float sqU(uint h) { return float(h >> 8u) / 16777216.0; }
// A squall's outline isn't a clean ellipse: a few slow lobes bulge and pull in around it, turning over
// the squall's life. Returns how far out the edge reaches in this direction (about 0.7 to 1.3).
// The mod has the same function (Squalls.lobe).
float sqLobe(float a, float b, vec3 phase) {
    float th = atan(b, a);
    // broad lobes, then finer bumps and notches on top so the edge looks ragged, not smooth
    return 1.0 + 0.16 * sin(3.0 * th + phase.x) + 0.10 * sin(5.0 * th + phase.y) + 0.06 * sin(8.0 * th + phase.z)
         + 0.055 * sin(13.0 * th + 1.7 * phase.x + phase.y) + 0.025 * sin(21.0 * th + 2.3 * phase.y - phase.z);
}
vec3 sqPhases(int ux, int uz, int e, float ph) {
    const float TAU = 6.2831853;
    return vec3(TAU * sqU(sqHash(ux, uz, e, 7)) + TAU * 0.6 * ph,
                TAU * sqU(sqHash(ux, uz, e, 8)) - TAU * 0.9 * ph,
                TAU * sqU(sqHash(ux, uz, e, 9)) + TAU * 1.3 * ph);
}

const vec2 SQUALL_VEL = vec2(0.075, -0.10);    // blocks per tick: about 2.5 a second, toward the northeast
const vec2 SQUALL_DIR = vec2(0.6, -0.8);
const float SQUALL_GRID = 2250.0;             // a squall every 2,250 blocks or so
const float SQUALL_LIFE = 96000.0;              // ticks from a cell building up to dying out (80 minutes; 16 lives per 64-day wrap)

// ---- The squall table ------------------------------------------------------------------------
// Everything about the squalls near you that's the same for every pixel (where each one is, how big,
// how strong, its outline's lobes, pre-worked into sines and cosines) is worked out once a frame by a
// tiny pass (prepare) into a 13 x 13 table of cells around you, about 29 km across. Every lookup after
// that just reads the table: no hashing, and the ragged outline is a few multiplies instead of an
// arctangent and five sines. The shapes are exactly the same as working it all out from scratch.
// Rows per cell: 0 = center.xy (drifting coordinates), radius, rain strength (0 = no squall)
//                1 = cloud strength, cos/sin of lobe phase 1, cos of phase 2
//                2 = sin 2, cos/sin 3, cos 4      3 = sin 4, cos/sin 5
const int SQT = 6;            // cells either side of yours
const int SQW = 2 * SQT + 1;  // 13
#ifndef PUGET_IRIS_SHIFT
#define PUGET_IRIS_SHIFT
// Past 30,000 blocks from 0,0 Iris quietly moves cameraPosition back by a multiple of 30,000 blocks
// (to keep its numbers small). The mod tells us where you really are, so we can work out that jump
// and keep squalls and the far land on the same spots the mod uses.
uniform float pugetPlayerX, pugetPlayerZ;
vec2 irisShift() { return round((cameraPosition.xz - vec2(pugetPlayerX, pugetPlayerZ)) / 30000.0) * 30000.0; }
#endif
// The squall pattern repeats every 64 cells (144,000 blocks), and the mod works from your position
// wrapped to that (pugetSqPosX/Z). The gap between that and Iris's camera position is always a
// whole multiple of 6,000 blocks, so round to it (which also soaks up a third-person camera offset).
uniform float pugetSqPosX, pugetSqPosZ;
uniform float pugetSquallHere;   // the mod's own reading of the squall where you stand
vec2 sqWrapFix() {
    return round((vec2(pugetSqPosX, pugetSqPosZ) - cameraPosition.xz) / 6000.0) * 6000.0;
}
vec2 sqShiftNow() { return SQUALL_VEL * pugetSquallClock - sqWrapFix(); }
ivec2 sqCamCell() { return ivec2(floor((cameraPosition.xz - sqShiftNow()) / SQUALL_GRID)); }

// Work out one cell's entry (the prepare pass)
vec4 squallTableEntry(int idx, int row) {
    ivec2 c = sqCamCell() + ivec2(idx % SQW - SQT, idx / SQW - SQT);
    int ux = c.x & 63, uz = c.y & 63;
    float clock = pugetSquallClock;
    float lt = clock / SQUALL_LIFE + sqU(sqHash(ux, uz, 0, 1));
    float ep = floor(lt);
    float ph = lt - ep;
    int e = int(ep) % 96;
    float h0 = sqU(sqHash(ux, uz, e, 2));
    float amp = pugetSqualls > 0.0 ? smoothstep(h0, h0 + 0.015, pugetSqualls) : 0.0;   // the slider picks how many squalls; each comes at full strength
    float env = smoothstep(0.0, 0.10, ph) * (1.0 - smoothstep(0.82, 1.0, ph));   // builds in 8 min, full for an hour, fades over 14
    float q = amp * env;
    if (row == 0) {
        if (q <= 0.0) return vec4(0.0);
        vec2 center = (vec2(c) + 0.25 + 0.5 * vec2(sqU(sqHash(ux, uz, e, 3)), sqU(sqHash(ux, uz, e, 4)))) * SQUALL_GRID;
        float r = 400.0 + 350.0 * sqU(sqHash(ux, uz, e, 5));
        return vec4(center, r, q * (0.75 + 0.25 * sqU(sqHash(ux, uz, e, 6))));
    }
    vec3 P = sqPhases(ux, uz, e, ph);
    float p4 = 1.7 * P.x + P.y, p5 = 2.3 * P.y - P.z;
    if (row == 1) return vec4(q, cos(P.x), sin(P.x), cos(P.y));
    if (row == 2) return vec4(sin(P.y), cos(P.z), sin(P.z), cos(p4));
    return vec4(sin(p4), cos(p5), sin(p5), 0.0);
}

#ifndef SQUALL_TABLE_WRITER
uniform sampler2D squallTableSampler;

vec2 cmul(vec2 p, vec2 q) { return vec2(p.x * q.x - p.y * q.y, p.x * q.y + p.y * q.x); }
// sqLobe, from the table's sines and cosines: sin(k t + p) = Im(z^k) cos p + Re(z^k) sin p
float sqLobeT(float a, float b, int idx) {
    float L = length(vec2(a, b));
    vec2 z = L > 1e-6 ? vec2(a, b) / L : vec2(1.0, 0.0);
    vec4 r1 = texelFetch(squallTableSampler, ivec2(idx, 1), 0);
    vec4 r2 = texelFetch(squallTableSampler, ivec2(idx, 2), 0);
    vec4 r3 = texelFetch(squallTableSampler, ivec2(idx, 3), 0);
    vec2 z2 = cmul(z, z), z3 = cmul(z2, z), z5 = cmul(z3, z2), z8 = cmul(z5, z3), z13 = cmul(z8, z5), z21 = cmul(z13, z8);
    return 1.0 + 0.16 * (z3.y * r1.y + z3.x * r1.z) + 0.10 * (z5.y * r1.w + z5.x * r2.x)
               + 0.06 * (z8.y * r2.y + z8.x * r2.z) + 0.055 * (z13.y * r2.w + z13.x * r3.x)
               + 0.025 * (z21.y * r3.y + z21.x * r3.z);
}
int sqIndex(ivec2 cell, ivec2 cam) {
    ivec2 rel = cell - cam;
    if (abs(rel.x) > SQT || abs(rel.y) > SQT) return -1;
    return (rel.y + SQT) * SQW + rel.x + SQT;
}

// x: how hard a squall is raining at this spot right now (0 to 1; the mod uses the same number)
// y: the squall's storm cloud: exactly the rain's outline at the front and sides (so the dark
//    cloud's edge is the rain's edge), trailing out behind into the wide, dark rainy deck
vec2 squallField2(vec2 xz) {
    if (pugetSqualls <= 0.0) return vec2(0.0);
    vec2 q = xz - sqShiftNow();
    ivec2 g = ivec2(floor(q / SQUALL_GRID));
    ivec2 cam = sqCamCell();
    float best = 0.0, broad = 0.0;
    for (int dz = -1; dz <= 1; dz++) {
        for (int dx = -1; dx <= 1; dx++) {
            int idx = sqIndex(g + ivec2(dx, dz), cam);
            if (idx < 0) continue;
            vec4 C = texelFetch(squallTableSampler, ivec2(idx, 0), 0);
            if (C.w <= 0.0) continue;
            vec2 d = q - C.xy;
            float along = dot(d, SQUALL_DIR), across = dot(d, vec2(0.8, 0.6));
            float a = along / C.z * (along > 0.0 ? 1.3 : 1.0);    // a little sharper at the leading edge
            float b = across / (C.z * 1.5);                        // about 1.5 times as wide as it is deep
            float lobe = sqLobeT(a, b, idx);
            best = max(best, (1.0 - smoothstep(0.45, 1.0, sqrt(a * a + b * b) / lobe)) * C.w);
            float a2 = along > 0.0 ? a : along / (C.z * 2.2);
            float qC = texelFetch(squallTableSampler, ivec2(idx, 1), 0).x;
            broad = max(broad, (1.0 - smoothstep(0.62, 0.94, sqrt(a2 * a2 + b * b) / lobe)) * qC);
        }
    }
    return vec2(best, broad);
}
float squallField(vec2 xz) { return squallField2(xz).x; }
float squallCloud(vec2 xz) { return squallField2(xz).y; }
// How hard it's pouring at a spot, on the same curve that builds the visible wall: 0 outside the wall,
// then full a few dozen blocks in. The mod uses the same curve (Squalls.pour) for the rain, so the fog
// and the downpour start right where the wall does.
float squallPour(vec2 xz) { return smoothstep(0.20, 0.32, squallField(xz)); }
// The storm's shadow on the ground: land under a squall's cloud goes gloomy, darkest under the rain,
// so you can watch the darkness sweep across the land ahead of the downpour. 1 = no shadow.
float squallGloom(vec2 xz) {
    if (pugetSqualls <= 0.0) return 1.0;
    vec2 f = squallField2(xz);
    return 1.0 - min(0.85, (0.30 * f.y + 0.35 * f.x) * SQUALL_DRAMA);
}

// ---- Along one ray ------------------------------------------------------------------------------
// Once per ray: list the few squalls whose rain or dark ring could touch it, then each lookup along
// the ray checks only those.
const int SQ_MAX = 20;
int sqCellI[SQ_MAX];     // table index
vec4 sqCellA[SQ_MAX];    // xy: center, z: radius, w: rain strength
float sqCellQ[SQ_MAX];   // cloud strength
int sqCount = 0;
vec2 sqShift = vec2(0.0);

float sqSegDist(vec2 p, vec2 a, vec2 b) {
    vec2 ab = b - a;
    float h = clamp(dot(p - a, ab) / max(dot(ab, ab), 1e-6), 0.0, 1.0);
    return length(p - a - ab * h);
}

// The stretch of ray from tA to tB (at most about 5 km long)
void squallPrepare(vec3 origin, vec3 dir, float tA, float tB) {
    sqCount = 0;
    if (pugetSqualls <= 0.0) return;
    sqShift = sqShiftNow();
    vec2 qa = origin.xz + dir.xz * tA - sqShift, qb = origin.xz + dir.xz * tB - sqShift;
    ivec2 g = ivec2(floor(0.5 * (qa + qb) / SQUALL_GRID));
    ivec2 cam = sqCamCell();
    // Nearest first, so if there are more squalls about than there's room for, the far ones drop off
    for (int ring = 0; ring <= 4; ring++)
    for (int dz = -4; dz <= 4; dz++) {
        for (int dx = -4; dx <= 4; dx++) {
            if (max(abs(dx), abs(dz)) != ring) continue;
            int idx = sqIndex(g + ivec2(dx, dz), cam);
            if (idx < 0) continue;
            vec4 C = texelFetch(squallTableSampler, ivec2(idx, 0), 0);
            if (C.w <= 0.0) continue;
            if (sqSegDist(C.xy, qa, qb) > C.z * 4.2) continue;   // its rain or dark ring can't reach this ray
            if (sqCount < SQ_MAX) {
                sqCellI[sqCount] = idx; sqCellA[sqCount] = C;
                sqCellQ[sqCount] = texelFetch(squallTableSampler, ivec2(idx, 1), 0).x;
                sqCount++;
            }
        }
    }
}

// The same as squallCloud, plus a wider ring of dark storm cloud around each squall (the cloud deck)
float squallCloudFast(vec2 xz) {
    vec2 q = xz - sqShift;
    float best = 0.0;
    for (int i = 0; i < SQ_MAX; i++) {
        if (i >= sqCount) break;
        vec4 C = sqCellA[i];
        vec2 d = q - C.xy;
        float along = dot(d, SQUALL_DIR), across = dot(d, vec2(0.8, 0.6));
        float a = along / C.z * (along > 0.0 ? 1.3 : 1.0);
        float b = across / (C.z * 1.5);
        // far outside the dark ring: nothing to work out
        if (a * a + b * b > 8.5) continue;   // (the trailing deck reaches to about 2.9, the ring 2.8)
        float lobe = sqLobeT(a, b, sqCellI[i]);
        float a2 = along > 0.0 ? a : along / (C.z * 2.2);
        best = max(best, (1.0 - smoothstep(0.62, 0.94, sqrt(a2 * a2 + b * b) / lobe)) * sqCellQ[i]);
        best = max(best, 0.90 * (1.0 - smoothstep(1.0, 2.0, sqrt(a * a + b * b) / lobe)) * sqCellQ[i]);
    }
    return best;
}

// The same as squallField, for points along the prepared ray
float squallFieldFast(vec2 xz) {
    vec2 q = xz - sqShift;
    float best = 0.0;
    for (int i = 0; i < SQ_MAX; i++) {
        if (i >= sqCount) break;
        vec4 C = sqCellA[i];
        vec2 d = q - C.xy;
        float along = dot(d, SQUALL_DIR), across = dot(d, vec2(0.8, 0.6));
        float a = along / C.z * (along > 0.0 ? 1.3 : 1.0);
        float b = across / (C.z * 1.5);
        float e2 = a * a + b * b;
        if (e2 > 2.0) continue;    // beyond even the farthest lobe (1.40): no rain here
        best = max(best, (1.0 - smoothstep(0.45, 1.0, sqrt(e2) / sqLobeT(a, b, sqCellI[i]))) * C.w);
    }
    return best;
}
#endif
#endif
