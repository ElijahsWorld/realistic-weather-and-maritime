package net.pugetovercast.drizzle;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Spawns falling drizzle around you every tick, as many drops as the current rain level calls for.
 * Drops only start where rain can actually reach (open sky, a rain biome), and stop on whatever
 * is in the way: roofs, leaves, the ground or the water. In cold biomes (and high up where it's cold
 * enough) the same weather falls as snow: slow, drifting flakes instead of drops.
 */
final class ParticleRain {
	private static final Identifier SPRITE = Identifier.fromNamespaceAndPath("puget_drizzle", "drizzle");
	private static final Identifier SNOW_SPRITE = Identifier.fromNamespaceAndPath("puget_drizzle", "snowflake");
	// Same southwest breeze as the Puget Overcast shader: blowing toward +x and -z
	private static final double WIND_X = 0.80, WIND_Z = -0.60;
	private final RandomSource random = RandomSource.create();
	private float gustPhase;

	void tick(Minecraft client) {
		ClientLevel level = client.level;
		LocalPlayer player = client.player;
		if (level == null || player == null || !DrizzleConfig.particleRain) return;
		float rain = level.getRainLevel(1.0F);
		if (rain < 0.03F) return;

		TextureAtlas atlas = client.getAtlasManager().getAtlasOrThrow(AtlasIds.PARTICLES);
		TextureAtlasSprite sprite = atlas.getSprite(SPRITE);
		TextureAtlasSprite flake = atlas.getSprite(SNOW_SPRITE);

		gustPhase += 0.013F;
		double gust = 0.65 + 0.35 * Math.sin(gustPhase) * Math.sin(gustPhase * 0.61 + 1.3);
		double wind = 0.045 * DrizzleConfig.windStrength * gust;
		// Inside a squall: more drops, falling faster and driven sideways by the gust front
		float squall = Squalls.pour();   // starts right at the visible wall
		wind *= 1.0 + 1.6 * squall;

		double px = player.getX(), pz = player.getZ(), eyeY = player.getEyeY();
		double radius = 20.0;
		// A squall should feel like a wall of water even on top of full drizzle: up to 6x the drops.
		// Squall drops also fall faster and so spend less time in the air, which the count makes up for.
		float exact = (float) (rain * 55.0 * DrizzleConfig.particleDensity * (1.0 + 5.0 * squall));
		int count = (int) exact + (random.nextFloat() < exact - (int) exact ? 1 : 0);

		for (int i = 0; i < count; i++) {
			double r = radius * Math.sqrt(random.nextDouble());
			double a = random.nextDouble() * Math.PI * 2.0;
			double x = px + Math.cos(a) * r;
			double z = pz + Math.sin(a) * r;
			int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
			int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz);
			if (top > eyeY + 28) continue; // deep under cover, nothing to see
			// snow, desert, or no sky (works at any rain level, unlike isRainingAt which needs 20%+)
			Biome.Precipitation kind = Temperature.precipitationAt(level, new BlockPos(bx, top, bz));   // snow below 32°F
			if (kind == Biome.Precipitation.SNOW) {
				// Flakes stay in the air several times longer than drops, so far fewer are started. A squall
				// is a proper snow squall: about three times the flakes, driven hard and nearly sideways
				// by the gusts whatever the Wind setting, and coming in from upwind so they stream past
				if (random.nextFloat() > 0.45F * (1.0F - 0.10F * squall)) continue;   // about twice the flakes of before, and two and a half times in a squall
				double sy = Math.max(top, eyeY - 6.0) + 1.0 + random.nextDouble() * 12.0;
				float sFall = (float) (0.045 + 0.03 * rain + 0.09 * squall + random.nextDouble() * 0.02);
				double sWind = Math.max(wind, 0.08 * squall) * (0.6 + 2.2 * squall);
				double sxd = WIND_X * sWind * (0.7 + 0.6 * random.nextDouble());
				double szd = WIND_Z * sWind * (0.7 + 0.6 * random.nextDouble());
				double airTime = (sy - top) / sFall;
				double sx = x - sxd * airTime * 0.5, sz = z - szd * airTime * 0.5;
				// (squall flakes are a little smaller: fine, wind-driven snow)
				float sSize = (0.05F + 0.03F * rain + random.nextFloat() * 0.03F) * (1.0F - 0.25F * squall);
				float sAlpha = Math.min(0.55F + 0.30F * rain, 0.9F);
				client.particleEngine.add(new SnowParticle(level, sx, sy, sz, sxd, -sFall, szd, top, sSize, sAlpha, flake));
				continue;
			}
			if (kind != Biome.Precipitation.RAIN) continue;
			double y = Math.max(top, eyeY - 8.0) + 3.0 + random.nextDouble() * 16.0;

			float fall = (float) (0.30 + 0.20 * rain + 0.18 * squall + random.nextDouble() * 0.06);
			double xd = WIND_X * wind * (0.8 + 0.4 * random.nextDouble());
			double zd = WIND_Z * wind * (0.8 + 0.4 * random.nextDouble());
			float size = 0.16F + 0.10F * rain + 0.08F * squall + random.nextFloat() * 0.05F;
			float alpha = Math.min(0.35F + 0.35F * rain + 0.15F * squall, 0.85F);

			client.particleEngine.add(new DrizzleParticle(level, x, y, z, xd, -fall, zd, top, size, alpha, sprite));
		}
	}
}
