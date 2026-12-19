// Puget Overcast settings. Each line's [list] becomes a slider in the shader menu.

// Clouds
#define CLOUD_BASE 260 //[120 140 150 160 170 180 190 200 220 240 260]
#define CLOUD_THICKNESS 220 //[80 100 120 150 180 220]
#define CLOUD_COVERAGE 0.50 //[0.00 0.10 0.20 0.30 0.40 0.50 0.60 0.70 0.75 0.80 0.85 0.90 0.95 1.00]
#define CLOUD_STEPS 48 //[12 16 24 32 48]
#define CLOUD_SPEED 1.5 //[0.0 0.5 1.0 1.5 2.0 3.0]
#define CLOUD_DARKNESS 1.6 //[0.6 0.8 1.0 1.2 1.4 1.6 1.8 2.0 2.25 2.5]
#define CLOUD_GLOW 3.0 //[0.0 0.5 1.0 1.5 2.0 2.5 3.0]
#define SCUD_CLOUDS 1.0 //[0.0 0.5 1.0 1.5 2.0]
#define HIGH_CLOUDS 1.0 //[0.0 0.5 1.0 1.5]
#define STORM_DECK 1.0 //[0.0 0.5 1.0 1.5]
#define HORIZON_LIGHT 0.0 //[0.0 0.5 1.0 1.5 2.0]
#define RAIN_CURTAINS 0.0 //[0.0 0.5 1.0 1.5 2.0]
#define SQUALL_VIEW 2500 //[1500 2000 2500 3000 4000 5000]
#define SQUALL_DRAMA 2.0 //[0.5 0.75 1.0 1.25 1.5 2.0]

// Fog and mist
#define MIST_DENSITY 0.0 //[0.0 0.5 1.0 1.5 2.0 3.0]
#define VALLEY_FOG 3.0 //[0.0 0.5 1.0 1.5 2.0 3.0]
#define VALLEY_FOG_LEVEL 90 //[56 60 63 66 70 75 80 90 100]
#define FAR_LAND                     // explored land past render distance, from Puget Drizzle
#define FAR_LAND_COLOR 0.0 //[0.0 0.1 0.2 0.3 0.5 0.75 1.0]
#define FAR_LAND_HAZE 900 //[400 600 900 1200 1500 2000 3000 4000]
#define VALLEY_FOG_DAYTIME 0.05 //[0.00 0.05 0.10 0.20 0.35 0.50 0.75 1.00]
#define FOG_COLOR 0.8 //[0.6 0.7 0.8 0.9 1.0 1.1 1.2 1.3 1.4]

// Water and wind
#define WATER_ROUGHNESS 0.5 //[0.0 0.5 0.75 1.0 1.25 1.5 2.0]
#define SHORE_FOAM_ENABLED
#define OCEAN_SWELLS
#ifdef OCEAN_SWELLS
    #ifdef SHORE_FOAM_ENABLED
        #define SWELLS_ACTIVE
    #endif
#endif
#define SWELL_HEIGHT 1.0 //[0.5 0.75 1.0 1.25 1.5 2.0]
#define SWELL_WHITECAPS 0.75 //[0.0 0.25 0.5 0.75 1.0 1.5 2.0]
//#define FOAM_ALL_SIDES
#define SHORE_FOAM 0.5 //[0.0 0.25 0.5 0.75 1.0 1.25 1.5 2.0]
#define SHORE_FOAM_WIDTH 8.0 //[0.5 0.75 1.0 1.5 2.0 3.0 4.0 5.0 6.0 7.0 8.0]
#define WHITECAPS 0.5 //[0.0 0.5 1.0 1.5 2.0]
#define WIND_STRENGTH 1.0 //[0.0 0.5 1.0 1.5 2.0]
#define DRIZZLE_OPACITY 0.45 //[0.20 0.30 0.45 0.60 0.80 1.00]
#define WET_SURFACES
#define WET_STRENGTH 2.0 //[0.5 0.75 1.0 1.25 1.5 2.0]
#define EXPOSED_DARKEN 0.20 //[0.0 0.05 0.10 0.15 0.20 0.25 0.30 0.40]
#define EXPOSED_SATURATION 1.20 //[1.00 1.05 1.10 1.15 1.20]
#define REFLECT_PATCHES 0.50 //[0.0 0.05 0.10 0.15 0.20 0.30 0.40 0.50]
#define REFLECT_STRENGTH 1.0 //[0.5 0.75 1.0 1.25 1.5]

// Puget Sound weather: the pack's own drizzle schedule, on top of real server rain

// Light
#define SUN_SHADOWS                  // real shadows on sunny days (Puget Drizzle's Salish Sea weather)
#define SUN_STRENGTH 1.0 //[0.5 0.75 1.0 1.25 1.5 2.0]
#define DAY_BRIGHTNESS 0.6 //[0.6 0.8 1.0 1.2 1.4]
#define NIGHT_BRIGHTNESS 1.0 //[0.5 1.0 1.5 2.0 3.0]
#define CITY_GLOW 1.0 //[0.0 0.5 1.0 1.5 2.0]
#define BLUE_HOUR 1.0 //[0.0 0.5 0.75 1.0 1.25 1.5]
#define SUNRISE_DELAY 30 //[0 15 30 45 60 75 90]
#define BLOCKLIGHT_STRENGTH 0.50 //[0.50 0.75 1.00 1.25 1.50]

// Color grade
#define EXPOSURE 0.8 //[0.6 0.8 1.0 1.2 1.4 1.6]
#define SATURATION 0.90 //[0.60 0.70 0.80 0.85 0.90 1.00 1.10]
#define COOL_TINT 2.0 //[0.0 0.5 1.0 1.5 2.0]
#define FILM_GRAIN 0.0 //[0.0 0.2 0.4 0.7 1.0 2.0]
#define VIGNETTE 1.5 //[0.0 0.5 1.0 1.5]

// Shoreline map size (blocks): 128 wide, 64 tall, centred on the camera
#define SHORE_VOXEL_SIZE ivec3(128, 64, 128)
#define SHORE_VOXEL_HALF ivec3(64, 32, 64)

// Temporary troubleshooting view: 1 = red over anything treated as sky, 2 = green where cloud or rain is laid over land
#define DEBUG_VIEW 0 //[0 1 2 3]
// Troubleshooting switches: turn single layers off to see which one something comes from
#define DBG_SQUALL_RAIN 1 //[0 1]
#define DBG_SQUALL_CLOUD 1 //[0 1]
#define DBG_CLOUD_DECK 1 //[0 1]
#define DBG_SQUALL_FOG 1 //[0 1]
#define DBG_RAIN_FULL_RES 0 //[0 1]
