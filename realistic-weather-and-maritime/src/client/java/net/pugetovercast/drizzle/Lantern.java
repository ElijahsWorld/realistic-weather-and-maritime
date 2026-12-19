package net.pugetovercast.drizzle;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * A held lantern: carried out in front of you on a straight arm, hanging from your fist on its
 * chain, swinging as you move and in the wind, and lighting up the ground around you with a
 * flicker (the shader does the lighting from the position and brightness worked out here).
 *
 * The swing is a steady sway in the wind: it leans downwind and rocks gently, more in a gale.
 */
public final class Lantern {
	private Lantern() {}

	// ---- Which items count ----------------------------------------------------------------------

	/** Any lantern (plain, soul, copper ones): an item that places a LanternBlock. */
	public static boolean isLantern(ItemStack stack) {
		return stack != null && !stack.isEmpty() && stack.getItem() instanceof BlockItem bi && bi.getBlock() instanceof LanternBlock;
	}

	private static Block blockOf(ItemStack stack) {
		return ((BlockItem) stack.getItem()).getBlock();
	}

	// ---- The swing ------------------------------------------------------------------------------

	private static final double LENGTH = 0.35;   // blocks from your fist to the lantern's middle

	// Angles in radians: ax leans the lantern toward +x (east), az toward +z (south)
	private static double ax, az;
	private static double pax, paz;              // last tick's, for smooth drawing between ticks
	private static double gustT;
	private static boolean holding;
	private static boolean soul;
	private static float glow;                   // eases in when you take a lantern out

	/** Called every client tick. */
	static void tick(Minecraft client) {
		LocalPlayer p = client.player;
		if (p == null || client.level == null) {
			holding = false;
			glow = 0.0F;
			return;
		}
		ItemStack main = p.getMainHandItem(), off = p.getOffhandItem();
		ItemStack held = isLantern(main) ? main : isLantern(off) ? off : ItemStack.EMPTY;
		holding = !held.isEmpty();
		if (holding) soul = blockOf(held) == Blocks.SOUL_LANTERN;
		glow += Math.max(-0.15F, Math.min(0.15F, (holding ? 1.0F : 0.0F) - glow));

		pax = ax;
		paz = az;
		if (!holding) {
			ax = az = 0.0;
			return;
		}
		// A steady sway in the wind: leaning downwind as hard as it blows (the knots on the ship's
		// clock; none under a roof), rocking gently back and forth along the wind, a little across it
		gustT += 0.05;   // seconds
		float rain = client.level.getRainLevel(1.0F);
		double knots = Advisories.knots(rain, Squalls.pour()) * DrizzleConfig.windStrength * (1.0 - Squalls.roof());
		double lean = Math.min(0.45, 0.0075 * knots);
		double swing = 0.05 + 0.0035 * knots;                 // radians either way
		double rock = Math.sin(gustT * 2.0 * Math.PI * 0.55); // a little over half a swing a second
		double gust = 0.8 + 0.2 * Math.sin(gustT * 0.43) * Math.sin(gustT * 0.17 + 1.1);
		double along = (lean + swing * rock) * gust;
		double across = 0.35 * swing * Math.sin(gustT * 2.0 * Math.PI * 0.37 + 1.3);
		// along the wind (0.80, -0.60), across it (0.60, 0.80)
		ax = 0.80 * along + 0.60 * across;
		az = -0.60 * along + 0.80 * across;
	}

	private static float partial() {
		return Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
	}

	private static double swingX(float pt) { return pax + (ax - pax) * pt; }
	private static double swingZ(float pt) { return paz + (az - paz) * pt; }

	/** With the pose already upright in the world (y up), lean it by the swing, about the fist. */
	public static void applySwayWorld(PoseStack ps) {
		float pt = partial();
		ps.rotate(Axis.ZP, (float) swingX(pt));
		ps.rotate(Axis.XP, (float) -swingZ(pt));
	}

	/**
	 * First person: the pose is your view (x right, y up, z back) turned only by your pitch so it is
	 * upright: lean it by the swing as seen from your heading.
	 */
	public static void applySwayView(PoseStack ps, float yawDeg) {
		float pt = partial();
		double sx = Math.sin(swingX(pt)), sz = Math.sin(swingZ(pt));
		double yaw = Math.toRadians(yawDeg);
		// Minecraft: facing (-sin yaw, cos yaw), right hand side (-cos yaw, -sin yaw)
		double right = sx * -Math.cos(yaw) + sz * -Math.sin(yaw);
		double fwd = sx * -Math.sin(yaw) + sz * Math.cos(yaw);
		ps.rotate(Axis.ZP, (float) Math.asin(Math.max(-1.0, Math.min(1.0, right))));
		ps.rotate(Axis.XP, (float) Math.asin(Math.max(-1.0, Math.min(1.0, fwd))));
	}

	// ---- Drawing the lantern --------------------------------------------------------------------

	private static BlockModelResolver resolver;
	private static final BlockDisplayContext CONTEXT = BlockDisplayContext.create();
	private static final BlockModelRenderState FIRST = new BlockModelRenderState();
	private static final BlockModelRenderState THIRD = new BlockModelRenderState();
	private static final float SCALE = 0.55F;

	/**
	 * Draws the lantern (as a hanging lantern block) with its chain's top at the pose's origin,
	 * hanging down -y. firstPerson picks which scratch state to use, since both can be drawn in a frame.
	 */
	public static void submit(ItemStack stack, PoseStack ps, SubmitNodeCollector collector, boolean firstPerson) {
		if (resolver == null) resolver = new BlockModelResolver(Minecraft.getInstance().getModelManager());
		BlockState state = blockOf(stack).defaultBlockState().setValue(LanternBlock.HANGING, true);
		BlockModelRenderState rs = firstPerson ? FIRST : THIRD;
		resolver.update(rs, state, CONTEXT);
		ps.pushPose();
		float sc = firstPerson ? 0.60F : SCALE;
		// Third person: a little more chain, so it hangs clear of the arm when you look up.
		// First person: held higher up its chain, so the whole lantern stays on screen
		ps.translate(0.0F, firstPerson ? 0.04F : -0.10F, 0.0F);
		ps.scale(sc, sc, sc);
		ps.translate(-0.5F, -1.0F, -0.5F);
		rs.submit(ps, collector, 0xF000F0, OverlayTexture.NO_OVERLAY, 0);
		ps.popPose();
	}

	// ---- First person: where your fist is ------------------------------------------------------

	private static boolean watching;
	private static Vector3f handTip;

	/** About to draw your arm for the lantern: note where its hand ends. */
	public static void watchHand(HumanoidArm arm) {
		watching = true;
		handTip = null;
	}

	/**
	 * The arm is drawn from this pose: the arm part pivots at (-5, 2, 0) pixels (mirrored for the
	 * left), tilted 0.1 radians, and its fist ends 10 pixels down from the shoulder (a pixel past
	 * that, where the chain is held).
	 */
	public static void seeHand(Matrix4f pose, HumanoidArm arm) {
		if (!watching) return;
		watching = false;
		float s = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
		float rz = 0.1F * s;
		float lx = -1.0F * s, ly = 11.0F;
		float px = -5.0F * s + lx * (float) Math.cos(rz) - ly * (float) Math.sin(rz);
		float py = 2.0F + lx * (float) Math.sin(rz) + ly * (float) Math.cos(rz);
		handTip = new Matrix4f(pose).transformPosition(new Vector3f(px / 16.0F, py / 16.0F, 0.0F));
	}

	/** The fist's position (in the pose stack's root frame), once. */
	public static Vector3f takeHandTip() {
		Vector3f t = handTip;
		handTip = null;
		watching = false;
		return t;
	}

	// ---- The light it throws (for the shader) ---------------------------------------------------

	private static float lx, ly, lz, bright;

	/** Worked out once a frame, before the shader's uniforms are read. */
	static void frame() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null || glow <= 0.0F) {
			bright = 0.0F;
			return;
		}
		float pt = partial();
		Vec3 eye = p.getEyePosition(pt);
		// In third person the lantern is held out ahead of your body; in first person, ahead of your view
		boolean detached = mc.gameRenderer.mainCamera().isDetached();
		double yaw = Math.toRadians(detached ? net.minecraft.util.Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot) : p.getViewYRot(pt));
		// The lantern sits out in front at chest height, a little to the side of the hand that holds it
		boolean right = isLantern(p.getMainHandItem()) == (p.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT);
		double side = right ? 1.0 : -1.0;
		double fx = -Math.sin(yaw), fz = Math.cos(yaw);
		double rx = -Math.cos(yaw), rz = -Math.sin(yaw);
		double x = eye.x + fx * 0.55 + rx * 0.30 * side + Math.sin(swingX(pt)) * LENGTH;
		double y = eye.y - 0.55;
		double z = eye.z + fz * 0.55 + rz * 0.30 * side + Math.sin(swingZ(pt)) * LENGTH;
		Vec3 cam = mc.gameRenderer.mainCamera().position();
		lx = (float) (x - cam.x);
		ly = (float) (y - cam.y);
		lz = (float) (z - cam.z);
		// The flame flickers: a slow waver, quicker shivers and now and then a dip
		double t = (System.nanoTime() % 1_000_000_000_000L) / 1.0e9;
		double f = 0.88 + 0.06 * Math.sin(t * 7.3) * Math.sin(t * 2.9 + 1.0) + 0.04 * Math.sin(t * 23.0 + Math.sin(t * 11.0) * 2.0)
				- 0.08 * Math.pow(Math.max(0.0, Math.sin(t * 1.3) * Math.sin(t * 0.71 + 0.4)), 6.0);
		bright = (float) (glow * f);
	}

	public static float lightX() { frame(); return lx; }
	public static float lightY() { frame(); return ly; }
	public static float lightZ() { frame(); return lz; }
	public static float brightness() { frame(); return bright; }
	public static float soulFlame() { return soul ? 1.0F : 0.0F; }
}
