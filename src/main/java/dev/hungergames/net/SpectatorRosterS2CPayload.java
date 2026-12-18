package dev.hungergames.net;

import dev.hungergames.HungerGamesMod;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * Server-to-client spectator UI update. Lists the living tributes in platform order and tells the
 * client which tribute the spectator camera is currently watching (0 means free camera).
 */
public record SpectatorRosterS2CPayload(boolean active, int currentEntityId, List<Entry> entries)
		implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<SpectatorRosterS2CPayload> TYPE =
			new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(HungerGamesMod.MOD_ID, "spectator_roster"));

	public static final StreamCodec<RegistryFriendlyByteBuf, SpectatorRosterS2CPayload> CODEC = StreamCodec.of(
			SpectatorRosterS2CPayload::encode, SpectatorRosterS2CPayload::decode);

	/** One living tribute shown in the spectator list. */
	public record Entry(int entityId, String name) {
	}

	private static void encode(RegistryFriendlyByteBuf buf, SpectatorRosterS2CPayload payload) {
		buf.writeBoolean(payload.active());
		buf.writeVarInt(payload.currentEntityId());
		buf.writeVarInt(payload.entries().size());
		for (Entry entry : payload.entries()) {
			buf.writeVarInt(entry.entityId());
			buf.writeUtf(entry.name(), 64);
		}
	}

	private static SpectatorRosterS2CPayload decode(RegistryFriendlyByteBuf buf) {
		boolean active = buf.readBoolean();
		int current = buf.readVarInt();
		int count = buf.readVarInt();
		if (count < 0 || count > 512) {
			throw new DecoderException("Invalid spectator roster size: " + count);
		}
		List<Entry> entries = new ArrayList<>(count);
		for (int i = 0; i < count; i++) {
			entries.add(new Entry(buf.readVarInt(), buf.readUtf(64)));
		}
		return new SpectatorRosterS2CPayload(active, current, List.copyOf(entries));
	}

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
