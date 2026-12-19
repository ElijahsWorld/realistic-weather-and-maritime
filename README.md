# Realistic Weather and Maritime + Puget Overcast

Weather from real places around the world for **Minecraft Java 26.4** (Fabric), and an overcast
shader pack made to go with it.

Pick a region (Puget Sound, Southeast Alaska, London, Hokkaido, Hudson Bay, the Drake Passage, Lukla
in Nepal, the Atacama Desert, and 20 more) and your world gets that place's weather: its seasons,
temperatures, gray skies or sunshine, wet spells and dry breaks, drizzle, downpours, snow, squalls
and fog, all driven by real climate normals.

<!-- Screenshots go here. Drag images into this file on GitHub to add them. -->

## What's in here

| Folder | What it is |
|---|---|
| [`realistic-weather-and-maritime/`](realistic-weather-and-maritime) | **Realistic Weather and Maritime**, the Fabric mod (client-side only) |
| [`shader/Puget Overcast/`](shader/Puget%20Overcast) | **Puget Overcast**, the Iris shader pack |

Ready-to-play downloads (the mod jar, the shader zip and an installer) are on the
[Releases](../../releases) page.

## Realistic Weather and Maritime (the mod)

- **28 regions**, sorted from grayest to sunniest, each based on a real place's climate.
- **Seasons**: a month is 8 Minecraft days. Pick the month or lock it (Puget Sound in November
  rains nearly every day; in July it's sunny). Southern regions have their seasons flipped, and
  tropical ones have wet and dry seasons.
- **Temperature** from each region's monthly normals, the time of day, the sky, and the biome and
  height you're at. Below 32°F (0°C) rain turns to snow. Shown in °F or °C.
- **Forecasts**: a 10-day forecast and a full 96-day year, with highs and lows, rain and snow totals,
  morning fog and squall times.
- **Squalls**: storm cells you can see coming across the landscape, with gusts and downpours (or
  snow squalls) when they reach you.
- **Particle rain and snow** that blows with the wind, real rain sounds mixed by how hard it's
  raining and whether you're under a roof, and birds and ambience by biome.
- **A ship's clock** with the date, temperature and weather advisories, a held lantern that lights
  your way and sways in the wind, plus stars, the Milky Way and auroras that depend on the region.
- **Client-side only**: it changes what you see and hear, not the world, so it works on servers and
  Realms without anyone else installing it. Press **J** in game for the settings.

## Puget Overcast (the shader pack)

Low, heavy stratocumulus decks, maritime mist, valley fog that burns off by afternoon, choppy water
with whitecaps, wet ground and puddle rings in the rain. It works on its own, and with the mod it
follows the region: fog, squalls, clear skies, stars and snow all match the weather the mod makes.

## Installing

You need Minecraft Java **26.4** with **Fabric Loader 0.20.1** or newer, plus:

- [Fabric API](https://modrinth.com/mod/fabric-api)
- [Sodium](https://modrinth.com/mod/sodium) and [Iris](https://modrinth.com/mod/iris) (for the shader pack)

Then:

1. Put `realistic-weather-and-maritime-x.y.z.jar` in your `mods` folder.
2. Put `Puget Overcast vX.zip` (zipped, don't unzip it) in your `shaderpacks` folder and choose it in
   Video Settings > Shader Packs. If it won't load, set Graphics API to "Prefer OpenGL".

On Windows you can use the installer from the Releases page instead. It sets everything up as its
own installation in the official Minecraft Launcher. It's an unsigned script, so Windows will warn
you before running it.

## Building the mod

1. Install a Java 25 JDK.
2. Download Iris 1.12.4 for Minecraft 26.4 from [Modrinth](https://modrinth.com/mod/iris) and put the
   jar in `realistic-weather-and-maritime/libs/` (the mod compiles against it but doesn't include it).
3. In `realistic-weather-and-maritime/`, run `gradlew build` (or `./gradlew build` on macOS and Linux).
4. The jar is in `realistic-weather-and-maritime/build/libs/`.

The shader pack needs no building: zip the contents of `shader/Puget Overcast/` (so `shaders/` is at
the top of the zip) and drop it in your `shaderpacks` folder.

## Made with Claude

I designed this project, and I directed and tested every part of it. The code and most of the text
were written by Claude, Anthropic's AI model, from my requests and feedback. I'm sharing it so
other people can enjoy it, change it and build on it.

## License

The code, shaders, textures and text in this repository are released into the public domain under
[CC0 1.0](LICENSE). Use them for anything, no credit needed.

**The exception is the sound files**, which come from [Pixabay](https://pixabay.com) and stay under
the Pixabay Content License. See [NOTICE.md](NOTICE.md) for details.

Minecraft is a trademark of Mojang. This project isn't affiliated with or endorsed by Mojang or
Microsoft.
