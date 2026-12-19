// Uniforms provided by Iris. Unused ones are optimized away.
#ifndef PREVIEW
uniform mat4 gbufferModelView;
uniform mat4 gbufferModelViewInverse;
uniform mat4 gbufferProjection;
uniform mat4 gbufferProjectionInverse;
uniform vec3 cameraPosition;
uniform float frameTimeCounter;
uniform float rainStrength;
uniform float wetness;
uniform float sunAngle;
uniform float viewWidth;
uniform float viewHeight;
uniform float far;
uniform float near;
uniform int isEyeInWater;
uniform float blindness;
uniform float darknessFactor;
uniform ivec2 eyeBrightnessSmooth;
uniform int frameCounter;
uniform int worldTime;
uniform vec3 sunPosition;
#endif
uniform float pugetFog;    // Puget Drizzle: the marine layer's fog, 0 none to 1 thick
uniform float pugetClear;  // Puget Drizzle: how clear the sky is, 0 the gray deck to 1 a sunny day
uniform float snowyBiome;  // 1 where it snows instead of rains (shaders.properties)
uniform int biome_precipitation;   // Iris: 0 none, 1 rain, 2 snow where you are
uniform float fogRain;      // rainStrength, slowed down (shaders.properties)
