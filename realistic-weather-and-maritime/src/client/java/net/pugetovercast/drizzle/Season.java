package net.pugetovercast.drizzle;

/**
 * The calendar and the seasons. A month is 8 Minecraft days (a year is 96, about 32 hours of play).
 * The month moves on with the forecast's own clock, from whatever month you set, unless you lock
 * it: then it stays that month for good.
 *
 * Each region's weather blends, month by month, between its signature season (the numbers on the
 * Realistic Weather and Maritime screen) and its opposite season (Region.Other). Your own slider changes carry
 * through the year: the season moves the weather by the same amount from wherever you've set it.
 */
public final class Season {
	private Season() {}

	public static final int MONTH_DAYS = 8;

	private static final String[] MONTHS = {"January", "February", "March", "April", "May", "June", "July",
			"August", "September", "October", "November", "December"};

	/** Where in the year a moment is, 0 (the start of January) to 12. */
	static double monthPos(double days) {
		if (DrizzleConfig.monthLocked) return Math.floorMod(DrizzleConfig.lockedMonth, 12) + 0.5;
		double m = days / MONTH_DAYS + DrizzleConfig.monthOffset;
		return m - Math.floor(m / 12.0) * 12.0;
	}

	/** The month, 0 January to 11 December. */
	public static int month(double days) {
		return Math.min(11, (int) Math.floor(monthPos(days)));
	}

	public static String monthName(int m) {
		return MONTHS[Math.floorMod(m, 12)];
	}

	/** The date within the month, 1 to 30 (each Minecraft day is about four days of the month). */
	public static int dayOfMonth(double days) {
		double p = monthPos(days);
		return 1 + Math.min(29, (int) Math.floor((p - Math.floor(p)) * 30.0));
	}

	/** "Late Autumn", "Midwinter", "Wet Season" and so on, for the region's hemisphere. */
	public static String seasonName(double days) {
		Region rg = DrizzleConfig.region;
		int m = month(days);
		if (rg.tropical) {
			// Southern tropics (Jakarta): the monsoon rains from about November to April
			boolean wet = m >= 10 || m <= 3;
			return rg.south == wet ? "Wet Season" : "Dry Season";
		}
		int local = rg.south ? (m + 6) % 12 : m;   // as the month would be up north
		String[] names = {"Midwinter", "Late Winter", "Early Spring", "Spring", "Late Spring", "Early Summer",
				"Midsummer", "Late Summer", "Early Autumn", "Autumn", "Late Autumn", "Early Winter"};
		return names[local];
	}

	/** "14 November · Late Autumn" (and a note when the month is locked). */
	public static String label(double days) {
		String s = dayOfMonth(days) + " " + monthName(month(days)) + " · " + seasonName(days);
		return DrizzleConfig.monthLocked ? s + " · locked" : s;
	}

	/** How far toward the region's other season the weather is, 0 to 1, blending smoothly month to month. */
	static double toward(double days) {
		Region rg = DrizzleConfig.region;
		if (rg.curve == null) return 0.0;
		return monthly(rg.curve, monthPos(days));
	}

	/** A value given for the middle of each month, blended between month middles. */
	static double monthly(double[] v, double pos) {
		double x = pos - 0.5;
		int a = (int) Math.floor(x);
		double f = x - a;
		double va = v[Math.floorMod(a, 12)], vb = v[Math.floorMod(a + 1, 12)];
		return va + (vb - va) * f;
	}

	// ---- The weather of the season --------------------------------------------------------------
	// Each one: the slider value, moved by the season as far as the region's own two seasons differ

	private static double shift(double slider, double signature, double other, double t) {
		return slider + (other - signature) * t;
	}

	record Weather(double wetMin, double wetMax, double dryMin, double dryMax, double heavyMin, double heavyMax,
			double squalls, double sunny, double partly, double patternChance) {}

	static Weather at(double days) {
		Region rg = DrizzleConfig.region;
		double t = toward(days);
		double pattern = rg.patternByMonth != null ? monthly(rg.patternByMonth, monthPos(days)) : rg.patternChance;
		if (rg.other == null || t <= 0.0) {
			return new Weather(DrizzleConfig.wetMin, DrizzleConfig.wetMax, DrizzleConfig.dryMin, DrizzleConfig.dryMax,
					DrizzleConfig.heavyMin, DrizzleConfig.heavyMax, DrizzleConfig.squallFrequency, rg.sunnyChance, rg.partlyChance, pattern);
		}
		Region.Other o = rg.other;
		if (rg.patternByMonth == null) pattern = rg.patternChance + (o.patternChance() - rg.patternChance) * t;
		return new Weather(
				Math.max(0.05, shift(DrizzleConfig.wetMin, rg.wetMin, o.wetMin(), t)),
				Math.max(0.05, shift(DrizzleConfig.wetMax, rg.wetMax, o.wetMax(), t)),
				Math.max(1.0, shift(DrizzleConfig.dryMin, rg.dryMin, o.dryMin(), t)),
				Math.max(1.0, shift(DrizzleConfig.dryMax, rg.dryMax, o.dryMax(), t)),
				clamp(shift(DrizzleConfig.heavyMin, rg.heavyMin, o.heavyMin(), t), 0.02, 1.0),
				clamp(shift(DrizzleConfig.heavyMax, rg.heavyMax, o.heavyMax(), t), 0.02, 1.0),
				clamp(shift(DrizzleConfig.squallFrequency, rg.squalls, o.squalls(), t), 0.0, 1.0),
				clamp(rg.sunnyChance + (o.sunny() - rg.sunnyChance) * t, 0.0, 1.0),
				clamp(rg.partlyChance + (o.partly() - rg.partlyChance) * t, 0.0, 1.0),
				clamp(pattern, 0.0, 1.0));
	}

	/** The squalls setting for this moment of the year. */
	static float squalls(double days) {
		return (float) at(days).squalls();
	}

	/** Changes whenever the calendar is changed, so the forecast is laid out again. */
	static String key() {
		return DrizzleConfig.region.id + "/" + DrizzleConfig.monthLocked + "/" + DrizzleConfig.lockedMonth + "/" + DrizzleConfig.monthOffset;
	}

	/** Set the month it is now (keeping how far through the month we are), or the held month. */
	static void setMonth(int month, double now) {
		month = Math.floorMod(month, 12);
		if (DrizzleConfig.monthLocked) {
			DrizzleConfig.lockedMonth = month;
			return;
		}
		double cur = now / MONTH_DAYS + DrizzleConfig.monthOffset;
		int curMonth = (int) Math.floor(cur - Math.floor(cur / 12.0) * 12.0);
		DrizzleConfig.monthOffset = Math.floorMod(DrizzleConfig.monthOffset + (month - curMonth), 12);
	}

	/** Hold the month as it is now, or let the calendar run on from it. */
	static void setLocked(boolean locked, double now) {
		if (locked == DrizzleConfig.monthLocked) return;
		if (locked) {
			DrizzleConfig.lockedMonth = month(now);
			DrizzleConfig.monthLocked = true;
		} else {
			int held = DrizzleConfig.lockedMonth;
			DrizzleConfig.monthLocked = false;
			setMonth(held, now);
		}
	}

	private static double clamp(double v, double lo, double hi) { return Math.max(lo, Math.min(hi, v)); }
}
