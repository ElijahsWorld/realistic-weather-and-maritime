package net.pugetovercast.drizzle;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Squalls: heavy storm cells a few hundred blocks across, drifting in from the southwest at
 * about 5 blocks a second. They live in the world itself: where each one is comes only from the
 * world's game time and block coordinates, so everyone with this mod sees the same cells in the
 * same places. Puget Overcast runs this exact same math (same hashes, same clock) to draw the
 * shafts and the storm deck, so the downpour you watch marching in is the one that soaks you.
 *
 * How often squalls happen (the "activity") is up to each player: their Squalls setting, and in
 * Forecast mode, whether their forecast is in a wet spell.
 */
public final class Squalls {
	private Squalls() {}

	private static final long WRAP = 1_536_000L;      // 64 Minecraft days of ticks; the pattern repeats after that
	private static final float VX = 0.075F, VZ = -0.10F; // blocks per tick: about 2.5 a second, toward the northeast
	private static final float GRID = 2250.0F;            // a squall every 2,250 blocks or so
	private static final float LIFE = 96000.0F;           // ticks from a cell building up to dying out (80 minutes; 16 lives per 64-day wrap)

	private static float activity;   // eased, 0 = no squalls
	private static float here;       // how hard a squall is raining where you stand, 0 to 1

	/** How stormy it's allowed to get right now (also handed to the shader). */
	public static float activity() {
		return activity;
	}

	/** How hard a squall is pouring on you right now, 0 to 1. */
	public static float here() {
		return here;
	}

	/**
	 * How hard it's pouring on you, on the same curve the shader uses to build the visible wall
	 * (squallPour in lib/squall.glsl): 0 outside the wall, rising from its very edge, full in the heart.
	 */
	public static float pour() {
		return smooth(0.20F, 0.32F, here);   // full a few dozen blocks inside the edge
	}

	/** The storm clock: world game time in ticks (wrapped), smooth between ticks. Handed to the shader. */
	public static float clock() {
		Minecraft mc = Minecraft.getInstance();
		ClientLevel level = mc.level;
		if (level == null) return 0.0F;
		float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		return (float) Math.floorMod(level.getGameTime(), WRAP) + partial;
	}

	/** The squall pattern repeats every 64 cells; positions are wrapped to that so floats stay exact far from 0,0. */
	static final double PERIOD = 64.0 * 2250.0;

	static float wrap(double v) {
		return (float) (v - Math.floor(v / PERIOD) * PERIOD);
	}

	/** Where you really are (Iris shifts its camera position past 30,000 blocks; the shader undoes that with these). */
	public static float playerX() {
		LocalPlayer p = Minecraft.getInstance().player;
		return p == null ? 0.0F : (float) p.getX();
	}

	/** Your position wrapped to the squall pattern (what field() is given), and how hard the squall is here. */
	public static float sqPosX() {
		LocalPlayer p = Minecraft.getInstance().player;
		return p == null ? 0.0F : wrap(p.getX());
	}

	public static float sqPosZ() {
		LocalPlayer p = Minecraft.getInstance().player;
		return p == null ? 0.0F : wrap(p.getZ());
	}

	public static float hereNow() {
		return here;
	}

	public static float playerZ() {
		LocalPlayer p = Minecraft.getInstance().player;
		return p == null ? 0.0F : (float) p.getZ();
	}

	/** The storm clock some number of ticks from now (for the 10-day forecast). */
	static float clockAhead(double ticksAhead) {
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null) return 0.0F;
		return (float) Math.floorMod(level.getGameTime() + (long) ticksAhead, WRAP);
	}

	/** Called every tick with the activity the current mode wants (0 to 1). */
	static void tick(Minecraft client, float wanted) {
		// Ease over about half a minute, so cells fade in and out instead of popping
		activity += Math.max(-0.01F, Math.min(0.01F, wanted - activity));   // settles within a few seconds of moving the slider
		LocalPlayer player = client.player;
		if (client.level == null || player == null) {
			here = 0.0F;
			return;
		}
		here = activity <= 0.0F ? 0.0F : field(wrap(player.getX()), wrap(player.getZ()), clock(), activity);
		// Under a roof? (glass counts, leaves don't): the spot above you and four around it, two blocks out
		int bx = player.getBlockX(), bz = player.getBlockZ();
		double eye = player.getEyeY();
		int covered = 0;
		int[][] at = {{0, 0}, {2, 0}, {-2, 0}, {0, 2}, {0, -2}};
		// (The client only keeps the MOTION_BLOCKING heightmap, leaves included: use it to skip open sky,
		// then look up the column for anything solid that isn't leaves)
		int ey = (int) Math.floor(eye);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int[] o : at) {
			int cx = bx + o[0], cz = bz + o[1];
			int top = client.level.getHeight(Heightmap.Types.MOTION_BLOCKING, cx, cz);
			for (int y = ey + 1; y < Math.min(top, ey + 48); y++) {
				BlockState st = client.level.getBlockState(pos.set(cx, y, cz));
				if (!st.isAir() && !st.is(BlockTags.LEAVES)) {
					covered++;
					break;
				}
			}
		}
		float target = covered >= 4 ? 1.0F : covered / 5.0F;
		roof += Math.max(-0.05F, Math.min(0.05F, target - roof));
	}

	private static float roof;   // 1 under a roof, 0 out in the open (eased over a second)

	/** How much of a roof is over you, 0 to 1 (for the shader: keep the weather's fog outside). */
	public static float roof() {
		return roof;
	}

	// ---- The shared field: keep this identical to lib/squall.glsl in Puget Overcast -----------
	private static int h(int v) {
		v ^= v >>> 16; v *= 0x7feb352d; v ^= v >>> 15; v *= 0x846ca68b; v ^= v >>> 16;
		return v;
	}

	private static int hash(int a, int b, int c, int d) {
		return h(a ^ h(b ^ h(c ^ h(d))));
	}

	private static float u(int hv) {
		return (hv >>> 8) / 16777216.0F;
	}

	private static float smooth(float e0, float e1, float x) {
		float t = Math.max(0.0F, Math.min(1.0F, (x - e0) / (e1 - e0)));
		return t * t * (3.0F - 2.0F * t);
	}

	/**
	 * A squall's outline isn't a clean ellipse: a few slow lobes bulge and pull in around it, turning
	 * over the squall's life. How far out the edge reaches in this direction (about 0.7 to 1.3).
	 * Same as sqLobe / sqPhases in lib/squall.glsl.
	 */
	static float lobe(float a, float b, int ux, int uz, int e, float ph) {
		final float TAU = 6.2831853F;
		float p1 = TAU * u(hash(ux, uz, e, 7)) + TAU * 0.6F * ph;
		float p2 = TAU * u(hash(ux, uz, e, 8)) - TAU * 0.9F * ph;
		float p3 = TAU * u(hash(ux, uz, e, 9)) + TAU * 1.3F * ph;
		float th = (float) Math.atan2(b, a);
		// broad lobes, then finer bumps and notches on top so the edge looks ragged, not smooth
		return 1.0F + 0.16F * (float) Math.sin(3.0F * th + p1) + 0.10F * (float) Math.sin(5.0F * th + p2)
				+ 0.06F * (float) Math.sin(8.0F * th + p3)
				+ 0.055F * (float) Math.sin(13.0F * th + 1.7F * p1 + p2) + 0.025F * (float) Math.sin(21.0F * th + 2.3F * p2 - p3);
	}

	/** How hard a squall is raining at this spot, 0 to 1. */
	static float field(float x, float z, float clock, float act) {
		if (act <= 0.0F) return 0.0F;
		float qx = x - VX * clock, qz = z - VZ * clock;
		int gx = (int) Math.floor(qx / GRID), gz = (int) Math.floor(qz / GRID);
		float best = 0.0F;
		for (int dz = -1; dz <= 1; dz++) {
			for (int dx = -1; dx <= 1; dx++) {
				int cx = gx + dx, cz = gz + dz;
				int ux = cx & 63, uz = cz & 63;
				float lt = clock / LIFE + u(hash(ux, uz, 0, 1));
				float ep = (float) Math.floor(lt);
				float ph = lt - ep;
				int e = ((int) ep) % 96;
				float h0 = u(hash(ux, uz, e, 2));
				float amp = smooth(h0, h0 + 0.015F, act);   // the slider picks how many squalls; each comes at full strength
				if (amp <= 0.0F) continue;
				float env = smooth(0.0F, 0.10F, ph) * (1.0F - smooth(0.82F, 1.0F, ph));   // builds in 8 min, full for an hour, fades over 14
				float centerX = (cx + 0.25F + 0.5F * u(hash(ux, uz, e, 3))) * GRID;
				float centerZ = (cz + 0.25F + 0.5F * u(hash(ux, uz, e, 4))) * GRID;
				float ddx = qx - centerX, ddz = qz - centerZ;
				float along = ddx * 0.6F - ddz * 0.8F, across = ddx * 0.8F + ddz * 0.6F;
				float r = 400.0F + 350.0F * u(hash(ux, uz, e, 5));
				float a = along / r * (along > 0.0F ? 1.3F : 1.0F);
				float b = across / (r * 1.5F);
				float lobe = lobe(a, b, ux, uz, e, ph);
				float v = (1.0F - smooth(0.45F, 1.0F, (float) Math.sqrt(a * a + b * b) / lobe)) * amp * env
						* (0.75F + 0.25F * u(hash(ux, uz, e, 6)));
				best = Math.max(best, v);
			}
		}
		return best;
	}
}
