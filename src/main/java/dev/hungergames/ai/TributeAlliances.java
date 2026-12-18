package dev.hungergames.ai;

import dev.hungergames.entity.TributeEntity;
import net.minecraft.world.entity.LivingEntity;

import org.jetbrains.annotations.Nullable;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Temporary teams between two tributes. An alliance lasts for a limited time, then ends on
 * its own. Allied tributes never target each other and help each other in a fight for a while.
 * Uses the level game time, so no extra ticking or saving is needed.
 */
public final class TributeAlliances {
	private record Pair(UUID a, UUID b) {
		Pair {
			if (a.compareTo(b) > 0) {
				UUID tmp = a;
				a = b;
				b = tmp;
			}
		}
	}

	private static final Map<Pair, Long> EXPIRY = new ConcurrentHashMap<>();

	private TributeAlliances() {
	}

	/** Forms an alliance between two tributes that ends after {@code durationTicks}. */
	public static void form(TributeEntity first, TributeEntity second, int durationTicks) {
		if (first == second || durationTicks <= 0) {
			return;
		}
		EXPIRY.put(new Pair(first.getUUID(), second.getUUID()), first.level().getGameTime() + durationTicks);
	}

	/** True if {@code first} is currently allied with the tribute that has {@code otherId}. */
	public static boolean isAllied(TributeEntity first, @Nullable UUID otherId) {
		if (first == null || otherId == null || first.getUUID().equals(otherId)) {
			return false;
		}
		Pair key = new Pair(first.getUUID(), otherId);
		Long expires = EXPIRY.get(key);
		if (expires == null) {
			return false;
		}
		if (first.level().getGameTime() >= expires) {
			EXPIRY.remove(key);
			return false;
		}
		return true;
	}

	/** True if {@code first} and {@code candidate} are currently allied tributes. */
	public static boolean areAllied(TributeEntity first, LivingEntity candidate) {
		return candidate instanceof TributeEntity other && isAllied(first, other.getUUID());
	}

	/** True if the tribute has any active alliance. */
	public static boolean hasAlly(TributeEntity tribute) {
		long now = tribute.level().getGameTime();
		for (Map.Entry<Pair, Long> entry : EXPIRY.entrySet()) {
			if (entry.getValue() <= now) {
				EXPIRY.remove(entry.getKey(), entry.getValue());
				continue;
			}
			Pair pair = entry.getKey();
			if (pair.a.equals(tribute.getUUID()) || pair.b.equals(tribute.getUUID())) {
				return true;
			}
		}
		return false;
	}

	/** Ids of every tribute that is currently allied with {@code tribute}. */
	public static Set<UUID> alliedIds(TributeEntity tribute) {
		Set<UUID> result = new HashSet<>();
		long now = tribute.level().getGameTime();
		UUID self = tribute.getUUID();
		for (Map.Entry<Pair, Long> entry : EXPIRY.entrySet()) {
			if (entry.getValue() <= now) {
				EXPIRY.remove(entry.getKey(), entry.getValue());
				continue;
			}
			Pair pair = entry.getKey();
			if (pair.a.equals(self)) {
				result.add(pair.b);
			} else if (pair.b.equals(self)) {
				result.add(pair.a);
			}
		}
		return result;
	}

	/** Removes all alliances of a tribute, for example when it dies. */
	public static void remove(TributeEntity tribute) {
		EXPIRY.keySet().removeIf(pair -> pair.a.equals(tribute.getUUID()) || pair.b.equals(tribute.getUUID()));
	}

	/** Clears every alliance, for example when a match ends. */
	public static void clear() {
		EXPIRY.clear();
	}
}
