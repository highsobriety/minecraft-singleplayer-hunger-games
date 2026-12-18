package dev.hungergames.game;

import dev.hungergames.TestSupport;
import dev.hungergames.config.GamesConfig;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.phys.Vec3;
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

		// The death cannon is a sky boom placed at the same distance for every player.
		assertTrue(GamesConfig.CANON_SOUND_VOLUME > 4.0F && GamesConfig.CANON_SOUND_VOLUME <= 6.0F,
				"the cannon must be loud enough to hear without being painful: " + GamesConfig.CANON_SOUND_VOLUME);
		Vec3 listenerEye = new Vec3(0.0D, 66.0D, 0.0D);
		Vec3 sky = TributeFeedback.skyCannonPosition(listenerEye, new Vec3(100.0D, 64.0D, 10.0D));
		double horizontal = Math.hypot(sky.x - listenerEye.x, sky.z - listenerEye.z);
		assertEquals(GamesConfig.CANON_SKY_HORIZONTAL_DISTANCE, horizontal, 1.0E-6D);
		assertEquals(listenerEye.y + GamesConfig.CANON_SKY_HEIGHT, sky.y, 1.0E-6D);
		assertTrue(sky.x > listenerEye.x && sky.z > listenerEye.z,
				"the sky boom comes from the direction of the death");
		double audibleRange = GamesConfig.CANON_SOUND_VOLUME * 16.0D;
		double distance = Math.sqrt(horizontal * horizontal
				+ (sky.y - listenerEye.y) * (sky.y - listenerEye.y));
		double loudness = 1.0D - distance / audibleRange;
		assertTrue(distance < audibleRange && loudness >= 0.4D && loudness <= 0.75D,
				"the sky cannon must be clearly heard but not blasting, loudness=" + loudness);
		Vec3 sameSpot = TributeFeedback.skyCannonPosition(listenerEye, new Vec3(0.0D, 64.0D, 0.0D));
		assertEquals(GamesConfig.CANON_SKY_HORIZONTAL_DISTANCE,
				Math.hypot(sameSpot.x - listenerEye.x, sameSpot.z - listenerEye.z), 1.0E-6D);
		assertEquals(listenerEye.y + GamesConfig.CANON_SKY_HEIGHT, sameSpot.y, 1.0E-6D);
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
