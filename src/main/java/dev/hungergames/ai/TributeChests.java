package dev.hungergames.ai;

import dev.hungergames.entity.TributeEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Opens and closes loot chests for tributes on the server.
 *
 * <p>Vanilla chests only accept players in their opener counter. Tributes are not players, so
 * this helper sends the same chest block event (event 1, count 0 or 1) that vanilla uses to open
 * and close the lid. The client then plays the normal lid animation. The open and close sounds
 * play at the chest, with the vanilla block volume and pitch range.</p>
 *
 * <p>A chest stays open while at least one tribute is looting it. If a tribute stops looting,
 * dies or leaves, the chest closes after a few ticks unless another tribute still uses it.</p>
 */
public final class TributeChests {
	/** Ticks a chest stays open after the last tribute stopped looting it. */
	private static final int LINGER_TICKS = 4;
	/** Ticks between lid sync packets while a chest stays open, for players who walk up later. */
	private static final int RESYNC_TICKS = 10;

	private static final class OpenChest {
		private final ServerLevel level;
		private final Set<UUID> users = new HashSet<>();
		private long lastUsedTick;
		private long lastEventTick;

		private OpenChest(ServerLevel level) {
			this.level = level;
		}
	}

	/** Open chests by block position. Touched only on the server thread. */
	private static final Map<BlockPos, OpenChest> OPEN = new HashMap<>();
	/** The chest each tribute currently has open, if any. */
	private static final Map<UUID, BlockPos> BY_TRIBUTE = new HashMap<>();

	private TributeChests() {
	}

	/** Keeps {@code pos} open while {@code tribute} loots it. Call every tick while at the chest. */
	public static void keepOpen(TributeEntity tribute, BlockPos pos) {
		if (tribute == null || pos == null || !(tribute.level() instanceof ServerLevel level)) {
			return;
		}
		BlockPos key = pos.immutable();
		UUID id = tribute.getUUID();
		BlockPos previous = BY_TRIBUTE.get(id);
		if (previous != null && !previous.equals(key)) {
			release(id, previous);
		}
		if (!(level.getBlockEntity(key) instanceof ChestBlockEntity)) {
			release(id, key);
			return;
		}

		OpenChest chest = OPEN.get(key);
		if (chest == null || chest.level != level) {
			chest = new OpenChest(level);
			OPEN.put(key, chest);
		}
		long now = level.getGameTime();
		boolean wasEmpty = chest.users.isEmpty();
		chest.users.add(id);
		chest.lastUsedTick = now;
		if (previous == null || !previous.equals(key)) {
			BY_TRIBUTE.put(id, key);
		}

		if (wasEmpty) {
			sendLid(level, key, true);
			chest.lastEventTick = now;
			if (ChestBlockEntity.getOpenCount(level, key) <= 0) {
				playChestSound(level, key, SoundEvents.CHEST_OPEN);
			}
		} else if (now - chest.lastEventTick >= RESYNC_TICKS) {
			// A player may have come into view after the first open event was sent.
			sendLid(level, key, true);
			chest.lastEventTick = now;
		}
	}

	/** Releases the chest open for {@code tribute}, closing the lid if nobody else uses it. */
	public static void close(TributeEntity tribute) {
		if (tribute == null) {
			return;
		}
		UUID id = tribute.getUUID();
		BlockPos pos = BY_TRIBUTE.get(id);
		if (pos != null) {
			release(id, pos);
		}
	}

	/** Closes chests that no tribute has kept open for a few ticks. */
	public static void tick(ServerLevel level) {
		if (OPEN.isEmpty()) {
			return;
		}
		long now = level.getGameTime();
		Iterator<Map.Entry<BlockPos, OpenChest>> iterator = OPEN.entrySet().iterator();
		while (iterator.hasNext()) {
			Map.Entry<BlockPos, OpenChest> entry = iterator.next();
			OpenChest chest = entry.getValue();
			if (chest.level != level || now - chest.lastUsedTick <= LINGER_TICKS) {
				continue;
			}
			iterator.remove();
			for (UUID user : chest.users) {
				BY_TRIBUTE.remove(user, entry.getKey());
			}
			closeChest(level, entry.getKey());
		}
	}

	/** Forgets all open chests. Use when the server changes world or in tests. */
	public static void clear() {
		OPEN.clear();
		BY_TRIBUTE.clear();
	}

	private static void release(UUID tributeId, BlockPos pos) {
		BY_TRIBUTE.remove(tributeId, pos);
		OpenChest chest = OPEN.get(pos);
		if (chest == null) {
			return;
		}
		chest.users.remove(tributeId);
		if (chest.users.isEmpty()) {
			OPEN.remove(pos);
			closeChest(chest.level, pos);
		}
	}

	private static void closeChest(ServerLevel level, BlockPos pos) {
		if (ChestBlockEntity.getOpenCount(level, pos) > 0) {
			// A player still has this chest open: leave the lid open for the player.
			sendLid(level, pos, true);
			return;
		}
		sendLid(level, pos, false);
		playChestSound(level, pos, SoundEvents.CHEST_CLOSE);
	}

	/** Sends the vanilla chest lid event: event 1 with count 1 opens and 0 closes. */
	private static void sendLid(ServerLevel level, BlockPos pos, boolean open) {
		BlockState state = level.getBlockState(pos);
		if (state.getBlock() instanceof ChestBlock) {
			level.blockEvent(pos, state.getBlock(), 1, open ? 1 : 0);
		}
	}

	/** Plays the vanilla chest open or close sound at the chest hull. */
	private static void playChestSound(ServerLevel level, BlockPos pos, SoundEvent sound) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof ChestBlock)) {
			return;
		}
		ChestType type = state.getValue(ChestBlock.TYPE);
		if (type == ChestType.LEFT) {
			return;
		}
		double x = pos.getX() + 0.5D;
		double y = pos.getY() + 0.5D;
		double z = pos.getZ() + 0.5D;
		if (type == ChestType.RIGHT) {
			Direction connected = ChestBlock.getConnectedDirection(state);
			x += connected.getStepX() * 0.5D;
			z += connected.getStepZ() * 0.5D;
		}
		level.playSound(null, x, y, z, sound, SoundSource.BLOCKS, 0.5F,
				level.getRandom().nextFloat() * 0.1F + 0.9F);
	}
}
