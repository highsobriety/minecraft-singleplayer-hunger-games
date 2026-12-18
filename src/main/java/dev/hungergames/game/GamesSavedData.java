package dev.hungergames.game;

import dev.hungergames.config.GamesConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Persistent state of the single active match, stored in the Overworld's data storage.
 * Keeping it in a {@link SavedData} means a match survives saving and reloading the world.
 */
public final class GamesSavedData extends SavedData {
	private static final String DATA_NAME = "hungergames_session";

	private boolean active;
	private GamesPhase phase = GamesPhase.COUNTDOWN;
	@Nullable
	private UUID playerId;
	private BlockPos center = BlockPos.ZERO;
	private int arenaRadius = GamesConfig.ARENA_RADIUS;
	private int roamRadius = GamesConfig.roamRadiusFor(GamesConfig.ARENA_RADIUS);
	private long countdownEndTick;
	private boolean spectatorMode;
	private GameType previousGameType = GameType.SURVIVAL;
	private boolean hasPlayerLock;
	private Vec3 playerLockPos = Vec3.ZERO;
	private final List<UUID> tributeIds = new ArrayList<>();
	private final Set<UUID> deadTributeIds = new LinkedHashSet<>();
	private final List<BlockPos> chestPositions = new ArrayList<>();
	// Immutable snapshots so the every-tick AI context does not copy these lists each call.
	private List<UUID> tributeIdsSnapshot = List.of();
	private List<BlockPos> chestPositionsSnapshot = List.of();
	private long nextFlareTick;

	// Transient runtime presentation state (not saved).
	private transient int lastCountdownSecond = Integer.MIN_VALUE;
	private transient int actionBarTicker;

	public static GamesSavedData get(ServerLevel overworld) {
		return overworld.getDataStorage().computeIfAbsent(
				new SavedData.Factory<>(GamesSavedData::new, GamesSavedData::load, DataFixTypes.LEVEL),
				DATA_NAME);
	}

	// ======================================================================================
	// Runtime accessors
	// ======================================================================================

	public boolean isActive() {
		return active;
	}

	public GamesPhase getPhase() {
		return phase;
	}

	public void setPhase(GamesPhase phase) {
		this.phase = phase;
	}

	@Nullable
	public UUID getPlayerId() {
		return playerId;
	}

	public BlockPos getCenter() {
		return center;
	}

	public long getCountdownEndTick() {
		return countdownEndTick;
	}

	/** Flat base radius of the arena built for this match (Cornucopia and inner chests). */
	public int getArenaRadius() {
		return arenaRadius;
	}

	public void setArenaRadius(int arenaRadius) {
		this.arenaRadius = arenaRadius;
		setDirty();
	}

	/** Full playable radius including natural land, used by tributes to spread out. */
	public int getRoamRadius() {
		return roamRadius;
	}

	public void setRoamRadius(int roamRadius) {
		this.roamRadius = Math.max(arenaRadius, roamRadius);
		setDirty();
	}

	/** True when the player watches the match as a spectator camera instead of taking part. */
	public boolean isSpectatorMode() {
		return spectatorMode;
	}

	public void setSpectatorMode(boolean spectatorMode) {
		this.spectatorMode = spectatorMode;
		setDirty();
	}

	/** Game mode to give the player back when a spectator match ends. */
	public GameType getPreviousGameType() {
		return previousGameType;
	}

	public void setPreviousGameType(@Nullable GameType previousGameType) {
		this.previousGameType = previousGameType == null || previousGameType == GameType.SPECTATOR
				? GameType.SURVIVAL : previousGameType;
		setDirty();
	}

	/** True when the player's platform position is stored for countdown freeze or spectator return. */
	public boolean hasPlayerLock() {
		return hasPlayerLock;
	}

	public Vec3 getPlayerLockPos() {
		return playerLockPos;
	}

	/** Stores the platform position where the player stays during the countdown or returns to after spectating. */
	public void setPlayerLock(Vec3 pos) {
		this.playerLockPos = pos;
		this.hasPlayerLock = true;
		setDirty();
	}

	public List<UUID> getTributeIds() {
		return tributeIdsSnapshot;
	}

	public List<BlockPos> getChestPositions() {
		return chestPositionsSnapshot;
	}

	private void refreshSnapshots() {
		tributeIdsSnapshot = List.copyOf(tributeIds);
		chestPositionsSnapshot = List.copyOf(chestPositions);
	}

	public boolean isTributeDead(UUID id) {
		return deadTributeIds.contains(id);
	}

	public int aliveTributeCount() {
		return Math.max(0, tributeIds.size() - deadTributeIds.size());
	}

	public int getLastCountdownSecond() {
		return lastCountdownSecond;
	}

	public void setLastCountdownSecond(int second) {
		this.lastCountdownSecond = second;
	}

	/** Game time of the next endgame flare volley, or 0 when no volley is scheduled. */
	public long getNextFlareTick() {
		return nextFlareTick;
	}

	public void setNextFlareTick(long nextFlareTick) {
		if (this.nextFlareTick != nextFlareTick) {
			this.nextFlareTick = nextFlareTick;
			setDirty();
		}
	}

	public int getActionBarTicker() {
		return actionBarTicker;
	}

	public void setActionBarTicker(int value) {
		this.actionBarTicker = value;
	}

	public void incrementActionBarTicker() {
		this.actionBarTicker++;
	}

	// ======================================================================================
	// Mutations
	// ======================================================================================

	/** Starts a new match, replacing any previous data. */
	public void begin(UUID playerId, BlockPos center, long countdownEndTick, List<UUID> tributeIds, List<BlockPos> chestPositions) {
		this.active = true;
		this.phase = GamesPhase.COUNTDOWN;
		this.playerId = playerId;
		this.center = center.immutable();
		this.arenaRadius = GamesConfig.ARENA_RADIUS;
		this.roamRadius = GamesConfig.roamRadiusFor(GamesConfig.ARENA_RADIUS);
		this.countdownEndTick = countdownEndTick;
		this.spectatorMode = false;
		this.previousGameType = GameType.SURVIVAL;
		this.hasPlayerLock = false;
		this.playerLockPos = Vec3.ZERO;
		this.tributeIds.clear();
		this.tributeIds.addAll(tributeIds);
		this.deadTributeIds.clear();
		this.chestPositions.clear();
		this.chestPositions.addAll(chestPositions);
		refreshSnapshots();
		this.nextFlareTick = 0L;
		this.lastCountdownSecond = Integer.MIN_VALUE;
		this.actionBarTicker = 0;
		setDirty();
	}

	public void addTribute(UUID tributeId) {
		this.tributeIds.add(tributeId);
		refreshSnapshots();
		setDirty();
	}

	/** Marks a tribute dead. Returns false if it was already marked dead. */
	public boolean markTributeDead(UUID tributeId) {
		boolean added = deadTributeIds.add(tributeId);
		if (added) {
			setDirty();
		}
		return added;
	}

	/** Clears the active match. The arena blocks and any item drops stay in the world. */
	public void clear() {
		this.active = false;
		this.phase = GamesPhase.COUNTDOWN;
		this.playerId = null;
		this.center = BlockPos.ZERO;
		this.arenaRadius = GamesConfig.ARENA_RADIUS;
		this.roamRadius = GamesConfig.roamRadiusFor(GamesConfig.ARENA_RADIUS);
		this.countdownEndTick = 0L;
		this.spectatorMode = false;
		this.previousGameType = GameType.SURVIVAL;
		this.hasPlayerLock = false;
		this.playerLockPos = Vec3.ZERO;
		this.tributeIds.clear();
		this.deadTributeIds.clear();
		this.chestPositions.clear();
		refreshSnapshots();
		this.nextFlareTick = 0L;
		this.lastCountdownSecond = Integer.MIN_VALUE;
		this.actionBarTicker = 0;
		setDirty();
	}

	// ======================================================================================
	// Persistence
	// ======================================================================================

	@Override
	public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
		tag.putBoolean("Active", active);
		tag.putString("Phase", phase.name());
		if (playerId != null) {
			tag.putUUID("Player", playerId);
		}
		tag.putLong("Center", center.asLong());
		tag.putInt("ArenaRadius", arenaRadius);
		tag.putInt("RoamRadius", roamRadius);
		tag.putBoolean("SpectatorMode", spectatorMode);
		tag.putString("PreviousGameType", previousGameType.name());
		tag.putLong("CountdownEnd", countdownEndTick);
		tag.putBoolean("HasPlayerLock", hasPlayerLock);
		if (hasPlayerLock) {
			tag.putDouble("PlayerLockX", playerLockPos.x);
			tag.putDouble("PlayerLockY", playerLockPos.y);
			tag.putDouble("PlayerLockZ", playerLockPos.z);
		}
		tag.put("Tributes", writeUuidList(tributeIds));
		tag.put("DeadTributes", writeUuidList(deadTributeIds));
		tag.putLongArray("Chests", chestPositions.stream().mapToLong(BlockPos::asLong).toArray());
		tag.putLong("NextFlareTick", nextFlareTick);
		return tag;
	}

	public static GamesSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
		GamesSavedData data = new GamesSavedData();
		data.active = tag.getBoolean("Active");
		data.phase = GamesPhase.byName(tag.getString("Phase"));
		if (tag.hasUUID("Player")) {
			data.playerId = tag.getUUID("Player");
		}
		if (tag.contains("Center")) {
			data.center = BlockPos.of(tag.getLong("Center"));
		}
		if (tag.contains("ArenaRadius")) {
			data.arenaRadius = tag.getInt("ArenaRadius");
		}
		data.roamRadius = tag.contains("RoamRadius")
				? Math.max(data.arenaRadius, tag.getInt("RoamRadius"))
				: GamesConfig.roamRadiusFor(data.arenaRadius);
		data.spectatorMode = tag.getBoolean("SpectatorMode");
		if (tag.contains("PreviousGameType")) {
			try {
				data.previousGameType = GameType.valueOf(tag.getString("PreviousGameType"));
			} catch (IllegalArgumentException ignored) {
				data.previousGameType = GameType.SURVIVAL;
			}
		}
		data.countdownEndTick = tag.getLong("CountdownEnd");
		data.hasPlayerLock = tag.getBoolean("HasPlayerLock");
		if (data.hasPlayerLock) {
			data.playerLockPos = new Vec3(tag.getDouble("PlayerLockX"), tag.getDouble("PlayerLockY"),
					tag.getDouble("PlayerLockZ"));
		}
		readUuidList(tag.getList("Tributes", Tag.TAG_STRING), data.tributeIds);
		Set<UUID> dead = new LinkedHashSet<>();
		readUuidList(tag.getList("DeadTributes", Tag.TAG_STRING), dead);
		data.deadTributeIds.addAll(dead);
		for (long packed : tag.getLongArray("Chests")) {
			data.chestPositions.add(BlockPos.of(packed));
		}
		data.refreshSnapshots();
		data.nextFlareTick = tag.getLong("NextFlareTick");
		data.lastCountdownSecond = Integer.MIN_VALUE;
		data.actionBarTicker = 0;
		return data;
	}

	private static ListTag writeUuidList(Iterable<UUID> ids) {
		ListTag list = new ListTag();
		for (UUID id : ids) {
			list.add(StringTag.valueOf(id.toString()));
		}
		return list;
	}

	private static void readUuidList(ListTag list, java.util.Collection<UUID> out) {
		for (int i = 0; i < list.size(); i++) {
			try {
				out.add(UUID.fromString(list.getString(i)));
			} catch (IllegalArgumentException ignored) {
				// Ignore malformed entries in a damaged save.
			}
		}
	}
}
