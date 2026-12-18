package dev.hungergames.ai;

import dev.hungergames.entity.TributeEntity;
import net.minecraft.world.entity.LivingEntity;

/**
 * Decision maker for one tribute. A brain is owned by a {@link TributeEntity} and is
 * ticked on the server only while the tribute is in an active state (LOOTING or FIGHTING).
 *
 * <p>To add a new AI, implement this interface, register a factory in
 * {@link TributeBrains}, and point {@code GamesConfig.TRIBUTE_BRAIN_ID} at it.</p>
 */
public interface TributeBrain {
	/** Called every server tick while the tribute is LOOTING or FIGHTING. */
	void tick(TributeEntity tribute, TributeContext context);

	/** Called after the tribute changes state. Use it to reset per-state runtime data. */
	default void onStateChanged(TributeEntity tribute, TributeState from, TributeState to) {
	}

	/** Called when the tribute takes damage from a living attacker. Good place for retaliation or ally logic. */
	default void onAttackedBy(TributeEntity tribute, LivingEntity attacker) {
	}
}
