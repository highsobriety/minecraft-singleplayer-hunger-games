package dev.hungergames.ai;

import dev.hungergames.config.GamesConfig;
import dev.hungergames.entity.TributeEntity;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Sneaking rules for tributes and the player.
 *
 * <p>A sneaking target (a crouching player, or an NPC tribute that holds shift) is much harder
 * to notice: the detection range shrinks and, inside that range, the observer must roll a low
 * chance to spot the target. Sneaking works best against a tribute that is alone or that just
 * got away from being hunted (it fled or gave up a chase), because those observers are less alert.
 * Sneaking does not make you invisible up close: inside {@link GamesConfig#SNEAK_ALWAYS_NOTICE_DISTANCE}
 * blocks you are always noticed, and inside {@link GamesConfig#SNEAK_CLOSE_DISTANCE} blocks the
 * notice chance stays high, so a tribute never ignores someone standing next to it.</p>
 */
public final class TributeStealth {
	private TributeStealth() {
	}

	/** True when the entity is a player or tribute that crouches and is not sprinting. */
	public static boolean isSneaking(LivingEntity entity) {
		if (entity == null) {
			return false;
		}
		if (!(entity instanceof Player) && !(entity instanceof TributeEntity)) {
			return false;
		}
		return entity.isShiftKeyDown() && !entity.isSprinting();
	}

	/** Chance per target scan to notice a sneaking target inside the reduced range. */
	public static double noticeChance(boolean observerAlone, boolean observerJustEscaped) {
		double chance = observerAlone ? GamesConfig.SNEAK_ALONE_NOTICE_CHANCE : GamesConfig.SNEAK_NOTICE_CHANCE;
		if (observerJustEscaped) {
			chance = Math.min(chance, GamesConfig.SNEAK_ESCAPED_NOTICE_CHANCE);
		}
		return chance;
	}

	/**
	 * Decides whether an observer notices a sneaking target.
	 *
	 * @param observerAlone     true when no other tribute is near the observer
	 * @param observerJustEscaped true when the observer just fled or just gave up a chase
	 * @param distance          distance from observer to target (blocks)
	 * @param normalRange       the range the observer would use against a non-sneaking target
	 */
	public static boolean canSpotSneaking(boolean observerAlone, boolean observerJustEscaped, double distance,
			double normalRange, RandomSource random) {
		if (normalRange <= 0.0D || distance > normalRange) {
			return false;
		}
		// Close targets are always noticed, even when the reduced range would be shorter (for example
		// while looting, or for a lone observer).
		if (distance <= GamesConfig.SNEAK_ALWAYS_NOTICE_DISTANCE) {
			return true;
		}
		double rangeFactor = GamesConfig.SNEAK_DETECTION_RANGE_FACTOR
				* (observerAlone ? GamesConfig.SNEAK_ALONE_RANGE_FACTOR : 1.0D);
		if (distance > normalRange * rangeFactor) {
			return false;
		}
		double chance = noticeChance(observerAlone, observerJustEscaped);
		if (distance <= GamesConfig.SNEAK_CLOSE_DISTANCE) {
			chance = Math.max(chance, GamesConfig.SNEAK_CLOSE_NOTICE_CHANCE);
		}
		return random.nextDouble() < chance;
	}

	/** Convenience check: non-sneaking targets are always noticed; sneaking ones follow the stealth rules. */
	public static boolean canNotice(LivingEntity observer, LivingEntity candidate, double distance, double normalRange,
			boolean observerAlone, boolean observerJustEscaped) {
		if (!isSneaking(candidate)) {
			return true;
		}
		return canSpotSneaking(observerAlone, observerJustEscaped, distance, normalRange, observer.getRandom());
	}
}
