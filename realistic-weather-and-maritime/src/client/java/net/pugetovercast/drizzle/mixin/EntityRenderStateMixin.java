package net.pugetovercast.drizzle.mixin;

import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.pugetovercast.drizzle.WaveCarrier;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Gives every entity render state room for the boat-wave motion. */
@Mixin(EntityRenderState.class)
public abstract class EntityRenderStateMixin implements WaveCarrier {
	@Unique private final Matrix4f pugetDrizzle$matrix = new Matrix4f();
	@Unique private boolean pugetDrizzle$active;
	@Unique private double pugetDrizzle$ox, pugetDrizzle$oy, pugetDrizzle$oz;

	@Override
	public void pugetDrizzle$setWave(Matrix4f m, double ox, double oy, double oz) {
		pugetDrizzle$matrix.set(m);
		pugetDrizzle$ox = ox;
		pugetDrizzle$oy = oy;
		pugetDrizzle$oz = oz;
		pugetDrizzle$active = true;
	}

	@Override
	public void pugetDrizzle$clearWave() {
		pugetDrizzle$active = false;
	}

	@Override
	public Matrix4f pugetDrizzle$wave() {
		return pugetDrizzle$active ? pugetDrizzle$matrix : null;
	}

	@Override public double pugetDrizzle$ox() { return pugetDrizzle$ox; }
	@Override public double pugetDrizzle$oy() { return pugetDrizzle$oy; }
	@Override public double pugetDrizzle$oz() { return pugetDrizzle$oz; }
}
