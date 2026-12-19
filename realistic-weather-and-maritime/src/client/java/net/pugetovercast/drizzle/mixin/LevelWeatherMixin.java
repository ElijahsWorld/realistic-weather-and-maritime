package net.pugetovercast.drizzle.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import net.pugetovercast.drizzle.WeatherGuard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The server's rain and thunder are set aside while Realistic Weather and Maritime runs the weather (see WeatherGuard). */
@Mixin(Level.class)
public abstract class LevelWeatherMixin {
	@Inject(method = "setRainLevel", at = @At("HEAD"), cancellable = true)
	private void pugetDrizzle$rain(float level, CallbackInfo ci) {
		if (!((Object) this instanceof ClientLevel) || WeatherGuard.ours) return;
		WeatherGuard.serverRain = level;
		if (WeatherGuard.guarding) ci.cancel();
	}

	@Inject(method = "setThunderLevel", at = @At("HEAD"), cancellable = true)
	private void pugetDrizzle$thunder(float level, CallbackInfo ci) {
		if (!((Object) this instanceof ClientLevel) || WeatherGuard.ours) return;
		WeatherGuard.serverThunder = level;
		if (WeatherGuard.guarding) ci.cancel();
	}
}
