package dev.hungergames.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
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
	/** Rotation offsets for the nine fan directions tried by {@link #findSafeSpotAway}. */
	private static final double[] FAN_COS = new double[9];
	private static final double[] FAN_SIN = new double[9];
	private static final double[] DISTANCE_FACTORS = {1.0D, 0.65D, 0.35D};
	private static final int[] STAND_HEIGHT_OFFSETS = {0, 1, -1, -2, -3};

	static {
		for (int side = 0; side < 9; side++) {
			double angle = (side == 0) ? 0.0D
					: ((side % 2 == 0) ? 1.0D : -1.0D) * ((side + 1) / 2) * 0.4D;
			FAN_COS[side] = Math.cos(angle);
			FAN_SIN[side] = Math.sin(angle);
		}
	}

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
		return isSafeStandingSpot(level, feetPos.getX(), feetPos.getY(), feetPos.getZ(),
				new BlockPos.MutableBlockPos());
	}

	private static boolean isSafeStandingSpot(BlockGetter level, int x, int y, int z, BlockPos.MutableBlockPos cursor) {
		cursor.set(x, y, z);
		BlockState feet = level.getBlockState(cursor);
		cursor.set(x, y + 1, z);
		BlockState head = level.getBlockState(cursor);
		if (isHazard(feet) || isHazard(head) || feet.blocksMotion() || head.blocksMotion()) {
			return false;
		}
		boolean groundFound = false;
		for (int drop = 1; drop <= 2; drop++) {
			cursor.set(x, y - drop, z);
			BlockState below = level.getBlockState(cursor);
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
		for (Direction dir : Direction.Plane.HORIZONTAL) {
			int sx = x + dir.getStepX();
			int sz = z + dir.getStepZ();
			cursor.set(sx, y, sz);
			if (isHazard(level.getBlockState(cursor))) {
				return false;
			}
			cursor.set(sx, y + 1, sz);
			if (isHazard(level.getBlockState(cursor))) {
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
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
		int feetY = Mth.floor(position.y + 0.2D);
		for (int step = 1; step <= 3; step++) {
			double distance = step * 0.7D;
			int x = Mth.floor(position.x + direction.x * distance);
			int z = Mth.floor(position.z + direction.z * distance);
			cursor.set(x, feetY, z);
			if (isHazard(level.getBlockState(cursor))) {
				return true;
			}
			cursor.set(x, feetY - 1, z);
			if (isHazard(level.getBlockState(cursor))) {
				return true;
			}
			cursor.set(x, feetY + 1, z);
			if (isHazard(level.getBlockState(cursor))) {
				return true;
			}
			boolean groundFound = false;
			for (int drop = 1; drop <= 3; drop++) {
				cursor.set(x, feetY - drop, z);
				BlockState below = level.getBlockState(cursor);
				// Water is swimmable, not a deadly drop. Treat it as landing support so
				// rivers and lakes do not make the AI turn away from a chase.
				if (below.isSolid() || below.getFluidState().is(FluidTags.WATER)) {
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
		double awayDistanceSqr = awayDistance * awayDistance;
		int originY = Mth.floor(origin.y);
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
		for (int side = 0; side < 9; side++) {
			double cos = FAN_COS[side];
			double sin = FAN_SIN[side];
			double vx = dx * cos - dz * sin;
			double vz = dx * sin + dz * cos;
			for (double factor : DISTANCE_FACTORS) {
				double dist = awayDistance * factor;
				int bx = Mth.floor(origin.x + vx * dist);
				int bz = Mth.floor(origin.z + vz * dist);
				Vec3 spot = findSafeSpotNear(level, bx, originY, bz, cursor);
				if (spot == null) {
					continue;
				}
				// Prefer spots far from the threat and close to the wanted distance.
				double threatDist = spot.distanceToSqr(threatPoint);
				double wantedDist = spot.distanceToSqr(origin);
				double score = threatDist - Math.abs(wantedDist - awayDistanceSqr) * 0.5D;
				if (score > bestScore) {
					bestScore = score;
					best = spot;
				}
			}
		}
		return best;
	}

	@Nullable
	private static Vec3 findSafeSpotNear(BlockGetter level, int bx, int originY, int bz,
			BlockPos.MutableBlockPos cursor) {
		// Prefer the same level, then a small step up or down.
		for (int dy : STAND_HEIGHT_OFFSETS) {
			int y = originY + dy;
			if (isSafeStandingSpot(level, bx, y, bz, cursor)) {
				return new Vec3(bx + 0.5D, y, bz + 0.5D);
			}
		}
		return null;
	}
}
