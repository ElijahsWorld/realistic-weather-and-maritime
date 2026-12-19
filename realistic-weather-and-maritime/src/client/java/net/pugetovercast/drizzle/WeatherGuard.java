package net.pugetovercast.drizzle;

/**
 * While Realistic Weather and Maritime is running the weather, the server's own rain and thunder levels are kept
 * aside instead of being applied. Without this, a server weather change (rain starting, the night
 * being slept through) would show for a frame here and there until the next client tick put the
 * forecast back: a flicker of overcast and rain.
 */
public final class WeatherGuard {
	private WeatherGuard() {}

	/** On while the mod is setting the rain itself. */
	public static volatile boolean guarding;
	/** On while the mod itself is setting the level (so it isn't caught as the server's). */
	public static boolean ours;
	/** The server's latest values. */
	public static volatile float serverRain, serverThunder;
}
