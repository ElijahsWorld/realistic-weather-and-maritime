package net.pugetovercast.drizzle;

/** What the mod does with the weather on your screen. */
enum RainMode {
	/** Follow the Puget Sound forecast (and still show any real rain from the world). */
	FORECAST("forecast", "Forecast"),
	/** Mostly dry, with frequent squalls marching through: walls of heavy rain you can watch roll in. */
	SQUALLS("squalls", "Squalls"),
	/** Drizzle nonstop at the "Always drizzle" heaviness. */
	ALWAYS("always", "Always drizzle"),
	/** No rain on your screen at all, even if the world itself is raining. */
	CLEAR("clear", "Clear"),
	/** Hands off: you see the world's own weather. */
	GAME("game", "Game weather");

	final String id;
	final String label;

	RainMode(String id, String label) {
		this.id = id;
		this.label = label;
	}

	RainMode next() {
		return values()[(ordinal() + 1) % values().length];
	}

	static RainMode parse(String s, RainMode fallback) {
		if (s != null) {
			for (RainMode m : values()) if (m.id.equalsIgnoreCase(s.trim())) return m;
		}
		return fallback;
	}
}
