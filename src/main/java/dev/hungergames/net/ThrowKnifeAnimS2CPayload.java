package dev.hungergames.net;

import dev.hungergames.HungerGamesMod;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;

/**
 * Tells clients to play the short throwing-hand animation for a player.
 * Sent to every player in the level when a throwing knife leaves that player's hand.
 */
public record ThrowKnifeAnimS2CPayload(int entityId, boolean offHand) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ThrowKnifeAnimS2CPayload> TYPE =
			new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(HungerGamesMod.MOD_ID, "throw_knife_anim"));

	public static final StreamCodec<RegistryFriendlyByteBuf, ThrowKnifeAnimS2CPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, ThrowKnifeAnimS2CPayload::entityId,
			ByteBufCodecs.BOOL, ThrowKnifeAnimS2CPayload::offHand,
			ThrowKnifeAnimS2CPayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	/** Sends the animation to all players in {@code level}, including the thrower. */
	public static void send(ServerLevel level, Player player, InteractionHand hand) {
		ThrowKnifeAnimS2CPayload payload =
				new ThrowKnifeAnimS2CPayload(player.getId(), hand == InteractionHand.OFF_HAND);
		for (ServerPlayer target : level.players()) {
			ServerPlayNetworking.send(target, payload);
		}
	}
}
