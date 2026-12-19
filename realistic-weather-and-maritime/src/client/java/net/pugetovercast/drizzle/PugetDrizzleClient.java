package net.pugetovercast.drizzle;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.resources.Identifier;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

/**
 * Makes your own game think it is drizzling during Puget Sound wet spells.
 * Minecraft then draws rain (with roof checks and splashes) and the shader pack sees it
 * as normal rain. The server and other players are unaffected.
 */
public final class PugetDrizzleClient implements ClientModInitializer {
	// 26.4 uses its own key numbers (SDL scancodes), so always go through InputConstants
	private static final int KEY_J = InputConstants.KEY_J;
	private static final int UNBOUND = InputConstants.UNKNOWN.getValue();

	private ClientLevel trackedLevel;
	private boolean overriding;
	private float serverRain;
	private float lastSet;
	private final RainAmbience ambience = new RainAmbience();
	private final ParticleRain particles = new ParticleRain();
	private final NatureAmbience nature = new NatureAmbience();
	private KeyMapping openSettings;
	private KeyMapping cycleMode;
	private boolean keysChecked;

	@Override
	public void onInitializeClient() {
		DrizzleConfig.load();
		openSettings = KeyMappingHelper.registerKeyMapping(
				new KeyMapping("key.puget_drizzle.settings", KEY_J, KeyMapping.Category.MISC));
		cycleMode = KeyMappingHelper.registerKeyMapping(
				new KeyMapping("key.puget_drizzle.cycle_mode", UNBOUND, KeyMapping.Category.MISC));
		ClientTickEvents.END_CLIENT_TICK.register(this::tick);
		ClientTickEvents.END_CLIENT_TICK.register(ambience::tick);
		ClientTickEvents.END_CLIENT_TICK.register(particles::tick);
		ClientTickEvents.END_CLIENT_TICK.register(nature::tick);
		ClientTickEvents.END_CLIENT_TICK.register(client -> BoatWaves.tick());
		ClientTickEvents.END_CLIENT_TICK.register(FlySpeed::tick);
		FlySpeed.register();
		// Far land: remember explored terrain for the shader's distant hills
		ClientLifecycleEvents.CLIENT_STARTED.register(FarLand::init);
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> FarLand.shutdown());
		ClientChunkEvents.CHUNK_LOAD.register(FarLand::chunkLoaded);
		ClientChunkEvents.CHUNK_UNLOAD.register(FarLand::chunkUnloaded);
		ClientTickEvents.END_CLIENT_TICK.register(FarLand::tick);
		// The ship's clock, drawn last so it sits over the rest of the HUD
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("puget_drizzle", "ships_clock"), ShipsClock::draw);
	}

	/**
	 * 1.4.0 could save an impossible key code to options.txt, which crashes the game when it
	 * checks held keys. If one of our keys has a code outside the keyboard's range, unbind it.
	 */
	private void repairKeys(Minecraft client) {
		if (keysChecked || client.options == null) return;
		keysChecked = true;
		boolean changed = false;
		for (KeyMapping k : new KeyMapping[] {openSettings, cycleMode}) {
			InputConstants.Key key = KeyMappingHelper.getBoundKeyOf(k);
			if (key.getType() == InputConstants.Type.KEYBOARD && (key.getValue() < 0 || key.getValue() >= 512)) {
				k.setKey(InputConstants.UNKNOWN);
				changed = true;
			}
		}
		if (changed) {
			KeyMapping.resetMapping();
			client.options.save();
		}
	}

	private void handleKeys(Minecraft client) {
		repairKeys(client);
		while (openSettings.consumeClick()) {
			client.setScreenAndShow(new DrizzleScreen(null, client.options));   // settings, with the forecast down the left side
		}
		while (cycleMode.consumeClick()) {
			DrizzleConfig.mode = DrizzleConfig.mode.next();
			DrizzleConfig.save();
			if (client.player != null) {
				client.player.sendOverlayMessage(Component.literal("Weather: " + DrizzleConfig.mode.label));
			}
		}
	}

	private void tick(Minecraft client) {
		handleKeys(client);
		ClientLevel level = client.level;
		if (level != trackedLevel) {
			// New world, server or dimension: start fresh from whatever the server says
			if (level == null) ForecastClock.leaveWorld();
			trackedLevel = level;
			overriding = false;
			WeatherGuard.guarding = false;
		}
		if (level == null) {
			SkyState.reset();
			return;
		}

		// The forecast keeps its own time, even while you're in the Nether or the End
		double days = ForecastClock.tick(client, level);
		// Sunny days in regions where the sky clears (Puget Overcast reads this as pugetClear)
		// (the daily cycles, like morning fog and afternoon storms, follow the world's own time of day)
		double dayFrac = Math.floorMod(level.getDefaultClockTime(), 24000L) / 24000.0;
		SkyState.tick(DrizzleConfig.mode, level.dimension() == Level.OVERWORLD, days, dayFrac);

		RainMode mode = DrizzleConfig.mode;
		boolean active = mode != RainMode.GAME && level.dimension() == Level.OVERWORLD;
		float current = level.getRainLevel(1.0F);

		// The server's own rain: what it last sent (kept aside while we run the weather)
		if (!overriding) {
			serverRain = current;
			WeatherGuard.serverRain = current;
			WeatherGuard.serverThunder = level.getThunderLevel(1.0F);
		} else {
			serverRain = WeatherGuard.serverRain;
		}

		// Squalls: how often they come depends on the mode; in Forecast they come in wet spells and dry ones alike
		float squallsWanted = 0.0F;
		// (in regions with afternoon storms, they build up most afternoons)
		if (active && (mode == RainMode.FORECAST || mode == RainMode.SQUALLS))
			squallsWanted = Forecast.squallActivity(days, dayFrac, Season.squalls(days));
		Squalls.tick(client, squallsWanted);
		Lantern.tick(client);
		Temperature.tick(level, client.player, days, dayFrac, level.getRainLevel(1.0F), Squalls.pour());

		if (!active) {
			if (overriding) {
				WeatherGuard.guarding = false;
				WeatherGuard.ours = true;
				level.setRainLevel(WeatherGuard.serverRain);
				level.setThunderLevel(WeatherGuard.serverThunder);
				WeatherGuard.ours = false;
				overriding = false;
			}
			return;
		}

		float target = switch (mode) {
			case CLEAR -> 0.0F;
			case ALWAYS -> (float) DrizzleConfig.alwaysHeaviness;
			case SQUALLS -> 0.0F;
			default -> Forecast.drizzle(days);
		};
		// A squall pours on top of whatever is already falling: a light drizzle turns into a
		// downpour, and full rain gets heavier still (denser drops and louder rain, see Squalls.here)
		float squall = Squalls.pour();
		if (mode != RainMode.CLEAR) target = target + (1.0F - target) * squall;
		// Optionally let the world's own rain show through when it's heavier
		if (DrizzleConfig.worldRain && mode != RainMode.CLEAR) target = Math.max(target, serverRain);

		// Ease toward the target so switching modes rolls the rain in or out instead of snapping
		// (a squall's leading edge arrives faster: the wall of rain marches in)
		float rate = squall > 0.05F ? 0.03F : 0.01F;
		float eased = overriding ? current + Math.max(-rate, Math.min(rate, target - current)) : target;

		WeatherGuard.ours = true;
		level.setRainLevel(eased);
		// No thunder from the server's weather unless its rain is let through
		level.setThunderLevel(DrizzleConfig.worldRain && mode != RainMode.CLEAR ? WeatherGuard.serverThunder : 0.0F);
		WeatherGuard.ours = false;
		WeatherGuard.guarding = true;
		lastSet = eased;
		overriding = true;
	}
}
