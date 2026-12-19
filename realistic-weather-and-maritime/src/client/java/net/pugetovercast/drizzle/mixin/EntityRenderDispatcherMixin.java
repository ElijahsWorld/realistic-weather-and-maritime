package net.pugetovercast.drizzle.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.pugetovercast.drizzle.WaveCarrier;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws boats (and their riders) raised and tilted by the swell, pivoting on the boat. */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {
	@Inject(method = "submit", at = @At("HEAD"))
	private void pugetDrizzle$waveBegin(EntityRenderState state, CameraRenderState camera, double x, double y, double z,
										PoseStack pose, SubmitNodeCollector collector, CallbackInfo ci) {
		WaveCarrier w = (WaveCarrier) state;
		Matrix4f wave = w.pugetDrizzle$wave();
		if (wave == null) return;
		double px = x + w.pugetDrizzle$ox(), py = y + w.pugetDrizzle$oy(), pz = z + w.pugetDrizzle$oz();
		pose.pushPose();
		pose.translate(px, py, pz);
		pose.mulPose(wave);
		pose.translate(-px, -py, -pz);
	}

	@Inject(method = "submit", at = @At("RETURN"))
	private void pugetDrizzle$waveEnd(EntityRenderState state, CameraRenderState camera, double x, double y, double z,
									  PoseStack pose, SubmitNodeCollector collector, CallbackInfo ci) {
		if (((WaveCarrier) state).pugetDrizzle$wave() != null) pose.popPose();
	}
}
