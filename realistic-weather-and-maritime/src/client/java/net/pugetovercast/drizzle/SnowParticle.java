package net.pugetovercast.drizzle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/**
 * One snowflake: a soft white flake that drifts down slowly, swaying with the breeze, and melts
 * away where it lands. Drawn the same way as the drizzle drops (the shader sees it as weather).
 */
final class SnowParticle extends SingleQuadParticle {
	private final double groundY;
	private final double swayPhase, swayRate, swayAmount;

	SnowParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd,
			double groundY, float size, float alpha, TextureAtlasSprite sprite) {
		super(level, x, y, z, sprite);
		this.xd = xd;
		this.yd = yd;
		this.zd = zd;
		this.groundY = groundY;
		this.hasPhysics = false;
		this.gravity = 0.0F;
		this.friction = 1.0F;
		this.quadSize = size;
		this.lifetime = 600;
		// Pure white marks a flake for the shader (drizzle drops are a light gray)
		this.setColor(1.0F, 1.0F, 1.0F);
		this.setAlpha(alpha);
		this.swayPhase = this.random.nextDouble() * Math.PI * 2.0;
		this.swayRate = 0.05 + this.random.nextDouble() * 0.05;
		this.swayAmount = 0.015 + this.random.nextDouble() * 0.02;
	}

	@Override
	public void tick() {
		this.xo = this.x;
		this.yo = this.y;
		this.zo = this.z;
		if (this.age++ >= this.lifetime) {
			this.remove();
			return;
		}
		double ny = this.y + this.yd;
		if (ny <= this.groundY) {
			this.remove();
			return;
		}
		double s = Math.sin(swayPhase + this.age * swayRate) * swayAmount;
		double c = Math.cos(swayPhase * 1.7 + this.age * swayRate * 0.8) * swayAmount;
		this.setPos(this.x + this.xd + s, ny, this.z + this.zd + c);
	}

	@Override
	protected SingleQuadParticle.Layer getLayer() {
		return DrizzleParticle.DRIZZLE_LAYER;
	}
}
