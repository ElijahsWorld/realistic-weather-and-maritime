package net.pugetovercast.drizzle;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Far land: a rough map of the land you've explored, so Puget Overcast can draw hazy hills and
 * coastlines past your render distance.
 *
 * Each chunk your game loads is boiled down to one sample per 8 x 8 blocks: the average height of
 * the ground (treetops included), its color, and whether it's water. Samples are kept per world in
 * puget_drizzle/farland/ next to your saves, in files of 512 x 512 blocks. Around you, a 1024 x 1024
 * texture (about 4 km each way) holds them for the shader, which reads it as "pugetFarTerrain".
 *
 * Texel: red = ground height ((y + 64) / 2, 0 means nothing recorded), green and blue = color
 * (RGB 565), alpha = 255 water, 128 land.
 */
public final class FarLand {
	private FarLand() {}

	public static final int N = 1024;            // texture size in samples
	public static final int CELL = 8;            // blocks per sample
	private static final int REG = 64;           // samples per region file side (512 blocks)
	private static final int MAGIC = 0x50444631; // "PDF1"
	public static final Identifier TEXTURE_ID = Identifier.fromNamespaceAndPath("puget_drizzle", "far_terrain");

	private static GpuTexture texture;
	private static NativeImage image;
	private static boolean ready;

	// Everything below is touched on the client thread only (the saver gets copies)
	private static final Map<Long, int[]> regions = new HashMap<>();
	private static final Set<Long> unsaved = new HashSet<>();
	private static final Set<Long> absent = new HashSet<>();     // known to have no file yet
	private static final ArrayDeque<Long> toLoad = new ArrayDeque<>();
	private static final ExecutorService saver = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "Realistic Weather far land saver");
		t.setDaemon(true);
		return t;
	});

	private static ClientLevel trackedLevel;
	private static Path folder;                    // null: not recording (not the overworld, or off)
	private static boolean built;
	private static int originX, originZ;           // sample coordinates of texel (0, 0)
	private static boolean imageDirty;
	private static long lastUpload, lastSave;
	private static int imageMaxY;

	// What the shader sees (set when the texture is uploaded, so the two always agree)
	private static volatile float shownOriginX, shownOriginZ, shownActive, shownMaxY = 320.0F;

	public static float active() { return shownActive; }
	public static float originBlockX() { return shownOriginX; }
	public static float originBlockZ() { return shownOriginZ; }
	public static float maxY() { return shownMaxY; }

	/** Called once the game has started: makes the texture and hands it to the texture manager. */
	public static void init(Minecraft mc) {
		try {
			GpuDevice device = RenderSystem.getDevice();
			texture = device.createTexture(() -> "Realistic Weather far land",
					GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, GpuFormat.RGBA8_UNORM, N, N, 1, 1);
			GpuTextureView view = device.createTextureView(texture);
			GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
			mc.getTextureManager().registerProvider(TEXTURE_ID, new ExternalTextureProvider(new TextureResources(texture, view, sampler)));
			image = new NativeImage(N, N, true);
			upload();
			ready = true;
		} catch (Throwable t) {
			// If the rendering code changed, far land simply stays off
			ready = false;
		}
	}

	public static void shutdown() {
		saveAll();
		saver.shutdown();
		try {
			saver.awaitTermination(5, TimeUnit.SECONDS);
		} catch (InterruptedException ignored) {
		}
	}

	// ---- Which world we're in ---------------------------------------------------------------

	private static void follow(Minecraft mc, ClientLevel level) {
		if (level == trackedLevel) return;
		saveAll();
		regions.clear();
		unsaved.clear();
		absent.clear();
		toLoad.clear();
		trackedLevel = level;
		built = false;
		folder = null;
		if (level != null && level.dimension() == Level.OVERWORLD && DrizzleConfig.farLand) {
			String key = worldKey(mc);
			if (key != null) folder = mc.gameDirectory.toPath().resolve("puget_drizzle").resolve("farland").resolve(key);
		}
		if (folder == null && ready) {
			// Leaving the overworld (or turning far land off): blank the map and tell the shader
			clearImage();
			upload();
			shownActive = 0.0F;
		}
	}

	private static String worldKey(Minecraft mc) {
		try {
			if (mc.getSingleplayerServer() != null) {
				Path root = mc.getSingleplayerServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
				return "world-" + safe(String.valueOf(root.getFileName()));
			}
			ServerData server = mc.getCurrentServer();
			if (server == null) return null;
			return server.isRealm() ? "realm-" + safe(server.name) : "server-" + safe(server.ip);
		} catch (Throwable t) {
			return null;
		}
	}

	private static String safe(String s) {
		String out = s == null ? "unknown" : s.replaceAll("[^A-Za-z0-9._-]", "_");
		return out.isEmpty() ? "unknown" : out.length() > 80 ? out.substring(0, 80) : out;
	}

	// ---- Recording chunks -------------------------------------------------------------------

	public static void chunkLoaded(ClientLevel level, LevelChunk chunk) {
		record(level, chunk);
	}

	public static void chunkUnloaded(ClientLevel level, LevelChunk chunk) {
		// Catches whatever was built or dug while the chunk was loaded
		record(level, chunk);
	}

	private static void record(ClientLevel level, LevelChunk chunk) {
		if (!ready) return;
		Minecraft mc = Minecraft.getInstance();
		follow(mc, level);
		if (folder == null) return;
		try {
			int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
			int minY = level.getMinY();
			BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
			for (int sz = 0; sz < 2; sz++) {
				for (int sx = 0; sx < 2; sx++) {
					// Average ground height over the 8 x 8 columns (the height map gives the first
					// open block above the top, which is the top face of the ground)
					long sum = 0;
					int bare = 0;
					for (int dz = 0; dz < CELL; dz++) {
						for (int dx = 0; dx < CELL; dx++) {
							int h = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, sx * CELL + dx, sz * CELL + dz);
							if (h <= minY) bare++;
							sum += h;
						}
					}
					if (bare > CELL * CELL / 2) continue;             // not really loaded yet (or a void)
					float height = sum / (float) (CELL * CELL);
					// Color and water from four spots in the square
					int r = 0, g = 0, b = 0, water = 0;
					for (int k = 0; k < 4; k++) {
						int lx = sx * CELL + 2 + (k & 1) * 4, lz = sz * CELL + 2 + (k >> 1) * 4;
						int top = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, lx, lz);
						pos.set(x0 + lx, top - 1, z0 + lz);
						BlockState state = chunk.getBlockState(pos);
						FluidState fluid = state.getFluidState();
						int c;
						if (!fluid.isEmpty() && (fluid.getType() == Fluids.WATER || fluid.isSourceOfType(net.minecraft.tags.FluidTags.WATER))) {
							water++;
							c = 0x2A4A50;
						} else {
							c = colorOf(mc, level, state, pos);
						}
						r += (c >> 16) & 255;
						g += (c >> 8) & 255;
						b += c & 255;
					}
					r /= 4; g /= 4; b /= 4;
					int hByte = Math.max(1, Math.min(255, Math.round((height + 64.0F) / 2.0F)));
					int c565 = ((r >> 3) << 11) | ((g >> 2) << 5) | (b >> 3);
					int a = water >= 2 ? 255 : 128;
					int texel = (a << 24) | ((c565 & 255) << 16) | ((c565 >> 8) << 8) | hByte;   // ABGR: R,G,B,A in memory
					int cx = Math.floorDiv(x0, CELL) + sx, cz = Math.floorDiv(z0, CELL) + sz;
					put(cx, cz, texel, Math.round(height));
				}
			}
		} catch (Throwable ignored) {
			// A chunk we can't read is simply skipped
		}
	}

	private static int colorOf(Minecraft mc, ClientLevel level, BlockState state, BlockPos pos) {
		try {
			BlockTintSource tint = mc.getBlockColors().getTintSource(state, 0);
			if (tint != null) {
				// Grass and leaves: the biome's tint times the gray of their texture
				int t = tint.colorInWorld(state, level, pos);
				int r = (int) (((t >> 16) & 255) * 0.62F), g = (int) (((t >> 8) & 255) * 0.62F), b = (int) ((t & 255) * 0.62F);
				return (r << 16) | (g << 8) | b;
			}
		} catch (Throwable ignored) {
		}
		try {
			return state.getMapColor(level, pos).col;
		} catch (Throwable t) {
			return 0x55604A;
		}
	}

	private static long key(int rx, int rz) {
		return ((long) rx << 32) ^ (rz & 0xFFFFFFFFL);
	}

	private static void put(int cx, int cz, int texel, int height) {
		int rx = Math.floorDiv(cx, REG), rz = Math.floorDiv(cz, REG);
		long k = key(rx, rz);
		int[] reg = regions.get(k);
		if (reg == null) {
			reg = absent.contains(k) ? null : readRegion(rx, rz);
			if (reg == null) {
				reg = new int[REG * REG];
				absent.remove(k);
			}
			regions.put(k, reg);
			toLoad.remove(k);
		}
		reg[(cz - rz * REG) * REG + (cx - rx * REG)] = texel;
		unsaved.add(k);
		if (built) {
			int ix = cx - originX, iz = cz - originZ;
			if (ix >= 0 && iz >= 0 && ix < N && iz < N) {
				image.setPixelABGR(ix, iz, texel);
				imageMaxY = Math.max(imageMaxY, height);
				imageDirty = true;
			}
		}
	}

	// ---- The texture around you -------------------------------------------------------------

	public static void tick(Minecraft mc) {
		if (!ready) return;
		follow(mc, mc.level);
		if (folder == null || mc.player == null) return;

		int ccx = Math.floorDiv((int) Math.floor(mc.player.getX()), CELL);
		int ccz = Math.floorDiv((int) Math.floor(mc.player.getZ()), CELL);
		// Re-center once you've moved 256 blocks from where the map was last centered
		if (!built || Math.abs(ccx - (originX + N / 2)) > 32 || Math.abs(ccz - (originZ + N / 2)) > 32) {
			rebuild(ccx - N / 2, ccz - N / 2);
		}

		// Read a few saved regions each tick, so joining a world doesn't hitch
		for (int i = 0; i < 6 && !toLoad.isEmpty(); i++) {
			long k = toLoad.poll();
			if (regions.containsKey(k)) continue;
			int rx = (int) (k >> 32), rz = (int) k;
			int[] reg = readRegion(rx, rz);
			if (reg == null) {
				absent.add(k);
				continue;
			}
			regions.put(k, reg);
			blit(rx, rz, reg);
		}

		long now = System.currentTimeMillis();
		if (imageDirty && now - lastUpload > 1000) {
			upload();
			shownOriginX = originX * (float) CELL;
			shownOriginZ = originZ * (float) CELL;
			shownMaxY = imageMaxY + 4.0F;
			shownActive = 1.0F;
		}
		if (now - lastSave > 30_000) {
			lastSave = now;
			saveAll();
		}
	}

	private static void rebuild(int ox, int oz) {
		originX = ox;
		originZ = oz;
		built = true;
		clearImage();
		imageMaxY = 63;
		toLoad.clear();
		int rx0 = Math.floorDiv(ox, REG), rz0 = Math.floorDiv(oz, REG);
		int rx1 = Math.floorDiv(ox + N - 1, REG), rz1 = Math.floorDiv(oz + N - 1, REG);
		int pcx = rx0 + (rx1 - rx0) / 2, pcz = rz0 + (rz1 - rz0) / 2;
		// Regions in reach, nearest first
		java.util.List<long[]> wanted = new java.util.ArrayList<>();
		for (int rz = rz0; rz <= rz1; rz++) {
			for (int rx = rx0; rx <= rx1; rx++) {
				long k = key(rx, rz);
				int[] reg = regions.get(k);
				if (reg != null) blit(rx, rz, reg);
				else if (!absent.contains(k)) wanted.add(new long[] {(long) (rx - pcx) * (rx - pcx) + (long) (rz - pcz) * (rz - pcz), k});
			}
		}
		wanted.sort((a, b) -> Long.compare(a[0], b[0]));
		for (long[] w : wanted) toLoad.add(w[1]);
		// Drop regions now far outside the map (saving them first)
		regions.keySet().removeIf(k -> {
			int rx = (int) (k >> 32), rz = (int) (long) k;
			boolean far = rx < rx0 - 2 || rx > rx1 + 2 || rz < rz0 - 2 || rz > rz1 + 2;
			if (far && unsaved.contains(k)) {
				saveRegion(k, regions.get(k));
				unsaved.remove(k);
			}
			return far;
		});
		imageDirty = true;
		lastUpload = 0;
	}

	private static void blit(int rx, int rz, int[] reg) {
		for (int j = 0; j < REG; j++) {
			int iz = rz * REG + j - originZ;
			if (iz < 0 || iz >= N) continue;
			for (int i = 0; i < REG; i++) {
				int ix = rx * REG + i - originX;
				if (ix < 0 || ix >= N) continue;
				int t = reg[j * REG + i];
				if (t == 0) continue;
				image.setPixelABGR(ix, iz, t);
				imageMaxY = Math.max(imageMaxY, (t & 255) * 2 - 64);
			}
		}
		imageDirty = true;
	}

	private static void clearImage() {
		if (image != null) image.fillRect(0, 0, N, N, 0);
	}

	private static void upload() {
		try {
			image.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), texture);
		} catch (Throwable ignored) {
		}
		imageDirty = false;
		lastUpload = System.currentTimeMillis();
	}

	// ---- Files ------------------------------------------------------------------------------

	private static Path regionFile(Path dir, int rx, int rz) {
		return dir.resolve("r." + rx + "." + rz + ".bin");
	}

	private static int[] readRegion(int rx, int rz) {
		if (folder == null) return null;
		Path f = regionFile(folder, rx, rz);
		if (!Files.exists(f)) return null;
		try (DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(f))))) {
			if (in.readInt() != MAGIC) return null;
			int[] reg = new int[REG * REG];
			for (int i = 0; i < reg.length; i++) reg[i] = in.readInt();
			return reg;
		} catch (IOException e) {
			return null;
		}
	}

	private static void saveAll() {
		for (long k : unsaved) {
			int[] reg = regions.get(k);
			if (reg != null) saveRegion(k, reg);
		}
		unsaved.clear();
	}

	private static void saveRegion(long k, int[] reg) {
		if (folder == null) return;
		Path dir = folder;
		int[] copy = reg.clone();
		int rx = (int) (k >> 32), rz = (int) k;
		saver.execute(() -> {
			try {
				Files.createDirectories(dir);
				Path f = regionFile(dir, rx, rz);
				Path tmp = dir.resolve(f.getFileName() + ".tmp");
				try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(Files.newOutputStream(tmp))))) {
					out.writeInt(MAGIC);
					for (int v : copy) out.writeInt(v);
				}
				Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			} catch (IOException ignored) {
			}
		});
	}
}
