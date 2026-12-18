package dev.hungergames.game;

import dev.hungergames.HungerGamesMod;
import dev.hungergames.ai.TributeChests;
import dev.hungergames.ai.TributeContext;
import dev.hungergames.ai.TributeHooks;
import dev.hungergames.ai.TributeState;
import dev.hungergames.arena.ArenaBuilder;
import dev.hungergames.arena.ArenaLayout;
import dev.hungergames.config.GamesConfig;
import dev.hungergames.entity.ModEntities;
import dev.hungergames.entity.TributeEntity;
import dev.hungergames.net.SpectatorControlC2SPayload;
import dev.hungergames.net.SpectatorRosterS2CPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Server-side conductor of a Hunger Games match.
 *
 * <p>Responsibilities:</p>
 * <ul>
 *   <li>build the arena and spawn tributes when the Horn (or /hungergames start) is used,</li>
 *   <li>run the 10 -> 0 countdown and release the tributes at zero,</li>
 *   <li>track eliminations and decide when the player wins or loses,</li>
 *   <li>clean up surviving tributes and persistent state when a match ends.</li>
 * </ul>
 *
 * <p>Persistent state lives in {@link GamesSavedData}; match events go through
 * {@link TributeHooks} so extra features can be added without editing this class.</p>
 */
public final class HungerGamesManager {
	private static boolean hooksRegistered;

	private HungerGamesManager() {
	}

	/** Registers the manager's own listener on the public tribute hook bus. Call once during mod init. */
	public static void registerHooks() {
		if (hooksRegistered) {
			return;
		}
		hooksRegistered = true;
		TributeHooks.register(new TributeHooks.Listener() {
			@Override
			public void onTributeDied(TributeEntity tribute, DamageSource source) {
				handleTributeDied(tribute, source);
			}
		});
	}

	// ======================================================================================
	// Starting a match
	// ======================================================================================

	/**
	 * Finds the ground block under the player. The setup menu uses this so the arena always
	 * builds where the player stands at the moment the match starts.
	 */
	public static BlockPos findFloorCenter(ServerLevel level, ServerPlayer player) {
		BlockPos.MutableBlockPos cursor = player.blockPosition().mutable();
		for (int i = 0; i <= 8; i++) {
			BlockState state = level.getBlockState(cursor);
			if (state.isSolid()) {
				return cursor.immutable();
			}
			cursor.move(0, -1, 0);
		}
		return player.blockPosition().below();
	}

	/** Starts a match with the default settings from {@link GamesConfig}. */
	public static boolean startGame(ServerLevel level, ServerPlayer player, BlockPos floorCenter) {
		return startGame(level, player, floorCenter, MatchSettings.defaults());
	}

	/**
	 * Builds the arena centered on {@code floorCenter}, spawns the NPC tributes on the
	 * platform ring, teleports the player to platform 0 in survival mode (or above the
	 * Cornucopia as a spectator camera) and starts the countdown.
	 *
	 * @param floorCenter block position of the center top ground block of the arena
	 * @param settings    match options chosen in the setup screen
	 * @return true if the match started; false if rejected (message already sent to the player)
	 */
	public static boolean startGame(ServerLevel level, ServerPlayer player, BlockPos floorCenter, MatchSettings settings) {
		if (level.dimension() != Level.OVERWORLD) {
			player.displayClientMessage(Component.literal("The Hunger Games arena can only be built in the Overworld.")
					.withStyle(ChatFormatting.RED), false);
			return false;
		}
		MinecraftServer server = level.getServer();
		GamesSavedData data = GamesSavedData.get(server.overworld());
		if (data.isActive()) {
			player.displayClientMessage(Component.literal("The Games are already running. Use /hungergames stop to end them first.")
					.withStyle(ChatFormatting.RED), false);
			return false;
		}
		if (floorCenter.getY() - GamesConfig.BASE_DEPTH < level.getMinBuildHeight()
				|| floorCenter.getY() + GamesConfig.CLEAR_HEIGHT >= level.getMaxBuildHeight()) {
			player.displayClientMessage(Component.literal("There is not enough vertical room to build the arena here.")
					.withStyle(ChatFormatting.RED), false);
			return false;
		}

		BlockPos center = floorCenter.immutable();
		// A new match cancels any victory show that is still running from the last one.
		VictoryCelebration.stop();
		// 1. Build terrain, plaza, platforms and the Cornucopia. Chest positions are returned stocked.
		List<BlockPos> chestPositions = ArenaBuilder.build(level, center, level.getRandom(), settings);

		// 2. Spawn the NPC tributes. Play mode leaves platform 0 for the player; spectator mode fills it with an AI.
		List<UUID> tributeIds = new ArrayList<>();
		for (int index = 0; index < settings.tributeCount(); index++) {
			int platform = settings.spectator() ? index : index + 1;
			Vec3 standPos = ArenaLayout.platformStandPos(settings, center, platform);
			float yaw = ArenaLayout.platformYawTowardCenter(settings, platform);
			TributeEntity tribute = new TributeEntity(ModEntities.TRIBUTE, level);
			tribute.moveTo(standPos.x, standPos.y, standPos.z, yaw, 0.0F);
			tribute.initializeTribute(index + 1, settings.hungerGamesNames(), standPos, yaw);
			if (level.addFreshEntity(tribute)) {
				tributeIds.add(tribute.getUUID());
			}
		}
		if (tributeIds.size() != settings.tributeCount()) {
			HungerGamesMod.LOGGER.warn("Spawned {} tributes instead of {}", tributeIds.size(), settings.tributeCount());
		}
		for (TributeEntity leftover : loadedTributes(level)) {
			if (leftover.isAlive() && !tributeIds.contains(leftover.getUUID())) {
				leftover.discard();
			}
		}

		// 3. Persist the match before anything else can tick.
		long countdownEndTick = level.getGameTime() + settings.countdownSeconds() * 20L;
		Vec3 playerStand = ArenaLayout.platformStandPos(settings, center, 0);
		float playerYaw = ArenaLayout.platformYawTowardCenter(settings, 0);
		data.begin(player.getUUID(), center, countdownEndTick, tributeIds, chestPositions);
		resetContextCache();
		data.setArenaRadius(settings.arenaRadius());
		data.setRoamRadius(settings.roamRadius());
		data.setPlayerLock(playerStand);
		data.setSpectatorMode(settings.spectator());

		String tributeText = settings.tributeCount() == 1 ? "1 tribute stands" : settings.tributeCount() + " tributes stand";
		if (settings.spectator()) {
			// 4. Spectator mode: the player is a camera above the Cornucopia, not a tribute.
			GameType previous = player.gameMode.getGameModeForPlayer();
			data.setPreviousGameType(previous == GameType.SPECTATOR ? GameType.SURVIVAL : previous);
			resetSpectatorCamera(player);
			player.setGameMode(GameType.SPECTATOR);
			player.teleportTo(level, center.getX() + 0.5D, center.getY() + GamesConfig.SPECTATOR_HEIGHT,
					center.getZ() + 0.5D, 0.0F, 35.0F);
			player.setDeltaMovement(Vec3.ZERO);
			player.hurtMarked = true;
			player.resetFallDistance();
			player.setSprinting(false);

			player.displayClientMessage(Component.literal("Spectator mode! The arena is ready! " + tributeText
					+ ". You are above the Cornucopia.").withStyle(ChatFormatting.GOLD), false);
			player.displayClientMessage(Component.literal("Watch the Games play out. You return to normal when the Games end, or use /hungergames stop to end them early.")
					.withStyle(ChatFormatting.DARK_GRAY), false);
			player.displayClientMessage(Component.literal("Press G for the tribute list, or [ and ] to switch tribute.")
					.withStyle(ChatFormatting.GRAY), false);
			sendSpectatorRoster(level, player, data);
		} else {
			// 4. Put the player on platform 0 in survival mode, facing the Cornucopia.
			data.setPreviousGameType(GameType.SURVIVAL);
			player.setGameMode(GameType.SURVIVAL);
			player.teleportTo(level, playerStand.x, playerStand.y, playerStand.z, playerYaw, 0.0F);
			player.setDeltaMovement(Vec3.ZERO);
			player.hurtMarked = true;
			player.resetFallDistance();
			player.setSprinting(false);

			player.displayClientMessage(Component.literal("The arena is ready! " + tributeText + " against you. Loot the Cornucopia when the countdown hits 0!")
					.withStyle(ChatFormatting.GOLD), false);
			player.displayClientMessage(Component.literal("Tip: use /hungergames stop if you need to end the match early.")
					.withStyle(ChatFormatting.DARK_GRAY), false);
		}
		TributeHooks.fireGamesStarted(server, center);
		return true;
	}

	// ======================================================================================
	// Tick loop
	// ======================================================================================

	/** Called at the end of every server tick. Cheap no-op when no match is active. */
	public static void tickServer(MinecraftServer server) {
		// The victory jingle and fireworks run after the match has ended, so tick them first.
		VictoryCelebration.tick(server);
		ServerLevel overworld = server.overworld();
		// Tick open looting chests once per server tick instead of once per tribute.
		TributeChests.tick(overworld);
		GamesSavedData data = GamesSavedData.get(overworld);
		if (!data.isActive()) {
			return;
		}
		ServerPlayer player = resolvePlayer(server, data);
		long now = overworld.getGameTime();
		if (data.isSpectatorMode() && player != null && now % 10L == 0L) {
			sendSpectatorRoster(overworld, player, data);
		}

		if (data.getPhase() == GamesPhase.COUNTDOWN) {
			long remainingTicks = data.getCountdownEndTick() - now;
			if (remainingTicks <= 0L) {
				startHunting(server, overworld, player, data);
				return;
			}
			if (player != null) {
				if (!data.isSpectatorMode()) {
					freezePlayerDuringCountdown(overworld, player, data);
				}
				int seconds = (int) Math.ceil(remainingTicks / 20.0D);
				if (seconds != data.getLastCountdownSecond()) {
					data.setLastCountdownSecond(seconds);
					showCountdown(server, overworld, player, data, seconds);
				}
			}
		} else if (data.getPhase() == GamesPhase.RUNNING) {
			tickRunning(server, overworld, player, data);
		}
	}

	/**
	 * Holds the player on their starting platform while the countdown runs. The player can still
	 * look around, but any movement, jump or knockback is undone on the same server tick.
	 */
	private static void freezePlayerDuringCountdown(ServerLevel level, ServerPlayer player, GamesSavedData data) {
		if (!player.isAlive()) {
			return;
		}
		if (!data.hasPlayerLock()) {
			// Old saves from before the lock existed: hold the player where they are now.
			data.setPlayerLock(player.position());
		}
		Vec3 lock = data.getPlayerLockPos();
		double dx = player.getX() - lock.x;
		double dy = player.getY() - lock.y;
		double dz = player.getZ() - lock.z;
		boolean offPlatform = dx * dx + dy * dy + dz * dz > 0.0025D;
		if (player.getDeltaMovement().lengthSqr() > 1.0E-4D) {
			player.setDeltaMovement(Vec3.ZERO);
			player.hurtMarked = true;
		}
		if (offPlatform) {
			player.teleportTo(level, lock.x, lock.y, lock.z, player.getYRot(), player.getXRot());
			player.setDeltaMovement(Vec3.ZERO);
			player.resetFallDistance();
		}
		if (player.isPassenger()) {
			player.stopRiding();
		}
	}

	private static void showCountdown(MinecraftServer server, ServerLevel level, ServerPlayer player, GamesSavedData data, int seconds) {
		player.connection.send(new ClientboundSetTitlesAnimationPacket(2, 15, 3));
		player.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal("Get ready...").withStyle(ChatFormatting.WHITE)));
		player.connection.send(new ClientboundSetTitleTextPacket(Component.literal(String.valueOf(seconds)).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
		player.displayClientMessage(Component.literal("The Games begin in " + seconds + "...").withStyle(ChatFormatting.YELLOW), true);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.PLAYERS, 1.0F, 1.0F);
		TributeHooks.fireCountdownSecond(server, seconds);
	}

	private static void startHunting(MinecraftServer server, ServerLevel overworld, @Nullable ServerPlayer player, GamesSavedData data) {
		data.setPhase(GamesPhase.RUNNING);
		data.setLastCountdownSecond(Integer.MIN_VALUE);
		data.setActionBarTicker(0);
		if (player != null) {
			boolean spectator = data.isSpectatorMode();
			player.connection.send(new ClientboundSetTitlesAnimationPacket(1, 35, 8));
			player.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(
					spectator ? "Watch the Games play out!" : "GO! Loot the Cornucopia!").withStyle(ChatFormatting.GOLD)));
			player.connection.send(new ClientboundSetTitleTextPacket(Component.literal(spectator ? "GO!" : "0")
					.withStyle(ChatFormatting.RED, ChatFormatting.BOLD)));
			player.displayClientMessage(Component.literal(spectator ? "The Games have begun!" : "GO! Loot the Cornucopia and fight!")
					.withStyle(ChatFormatting.GOLD), true);
		}
		BlockPos center = data.getCenter();
		overworld.playSound(null, center.getX() + 0.5D, center.getY() + 3.0D, center.getZ() + 0.5D,
				SoundEvents.BELL_BLOCK, SoundSource.NEUTRAL, 8.0F, 0.7F);
		for (TributeEntity tribute : matchTributes(overworld, data.getTributeIds())) {
			if (tribute.isAlive()) {
				tribute.beginHunting();
			}
		}
		TributeHooks.fireHuntingStarted(server, center);
		data.setDirty();
	}

	private static void tickRunning(MinecraftServer server, ServerLevel overworld, @Nullable ServerPlayer player, GamesSavedData data) {
		int aliveTributes = data.aliveTributeCount();
		boolean spectator = data.isSpectatorMode();

		if (spectator) {
			// No player fights in spectator mode: one tribute left is the winner, none is a draw.
			if (aliveTributes <= 1) {
				finishGame(server, overworld, data, player, false);
				return;
			}
		} else {
			// All tributes are dead: the player wins if they are still alive.
			if (aliveTributes <= 0) {
				finishGame(server, overworld, data, player, player == null || player.isAlive());
				return;
			}
			// The starting player died while tributes remain: defeat.
			if (player != null && !player.isAlive()) {
				finishGame(server, overworld, data, player, false);
				return;
			}
		}

		// Periodic maintenance: release any tribute that loaded late and still waits in COUNTDOWN.
		if (data.getActionBarTicker() % 20 == 0) {
			for (TributeEntity tribute : matchTributes(overworld, data.getTributeIds())) {
				if (tribute.getTributeState() == TributeState.COUNTDOWN) {
					tribute.beginHunting();
				}
			}
		}

		// Locator flares: while 5 to 8 tributes remain, every living tribute shoots a red flare.
		tickFlares(overworld, data, aliveTributes);

		if (player != null && data.getActionBarTicker() % 20 == 0) {
			if (spectator) {
				Entity camera = player.getCamera();
				String watched = camera instanceof TributeEntity tribute && tribute.isAlive()
						? "Spectating: " + tribute.getDisplayName().getString()
						: "Spectating (free camera)";
				player.displayClientMessage(Component.literal(watched + "  |  Tributes left: " + aliveTributes)
						.withStyle(ChatFormatting.YELLOW), true);
			} else {
				int totalAlive = aliveTributes + 1; // the player is alive here
				player.displayClientMessage(Component.literal("Alive: " + totalAlive + "  |  Tributes left: " + aliveTributes)
						.withStyle(ChatFormatting.YELLOW), true);
			}
		}
		data.incrementActionBarTicker();
	}

	/**
	 * Launches a red flare from each living tribute when 8 tributes remain and then every
	 * 2 minutes while 5 to 8 tributes remain. Leaves the timer idle outside that range.
	 */
	private static void tickFlares(ServerLevel overworld, GamesSavedData data, int aliveTributes) {
		if (!EndgameFlares.shouldLaunch(aliveTributes)) {
			data.setNextFlareTick(0L);
			return;
		}
		long now = overworld.getGameTime();
		long next = data.getNextFlareTick();
		if (!EndgameFlares.isFlareDue(now, next)) {
			return;
		}
		launchFlares(overworld, data);
		data.setNextFlareTick(EndgameFlares.nextFlareTick(now));
	}

	private static void launchFlares(ServerLevel overworld, GamesSavedData data) {
		for (TributeEntity tribute : matchTributes(overworld, data.getTributeIds())) {
			if (!data.isTributeDead(tribute.getUUID()) && tribute.isAlive()) {
				EndgameFlares.launchFrom(overworld, tribute);
			}
		}
	}

	// ======================================================================================
	// Spectator camera controls
	// ======================================================================================

	/** Handles Previous, Next, Free and direct tribute picks from the spectator UI. */
	public static void handleSpectatorControl(ServerPlayer player, int action, int entityId) {
		ServerLevel overworld = player.server.overworld();
		GamesSavedData data = GamesSavedData.get(overworld);
		if (!data.isActive() || !data.isSpectatorMode() || !player.isSpectator()
				|| !player.getUUID().equals(data.getPlayerId())) {
			return;
		}
		List<TributeEntity> alive = aliveMatchTributes(overworld, data);
		if (alive.isEmpty()) {
			resetSpectatorCamera(player);
			sendSpectatorRoster(overworld, player, data);
			return;
		}
		Entity camera = player.getCamera();
		int currentIndex = -1;
		for (int i = 0; i < alive.size(); i++) {
			if (alive.get(i) == camera) {
				currentIndex = i;
				break;
			}
		}
		if (action == SpectatorControlC2SPayload.ACTION_FREE) {
			resetSpectatorCamera(player);
			player.displayClientMessage(Component.literal("Free camera  |  Press G for the tribute list")
					.withStyle(ChatFormatting.YELLOW), true);
			sendSpectatorRoster(overworld, player, data);
			return;
		}
		int targetIndex;
		if (action == SpectatorControlC2SPayload.ACTION_SELECT) {
			targetIndex = -1;
			for (int i = 0; i < alive.size(); i++) {
				if (alive.get(i).getId() == entityId) {
					targetIndex = i;
					break;
				}
			}
		} else if (action == SpectatorControlC2SPayload.ACTION_NEXT) {
			targetIndex = currentIndex < 0 ? 0 : (currentIndex + 1) % alive.size();
		} else if (action == SpectatorControlC2SPayload.ACTION_PREVIOUS) {
			targetIndex = currentIndex < 0 ? alive.size() - 1 : (currentIndex - 1 + alive.size()) % alive.size();
		} else {
			return;
		}
		if (targetIndex < 0 || targetIndex >= alive.size()) {
			sendSpectatorRoster(overworld, player, data);
			return;
		}
		TributeEntity target = alive.get(targetIndex);
		player.setCamera(target);
		player.displayClientMessage(Component.literal("Spectating: " + target.getDisplayName().getString()
				+ "  (" + (targetIndex + 1) + "/" + alive.size() + ")").withStyle(ChatFormatting.GOLD), true);
		sendSpectatorRoster(overworld, player, data);
	}

	/** Sends the living tribute list and the current camera target to the spectator client. */
	private static void sendSpectatorRoster(ServerLevel overworld, ServerPlayer player, GamesSavedData data) {
		List<TributeEntity> alive = aliveMatchTributes(overworld, data);
		List<SpectatorRosterS2CPayload.Entry> entries = new ArrayList<>(alive.size());
		Entity camera = player.getCamera();
		int currentId = 0;
		boolean cameraAlive = false;
		for (TributeEntity tribute : alive) {
			entries.add(new SpectatorRosterS2CPayload.Entry(tribute.getId(), tribute.getDisplayName().getString()));
			if (camera == tribute) {
				currentId = tribute.getId();
				cameraAlive = true;
			}
		}
		if (camera != player && !cameraAlive) {
			player.setCamera(player);
		}
		ServerPlayNetworking.send(player, new SpectatorRosterS2CPayload(true, currentId, entries));
	}

	private static void sendSpectatorRosterInactive(ServerPlayer player) {
		ServerPlayNetworking.send(player, new SpectatorRosterS2CPayload(false, 0, List.of()));
	}

	/** Living match tributes in platform order, loaded in the Overworld. */
	private static List<TributeEntity> aliveMatchTributes(ServerLevel overworld, GamesSavedData data) {
		List<UUID> ids = data.getTributeIds();
		List<TributeEntity> alive = new ArrayList<>(ids.size());
		for (UUID id : ids) {
			TributeEntity tribute = loadedMatchTribute(overworld, id);
			if (tribute != null && tribute.isAlive() && !data.isTributeDead(id)) {
				alive.add(tribute);
			}
		}
		return alive;
	}

	private static void resetSpectatorCamera(ServerPlayer player) {
		if (player.getCamera() != player) {
			player.setCamera(player);
		}
	}

	// ======================================================================================
	// Ending a match
	// ======================================================================================

	private static void finishGame(MinecraftServer server, ServerLevel overworld, GamesSavedData data, @Nullable ServerPlayer player, boolean victory) {
		resetContextCache();
		boolean spectator = data.isSpectatorMode();
		int survivors = data.aliveTributeCount();
		String winnerName = spectator ? lastSurvivorName(overworld, data) : null;
		GameType restoredMode = restoreSpectatorPlayer(overworld, data, player);
		if (spectator && player != null) {
			sendSpectatorRosterInactive(player);
		}
		discardRemainingTributes(overworld, data);

		if (spectator) {
			if (player != null) {
				player.connection.send(new ClientboundSetTitlesAnimationPacket(6, 60, 12));
				String subtitle = winnerName != null
						? winnerName + " wins the Hunger Games!"
						: "The Games have ended.";
				player.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(subtitle).withStyle(ChatFormatting.GOLD)));
				player.connection.send(new ClientboundSetTitleTextPacket(Component.literal("GAMES OVER").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
				String message = winnerName != null
						? "The Games are over! " + winnerName + " won."
						: "The Games are over!";
				if (restoredMode != null) {
					message += " You are back in " + gameModeName(restoredMode) + " mode.";
				}
				player.displayClientMessage(Component.literal(message).withStyle(ChatFormatting.GOLD), false);
			}
		} else if (player != null) {
			if (victory) {
				player.connection.send(new ClientboundSetTitlesAnimationPacket(6, 60, 12));
				player.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal("You are the last tribute standing!").withStyle(ChatFormatting.GREEN)));
				player.connection.send(new ClientboundSetTitleTextPacket(Component.literal("VICTORY").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
				player.displayClientMessage(Component.literal("VICTORY! You are the last tribute standing!").withStyle(ChatFormatting.GOLD), false);
			} else {
				player.connection.send(new ClientboundSetTitlesAnimationPacket(6, 50, 10));
				player.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal("The Games go on without you.").withStyle(ChatFormatting.GRAY)));
				player.connection.send(new ClientboundSetTitleTextPacket(Component.literal("DEFEATED").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)));
				player.displayClientMessage(Component.literal("You fell in the arena. " + survivors + " tribute" + (survivors == 1 ? "" : "s") + " survived.")
						.withStyle(ChatFormatting.RED), false);
			}
		}

		if (!spectator && victory && player != null) {
			// Jingle and fireworks start shortly after this, once the last death cannon is done.
			VictoryCelebration.start(overworld, player);
		} else {
			VictoryCelebration.stop();
		}
		BlockPos center = data.getCenter();
		overworld.playSound(null, center.getX() + 0.5D, center.getY() + 3.0D, center.getZ() + 0.5D,
				!spectator && victory ? SoundEvents.PLAYER_LEVELUP : SoundEvents.BELL_BLOCK, SoundSource.NEUTRAL, 6.0F, 1.0F);
		data.clear();
		TributeHooks.fireGamesEnded(server, victory);
	}

	/** Admin/command escape hatch: ends the running match without a winner. */
	public static boolean stopGame(MinecraftServer server) {
		ServerLevel overworld = server.overworld();
		GamesSavedData data = GamesSavedData.get(overworld);
		if (!data.isActive()) {
			return false;
		}
		boolean spectator = data.isSpectatorMode();
		ServerPlayer player = resolvePlayer(server, data);
		if (player != null) {
			resetSpectatorCamera(player);
		}
		discardRemainingTributes(overworld, data);
		GameType restoredMode = restoreSpectatorPlayer(overworld, data, player);
		if (spectator && player != null) {
			sendSpectatorRosterInactive(player);
		}
		if (player != null) {
			player.connection.send(new ClientboundSetTitlesAnimationPacket(4, 40, 8));
			player.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal("Stopped by command.").withStyle(ChatFormatting.GRAY)));
			player.connection.send(new ClientboundSetTitleTextPacket(Component.literal("GAMES OVER").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)));
			String message = "The Hunger Games were stopped.";
			if (restoredMode != null) {
				message += " You are back in " + gameModeName(restoredMode) + " mode.";
			}
			player.displayClientMessage(Component.literal(message).withStyle(ChatFormatting.YELLOW), false);
		}
		VictoryCelebration.stop();
		data.clear();
		TributeHooks.fireGamesEnded(server, false);
		return true;
	}

	/**
	 * Puts a spectator back into the game mode they had before the match and moves them from
	 * the camera position to the unused player platform. Returns the restored mode, or null
	 * if the match was not in spectator mode or the player is offline.
	 */
	@Nullable
	private static GameType restoreSpectatorPlayer(ServerLevel overworld, GamesSavedData data, @Nullable ServerPlayer player) {
		if (!data.isSpectatorMode() || player == null) {
			return null;
		}
		GameType restore = data.getPreviousGameType();
		if (restore == GameType.SPECTATOR) {
			restore = GameType.SURVIVAL;
		}
		resetSpectatorCamera(player);
		player.setGameMode(restore);
		if (data.hasPlayerLock()) {
			Vec3 pos = data.getPlayerLockPos();
			BlockPos center = data.getCenter();
			double dx = center.getX() + 0.5D - pos.x;
			double dz = center.getZ() + 0.5D - pos.z;
			float yaw = dx == 0.0D && dz == 0.0D
					? player.getYRot()
					: (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0D);
			player.teleportTo(overworld, pos.x, pos.y, pos.z, yaw, 0.0F);
			player.setDeltaMovement(Vec3.ZERO);
			player.resetFallDistance();
			player.hurtMarked = true;
		}
		return restore;
	}

	private static String gameModeName(GameType type) {
		return switch (type) {
			case CREATIVE -> "creative";
			case ADVENTURE -> "adventure";
			case SPECTATOR -> "spectator";
			default -> "survival";
		};
	}

	@Nullable
	private static String lastSurvivorName(ServerLevel overworld, GamesSavedData data) {
		for (TributeEntity tribute : matchTributes(overworld, data.getTributeIds())) {
			if (!data.isTributeDead(tribute.getUUID()) && tribute.isAlive()) {
				return tribute.getDisplayName().getString();
			}
		}
		return null;
	}

	private static void discardRemainingTributes(ServerLevel overworld, GamesSavedData data) {
		for (TributeEntity tribute : matchTributes(overworld, data.getTributeIds())) {
			if (tribute.isAlive()) {
				tribute.discard();
			}
		}
	}

	// ======================================================================================
	// Elimination reporting
	// ======================================================================================

	private static void handleTributeDied(TributeEntity tribute, DamageSource source) {
		MinecraftServer server = tribute.getServer();
		if (server == null) {
			return;
		}
		GamesSavedData data = GamesSavedData.get(server.overworld());
		if (!data.isActive() || !data.getTributeIds().contains(tribute.getUUID())) {
			return;
		}
		if (!data.markTributeDead(tribute.getUUID())) {
			return;
		}
		ServerPlayer player = resolvePlayer(server, data);
		if (player == null) {
			return;
		}
		int alive = data.aliveTributeCount();
		MutableComponent message = Component.literal("[!] ").withStyle(ChatFormatting.DARK_RED)
				.append(tribute.getDisplayName().copy())
				.append(Component.literal(" was eliminated").withStyle(ChatFormatting.GRAY));
		Entity killerEntity = source.getEntity();
		if (killerEntity instanceof LivingEntity killer && killer != tribute) {
			message.append(Component.literal(" by ").withStyle(ChatFormatting.GRAY))
					.append(killer.getDisplayName().copy().withStyle(ChatFormatting.WHITE));
		}
		message.append(Component.literal(". " + alive + " tribute" + (alive == 1 ? "" : "s") + " left.").withStyle(ChatFormatting.GRAY));
		player.displayClientMessage(message, false);
		if (data.isSpectatorMode()) {
			if (player.getCamera() == tribute) {
				resetSpectatorCamera(player);
			}
			sendSpectatorRoster(server.overworld(), player, data);
		}
	}

	// ======================================================================================
	// Helpers used by entities and commands
	// ======================================================================================

	// One shared, immutable context per server tick. Without this each tribute rebuilt the
	// record and copied the chest list and tribute id list on every tick.
	private static long contextCacheTick = Long.MIN_VALUE;
	private static GamesSavedData contextCacheData;
	private static TributeContext contextCache;
	private static List<UUID> contextCacheTributeIds = List.of();

	/**
	 * Returns the current match context for a tribute, or null when the tribute is not part of
	 * an active match. Called by {@link TributeEntity#tick()} on the server.
	 */
	@Nullable
	public static TributeContext getContextFor(MinecraftServer server, UUID tributeId) {
		ServerLevel overworld = server.overworld();
		GamesSavedData data = GamesSavedData.get(overworld);
		if (!data.isActive()) {
			return null;
		}
		long now = overworld.getGameTime();
		if (contextCache == null || contextCacheData != data || contextCacheTick != now) {
			contextCacheData = data;
			contextCacheTick = now;
			contextCacheTributeIds = data.getTributeIds();
			List<LivingEntity> activeCombatants = new ArrayList<>(aliveMatchTributes(overworld, data));
			if (!data.isSpectatorMode()) {
				ServerPlayer player = resolvePlayer(server, data);
				if (player != null && player.isAlive()) {
					activeCombatants.add(player);
				}
			}
			contextCache = new TributeContext(data.getCenter(), data.getChestPositions(), data.getArenaRadius(),
					data.getRoamRadius(), dev.hungergames.arena.ArenaDomeData.get(overworld).getCenterStyle(),
					activeCombatants);
		}
		if (data.isTributeDead(tributeId) || !contextCacheTributeIds.contains(tributeId)) {
			return null;
		}
		return contextCache;
	}

	private static void resetContextCache() {
		contextCacheTick = Long.MIN_VALUE;
		contextCacheData = null;
		contextCache = null;
		contextCacheTributeIds = List.of();
	}

	public static boolean isHuntingPhase(MinecraftServer server) {
		GamesSavedData data = GamesSavedData.get(server.overworld());
		return data.isActive() && data.getPhase() == GamesPhase.RUNNING;
	}

	public static boolean hasActiveGame(MinecraftServer server) {
		return GamesSavedData.get(server.overworld()).isActive();
	}

	@Nullable
	private static ServerPlayer resolvePlayer(MinecraftServer server, GamesSavedData data) {
		UUID playerId = data.getPlayerId();
		return playerId == null ? null : server.getPlayerList().getPlayer(playerId);
	}

	@Nullable
	private static TributeEntity loadedMatchTribute(ServerLevel level, UUID id) {
		return level.getEntity(id) instanceof TributeEntity tribute ? tribute : null;
	}

	/** Loaded match tributes in roster order, looked up by id instead of scanning every entity. */
	private static List<TributeEntity> matchTributes(ServerLevel level, List<UUID> ids) {
		List<TributeEntity> result = new ArrayList<>(ids.size());
		for (UUID id : ids) {
			TributeEntity tribute = loadedMatchTribute(level, id);
			if (tribute != null) {
				result.add(tribute);
			}
		}
		return result;
	}

	private static List<TributeEntity> loadedTributes(ServerLevel level) {
		List<TributeEntity> result = new ArrayList<>();
		for (Entity entity : level.getAllEntities()) {
			if (entity instanceof TributeEntity tribute) {
				result.add(tribute);
			}
		}
		return result;
	}

}
