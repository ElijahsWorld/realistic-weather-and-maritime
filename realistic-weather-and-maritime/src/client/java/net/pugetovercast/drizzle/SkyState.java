package net.pugetovercast.drizzle;

/**
 * The sky right now, for Puget Overcast: how clear it is (uniform pugetClear, 0 the gray deck to 1 a
 * sunny day) and how thick the marine layer's fog is (pugetFog, 0 to 1). Both follow the forecast,
 * easing over about ten seconds when you switch modes or regions.
 */
public final class SkyState {
	private SkyState() {}

	private static volatile float clear, fog, dryGrass;
	private static volatile float morningCut = 0.0F;
	private static volatile float aurora = 0.0F;      // tonight's aurora (eased)   // how much of the morning fog to take away right now

	public static float clear() { return clear; }
	public static float fog() { return fog; }
	/** 1 in dry regions, where the shader browns the grass (pugetDryGrass). */
	public static float dryGrass() { return dryGrass; }

	/** dayFrac: the world's time of day, 0 at 6 AM. */
	static void tick(RainMode mode, boolean overworld, double days, double dayFrac) {
		float target = 0.0F, fogTarget = 0.0F;
		if (overworld) {
			switch (mode) {
				case FORECAST -> {
					target = Forecast.clear(days, dayFrac, true);
					fogTarget = Forecast.marineFog(days, dayFrac, true);
				}
				case SQUALLS, CLEAR -> {
					target = Forecast.clear(days, dayFrac, false);
					fogTarget = Forecast.marineFog(days, dayFrac, false);
				}
				default -> {}
			}
		}
		clear += Math.max(-0.005F, Math.min(0.005F, target - clear));
		fog += Math.max(-0.005F, Math.min(0.005F, fogTarget - fog));
		float dryTarget = overworld && mode != RainMode.GAME && DrizzleConfig.region.dryGrass() ? 1.0F : 0.0F;
		dryGrass += Math.max(-0.02F, Math.min(0.02F, dryTarget - dryGrass));
		// Morning fog: in Forecast mode only on the forecast's fog mornings (and the night before them);
		// otherwise as much as the region ever has. Eases in and out over about half an hour of game time
		double fogKeep = DrizzleConfig.region.fogMorning;
		if (overworld && mode == RainMode.FORECAST && !Forecast.fogNight(days)) fogKeep = 0.0;
		float cutTarget = (float) (1.0 - fogKeep);
		morningCut += Math.max(-0.002F, Math.min(0.002F, cutTarget - morningCut));
		float auroraTarget = overworld && mode != RainMode.GAME ? Forecast.aurora(days) : 0.0F;
		aurora += Math.max(-0.003F, Math.min(0.003F, auroraTarget - aurora));
	}

	/** For the shader: tonight's aurora, 0 to 1. */
	public static float aurora() {
		return aurora;
	}

	/** For the shader: how much brighter (or dimmer) the stars are than normal in this region's air. */
	public static float starGain() {
		return (float) (DrizzleConfig.region.starBrightness() - 1.0);
	}

	/** For the shader: 1 when the pole is north (toward -Z), -1 when it's south. */
	public static float pole() {
		return DrizzleConfig.region.latitude >= 0.0 ? 1.0F : -1.0F;
	}

	static void reset() {
		clear = 0.0F;
		fog = 0.0F;
	}

	/** For the shader: how much of the region's everyday mist and rain haze to take away (0 keeps it all). */
	public static float fogCutDay() {
		return Region.fogCutDay();
	}

	/** For the shader: how much of the region's morning fog to take away (0 keeps it all). */
	public static float fogCutMorning() {
		return morningCut;
	}
}
