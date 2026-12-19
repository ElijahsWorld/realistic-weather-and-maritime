#ifndef SHADOW_GLSL
#define SHADOW_GLSL
// ---- Sun shadows (sunny days only) -------------------------------------------------------
// A shadow map from the sun, used when Puget Drizzle clears the sky. The map is squeezed toward the
// middle so shadows near you are sharp and those far off are still there, softer.
const int shadowMapResolution = 2048; //[1024 2048 3072 4096]
const float shadowDistance = 160.0;   //[96.0 128.0 160.0 192.0 256.0]
const bool shadowHardwareFiltering = true;
// The sun's path leans south, as it does at Puget Sound's latitude (it never climbs straight overhead)
const float sunPathRotation = -30.0;

vec3 distortShadow(vec3 p) {
    float f = length(p.xy) * 0.88 + 0.12;
    return vec3(p.xy / f, p.z * 0.25);
}

#if defined FRAGMENT_SHADER && !defined SHADOW_PASS
uniform mat4 shadowModelView;
uniform mat4 shadowProjection;
uniform sampler2DShadow shadowtex1;   // solid things only: water and glass don't cast shadows

// How much sun reaches this point: 1 in the open, 0 in shadow. Past the shadow map, and wherever
// the map can't say, sky light stands in (open ground gets sun, under roofs doesn't).
// playerPos: relative to the camera; n: world normal; skyLm: sky light 0 to 1
float sunShadow(vec3 playerPos, vec3 n, float skyLm) {
    float skyGate = smoothstep(0.80, 0.97, skyLm);
    #ifndef SUN_SHADOWS
        return skyGate;
    #else
        float dist = length(playerPos);
        vec3 p = playerPos + n * (0.05 + dist * 0.004);
        vec4 sp = shadowProjection * (shadowModelView * vec4(p, 1.0));
        sp.xyz = distortShadow(sp.xyz / sp.w);
        vec3 uvz = sp.xyz * 0.5 + 0.5;
        float fade = max(smoothstep(shadowDistance * 0.75, shadowDistance * 0.95, dist),
                         float(any(lessThan(uvz.xy, vec2(0.001))) || any(greaterThan(uvz.xy, vec2(0.999)))));
        if (fade >= 1.0) return skyGate;
        float texel = 1.0 / float(shadowMapResolution);
        float z = uvz.z - 0.0002;
        // On a partly sunny day the high clouds veil the sun, so shadow edges blur (a wider, 8-tap
        // spread, the same for every pixel so nothing shimmers) and shadows don't go as dark
        float pc = partlyCloudy();
        float spread = mix(0.6, 2.6, pc);
        float s = 0.0;
        s += texture(shadowtex1, vec3(uvz.xy + vec2(-0.6, -0.6) * spread * texel, z));
        s += texture(shadowtex1, vec3(uvz.xy + vec2( 0.6, -0.6) * spread * texel, z));
        s += texture(shadowtex1, vec3(uvz.xy + vec2(-0.6,  0.6) * spread * texel, z));
        s += texture(shadowtex1, vec3(uvz.xy + vec2( 0.6,  0.6) * spread * texel, z));
        if (pc > 0.01) {
            s += texture(shadowtex1, vec3(uvz.xy + vec2(-1.0,  0.0) * spread * texel, z - 0.0001));
            s += texture(shadowtex1, vec3(uvz.xy + vec2( 1.0,  0.0) * spread * texel, z - 0.0001));
            s += texture(shadowtex1, vec3(uvz.xy + vec2( 0.0, -1.0) * spread * texel, z - 0.0001));
            s += texture(shadowtex1, vec3(uvz.xy + vec2( 0.0,  1.0) * spread * texel, z - 0.0001));
            s *= 0.125;
        } else s *= 0.25;
        s = mix(s, 1.0, 0.22 * pc);
        // Deep inside, where no sky reaches (caves), no sun even if the map shows a gap
        s *= smoothstep(0.3, 0.6, skyLm);
        return mix(s, skyGate, fade);
    #endif
}
#endif
#endif
