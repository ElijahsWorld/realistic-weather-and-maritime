#ifndef FARLAND_GLSL
#define FARLAND_GLSL
#ifdef FRAGMENT_SHADER
// ---- Far land: the explored world past your render distance ------------------------------
// Puget Drizzle remembers the land you've explored (one sample per 8 x 8 blocks: ground height,
// color, water) and hands the 4 km around you to the pack as a 1024 x 1024 texture. Past the edge
// of the loaded world, rays march over that height map, so distant hills and coastlines stand up
// out of the haze. Without the mod (or where you haven't been) the flat far world shows as before.
//   red: (height + 64) / 2, 0 = nothing recorded; green, blue: color (RGB 565); alpha: 1 water, 0.5 land
uniform sampler2D pugetFarTerrain;
uniform float pugetFar;          // 1 when the map is there (overworld, mod installed)
uniform float pugetFarOriginX;   // world x, z of the map's corner
uniform float pugetFarOriginZ;
uniform float pugetFarMaxY;      // highest ground on the map

const float FL_N = 1024.0;
const float FL_CELL = 8.0;
const float FL_RANGE = 3700.0;   // how far out the map reaches, keeping clear of its edges

bool farLandOn() {
    #ifdef FAR_LAND
        return pugetFar > 0.5;
    #else
        return false;
    #endif
}

// The four map heights around world point xz (gather order: (0,1) (1,1) (1,0) (0,0)) and where xz
// sits between them. Unrecorded samples sit a few blocks under sea level, so explored land slopes down
// into the flat far world at its edges. (They used to sit exactly where the march stops looking, so
// over unexplored sea each pixel's rounding decided whether it "hit" ground: white static.)
#ifndef PUGET_IRIS_SHIFT
#define PUGET_IRIS_SHIFT
// Past 30,000 blocks from 0,0 Iris quietly moves cameraPosition back by a multiple of 30,000 blocks
// (to keep its numbers small). The mod tells us where you really are, so we can work out that jump
// and keep squalls and the far land on the same spots the mod uses.
uniform float pugetPlayerX, pugetPlayerZ;
vec2 irisShift() { return round((cameraPosition.xz - vec2(pugetPlayerX, pugetPlayerZ)) / 30000.0) * 30000.0; }
#endif
vec4 flHeights(vec2 xz, out vec2 f, out vec2 cell) {
    vec2 p = (xz - (vec2(pugetFarOriginX, pugetFarOriginZ) + irisShift())) / FL_CELL - 0.5;
    cell = floor(p);
    f = p - cell;
    if (any(lessThan(cell, vec2(0.0))) || any(greaterThan(cell, vec2(FL_N - 2.0)))) return vec4(SEA_SURFACE - 4.0);
    vec4 r = textureGather(pugetFarTerrain, (cell + 1.0) / FL_N, 0);
    vec4 h = r * 510.0 - 64.0;
    return mix(vec4(SEA_SURFACE - 4.0), h, step(vec4(0.5 / 255.0), r));
}
float flHeight(vec2 xz) {
    vec2 f, c;
    vec4 g = flHeights(xz, f, c);
    return mix(mix(g.w, g.z, f.x), mix(g.x, g.y, f.x), f.y);
}

// Distance along dir to the far land, starting at tStart, or -1 if the ray misses it (goes over
// the top, out past the map, or down to the flat far world at sea level)
float farLandHit(vec3 origin, vec3 dir, float tStart) {
    if (!farLandOn()) return -1.0;
    float hd = length(dir.xz);
    if (hd < 1e-4) return -1.0;
    float tEnd = FL_RANGE / hd;
    float top = pugetFarMaxY;
    if (dir.y > 0.0) tEnd = min(tEnd, (top - origin.y) / dir.y);
    else if (origin.y > top) tStart = max(tStart, (origin.y - top) / -dir.y);
    if (dir.y < 0.0) tEnd = min(tEnd, (origin.y - (SEA_SURFACE - 1.0)) / -dir.y);
    if (tEnd <= tStart) return -1.0;
    float t = tStart;
    vec3 p = origin + dir * t;
    if (p.y < flHeight(p.xz)) return t;
    float prev = t;
    for (int i = 0; i < 110; i++) {
        prev = t;
        t = min(t * 1.028 + 4.0, tEnd);
        p = origin + dir * t;
        if (p.y < flHeight(p.xz)) {
            // Narrow down where the ray met the ground
            float a = prev, b = t;
            for (int k = 0; k < 6; k++) {
                float m = 0.5 * (a + b);
                vec3 q = origin + dir * m;
                if (q.y < flHeight(q.xz)) b = m; else a = m;
            }
            return b;
        }
        if (t >= tEnd) break;
    }
    return -1.0;
}

// Where a sky pixel's ray should start looking for far land: just inside the edge of the loaded world
float farLandStart(vec3 dir) {
    return far * 0.9 / max(length(dir.xz), 1e-4);
}

// Ground color, normal and how watery it is at world point xz
void farLandSurface(vec2 xz, out vec3 albedo, out vec3 n, out float water) {
    vec2 f, cell;
    vec4 g = flHeights(xz, f, cell);
    float dhx = mix(g.z - g.w, g.y - g.x, f.y) / FL_CELL;
    float dhz = mix(g.x - g.w, g.y - g.z, f.x) / FL_CELL;
    n = normalize(vec3(-dhx, 1.0, -dhz));
    albedo = vec3(0.0);
    water = 0.0;
    float wsum = 0.0;
    ivec2 c0 = ivec2(cell);
    for (int i = 0; i < 4; i++) {
        ivec2 o = ivec2(i & 1, i >> 1);
        ivec2 q = clamp(c0 + o, ivec2(0), ivec2(int(FL_N) - 1));
        vec4 t = texelFetch(pugetFarTerrain, q, 0);
        float w = (o.x == 1 ? f.x : 1.0 - f.x) * (o.y == 1 ? f.y : 1.0 - f.y);
        if (t.a < 0.25) {
            // Unrecorded: the flat far world's dark wet land
            albedo += vec3(0.30, 0.34, 0.27) * w;
            wsum += w;
            continue;
        }
        int v = (int(t.g * 255.0 + 0.5) << 8) | int(t.b * 255.0 + 0.5);
        vec3 c = vec3(float((v >> 11) & 31) / 31.0, float((v >> 5) & 63) / 63.0, float(v & 31) / 31.0);
        albedo += c * w;
        water += step(0.75, t.a) * w;
        wsum += w;
    }
    albedo /= max(wsum, 1e-4);
    water /= max(wsum, 1e-4);
}
#endif
#endif
