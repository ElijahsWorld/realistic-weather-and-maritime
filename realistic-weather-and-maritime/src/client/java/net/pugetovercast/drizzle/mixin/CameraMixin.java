package net.pugetovercast.drizzle.mixin;

import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.phys.Vec3;
import net.pugetovercast.drizzle.BoatWaves;
import net.pugetovercast.drizzle.DrizzleConfig;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * In a boat, your view rides the swell with it: it rises and falls with the boat, and tilts
 * with the water under it. Meeting a wave head-on pitches your view; taking it from the side
 * rolls it; coming at it diagonally does some of each.
 */
@Mixin(Camera.class)
public abstract class CameraMixin {
	@Shadow private Entity entity;
	@Shadow private Vec3 position;
	@Shadow @Final private Quaternionf rotation;
	@Shadow @Final private Vector3f forwards;
	@Shadow @Final private Vector3f up;
	@Shadow @Final private Vector3f left;
	@Shadow private int matrixPropertiesDirty;

	@Shadow protected abstract void setPosition(Vec3 pos);

	@Inject(method = "alignWithEntity", at = @At("TAIL"))
	private void pugetDrizzle$rideSwell(float partial, CallbackInfo ci) {
		if (entity == null) return;
		AbstractBoat boat = entity.getVehicle() instanceof AbstractBoat b ? b : null;
		if (boat == null) return;
		BoatWaves.Motion m = BoatWaves.forBoat(boat, partial);
		if (m == null) return;

		// Lean the view by the boat's tilt (scaled by View rocking), pivoting on the boat
		Quaternionf tilt = m.tilt((float) DrizzleConfig.cameraSway);
		Vector3f rel = new Vector3f((float) (position.x - m.x), (float) (position.y - m.y), (float) (position.z - m.z)).rotate(tilt);
		setPosition(new Vec3(m.x + rel.x, m.y + rel.y + m.dy, m.z + rel.z));
		rotation.premul(tilt);
		forwards.rotate(tilt);
		up.rotate(tilt);
		left.rotate(tilt);
		matrixPropertiesDirty |= 3;
	}
}
