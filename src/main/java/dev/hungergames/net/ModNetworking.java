package dev.hungergames.net;

import dev.hungergames.game.HungerGamesManager;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

/** Registers the mod's network payloads and server-side receivers. */
public final class ModNetworking {
	private ModNetworking() {
	}

	public static void register() {
		PayloadTypeRegistry.playC2S().register(StartGamesC2SPayload.TYPE, StartGamesC2SPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(SpectatorControlC2SPayload.TYPE, SpectatorControlC2SPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(ThrowKnifeAnimS2CPayload.TYPE, ThrowKnifeAnimS2CPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(MeleeAnimS2CPayload.TYPE, MeleeAnimS2CPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(SpectatorRosterS2CPayload.TYPE, SpectatorRosterS2CPayload.CODEC);

		ServerPlayNetworking.registerGlobalReceiver(StartGamesC2SPayload.TYPE, (payload, context) -> {
			context.server().execute(() -> {
				ServerPlayer player = context.player();
				HungerGamesManager.startGame(
						player.serverLevel(),
						player,
						HungerGamesManager.findFloorCenter(player.serverLevel(), player),
						payload.toSettings());
			});
		});
		ServerPlayNetworking.registerGlobalReceiver(SpectatorControlC2SPayload.TYPE, (payload, context) -> {
			context.server().execute(() -> HungerGamesManager.handleSpectatorControl(
					context.player(), payload.action(), payload.entityId()));
		});
	}
}
