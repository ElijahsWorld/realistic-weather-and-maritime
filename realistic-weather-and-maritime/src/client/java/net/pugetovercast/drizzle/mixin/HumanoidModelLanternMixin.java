package net.pugetovercast.drizzle.mixin;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.pugetovercast.drizzle.Lantern;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Third person: an arm holding a lantern is held straight out in front of the body, raised about 15 degrees. */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelLanternMixin {
	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
	private void pugetDrizzle$lanternArm(HumanoidRenderState state, CallbackInfo ci) {
		HumanoidModel<?> self = (HumanoidModel<?>) (Object) this;
		if (state.isVisuallySwimming || state.isFallFlying) return;
		if (Lantern.isLantern(state.rightHandItemStack)) aim(self.rightArm, self.head, -1.0F);
		if (Lantern.isLantern(state.leftHandItemStack)) aim(self.leftArm, self.head, 1.0F);
	}

	private static void aim(ModelPart arm, ModelPart head, float side) {
		// Straight out and a little down when you look ahead; up and down with your gaze
		// Straight out ahead of the body, held up about 15 degrees, whichever way you look
		arm.xRot = -1.5708F - 0.2618F;
		arm.yRot = 0.0F;
		arm.zRot = -side * 0.10F;
	}
}
