package net.pugetovercast.drizzle;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/**
 * The 10-day forecast in the Realistic Weather and Maritime screen, on a navy plate with a brass border like the
 * ship's clock. Each day shows an icon and its weather (Sunny, Partly Sunny, Fog then Sun, Overcast,
 * or by its rain total Drizzle, Showers, Rain or Downpour) and the inches of rain the drizzle brings.
 * Squalls are forecast on their own amber line, "Squall warning 2 PM", for when the first one
 * reaches where you're standing; their rain is not in the day's total. The forecast and the squalls
 * are worked out ahead from the world's seed, so this is what will happen (unless you change the
 * settings or roll a new forecast).
 */
final class ForecastWidget extends AbstractWidget {
	static final int HEIGHT = 68;
	// A day counts as a squall day once this many squalls pass over you
	private static final int SQUALL_DAY = 1;
	private static final String[] WEEKDAYS = {"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};

	// level: the average drizzle while it's raining that day
	// squalls: how many squalls pass over where you're standing that day; inches: rain that day
	// sun: how clear the sky is through the day's daylight hours (0 gray, 1 sunny)
	// inches: the day's rain without squalls; fogMorning: a marine layer morning; squallAt: when the first
	// squall reaches you, in hours on the ship's clock (-1 for none)
	// high, low: the day's temperatures where you stand, °F (NaN without a reading); snow: what falls
	// that day is snow; snowSquall: its squalls come as snow squalls
	record Day(String label, float level, float inches, int squalls, float sun, boolean fogMorning, double squallAt,
			double high, double low, boolean snow, boolean snowSquall) {
		/** The day's rain with its squalls, for the flood advisories. */
		float total() {
			return inches + SQUALL_INCHES * squalls;
		}
	}

	// Each squall that passes over you dumps this much on top of the day's rain
	static final float SQUALL_INCHES = 1.8F;    // a squall takes about 8 minutes to pass over

	/**
	 * Inches of rain for a day. The drizzle gives the base: a day averaging over 50% at least an inch
	 * (up to 2), a lighter day under an inch, less the fewer hours it rains. Each squall then adds
	 * SQUALL_INCHES on top, so a heavy rain day with a squall comes to about 5 inches.
	 * level: the average rain level while it rains; wet: the share of the day it rains (0 to 1).
	 */
	static float inches(float level, float wet, int squalls) {
		float base = 0.0F;
		if (wet > 0.0F && level >= 0.04F) {
			float l = Math.min(level, 1.0F);
			base = l >= 0.5F ? 1.0F + (l - 0.5F) / 0.5F * wet : 0.95F * wet * (float) Math.pow(l / 0.5F, 1.5);
		}
		return base + SQUALL_INCHES * squalls;
	}
	/** The word under the percentage on a day without a squall. */
	static String describe(float level) {
		return describe(level, 0.0F);
	}
	static String describe(float level, float sun) {
		return describe(level, sun, -1.0F);
	}
	/** By the day's rain total: drizzle under 0.3 inches, showers to 0.7, rain to 1.2, a downpour beyond. */
	static String describe(Day d) {
		if (d.level() < 0.04F && d.fogMorning()) return d.sun() >= 0.3F ? "Fog, then Sun" : "Morning Fog";
		if (d.snow() && d.level() >= 0.04F) {
			// Snow by the same totals: light flurries under 0.3 inches, flurries to 0.7, snow to 1.2, heavy snow beyond
			float in = d.inches();
			if (in < 0.3F) return "Light Flurries";
			if (in < 0.7F) return "Flurries";
			return in <= 1.2F ? "Snow" : "Heavy Snow";
		}
		return describe(d.level(), d.sun(), d.inches());
	}

	/** "52°/41°" in the chosen unit, or empty without a reading. */
	static String tempText(Day d) {
		if (Double.isNaN(d.high())) return "";
		return Temperature.shownDegrees(d.high()) + "°/" + Temperature.shownDegrees(d.low()) + "°";
	}

	/** WeatherSpark's colors for how a temperature feels, by °F (the same whichever unit is shown). */
	static int tempColor(double f) {
		if (f < 15.0) return 0xFF5E9DB3;   // frigid
		if (f < 32.0) return 0xFF84C3DC;   // freezing
		if (f < 45.0) return 0xFF6F9C70;   // very cold
		if (f < 55.0) return 0xFF84AE78;   // cold
		if (f < 65.0) return 0xFFA3CC7A;   // cool
		if (f < 75.0) return 0xFFE9CD72;   // comfortable
		if (f < 85.0) return 0xFFD6806A;   // warm
		if (f < 95.0) return 0xFFC5645F;   // hot
		return 0xFFA9504B;                 // sweltering
	}

	/** Draws "52°/41°", each number in its own color (dimmed for a forecast a year out); returns the width. */
	static int drawTemp(GuiGraphicsExtractor g, Font font, Day d, int x, int y, int slashColor, boolean dimmed) {
		if (Double.isNaN(d.high())) return 0;
		String hi = Temperature.shownDegrees(d.high()) + "°", lo = Temperature.shownDegrees(d.low()) + "°";
		int cx = x;
		g.text(font, hi, cx, y, dim(tempColor(d.high()), dimmed), false);
		cx += font.width(hi);
		g.text(font, "/", cx, y, slashColor, false);
		cx += font.width("/");
		g.text(font, lo, cx, y, dim(tempColor(d.low()), dimmed), false);
		return cx + font.width(lo) - x;
	}

	private static int dim(int c, boolean dimmed) {
		if (!dimmed) return c;
		int r = (c >> 16 & 0xFF) * 3 / 4, gr = (c >> 8 & 0xFF) * 3 / 4, b = (c & 0xFF) * 3 / 4;
		return 0xFF000000 | r << 16 | gr << 8 | b;
	}

	/** "Squall 2 PM", or "Snow squall 2 PM" when it's cold enough (shortForm kept for callers; same text). */
	static String squallText(Day d, boolean shortForm) {
		return (d.snowSquall() ? "Snow squall " : "Squall ") + clockText(d.squallAt());
	}
	static String describe(float level, float sun, float inches) {
		if (level < 0.04F) return sun >= 0.7F ? "Sunny" : sun >= 0.3F ? "Partly Sunny" : "Overcast";
		if (inches < 0.0F) {   // no total to go by
			if (level < 0.30F) return "Drizzle";
			if (level < 0.50F) return "Showers";
			return level < 0.70F ? "Rain" : "Downpour";
		}
		if (inches < 0.3F) return "Drizzle";
		if (inches < 0.7F) return "Showers";
		if (inches <= 1.2F) return "Rain";
		return "Downpour";
	}
	// Shared by every forecast display and the ship's clock advisories; worked out once a second
	private static Day[] days = new Day[0];
	private static long computedAt = 0L;   // 0, not Long.MIN_VALUE: now - MIN_VALUE overflows and the forecast never computes
	private static String note = "";

	/** The 10 days ahead (today first), or none when there's no forecast to show. */
	static Day[] forecastDays() {
		compute();
		return days;
	}

	// The upright version down the left side of the settings screen: one row per day
	static final int SIDE_W = 156;
	static final int SIDE_ROW_MAX = 30, SIDE_ROW_MIN = 20;
	private final boolean vertical;

	ForecastWidget(int width) {
		this(width, HEIGHT, false);
	}

	ForecastWidget(int width, int height, boolean vertical) {
		super(0, 0, width, height, Component.literal("10-day forecast"));
		this.vertical = vertical;
		this.active = false;                      // just a display: no click sound, no focus
	}

	void setShown(boolean shown) {
		this.visible = shown;
	}

	// ---- The forecast ---------------------------------------------------------------------------
	private static void compute() {
		long now = System.currentTimeMillis();
		if (now - computedAt < 1000L) return;    // once a second is plenty
		computedAt = now;
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		RainMode mode = DrizzleConfig.mode;
		if (mc.level == null || player == null) {
			days = new Day[0];
			note = "Join a world to see the forecast.";
			return;
		}
		if (mode != RainMode.FORECAST && mode != RainMode.SQUALLS && mode != RainMode.ALWAYS) {
			days = new Day[0];
			note = mode == RainMode.CLEAR ? "Rain is off: no forecast." : "Showing the world's own weather: no forecast.";
			return;
		}
		note = "";
		double today = ForecastClock.now();
		int d0 = (int) Math.floor(today);
		float px = Squalls.wrap(player.getX()), pz = Squalls.wrap(player.getZ());
		Day[] out = new Day[10];
		for (int i = 0; i < 10; i++) {
			String label = i == 0 ? "Today" : WEEKDAYS[Math.floorMod(d0 + i, 7)];
			out[i] = dayAt(d0 + i, today, mode, px, pz, label);
		}
		days = out;
	}

	/** One forecast day: its weather through every quarter hour, and the squalls over where you stand (px, pz). */
	static Day dayAt(int day, double today, RainMode mode, float px, float pz, String label) {
		float sum = 0.0F;
		int wet = 0;
		int squalls = 0;
		boolean inSquall = false;
		float sun = 0.0F;
		int lit = 0;
		int fog = 0;
		double squallAt = -1.0;
		for (int k = 0; k < 96; k++) {           // every quarter hour of the day
			double t = day + (k + 0.5) / 96.0;
			float freq = Season.squalls(t);   // the season's squalls
			float h;
			float act;
			switch (mode) {
				case ALWAYS -> { h = (float) DrizzleConfig.alwaysHeaviness; act = 0.0F; }
				case SQUALLS -> { h = 0.0F; act = Forecast.squallActivity(t, (k + 0.5) / 96.0, freq); }
				default -> {
					h = Forecast.drizzle(t);
					act = Forecast.squallActivity(t, (k + 0.5) / 96.0, freq);   // squalls come in dry spells too
				}
			}
			if (h >= 0.04F) { wet++; sum += h; }
			// The sky through the daylight hours (the forecast day runs from 6 AM)
			if (k < 52) {
				sun += mode == RainMode.FORECAST ? Forecast.clear(t, true) : mode == RainMode.SQUALLS ? Forecast.clear(t, false) : 0.0F;
				lit++;
			}
			float sq = act > 0.0F ? Squalls.field(px, pz, Squalls.clockAhead((t - today) * 24000.0), act) : 0.0F;
			// count each squall once, as it arrives
			boolean on = sq > 0.35F;
			if (on && !inSquall) {
				if (squalls == 0) squallAt = ((k + 0.5) / 96.0 * 24.0 + 6.0 + DrizzleConfig.clockOffset) % 24.0;
				squalls++;
			}
			inSquall = on;
			// A marine layer morning: fog through the early morning hours
			if (k >= 4 && k < 20 && mode == RainMode.FORECAST && Forecast.marineFog(t, (k + 0.5) / 96.0, true) > 0.5F) fog++;

		}
		float level = wet > 0 ? sum / wet : 0.0F;
		float sky = lit > 0 ? sun / lit : 0.0F;
		// The temperature where you stand: rain turns to snow below freezing, by the same inches
		double[] t = Temperature.forecast(day, sky, level, wet / 96.0F);
		double high = t != null ? t[0] : Double.NaN, low = t != null ? t[1] : Double.NaN;
		boolean snow = t != null && t[2] < Temperature.FREEZING_F;
		boolean snowSquall = t != null && t[2] - 5.0 < Temperature.FREEZING_F;   // a squall's outflow is colder still
		// The day's rain is the drizzle's alone: squalls are forecast on their own line
		return new Day(label, level, inches(level, wet / 96.0F, 0), squalls, sky,
				fog >= 8 || (mode == RainMode.FORECAST && Forecast.morningFogDay(day)), squallAt, high, low, snow, snowSquall);
	}


	// ---- Drawing --------------------------------------------------------------------------------
	static final int NAVY = 0xE0182238, BRASS = 0xFFB58C3C, BRASS_DARK = 0xFF6E4E1E;
	static final int CREAM = 0xFFF0E2B4, DIM = 0xFFB8A57A, AMBER = 0xFFE8A040;

	// Little weather icons, 12 x 11 pixels
	private static final String[] OVERCAST = {
			"............",
			".....dddd...",
			"...dddddddd.",
			"..ccccdddddd",
			".cccccccdddd",
			"cccccccccddd",
			"cccccccccccd",
			".cccccccccc.",
			"............",
			"............",
			"............",
	};
	private static final String[] SUNNY = {
			".....y......",
			"..y..y..y...",
			"...yyyyy....",
			"..yyyyyyy...",
			"yyyyyyyyyyy.",
			"..yyyyyyy...",
			"...yyyyy....",
			"..y..y..y...",
			".....y......",
			"............",
			"............",
	};
	private static final String[] PARTLY = {
			"..y.y.......",
			"...yyy......",
			".yyyyyy.....",
			"..yyydddd...",
			"...cddddddd.",
			"..ccccdddddd",
			".cccccccdddd",
			"cccccccccccd",
			".cccccccccc.",
			"............",
			"............",
	};
	private static final String[] DRIZZLE = {
			"............",
			"....cccc....",
			"..cccccccc..",
			".cccccccccc.",
			"cccccccccccc",
			".cccccccccc.",
			"............",
			"..b...b...b.",
			"............",
			"....b...b...",
			"............",
	};
	private static final String[] FLURRIES = {
			"............",
			"....cccc....",
			"..cccccccc..",
			".cccccccccc.",
			"cccccccccccc",
			".cccccccccc.",
			"............",
			"..w...w...w.",
			"............",
			"....w...w...",
			"............",
	};
	private static final String[] SNOW = {
			"....dddd....",
			"..dddddddd..",
			".dddddddddd.",
			"dddddddddddd",
			".dddddddddd.",
			"............",
			".w...w...w..",
			"www.www.www.",
			".w...w...w..",
			"...w...w....",
			"..www.www...",
	};
	private static final String[] RAIN = {
			"....dddd....",
			"..dddddddd..",
			".dddddddddd.",
			"dddddddddddd",
			".dddddddddd.",
			"............",
			".b..b..b..b.",
			".b..b..b..b.",
			"............",
			"..b..b..b...",
			"..b..b..b...",
	};
	private static final String[] FOG = {
			"............",
			"..ffffffff..",
			"............",
			"ffffffffff..",
			"............",
			"..ffffffffff",
			"............",
			"ffffffffff..",
			"............",
			"..ffffffff..",
			"............",
	};
	private static final String[] FOG_SUN = {
			"......y.y...",
			".......yyy..",
			"......yyyyyy",
			"ffffff.yyy..",
			"......y.y...",
			"..ffffffffff",
			"............",
			"ffffffffff..",
			"............",
			"..ffffffff..",
			"............",
	};
	private static final String[] SQUALL = {
			"....kkkk....",
			"..kkkkkkkk..",
			".kkkkkkkkkk.",
			"kkkkkkkkkkkk",
			".kkkkkkkkkk.",
			"...b...b..b.",
			"..b...b..b..",
			".b..b...b..b",
			"b..b...b..b.",
			"..b...b..b..",
			".b...b..b...",
	};

	private static int iconColor(char ch) {
		return switch (ch) {
			case 'c' -> 0xFFC8CCD4;   // light cloud
			case 'd' -> 0xFF8A909C;   // rain cloud
			case 'k' -> 0xFF4E5462;   // squall cloud
			case 'b' -> 0xFF7FA8D8;   // rain
			case 'w' -> 0xFFEEF4FF;   // snow
			case 'y' -> 0xFFF2C94C;   // sun
			case 'f' -> 0xFFB4BAC4;   // fog
			default -> 0;
		};
	}

	static void icon(GuiGraphicsExtractor g, String[] rows, int x, int y) {
		// Runs of same-colored pixels along each row, one fill each
		for (int j = 0; j < rows.length; j++) {
			String row = rows[j];
			int i = 0;
			while (i < row.length()) {
				char ch = row.charAt(i);
				int end = i + 1;
				while (end < row.length() && row.charAt(end) == ch) end++;
				int col = iconColor(ch);
				if (col != 0) g.fill(x + i, y + j, x + end, y + j + 1, col);
				i = end;
			}
		}
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor g) {
		compute();
		Font font = Minecraft.getInstance().font;
		int x = getX(), y = getY(), w = getWidth(), h = getHeight();
		g.fill(x, y, x + w, y + h, BRASS_DARK);
		g.fill(x + 1, y + 1, x + w - 1, y + h - 1, BRASS);
		g.fill(x + 2, y + 2, x + w - 2, y + h - 2, NAVY);
		if (days.length == 0) {
			g.centeredText(font, note, x + w / 2, y + h / 2 - 4, DIM);
			return;
		}
		if (vertical) {
			drawRows(g, font, x, y, w, h);
			return;
		}
		int colW = (w - 4) / days.length;
		int left = x + 2 + (w - 4 - colW * days.length) / 2;
		for (int i = 0; i < days.length; i++) {
			Day d = days[i];
			int cx = left + i * colW + colW / 2;
			if (i > 0) g.fill(left + i * colW, y + 5, left + i * colW + 1, y + h - 5, 0x40B58C3C);   // brass rule between days
			String top = d.label();
			String temp = Double.isNaN(d.high()) ? "" : Temperature.shownDegrees(d.high()) + "°";
			if (!temp.isEmpty() && font.width(top + " " + temp) <= colW - 2) {
				int tw = font.width(top + " " + temp), tx = cx - tw / 2;
				g.text(font, top + " ", tx, y + 5, i == 0 ? CREAM : DIM, false);
				g.text(font, temp, tx + font.width(top + " "), y + 5, tempColor(d.high()), false);
			} else {
				g.centeredText(font, top, cx, y + 5, i == 0 ? CREAM : DIM);
			}
			icon(g, iconFor(d), cx - 6, y + 16);
			String kind = describe(d);
			if (font.width(kind) > colW - 2 && kind.equals("Partly Sunny")) kind = "Partly";   // narrow screens
			if (font.width(kind) > colW - 2 && kind.equals("Fog, then Sun")) kind = "Fog AM";
			if (font.width(kind) > colW - 2 && kind.equals("Morning Fog")) kind = "Fog";
			if (font.width(kind) > colW - 2 && kind.equals("Downpour")) kind = "Pour";
			if (font.width(kind) > colW - 2 && kind.equals("Light Flurries")) kind = "Flurries";
			if (font.width(kind) > colW - 2 && kind.equals("Heavy Snow")) kind = "Snow";
			g.centeredText(font, kind, cx, y + 29, CREAM);
			g.centeredText(font, inchText(d), cx, y + 39, DIM);
			if (d.squalls() >= SQUALL_DAY) {
				g.centeredText(font, d.snowSquall() ? "Snow sq." : "Squall", cx, y + 49, AMBER);
				g.centeredText(font, clockText(d.squallAt()), cx, y + 58, AMBER);
			}
		}
	}

	/** The day's own weather (the squalls have their own line). */
	static String[] iconFor(Day d) {
		String kind = describe(d);
		return switch (kind) {
			case "Light Flurries", "Flurries" -> FLURRIES;
			case "Snow", "Heavy Snow" -> SNOW;
			case "Drizzle" -> DRIZZLE;
			case "Showers", "Rain", "Downpour" -> RAIN;
			case "Sunny" -> SUNNY;
			case "Partly Sunny" -> PARTLY;
			case "Fog, then Sun" -> FOG_SUN;
			case "Morning Fog" -> FOG;
			default -> OVERCAST;
		};
	}

	/** "2 PM", "2:15 PM" on the ship's clock. */
	static String clockText(double h) {
		int mins = (int) Math.round(h * 4.0) * 15;
		int hh = Math.floorMod(mins / 60, 24), mm = Math.floorMod(mins, 60);
		int h12 = hh % 12 == 0 ? 12 : hh % 12;
		return h12 + (mm == 0 ? "" : String.format(java.util.Locale.ROOT, ":%02d", mm)) + (hh < 12 ? " AM" : " PM");
	}



	static String inchText(Day d) {
		float in = d.inches();
		return in < 0.005F ? "0 in" : in < 1.0F ? String.format(java.util.Locale.ROOT, "%.2f in", in) : String.format(java.util.Locale.ROOT, "%.1f in", in);
	}

	/** Upright: each day is a row with its icon, the day and its weather on the left, inches on the right, and any squall warning below. */
	private void drawRows(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h) {
		int rowH = Math.max(SIDE_ROW_MIN, Math.min(SIDE_ROW_MAX, (h - 6) / days.length));
		int top = y + 3 + (h - 6 - rowH * days.length) / 2;
		int right = x + w - 6;
		for (int i = 0; i < days.length; i++) {
			Day d = days[i];
			int ry = top + i * rowH;
			if (i > 0) g.fill(x + 5, ry, x + w - 5, ry + 1, 0x40B58C3C);   // brass rule between days
			boolean squallDay = d.squalls() >= SQUALL_DAY;
			// Two lines (the day and its weather), and a third, in amber, only on a squall day
			boolean roomy = rowH >= 29;   // room for the third line (else the warning goes up beside the day)
			int lines = squallDay && roomy ? 3 : 2;
			int line1 = ry + (rowH - (lines * 10 - 1)) / 2 + 1, line2 = line1 + 10, line3 = line2 + 10;
			icon(g, iconFor(d), x + 6, ry + (rowH - 11) / 2);
			g.text(font, d.label(), x + 23, line1, i == 0 ? CREAM : DIM, false);
			drawTemp(g, font, d, x + 23 + font.width(d.label()) + 5, line1, DIM, false);
			g.text(font, describe(d), x + 23, line2, CREAM, false);
			if (squallDay && roomy) {
				String warn = squallText(d, false);
				if (x + 23 + font.width(warn) > right) warn = squallText(d, true);
				g.text(font, warn, x + 23, line3, AMBER, false);
			} else if (squallDay) {
				String warn = squallText(d, true);
				g.text(font, warn, right - font.width(warn), line1, AMBER, false);
			}
			String inch = inchText(d);
			g.text(font, inch, right - font.width(inch), line2, DIM, false);
		}
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput out) {
		defaultButtonNarrationText(out);
	}
}
