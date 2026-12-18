package dev.hungergames.net;

import dev.hungergames.HungerGamesMod;
import dev.hungergames.game.MatchSettings;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Sent by the client when the player presses "Start Games" in the setup screen.
 * The server ignores the client's position and builds around the player's own position.
 */
public record StartGamesC2SPayload(int arenaRadius, int countdownSeconds, int tributeCount, int chestCount,
		boolean structures, boolean spectator) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<StartGamesC2SPayload> TYPE =
			new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(HungerGamesMod.MOD_ID, "start_games"));

	public static final StreamCodec<RegistryFriendlyByteBuf, StartGamesC2SPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, StartGamesC2SPayload::arenaRadius,
			ByteBufCodecs.VAR_INT, StartGamesC2SPayload::countdownSeconds,
			ByteBufCodecs.VAR_INT, StartGamesC2SPayload::tributeCount,
			ByteBufCodecs.VAR_INT, StartGamesC2SPayload::chestCount,
			ByteBufCodecs.BOOL, StartGamesC2SPayload::structures,
			ByteBufCodecs.BOOL, StartGamesC2SPayload::spectator,
			StartGamesC2SPayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	/** Converts to match settings. Values are clamped to safe limits. */
	public MatchSettings toSettings() {
		return new MatchSettings(arenaRadius, countdownSeconds, tributeCount, chestCount, structures, spectator);
	}
}
