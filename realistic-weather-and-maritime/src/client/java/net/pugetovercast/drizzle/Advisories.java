package net.pugetovercast.drizzle;

import java.util.Locale;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;

/**
 * Weather advisories for the ship's clock nameplate, in the style of the NWS Puget Sound forecasts.
 *
 * Marine: the wind where you stand in knots, and the advisory for it, counting squalls due within the
 * next 3 hours (so a gale warning goes up before the squall reaches you):
 *   21 to 33 kt Small Craft Advisory, 34 to 47 kt Gale Warning, 48 kt and up Storm Warning.
 * Land: inches of rain forecast for today (squalls included), with a Flood Watch when today brings
 * 3 inches or today and tomorrow together 4, and a Flood Warning when today brings 5, or 3 with a
 * squall pouring on you right now.
 */
final class Advisories {
	record Line(String text, int color) {}

	private static final int DIM = 0xFFB8A57A, YELLOW = 0xFFE8C850, AMBER = 0xFFE89A40, RED = 0xFFE86450;

	private static Line sea, land;
	private static long updatedAt = 0L;

	private Advisories() {}

	static Line sea() { return sea; }
	static Line land() { return land; }

	/** Wind in knots for a drizzle level (0 to 1) and how hard a squall is hitting (0 to 1). */
	static float knots(float drizzle, float squall) {
		return 6.0F + 18.0F * drizzle + 34.0F * squall;
	}

	/** Recomputes at most twice a second. */
	static void update() {
		long now = System.currentTimeMillis();
		if (now - updatedAt < 500L) return;
		updatedAt = now;

		Minecraft mc = Minecraft.getInstance();
		ClientLevel level = mc.level;
		LocalPlayer player = mc.player;
		ForecastWidget.Day[] days = ForecastWidget.forecastDays();
		if (level == null || player == null || days.length < 2) {
			sea = null;
			land = null;
			return;
		}

		// ---- Marine --------------------------------------------------------------------------
		RainMode mode = DrizzleConfig.mode;
		double today = ForecastClock.now();
		float freq = Season.squalls(today);
		float drizzle = switch (mode) {
			case ALWAYS -> (float) DrizzleConfig.alwaysHeaviness;
			case SQUALLS -> 0.0F;
			default -> Forecast.drizzle(today);
		};
		float act = switch (mode) {
			case ALWAYS -> 0.0F;
			case SQUALLS -> freq;
			default -> freq;
		};
		float squallNow = Squalls.here();
		// A little gusting so the number isn't frozen
		double t = level.getGameTime() / 20.0;
		float gust = (float) (1.5 * Math.sin(t * 0.21) * Math.sin(t * 0.077 + 1.3));
		float wind = Math.max(0.0F, knots(drizzle, squallNow) + gust);

		// The worst coming in the next 3 hours (3000 ticks), every 10 minutes
		float px = Squalls.wrap(player.getX()), pz = Squalls.wrap(player.getZ());
		float peakSquall = squallNow;
		if (act > 0.0F)
			for (int k = 1; k <= 18; k++)
				peakSquall = Math.max(peakSquall, Squalls.field(px, pz, Squalls.clockAhead(k * 166.67), act));
		float worst = Math.max(wind, knots(drizzle, peakSquall));

		String marine;
		int seaColor;
		if (worst >= 48.0F) { marine = "Storm Warning"; seaColor = RED; }
		else if (worst >= 34.0F) { marine = "Gale Warning"; seaColor = AMBER; }
		else if (worst >= 21.0F) { marine = "Small Craft Advisory"; seaColor = YELLOW; }
		else { marine = null; seaColor = DIM; }
		String dir = wind < 15.0F ? "S" : "SW";
		String windText = dir + " " + Math.round(wind) + " kt";
		sea = new Line(marine == null ? "Winds " + windText : marine + " · " + windText, seaColor);

		// ---- Land ----------------------------------------------------------------------------
		float rainToday = days[0].total(), rainTomorrow = days[1].total();
		String flood;
		int landColor;
		if (rainToday >= 5.0F || (rainToday >= 3.0F && squallNow > 0.35F)) { flood = "Flood Warning"; landColor = RED; }
		else if (rainToday >= 3.0F || rainToday + rainTomorrow >= 4.0F) { flood = "Flood Watch"; landColor = AMBER; }
		else { flood = null; landColor = DIM; }
		// Snow instead of rain: winter storm watches and warnings, by the same inches
		boolean snow = days[0].snow();
		if (snow && flood != null) flood = flood.equals("Flood Warning") ? "Winter Storm Warning" : "Winter Storm Watch";
		String rainText = inches(rainToday) + " today";
		land = new Line(flood == null ? (snow ? "Snow " : "Rain ") + rainText : flood + " · " + rainText, landColor);
	}

	private static String inches(float in) {
		if (in < 0.005F) return "0 in";
		return in < 1.0F ? String.format(Locale.ROOT, "%.2f in", in) : String.format(Locale.ROOT, "%.1f in", in);
	}
}
