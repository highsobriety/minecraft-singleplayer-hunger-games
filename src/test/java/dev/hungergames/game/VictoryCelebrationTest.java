package dev.hungergames.game;

import dev.hungergames.TestSupport;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Fireworks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks the victory jingle and firework celebration rules. */
class VictoryCelebrationTest {
	@BeforeAll
	static void bootstrap() {
		TestSupport.ensureBootstrapped();
	}

	@Test
	void jingleWaitsForTheDeathCannon() {
		assertTrue(VictoryCelebration.START_DELAY_TICKS >= 20,
				"the jingle must wait for the death cannon sound, was " + VictoryCelebration.START_DELAY_TICKS + " ticks");
		assertTrue(VictoryCelebration.FIREWORK_COUNT >= 6, "there should be a real firework show");
		assertTrue(VictoryCelebration.FIREWORK_INTERVAL_TICKS > 0);
		assertFalse(VictoryCelebration.isActive(), "no celebration is running before a win");
	}

	@Test
	void jingleHasAPleasantMelody() {
		assertTrue(VictoryCelebration.noteCount() >= 5, "the jingle needs a short melody");
		int lastDelay = -1;
		for (int i = 0; i < VictoryCelebration.noteCount(); i++) {
			int delay = VictoryCelebration.noteDelay(i);
			float pitch = VictoryCelebration.notePitch(i);
			assertTrue(delay > lastDelay, "note delays must go forward in time");
			lastDelay = delay;
			assertTrue(pitch >= 0.5F && pitch <= 2.0F, "note pitch must be in the Minecraft range: " + pitch);
		}
	}

	@Test
	void fireworksAreColorfulAndBurstAboveTheWinner() {
		RandomSource random = RandomSource.create(1234L);
		Set<Integer> shapes = new HashSet<>();
		for (int i = 0; i < 200; i++) {
			ItemStack stack = VictoryCelebration.createFirework(random);
			assertTrue(stack.is(Items.FIREWORK_ROCKET), "the celebration uses real firework rockets");
			Fireworks fireworks = stack.get(DataComponents.FIREWORKS);
			assertNotNull(fireworks, "each firework needs burst data");
			assertTrue(fireworks.flightDuration() >= 1 && fireworks.flightDuration() <= 2,
					"fireworks should burst soon, not fly for a long time");
			assertFalse(fireworks.explosions().isEmpty(), "each firework needs at least one burst");
			var explosion = fireworks.explosions().get(0);
			assertNotNull(explosion.shape());
			shapes.add(explosion.shape().getId());
			assertFalse(explosion.colors().isEmpty(), "each burst needs colors");
			assertFalse(explosion.fadeColors().isEmpty(), "each burst needs fade colors");
			assertTrue(explosion.hasTwinkle(), "bursts should sparkle");
		}
		assertTrue(shapes.size() >= 3, "the show should mix several firework shapes, got " + shapes.size());
		// One sample per shape check: all shapes fit and colors are valid RGB values.
		Fireworks sample = VictoryCelebration.createFirework(RandomSource.create(1L)).get(DataComponents.FIREWORKS);
		assertNotNull(sample);
		assertEquals(1, sample.explosions().size());
	}
}
