package net.pugetovercast.drizzle;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/**
 * The full forecast: the whole 96-day year on one plate, January at the top and December at the
 * bottom, 8 days a month. Days of this year that have already gone by show next year's forecast for
 * that date instead (90-odd days out), shaded so they stand apart. With the month locked, it shows
 * the next 96 days in order instead, all in the held month.
 */
final class FullForecastScreen extends Screen {
	// The plate is laid out at this size, then scaled to fit the window
	private static final int LEFT = 54, CELL_W = 108, CELL_H = 42, TOP = 30;
	private static final int PLATE_W = LEFT + 8 * CELL_W + 8, PLATE_H = TOP + 12 * CELL_H + 8;
	private static final String[] SHORT = {"Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"};

	private final Screen settingsParent;
	private final Options options;
	private ForecastWidget.Day[] cells = new ForecastWidget.Day[0];
	private int[] cellDay = new int[0];
	private boolean[] nextYear = new boolean[0];
	private int todayCell = -1;
	private String note = "";

	FullForecastScreen(Screen settingsParent, Options options) {
		super(Component.literal("Full forecast"));
		this.settingsParent = settingsParent;
		this.options = options;
	}

	@Override
	protected void init() {
		compute();
		addRenderableWidget(Button.builder(Component.literal("Back"), b -> onClose())
				.bounds((width - 150) / 2, height - 26, 150, 20).build());
	}

	@Override
	public void onClose() {
		minecraft.setScreenAndShow(new DrizzleScreen(settingsParent, options));
	}

	/** Lay out the year and work out every day's weather (once, when the screen opens). */
	private void compute() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		RainMode mode = DrizzleConfig.mode;
		if (mc.level == null || player == null) {
			note = "Join a world to see the forecast.";
			return;
		}
		if (mode != RainMode.FORECAST && mode != RainMode.SQUALLS && mode != RainMode.ALWAYS) {
			note = mode == RainMode.CLEAR ? "Rain is off: no forecast." : "Showing the world's own weather: no forecast.";
			return;
		}
		double now = ForecastClock.now();
		int today = (int) Math.floor(now);
		float px = Squalls.wrap(player.getX()), pz = Squalls.wrap(player.getZ());
		int n = 12 * Season.MONTH_DAYS;
		cells = new ForecastWidget.Day[n];
		cellDay = new int[n];
		nextYear = new boolean[n];
		// The forecast day this calendar year began on
		double c = now / Season.MONTH_DAYS + DrizzleConfig.monthOffset;
		int yearStart = (int) Math.round((Math.floor(c / 12.0) * 12.0 - DrizzleConfig.monthOffset) * Season.MONTH_DAYS);
		for (int i = 0; i < n; i++) {
			int d;
			if (DrizzleConfig.monthLocked) {
				d = today + i;   // a held month: just the next 96 days in a row
			} else {
				d = yearStart + i;
				if (d < today) {   // gone by: next year's forecast for this date
					d += n;
					nextYear[i] = true;
				}
			}
			if (d == today) todayCell = i;
			cellDay[i] = d;
			cells[i] = ForecastWidget.dayAt(d, now, mode, px, pz, "");
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		super.extractRenderState(g);
		g.centeredText(font, title, width / 2, 6, 0xFFFFFFFF);
		if (cells.length == 0) {
			g.centeredText(font, Component.literal(note), width / 2, height / 2, 0xFFA0A0A0);
			return;
		}
		String sub = DrizzleConfig.monthLocked
				? "Held in " + Season.monthName(DrizzleConfig.lockedMonth) + ": the next 96 days. Squall times are for where you're standing."
				: DrizzleConfig.region.label + ". Shaded days have gone by this year: they show next year's forecast. Squall times are for where you're standing.";
		g.centeredText(font, Component.literal(sub), width / 2, 17, 0xFFA0A0A0);

		// Scale the plate to the room between the titles and the Back button
		int availW = width - 8, availH = height - 30 - 32;
		float s = Math.min(1.0F, Math.min(availW / (float) PLATE_W, availH / (float) PLATE_H));
		int left = (int) ((width - PLATE_W * s) / 2), top = 30;
		g.pose().pushMatrix();
		g.pose().translate(left, top);
		g.pose().scale(s, s);
		try {
			drawPlate(g, font);
		} finally {
			g.pose().popMatrix();
		}
	}

	private void drawPlate(GuiGraphicsExtractor g, Font font) {
		g.fill(0, 0, PLATE_W, PLATE_H, ForecastWidget.BRASS_DARK);
		g.fill(1, 1, PLATE_W - 1, PLATE_H - 1, ForecastWidget.BRASS);
		g.fill(2, 2, PLATE_W - 2, PLATE_H - 2, ForecastWidget.NAVY);
		g.text(font, DrizzleConfig.region.label + "  ·  " + Season.label(ForecastClock.now()), 8, 10, ForecastWidget.CREAM, false);
		for (int m = 0; m < 12; m++) {
			int ry = TOP + m * CELL_H;
			// The month, and its season for this region
			int first = m * Season.MONTH_DAYS;
			String monthText = DrizzleConfig.monthLocked ? (m * 8 + 1) + "-" + (m * 8 + 8) : SHORT[m];
			g.text(font, monthText, 8, ry + 10, ForecastWidget.CREAM, false);
			if (!DrizzleConfig.monthLocked) g.text(font, Season.seasonName(cellDay[first] + 0.5), 8, ry + 21, ForecastWidget.DIM, false);
			if (m > 0) g.fill(6, ry, PLATE_W - 6, ry + 1, 0x40B58C3C);
			for (int j = 0; j < Season.MONTH_DAYS; j++) {
				int i = first + j;
				drawCell(g, font, LEFT + j * CELL_W, ry, i);
			}
		}
	}

	private void drawCell(GuiGraphicsExtractor g, Font font, int x, int y, int i) {
		ForecastWidget.Day d = cells[i];
		int d0 = cellDay[i];
		int bg = nextYear[i] ? 0xFF232B3C : 0xFF2C3A52;
		g.fill(x + 2, y + 2, x + CELL_W - 2, y + CELL_H - 2, bg);
		if (i == todayCell) {   // today: a brass frame
			g.fill(x + 1, y + 1, x + CELL_W - 1, y + 2, ForecastWidget.BRASS);
			g.fill(x + 1, y + CELL_H - 2, x + CELL_W - 1, y + CELL_H - 1, ForecastWidget.BRASS);
			g.fill(x + 1, y + 1, x + 2, y + CELL_H - 1, ForecastWidget.BRASS);
			g.fill(x + CELL_W - 2, y + 1, x + CELL_W - 1, y + CELL_H - 1, ForecastWidget.BRASS);
		}
		int dim = nextYear[i] ? 0xFF8A7F66 : ForecastWidget.DIM;
		int cream = nextYear[i] ? 0xFFBFB490 : ForecastWidget.CREAM;
		String date = i == todayCell ? "Today" : SHORT[Season.month(d0 + 0.5)] + " " + Season.dayOfMonth(d0 + 0.5);
		g.text(font, date, x + 5, y + 4, i == todayCell ? ForecastWidget.CREAM : dim, false);
		ForecastWidget.drawTemp(g, font, d, x + 5 + font.width(date) + 5, y + 4, dim, nextYear[i]);
		ForecastWidget.icon(g, ForecastWidget.iconFor(d), x + CELL_W - 17, y + 15);
		g.text(font, ForecastWidget.describe(d), x + 5, y + 14, cream, false);
		g.text(font, ForecastWidget.inchText(d), x + 5, y + 23, dim, false);
		if (d.squalls() >= 1) {
			String warn = ForecastWidget.squallText(d, false);
			if (font.width(warn) > CELL_W - 8) warn = ForecastWidget.squallText(d, true);
			if (font.width(warn) > CELL_W - 8) warn = (d.snowSquall() ? "Snow sq. " : "Sq. ") + ForecastWidget.clockText(d.squallAt());
			g.text(font, warn, x + 5, y + 32, ForecastWidget.AMBER, false);
		}
	}
}
