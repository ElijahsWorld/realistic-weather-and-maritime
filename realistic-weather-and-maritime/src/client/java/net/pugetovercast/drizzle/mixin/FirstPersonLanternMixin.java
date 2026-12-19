package net.pugetovercast.drizzle.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.pugetovercast.drizzle.Lantern;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * First person: holding a lantern, your arm reaches out in front and the lantern hangs from your
 * fist on its chain, straight down in the world whether you look up or down, swinging as you go.
 */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class FirstPersonLanternMixin {
	@Shadow
	private void submitPlayerHand(PoseStack ps, SubmitNodeCollector collector, int light, HumanoidArm arm, PlayerRenderState prs) {}

	@Shadow
	private void submitPlayerArm(PoseStack ps, SubmitNodeCollector collector, int light, float equip, float swing, InteractionHand hand, HumanoidArm arm, PlayerRenderState prs) {}

	@Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
	private void pugetDrizzle$lantern(PlayerRenderState prs, FirstPersonHandsAndItemsRenderState fs, float a, float b, InteractionHand hand, float swing,
			ItemStack stack, float equip, PoseStack ps, SubmitNodeCollector collector, int light, CallbackInfo ci) {
		if (!Lantern.isLantern(stack) || fs.isScoping) return;
		AvatarRenderState av = prs.avatarRenderState;
		HumanoidArm arm = hand == InteractionHand.MAIN_HAND ? av.mainArm : av.mainArm.getOpposite();
		float side = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
		ps.pushPose();
		// The arm, reaching straight out ahead from low on your side, a touch upward, so the lantern
		// hangs in clear view beside it rather than behind it
		if (!av.isInvisible) {
			ps.pushPose();
			// From the very bottom corner of the screen, 5 degrees in toward the middle and 20 degrees up,
			// about two thirds the size of the plain arm (square pixels)
			ps.translate(side * 0.48F, -0.265F - equip * 0.6F, -0.35F);
			ps.rotateDegrees(Axis.YP, side * 5.0F);
			ps.rotateDegrees(Axis.XP, -70.0F);                       // the arm's length (+y) now points ahead, 20 degrees up
			ps.scale(0.65F, 0.65F, 0.65F);
			ps.translate(side * 5.0F / 16.0F, -2.0F / 16.0F, 0.0F);  // its shoulder pivot onto that spot
			Lantern.watchHand(arm);
			Lantern.seeHand(ps.last().pose(), arm);
			submitPlayerHand(ps, collector, light, arm, prs);
			ps.popPose();
		}
		// The lantern hangs from the end of the fist, where the arm was just drawn (or a fair guess)
		Vector3f tip = Lantern.takeHandTip();
		if (tip != null) {
			Vector3f local = new Matrix4f(ps.last().pose()).invert().transformPosition(tip);
			ps.translate(local.x, local.y, local.z);
		} else {
			ps.translate(side * 0.44F, -0.098F - equip * 0.6F, -0.80F);
		}
		// Hang straight down in the world: undo your looking up or down
		ps.rotateDegrees(Axis.XP, fs.viewXRot);
		Lantern.applySwayView(ps, fs.viewYRot);
		Lantern.submit(stack, ps, collector, true);
		ps.popPose();
		ci.cancel();
	}

	/** Where the arm about to be drawn ends: the fist's knuckles, in the arm's own frame. */
	@Inject(method = "submitPlayerArm", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/FirstPersonHandsAndItemsRenderer;submitPlayerHand(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/world/entity/HumanoidArm;Lnet/minecraft/client/renderer/state/level/PlayerRenderState;)V"))
	private void pugetDrizzle$handTip(PoseStack ps, SubmitNodeCollector collector, int light, float equip, float swing, InteractionHand hand, HumanoidArm arm,
			PlayerRenderState prs, CallbackInfo ci) {
		Lantern.seeHand(ps.last().pose(), arm);
	}
}
