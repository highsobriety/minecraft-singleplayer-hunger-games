package dev.hungergames.game;

import dev.hungergames.TestSupport;
import dev.hungergames.config.GamesConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks the endgame red flare rules, red firework data and saved timer. */
class EndgameFlaresTest {
	@BeforeAll
	static void bootstrap() {
		TestSupport.ensureBootstrapped();
	}

	@Test
	void flaresOnlyRunWithFiveToEightTributesLeft() {
		assertTrue(EndgameFlares.shouldLaunch(5));
		assertTrue(EndgameFlares.shouldLaunch(6));
		assertTrue(EndgameFlares.shouldLaunch(7));
		assertTrue(EndgameFlares.shouldLaunch(8));
		assertFalse(EndgameFlares.shouldLaunch(0));
		assertFalse(EndgameFlares.shouldLaunch(4));
		assertFalse(EndgameFlares.shouldLaunch(9));
		assertFalse(EndgameFlares.shouldLaunch(23));
	}

	@Test
	void flaresFireEveryTwoMinutes() {
		assertEquals(2400, GamesConfig.FLARE_INTERVAL_TICKS, "20 ticks * 60 seconds * 2 minutes");
		long now = 1000L;
		assertTrue(EndgameFlares.isFlareDue(now, 0L), "the first endgame flare launches at once");
		assertTrue(EndgameFlares.isFlareDue(now, now));
		assertFalse(EndgameFlares.isFlareDue(now, now + 1L));
		long next = EndgameFlares.nextFlareTick(now);
		assertEquals(now + 2400L, next);
		assertFalse(EndgameFlares.isFlareDue(next - 1L, next));
		assertTrue(EndgameFlares.isFlareDue(next, next));
	}

	@Test
	void flareIsARedHighFlyingFirework() {
		ItemStack stack = EndgameFlares.createRedFlare();
		assertTrue(stack.is(Items.FIREWORK_ROCKET));
		Fireworks fireworks = stack.get(DataComponents.FIREWORKS);
		assertNotNull(fireworks);
		assertEquals(GamesConfig.FLARE_FLIGHT_DURATION, fireworks.flightDuration());
		assertTrue(fireworks.flightDuration() >= 3, "a flare must fly high into the sky");
		assertEquals(1, fireworks.explosions().size());
		FireworkExplosion explosion = fireworks.explosions().get(0);
		assertEquals(FireworkExplosion.Shape.LARGE_BALL, explosion.shape());
		assertEquals(1, explosion.colors().size());
		assertEquals(0xFF0000, explosion.colors().getInt(0));
		assertEquals(1, explosion.fadeColors().size());
		assertEquals(0xFF0000, explosion.fadeColors().getInt(0));
		assertTrue(explosion.hasTrail(), "a flare should leave a rising trail");
		assertFalse(explosion.hasTwinkle(), "a flare is a steady red light, not a sparkly show");
	}

	@Test
	void flareTimerIsSavedAndCleared() {
		GamesSavedData data = new GamesSavedData();
		data.begin(UUID.randomUUID(), new BlockPos(0, 64, 0), 100L, List.of(), List.of());
		assertEquals(0L, data.getNextFlareTick());
		data.setNextFlareTick(4321L);
		GamesSavedData loaded = GamesSavedData.load(data.save(new CompoundTag(), null), null);
		assertEquals(4321L, loaded.getNextFlareTick(), "the flare timer must survive a world save and reload");
		loaded.clear();
		assertEquals(0L, loaded.getNextFlareTick());
	}
}
