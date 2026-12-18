package dev.hungergames.game;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks that the player's countdown lock position is stored, saved, cleared and loaded. */
class CountdownLockTest {
	@Test
	void playerLockIsSavedAndCleared() {
		GamesSavedData data = new GamesSavedData();
		UUID playerId = UUID.randomUUID();
		Vec3 platform = new Vec3(12.5D, 65.0D, -4.5D);

		data.begin(playerId, new BlockPos(0, 64, 0), 1234L, List.of(), List.of());
		assertFalse(data.hasPlayerLock(), "a new match has no lock until the platform is known");

		data.setPlayerLock(platform);
		assertTrue(data.hasPlayerLock());
		assertEquals(platform, data.getPlayerLockPos());

		CompoundTag saved = data.save(new CompoundTag(), null);
		GamesSavedData loaded = GamesSavedData.load(saved, null);
		assertTrue(loaded.hasPlayerLock(), "the lock must survive a world save and reload");
		assertEquals(platform.x, loaded.getPlayerLockPos().x, 1.0E-9D);
		assertEquals(platform.y, loaded.getPlayerLockPos().y, 1.0E-9D);
		assertEquals(platform.z, loaded.getPlayerLockPos().z, 1.0E-9D);
		assertEquals(GamesPhase.COUNTDOWN, loaded.getPhase());

		loaded.clear();
		assertFalse(loaded.hasPlayerLock(), "ending or clearing a match releases the lock");
		assertEquals(Vec3.ZERO, loaded.getPlayerLockPos());
	}
}
