package net.pugetovercast.drizzle;

import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;

/**
 * Puget Sound nature sounds, by biome:
 *  - crows and ravens everywhere except arid biomes and swamps (daytime)
 *  - rivers: water and frogs day and night; swamps: the same, but only at night
 *  - at night in rivers and swamps: the night chorus
 *  - windy biomes (peaks, windswept, ice spikes, snowy plains, cold and frozen oceans): mountain wind
 *  - beaches and stony shores: waves, and gulls by day
 * Biomes are sampled in a ring around you, so sounds fade in and out as you cross a border.
 * Everything gets quieter indoors and underground. Uses the game's Ambient volume slider.
 */
final class NatureAmbience {
	private static final Set<String> ARID = Set.of("desert", "badlands", "eroded_badlands", "wooded_badlands",
			"savanna", "savanna_plateau", "windswept_savanna");
	private static final Set<String> SWAMP = Set.of("swamp", "mangrove_swamp");
	private static final Set<String> RIVER = Set.of("river");
	private static final Set<String> WINDY = Set.of("jagged_peaks", "frozen_peaks", "stony_peaks", "snowy_slopes",
			"windswept_hills", "windswept_forest", "windswept_gravelly_hills", "windswept_savanna", "ice_spikes",
			"snowy_plains", "cold_ocean", "deep_cold_ocean", "frozen_ocean", "deep_frozen_ocean");
	private static final Set<String> SHORE = Set.of("beach", "snowy_beach", "stony_shore");

	private static final String[] BEDS = {"ambient.rivers_and_swamps", "ambient.swamps_night", "ambient.mountain_wind", "ambient.waves"};
	private static final SoundEvent CROW = event("bird.crow");
	private static final SoundEvent RAVEN = event("bird.raven");
	private static final SoundEvent GULL = event("bird.gull");

	private final Bed[] beds = new Bed[BEDS.length];
	private final float[] target = new float[BEDS.length];
	private final RandomSource random = RandomSource.create();
	// Biome shares around you (0 to 1), refreshed once a second
	private float river, swamp, windy, shore;
	private boolean birdsHere;
	private int sampleTimer, crowTimer = 200, gullTimer = 100;

	private static SoundEvent event(String name) {
		return SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("puget_drizzle", name));
	}

	void tick(Minecraft client) {
		ClientLevel level = client.level;
		LocalPlayer player = client.player;
		if (level == null || player == null || !DrizzleConfig.natureSounds || level.dimension() != Level.OVERWORLD) {
			stopAll();
			return;
		}
		if (--sampleTimer <= 0) {
			sampleTimer = 20;
			sampleBiomes(level, player.blockPosition());
		}

		BlockPos eye = BlockPos.containing(player.getEyePosition());
		float sky = level.getBrightness(LightLayer.SKY, eye) / 15.0F;
		float outdoors = smooth(0.35F, 0.95F, sky);                 // quieter indoors and underground
		float hear = 0.25F + 0.75F * outdoors;
		float night = nightFactor(level);
		float day = 1.0F - night;
		float vol = (float) DrizzleConfig.natureVolume;
		float altitude = smooth(70.0F, 150.0F, (float) player.getY());

		target[0] = Math.min(1.0F, river + swamp * night) * hear * vol;                    // rivers and swamps
		target[1] = Math.min(1.0F, swamp + river) * night * hear * vol;                    // night chorus
		target[2] = windy * (0.65F + 0.35F * altitude) * (0.15F + 0.85F * outdoors) * vol; // mountain wind
		target[3] = shore * hear * vol;                                                     // waves

		for (int i = 0; i < beds.length; i++) {
			// Restart a bed that Minecraft had no room to play (it streams only a few sounds at once)
			if (beds[i] != null && !beds[i].isStopped() && target[i] > 0.003F
					&& ++beds[i].age % 40 == 0 && !client.getSoundManager().isActive(beds[i])) {
				beds[i].halt();
			}
			if (target[i] > 0.003F && (beds[i] == null || beds[i].isStopped())) {
				beds[i] = new Bed(BEDS[i]);
				client.getSoundManager().play(beds[i]);
			}
			if (beds[i] != null) beds[i].want = target[i];
		}

		calls(client, level, player, day, hear, vol);
	}

	/** Crows, ravens and gulls, each from a spot somewhere around you. */
	private void calls(Minecraft client, ClientLevel level, LocalPlayer player, float day, float hear, float vol) {
		float rain = level.getRainLevel(1.0F);
		// Crows and ravens: about every 25 seconds by day, rarer in heavy rain, none at night
		if (birdsHere && day > 0.5F && --crowTimer <= 0) {
			crowTimer = 300 + random.nextInt(500);
			if (rain > 0.6F && random.nextFloat() < 0.5F) crowTimer += 400;
			boolean raven = random.nextFloat() < 0.35F + 0.30F * windy;   // ravens like the windy high country
			playAround(client, player, raven ? RAVEN : CROW, (0.55F + 0.45F * random.nextFloat()) * hear * vol, 14, 40, 6, 22);
		}
		// Gulls along the shore by day
		if (shore > 0.3F && day > 0.5F && --gullTimer <= 0) {
			gullTimer = 120 + random.nextInt(260);
			playAround(client, player, GULL, (0.5F + 0.5F * random.nextFloat()) * hear * vol * shore, 10, 32, 4, 16);
		}
	}

	private void playAround(Minecraft client, LocalPlayer player, SoundEvent sound, float volume,
			int minDist, int maxDist, int minUp, int maxUp) {
		if (volume <= 0.01F) return;
		double angle = random.nextDouble() * Math.PI * 2.0;
		double dist = minDist + random.nextDouble() * (maxDist - minDist);
		BlockPos at = BlockPos.containing(player.getX() + Math.cos(angle) * dist,
				player.getY() + minUp + random.nextInt(maxUp - minUp + 1),
				player.getZ() + Math.sin(angle) * dist);
		float pitch = 0.92F + 0.16F * random.nextFloat();
		client.getSoundManager().play(new SimpleSoundInstance(sound, SoundSource.AMBIENT, volume, pitch, random, at));
	}

	/** Shares of each kind of biome in a ring around you, and whether crows and ravens belong here. */
	private void sampleBiomes(ClientLevel level, BlockPos center) {
		int n = 0, r = 0, s = 0, w = 0, sh = 0;
		int y = center.getY();
		for (int ring = 0; ring <= 2; ring++) {
			int radius = ring * 16;
			int points = ring == 0 ? 1 : 8;
			for (int k = 0; k < points; k++) {
				double a = k * Math.PI * 2.0 / points;
				int x = center.getX() + (int) Math.round(Math.cos(a) * radius);
				int z = center.getZ() + (int) Math.round(Math.sin(a) * radius);
				String id = biomeId(level.getBiome(x, y, z));
				int weight = ring == 0 ? 4 : (ring == 1 ? 2 : 1);
				n += weight;
				if (RIVER.contains(id)) r += weight;
				if (SWAMP.contains(id)) s += weight;
				if (WINDY.contains(id)) w += weight;
				if (SHORE.contains(id)) sh += weight;
			}
		}
		river = Math.min(1.0F, r * 2.0F / n);    // a river is narrow: count it fully once it's a good share
		swamp = Math.min(1.0F, s * 1.4F / n);
		windy = Math.min(1.0F, w * 1.4F / n);
		shore = Math.min(1.0F, sh * 2.0F / n);
		String here = biomeId(level.getBiome(center.getX(), y, center.getZ()));
		birdsHere = !ARID.contains(here) && !SWAMP.contains(here);
	}

	private static String biomeId(Holder<Biome> biome) {
		return biome == null ? "" : biome.unwrapKey().map(k -> k.identifier().getPath()).orElse("");
	}

	/** 0 by day, 1 at night, easing through dusk and dawn. */
	private static float nightFactor(ClientLevel level) {
		float t = (float) Math.floorMod(level.getDefaultClockTime(), 24000L);
		return smooth(12300.0F, 13500.0F, t) * (1.0F - smooth(22500.0F, 23700.0F, t));
	}

	void stopAll() {
		for (int i = 0; i < beds.length; i++) {
			if (beds[i] != null) beds[i].halt();
			beds[i] = null;
		}
	}

	private static float smooth(float e0, float e1, float x) {
		float t = Math.max(0.0F, Math.min(1.0F, (x - e0) / (e1 - e0)));
		return t * t * (3.0F - 2.0F * t);
	}

	/** A looping background layer that eases toward the volume it's given (about 4 seconds). */
	private static final class Bed extends AbstractTickableSoundInstance {
		float want;
		int age;

		Bed(String name) {
			super(event(name), SoundSource.AMBIENT, RandomSource.create());
			this.looping = true;
			this.delay = 0;
			this.volume = 0.0F;
			this.relative = true;
			this.attenuation = SoundInstance.Attenuation.NONE;
		}

		@Override
		public void tick() {
			this.volume += (want - this.volume) * 0.012F;
			if (want <= 0.003F && this.volume < 0.004F) this.stop();
		}

		void halt() {
			stop();
		}

		@Override
		public boolean canStartSilent() {
			return true;
		}
	}
}
