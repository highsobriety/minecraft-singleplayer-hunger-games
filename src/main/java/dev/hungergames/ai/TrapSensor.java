package dev.hungergames.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

/**
 * Small block scanner that lets a tribute notice obvious traps:
 * lava, fire, magma, campfires, powder snow, cacti, berry bushes, cobwebs and deep drops.
 *
 * <p>All methods are read-only and safe to call on the server thread.</p>
 */
public final class TrapSensor {
	private TrapSensor() {
	}

	/** True if standing in or on this block hurts or traps a mob. */
	public static boolean isHazard(BlockState state) {
		return state.is(Blocks.LAVA)
				|| state.is(Blocks.FIRE)
				|| state.is(Blocks.SOUL_FIRE)
				|| state.is(Blocks.MAGMA_BLOCK)
				|| state.is(Blocks.CAMPFIRE)
				|| state.is(Blocks.SOUL_CAMPFIRE)
				|| state.is(Blocks.POWDER_SNOW)
				|| state.is(Blocks.CACTUS)
				|| state.is(Blocks.SWEET_BERRY_BUSH)
				|| state.is(Blocks.WITHER_ROSE)
				|| state.is(Blocks.COBWEB);
	}

	/**
	 * True if a mob can stand safely in the block {@code feetPos}.
	 * The block must be passable, have solid ground at most one block down,
	 * and no hazard beside the feet or head.
	 */
	public static boolean isSafeStandingSpot(BlockGetter level, BlockPos feetPos) {
		BlockState feet = level.getBlockState(feetPos);
		BlockState head = level.getBlockState(feetPos.above());
		if (isHazard(feet) || isHazard(head) || feet.blocksMotion() || head.blocksMotion()) {
			return false;
		}
		boolean groundFound = false;
		for (int drop = 1; drop <= 2; drop++) {
			BlockState below = level.getBlockState(feetPos.below(drop));
			if (isHazard(below)) {
				return false;
			}
			if (below.isSolid()) {
				groundFound = true;
				break;
			}
		}
		if (!groundFound) {
			return false;
		}
		if (isHazard(level.getBlockState(feetPos.below()))) {
			return false;
		}
		for (Direction dir : Direction.Plane.HORIZONTAL) {
			BlockPos side = feetPos.relative(dir);
			if (isHazard(level.getBlockState(side)) || isHazard(level.getBlockState(side.above()))) {
				return false;
			}
		}
		return true;
	}

	/**
	 * True if the ground right in front of a moving mob is a hazard or a drop of three or more blocks.
	 *
	 * @param position  current feet position
	 * @param direction horizontal unit direction of travel
	 */
	public static boolean isTrapAhead(BlockGetter level, Vec3 position, Vec3 direction) {
		for (double step = 0.7D; step <= 2.1D; step += 0.7D) {
			double x = position.x + direction.x * step;
			double z = position.z + direction.z * step;
			BlockPos feet = BlockPos.containing(x, position.y + 0.2D, z);
			if (isHazard(level.getBlockState(feet))
					|| isHazard(level.getBlockState(feet.below()))
					|| isHazard(level.getBlockState(feet.above()))) {
				return true;
			}
			boolean groundFound = false;
			for (int drop = 1; drop <= 3; drop++) {
				if (level.getBlockState(feet.below(drop)).isSolid()) {
					groundFound = true;
					break;
				}
			}
			if (!groundFound) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Searches in a fan around the direction away from {@code threatPoint} for a safe standing spot.
	 *
	 * @param origin          position to move from
	 * @param threatPoint     point to move away from (a hazard or an enemy)
	 * @param awayDistance    preferred distance from {@code origin}
	 * @return a safe spot, or null if no safe spot was found
	 */
	@Nullable
	public static Vec3 findSafeSpotAway(BlockGetter level, Vec3 origin, Vec3 threatPoint, double awayDistance) {
		double dx = origin.x - threatPoint.x;
		double dz = origin.z - threatPoint.z;
		double length = Math.sqrt(dx * dx + dz * dz);
		if (length < 1.0E-4D) {
			dx = 1.0D;
			dz = 0.0D;
		} else {
			dx /= length;
			dz /= length;
		}

		Vec3 best = null;
		double bestScore = -Double.MAX_VALUE;
		double[] distances = {awayDistance, awayDistance * 0.65D, awayDistance * 0.35D};
		for (int side = 0; side < 9; side++) {
			double angle = (side == 0) ? 0.0D : ((side % 2 == 0) ? 1.0D : -1.0D) * ((side + 1) / 2) * 0.4D;
			double cos = Math.cos(angle);
			double sin = Math.sin(angle);
			double vx = dx * cos - dz * sin;
			double vz = dx * sin + dz * cos;
			for (double dist : distances) {
				BlockPos base = BlockPos.containing(origin.x + vx * dist, origin.y, origin.z + vz * dist);
				Vec3 spot = findSafeSpotNear(level, base, origin);
				if (spot == null) {
					continue;
				}
				// Prefer spots far from the threat and close to the wanted distance.
				double threatDist = spot.distanceToSqr(threatPoint);
				double wantedDist = spot.distanceToSqr(origin);
				double score = threatDist - Math.abs(wantedDist - awayDistance * awayDistance) * 0.5D;
				if (score > bestScore) {
					bestScore = score;
					best = spot;
				}
			}
		}
		return best;
	}

	@Nullable
	private static Vec3 findSafeSpotNear(BlockGetter level, BlockPos base, Vec3 origin) {
		int originY = (int) Math.floor(origin.y);
		// Prefer the same level, then a small step up or down.
		int[] offsets = {0, 1, -1, -2, -3};
		for (int dy : offsets) {
			BlockPos feet = new BlockPos(base.getX(), originY + dy, base.getZ());
			if (isSafeStandingSpot(level, feet)) {
				return new Vec3(feet.getX() + 0.5D, feet.getY(), feet.getZ() + 0.5D);
			}
		}
		return null;
	}
}
