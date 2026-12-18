package dev.hungergames.ai;

import dev.hungergames.entity.TributeEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Public extension hooks for the Hunger Games.
 *
 * <p>Use {@link #register(Listener)} to listen for match events without editing the core code.
 * Examples: play custom sounds on eliminations, grant achievements on loot, trigger a storm
 * when hunting starts, or open a shop when the match ends.</p>
 *
 * <p>Use {@link #registerTargetFilter(TargetFilter)} to add alliances, teams or safe zones.
 * Every registered filter must allow a target for it to be attacked. Returning {@code false}
 * protects the candidate (for example, an ally or a player inside a spawn-safe zone).</p>
 */
public final class TributeHooks {
	private TributeHooks() {
	}

	/** Event listener. Override only the callbacks you need. */
	public interface Listener {
		default void onGamesStarted(MinecraftServer server, BlockPos arenaCenter) {
		}

		default void onCountdownSecond(MinecraftServer server, int secondsLeft) {
		}

		default void onHuntingStarted(MinecraftServer server, BlockPos arenaCenter) {
		}

		default void onStateChanged(TributeEntity tribute, TributeState from, TributeState to) {
		}

		default void onTributeLooted(TributeEntity tribute, BlockPos chestPos, ItemStack taken) {
		}

		default void onTributeAttack(TributeEntity attacker, LivingEntity victim, float damage) {
		}

		default void onTributeDied(TributeEntity tribute, DamageSource source) {
		}

		/** @param playerWon true if the starting player was the last tribute standing */
		default void onGamesEnded(MinecraftServer server, boolean playerWon) {
		}
	}

	/** Return false to stop {@code attacker} from targeting {@code candidate}. */
	@FunctionalInterface
	public interface TargetFilter {
		boolean isHostileTarget(TributeEntity attacker, LivingEntity candidate);
	}

	private static final List<Listener> LISTENERS = new CopyOnWriteArrayList<>();
	private static final List<TargetFilter> TARGET_FILTERS = new CopyOnWriteArrayList<>();

	public static void register(Listener listener) {
		LISTENERS.add(listener);
	}

	public static void registerTargetFilter(TargetFilter filter) {
		TARGET_FILTERS.add(filter);
	}

	public static boolean isHostileTarget(TributeEntity attacker, LivingEntity candidate) {
		if (TARGET_FILTERS.isEmpty()) {
			return true;
		}
		for (TargetFilter filter : TARGET_FILTERS) {
			if (!filter.isHostileTarget(attacker, candidate)) {
				return false;
			}
		}
		return true;
	}

	public static void fireGamesStarted(MinecraftServer server, BlockPos center) {
		if (LISTENERS.isEmpty()) {
			return;
		}
		for (Listener listener : LISTENERS) {
			listener.onGamesStarted(server, center);
		}
	}

	public static void fireCountdownSecond(MinecraftServer server, int secondsLeft) {
		if (LISTENERS.isEmpty()) {
			return;
		}
		for (Listener listener : LISTENERS) {
			listener.onCountdownSecond(server, secondsLeft);
		}
	}

	public static void fireHuntingStarted(MinecraftServer server, BlockPos center) {
		if (LISTENERS.isEmpty()) {
			return;
		}
		for (Listener listener : LISTENERS) {
			listener.onHuntingStarted(server, center);
		}
	}

	public static void fireStateChanged(TributeEntity tribute, TributeState from, TributeState to) {
		if (LISTENERS.isEmpty()) {
			return;
		}
		for (Listener listener : LISTENERS) {
			listener.onStateChanged(tribute, from, to);
		}
	}

	public static void fireTributeLooted(TributeEntity tribute, BlockPos chestPos, ItemStack taken) {
		if (LISTENERS.isEmpty()) {
			return;
		}
		for (Listener listener : LISTENERS) {
			listener.onTributeLooted(tribute, chestPos, taken.copy());
		}
	}

	public static void fireTributeAttack(TributeEntity attacker, LivingEntity victim, float damage) {
		if (LISTENERS.isEmpty()) {
			return;
		}
		for (Listener listener : LISTENERS) {
			listener.onTributeAttack(attacker, victim, damage);
		}
	}

	public static void fireTributeDied(TributeEntity tribute, DamageSource source) {
		if (LISTENERS.isEmpty()) {
			return;
		}
		for (Listener listener : LISTENERS) {
			listener.onTributeDied(tribute, source);
		}
	}

	public static void fireGamesEnded(MinecraftServer server, boolean playerWon) {
		if (LISTENERS.isEmpty()) {
			return;
		}
		for (Listener listener : LISTENERS) {
			listener.onGamesEnded(server, playerWon);
		}
	}
}
