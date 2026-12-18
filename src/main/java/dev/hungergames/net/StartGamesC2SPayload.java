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
		boolean structures, boolean spectator, boolean hungerGamesNames) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<StartGamesC2SPayload> TYPE =
			new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(HungerGamesMod.MOD_ID, "start_games"));

	public static final StreamCodec<RegistryFriendlyByteBuf, StartGamesC2SPayload> CODEC = StreamCodec.of(
			(buf, payload) -> {
				buf.writeVarInt(payload.arenaRadius());
				buf.writeVarInt(payload.countdownSeconds());
				buf.writeVarInt(payload.tributeCount());
				buf.writeVarInt(payload.chestCount());
				buf.writeBoolean(payload.structures());
				buf.writeBoolean(payload.spectator());
				buf.writeBoolean(payload.hungerGamesNames());
			},
			buf -> new StartGamesC2SPayload(
					buf.readVarInt(),
					buf.readVarInt(),
					buf.readVarInt(),
					buf.readVarInt(),
					buf.readBoolean(),
					buf.readBoolean(),
					buf.readBoolean()));

	/** Older callers without a name preset use the default tribute names. */
	public StartGamesC2SPayload(int arenaRadius, int countdownSeconds, int tributeCount, int chestCount,
			boolean structures, boolean spectator) {
		this(arenaRadius, countdownSeconds, tributeCount, chestCount, structures, spectator, false);
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	/** Converts to match settings. Values are clamped to safe limits. */
	public MatchSettings toSettings() {
		return new MatchSettings(arenaRadius, countdownSeconds, tributeCount, chestCount, structures, spectator,
				hungerGamesNames);
	}
}
