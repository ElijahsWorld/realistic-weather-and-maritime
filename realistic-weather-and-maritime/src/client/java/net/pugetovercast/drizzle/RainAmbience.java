package net.pugetovercast.drizzle;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Real rain sound. Four outdoor layers recorded at different heaviness (0-20%, 20-40%, 40-60%
 * and 60-100%) crossfade as the rain changes, plus an indoor layer (the heavy rain as heard
 * through a roof), mixed every tick by how hard it is raining and how sheltered you are. Minecraft's own rain sound
 * is muted by this mod's sounds.json; with real rain sounds turned off, this plays Minecraft's own
 * rain clips the way the game does instead, so you're never left in silence.
 */
final class RainAmbience {
	// The last one is a second copy of the heavy rain, started out of step with the first, that joins in
	// during a squall: the downpour gets denser and louder than any steady rain
	private static final String[] NAMES = {"rain.r0_20", "rain.r20_40", "rain.r40_60", "rain.r60_100", "rain.indoor", "rain.r60_100"};
	private final Loop[] loops = new Loop[NAMES.length];
	private final float[] target = new float[NAMES.length];
	private static final SoundEvent VANILLA_RAIN = event("vanilla_rain");
	private static final SoundEvent VANILLA_RAIN_ABOVE = event("vanilla_rain_above");
	private final RandomSource random = RandomSource.create();
	private int rainSoundTime;
	private float heard;

	private static SoundEvent event(String name) {
		return SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("puget_drizzle", name));
	}

	/** Rain falls on this column (any rain level, unlike Level.isRainingAt which needs 20%+). */
	private static boolean rainFallsAt(ClientLevel level, BlockPos at) {
		return Temperature.precipitationAt(level, at) == Biome.Precipitation.RAIN;
	}

	void tick(Minecraft client) {
		ClientLevel level = client.level;
		LocalPlayer player = client.player;
		if (level == null || player == null) {
			stopAll();
			return;
		}
		if (!DrizzleConfig.customSounds) {
			stopAll();
			vanillaRain(client, level, player);
			return;
		}

		float rain = level.getRainLevel(1.0F);
		float exposed = 0.0F, roofed = 0.0F;
		if (rain > 0.01F) {
			// Sample a ring of spots around you: open sky where rain reaches the ground near you,
			// or a roof close above you that the rain is drumming on
			int eyeY = (int) Math.floor(player.getEyeY());
			BlockPos base = player.blockPosition();
			int samples = 0;
			for (int dx = -6; dx <= 6; dx += 3) {
				for (int dz = -6; dz <= 6; dz += 3) {
					int x = base.getX() + dx, z = base.getZ() + dz;
					int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
					BlockPos at = new BlockPos(x, Math.max(top, level.getMinY()), z);
					samples++;
					if (!rainFallsAt(level, at)) continue;
					float near = 1.0F - (float) Math.sqrt(dx * dx + dz * dz) / 10.0F;
					if (top <= eyeY + 1) exposed += near;
					else if (top - eyeY < 18) roofed += near * (1.0F - (top - eyeY) / 18.0F);
				}
			}
			exposed = Math.min(1.0F, exposed / (samples * 0.45F));
			roofed = Math.min(1.0F, roofed / (samples * 0.45F));
		}

		// Each recording takes over across its own band of heaviness. The sound follows a smoothed
		// heaviness, so a change in the rain becomes a slow handover (several seconds), and the
		// layers crossfade at equal power, so the overall loudness holds steady while the old
		// recording blends into the new one. The recordings themselves get louder from light to heavy.
		heard += (rain - heard) * 0.008F;
		float vol = (float) DrizzleConfig.soundVolume;
		float on = smooth(0.0F, 0.04F, heard);
		float t1 = smooth(0.12F, 0.28F, heard) * 1.5708F;
		float t2 = smooth(0.32F, 0.48F, heard) * 1.5708F;
		float t3 = smooth(0.52F, 0.68F, heard) * 1.5708F;
		float w0 = on * (float) Math.cos(t1);
		float w1 = (float) (Math.sin(t1) * Math.cos(t2));
		float w2 = (float) (Math.sin(t2) * Math.cos(t3));
		float w3 = (float) Math.sin(t3);
		target[0] = w0 * exposed * vol;
		target[1] = w1 * exposed * vol;
		target[2] = w2 * exposed * vol;
		target[3] = w3 * exposed * vol;
		target[4] = on * (0.35F + 0.65F * rain) * roofed * (1.0F - exposed * 0.7F) * vol;
		target[5] = Squalls.pour() * exposed * vol * 0.8F;

		for (int i = 0; i < loops.length; i++) {
			// Minecraft can only stream a few sounds at once; if it had no room when a layer
			// started, the layer never really plays. Check now and then and start it again.
			if (loops[i] != null && !loops[i].isStopped() && target[i] > 0.002F
					&& ++loops[i].age % 40 == 0 && !client.getSoundManager().isActive(loops[i])) {
				loops[i].finish();
			}
			if (target[i] > 0.002F && (loops[i] == null || loops[i].isStopped())) {
				loops[i] = new Loop(NAMES[i]);
				client.getSoundManager().play(loops[i]);
			}
			if (loops[i] != null) loops[i].want = target[i];
		}
	}

	/** Minecraft's own rain clips, played the way the game does: a few times a second, from a spot near you. */
	private void vanillaRain(Minecraft client, ClientLevel level, LocalPlayer player) {
		float rain = level.getRainLevel(1.0F);
		if (rain <= 0.01F || random.nextFloat() > Math.min(1.0F, rain * 1.5F)) return;
		if (random.nextInt(3) >= rainSoundTime++) return;
		rainSoundTime = 0;
		BlockPos base = player.blockPosition();
		int eyeY = (int) Math.floor(player.getEyeY());
		for (int tries = 0; tries < 10; tries++) {
			int x = base.getX() + random.nextInt(21) - 10, z = base.getZ() + random.nextInt(21) - 10;
			int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
			BlockPos at = new BlockPos(x, Math.max(top, level.getMinY()), z);
			if (!rainFallsAt(level, at)) continue;
			float vol = (float) DrizzleConfig.soundVolume;
			boolean above = top > eyeY + 1 && level.getHeight(Heightmap.Types.MOTION_BLOCKING, base.getX(), base.getZ()) > eyeY;
			client.getSoundManager().play(above
					? new SimpleSoundInstance(VANILLA_RAIN_ABOVE, SoundSource.WEATHER, 0.1F * vol, 0.5F, random, at)
					: new SimpleSoundInstance(VANILLA_RAIN, SoundSource.WEATHER, 0.2F * vol, 1.0F, random, at));
			return;
		}
	}

	void stopAll() {
		for (int i = 0; i < loops.length; i++) {
			if (loops[i] != null) loops[i].finish();
			loops[i] = null;
		}
	}

	private static float smooth(float e0, float e1, float x) {
		float t = Math.max(0.0F, Math.min(1.0F, (x - e0) / (e1 - e0)));
		return t * t * (3.0F - 2.0F * t);
	}

	/** One looping layer that eases toward the volume it is given. */
	private static final class Loop extends AbstractTickableSoundInstance {
		float want;
		int age;

		Loop(String name) {
			super(SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("puget_drizzle", name)),
					SoundSource.WEATHER, RandomSource.create());
			this.looping = true;
			this.delay = 0;
			this.volume = 0.0F;
			this.relative = true;
			this.attenuation = SoundInstance.Attenuation.NONE;
		}

		@Override
		public void tick() {
			// Follows its share of the mix closely (under a second); the slow handover comes from the smoothed heaviness
			this.volume += (want - this.volume) * 0.06F;
			if (want <= 0.002F && this.volume < 0.003F) this.stop();
		}

		void finish() {
			this.stop();
		}

		@Override
		public boolean canStartSilent() {
			return true;
		}
	}
}
