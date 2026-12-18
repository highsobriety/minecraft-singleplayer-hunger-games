package dev.hungergames.game;

import dev.hungergames.TestSupport;
import dev.hungergames.config.GamesConfig;
import dev.hungergames.net.StartGamesC2SPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.GameType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks the spectator match option, its network settings and its saved state. */
class SpectatorModeTest {
	@BeforeAll
	static void bootstrap() {
		TestSupport.ensureBootstrapped();
	}

	@Test
	void matchSettingsAndPayloadKeepSpectatorMode() {
		MatchSettings defaults = MatchSettings.defaults();
		assertFalse(defaults.spectator(), "a default match is in play mode");
		assertTrue(defaults.structures());

		MatchSettings spectator = new MatchSettings(50, 10, 5, 8, false, true);
		assertTrue(spectator.spectator());
		assertFalse(spectator.structures());
		assertEquals(5, spectator.platformCount(), "spectator mode fills every platform with an AI");

		// Spectator mode allows 24 NPCs because an AI takes the player's spot; play mode stays at 23 plus the player.
		MatchSettings fullSpectator = new MatchSettings(50, 10, 24, 8, true, true);
		assertEquals(24, fullSpectator.tributeCount(), "spectator mode allows a full 24-tribute match");
		assertEquals(24, fullSpectator.platformCount(), "a 24-tribute spectator match uses 24 platforms");
		assertEquals(24, new StartGamesC2SPayload(50, 10, 24, 8, true, true).toSettings().tributeCount());
		assertEquals(23, new MatchSettings(50, 10, 24, 8, true, false).tributeCount(),
				"play mode keeps the player's spot, so 23 NPCs is the limit");
		assertEquals(24, new StartGamesC2SPayload(50, 10, 24, 8, true, false).toSettings().platformCount(),
				"play mode still builds the player's platform plus 23 tribute platforms");
		MatchSettings smallSpectator = new MatchSettings(50, 10, 10, 8, true, true);
		assertEquals(10, smallSpectator.tributeCount(), "spectator mode can still use a lower tribute count");
		assertEquals(10, smallSpectator.platformCount(), "10 tributes need 10 platforms in spectator mode");

		assertFalse(new MatchSettings(50, 10, 5, 8, false).spectator(), "older five-argument callers stay in play mode");
		assertFalse(new MatchSettings(50, 10, 5, 8).spectator(), "older four-argument callers stay in play mode");

		assertTrue(new StartGamesC2SPayload(50, 10, 5, 8, true, true).toSettings().spectator());
		assertFalse(new StartGamesC2SPayload(50, 10, 5, 8, true, false).toSettings().spectator());

		// Tribute name presets: default names and the 74th Hunger Games names.
		assertFalse(defaults.hungerGamesNames(), "a default match uses the default tribute names");
		assertFalse(new MatchSettings(50, 10, 5, 8, true, false).hungerGamesNames());
		assertTrue(new StartGamesC2SPayload(50, 10, 5, 8, true, false, true).toSettings().hungerGamesNames());
		assertFalse(new StartGamesC2SPayload(50, 10, 5, 8, true, false).toSettings().hungerGamesNames());
		assertEquals(GamesConfig.TRIBUTE_NAMES.length, GamesConfig.HUNGER_GAMES_TRIBUTE_NAMES.length);
		assertEquals(GamesConfig.TRIBUTE_SKIN_COUNT, GamesConfig.TRIBUTE_NAMES.length,
				"every skin needs a default name");
		assertEquals(GamesConfig.TRIBUTE_SKIN_COUNT, GamesConfig.HUNGER_GAMES_TRIBUTE_NAMES.length,
				"every skin needs a Hunger Games name");
		assertEquals(23, GamesConfig.GAME_TRIBUTE_COUNT, "play mode keeps 23 NPC tributes plus the player");
		assertEquals(24, GamesConfig.SPECTATOR_TRIBUTE_COUNT, "spectator mode allows 24 NPC tributes");
		assertEquals(GamesConfig.TRIBUTE_NAMES.length, new HashSet<>(Arrays.asList(GamesConfig.TRIBUTE_NAMES)).size(),
				"default tribute names must be unique");
		assertEquals(GamesConfig.HUNGER_GAMES_TRIBUTE_NAMES.length,
				new HashSet<>(Arrays.asList(GamesConfig.HUNGER_GAMES_TRIBUTE_NAMES)).size(),
				"74th Hunger Games tribute names must be unique");
		assertEquals("Astra", GamesConfig.nameForTribute(0));
		assertEquals("Katniss Everdeen", GamesConfig.nameForTribute(0, true));
		assertEquals("Peeta Mellark", GamesConfig.nameForTribute(1, true));
		assertEquals("Astra", GamesConfig.nameForTribute(0, false));
		assertFalse(GamesConfig.nameForTribute(0).equals(GamesConfig.nameForTribute(0, true)),
				"the two name presets must give different names");
	}

	@Test
	void spectatorStateAndPreviousGameTypeSurviveSaveAndClear() {
		GamesSavedData data = new GamesSavedData();
		UUID playerId = UUID.randomUUID();
		data.begin(playerId, new BlockPos(1, 64, 2), 100L, List.of(), List.of());
		assertFalse(data.isSpectatorMode(), "a new match starts in play mode");
		assertEquals(GameType.SURVIVAL, data.getPreviousGameType());

		data.setSpectatorMode(true);
		data.setPlayerLock(new net.minecraft.world.phys.Vec3(5.5D, 66.0D, 3.5D));
		data.setPreviousGameType(GameType.CREATIVE);
		CompoundTag saved = data.save(new CompoundTag(), null);
		GamesSavedData loaded = GamesSavedData.load(saved, null);
		assertTrue(loaded.isSpectatorMode(), "spectator mode must survive a world save and reload");
		assertEquals(GameType.CREATIVE, loaded.getPreviousGameType(), "the mode to restore must survive a reload");
		assertTrue(loaded.hasPlayerLock(), "the return platform must survive a reload");

		loaded.clear();
		assertFalse(loaded.isSpectatorMode(), "clearing a match resets spectator mode");
		assertEquals(GameType.SURVIVAL, loaded.getPreviousGameType());
	}

	@Test
	void spectatorCannotBeStoredAsTheRestoreMode() {
		GamesSavedData data = new GamesSavedData();
		data.setPreviousGameType(GameType.SPECTATOR);
		assertEquals(GameType.SURVIVAL, data.getPreviousGameType(),
				"a player who started as a spectator returns to normal survival mode");
		data.setPreviousGameType(null);
		assertEquals(GameType.SURVIVAL, data.getPreviousGameType());
	}
}
