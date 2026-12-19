package net.pugetovercast.drizzle;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.pipeline.variant.ParticleRenderPipelineVariant;
import org.joml.Vector3fc;

/**
 * One falling raindrop: a thin, light gray streak that stays upright, leans the way the wind
 * actually blows in the world, and splashes when it reaches the ground, a roof or the water.
 */
final class DrizzleParticle extends SingleQuadParticle {
	// Drawn with vanilla's rain pipeline: blended after water, and it never writes depth.
	// A drop that wrote depth hid the water behind it from the shader's fog, so the
	// unfogged (dark) river showed through. Shader packs see these as weather.
	static final SingleQuadParticle.Layer DRIZZLE_LAYER = new SingleQuadParticle.Layer(
		true, SingleQuadParticle.Layer.TRANSLUCENT.textureAtlasLocation(),
		oit -> RenderPipelines.particle(new RenderPipelines.ParticleParameters(ParticleRenderPipelineVariant.WEATHER, oit)));

	private final double groundY;
	private final float fall;

	DrizzleParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd,
			double groundY, float size, float alpha, TextureAtlasSprite sprite) {
		super(level, x, y, z, sprite);
		this.xd = xd;
		this.yd = yd;
		this.zd = zd;
		this.groundY = groundY;
		this.fall = (float) -yd;
		this.hasPhysics = false;
		this.gravity = 0.0F;
		this.friction = 1.0F;
		this.quadSize = size;
		this.lifetime = 120;
		this.setColor(0.80F, 0.82F, 0.85F);
		this.setAlpha(alpha);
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
			// Small splash where it lands, not for every drop so it stays subtle
			if (this.random.nextInt(3) == 0) {
				this.level.addParticle(ParticleTypes.RAIN, this.x, this.groundY + 0.02, this.z, 0.0, 0.0, 0.0);
			}
			this.remove();
			return;
		}
		this.setPos(this.x + this.xd, ny, this.z + this.zd);
	}

	@Override
	public void extract(QuadParticleRenderState state, Camera camera, float partialTick) {
		// Lean in the plane of the streak by how much of the wind crosses your view.
		// This is tied to the world, so turning your head doesn't flip the slant.
		Vector3fc left = camera.leftVector();
		double across = this.xd * left.x() + this.zd * left.z();
		float lean = (float) Math.atan2(across, Math.max(this.fall, 0.05F));
		this.oRoll = lean;
		this.roll = lean;
		super.extract(state, camera, partialTick);
	}

	@Override
	public SingleQuadParticle.FacingCameraMode getFacingCameraMode() {
		return SingleQuadParticle.FacingCameraMode.LOOKAT_Y;
	}

	@Override
	protected SingleQuadParticle.Layer getLayer() {
		return DRIZZLE_LAYER;
	}
}
