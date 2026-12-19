package net.pugetovercast.drizzle;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;

/**
 * A small ship's clock in the corner of the screen: a brass bezel with porthole bolts round an ivory
 * dial (hour marks, a little anchor, navy hands), and a navy nameplate beside it with the hour
 * ("4 PM") and the ship's bells and watch. Sits in whichever corner the player picks. Game time runs
 * from 6 AM at tick 0.
 * Drawn entirely in code, one GUI pixel per clock pixel, so it scales with the GUI like the rest of the HUD.
 */
final class ShipsClock {
	static final int SIZE = 40;               // the clock face, in GUI pixels
	private static final int[] DIAL = bakeDial();

	private ShipsClock() {}

	// ---- Colors (ARGB) ----------------------------------------------------------------------
	private static final int NAVY = 0xFF1A2640;
	private static final int HAND = 0xFF141C30;
	private static final int CREAM = 0xFFF0E2B4;
	private static final int PLATE = 0xF0182238;

	private static int rgb(double r, double g, double b) {
		int ri = (int) Math.max(0, Math.min(255, Math.round(r)));
		int gi = (int) Math.max(0, Math.min(255, Math.round(g)));
		int bi = (int) Math.max(0, Math.min(255, Math.round(b)));
		return 0xFF000000 | (ri << 16) | (gi << 8) | bi;
	}

	private static int mix(int a, int b, double t) {
		t = Math.max(0.0, Math.min(1.0, t));
		return rgb(((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t,
				((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t,
				(a & 255) * (1 - t) + (b & 255) * t);
	}

	/** The parts of the clock that never move: bezel, bolts, dial, hour marks and anchor. */
	static int[] bakeDial() {
		int[] px = new int[SIZE * SIZE];
		double c = (SIZE - 1) / 2.0;
		int brass = 0xFFB58C3C, brassHi = 0xFFF0CF78, brassLo = 0xFF6E4E1E, edge = 0xFF3C2810;
		int rim = 0xFF2A1E14, ivory = 0xFFEDE4C8, ivoryEdge = 0xFFC9BA92;
		for (int y = 0; y < SIZE; y++) {
			for (int x = 0; x < SIZE; x++) {
				double dx = x - c, dy = y - c, d = Math.sqrt(dx * dx + dy * dy);
				int col = 0;
				if (d <= c + 0.5) {
					if (d > c - 0.6) col = edge;                                  // dark outer edge
					else if (d > c - 3.2) {                                       // brass bezel, lit from the top left
						double light = (-dx - dy) / (d * 1.414);
						col = light >= 0 ? mix(brass, brassHi, light) : mix(brass, brassLo, -light);
						// a polished band round the middle of the bezel
						if (Math.abs(d - (c - 1.9)) < 0.5) col = mix(col, brassHi, 0.25);
					} else if (d > c - 4.0) col = rim;                            // shadow line inside the bezel
					else col = mix(ivory, ivoryEdge, Math.pow(d / (c - 4.0), 3)); // the dial, yellowed at the edge
				}
				px[y * SIZE + x] = col;
			}
		}
		// Four bolts on the bezel, like a porthole
		for (int k = 0; k < 4; k++) {
			double a = Math.PI / 4 + k * Math.PI / 2, r = c - 1.7;
			int bx = (int) Math.round(c + Math.cos(a) * r), by = (int) Math.round(c + Math.sin(a) * r);
			set(px, bx, by, 0xFF3A2810);
			set(px, bx + 1, by, 0xFF3A2810);
			set(px, bx, by + 1, 0xFF3A2810);
			set(px, bx + 1, by + 1, 0xFF5A4020);
			set(px, bx, by, 0xFFFFE6A0);       // a glint on each bolt
		}
		// Hour marks: longer and doubled at 12, longer at 3, 6 and 9
		double inner = c - 4.6;
		for (int h = 0; h < 12; h++) {
			double a = h * Math.PI / 6;
			double len = h % 3 == 0 ? 3.6 : 2.0;
			for (double r = inner - len; r <= inner; r += 0.25) {
				int x = (int) Math.round(c + Math.sin(a) * r), y = (int) Math.round(c - Math.cos(a) * r);
				set(px, x, y, NAVY);
				if (h == 0) set(px, x + 1, y, NAVY);
			}
		}
		// A small anchor below the center
		String[] anchor = {
				"..#..",
				".###.",
				"..#..",
				"..#..",
				"#.#.#",
				".###.",
		};
		int ax = (int) Math.round(c) - 2, ay = (int) Math.round(c) + 5;
		for (int j = 0; j < anchor.length; j++)
			for (int i = 0; i < anchor[j].length(); i++)
				if (anchor[j].charAt(i) == '#') set(px, ax + i, ay + j, 0xFF6F7A8E);
		return px;
	}

	private static void set(int[] px, int x, int y, int col) {
		if (x >= 0 && y >= 0 && x < SIZE && y < SIZE) px[y * SIZE + x] = col;
	}

	private static void line(int[] px, double a, double len, int thick, int col) {
		double c = (SIZE - 1) / 2.0;
		for (double r = -1.5; r <= len; r += 0.25) {
			double x = c + Math.sin(a) * r, y = c - Math.cos(a) * r;
			int ix = (int) Math.round(x), iy = (int) Math.round(y);
			set(px, ix, iy, col);
			if (thick > 1) {
				// widen sideways to the hand's direction
				int ox = Math.abs(Math.cos(a)) > Math.abs(Math.sin(a)) ? 1 : 0, oy = 1 - ox;
				set(px, ix + ox, iy + oy, col);
			}
		}
	}

	/** The whole clock face for a time of day (minutes since midnight). */
	static int[] face(int minutes) {
		int[] px = DIAL.clone();
		double hourA = ((minutes / 60.0) % 12.0) / 12.0 * Math.PI * 2;
		double minA = (minutes % 60) / 60.0 * Math.PI * 2;
		line(px, hourA, 8.0, 2, HAND);
		line(px, minA, 12.5, 1, HAND);
		int ci = (SIZE - 1) / 2;
		set(px, ci, ci, 0xFFD8AE58); set(px, ci + 1, ci, 0xFFB58C3C);
		set(px, ci, ci + 1, 0xFFB58C3C); set(px, ci + 1, ci + 1, 0xFF8A6428);
		return px;
	}

	// ---- Time ----------------------------------------------------------------------------------
	/** Minutes since midnight for a game day time in ticks (tick 0 is 6 AM). */
	static int minutesOfDay(long ticks) {
		long t = Math.floorMod(ticks, 24000L);
		// Tick 0 (when you wake up) is 6 AM, moved by the clock offset setting
		long shift = 360L + 60L * Math.round(DrizzleConfig.clockOffset);
		return (int) Math.floorMod(t * 1440L / 24000L + shift, 1440L);
	}

	/** Just the hour, 12-hour style: "4 PM", "12 AM" (the hands show the minutes). */
	static String twelveHour(int minutes) {
		int h = minutes / 60;
		int h12 = h % 12 == 0 ? 12 : h % 12;
		return h12 + (h < 12 ? " AM" : " PM");
	}

	/** The four corners the clock can sit in, in the order the settings button steps through them. */
	static final String[] CORNERS = {"Bottom right", "Bottom left", "Top right", "Top left"};

	/** Ship's bells and watch: a bell every half hour, eight bells to end each four-hour watch. */
	static String bells(int minutes) {
		int half = minutes / 30;
		int b = half % 8;
		if (b == 0) b = 8;
		// eight bells closes the watch that's ending, so name the watch from just before the bell
		int h = Math.floorMod(minutes - 1, 1440) / 60;
		String watch;
		if (h < 4) watch = "Middle watch";
		else if (h < 8) watch = "Morning watch";
		else if (h < 12) watch = "Forenoon watch";
		else if (h < 16) watch = "Afternoon watch";
		else if (h < 18) watch = "First dog watch";
		else if (h < 20) watch = "Last dog watch";
		else watch = "First watch";
		return b + (b == 1 ? " bell · " : " bells · ") + watch;
	}

	// ---- Drawing -----------------------------------------------------------------------------
	static void draw(GuiGraphicsExtractor g) {
		if (!DrizzleConfig.shipsClock) return;
		Minecraft mc = Minecraft.getInstance();
		ClientLevel level = mc.level;
		if (level == null || mc.gui.hud.isHidden()) return;
		int minutes = minutesOfDay(level.getOverworldClockTime());
		Font font = mc.font;

		// Size by the window, not the GUI scale: about 8% of the window's height for the clock face
		// (times the Clock size setting), in whole screen pixels per clock pixel so the pixel art stays crisp
		int winH = mc.getWindow().getHeight();
		double guiScale = (double) winH / Math.max(1, g.guiHeight());
		int perPixel = (int) Math.max(1, Math.round(winH * 0.08 * DrizzleConfig.clockSize / SIZE));
		float s = (float) (perPixel / guiScale);
		int screenW = (int) Math.floor(g.guiWidth() / s), screenH = (int) Math.floor(g.guiHeight() / s);
		g.pose().pushMatrix();
		g.pose().scale(s, s);
		try {
			drawScaled(g, font, minutes, screenW, screenH);
		} finally {
			g.pose().popMatrix();
		}
	}

	/** Everything in clock pixels, on a screen screenW x screenH clock pixels in size. */
	private static void drawScaled(GuiGraphicsExtractor g, Font font, int minutes, int screenW, int screenH) {
		int margin = 4;
		int corner = Math.floorMod(DrizzleConfig.clockCorner, 4);
		boolean right = corner == 0 || corner == 2, bottom = corner == 0 || corner == 1;
		int x0 = right ? screenW - margin - SIZE : margin;
		int y0 = bottom ? screenH - margin - SIZE : margin;

		// The nameplate beside the clock, on the side toward the middle of the screen: navy with a
		// brass border
		String time = twelveHour(minutes), watch = bells(minutes);
		Advisories.Line sea = null, land = null;
		if (DrizzleConfig.advisories) {
			Advisories.update();
			sea = Advisories.sea();
			land = Advisories.land();
		}
		boolean adv = sea != null && land != null;
		int tw = Math.max(font.width(time), font.width(watch));
		if (adv) tw = Math.max(tw, Math.max(font.width(sea.text()), font.width(land.text())));
		int pw = tw + 10, ph = adv ? 46 : 24;
		int px0 = right ? x0 - 3 - pw : x0 + SIZE + 3, py0 = y0 + (SIZE - ph) / 2;
		g.fill(px0, py0, px0 + pw, py0 + ph, 0xFF6E4E1E);
		g.fill(px0 + 1, py0 + 1, px0 + pw - 1, py0 + ph - 1, 0xFFB58C3C);
		g.fill(px0 + 2, py0 + 2, px0 + pw - 2, py0 + ph - 2, PLATE);
		g.text(font, time, px0 + (pw - font.width(time)) / 2, py0 + 4, CREAM, false);
		g.text(font, watch, px0 + (pw - font.width(watch)) / 2, py0 + 13, 0xFFB8A57A, false);
		if (adv) {
			g.fill(px0 + 5, py0 + 23, px0 + pw - 5, py0 + 24, 0x60B58C3C);   // brass rule above the advisories
			g.text(font, sea.text(), px0 + (pw - font.width(sea.text())) / 2, py0 + 26, sea.color(), false);
			g.text(font, land.text(), px0 + (pw - font.width(land.text())) / 2, py0 + 35, land.color(), false);
		}

		// The date and season on a small plate of its own, above the clock (below it in a top corner)
		String date = Season.label(ForecastClock.now());
		// ...with the temperature on its right
		String temp = Temperature.text();
		int gap = temp.isEmpty() ? 0 : 10 + font.width(temp);
		int dw = font.width(date) + 10 + gap, dh = 13;
		// lined up with the left edge of the time and advisories plate
		int dx0 = Math.max(0, Math.min(screenW - dw, px0));
		int top = Math.min(y0, py0), base = Math.max(y0 + SIZE, py0 + ph);
		int dy0 = bottom ? top - 3 - dh : base + 3;
		g.fill(dx0, dy0, dx0 + dw, dy0 + dh, 0xFF6E4E1E);
		g.fill(dx0 + 1, dy0 + 1, dx0 + dw - 1, dy0 + dh - 1, 0xFFB58C3C);
		g.fill(dx0 + 2, dy0 + 2, dx0 + dw - 2, dy0 + dh - 2, PLATE);
		g.text(font, date, dx0 + 5, dy0 + 3, CREAM, false);
		if (!temp.isEmpty()) {
			int tx = dx0 + dw - 5 - font.width(temp);
			g.fill(tx - 6, dy0 + 3, tx - 5, dy0 + dh - 3, 0x60B58C3C);   // brass divider
			g.text(font, temp, tx, dy0 + 3, Temperature.snowHere() > 0.5F ? 0xFFBFD8EE : CREAM, false);
		}

		// The clock face, drawn as runs of same-colored pixels along each row
		int[] px = face(minutes);
		for (int y = 0; y < SIZE; y++) {
			int x = 0;
			while (x < SIZE) {
				int col = px[y * SIZE + x];
				int end = x + 1;
				while (end < SIZE && px[y * SIZE + end] == col) end++;
				if ((col >>> 24) != 0) g.fill(x0 + x, y0 + y, x0 + end, y0 + y + 1, col);
				x = end;
			}
		}
	}
}
