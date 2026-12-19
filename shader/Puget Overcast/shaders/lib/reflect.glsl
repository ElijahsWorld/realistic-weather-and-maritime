// ---- Reflective patches on sky-exposed ground (screen-space ray tracing) ---------------
// Small, scattered wet patches on flat open ground mirror whatever is already on screen
// (trees, buildings, hills); rays that leave the screen or find nothing reflect the sky.
// Needs colortex0, colortex1, depthtex0 and the camera matrices. Fragment shaders only.
#ifdef FRAGMENT_SHADER
#ifdef SHORE_FOAM_ENABLED
// Glass cover: is there glass above this spot's block column (seen in the last 5 minutes, within
// 48 blocks up)? Blends the four nearest columns so the wet look reaches half a block in under
// the edge of the glass and fades out there, instead of stopping at a hard line. 1 = open to the rain, 0 = under glass.
uniform usampler2D glassSampler;
float glassCovered(ivec2 col, int y) {
    uint v = texelFetch(glassSampler, glassSlot(col), 0).r;
    if (v == 0u || (v & 1023u) != glassTag(col)) return 0.0;
    if (glassAge(v) >= 300u) return 0.0;
    int gy = int((v >> 10) & 1023u) - 64;
    return (gy >= y && gy <= y + 48) ? 1.0 : 0.0;
}
// Glass near this spot, from the 5 x 5 block columns around it:
//   x = how much is under glass (0 = none, 0.5 at the edge of the glass, 1 = under it)
//   y = distance in blocks to the nearest glass overhead (0 under it, 9 if none within 2 blocks)
vec2 glassNear(vec3 worldPos) {
    ivec2 base = ivec2(floor(worldPos.xz));
    int y = int(floor(worldPos.y));
    float cov[25];
    float d = 9.0;
    for (int j = 0; j < 5; j++) for (int i = 0; i < 5; i++) {
        ivec2 col = base + ivec2(i - 2, j - 2);
        float k = glassCovered(col, y);
        cov[j * 5 + i] = k;
        if (k > 0.0) {
            vec2 off = max(abs(worldPos.xz - (vec2(col) + 0.5)) - 0.5, 0.0);
            d = min(d, length(off));
        }
    }
    if (d > 8.0) return vec2(0.0, 9.0);
    vec2 q = worldPos.xz - 0.5;
    ivec2 i0 = ivec2(floor(q)) - base + 2;   // 1 or 2 into the grid
    vec2 f = fract(q);
    float c = mix(mix(cov[i0.y * 5 + i0.x],       cov[i0.y * 5 + i0.x + 1],       f.x),
                  mix(cov[(i0.y + 1) * 5 + i0.x], cov[(i0.y + 1) * 5 + i0.x + 1], f.x), f.y);
    return vec2(c, d);
}
#endif
#ifdef REFLECT_PATCHES

vec3 viewPosAt(vec2 suv) {
    float d = texture(depthtex0, suv).r;
    vec4 vp = gbufferProjectionInverse * vec4(vec3(suv, d) * 2.0 - 1.0, 1.0);
    return vp.xyz / vp.w;
}

// Surface direction from neighbouring depths (picks the smoother side so block edges don't break it)
vec3 viewNormalAt(vec2 suv, vec3 vp) {
    vec2 px = 1.0 / vec2(viewWidth, viewHeight);
    vec3 r = viewPosAt(suv + vec2(px.x, 0.0)) - vp, l = vp - viewPosAt(suv - vec2(px.x, 0.0));
    vec3 u = viewPosAt(suv + vec2(0.0, px.y)) - vp, d = vp - viewPosAt(suv - vec2(0.0, px.y));
    vec3 dx = abs(r.z) < abs(l.z) ? r : l;
    vec3 dy = abs(u.z) < abs(d.z) ? u : d;
    vec3 n = normalize(cross(dx, dy));
    return dot(n, vp) > 0.0 ? -n : n;
}

// Where the patches are: fixed in the world, a few blocks across, more of them when wet
float patchMask(vec3 worldPos, float wet) {
    if (wet <= 0.0) return 0.0;                     // fully dry: no patches
    float cover = clamp(REFLECT_PATCHES * 1.4 * wet, 0.001, 0.9);
    float n = fbm2(worldPos.xz * 0.32, 3) + 0.25 * noise2(worldPos.xz * 2.1);
    // The noise is roughly normal (mean 0.56, spread 0.133): pick the cutoff for that coverage
    float threshold = 0.559 + 0.133 * log((1.0 - cover) / cover) / 1.702;
    return smoothstep(threshold, threshold + 0.03, n);
}

vec2 toScreen(vec3 vp) {
    vec4 c = gbufferProjection * vec4(vp, 1.0);
    return c.xy / c.w * 0.5 + 0.5;
}

// March the reflected ray across the screen. Returns rgb + 1 on a hit, or 0 alpha for sky.
vec4 traceScreen(vec3 origin, vec3 dir, float dither) {
    float stepLen = 0.15 + 0.25 * dither;
    vec3 pos = origin + dir * 0.05;
    for (int i = 0; i < 28; i++) {
        vec3 next = pos + dir * stepLen;
        vec2 suv = toScreen(next);
        if (any(lessThan(suv, vec2(0.0))) || any(greaterThan(suv, vec2(1.0))) || next.z > -near) break;
        vec3 scene = viewPosAt(suv);
        float behind = scene.z - next.z;           // > 0 once the ray has passed behind the scene
        if (behind > 0.0 && behind < stepLen * 2.0 + 0.3) {
            // Refine between the last two points
            vec3 a = pos, b = next;
            for (int k = 0; k < 5; k++) {
                vec3 m = (a + b) * 0.5;
                if (viewPosAt(toScreen(m)).z - m.z > 0.0) b = m; else a = m;
            }
            vec2 huv = toScreen(b);
            float kind = texture(colortex1, huv).a;
            if (kind > 0.1 && kind < 0.4) {          // your held item is only on screen, not in the world: look past it
                pos = next; stepLen *= 1.22; continue;
            }
            if (texture(colortex1, huv).b < 0.5) return vec4(0.0); // hit the (not yet drawn) sky
            vec2 edge = smoothstep(vec2(0.0), vec2(0.08), huv) * smoothstep(vec2(0.0), vec2(0.08), 1.0 - huv);
            return vec4(texture(colortex0, huv).rgb, edge.x * edge.y);
        }
        pos = next;
        stepLen *= 1.22;
    }
    return vec4(0.0);
}

// Adds the reflection to a sky-exposed block's colour
vec3 applyReflectPatches(vec3 color, vec2 suv, float open, float dither) {
    if (open <= 0.0) return color;
    vec3 vp = viewPosAt(suv);
    vec3 nView = viewNormalAt(suv, vp);
    vec3 nWorld = mat3(gbufferModelViewInverse) * nView;
    float flatness = smoothstep(0.92, 0.99, nWorld.y);
    if (flatness <= 0.0) return color;
    vec3 worldPos = (gbufferModelViewInverse * vec4(vp, 1.0)).xyz + cameraPosition;
    float wet = groundWetness();                    // patches shrink and fade as the ground dries
    // Only nearby puddles reflect: far out, at shallow angles, screen-traced reflections grab the wrong
    // things (ghostly copies of nearby trees) and each puddle is only a speck anyway
    float nearFade = 1.0 - smoothstep(24.0, 48.0, length(vp));
    float mask = patchMask(worldPos, wet) * flatness * open * nearFade;
    if (mask <= 0.001) return color;

    // Raindrop rings ripple the reflection and catch a little light on their crests
    vec2 fw = fwidth(worldPos.xz * 1.5);
    // Rings only where drops actually land: out in the open, up to the drip line. The wet look fades
    // half a block in under a roof, but no rings there.
    float ringOpen = smoothstep(0.95, 1.0, open);
    vec3 rings = rainRings(worldPos.xz, frameTimeCounter, rainStrength * (1.0 - snowyHere()) * ringOpen, max(fw.x, fw.y));
    vec3 n = normalize(nView + mat3(gbufferModelView) * vec3(rings.x, 0.0, rings.y));

    vec3 v = normalize(vp);
    vec3 r = reflect(v, n);
    vec3 rWorld = mat3(gbufferModelViewInverse) * r;
    // The reflected sky is the overcast one: dimmed toward the clouds' gray, not the bright clear sky
    vec3 sky = mix(skyGradient(vec3(rWorld.x, abs(rWorld.y), rWorld.z)), horizonColor() * 0.75, 0.6);
    vec4 hit = traceScreen(vp, r, dither);
    vec3 refl = mix(sky, hit.rgb, hit.a);

    float cosT = saturate(dot(-v, n));
    float fres = 0.02 + 0.98 * pow(1.0 - cosT, 5.0);
    float strength = (0.18 + 0.82 * fres) * wet * REFLECT_STRENGTH;
    color *= mix(1.0, 0.75, mask);                  // the wet patch itself is a little darker
    color = mix(color, refl, saturate(strength) * mask);
    return color + sky * rings.z * 0.10 * mask;      // faint bright crests on the rings
}

#endif
#endif
