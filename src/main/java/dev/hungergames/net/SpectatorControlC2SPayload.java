package dev.hungergames.net;

import dev.hungergames.HungerGamesMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Sent by the spectator UI when the player picks a tribute or presses Previous, Next or Free.
 * The server checks the request and moves the spectator camera.
 */
public record SpectatorControlC2SPayload(int action, int entityId) implements CustomPacketPayload {
	public static final int ACTION_SELECT = 0;
	public static final int ACTION_NEXT = 1;
	public static final int ACTION_PREVIOUS = 2;
	public static final int ACTION_FREE = 3;

	public static final CustomPacketPayload.Type<SpectatorControlC2SPayload> TYPE =
			new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(HungerGamesMod.MOD_ID, "spectator_control"));

	public static final StreamCodec<RegistryFriendlyByteBuf, SpectatorControlC2SPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, SpectatorControlC2SPayload::action,
			ByteBufCodecs.VAR_INT, SpectatorControlC2SPayload::entityId,
			SpectatorControlC2SPayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
