package dev.hungergames.arena;

import dev.hungergames.config.GamesConfig;
import dev.hungergames.entity.TributeEntity;
import dev.hungergames.game.MatchSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

import java.util.List;

/**
 * Removes loose entities from the flat arena floor right after the arena is built.
 *
 * <p>During generation, broken plants and leaves can drop item entities onto the floor.
 * Those items clutter the arena, fill player inventories, and add tick work. The cleanup
 * scan is one bounding-box query around the flat base, filtered to the base circle. It
 * keeps players, tributes and owned entities such as tamed pets.</p>
 */
public final class ArenaCleanup {
	private ArenaCleanup() {
	}

	/** True when an offset lies inside the flat circular arena base. */
	public static boolean isInsideFlatArea(double dx, double dz, double radius) {
		return dx * dx + dz * dz <= radius * radius;
	}

	/** True when an entity should be removed from the flat arena floor. */
	public static boolean shouldClear(Entity entity) {
		if (entity instanceof Player || entity instanceof TributeEntity) {
			return false;
		}
		if (entity instanceof OwnableEntity owned && owned.getOwnerUUID() != null) {
			return false;
		}
		return true;
	}

	/**
	 * Clears loose entities in the flat arena base and returns how many were removed.
	 * Run after all arena blocks are placed and before tributes spawn.
	 */
	public static int clearFloorEntities(ServerLevel level, BlockPos floorCenter, MatchSettings settings) {
		int radius = settings.arenaRadius();
		double centerX = floorCenter.getX() + 0.5D;
		double centerZ = floorCenter.getZ() + 0.5D;
		double radiusSq = (radius + 0.5D) * (radius + 0.5D);
		double minY = floorCenter.getY() - GamesConfig.BASE_DEPTH;
		double maxY = floorCenter.getY() + GamesConfig.CLEAR_HEIGHT + 16.0D;
		AABB area = new AABB(
				centerX - radius - 1.0D, minY, centerZ - radius - 1.0D,
				centerX + radius + 1.0D, maxY, centerZ + radius + 1.0D);
		List<Entity> entities = level.getEntitiesOfClass(Entity.class, area, entity -> {
			if (!shouldClear(entity)) {
				return false;
			}
			double dx = entity.getX() - centerX;
			double dz = entity.getZ() - centerZ;
			return dx * dx + dz * dz <= radiusSq;
		});
		int removed = 0;
		for (Entity entity : entities) {
			entity.discard();
			removed++;
		}
		return removed;
	}
}
