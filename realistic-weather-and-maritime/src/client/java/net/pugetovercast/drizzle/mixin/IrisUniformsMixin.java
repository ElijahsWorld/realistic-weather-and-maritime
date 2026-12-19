package net.pugetovercast.drizzle.mixin;

import net.irisshaders.iris.gl.uniform.FloatSupplier;
import net.irisshaders.iris.gl.uniform.UniformHolder;
import net.irisshaders.iris.gl.uniform.UniformUpdateFrequency;
import net.irisshaders.iris.shaderpack.properties.PackDirectives;
import net.irisshaders.iris.uniforms.FrameUpdateNotifier;
import net.pugetovercast.drizzle.FarLand;
import net.pugetovercast.drizzle.SkyState;
import net.pugetovercast.drizzle.Temperature;
import net.pugetovercast.drizzle.Squalls;
import net.pugetovercast.drizzle.Lantern;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hands Puget Overcast two values it can't get any other way: how stormy it's allowed to get
 * (pugetSqualls) and the storm clock (pugetSquallClock). With those, the shader draws the same
 * squalls the mod rains on you with. It also tells the shader about the far land map. Optional: if Iris changes, this quietly does nothing and the
 * shader simply shows no squalls.
 */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.uniforms.CommonUniforms", remap = false)
public abstract class IrisUniformsMixin {
	@Inject(method = "generalCommonUniforms", at = @At("TAIL"), remap = false, require = 0)
	private static void pugetDrizzle$squallUniforms(UniformHolder uniforms, FrameUpdateNotifier notifier, PackDirectives directives, CallbackInfo ci) {
		uniforms.uniform1f(UniformUpdateFrequency.PER_FRAME, "pugetSqualls", (FloatSupplier) Squalls::activity);
		uniforms.uniform1f(UniformUpdateFrequency.PER_FRAME, "pugetSquallClock", (FloatSupplier) Squalls::clock);
		// Where you really are, so the shader can undo Iris moving its camera position far from 0,0
		uniforms.uniform1f(UniformUpdateFrequency.PER_FRAME, "pugetPlayerX", (FloatSupplier) Squalls::playerX);
		uniforms.uniform1f(UniformUpdateFrequency.PER_FRAME, "pugetPlayerZ", (FloatSupplier) Squalls::playerZ);
		uniforms.uniform1f(UniformUpdateFrequency.PER_FRAME, "pugetSqPosX", (FloatSupplier) Squalls::sqPosX);
		uniforms.uniform1f(UniformUpdateFrequency.PER_FRAME, "pugetSqPosZ", (FloatSupplier) Squalls::sqPosZ);
		uniforms.uniform1f(UniformUpdateFrequency.PER_FRAME, "pugetSquallHere", (FloatSupplier) Squalls::hereNow);
		uniforms.uniform1f(UniformUpdateFrequency.PER_FRAME, "pugetRoof", (FloatSupplier) Squalls::roof);
		// A lantern in your hand: where its light is (from the camera), how bright with its flicker, soul fire or not
		uniforms.uniform1f(UniformUpdateFrequency.PER_FRAME, "pugetLanternX", (FloatSupplier) Lantern::lightX);
		uniforms.uniform1f(UniformUpdateFrequency.PER_FRAME, "pugetLanternY", (FloatSupplier) Lantern::lightY);
		uniforms.uniform1f(UniformUpdateFrequency.PER_FRAME, "pugetLanternZ", (FloatSupplier) Lantern::lightZ);
		uniforms.uniform1f(UniformUpdateFrequency.PER_FRAME, "pugetLantern", (FloatSupplier) Lantern::brightness);
		uniforms.uniform1f(UniformUpdateFrequency.PER_FRAME, "pugetLanternSoul", (FloatSupplier) Lantern::soulFlame);
		// The region's fog: how much of the everyday mist and of the morning fog to take away (deserts: all)
		uniforms.uniform1f(UniformUpdateFrequency.PER_FRAME, "pugetFogCutDay", (FloatSupplier) SkyState::fogCutDay);
		uniforms.uniform1f(UniformUpdateFrequency.PER_FRAME, "pugetFogCutMorning", (FloatSupplier) SkyState::fogCutMorning);
		// The night sky: tonight's aurora, and which way the pole lies
		uniforms.uniform1f(UniformUpdateFrequency.PER_FRAME, "pugetAurora", (FloatSupplier) SkyState::aurora);
		uniforms.uniform1f(UniformUpdateFrequency.PER_FRAME, "pugetPole", (FloatSupplier) SkyState::pole);
		uniforms.uniform1f(UniformUpdateFrequency.PER_FRAME, "pugetStarGain", (FloatSupplier) SkyState::starGain);
		uniforms.uniform1f(UniformUpdateFrequency.PER_FRAME, "pugetSnowHere", (FloatSupplier) Temperature::snowHere);
		uniforms.uniform1f(UniformUpdateFrequency.PER_FRAME, "pugetTempOn", (FloatSupplier) Temperature::active);
		// How clear the sky is: 0 the gray deck, 1 a sunny day
		uniforms.uniform1f(UniformUpdateFrequency.PER_FRAME, "pugetClear", (FloatSupplier) SkyState::clear);
		// The marine layer's fog: 0 none, 1 thick
		uniforms.uniform1f(UniformUpdateFrequency.PER_FRAME, "pugetFog", (FloatSupplier) SkyState::fog);
		// Dry regions: brown grass
		uniforms.uniform1f(UniformUpdateFrequency.PER_FRAME, "pugetDryGrass", (FloatSupplier) SkyState::dryGrass);
		// Far land: whether the map is there, where its corner is, and the highest ground on it
		uniforms.uniform1f(UniformUpdateFrequency.PER_FRAME, "pugetFar", (FloatSupplier) FarLand::active);
		uniforms.uniform1f(UniformUpdateFrequency.PER_FRAME, "pugetFarOriginX", (FloatSupplier) FarLand::originBlockX);
		uniforms.uniform1f(UniformUpdateFrequency.PER_FRAME, "pugetFarOriginZ", (FloatSupplier) FarLand::originBlockZ);
		uniforms.uniform1f(UniformUpdateFrequency.PER_FRAME, "pugetFarMaxY", (FloatSupplier) FarLand::maxY);
	}
}
