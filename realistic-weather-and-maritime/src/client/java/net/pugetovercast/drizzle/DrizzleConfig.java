package net.pugetovercast.drizzle;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.concurrent.ThreadLocalRandom;

import net.fabricmc.loader.api.FabricLoader;

/**
 * Settings live in config/puget_drizzle.properties (created on first launch).
 * They can be changed in game from the Realistic Weather and Maritime screen (J by default), which saves here.
 */
public final class DrizzleConfig {
	private DrizzleConfig() {}

	static RainMode mode = RainMode.FORECAST;
	static Region region = Region.SOUTHEAST_ALASKA;
	static double alwaysHeaviness = 0.6;
	static boolean worldRain = false;
	public static boolean particleRain = true;
	static double particleDensity = 1.0;
	static double windStrength = 1.0;
	static double wetMin = 2.0, wetMax = 4.0;
	static double dryMin = 1.0, dryMax = 2.0;
	static double heavyMin = 0.45, heavyMax = 0.90;
	static double variability = 0.35;
	static double changeMinutes = 2.0;
	static boolean customSounds = true;
	static double soundVolume = 1.0;
	static boolean natureSounds = true;
	static double natureVolume = 1.0;
	static double squallFrequency = 0.4;
	// The calendar: the month moves on from monthOffset, or stays at lockedMonth while locked
	static int monthOffset = 0;
	static boolean monthLocked = false;
	static int lockedMonth = 10;
	public static boolean boatWaves = true;
	public static double cameraSway = 1.0;
	public static boolean shipsClock = true;
	public static int clockCorner = 0;          // 0 bottom right, 1 bottom left, 2 top right, 3 top left
	public static boolean celsius = false;      // temperature on the date plate in °C instead of °F
	public static boolean advisories = true;    // marine and land weather advisories under the clock
	public static boolean farLand = true;       // record explored land for the shader's distant hills
	public static double clockSize = 1.0;       // 1 = about 8% of the window's height
	public static double clockOffset = 2.0;     // hours added to the clock (2: you wake at 8 AM, dark around 9 PM)
	static long seed;

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("puget_drizzle.properties");
	}

	static void load() {
		Properties p = new Properties();
		Path file = file();
		if (Files.exists(file)) {
			try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
				p.load(r);
			} catch (IOException ignored) {
			}
		}
		// Older versions had enabled=true/false instead of a rain mode
		RainMode legacy = "false".equalsIgnoreCase(p.getProperty("enabled", "true").trim()) ? RainMode.GAME : RainMode.FORECAST;
		mode = RainMode.parse(p.getProperty("rain_mode"), legacy);
		region = Region.parse(p.getProperty("region"));
		alwaysHeaviness = number(p, "always_drizzle_heaviness", 0.6, 0.05, 1.0);
		worldRain = Boolean.parseBoolean(p.getProperty("show_world_rain", "false").trim());
		wetMin = number(p, "wet_spell_days_min", 2.0, 0.25, 30.0);
		wetMax = number(p, "wet_spell_days_max", 4.0, 0.25, 30.0);
		dryMin = number(p, "dry_spell_days_min", 1.0, 0.1, 600.0);
		dryMax = number(p, "dry_spell_days_max", 2.0, 0.1, 600.0);
		heavyMin = number(p, "drizzle_heaviness_min", 0.45, 0.05, 1.0);
		heavyMax = number(p, "drizzle_heaviness_max", 0.90, 0.05, 1.0);
		variability = number(p, "variability", 0.35, 0.0, 1.0);
		changeMinutes = number(p, "change_minutes", 2.0, 0.5, 20.0);
		particleRain = Boolean.parseBoolean(p.getProperty("particle_rain", "true").trim());
		particleDensity = number(p, "particle_density", 1.0, 0.1, 3.0);
		windStrength = number(p, "wind_strength", 1.0, 0.0, 3.0);
		customSounds = Boolean.parseBoolean(p.getProperty("real_rain_sounds", "true").trim());
		soundVolume = number(p, "rain_sound_volume", 1.0, 0.0, 2.0);
		natureSounds = Boolean.parseBoolean(p.getProperty("nature_sounds", "true").trim());
		natureVolume = number(p, "nature_volume", 1.0, 0.0, 2.0);
		squallFrequency = number(p, "squall_frequency", 0.4, 0.0, 1.0);
		monthOffset = (int) number(p, "month_offset", 0, 0, 11);
		monthLocked = Boolean.parseBoolean(p.getProperty("month_locked", "false").trim());
		lockedMonth = (int) number(p, "locked_month", 10, 0, 11);
		boatWaves = Boolean.parseBoolean(p.getProperty("boat_waves", "true").trim());
		cameraSway = number(p, "camera_sway", 1.0, 0.0, 1.5);
		shipsClock = Boolean.parseBoolean(p.getProperty("ships_clock", "true").trim());
		clockSize = number(p, "ships_clock_size", 1.0, 0.5, 2.0);
		clockOffset = number(p, "ships_clock_offset_hours", 2.0, -6.0, 6.0);
		advisories = Boolean.parseBoolean(p.getProperty("weather_advisories", "true").trim());
		celsius = p.getProperty("temperature_unit", "F").trim().equalsIgnoreCase("C");
		farLand = Boolean.parseBoolean(p.getProperty("far_land", "true").trim());
		String corner = p.getProperty("ships_clock_corner", "bottom_right").trim().toLowerCase();
		clockCorner = switch (corner) {
			case "bottom_left" -> 1;
			case "top_right" -> 2;
			case "top_left" -> 3;
			default -> 0;
		};
		try {
			seed = Long.parseLong(p.getProperty("seed", "").trim());
		} catch (NumberFormatException e) {
			seed = newSeed();
		}
		save();
	}

	static long newSeed() {
		return ThreadLocalRandom.current().nextLong(1L, 1_000_000_000_000L);
	}

	static void save() {
		String out = String.join("\n",
				"# Realistic Weather and Maritime settings. Easiest to change in game: press J (rebind it in Controls).",
				"# If you edit this file by hand, restart Minecraft afterwards.",
				"# Each wet spell and dry spell picks a random value between its min and max.",
				"# Middle values come up most often, like real weather.",
				"",
				"# forecast = follow the Puget Sound forecast (squalls can come during wet spells)",
				"# squalls  = mostly dry, with squalls marching through often",
				"# always   = drizzle nonstop at always_drizzle_heaviness",
				"# clear    = no rain on your screen, even if the world is raining",
				"# game     = the mod stays out of it and you see the world's own weather",
				"rain_mode=" + mode.id,
				"# Weather region: southeast_alaska (always gray) or salish_sea (sunny dry days). Picking one in game",
				"# fills in the forecast settings below with that region's weather.",
				"region=" + region.id,
				"always_drizzle_heaviness=" + alwaysHeaviness,
				"# Also show the world's own rain on top of the forecast (true / false).",
				"# Off means only the forecast decides, so dry breaks stay dry even when the world is raining.",
				"show_world_rain=" + worldRain,
				"",
				"# How long each drizzly stretch lasts, in Minecraft days",
				"wet_spell_days_min=" + wetMin,
				"wet_spell_days_max=" + wetMax,
				"",
				"# How long each break between wet spells lasts, in Minecraft days",
				"dry_spell_days_min=" + dryMin,
				"dry_spell_days_max=" + dryMax,
				"",
				"# How heavy each spell is: 0.05 is a faint mist, 1.0 is full rain",
				"drizzle_heaviness_min=" + heavyMin,
				"drizzle_heaviness_max=" + heavyMax,
				"",
				"# How often the drizzle gets a bit heavier or lighter, in real minutes (give or take a quarter)",
				"change_minutes=" + changeMinutes,
				"# How big each of those steps is (0 to 1)",
				"variability=" + variability,
				"",
				"# Falling particle rain instead of Minecraft's rain sheets (true / false)",
				"particle_rain=" + particleRain,
				"# How many drops (0.1 to 3). Lower it if your frame rate drops in heavy rain.",
				"particle_density=" + particleDensity,
				"# How hard the breeze pushes the drops sideways (0 to 3)",
				"wind_strength=" + windStrength,
				"",
				"# Real rain sounds that follow the heaviness (true / false)",
				"real_rain_sounds=" + customSounds,
				"# Loudness of those sounds (0 to 2). The game's Weather volume slider also applies.",
				"rain_sound_volume=" + soundVolume,
				"",
				"# Nature sounds by biome: crows and ravens, rivers and frogs, the night chorus in rivers and",
				"# swamps, wind in the high and cold country, waves and gulls on the shore (true / false)",
				"nature_sounds=" + natureSounds,
				"# Loudness of the nature sounds (0 to 2). The game's Ambient volume slider also applies.",
				"nature_volume=" + natureVolume,
				"",
				"# Boats ride the Puget Overcast swells on your screen: they rise, fall, pitch and roll with the",
				"# waves (true / false). Only what you see changes; the boat really stays on calm water.",
				"boat_waves=" + boatWaves,
				"# How much your view rocks with the waves while you're in a boat (0 = steady, 1.5 = extra)",
				"camera_sway=" + cameraSway,
				"",
				"# A ship's clock in a corner of the screen: the hour (12-hour form), with the ship's",
				"# bells and watch (true / false)",
				"ships_clock=" + shipsClock,
				"# Which corner it sits in: bottom_right, bottom_left, top_right or top_left",
				"ships_clock_corner=" + new String[] {"bottom_right", "bottom_left", "top_right", "top_left"}[Math.floorMod(clockCorner, 4)],
				"# How big the clock is, scaled with the window: 1 = the clock face is about 8% of its height (0.5 to 2)",
				"ships_clock_size=" + clockSize,
				"# Hours to move the clock forward (negative: back). 0: you wake at 6 AM; 2: you wake at 8 AM (-6 to 6)",
				"ships_clock_offset_hours=" + Math.round(clockOffset),
				"# Marine (small craft advisory, gale warning, wind in knots) and land (flood watch, rain today)",
				"# advisories on the clock's nameplate (true / false)",
				"weather_advisories=" + advisories,
				"# The temperature on the date plate, in F or C (snow falls below 32°F, 0°C either way)",
				"temperature_unit=" + (celsius ? "C" : "F"),
				"",
				"# Far land: remember the land you explore and let Puget Overcast draw it as hazy hills past your",
				"# render distance (true / false). Kept in puget_drizzle/farland/ in your game folder.",
				"far_land=" + farLand,
				"",
				"# How often squalls (heavy storm cells drifting in from the southwest) march through (0 to 1).",
				"# In forecast mode they can come any time, even in a dry spell; squalls mode is squalls with no drizzle. 0 turns them off.",
				"squall_frequency=" + squallFrequency,
				"# The calendar (a month is 8 Minecraft days): month_offset shifts which month it is (0 to 11);",
				"# month_locked holds the weather at locked_month (0 January to 11 December)",
				"month_offset=" + monthOffset,
				"month_locked=" + monthLocked,
				"locked_month=" + lockedMonth,
				"",
				"# The forecast is generated from this number. Change it for a completely different forecast.",
				"seed=" + seed,
				"");
		try {
			Files.writeString(file(), out, StandardCharsets.UTF_8);
		} catch (IOException ignored) {
		}
	}

	private static double number(Properties p, String key, double def, double lo, double hi) {
		try {
			return Math.max(lo, Math.min(hi, Double.parseDouble(p.getProperty(key, Double.toString(def)).trim())));
		} catch (NumberFormatException e) {
			return def;
		}
	}
}
