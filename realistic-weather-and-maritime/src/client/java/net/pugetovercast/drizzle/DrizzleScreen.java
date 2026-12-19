package net.pugetovercast.drizzle;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import java.util.function.DoubleSupplier;

import net.minecraft.client.Options;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.network.chat.Component;

/** In-game settings for Realistic Weather and Maritime. Opens with J (rebind it in Controls). Saves on close. */
final class DrizzleScreen extends OptionsSubScreen {
	private static final int SMALL = 150;
	private static final int BIG = 310;
	private static final int H = 20;

	private StringWidget status;
	private ForecastWidget sideForecast;          // the 10-day forecast, upright down the left side
	private final Map<RainMode, Button> modeButtons = new EnumMap<>(RainMode.class);

	DrizzleScreen(Screen last, Options options) {
		super(last, options, Component.literal("Realistic Weather and Maritime"));
	}

	@Override
	protected void addOptions() {
		// The weather region: fills in the forecast sliders with that coast's weather
		list.addBig(Button.builder(Component.literal("Region: " + DrizzleConfig.region.label), b -> {
			DrizzleConfig.save();
			minecraft.setScreenAndShow(new RegionScreen(lastScreen, options));
		}).width(BIG).tooltip(Tooltip.create(Component.literal(DrizzleConfig.region.description
				+ " Click to choose a region. Picking one sets the forecast sliders, which you can still adjust."))).build());
		// The calendar: which month it is (the season's weather), and whether it stays that month
		list.addSmall(
				Button.builder(Component.literal(monthLabel()), b -> {
					double now = ForecastClock.now();
					int step = minecraft.hasShiftDown() ? -1 : 1;
					Season.setMonth(Season.month(now) + step, now);
					b.setMessage(Component.literal(monthLabel()));
					refreshStatus();
				}).width(SMALL).tooltip(Tooltip.create(Component.literal("Which month it is: the region's weather follows the seasons (a month is 8 Minecraft days). Click for the next month, shift-click for the one before."))).build(),
				toggle("Lock month", () -> DrizzleConfig.monthLocked, v -> {
					Season.setLocked(v, ForecastClock.now());
					refreshStatus();
				}, "On: it stays this month for good, so the weather keeps that season's character. Off: the months go by."));
		// One button per mode; the current one is marked
		list.addHeader(Component.literal("Weather mode:"));
		list.addSmall(modeButton(RainMode.FORECAST), modeButton(RainMode.SQUALLS));
		list.addSmall(modeButton(RainMode.ALWAYS), modeButton(RainMode.CLEAR));
		list.addSmall(modeButton(RainMode.GAME), null);

		status = new StringWidget(BIG, H, Component.empty(), font);
		refreshStatus();
		list.addBig(status);
		// The whole 96-day year (in the list, so it's there however narrow the window is)
		list.addSmall(
				Button.builder(Component.literal("Full forecast"), b -> {
					DrizzleConfig.save();
					minecraft.setScreenAndShow(new FullForecastScreen(lastScreen, options));
				}).width(SMALL).tooltip(Tooltip.create(Component.literal("The whole 96-day year, January to December, with squall warnings."))).build(),
				Button.builder(Component.literal("New forecast"), b -> {
					DrizzleConfig.seed = DrizzleConfig.newSeed();
					refreshStatus();
				}).width(SMALL).tooltip(Tooltip.create(Component.literal("Rolls a completely different forecast from now on."))).build());

		list.addSmall(
				slider("Always drizzle", 0.05, 1.0, 0.05, () -> DrizzleConfig.alwaysHeaviness, v -> DrizzleConfig.alwaysHeaviness = v, DrizzleScreen::percent,
						"How heavy the rain is in Always drizzle mode."),
				slider("Squalls", 0.0, 1.0, 0.05, () -> DrizzleConfig.squallFrequency, v -> DrizzleConfig.squallFrequency = v, DrizzleScreen::percent,
						"How often squalls march through: walls of heavy rain drifting in from the southwest. In Forecast they can come any time, even in a dry spell, on top of the drizzle; Squalls mode is squalls with no drizzle. 0% turns them off."));

		list.addHeader(Component.literal("Forecast"));
		list.addSmall(
				slider("Wet spells, shortest", 0.25, 10.0, 0.25, () -> DrizzleConfig.wetMin, v -> DrizzleConfig.wetMin = v, DrizzleScreen::days,
						"The shortest a drizzly stretch can last. One Minecraft day is 20 minutes."),
				slider("Wet spells, longest", 0.25, 10.0, 0.25, () -> DrizzleConfig.wetMax, v -> DrizzleConfig.wetMax = v, DrizzleScreen::days,
						"The longest a drizzly stretch can last."));
		list.addSmall(
				daySlider("Dry breaks, shortest", () -> DrizzleConfig.dryMin, v -> DrizzleConfig.dryMin = v,
						"The shortest a break between wet spells can last. Goes up to 600 days, for the driest deserts."),
				daySlider("Dry breaks, longest", () -> DrizzleConfig.dryMax, v -> DrizzleConfig.dryMax = v,
						"The longest a break between wet spells can last. Goes up to 600 days, for the driest deserts."));
		list.addSmall(
				slider("Lightest drizzle", 0.05, 1.0, 0.05, () -> DrizzleConfig.heavyMin, v -> DrizzleConfig.heavyMin = v, DrizzleScreen::percent,
						"The lightest the rain gets during a wet spell. 5% is a faint mist, 100% is full rain."),
				slider("Heaviest drizzle", 0.05, 1.0, 0.05, () -> DrizzleConfig.heavyMax, v -> DrizzleConfig.heavyMax = v, DrizzleScreen::percent,
						"The heaviest the rain gets during a wet spell."));
		list.addSmall(
				slider("Ups and downs", 0.0, 1.0, 0.05, () -> DrizzleConfig.variability, v -> DrizzleConfig.variability = v, DrizzleScreen::percent,
						"How much the rain gets heavier or lighter each time it changes."),
				slider("Changes every", 0.5, 20.0, 0.5, () -> DrizzleConfig.changeMinutes, v -> DrizzleConfig.changeMinutes = v, DrizzleScreen::minutes,
						"How often the rain gets a bit heavier or lighter, in real minutes (give or take a quarter)."));
		list.addSmall(
				toggle("World rain", () -> DrizzleConfig.worldRain, v -> DrizzleConfig.worldRain = v,
						"Also show the world's own rain when it's heavier than the forecast. Off keeps dry breaks dry."),
				null);

		list.addHeader(Component.literal("Rain"));
		list.addSmall(
				toggle("Particle rain", () -> DrizzleConfig.particleRain, v -> DrizzleConfig.particleRain = v,
						"Falling drops instead of Minecraft's rain sheets."),
				slider("Drops", 0.1, 3.0, 0.1, () -> DrizzleConfig.particleDensity, v -> DrizzleConfig.particleDensity = v, DrizzleScreen::percent,
						"How many drops fall. Lower it if your frame rate dips in heavy rain."));
		list.addSmall(
				slider("Wind", 0.0, 3.0, 0.1, () -> DrizzleConfig.windStrength, v -> DrizzleConfig.windStrength = v, DrizzleScreen::percent,
						"How hard the breeze pushes the drops sideways."),
				null);

		list.addHeader(Component.literal("Sound"));
		list.addSmall(
				toggle("Real rain sounds", () -> DrizzleConfig.customSounds, v -> DrizzleConfig.customSounds = v,
						"Your recorded rain loops, mixed by heaviness and shelter."),
				slider("Rain volume", 0.0, 2.0, 0.05, () -> DrizzleConfig.soundVolume, v -> DrizzleConfig.soundVolume = v, DrizzleScreen::percent,
						"Loudness of the rain sounds. The game's Weather volume also applies."));
		list.addSmall(
				toggle("Nature sounds", () -> DrizzleConfig.natureSounds, v -> DrizzleConfig.natureSounds = v,
						"Crows and ravens, rivers and frogs, the night chorus, mountain wind, and waves and gulls on the shore, by biome."),
				slider("Nature volume", 0.0, 2.0, 0.05, () -> DrizzleConfig.natureVolume, v -> DrizzleConfig.natureVolume = v, DrizzleScreen::percent,
						"Loudness of the nature sounds. The game's Ambient volume also applies."));

		list.addHeader(Component.literal("Boats"));
		list.addSmall(
				toggle("Ride the swells", () -> DrizzleConfig.boatWaves, v -> DrizzleConfig.boatWaves = v,
						"Boats rise, fall, pitch and roll with the Puget Overcast ocean swells. Only your screen changes."),
				slider("View rocking", 0.0, 1.5, 0.05, () -> DrizzleConfig.cameraSway, v -> DrizzleConfig.cameraSway = v, DrizzleScreen::percent,
						"How much your view tilts with the waves in a boat. At 0% your view stays level but still rises and falls."));

		list.addHeader(Component.literal("Far land"));
		list.addSmall(
				toggle("Far land", () -> DrizzleConfig.farLand, v -> DrizzleConfig.farLand = v,
						"Remember the land you explore, so Puget Overcast can draw it as hazy hills and coastlines past your render distance. Takes effect when you next join a world."),
				null);

		list.addHeader(Component.literal("Ship's clock"));
		list.addSmall(
				toggle("Ship's clock", () -> DrizzleConfig.shipsClock, v -> DrizzleConfig.shipsClock = v,
						"A brass ship's clock in a corner of the screen with the hour (12-hour) and the ship's bells and watch."),
				Button.builder(cornerLabel(), b -> {
					DrizzleConfig.clockCorner = Math.floorMod(DrizzleConfig.clockCorner + 1, 4);
					b.setMessage(cornerLabel());
					DrizzleConfig.save();
				}).tooltip(Tooltip.create(Component.literal("Which corner of the screen the ship's clock sits in."))).build());
		list.addSmall(
				toggle("Advisories", () -> DrizzleConfig.advisories, v -> DrizzleConfig.advisories = v,
						"Weather advisories on the clock's nameplate: one for the water (small craft advisory, gale or storm warning, wind in knots) and one for land (flood watch or warning, inches of rain today)."),
				slider("Clock size", 0.5, 2.0, 0.05, () -> DrizzleConfig.clockSize, v -> DrizzleConfig.clockSize = v, DrizzleScreen::percent,
						"How big the clock and its nameplate are. They grow and shrink with the window; at 100% the clock is about 8% of the window's height."));
		list.addSmall(
				slider("Clock offset", -6.0, 6.0, 1.0, () -> DrizzleConfig.clockOffset, v -> DrizzleConfig.clockOffset = v,
						v -> (v >= 0 ? "+" : "") + Math.round(v) + " h",
						"Moves the clock forward (or back) by whole hours. At +2 you wake at 8 AM, it gets light around 7 and dark around 9 PM."),
				Button.builder(unitLabel(), b -> {
					DrizzleConfig.celsius = !DrizzleConfig.celsius;
					b.setMessage(unitLabel());
					DrizzleConfig.save();
				}).tooltip(Tooltip.create(Component.literal("The temperature on the date plate, in Fahrenheit or Celsius. It snows instead of rains below 32°F (0°C)."))).build());
	}

	@Override
	protected void init() {
		super.init();
		sideForecast = new ForecastWidget(ForecastWidget.SIDE_W, 10 * ForecastWidget.SIDE_ROW_MAX + 6, true);
		addRenderableWidget(sideForecast);
		placeSideForecast();
	}

	@Override
	protected void repositionElements() {
		super.repositionElements();
		placeSideForecast();
	}

	// Centered in the space left of the settings; hidden when the window is too narrow for it
	private void placeSideForecast() {
		if (sideForecast == null) return;
		int room = (width - BIG) / 2 - 8;
		int top = layout.getHeaderHeight() + 4;
		int avail = layout.getContentHeight() - 8;
		int h = Math.min(10 * ForecastWidget.SIDE_ROW_MAX + 6, avail);
		sideForecast.setShown(room >= ForecastWidget.SIDE_W + 8 && h >= 10 * ForecastWidget.SIDE_ROW_MIN + 6);
		sideForecast.setHeight(h);
		sideForecast.setX(Math.max(4, (room - ForecastWidget.SIDE_W) / 2));
		sideForecast.setY(top + (avail - h) / 2);
	}

	@Override
	public void tick() {
		super.tick();
		refreshStatus();
	}

	@Override
	public void removed() {
		// Keep the min and max sliders in order, then save
		if (DrizzleConfig.wetMin > DrizzleConfig.wetMax) swapWet();
		if (DrizzleConfig.dryMin > DrizzleConfig.dryMax) swapDry();
		if (DrizzleConfig.heavyMin > DrizzleConfig.heavyMax) swapHeavy();
		DrizzleConfig.save();
		ForecastClock.flush();
		super.removed();
	}

	private static void swapWet() { double t = DrizzleConfig.wetMin; DrizzleConfig.wetMin = DrizzleConfig.wetMax; DrizzleConfig.wetMax = t; }
	private static void swapDry() { double t = DrizzleConfig.dryMin; DrizzleConfig.dryMin = DrizzleConfig.dryMax; DrizzleConfig.dryMax = t; }
	private static void swapHeavy() { double t = DrizzleConfig.heavyMin; DrizzleConfig.heavyMin = DrizzleConfig.heavyMax; DrizzleConfig.heavyMax = t; }

	private void refreshStatus() {
		if (status == null) return;
		status.setMessage(Component.literal(statusLine(minecraft)));
	}

	/** One line on the weather right now (also shown on the forecast screen). */
	static String statusLine(net.minecraft.client.Minecraft minecraft) {
		String text;
		switch (DrizzleConfig.mode) {
			case CLEAR -> text = "Rain is off on your screen.";
			case GAME -> text = "Showing the world's own weather.";
			case ALWAYS -> text = "Drizzling nonstop at " + percent(DrizzleConfig.alwaysHeaviness) + ".";
			case SQUALLS -> text = Squalls.pour() > 0.02F ? "A squall is pouring on you." : "Squalls about. Watch the southwest.";
			default -> {
				if (minecraft == null || minecraft.level == null) {
					text = "Join a world to see the forecast.";
				} else {
					Forecast.Status s = Forecast.status(ForecastClock.now());
					String left = duration(s.daysUntilChange());
					text = s.wet()
							? "Wet spell, " + percent(s.heaviness()) + " now. Clears in about " + left + "."
							: "Dry break. Drizzle rolls in in about " + left + ".";
					if (Squalls.pour() > 0.02F) text = "You're in a squall! " + text;
				}
			}
		}
		return text;
	}

	private Button modeButton(RainMode m) {
		Button b = Button.builder(modeLabel(m), btn -> {
			DrizzleConfig.mode = m;
			for (Map.Entry<RainMode, Button> en : modeButtons.entrySet()) en.getValue().setMessage(modeLabel(en.getKey()));
			refreshStatus();
		}).width(SMALL).tooltip(modeTooltip(m)).build();
		modeButtons.put(m, b);
		return b;
	}

	private static Component modeLabel(RainMode m) {
		return Component.literal(DrizzleConfig.mode == m ? "\u00bb " + m.label + " \u00ab" : m.label);
	}

	private static Tooltip modeTooltip(RainMode m) {
		String t = switch (m) {
			case FORECAST -> "Follows the Puget Sound forecast: wet spells and dry breaks. Squalls can march through during wet spells.";
			case SQUALLS -> "Mostly dry, with squalls marching through often: walls of heavy rain you can watch roll in and then get caught in.";
			case ALWAYS -> "Drizzles nonstop at the Always drizzle heaviness.";
			case CLEAR -> "No rain on your screen, even when the world itself is raining. Only you see this.";
			case GAME -> "The mod stays out of it and you see the world's own weather.";
		};
		return Tooltip.create(Component.literal(t));
	}


	// Plain-language duration: one Minecraft day is 20 real minutes
	/**
	 * How long until the weather changes, in game time: whole days from 10 days out, tenths of a day
	 * under 10, and under a day in hours and minutes to the nearest quarter hour.
	 */
	private static String duration(double days) {
		if (days >= 9.95) return Math.round(days) + " days";
		if (days >= 0.995) {
			String d = String.format(Locale.ROOT, "%.1f", days);
			return d + (d.equals("1.0") ? " day" : " days");
		}
		int quarters = (int) Math.max(1, Math.round(days * 24.0 * 4.0));   // game quarter hours
		int h = quarters / 4, m = (quarters % 4) * 15;
		if (h == 0) return m + " minutes";
		String hours = h == 1 ? "1 hour" : h + " hours";
		return m == 0 ? hours : hours + " " + m + " minutes";
	}

	private static String minutes(double v) {
		String n = Math.abs(v - Math.rint(v)) < 1e-6 ? Long.toString(Math.round(v)) : String.format(Locale.ROOT, "%.1f", v);
		return n + " min";
	}

	private static String percent(double v) {
		return Math.round(v * 100) + "%";
	}

	private static String days(double v) {
		String n = Math.abs(v - Math.rint(v)) < 1e-6 ? Long.toString(Math.round(v)) : String.format(Locale.ROOT, "%.2f", v).replaceAll("0+$", "");
		return n + (Math.abs(v - 1.0) < 1e-6 ? " day" : " days");
	}

	private static Component cornerLabel() {
		return Component.literal("Corner: " + ShipsClock.CORNERS[Math.floorMod(DrizzleConfig.clockCorner, 4)]);
	}

	private static String monthLabel() {
		return "Month: " + Season.monthName(Season.month(ForecastClock.now()));
	}

	private static Component unitLabel() {
		return Component.literal("Temperature: " + (DrizzleConfig.celsius ? "°C" : "°F"));
	}

	private Button toggle(String label, java.util.function.BooleanSupplier get, java.util.function.Consumer<Boolean> set, String tip) {
		return Button.builder(Component.literal(label + ": " + (get.getAsBoolean() ? "On" : "Off")), b -> {
			set.accept(!get.getAsBoolean());
			b.setMessage(Component.literal(label + ": " + (get.getAsBoolean() ? "On" : "Off")));
		}).width(SMALL).tooltip(Component.literal(tip)).build();
	}

	// Dry break lengths: quarter days up to 10, then coarser steps out to 600 days (a desert's years-long droughts)
	private static final double[] DRY_STOPS = dryStops();

	private static double[] dryStops() {
		java.util.List<Double> v = new java.util.ArrayList<>();
		for (double d = 0.25; d <= 10.0001; d += 0.25) v.add(d);
		for (double d = 12; d <= 30; d += 2) v.add(d);
		for (double d = 35; d <= 60; d += 5) v.add(d);
		for (double d = 70; d <= 100; d += 10) v.add(d);
		for (double d = 125; d <= 600; d += 25) v.add(d);
		double[] out = new double[v.size()];
		for (int i = 0; i < out.length; i++) out[i] = v.get(i);
		return out;
	}

	private Slider daySlider(String label, DoubleSupplier get, DoubleConsumer set, String tip) {
		Slider s = new Slider(label, 0.0, DRY_STOPS.length - 1, 1.0, () -> nearestStop(get.getAsDouble()),
				i -> set.accept(DRY_STOPS[(int) Math.round(i)]), i -> days(DRY_STOPS[(int) Math.round(i)]));
		s.setTooltip(Tooltip.create(Component.literal(tip)));
		return s;
	}

	private static double nearestStop(double v) {
		int best = 0;
		for (int i = 1; i < DRY_STOPS.length; i++) if (Math.abs(DRY_STOPS[i] - v) < Math.abs(DRY_STOPS[best] - v)) best = i;
		return best;
	}

	private Slider slider(String label, double min, double max, double step, DoubleSupplier get, DoubleConsumer set,
			DoubleFunction<String> format, String tip) {
		Slider s = new Slider(label, min, max, step, get, set, format);
		s.setTooltip(Tooltip.create(Component.literal(tip)));
		return s;
	}

	/** A slider that snaps to steps and writes straight into the config. */
	private final class Slider extends AbstractSliderButton {
		private final String label;
		private final double min, max, step;
		private final DoubleConsumer set;
		private final DoubleFunction<String> format;

		Slider(String label, double min, double max, double step, DoubleSupplier get, DoubleConsumer set, DoubleFunction<String> format) {
			super(0, 0, SMALL, H, Component.empty(), (clamp(get.getAsDouble(), min, max) - min) / (max - min));
			this.label = label;
			this.min = min;
			this.max = max;
			this.step = step;
			this.set = set;
			this.format = format;
			updateMessage();
		}

		private double current() {
			double v = min + value * (max - min);
			return clamp(Math.round(v / step) * step, min, max);
		}

		@Override
		protected void updateMessage() {
			setMessage(Component.literal(label + ": " + format.apply(current())));
		}

		@Override
		protected void applyValue() {
			set.accept(current());
			refreshStatus();
		}
	}

	private static double clamp(double v, double lo, double hi) {
		return Math.max(lo, Math.min(hi, v));
	}
}
