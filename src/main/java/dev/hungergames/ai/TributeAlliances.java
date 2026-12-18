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
 *
 * <p>Alliances are stored in both directions in a nested map so one check is a direct lookup
 * with no temporary key object.</p>
 */
public final class TributeAlliances {
	private static final Map<UUID, Map<UUID, Long>> EXPIRY = new ConcurrentHashMap<>();

	private TributeAlliances() {
	}

	/** Forms an alliance between two tributes that ends after {@code durationTicks}. */
	public static void form(TributeEntity first, TributeEntity second, int durationTicks) {
		if (first == second || durationTicks <= 0) {
			return;
		}
		long expires = first.level().getGameTime() + durationTicks;
		UUID firstId = first.getUUID();
		UUID secondId = second.getUUID();
		EXPIRY.computeIfAbsent(firstId, ignored -> new ConcurrentHashMap<>()).put(secondId, expires);
		EXPIRY.computeIfAbsent(secondId, ignored -> new ConcurrentHashMap<>()).put(firstId, expires);
	}

	/** True if {@code first} is currently allied with the tribute that has {@code otherId}. */
	public static boolean isAllied(TributeEntity first, @Nullable UUID otherId) {
		if (first == null || otherId == null || EXPIRY.isEmpty()) {
			return false;
		}
		UUID self = first.getUUID();
		if (self.equals(otherId)) {
			return false;
		}
		Map<UUID, Long> allies = EXPIRY.get(self);
		if (allies == null) {
			return false;
		}
		Long expires = allies.get(otherId);
		if (expires == null) {
			return false;
		}
		if (first.level().getGameTime() >= expires) {
			removePair(self, otherId, expires);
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
		if (tribute == null || EXPIRY.isEmpty()) {
			return false;
		}
		UUID self = tribute.getUUID();
		Map<UUID, Long> allies = EXPIRY.get(self);
		if (allies == null) {
			return false;
		}
		long now = tribute.level().getGameTime();
		boolean any = false;
		for (Map.Entry<UUID, Long> entry : allies.entrySet()) {
			long expires = entry.getValue();
			if (expires <= now) {
				removePair(self, entry.getKey(), expires);
				continue;
			}
			any = true;
		}
		return any;
	}

	/** Ids of every tribute that is currently allied with {@code tribute}. */
	public static Set<UUID> alliedIds(TributeEntity tribute) {
		Set<UUID> result = new HashSet<>();
		if (tribute == null || EXPIRY.isEmpty()) {
			return result;
		}
		UUID self = tribute.getUUID();
		Map<UUID, Long> allies = EXPIRY.get(self);
		if (allies == null) {
			return result;
		}
		long now = tribute.level().getGameTime();
		for (Map.Entry<UUID, Long> entry : allies.entrySet()) {
			long expires = entry.getValue();
			if (expires <= now) {
				removePair(self, entry.getKey(), expires);
				continue;
			}
			result.add(entry.getKey());
		}
		return result;
	}

	/** Removes all alliances of a tribute, for example when it dies. */
	public static void remove(TributeEntity tribute) {
		if (tribute == null) {
			return;
		}
		UUID self = tribute.getUUID();
		Map<UUID, Long> allies = EXPIRY.remove(self);
		if (allies == null) {
			return;
		}
		for (UUID other : allies.keySet()) {
			Map<UUID, Long> otherMap = EXPIRY.get(other);
			if (otherMap != null) {
				otherMap.remove(self);
				if (otherMap.isEmpty()) {
					EXPIRY.remove(other, otherMap);
				}
			}
		}
	}

	/** Clears every alliance, for example when a match ends. */
	public static void clear() {
		EXPIRY.clear();
	}

	private static void removePair(UUID firstId, UUID secondId, long expectedExpiry) {
		Map<UUID, Long> firstMap = EXPIRY.get(firstId);
		if (firstMap != null) {
			firstMap.remove(secondId, expectedExpiry);
			if (firstMap.isEmpty()) {
				EXPIRY.remove(firstId, firstMap);
			}
		}
		Map<UUID, Long> secondMap = EXPIRY.get(secondId);
		if (secondMap != null) {
			secondMap.remove(firstId, expectedExpiry);
			if (secondMap.isEmpty()) {
				EXPIRY.remove(secondId, secondMap);
			}
		}
	}
}
