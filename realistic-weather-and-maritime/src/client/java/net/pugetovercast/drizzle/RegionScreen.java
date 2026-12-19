package net.pugetovercast.drizzle;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Pick a weather region: one button per region, grayest first, each with a little sky swatch showing
 * how much of the year is gray there (gray share against blue). The current region is marked.
 * Picking one fills in the forecast sliders with that region's weather and goes back to the settings.
 */
final class RegionScreen extends Screen {
	private static final int BTN_W = 150, SW_W = 46, H = 20, GAP = 4, COL_GAP = 14;
	private final Screen settingsParent;    // what the settings screen goes back to
	private final Options options;
	private final List<int[]> swatches = new ArrayList<>();   // x, y, and the region's ordinal
	private int footerY;

	RegionScreen(Screen settingsParent, Options options) {
		super(Component.literal("Weather region"));
		this.settingsParent = settingsParent;
		this.options = options;
	}

	@Override
	protected void init() {
		swatches.clear();
		Region[] all = Region.values().clone();
		Arrays.sort(all, Comparator.comparingDouble(Region::gray).reversed());
		// Grayest at the top left, reading down then across: two columns, or more when the window is
		// too short for them (with narrower buttons if it's narrow too)
		int cols = 2;
		while (cols < 4 && 40 + ((all.length + cols - 1) / cols) * (H + GAP) + H + 16 > height) cols++;
		int rows = (all.length + cols - 1) / cols;
		int btnW = Math.max(96, Math.min(BTN_W, (width - 8 - (cols - 1) * COL_GAP) / cols - SW_W - GAP));
		int colW = SW_W + GAP + btnW;
		int left = (width - (colW * cols + COL_GAP * (cols - 1))) / 2;
		int top = Math.max(40, (height - (rows * (H + GAP) + H + 16)) / 2);
		for (int i = 0; i < all.length; i++) {
			Region r = all[i];
			int col = i / rows, row = i % rows;
			int x = left + col * (colW + COL_GAP), y = top + row * (H + GAP);
			swatches.add(new int[] {x, y, r.ordinal()});
			boolean current = r == DrizzleConfig.region;
			String label = current ? "\u00bb " + r.label + " \u00ab" : r.label;
			addRenderableWidget(Button.builder(Component.literal(label), b -> {
				r.apply();
				DrizzleConfig.save();
				back();
			}).bounds(x + SW_W + GAP, y, btnW, H).tooltip(Tooltip.create(Component.literal(
					r.description + " About " + (int) Math.floor(r.gray() * 100) + "% of daylight hours are gray."))).build());
		}
		footerY = top + rows * (H + GAP) + 10;
		addRenderableWidget(Button.builder(Component.literal("Back"), b -> back()).bounds((width - 150) / 2, footerY, 150, H).build());
	}

	private void back() {
		minecraft.setScreenAndShow(new DrizzleScreen(settingsParent, options));
	}

	@Override
	public void onClose() {
		back();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		super.extractRenderState(g);
		g.centeredText(font, title, width / 2, 14, 0xFFFFFFFF);
		g.centeredText(font, Component.literal("Grayest first. The swatch shows how much of the year is gray (against blue sky)."), width / 2, 26, 0xFFA0A0A0);
		Region[] values = Region.values();
		for (int[] s : swatches) {
			Region r = values[s[2]];
			int x = s[0], y = s[1];
			// A strip of sky: gray cloud on the left for the gray share, blue for the rest
			g.fill(x, y, x + SW_W, y + H, 0xFF1A1E26);                          // frame
			int ix = x + 1, iw = SW_W - 2, iy = y + 1, ih = H - 2;
			int grayW = (int) Math.round(iw * r.gray());
			g.fill(ix, iy, ix + iw, iy + ih, 0xFF4F8FD6);                       // blue sky
			g.fill(ix, iy, ix + grayW, iy + ih, 0xFF8E949E);                    // gray cloud
			g.fill(ix, iy, ix + grayW, iy + ih / 3, 0xFFA3A9B2);                // lighter cloud tops
			if (grayW > 1 && grayW < iw) g.fill(ix + grayW - 1, iy, ix + grayW, iy + ih, 0xFFB8BEC6);   // soft edge
			g.centeredText(font, Component.literal((int) Math.floor(r.gray() * 100) + "%"), x + SW_W / 2, y + 6, 0xFFFFFFFF);
		}
	}
}
