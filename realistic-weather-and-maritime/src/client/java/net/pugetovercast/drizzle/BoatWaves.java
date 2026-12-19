package net.pugetovercast.drizzle;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Properties;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Quaternionf;

/**
 * Boats riding the Puget Overcast ocean swells, on your screen only. The swell math here is the
 * shader's own (same five wave trains, same noise, same clock, same calm near shore), so a boat
 * rises, falls, pitches and rolls with the water drawn around it. Nothing about the boat's real
 * position changes: the server and the game's physics still see it on calm water.
 */
public final class BoatWaves {
	private BoatWaves() {}

	/** How a boat (and whoever is in it) is moved this frame. */
	public static final class Motion {
		public float dy;            // rise or fall, in blocks
		public float gx, gz;        // slope of the water under the boat (blocks of rise per block)
		public double x, y, z;      // the boat's position this frame (the pivot)
		final Quaternionf tilt = new Quaternionf();

		/** The boat's tilt, with its lean scaled (1 = follow the water exactly). */
		public Quaternionf tilt(float scale) {
			float nx = -gx * scale, nz = -gz * scale;
			float len = (float) Math.sqrt(nx * nx + 1.0F + nz * nz);
			return new Quaternionf().rotationTo(0.0F, 1.0F, 0.0F, nx / len, 1.0F / len, nz / len);
		}
	}

	// ---- Settings, read from Iris -------------------------------------------------------------
	private static boolean active;
	private static float swellHeight = 0.75F;
	private static long checkedAt;
	private static String settingsKey = "";

	/** Whether Puget Overcast is running with its ocean swells on, and how tall they are. */
	static void refreshSettings() {
		long now = System.currentTimeMillis();
		if (now - checkedAt < 2000L) return;
		checkedAt = now;
		try {
			Path cfg = FabricLoader.getInstance().getConfigDir().resolve("iris.properties");
			if (!Files.exists(cfg)) { active = false; return; }
			Properties iris = load(cfg);
			String pack = iris.getProperty("shaderPack", "").trim();
			boolean on = !"false".equalsIgnoreCase(iris.getProperty("enableShaders", "true").trim());
			if (!on || !pack.startsWith("Puget Overcast")) { active = false; settingsKey = ""; return; }
			Path packPath = FabricLoader.getInstance().getGameDir().resolve("shaderpacks").resolve(pack);
			Path userTxt = packPath.resolveSibling(pack + ".txt");
			String key = pack + "|" + mtime(packPath) + "|" + mtime(userTxt) + "|" + mtime(cfg);
			if (key.equals(settingsKey)) return;
			settingsKey = key;

			// The pack's own defaults, then your changes from the shader menu on top
			boolean swells = true, foam = true;
			float height = 0.75F;
			String defaults = readSettingsGlsl(packPath);
			if (defaults != null) {
				for (String line : defaults.split("\n")) {
					String t = line.trim();
					if (t.startsWith("#define OCEAN_SWELLS")) swells = true;
					else if (t.startsWith("//#define OCEAN_SWELLS") || t.startsWith("// #define OCEAN_SWELLS")) swells = false;
					else if (t.startsWith("#define SHORE_FOAM_ENABLED")) foam = true;
					else if (t.startsWith("//#define SHORE_FOAM_ENABLED") || t.startsWith("// #define SHORE_FOAM_ENABLED")) foam = false;
					else if (t.startsWith("#define SWELL_HEIGHT ")) height = parse(t.substring(21).split("\\s")[0], height);
				}
			}
			if (Files.exists(userTxt)) {
				Properties user = load(userTxt);
				if (user.containsKey("OCEAN_SWELLS")) swells = Boolean.parseBoolean(user.getProperty("OCEAN_SWELLS").trim());
				if (user.containsKey("SHORE_FOAM_ENABLED")) foam = Boolean.parseBoolean(user.getProperty("SHORE_FOAM_ENABLED").trim());
				if (user.containsKey("SWELL_HEIGHT")) height = parse(user.getProperty("SWELL_HEIGHT"), height);
			}
			// The shader only raises swells when both are on (the swells use the shoreline map)
			active = swells && foam;
			swellHeight = height;
		} catch (Exception e) {
			active = false;
		}
	}

	private static Properties load(Path p) throws IOException {
		Properties props = new Properties();
		try (Reader r = Files.newBufferedReader(p, StandardCharsets.UTF_8)) {
			props.load(r);
		}
		return props;
	}

	private static long mtime(Path p) {
		try {
			return Files.exists(p) ? Files.getLastModifiedTime(p).toMillis() : 0L;
		} catch (IOException e) {
			return 0L;
		}
	}

	private static float parse(String s, float def) {
		try {
			return Float.parseFloat(s.trim());
		} catch (Exception e) {
			return def;
		}
	}

	private static String readSettingsGlsl(Path pack) {
		try {
			if (Files.isDirectory(pack)) {
				Path f = pack.resolve("shaders/lib/settings.glsl");
				return Files.exists(f) ? Files.readString(f) : null;
			}
			if (!Files.exists(pack)) return null;
			try (ZipFile zip = new ZipFile(pack.toFile())) {
				Iterator<? extends ZipEntry> it = zip.entries().asIterator();
				while (it.hasNext()) {
					ZipEntry e = it.next();
					if (e.getName().endsWith("shaders/lib/settings.glsl")) {
						try (InputStream in = zip.getInputStream(e);
							 BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
							StringBuilder sb = new StringBuilder();
							String line;
							while ((line = r.readLine()) != null) sb.append(line).append('\n');
							return sb.toString();
						}
					}
				}
			}
		} catch (IOException ignored) {
		}
		return null;
	}

	// ---- The shader's clock -------------------------------------------------------------------
	private static boolean timerLooked;
	private static Object irisTimer;
	private static Method irisTime;

	/** Iris's frameTimeCounter (the clock the shader's waves run on), or our own if Iris isn't there. */
	static float time() {
		if (!timerLooked) {
			timerLooked = true;
			try {
				Class<?> c = Class.forName("net.irisshaders.iris.uniforms.SystemTimeUniforms");
				irisTimer = c.getField("TIMER").get(null);
				irisTime = irisTimer.getClass().getMethod("getFrameTimeCounter");
			} catch (Throwable t) {
				irisTime = null;
			}
		}
		if (irisTime != null) {
			try {
				return (Float) irisTime.invoke(irisTimer);
			} catch (Throwable t) {
				irisTime = null;
			}
		}
		return (float) ((System.nanoTime() / 1.0e9) % 3600.0);
	}

	// ---- The shader's swell field, line for line ----------------------------------------------
	private static final float HEAD_X = 0.2588F, HEAD_Z = -0.9659F;       // 15 degrees east of north
	private static final float[] LEN = {29.0F, 19.0F, 12.5F, 8.5F, 6.0F};
	private static final float[] AMP = {0.36F, 0.26F, 0.17F, 0.12F, 0.09F};
	private static final float[] TURN = {0.0F, 0.42F, -0.50F, 0.78F, -0.85F};
	private static final float[] DX = new float[5], DZ = new float[5];
	static {
		for (int i = 0; i < 5; i++) {
			float c = (float) Math.cos(TURN[i]), s = (float) Math.sin(TURN[i]);
			DX[i] = HEAD_X * c - HEAD_Z * s;
			DZ[i] = HEAD_X * s + HEAD_Z * c;
		}
	}

	private static float fract(float v) {
		return v - (float) Math.floor(v);
	}

	private static float hash12(float px, float py) {
		float x = fract(px * 0.1031F), y = fract(py * 0.1031F), z = fract(px * 0.1031F);
		float d = x * (y + 33.33F) + y * (z + 33.33F) + z * (x + 33.33F);
		x += d; y += d; z += d;
		return fract((x + y) * z);
	}

	private static float noise2(float px, float py) {
		float ix = (float) Math.floor(px), iy = (float) Math.floor(py);
		float fx = px - ix, fy = py - iy;
		float ux = fx * fx * (3.0F - 2.0F * fx), uy = fy * fy * (3.0F - 2.0F * fy);
		float a = hash12(ix, iy), b = hash12(ix + 1.0F, iy), c = hash12(ix, iy + 1.0F), d = hash12(ix + 1.0F, iy + 1.0F);
		float ab = a + (b - a) * ux, cd = c + (d - c) * ux;
		return ab + (cd - ab) * uy;
	}

	/** Swell height in blocks at a spot, exactly as the shader raises the water there. */
	static float height(float x, float z, float t) {
		float h = 0.0F;
		for (int i = 0; i < 5; i++) {
			float k = 6.2832F / LEN[i];
			float speed = 0.48F * (float) Math.sqrt(LEN[i]);
			float ph = k * (DX[i] * x + DZ[i] * z - speed * t) + i * 1.9F;
			float sc = 0.018F + 0.004F * i;
			float group = 0.45F + 1.1F * noise2(x * sc + DX[i] * t * 0.03F + i * 7.3F, z * sc + DZ[i] * t * 0.03F + i * 7.3F);
			h += AMP[i] * group * ((float) Math.sin(ph) - 0.22F * (float) Math.cos(2.0F * ph));
		}
		return h * 0.9F * swellHeight;
	}

	// ---- Calm near shore and over shallows (the shader's rule, from the real blocks) ----------
	private static boolean solid(Level level, BlockPos p) {
		BlockState s = level.getBlockState(p);
		return !s.getFluidState().is(FluidTags.WATER) && s.isSolid();
	}

	private static float smooth(float e0, float e1, float x) {
		float t = Math.max(0.0F, Math.min(1.0F, (x - e0) / (e1 - e0)));
		return t * t * (3.0F - 2.0F * t);
	}

	/** 1 floating on the sea, 0 off the sea or not floating on water. */
	private static float openWater(Level level, BlockPos surface) {
		if (!level.getFluidState(surface).is(FluidTags.WATER) || level.getFluidState(surface.above()).is(FluidTags.WATER)) return 0.0F;
		// Only the sea swells, not rivers or ponds (the shader's ocean map does the same): look out
		// in eight directions; the sea opens up for 24+ blocks in several of them, while a river
		// only runs open along its channel and a pond is closed all round
		int open = 0;
		BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
		for (int k = 0; k < 8; k++) {
			double a = k * Math.PI / 4.0;
			double cx = Math.cos(a), cz = Math.sin(a);
			boolean reached = true;
			for (int st = 2; st <= 24; st += 2) {
				q.set(surface.getX() + (int) Math.round(cx * st), surface.getY(), surface.getZ() + (int) Math.round(cz * st));
				if (!level.getFluidState(q).is(FluidTags.WATER)) { reached = false; break; }
			}
			if (reached) open++;
		}
		if (open < 3) return 0.0F;
		// The swells run right up to the shore and over shallows (crests just ease off near land, see tame)
		return 1.0F;
	}

	// ---- Per-boat motion, eased a little for the boat's weight --------------------------------
	/** Does this sea-level block hold the swells down? Shore and rocks do; a lone post with something on top doesn't. */
	private static boolean tames(Level level, BlockPos b) {
		if (!solid(level, b)) return false;
		boolean lone = !solid(level, b.east()) && !solid(level, b.west()) && !solid(level, b.south()) && !solid(level, b.north());
		return !lone || !solid(level, b.above());
	}

	/** How much the crests are held under the top of nearby sea-level blocks here, 0 to 1 (as the shader does). */
	private static float tame(Level level, BlockPos surface, double x, double z) {
		float best = 0.0F;
		int cx = Mth.floor(x), cz = Mth.floor(z);
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		for (int dz = -3; dz <= 3; dz++) {
			for (int dx = -3; dx <= 3; dx++) {
				m.set(cx + dx, surface.getY(), cz + dz);
				double ox = Math.max(Math.abs(x - (m.getX() + 0.5)) - 0.5, 0.0);
				double oz = Math.max(Math.abs(z - (m.getZ() + 0.5)) - 0.5, 0.0);
				float near = 1.0F - smooth(0.0F, 2.5F, (float) Math.sqrt(ox * ox + oz * oz));
				if (near > best && tames(level, m.immutable())) best = near;
			}
		}
		return best;
	}

	private static final class State {
		float frameT = Float.NaN, lastT;
		long seenAt;
		BlockPos surface;
		float openTarget, open, h, gx, gz;
		float y, vy;            // the boat's own height offset and vertical speed (it floats, with weight)
		float still, px, pz;     // the old, parked-boat height (trailing the water), and last position
		float speed;            // how fast the boat is moving across the water, blocks per second (eased)
		boolean started;
		final Motion motion = new Motion();
	}
	private static final Map<Integer, State> STATES = new HashMap<>();

	/** The wave motion for a boat this frame, or null if it isn't riding any swell. */
	public static Motion forBoat(AbstractBoat boat, float partial) {
		if (!DrizzleConfig.boatWaves || !active || boat.isUnderWater()) return null;
		Level level = boat.level();
		float t = time();
		State st = STATES.computeIfAbsent(boat.getId(), k -> new State());
		st.seenAt = System.currentTimeMillis();
		double x = Mth.lerp(partial, boat.xo, boat.getX());
		double y = Mth.lerp(partial, boat.yo, boat.getY());
		double z = Mth.lerp(partial, boat.zo, boat.getZ());
		if (t == st.frameT && st.motion.x == x && st.motion.z == z) return st.open > 0.001F ? st.motion : null;

		float dt = t - st.lastT;
		if (!st.started || dt < 0.0F || dt > 1.0F) dt = 0.0F;
		st.frameT = t;
		st.lastT = t;

		// Which block of water the boat floats on; the open-water check only reruns when that changes
		BlockPos at = BlockPos.containing(x, y - 0.3, z);
		if (!level.getFluidState(at).is(FluidTags.WATER) && level.getFluidState(at.below()).is(FluidTags.WATER)) at = at.below();
		if (!at.equals(st.surface)) {
			st.surface = at;
			st.openTarget = openWater(level, at);
		}

		// Heights under the bow, stern and both sides of the boat give its rise, pitch and roll
		float yaw = Mth.rotLerp(partial, boat.yRotO, boat.getYRot()) * Mth.DEG_TO_RAD;
		float fx = -Mth.sin(yaw), fz = Mth.cos(yaw);   // forward
		float rx = -fz, rz = fx;                        // to the side
		float px = (float) x, pz = (float) z;
		float hF = height(px + fx * 0.9F, pz + fz * 0.9F, t), hB = height(px - fx * 0.9F, pz - fz * 0.9F, t);
		float hR = height(px + rx * 0.6F, pz + rz * 0.6F, t), hL = height(px - rx * 0.6F, pz - rz * 0.6F, t);
		float h = (hF + hB + hR + hL) * 0.25F;
		float gF = (hF - hB) / 1.8F, gR = (hR - hL) / 1.2F;
		float gx = fx * gF + rx * gR, gz = fz * gF + rz * gR;

		// The calm off the sea fades in and out over about half a second; the lean trails the water
		// very slightly, like something with a little weight to it
		if (!st.started) {
			st.open = st.openTarget;
			st.h = h; st.gx = gx; st.gz = gz;
		} else {
			float ao = 1.0F - (float) Math.exp(-dt / 0.5F);
			float am = 1.0F - (float) Math.exp(-dt / 0.10F);
			st.open += (st.openTarget - st.open) * ao;
			st.h += (h - st.h) * am;     // the original behaviour: trails the water very slightly
			st.gx += (gx - st.gx) * am;
			st.gz += (gz - st.gz) * am;
		}

		Motion m = st.motion;
		m.x = x; m.y = y; m.z = z;
		// Where the water's surface is under the boat
		float water = st.h * st.open;
		// Near the shore the crests ease off just under the top of the land beside the water
		if (water > 0.0F) {
			float tm = tame(level, st.surface, x, z);
			if (tm > 0.0F) {
				float cap = Math.max(63.0F - 0.03F - (st.surface.getY() + 0.89F), 0.02F);
				float capped = cap * (float) Math.tanh(water / cap);
				water = water + (capped - water) * tm;
			}
		}
		// The boat floats with some weight to it, rather than sticking to the surface. Gravity pulls it
		// down; the deeper its hull sits in the water, the harder the water pushes it up; and while in
		// the water, drag slows its rising and falling in proportion to how fast it moves. Driving hard
		// into a swell, the bow plunges in before the boat bobs up; flying over a crest, it keeps rising
		// for a moment and gets a little air. (Gravity is gentler than real life, or the swells could
		// never outrun it.) Tuned so that cruising slowly the boat rides the surface, and at full speed the
		// bow digs up to about half a block into a big swell and it hops up to about a third of a block
		// off the crests.
		// Parked or drifting, the boat behaves exactly as it always has (trailing the water's surface);
		// the floating physics fades in only once it's under way, between 1 and 3 blocks per second
		if (!st.started) {
			st.y = water;
			st.vy = 0.0F;
			st.still = water;
			st.px = (float) x; st.pz = (float) z;
			st.speed = 0.0F;
			st.started = true;
		} else {
			if (dt > 1.0e-4F) {
				float dxm = (float) x - st.px, dzm = (float) z - st.pz;
				float sp = (float) Math.sqrt(dxm * dxm + dzm * dzm) / dt;
				st.speed += (Math.min(sp, 20.0F) - st.speed) * (1.0F - (float) Math.exp(-dt / 0.3F));
			}
			st.px = (float) x; st.pz = (float) z;
		}
		float underway = smooth(1.0F, 3.0F, st.speed);
		float prevStill = st.still;
		st.still = water;
		if (underway <= 0.0F) {
			// Keep the physics in step with the water so it takes over without a jolt
			st.y = water;
			st.vy = dt > 1.0e-4F ? (water - prevStill) / dt : 0.0F;
		} else {
			final float GRAVITY = 12.0F;    // blocks per second squared
			final float HULL = 0.3F;        // depth over which the hull goes from just touching to fully in
			final float DRAG = 8.0F;        // water drag on vertical motion, per second
			float left = Math.min(dt, 0.25F);
			while (left > 1.0e-4F) {
				float step = Math.min(left, 1.0F / 120.0F);
				left -= step;
				float depth = water - st.y;                                   // how far the water is above the boat
				float sub = Math.max(0.0F, Math.min(1.0F, depth / HULL + 0.5F)); // how much of the hull is in the water
				float acc = -GRAVITY + sub * 2.0F * GRAVITY - sub * DRAG * st.vy;
				st.vy += acc * step;
				st.y += st.vy * step;
			}
			// Never more than a block and a bit away from the water, whatever happens
			st.y = Math.max(water - 1.0F, Math.min(water + 1.5F, st.y));
		}
		m.dy = st.still + (st.y - st.still) * underway;
		// Keep the lean believable: a boat this size never tips past about 14 degrees
		float gxs = st.gx * st.open, gzs = st.gz * st.open;
		float g = (float) Math.sqrt(gxs * gxs + gzs * gzs);
		if (g > 0.25F) { gxs *= 0.25F / g; gzs *= 0.25F / g; }
		m.gx = gxs;
		m.gz = gzs;
		return st.open > 0.001F ? m : null;
	}

	/** The boat an entity is riding the waves with: the boat itself, or the one it sits in. */
	public static AbstractBoat boatOf(Entity e) {
		if (e instanceof AbstractBoat b) return b;
		return e != null && e.getVehicle() instanceof AbstractBoat b ? b : null;
	}

	/** Forget boats that haven't been drawn for a while. */
	static void tick() {
		refreshSettings();
		long now = System.currentTimeMillis();
		STATES.values().removeIf(s -> now - s.seenAt > 10_000L);
	}
}
