package net.pugetovercast.drizzle.mixin;

import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.pugetovercast.drizzle.BoatWaves;
import net.pugetovercast.drizzle.WaveCarrier;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * When a boat, or anyone sitting in one, is prepared for drawing, work out how the swell moves
 * it this frame: a rise or fall plus a tilt around the boat's own position, so riders stay seated.
 */
@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {
	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void pugetDrizzle$boatWaves(Entity entity, EntityRenderState state, float partial, CallbackInfo ci) {
		WaveCarrier carrier = (WaveCarrier) state;
		carrier.pugetDrizzle$clearWave();
		AbstractBoat boat = BoatWaves.boatOf(entity);
		if (boat == null) return;
		BoatWaves.Motion m = BoatWaves.forBoat(boat, partial);
		if (m == null) return;
		// Offset from this entity's own drawing position to the boat (zero for the boat itself)
		double ox = m.x - Mth.lerp(partial, entity.xo, entity.getX());
		double oy = m.y - Mth.lerp(partial, entity.yo, entity.getY());
		double oz = m.z - Mth.lerp(partial, entity.zo, entity.getZ());
		Matrix4f mat = new Matrix4f().translation(0.0F, m.dy, 0.0F).rotate(m.tilt(1.0F));
		carrier.pugetDrizzle$setWave(mat, ox, oy, oz);
	}
}
