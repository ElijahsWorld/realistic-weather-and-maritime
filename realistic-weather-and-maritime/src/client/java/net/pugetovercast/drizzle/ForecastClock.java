package net.pugetovercast.drizzle;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.server.IntegratedServer;

/**
 * The forecast's own clock, one per world or server, saved in config/puget_drizzle_clocks.properties.
 *
 * It runs at normal Minecraft speed while you play, even on servers and Realms that freeze the
 * time of day, so the forecast always moves along. When the world's clock jumps forward (sleeping,
 * /time add) the forecast jumps forward with it. A brand new world starts from its current day.
 */
final class ForecastClock {
	private ForecastClock() {}

	private static final Properties saved = new Properties();
	private static boolean loaded;
	private static String key;
	private static double days;
	private static long lastWorldTicks;
	private static int ticksSinceSave;

	/** Call once per client tick. Returns the forecast day for the current world. */
	static double tick(Minecraft client, ClientLevel level) {
		load();
		String k = keyFor(client);
		long world = level.getDefaultClockTime();
		if (!k.equals(key)) {
			flush();
			key = k;
			String v = saved.getProperty(k);
			double start = Math.max(0.0, world / 24000.0);
			try {
				days = v != null ? Double.parseDouble(v) : start;
			} catch (NumberFormatException e) {
				days = start;
			}
			lastWorldTicks = world;
		}

		if (!client.isPaused()) {
			long jump = world - lastWorldTicks;
			// Normal play moves the world clock 1 tick at a time (with small network corrections).
			// A big forward jump means a night was slept through or time was skipped.
			days += (jump > 40 && jump < 24000L * 30) ? jump / 24000.0 : 1.0 / 24000.0;
		}
		lastWorldTicks = world;

		if (++ticksSinceSave >= 600) flush(); // every 30 seconds
		return days;
	}

	static double now() {
		return days;
	}

	/** Write the current position to disk (also called when leaving a world). */
	static void flush() {
		ticksSinceSave = 0;
		if (key == null) return;
		saved.setProperty(key, Double.toString(days));
		Path f = file();
		try (Writer w = Files.newBufferedWriter(f, StandardCharsets.UTF_8)) {
			saved.store(w, "Realistic Weather and Maritime forecast position for each world, in Minecraft days");
		} catch (IOException ignored) {
		}
	}

	static void leaveWorld() {
		flush();
		key = null;
	}

	private static void load() {
		if (loaded) return;
		loaded = true;
		Path f = file();
		if (Files.exists(f)) {
			try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
				saved.load(r);
			} catch (IOException ignored) {
			}
		}
	}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("puget_drizzle_clocks.properties");
	}

	private static String keyFor(Minecraft client) {
		IntegratedServer sp = client.getSingleplayerServer();
		if (sp != null) return "world." + clean(sp.getWorldData().getLevelName());
		ServerData server = client.getCurrentServer();
		if (server != null) {
			String id = server.ip != null && !server.ip.isBlank() ? server.ip : server.name;
			if (id != null && !id.isBlank()) return "server." + clean(id);
		}
		return "server.unknown";
	}

	private static String clean(String s) {
		return s.trim().toLowerCase().replaceAll("[^a-z0-9._-]+", "_");
	}
}
