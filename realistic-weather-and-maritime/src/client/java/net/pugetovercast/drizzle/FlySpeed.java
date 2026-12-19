package net.pugetovercast.drizzle;

import java.util.Locale;

import com.mojang.brigadier.arguments.FloatArgumentType;

import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/**
 * /speed [multiplier]: multiplies your creative flying speed (/speed alone, or /speed 1, puts it back).
 * It's a client command, so it works on servers and Realms too: flying movement is worked out on your
 * side. Capped at 8x, since much past that a server thinks you "moved too quickly" and pulls you back.
 * Not saved: every session starts at normal speed.
 */
final class FlySpeed {
	private FlySpeed() {}

	private static final float BASE = 0.05F;     // vanilla flying speed
	private static float multiplier = 1.0F;

	static void register() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) -> dispatcher.register(
				ClientCommands.literal("speed")
						.executes(c -> set(c.getSource(), 1.0F))
						.then(ClientCommands.argument("multiplier", FloatArgumentType.floatArg(0.1F, 8.0F))
								.executes(c -> set(c.getSource(), FloatArgumentType.getFloat(c, "multiplier"))))));
	}

	private static int set(FabricClientCommandSource source, float m) {
		multiplier = m;
		LocalPlayer player = source.getPlayer();
		if (player != null) player.getAbilities().setFlyingSpeed(BASE * m);
		source.sendFeedback(Component.literal(m == 1.0F
				? "Flying speed back to normal."
				: "Flying speed " + String.format(Locale.ROOT, "%sx", trim(m)) + "."));
		return 1;
	}

	private static String trim(float m) {
		return m == Math.round(m) ? Integer.toString(Math.round(m)) : String.format(Locale.ROOT, "%.2f", m).replaceAll("0+$", "");
	}

	/** Each tick: keep the multiplier applied (the server resets your abilities now and then). */
	static void tick(Minecraft client) {
		LocalPlayer player = client.player;
		if (player == null || multiplier == 1.0F || player.isSpectator()) return;
		float want = BASE * multiplier;
		if (player.getAbilities().getFlyingSpeed() != want) player.getAbilities().setFlyingSpeed(want);
	}
}
