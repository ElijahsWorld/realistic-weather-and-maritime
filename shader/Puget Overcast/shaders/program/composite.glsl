// After water and rain: fog the translucent surfaces (water, glass) by their distance
#include "/lib/settings.glsl"
#include "/lib/uniforms.glsl"
#include "/lib/common.glsl"
#include "/lib/clouds.glsl"
#include "/lib/fog.glsl"
#include "/lib/farsea.glsl"

#ifdef VERTEX_SHADER
out vec2 uv;
void main() { uv = gl_MultiTexCoord0.xy; gl_Position = ftransform(); }
#endif

#ifdef FRAGMENT_SHADER
in vec2 uv;
uniform sampler2D colortex0;
uniform sampler2D depthtex0;
uniform sampler2D depthtex1;
uniform sampler2D colortex4;
uniform sampler2D colortex1;
uniform sampler2D colortex5;
uniform sampler2D colortex6;
uniform sampler2D colortex7;

/* RENDERTARGETS: 0 */
layout(location = 0) out vec4 outColor;
// The cloud-darkness reading the deferred pass keeps (see fogMatchState there)
layout(r32f) uniform image2D fogState;

void main() {
    vec3 color = texture(colortex0, uv).rgb;
    float d0 = texture(depthtex0, uv).r;
    float d1 = texture(depthtex1, uv).r;
    // Water is found by its own marker as well as by depth: seen through stained glass (which records
    // the depth behind it), the depths alone would miss it and leave it unfogged
    vec4 waterMark = texture(colortex6, uv);
    bool waterHere = waterMark.g > 0.5;
    // Stained glass has its own layer (laid on at the end), so a depth gap that's only glass isn't
    // something to fog here: what's behind it was fogged already
    vec4 glassL = texture(colortex7, uv);
    if (waterHere || (d0 < d1 && glassL.a < 0.01)) {
        vec4 vp = gbufferProjectionInverse * vec4(vec3(uv, d0) * 2.0 - 1.0, 1.0);
        vec3 playerPos = mat3(gbufferModelViewInverse) * (vp.xyz / vp.w);
        float dist = waterHere ? waterMark.r : length(playerPos);
        vec3 dir = normalize(playerPos);
        float dither = ign(gl_FragCoord.xy);
        if (isEyeInWater == 1) {
            color = applyWaterFog(color, dist);
        } else {
            // Same fog tint as the land, so distant water darkens with the clouds like everything else
            float m = imageLoad(fogState, ivec2(0)).r;
            fogSkyMatch = m > 0.0 ? m : 1.0;
            float eyeSky = float(eyeBrightnessSmooth.y) / 240.0;
            // The squall's shadow sweeping across the sea, like the land
            if (waterHere) color *= squallGloom(cameraPosition.xz + dir.xz * dist);
            fogOutdoors = indoorsNear(dist);
            color = applyAirFog(color, cameraPosition, dir, dist, smoothstep(0.2, 0.9, eyeSky), dither, false);
            // At the edge of the world: over the ocean, fade into the sea carrying on to the horizon
            // (not the pale horizon sky, which showed as a white band with the chunk steps in it)
            // The squall's rain between you and this water, measured out to the water's own surface,
            // per pixel (borrowing the earlier pass's measurement, taken out to whatever lay behind the
            // water at half resolution, made blocky patches under distant squalls)
            vec4 haze = squallShafts(cameraPosition, dir, dist, dither);
            float edge = smoothstep(far * 0.72, far * 0.98, dist);
            if (edge > 0.0) {
                vec3 target = skyGradient(vec3(dir.x, max(dir.y, 0.0) * 0.5, dir.z)) * fogSkyMatch;
                float tL = farLandHit(cameraPosition, dir, dist);
                if (tL > 0.0) target = farLandSeen(cameraPosition, dir, tL, dither, haze.a);
                else {
                    float o = seaBelow(cameraPosition, dir);
                    if (o > 0.0) target = mix(target, farSeaSeen(cameraPosition, dir, dither, haze.a), o);
                }
                color = mix(color, target, edge);
            }
            // ...laid over the water, so the sea is swallowed by the downpour like the land
            color = mix(color, color * haze.a + haze.rgb, fogOutdoors);
        }
    }
    // Stained glass over the finished scene (water, fog and haze included), so it tints all of it.
    // The glass itself sits out in the fog too: fog and the squall's rain between you and the pane are
    // laid over the pane, so far-off panes fade into the gray instead of glowing through it
    if (glassL.a > 0.001 && isEyeInWater == 0) {
        vec4 vg = gbufferProjectionInverse * vec4(vec3(uv, d0) * 2.0 - 1.0, 1.0);
        vec3 pg = mat3(gbufferModelViewInverse) * (vg.xyz / vg.w);
        float gd = length(pg);
        vec3 gdir = pg / max(gd, 1e-4);
        float gdither = ign(gl_FragCoord.xy);
        float m = imageLoad(fogState, ivec2(0)).r;
        fogSkyMatch = m > 0.0 ? m : 1.0;
        float eyeSkyG = smoothstep(0.2, 0.9, float(eyeBrightnessSmooth.y) / 240.0);
        // The fog is a blend toward fixed colors, so two runs (black and white) give how much of the
        // pane gets through and what the fog adds
        fogOutdoors = min(smoothstep(0.15, 0.6, float(eyeBrightnessSmooth.y) / 240.0), indoorsNear(gd));   // glass in a room you're in stays clear
        vec3 add = applyAirFog(vec3(0.0), cameraPosition, gdir, gd, eyeSkyG, gdither, false);
        vec3 keep = applyAirFog(vec3(1.0), cameraPosition, gdir, gd, eyeSkyG, gdither, false) - add;
        vec4 hazeG = squallShafts(cameraPosition, gdir, gd, gdither);
        vec3 gl = glassL.rgb * keep + glassL.a * add;
        glassL.rgb = mix(gl, gl * hazeG.a + glassL.a * hazeG.rgb, fogOutdoors);
    }
    color = color * (1.0 - glassL.a) + glassL.rgb;
    // The rain and drizzle drops, over everything, last
    vec4 rainL = texture(colortex5, uv);
    color = color * (1.0 - rainL.a) + rainL.rgb;
    #if DEBUG_VIEW == 1
    {
        vec4 vq = gbufferProjectionInverse * vec4(vec3(uv, d0) * 2.0 - 1.0, 1.0);
        vec3 pq = mat3(gbufferModelViewInverse) * (vq.xyz / vq.w);
        float wy = cameraPosition.y + pq.y;
        vec3 tint;
        if (d0 < d1) {
            vec3 nq = normalize(cross(dFdx(pq), dFdy(pq)));
            tint = abs(nq.y) > 0.5 ? vec3(0.0, 1.0, 1.0) : vec3(0.1, 0.2, 1.0);   // water top / water side
        } else if (texture(colortex1, uv).b < 0.5) tint = vec3(1.0, 0.0, 0.0);      // sky
        else tint = wy < SEA_SURFACE - 0.1 ? vec3(1.0, 0.0, 1.0) : vec3(1.0, 0.9, 0.0); // land below / above sea
        color = mix(color, tint, 0.55);
    }
    #elif DEBUG_VIEW == 3
    {
        // Indoors check. Green: treated as indoors (no weather fog). Red: outdoors (full weather fog).
        // Bar at the top middle: the mod's roof reading (white across = roof over you, empty = open sky).
        vec4 vq = gbufferProjectionInverse * vec4(vec3(uv, d0) * 2.0 - 1.0, 1.0);
        vec3 pq = mat3(gbufferModelViewInverse) * (vq.xyz / vq.w);
        if (texture(colortex1, uv).b >= 0.5) {
            float skyLm = texture(colortex1, uv).r;
            float eyeSkyD = float(eyeBrightnessSmooth.y) / 240.0;
            float o = min(smoothstep(0.15, 0.6, max(skyLm, eyeSkyD)), indoorsNear(length(pq)));
            color = mix(color, mix(vec3(0.1, 1.0, 0.2), vec3(1.0, 0.1, 0.1), o), 0.5);
        }
        vec2 px = gl_FragCoord.xy - vec2(viewWidth * 0.5 - 100.0, 0.0);
        float top = viewHeight - px.y;
        if (px.x >= 0.0 && px.x < 200.0 && top < 24.0) color = px.x < 200.0 * pugetRoof ? vec3(1.0) : vec3(0.05);
    }
    #elif DEBUG_VIEW == 2
    {
        // Squall footprint: paints the ground where the shader thinks each squall is.
        // Red: where the mod rains on you (squallPour > 0). Yellow: the faint outer edge of the wall.
        // Blue: the trailing dark deck. A white dot marks the ground straight below you.
        vec4 vq = gbufferProjectionInverse * vec4(vec3(uv, d0) * 2.0 - 1.0, 1.0);
        vec3 pq = mat3(gbufferModelViewInverse) * (vq.xyz / vq.w);
        if (texture(colortex1, uv).b >= 0.5) {
            vec2 wxz = cameraPosition.xz + pq.xz;
            vec2 f = squallField2(wxz);
            float pour = squallPour(wxz);
            vec3 tint = pour > 0.0 ? vec3(1.0, 0.1, 0.1) : f.x > 0.06 ? vec3(1.0, 0.9, 0.0) : f.y > 0.05 ? vec3(0.2, 0.4, 1.0) : vec3(-1.0);
            if (tint.x >= 0.0) color = mix(color, tint, 0.45 + 0.4 * pour);
            if (length(pq.xz) < 0.6) color = vec3(1.0);
        }
        // Check boxes at the top middle. Left: what the mod says where you stand. Right: what the shader works
        // out for the same spot. Red: in the downpour. Yellow: at the edge. Gray: no squall. They should
        // match. The bar under them is green when the mod is sending your position (black: it isn't).
        vec2 px = gl_FragCoord.xy - vec2(viewWidth * 0.5 - 80.0, 0.0);   // top middle, clear of the minimap
        float top = viewHeight - px.y;
        if (px.x >= 0.0 && px.x < 160.0 && top < 80.0) {
            float v = px.x < 80.0 ? pugetSquallHere : squallField(cameraPosition.xz);
            color = smoothstep(0.20, 0.32, v) > 0.0 ? vec3(1.0, 0.1, 0.1) : v > 0.06 ? vec3(1.0, 0.9, 0.0) : vec3(0.35);
            if (abs(px.x - 80.0) < 2.0) color = vec3(0.0);
        } else if (px.x >= 0.0 && px.x < 160.0 && top < 92.0) {
            color = (pugetSqPosX != 0.0 || pugetSqPosZ != 0.0) ? vec3(0.1, 0.9, 0.2) : vec3(0.0);
        }
    }
    #endif
    outColor = vec4(color, 1.0);
}
#endif
