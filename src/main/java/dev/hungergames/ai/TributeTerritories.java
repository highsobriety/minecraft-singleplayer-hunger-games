package dev.hungergames.ai;

import dev.hungergames.entity.TributeEntity;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Temporary areas held by tributes or their team mates, for example the Cornucopia or a
 * clearing in the forest. The holder guards the area, attacks intruders and stays inside
 * until the claim runs out. Uses level game time, so it needs no ticking or saving.
 */
public final class TributeTerritories {
	/** One claimed area around {@code center}. */
	public record Territory(Vec3 center, double radius, long expiresAt, boolean cornucopia) {
		/** True when {@code pos} is inside the area, with an optional extra margin in blocks. */
		public boolean contains(Vec3 pos, double margin) {
			return contains(pos.x, pos.z, margin);
		}

		/** Coordinate check that avoids creating a vector for every scanned target. */
		public boolean contains(double x, double z, double margin) {
			double dx = x - center.x;
			double dz = z - center.z;
			double limit = radius + margin;
			return dx * dx + dz * dz <= limit * limit;
		}
	}

	private static final Map<UUID, Territory> HELD = new ConcurrentHashMap<>();

	private TributeTerritories() {
	}

	/** Gives {@code holder} an area for {@code durationTicks}. Replaces an older claim of the same holder. */
	public static void claim(TributeEntity holder, Vec3 center, double radius, int durationTicks, boolean cornucopia) {
		if (holder == null || durationTicks <= 0 || center == null || radius <= 0.0D) {
			return;
		}
		long expiresAt = holder.level().getGameTime() + durationTicks;
		HELD.put(holder.getUUID(), new Territory(center, radius, expiresAt, cornucopia));
	}

	/** The area held by this tribute, or null when it holds none or the claim has run out. */
	@Nullable
	public static Territory get(TributeEntity tribute) {
		if (tribute == null) {
			return null;
		}
		UUID id = tribute.getUUID();
		Territory territory = HELD.get(id);
		if (territory == null) {
			return null;
		}
		if (tribute.level().getGameTime() >= territory.expiresAt()) {
			HELD.remove(id, territory);
			return null;
		}
		return territory;
	}

	/** True when the tribute currently holds an area. */
	public static boolean isHolding(TributeEntity tribute) {
		return get(tribute) != null;
	}

	/** Remaining claim time in ticks, or 0 when no area is held. */
	public static int remainingTicks(TributeEntity tribute) {
		Territory territory = get(tribute);
		if (territory == null) {
			return 0;
		}
		return (int) Math.max(0L, territory.expiresAt() - tribute.level().getGameTime());
	}

	/** Drops the claim of a tribute, for example when it dies. */
	public static void remove(TributeEntity tribute) {
		if (tribute != null) {
			HELD.remove(tribute.getUUID());
		}
	}

	/** Clears every claim, for example between matches. */
	public static void clear() {
		HELD.clear();
	}
}
