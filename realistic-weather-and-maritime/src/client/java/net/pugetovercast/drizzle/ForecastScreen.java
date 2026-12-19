package net.pugetovercast.drizzle;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * What the J key opens: the weather right now and the 10-day forecast, with a button through to the
 * Puget Drizzle settings.
 */
final class ForecastScreen extends Screen {
	private int panelW = 570;      // ten columns of 56, narrower on a small screen
	private StringWidget status;

	ForecastScreen() {
		super(Component.literal("Puget Drizzle · 10-day forecast"));
	}

	@Override
	protected void init() {
		panelW = Math.min(570, width - 16);
		int top = Math.max(32, height / 2 - 60);
		status = new StringWidget((width - panelW) / 2, top, panelW, 12, Component.literal(DrizzleScreen.statusLine(minecraft)), font);
		addRenderableWidget(status);
		ForecastWidget forecast = new ForecastWidget(panelW);
		forecast.setX((width - panelW) / 2);
		forecast.setY(top + 16);
		addRenderableWidget(forecast);
		int by = top + 16 + ForecastWidget.HEIGHT + 12;
		addRenderableWidget(Button.builder(Component.literal("Drizzle settings"),
				b -> minecraft.setScreenAndShow(new DrizzleScreen(this, minecraft.options)))
				.bounds(width / 2 - 154, by, 150, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
				.bounds(width / 2 + 4, by, 150, 20).build());
	}

	@Override
	public void tick() {
		super.tick();
		if (status != null) status.setMessage(Component.literal(DrizzleScreen.statusLine(minecraft)));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g) {
		super.extractRenderState(g);
		g.centeredText(font, title, width / 2, 15, 0xFFFFFFFF);
	}
}
