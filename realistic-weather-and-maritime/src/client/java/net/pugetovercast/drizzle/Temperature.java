package net.pugetovercast.drizzle;

import java.util.IdentityHashMap;
import java.util.Map;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;

/**
 * The air temperature, and whether what falls is rain or snow (snow below 32°F, 0°C).
 *
 * The region and the time of year set the normal high and low (Region.highF and lowF, from real
 * station normals). The hour moves the air between them: coldest just after sunrise, warmest about
 * 3 PM. Clear skies widen that daily swing and a gray deck narrows it. Each day also runs a little
 * warmer or colder than normal, by up to the region's tempSwing. Falling rain chills the air, and a
 * squall's outflow chills it more.
 *
 * Then the ground: each biome warms or cools the air by its own Minecraft temperature (a desert
 * about 10°F warmer than plains, snowy plains about 11°F colder, frozen peaks colder still), the
 * sea and the shore calm the daily swing, deserts widen it, and the air cools with height above
 * y = 90. Deep caves stay near the region's year-round average.
 */
public final class Temperature {
	private Temperature() {}

	public static final double FREEZING_F = 32.0;

	/** This hour's air before the ground under it: the day's mean, and how far the hour sits from it. */
	private static volatile double mean, hourSwing, cool, yearMean;
	/** The ground where you stand (biome offset, daily swing kept, height), for the forecast. */
	private static volatile double hereOff, hereKeep = 1.0, hereLapse;
	private static volatile boolean ready;
	private static float shown = Float.NaN;   // at the player, °F, eased so it doesn't jump around
	private static volatile float snowHere;   // 1 where you stand it snows instead of rains (eased)
	private static ClientLevel lastLevel;

	private static final Map<Biome, double[]> GROUND = new IdentityHashMap<>();

	static void tick(ClientLevel level, LocalPlayer player, double days, double dayFrac, float rain, float squall) {
		if (level != lastLevel) {
			lastLevel = level;
			GROUND.clear();
			shown = Float.NaN;
		}
		Region rg = DrizzleConfig.region;
		if (level == null || player == null || level.dimension() != Level.OVERWORLD || rg.highF == null) {
			ready = false;
			shown = Float.NaN;
			snowHere += Math.max(-0.01F, Math.min(0.01F, 0.0F - snowHere));
			return;
		}
		double pos = Season.monthPos(days);
		double hi = Season.monthly(rg.highF, pos), lo = Season.monthly(rg.lowF, pos);

		// The hour: -1 at the day's low (6 AM, about sunrise) to +1 at its high (3 PM)
		double f = dayFrac, peak = 0.375;
		double s = f < peak ? -Math.cos(Math.PI * f / peak) : Math.cos(Math.PI * (f - peak) / (1.0 - peak));
		// The normals already hold the region's usual mix of sun and cloud, so the swing is scaled by
		// how much clearer or grayer than usual the sky is right now
		double typical = 1.0 - rg.gray();
		double range = (0.45 + 0.75 * SkyState.clear()) / (0.45 + 0.75 * typical);

		mean = (hi + lo) / 2.0 + departure(days, rg.tempSwing);
		hourSwing = (hi - lo) / 2.0 * s * range;
		cool = 2.0 * rain + 5.0 * squall;
		double y = 0.0;
		for (int i = 0; i < 12; i++) y += rg.highF[i] + rg.lowF[i];
		yearMean = y / 24.0;
		ready = true;

		BlockPos at = player.blockPosition();
		double[] g = ground(level.getBiome(at));
		hereOff = g[0];
		hereKeep = g[1];
		hereLapse = lapse(at.getY());
		boolean cave = at.getY() < level.getSeaLevel() - 8 && level.getBrightness(LightLayer.SKY, at) == 0;
		double here = cave ? caveAt(level, at) : at(level, at);
		if (Float.isNaN(shown)) shown = (float) here;
		else shown += (float) Math.max(-0.25, Math.min(0.25, here - shown));   // up to 5°F a second

		float snowTarget = !cave && at(level, at) < FREEZING_F ? 1.0F : 0.0F;
		snowHere += Math.max(-0.01F, Math.min(0.01F, snowTarget - snowHere));
	}

	/** The air at this spot, °F (only meaningful while ready()). */
	static double at(ClientLevel level, BlockPos pos) {
		double[] g = ground(level.getBiome(pos));
		return mean + hourSwing * g[1] + g[0] + lapse(pos.getY()) - cool;
	}

	/** Colder with height: about 1°F every 8 blocks above y = 90. */
	private static double lapse(int y) {
		return y > 90 ? -(y - 90) * 0.12 : 0.0;
	}

	/**
	 * A forecast day's high and low where you stand, °F, and the air while it rains or snows (for
	 * whether it's snow): {high, low, precipitation}. sun: the day's sky, 0 gray to 1 sunny; level:
	 * how hard it rains while it rains; wet: the share of the day it rains. Null without a reading.
	 */
	static double[] forecast(int day, float sun, float level, float wet) {
		Region rg = DrizzleConfig.region;
		if (!ready || rg.highF == null) return null;
		double mid = day + 0.375;   // the day's afternoon (the forecast day runs from 6 AM)
		double pos = Season.monthPos(mid);
		double hi = Season.monthly(rg.highF, pos), lo = Season.monthly(rg.lowF, pos);
		double typical = 1.0 - rg.gray();
		double range = (0.45 + 0.75 * sun) / (0.45 + 0.75 * typical);
		double m = (hi + lo) / 2.0 + departure(mid, rg.tempSwing) + hereOff + hereLapse;
		double half = (hi - lo) / 2.0 * range * hereKeep;
		double chill = 2.0 * level * Math.min(1.0, wet * 2.0);
		return new double[] {m + half - chill, m - half - 0.5 * chill, m - 2.0 * level};
	}

	/** A temperature in the chosen unit, rounded: "52" (°F) or "11" (°C). */
	static long shownDegrees(double f) {
		return DrizzleConfig.celsius ? Math.round((f - 32.0) * 5.0 / 9.0) : Math.round(f);
	}

	/** Deep underground: close to the year-round average, whatever the weather. */
	private static double caveAt(ClientLevel level, BlockPos pos) {
		return yearMean + 0.5 * ground(level.getBiome(pos))[0];
	}

	/**
	 * Rain or snow here, by the temperature. Every biome gets it, deserts and badlands included, as
	 * much as the land around them: the region decides how dry it is. GAME mode keeps Minecraft's rules.
	 */
	public static Biome.Precipitation precipitationAt(ClientLevel level, BlockPos pos) {
		if (!ready || DrizzleConfig.mode == RainMode.GAME) return level.getPrecipitationAt(pos);
		if (!level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) return Biome.Precipitation.NONE;
		return at(level, pos) < FREEZING_F ? Biome.Precipitation.SNOW : Biome.Precipitation.RAIN;
	}

	static boolean ready() {
		return ready && !Float.isNaN(shown);
	}

	/** "47°F" or "8°C", for the date plate; empty when there's no reading (Nether, End). */
	static String text() {
		if (!ready()) return "";
		double f = shown;
		return DrizzleConfig.celsius ? Math.round((f - 32.0) * 5.0 / 9.0) + "°C" : Math.round(f) + "°F";
	}

	/** For the shader: 1 where you stand it snows instead of rains. */
	public static float snowHere() {
		return snowHere;
	}

	/** For the shader: 1 while this mod decides rain or snow (otherwise the shader goes by the biome). */
	public static float active() {
		return ready && DrizzleConfig.mode != RainMode.GAME ? 1.0F : 0.0F;
	}

	// ---- The ground ------------------------------------------------------------------------------

	/** {°F to add, how much of the daily swing to keep} for a biome. */
	private static double[] ground(Holder<Biome> holder) {
		Biome b = holder.value();
		double[] g = GROUND.get(b);
		if (g != null) return g;
		String id = holder.unwrapKey().map(k -> k.identifier().getPath()).orElse("");
		double base = b.getBaseTemperature();
		// Minecraft's plains are 0.8: warmer biomes add about 8°F per step of 1, colder ones take away
		// about 14°F per step (so snowy plains, 0, run about 11°F colder and frozen peaks about 21°F)
		double off = base >= 0.8 ? 8.0 * (base - 0.8) : 14.0 * (base - 0.8);
		double keep = 1.0;
		switch (id) {
			// Minecraft gives every ocean 0.5; the sea's own warmth decides instead, and water calms the day
			case "ocean", "deep_ocean", "river" -> { off = 0.0; keep = 0.5; }
			case "warm_ocean" -> { off = 4.0; keep = 0.5; }
			case "lukewarm_ocean", "deep_lukewarm_ocean" -> { off = 2.0; keep = 0.5; }
			case "cold_ocean", "deep_cold_ocean" -> { off = -3.0; keep = 0.5; }
			case "frozen_ocean", "deep_frozen_ocean" -> { off = -12.0; keep = 0.5; }
			case "frozen_river" -> { off = -11.0; keep = 0.6; }
			case "beach", "stony_shore", "mangrove_swamp" -> { off = 0.0; keep = 0.7; }
			case "snowy_beach" -> { off = -10.0; keep = 0.7; }
			case "mushroom_fields" -> { off = 0.0; keep = 0.6; }
			// Dry air: hot afternoons, cold nights
			case "desert", "badlands", "eroded_badlands", "wooded_badlands" -> keep = 1.4;
			case "savanna", "savanna_plateau", "windswept_savanna" -> keep = 1.25;
			// Deep shade and damp air under a thick canopy
			case "jungle", "bamboo_jungle", "sparse_jungle", "dark_forest", "pale_garden", "swamp" -> keep = 0.85;
			default -> {}
		}
		g = new double[] {off, keep};
		GROUND.put(b, g);
		return g;
	}

	// ---- Warmer and colder days --------------------------------------------------------------

	/** How far today runs from normal, °F: a day-to-day part and a slower spell-to-spell part. */
	private static double departure(double days, double swing) {
		return swing * (0.6 * smoothNoise(days, 11L) + 0.4 * smoothNoise(days / 4.0, 29L));
	}

	/** -1 to 1, a new value each day (from the forecast's seed), blended smoothly between days. */
	private static double smoothNoise(double x, long salt) {
		long n = (long) Math.floor(x);
		double t = x - n;
		t = t * t * (3.0 - 2.0 * t);
		double a = hash(n, salt), b = hash(n + 1, salt);
		return a + (b - a) * t;
	}

	private static double hash(long n, long salt) {
		long z = DrizzleConfig.seed ^ (n * 0x9E3779B97F4A7C15L) ^ (salt * 0xC2B2AE3D27D4EB4FL);
		z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
		z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
		z ^= z >>> 31;
		return ((z >>> 11) * 0x1.0p-53) * 2.0 - 1.0;
	}
}
