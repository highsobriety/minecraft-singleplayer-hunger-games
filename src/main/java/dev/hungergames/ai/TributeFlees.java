package dev.hungergames.ai;

import dev.hungergames.entity.TributeEntity;
import net.minecraft.world.entity.LivingEntity;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Short-lived record of NPC tributes that are currently running away.
 * Other tributes can see this to choose whether to chase them. Uses level game time,
 * so it needs no ticking or saving and ends by itself.
 */
public final class TributeFlees {
	private static final Map<UUID, Long> FLEE_UNTIL = new ConcurrentHashMap<>();

	private TributeFlees() {
	}

	/** Marks a tribute as fleeing for {@code durationTicks}. */
	public static void start(TributeEntity tribute, int durationTicks) {
		if (tribute == null || durationTicks <= 0) {
			return;
		}
		FLEE_UNTIL.put(tribute.getUUID(), tribute.level().getGameTime() + durationTicks);
	}

	/** True while the given entity is an NPC tribute that is still running away. */
	public static boolean isFleeing(LivingEntity entity) {
		if (!(entity instanceof TributeEntity tribute) || !tribute.isAlive() || FLEE_UNTIL.isEmpty()) {
			return false;
		}
		UUID id = tribute.getUUID();
		Long until = FLEE_UNTIL.get(id);
		if (until == null) {
			return false;
		}
		if (tribute.level().getGameTime() >= until) {
			FLEE_UNTIL.remove(id, until);
			return false;
		}
		return true;
	}

	/** Removes the flee mark of a tribute, for example when it dies or finishes fleeing. */
	public static void remove(TributeEntity tribute) {
		if (tribute != null) {
			FLEE_UNTIL.remove(tribute.getUUID());
		}
	}

	/** Clears every flee mark, for example between matches. */
	public static void clear() {
		FLEE_UNTIL.clear();
	}
}
