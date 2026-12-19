// Tonemap, cool muted grade, film grain and a soft vignette
#include "/lib/settings.glsl"
#include "/lib/uniforms.glsl"
#include "/lib/common.glsl"

#ifdef VERTEX_SHADER
out vec2 uv;
void main() { uv = gl_MultiTexCoord0.xy; gl_Position = ftransform(); }
#endif

#ifdef FRAGMENT_SHADER
in vec2 uv;
uniform sampler2D colortex0;
layout(location = 0) out vec4 outColor;

void main() {
    vec3 c = texture(colortex0, uv).rgb;
    vec2 d = uv - 0.5;
    c *= 1.0 - dot(d, d) * 0.55 * VIGNETTE;
    c = gradeColor(c);
    float g = hash12(gl_FragCoord.xy + fract(frameTimeCounter * 7.3) * 431.0) - 0.5;
    c += g * 0.022 * FILM_GRAIN;
    // Always a touch of invisible dither (about one shade either way), even with film grain off: the
    // screen only has 256 shades per color, and smooth dark gradients (a squall's rain wall fading
    // into the cloud) otherwise come out as flat terraces with hard edges
    float tri = hash12(gl_FragCoord.xy) + hash12(gl_FragCoord.xy + 71.3) - 1.0;
    c += tri / 255.0;
    outColor = vec4(c, 1.0);
}
#endif
