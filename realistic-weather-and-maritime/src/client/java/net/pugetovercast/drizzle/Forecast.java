package net.pugetovercast.drizzle;

import java.util.Arrays;
import java.util.SplittableRandom;

/**
 * The Puget Sound forecast. The world's timeline is split into cycles, each one wet spell
 * followed by one dry spell. Each wet spell rolls in during the morning of its first day, and the dry
 * break after it always spans at least one whole day, so the 10-day forecast shows wet days and dry
 * days taking turns. Every cycle rolls its own wet length, dry length, base heaviness
 * and roll-in / clear-out times within the ranges in the config. Everything is derived from the
 * saved seed and the world clock, so the forecast is fixed ahead of time: sleeping skips forward
 * through it, and reloading the game never changes what is coming.
 */
final class Forecast {
	private Forecast() {}

	private static long cachedSeed = Long.MIN_VALUE;
	private static String cachedShape = "";
	private static double[] starts = new double[0]; // start day of each cycle
	private static int count = 0;

	static float drizzle(double days) {
		if (days < 0) days = 0;
		ensureUpTo(days);
		int k = findCycle(days);
		Spell s = spell(k);
		double local = days - starts[k] - s.offset;
		if (local < 0.0 || local >= s.wetLen) return 0.0F; // dry part of the cycle

		double spell = smoothstep(0.0, s.rampIn, local) * (1.0 - smoothstep(s.wetLen - s.rampOut, s.wetLen, local));
		double level = levelWithin(k, s, local);
		double b = burst(k, local);
		level += (1.0 - level) * b;
		return (float) clamp(spell * level, 0.0, 1.0);
	}

	/**
	 * Shower bands (Drake Passage): every so often (the region's burst_every minutes, give or take
	 * half) the rain goes to 100% for about two minutes, coming on and easing off over a few seconds.
	 */
	private static double burst(int k, double local) {
		double every = DrizzleConfig.region.burstEvery;
		if (every <= 0.0) return 0.0;
		SplittableRandom r = new SplittableRandom(mix(DrizzleConfig.seed ^ 0x5DEECE66DL, k));
		final double edge = 0.12 / 20.0;   // about 7 seconds to come on and to ease off
		double t = 0.0;
		while (true) {
			double start = t + every / 20.0 * (0.5 + r.nextDouble());
			double len = 2.0 / 20.0 * (0.85 + 0.3 * r.nextDouble());
			if (local < start) return 0.0;
			if (local < start + len) {
				double x = local - start;
				return smoothstep(0.0, edge, x) * (1.0 - smoothstep(len - edge, len, x));
			}
			t = start + len;
		}
	}

	/**
	 * How clear the sky is, 0 (the usual gray deck) to 1 (sunny), in regions where it ever clears.
	 * Each day rolls its own sky (sunny, partly sunny or overcast), changing over through the night.
	 * Wet spells stay gray: the clouds break up a few hours after the rain and close in again a few
	 * hours before the next spell rolls in.
	 * withRain: false in modes without the forecast's rain (only the day's own sky counts).
	 */
	static float clear(double days, boolean withRain) {
		return clear(days, days - Math.floor(days), withRain);
	}

	/** dayFrac: the time of day, 0 at 6 AM (as Minecraft counts it), 0.5 at 6 PM. */
	static float clear(double days, double dayFrac, boolean withRain) {
		Region rg = DrizzleConfig.region;
		if (!rg.hasSun()) return 0.0F;
		if (days < 0) days = 0;
		double gate = withRain ? dryGate(days) : 1.0;
		if (gate <= 0.0) return 0.0F;
		double u = days - 0.5;
		long i = (long) Math.floor(u);
		double f = smoothstep(0.3, 0.7, u - i);
		double sky = daySky(i) * (1.0 - f) + daySky(i + 1) * f;
		// Marine layer mornings: gray under the fog until it burns off
		sky *= 1.0 - marine(days, dayFrac);
		return (float) clamp(gate * sky, 0.0, 1.0);
	}

	/**
	 * How far into a dry break we are, 0 in a wet spell: the clouds break up a few hours after the
	 * rain and close in again a few hours before the next spell rolls in.
	 */
	private static double dryGate(double days) {
		if (days < 0) days = 0;
		ensureUpTo(days + 1.0);
		int k = findCycle(days);
		Spell s = spell(k);
		double local = days - starts[k] - s.offset;
		if (local >= 0.0 && local < s.wetLen) return 0.0;
		double since, until, lenBefore, lenAfter;
		if (local >= s.wetLen) {
			since = local - s.wetLen;
			lenBefore = s.wetLen;
			until = k + 1 < count ? starts[k + 1] + spell(k + 1).offset - days : 10.0;
			lenAfter = k + 1 < count ? spell(k + 1).wetLen : 1.0;
		} else {
			until = -local;
			lenAfter = s.wetLen;
			if (k > 0) {
				Spell p = spell(k - 1);
				since = days - (starts[k - 1] + p.offset + p.wetLen);
				lenBefore = p.wetLen;
			} else {
				since = 10.0;
				lenBefore = 1.0;
			}
		}
		// The sky clouds over ahead of a spell and clears after it; a short desert storm builds and
		// clears in an hour or two, a long spell takes a few hours either side
		double clearing = Math.min(0.15, 0.35 * lenBefore), clouding = Math.min(0.20, 0.45 * lenAfter);
		return smoothstep(0.0, clearing, since) * smoothstep(0.0, clouding, until);
	}

	// ---- Daily cycles ------------------------------------------------------------------------

	/** The clock hour (0 to 24) for a time of day measured from 6 AM. */
	private static double hour(double dayFrac) {
		double h = (dayFrac - Math.floor(dayFrac)) * 24.0 + 6.0;
		return h >= 24.0 ? h - 24.0 : h;
	}

	/** Whether a day follows the region's daily cycle (a marine layer day, a storm day). */
	private static boolean patternDay(long day) {
		Region rg = DrizzleConfig.region;
		if (rg.pattern == Region.Pattern.NONE) return false;
		SplittableRandom r = new SplittableRandom(mix(DrizzleConfig.seed ^ 0x632BE59BD9B4E019L, day));
		return r.nextDouble() < Season.at(day + 0.5).patternChance();
	}

	/**
	 * Marine layer, 0 to 1: thick gray fog from dusk through the morning, burning off between about
	 * 10:30 and 1 PM, rolling back in from about 5:30 to 8 PM. A "fog day" runs from one early
	 * afternoon to the next, so a clear spell never ends with fog popping in or out.
	 */
	private static double marine(double days, double dayFrac) {
		if (DrizzleConfig.region.pattern != Region.Pattern.MARINE_LAYER) return 0.0;
		if (!patternDay((long) Math.floor(days - 0.3))) return 0.0;
		double h = hour(dayFrac);
		double open = smoothstep(10.5, 13.0, h) * (1.0 - smoothstep(17.5, 20.0, h));
		return 1.0 - open;
	}

	/**
	 * A morning fog day (the valley fog of a still, damp morning): only where the region has morning
	 * fog, never under rain heavier than a light drizzle, more likely the morning after rain.
	 */
	static boolean morningFogDay(long day) {
		Region rg = DrizzleConfig.region;
		if (rg.fogMorning <= 0.0) return false;
		if (drizzle(day + 0.08) >= 0.2F) return false;   // raining at 8 AM: no fog sits in rain
		boolean afterRain = drizzle(day - 0.3) >= 0.04F || drizzle(day - 0.1) >= 0.04F;
		double chance = Math.min(0.8, 0.35 * rg.fogMorning * (afterRain ? 1.6 : 1.0));
		SplittableRandom r = new SplittableRandom(mix(DrizzleConfig.seed ^ 0x7F4A7C159E3779B9L, day));
		return r.nextDouble() < chance;
	}

	/** Whether the fog of a morning fog day is about now: from about 9 PM the night before through the morning. */
	static boolean fogNight(double days) {
		return morningFogDay((long) Math.floor(days + 0.375));
	}

	/**
	 * Tonight's aurora, 0 none to 1 a strong display: by how close the region sits to the auroral
	 * zone, with long summer twilight at high latitudes hiding most of it. A night runs from 6 PM.
	 */
	static float aurora(double days) {
		Region rg = DrizzleConfig.region;
		double lat = Math.abs(rg.latitude);
		double chance = lat >= 62 ? 0.45 : lat >= 54 ? 0.10 + (lat - 54) * 0.03 : lat >= 44 ? 0.008 + (lat - 44) * 0.008 : lat >= 40 ? 0.004 : 0.0;
		if (chance <= 0.0) return 0.0F;
		long night = (long) Math.floor(days + 0.5);
		// Midsummer nights up north (or down south) never get dark enough
		int m = Season.month(night + 0.0);
		int local = rg.latitude >= 0 ? m : (m + 6) % 12;
		if (lat >= 50 && (local == 5 || local == 6)) chance *= 0.15;
		SplittableRandom r = new SplittableRandom(mix(DrizzleConfig.seed ^ 0x3C6EF372FE94F82BL, night));
		if (r.nextDouble() >= chance) return 0.0F;
		// Strong storms are rarer, and reach farther from the pole
		double strength = 0.3 + 0.7 * Math.pow(r.nextDouble(), 1.6);
		if (lat < 54) strength *= 0.6;
		return (float) strength;
	}

	/** The marine layer's fog right now, for the shader (none in a wet spell: the rain is gray enough). */
	static float marineFog(double days, double dayFrac, boolean withRain) {
		double m = marine(days, dayFrac);
		if (m <= 0.0) return 0.0F;
		return (float) clamp(m * (withRain ? dryGate(days) : 1.0), 0.0, 1.0);
	}

	/**
	 * How often squalls come at this time of day: the Squalls setting, raised on a storm day's
	 * afternoon (about 2 to 6 PM) to full storms.
	 */
	static float squallActivity(double days, double dayFrac, float base) {
		if (DrizzleConfig.region.pattern != Region.Pattern.AFTERNOON_STORMS) return base;
		if (!patternDay((long) Math.floor(days))) return base;
		double h = hour(dayFrac);
		double storms = smoothstep(12.5, 14.5, h) * (1.0 - smoothstep(17.0, 19.0, h));
		return (float) Math.max(base, 0.85 * storms);
	}

	/** The sky a day is given: 1 sunny, about 0.5 to 0.65 partly sunny, 0 overcast. */
	private static double daySky(long day) {
		Region rg = DrizzleConfig.region;
		SplittableRandom r = new SplittableRandom(mix(DrizzleConfig.seed ^ 0x5DEECE66DL, day));
		double roll = r.nextDouble();
		Season.Weather w = Season.at(day + 0.5);   // the season this day falls in
		if (roll < w.sunny()) return 1.0;
		if (roll < w.sunny() + w.partly()) return 0.5 + 0.15 * r.nextDouble();
		return 0.0;
	}

	/** What the forecast is doing at this moment, for the settings screen. */
	record Status(boolean wet, float heaviness, double daysUntilChange) {}

	static Status status(double days) {
		if (days < 0) days = 0;
		ensureUpTo(days);
		int k = findCycle(days);
		Spell s = spell(k);
		double local = days - starts[k] - s.offset;
		if (local < 0.0) return new Status(false, 0.0F, -local);
		if (local >= s.wetLen) {
			double next = k + 1 < count ? starts[k + 1] + spell(k + 1).offset : days + 1.0;
			return new Status(false, 0.0F, Math.max(0.0, next - days));
		}
		return new Status(true, drizzle(days), s.wetLen - local);
	}

	/**
	 * Every so often (change_minutes, give or take a quarter) the drizzle steps a bit heavier or
	 * a bit lighter, easing into the new level over about a quarter of that time.
	 * One Minecraft day is 20 real minutes.
	 */
	private static double levelWithin(int k, Spell s, double local) {
		SplittableRandom r = new SplittableRandom(mix(DrizzleConfig.seed ^ 0x2545F4914F6CDD1DL, k));
		double step = 0.06 + 0.24 * DrizzleConfig.variability; // biggest change per step
		// The drizzle wanders within its spell's band (light or heavy), never across it
		double lo = s.bandLo, hi = s.bandHi;
		double prev = s.heaviness, cur = s.heaviness, segStart = 0.0;
		while (true) {
			double segLen = DrizzleConfig.changeMinutes / 20.0 * (0.75 + 0.5 * r.nextDouble());
			double change = step * (0.35 + 0.65 * r.nextDouble());
			// Lean back toward the spell's own heaviness so it wanders but does not run away
			boolean heavier = r.nextDouble() < 0.5 + 0.35 * (s.heaviness - cur) / Math.max(hi - lo, 0.05);
			double next = clamp(cur + (heavier ? change : -change), lo, hi);
			if (local < segStart + segLen) {
				double ease = smoothstep(0.0, Math.min(0.05, segLen * 0.25), local - segStart);
				return prev + (cur - prev) * ease;
			}
			segStart += segLen;
			prev = cur;
			cur = next;
		}
	}

	// offset: how far into its first day the wet spell rolls in; dryDays: whole dry days after it
	private record Spell(double offset, double wetLen, int dryDays, double heaviness, double bandLo, double bandHi, double rampIn, double rampOut) {}

	private static Spell spell(int k) {
		SplittableRandom r = new SplittableRandom(mix(DrizzleConfig.seed, k));
		// The weather of the season this cycle starts in
		Season.Weather w = Season.at(k < count ? starts[k] + 0.25 : 0.0);
		double wet = between(r, w.wetMin(), w.wetMax());
		// Dry breaks come in whole days (at least one), after the day the wet spell clears out on
		int dryDays = (int) Math.max(1L, Math.round(between(r, w.dryMin(), w.dryMax())));
		// Most wet spells are light: they stay between the lightest drizzle and 50%, while about one in
		// three is a heavier spell between 50% and the heaviest (now that squalls bring the downpours).
		// Heavier spells still roll in and clear out through the light range, so over all the time it's
		// raining this works out to 5-50% about three quarters of the time and over 50% a quarter
		double lo = Math.min(w.heavyMin(), w.heavyMax());
		double hi = Math.max(w.heavyMin(), w.heavyMax());
		double mid = Math.max(lo, Math.min(hi, 0.5));
		boolean heavySpell = r.nextDouble() < 0.32;
		double bandLo = heavySpell ? mid : lo, bandHi = heavySpell ? hi : mid;
		double heavy = between(r, bandLo, bandHi);
		// Rolls in and clears out over roughly 1 to 3 in-game hours
		double rampIn = Math.min(between(r, 0.04, 0.125), wet * 0.3);
		double rampOut = Math.min(between(r, 0.04, 0.125), wet * 0.3);
		// Rolls in sometime in the first half of its first day
		double offset = r.nextDouble() * 0.5;
		return new Spell(offset, wet, dryDays, heavy, bandLo, bandHi, rampIn, rampOut);
	}

	// Lay out cycle start days from day 0 until we pass the requested day
	private static void ensureUpTo(double days) {
		String shape = DrizzleConfig.wetMin + "/" + DrizzleConfig.wetMax + "/" + DrizzleConfig.dryMin + "/" + DrizzleConfig.dryMax
				+ "/" + DrizzleConfig.heavyMin + "/" + DrizzleConfig.heavyMax + "/" + Season.key();
		if (cachedSeed != DrizzleConfig.seed || !shape.equals(cachedShape)) {
			cachedSeed = DrizzleConfig.seed;
			cachedShape = shape;
			starts = new double[64];
			starts[0] = 0.0;
			count = 1;
		}
		while (true) {
			Spell last = spell(count - 1);
			// The next spell starts on a fresh day once the dry days have passed
			double wetEnd = starts[count - 1] + last.offset() + last.wetLen();
			double end = Math.ceil(wetEnd - 1e-9) + last.dryDays();
			if (starts[count - 1] > days && count > 1) return;
			if (count == starts.length) starts = Arrays.copyOf(starts, starts.length * 2);
			starts[count++] = end;
			if (end > days) return;
		}
	}

	private static int findCycle(double days) {
		int i = Arrays.binarySearch(starts, 0, count, days);
		if (i < 0) i = -i - 2;
		return Math.max(0, Math.min(i, count - 1));
	}

	// Average of two uniform rolls: anything in range can happen, middle values are most common
	private static double between(SplittableRandom r, double lo, double hi) {
		if (hi < lo) { double t = lo; lo = hi; hi = t; }
		return lo + (hi - lo) * (r.nextDouble() + r.nextDouble()) * 0.5;
	}

	private static long mix(long seed, long k) {
		long z = seed + 0x9E3779B97F4A7C15L * (k + 1);
		z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
		z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
		return z ^ (z >>> 31);
	}

	private static double clamp(double v, double lo, double hi) { return Math.max(lo, Math.min(hi, v)); }
	private static double smoothstep(double e0, double e1, double x) {
		double t = clamp((x - e0) / Math.max(e1 - e0, 1e-6), 0.0, 1.0);
		return t * t * (3.0 - 2.0 * t);
	}
}
