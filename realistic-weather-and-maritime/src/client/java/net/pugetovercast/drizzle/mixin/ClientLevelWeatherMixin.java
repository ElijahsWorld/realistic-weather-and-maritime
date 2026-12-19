package net.pugetovercast.drizzle.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;
import net.pugetovercast.drizzle.Temperature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Minecraft's own splashes (and drips off roofs) where rain lands: only where the mod's temperature
 * says it's rain. Below freezing it's snow, which lands without a splash.
 */
@Mixin(ClientLevel.class)
public abstract class ClientLevelWeatherMixin {
	@Redirect(method = "tickWeatherEffects", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/multiplayer/ClientLevel;getPrecipitationAt(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/biome/Biome$Precipitation;"))
	private Biome.Precipitation pugetDrizzle$splashOnlyInRain(ClientLevel level, BlockPos pos) {
		return Temperature.precipitationAt(level, pos);
	}
}
