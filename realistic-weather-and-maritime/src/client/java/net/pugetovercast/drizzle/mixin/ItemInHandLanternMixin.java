package net.pugetovercast.drizzle.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.pugetovercast.drizzle.Lantern;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Third person: instead of the flat lantern item stuck to the hand, a real hanging lantern swinging
 * from the fist on its chain, always hanging down whichever way the arm points.
 */
@Mixin(ItemInHandLayer.class)
public abstract class ItemInHandLanternMixin {
	// What submitArmWithItem is drawing (set at its start, used where it hands the item over)
	@Unique private static ArmedEntityRenderState pugetDrizzle$state;
	@Unique private static ItemStack pugetDrizzle$stack;
	@Unique private static HumanoidArm pugetDrizzle$arm;

	@Inject(method = "submitArmWithItem", at = @At("HEAD"))
	private void pugetDrizzle$remember(ArmedEntityRenderState state, ItemStackRenderState item, ItemStack stack, HumanoidArm arm,
			PoseStack ps, SubmitNodeCollector collector, int light, CallbackInfo ci) {
		pugetDrizzle$state = state;
		pugetDrizzle$stack = stack;
		pugetDrizzle$arm = arm;
	}

	@Redirect(method = "submitArmWithItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"))
	private void pugetDrizzle$hangLantern(ItemStackRenderState item, PoseStack ps, SubmitNodeCollector collector, int light, int overlay, int outline) {
		ItemStack stack = pugetDrizzle$stack;
		Object model = ((RenderLayer<?, ?>) (Object) this).getParentModel();
		if (!Lantern.isLantern(stack) || pugetDrizzle$state == null || !(model instanceof HumanoidModel<?> hm)) {
			item.submit(ps, collector, light, overlay, outline);
			return;
		}
		ModelPart part = hm.getArm(pugetDrizzle$arm);
		ps.pushPose();
		// Undo the item's turn into the hand and the arm's own rotation...
		ps.rotateDegrees(Axis.YP, -180.0F);
		ps.rotateDegrees(Axis.XP, 90.0F);
		ps.rotate(new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot).conjugate());
		// ...then the body's flip and turn, so the lantern hangs straight down in the world
		ps.scale(-1.0F, -1.0F, 1.0F);
		ps.rotateDegrees(Axis.YP, -(180.0F - pugetDrizzle$state.bodyRot));
		Lantern.applySwayWorld(ps);
		Lantern.submit(stack, ps, collector, false);
		ps.popPose();
	}
}
