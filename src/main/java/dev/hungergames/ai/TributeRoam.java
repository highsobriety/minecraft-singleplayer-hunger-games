package dev.hungergames.ai;

import dev.hungergames.arena.ArenaCenterBuilder;
import dev.hungergames.arena.ArenaDome;
import dev.hungergames.arena.ArenaDomeData;
import dev.hungergames.config.GamesConfig;
import dev.hungergames.entity.TributeEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

/**
 * Helpers for moving tributes over the whole arena, including the natural land outside the
 * flat center. Travel uses short pathfinding waypoints so long walks across the big arena
 * do not depend on one huge path request.
 */
public final class TributeRoam {
	/** Lake route not chosen yet. */
	public static final int LAKE_ROUTE_UNCHOSEN = -2;
	/** Lake route: swim straight to the central island instead of a spoke. */
	public static final int LAKE_ROUTE_DIRECT = -1;

	/** Fan of angles tried when a straight waypoint hits water, a tree or a steep slope. */
	private static final double[] WAYPOINT_OFFSETS = {0.0D, 0.35D, -0.35D, 0.7D, -0.7D, 1.05D, -1.05D,
			1.4D, -1.4D, 1.75D, -1.75D, 2.1D, -2.1D, 2.5D, -2.5D, 3.0D, -3.0D};

	private TributeRoam() {
	}

	/** Feet height used while swimming: just below the water surface. */
	public static double swimY(double surfaceY) {
		return surfaceY - GamesConfig.SWIM_SURFACE_DEPTH;
	}

	private static boolean isWaterBlock(ServerLevel level, int x, int y, int z) {
		return level.getFluidState(new BlockPos(x, y, z)).is(FluidTags.WATER);
	}

	private static boolean isWaterAt(ServerLevel level, Vec3 pos) {
		int x = Mth.floor(pos.x);
		int z = Mth.floor(pos.z);
		int y = Mth.floor(pos.y + 0.1D);
		return isWaterBlock(level, x, y, z) || isWaterBlock(level, x, y - 1, z);
	}

	/** Top water surface at or just below a position, used to keep swimmers level. */
	private static double waterSurfaceYAt(ServerLevel level, Vec3 pos) {
		int x = Mth.floor(pos.x);
		int z = Mth.floor(pos.z);
		int start = Mth.floor(pos.y) + 2;
		for (int y = start; y >= start - 5; y--) {
			if (isWaterBlock(level, x, y, z)) {
				return y + 1.0D;
			}
		}
		return pos.y + GamesConfig.SWIM_SURFACE_DEPTH;
	}

	/**
	 * Finds the surface of the first water column along a straight line from one point to another.
	 * Used only after land waypoint attempts fail, so it stays cheap.
	 */
	@Nullable
	private static Double pathWaterSurfaceY(ServerLevel level, Vec3 from, Vec3 to) {
		double dx = to.x - from.x;
		double dz = to.z - from.z;
		double distance = Math.sqrt(dx * dx + dz * dz);
		if (distance < 2.0D) {
			return null;
		}
		double scan = Math.min(distance, GamesConfig.SWIM_WATER_SCAN_MAX);
		int steps = Math.max(1, (int) Math.ceil(scan / GamesConfig.SWIM_WATER_SAMPLE_STEP));
		int[] ys = {Mth.floor(from.y + 0.1D), Mth.floor(from.y - 0.6D), Mth.floor(from.y - 1.6D),
				Mth.floor(to.y - 0.6D)};
		for (int i = 1; i <= steps; i++) {
			double t = i / (double) steps;
			double px = from.x + dx * t;
			double pz = from.z + dz * t;
			int x = Mth.floor(px);
			int z = Mth.floor(pz);
			for (int y : ys) {
				if (isWaterBlock(level, x, y, z)) {
					return y + 1.0D;
				}
			}
		}
		return null;
	}

	/**
	 * Picks a random horizontal point between two radii around a center. The point is spread
	 * evenly over the ring area, so wide outer rings are not under-sampled.
	 *
	 * @return {@code {x, z}} world coordinates
	 */
	public static double[] sampleHorizontal(RandomSource random, double centerX, double centerZ,
			double minRadius, double maxRadius) {
		double lo = Math.max(0.0D, minRadius);
		double hi = Math.max(lo, maxRadius);
		double u = random.nextDouble();
		double radius = Math.sqrt(lo * lo + u * (hi * hi - lo * lo));
		double angle = random.nextDouble() * Math.PI * 2.0D;
		return new double[]{centerX + Math.cos(angle) * radius, centerZ + Math.sin(angle) * radius};
	}

	/**
	 * Finds a safe standing height at a column: air or replaceable above solid, non-liquid,
	 * non-tree ground. The arena dome shell sits above the natural land, so the search starts
	 * just below the dome roof and scans down to the real ground. Returns null for water,
	 * tree trunks, leaves or empty columns.
	 */
	@Nullable
	public static Integer surfaceY(ServerLevel level, int x, int z) {
		// Make sure the column's chunk is loaded, so the blocks are real outside the server's
		// ticking radius (the arena can be much wider than the simulation distance).
		level.getChunk(x >> 4, z >> 4);
		int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
		int bottom = level.getMinBuildHeight() + 1;
		ArenaDome.Bounds bounds = ArenaDomeData.get(level).getBounds();
		if (bounds != null && bounds.radius() > 0.0D && bounds.height() > 0.0D) {
			double dx = x - bounds.center().getX();
			double dz = z - bounds.center().getZ();
			double radiusSq = bounds.radius() * bounds.radius();
			double r2 = dx * dx + dz * dz;
			if (r2 < radiusSq) {
				// Stay below the glass dome roof and search around the arena floor level,
				// because the world heightmap only sees the dome shell above the land.
				double roofDy = bounds.height() * Math.sqrt(Math.max(0.0D, 1.0D - r2 / radiusSq));
				int roofCap = Mth.floor(bounds.center().getY() + roofDy) - 10;
				top = Math.min(top, roofCap);
				bottom = Math.max(bottom, bounds.center().getY() - 48);
			}
		}
		top = Math.min(top, level.getMaxBuildHeight() - 2);
		// Scan down from the top and return the first safe spot. The old upward scan checked
		// every block from the world floor to the surface on each call, even after it had a
		// valid spot; the surface is the highest valid spot either way.
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
		for (int y = top; y > bottom; y--) {
			cursor.set(x, y, z);
			BlockState above = level.getBlockState(cursor);
			if (!above.getFluidState().isEmpty()) {
				continue;
			}
			if (above.getBlock() instanceof LeavesBlock || above.is(BlockTags.LOGS)) {
				continue;
			}
			if (!above.isAir() && !above.canBeReplaced() && above.isSolid()) {
				continue;
			}
			cursor.set(x, y - 1, z);
			BlockState ground = level.getBlockState(cursor);
			if (!ground.getFluidState().isEmpty() || !ground.isSolid()) {
				continue;
			}
			if (ground.getBlock() instanceof LeavesBlock || ground.is(BlockTags.LOGS)
					|| ArenaDome.isDomeBlock(ground)) {
				continue;
			}
			return y;
		}
		return null;
	}

	/**
	 * Picks a walkable point in the ring between {@code minRadius} and {@code maxRadius}.
	 * Several attempts are made because water and steep tree spots are skipped.
	 */
	@Nullable
	public static Vec3 pickWalkable(ServerLevel level, BlockPos center, RandomSource random,
			double minRadius, double maxRadius) {
		double lo = Math.max(0.0D, minRadius);
		double hi = Math.max(lo, maxRadius);
		double centerX = center.getX() + 0.5D;
		double centerZ = center.getZ() + 0.5D;
		double radiusSpan = hi * hi - lo * lo;
		for (int attempt = 0; attempt < 16; attempt++) {
			double radius = Math.sqrt(lo * lo + random.nextDouble() * radiusSpan);
			double angle = random.nextDouble() * Math.PI * 2.0D;
			int x = Mth.floor(centerX + Math.cos(angle) * radius);
			int z = Mth.floor(centerZ + Math.sin(angle) * radius);
			Integer y = surfaceY(level, x, z);
			if (y != null) {
				return new Vec3(x + 0.5D, y, z + 0.5D);
			}
		}
		return null;
	}

	/**
	 * Moves toward a destination with lake-arena help when the center style is a lake. In a lake
	 * arena tributes swim to a land spoke (or straight to the island for a few of them) and then
	 * walk along the spoke to the Cornucopia.
	 */
	public static boolean moveToward(TributeEntity tribute, @Nullable TributeContext context, Vec3 destination,
			double speed, double maxStep) {
		if (context != null && context.isLakeCenter() && tribute.level() instanceof ServerLevel) {
			if (moveInLakeCenter(tribute, context, destination, speed, maxStep)) {
				return true;
			}
			tribute.stopLakeSwim();
		}
		return moveToward(tribute, destination, speed, maxStep);
	}

	private static boolean moveInLakeCenter(TributeEntity tribute, TributeContext context,
			Vec3 destination, double speed, double maxStep) {
		double cx = context.arenaCenter().getX() + 0.5D;
		double cz = context.arenaCenter().getZ() + 0.5D;
		double floorY = context.arenaCenter().getY() + 1.0D;
		double island = context.lakeIslandRadius();
		double lake = context.lakeRadius();
		double spokeOuter = context.lakeSpokeOuterRadius();
		double x = tribute.getX();
		double z = tribute.getZ();
		double dx = x - cx;
		double dz = z - cz;
		double r = Math.sqrt(dx * dx + dz * dz);
		if (r > context.arenaRadius() + 0.5D) {
			// Natural water outside the lake arena uses the general water handling.
			return false;
		}
		double destDx = destination.x - cx;
		double destDz = destination.z - cz;
		double destR = Math.sqrt(destDx * destDx + destDz * destDz);
		double swimLevel = swimY(floorY);
		ServerLevel level = (ServerLevel) tribute.level();
		boolean onLakeLevel = Math.abs(tribute.getY() - floorY) <= 1.35D;
		boolean onGroundLand = !tribute.isInWater() && tribute.onGround() && onLakeLevel;
		boolean onIsland = onGroundLand && r <= island + 0.6D;
		boolean onSpoke = onGroundLand && ArenaCenterBuilder.isOnSpokeAt(cx, cz, x, z, island, spokeOuter);
		boolean destinationOnIsland = destR <= island + 2.5D;
		boolean destinationInWater = isWaterAt(level, destination);

		if (destinationOnIsland) {
			if (onIsland) {
				return false;
			}
			if (onSpoke) {
				if (r <= island + 1.8D) {
					return false;
				}
				int spoke = ArenaCenterBuilder.nearestSpokeIndex(cx, cz, x, z);
				double angle = ArenaCenterBuilder.spokeAngle(spoke);
				double tr = island + 1.0D;
				Vec3 point = new Vec3(cx + Math.cos(angle) * tr, floorY, cz + Math.sin(angle) * tr);
				tribute.stopLakeSwim();
				return moveToward(tribute, point, speed, Math.min(6.0D, maxStep));
			}
			int route = tribute.getLakeSpokeRoute();
			if (route == LAKE_ROUTE_DIRECT) {
				double angle = r > 0.01D ? Math.atan2(dz, dx) : Math.atan2(destDz, destDx);
				double tr = Math.max(0.5D, island - 1.5D);
				Vec3 target = new Vec3(cx + Math.cos(angle) * tr, swimLevel,
						cz + Math.sin(angle) * tr);
				tribute.startLakeSwimTo(target, speed);
				return true;
			}
			int spoke;
			if (route >= 0 && route < GamesConfig.LAKE_SPOKE_COUNT) {
				spoke = route;
			} else {
				spoke = ArenaCenterBuilder.nearestSpokeIndex(cx, cz, x, z);
				tribute.setLakeSpokeRoute(spoke);
			}
			double angle = ArenaCenterBuilder.spokeAngle(spoke);
			double tr = Math.max(island + 1.5D, spokeOuter - 1.0D);
			Vec3 target = new Vec3(cx + Math.cos(angle) * tr, swimLevel,
					cz + Math.sin(angle) * tr);
			tribute.startLakeSwimTo(target, speed);
			return true;
		}

		// Destination is outside the island: leave by a spoke, or swim straight to the shore.
		if (onIsland) {
			int spoke = destinationInWater
					? ArenaCenterBuilder.nearestSpokeIndex(cx, cz, destination.x, destination.z)
					: preferredSpoke(tribute, cx, cz, x, z);
			double angle = ArenaCenterBuilder.spokeAngle(spoke);
			double tr = Math.max(island + 1.0D, spokeOuter - 1.0D);
			Vec3 point = new Vec3(cx + Math.cos(angle) * tr, floorY, cz + Math.sin(angle) * tr);
			tribute.stopLakeSwim();
			return moveToward(tribute, point, speed, Math.min(6.0D, maxStep));
		}
		if (onSpoke) {
			if (destinationInWater) {
				// Chase a swimmer directly from the spoke.
				double surface = waterSurfaceYAt(level, destination);
				Vec3 target = new Vec3(destination.x, Math.min(destination.y, swimY(surface)), destination.z);
				tribute.startLakeSwimTo(target, speed);
				return true;
			}
			if (destR <= lake + 0.5D) {
				int hereSpoke = ArenaCenterBuilder.nearestSpokeIndex(cx, cz, x, z);
				int destSpoke = ArenaCenterBuilder.nearestSpokeIndex(cx, cz, destination.x, destination.z);
				if (destSpoke == hereSpoke && ArenaCenterBuilder.isOnSpokeAt(cx, cz,
						destination.x, destination.z, island, spokeOuter)) {
					tribute.stopLakeSwim();
					return moveToward(tribute, destination, speed, Math.min(6.0D, maxStep));
				}
				// Target is on another spoke, a platform or over the water: swim across.
				Vec3 target = new Vec3(destination.x, swimLevel, destination.z);
				tribute.startLakeSwimTo(target, speed);
				return true;
			}
			if (r < spokeOuter - 1.0D) {
				int spoke = ArenaCenterBuilder.nearestSpokeIndex(cx, cz, x, z);
				double angle = ArenaCenterBuilder.spokeAngle(spoke);
				double tr = Math.max(island + 1.0D, spokeOuter - 0.8D);
				Vec3 point = new Vec3(cx + Math.cos(angle) * tr, floorY, cz + Math.sin(angle) * tr);
				tribute.stopLakeSwim();
				return moveToward(tribute, point, speed, Math.min(6.0D, maxStep));
			}
			return false;
		}
		if (onGroundLand) {
			return false;
		}
		// In the water or on a pillar over the water: swim straight toward the destination.
		double targetY = swimLevel;
		if (destinationInWater) {
			double surface = waterSurfaceYAt(level, destination);
			targetY = Math.min(destination.y, swimY(surface));
		}
		Vec3 target = new Vec3(destination.x, targetY, destination.z);
		tribute.startLakeSwimTo(target, speed);
		return true;
	}

	private static int preferredSpoke(TributeEntity tribute, double cx, double cz, double x, double z) {
		int route = tribute.getLakeSpokeRoute();
		if (route >= 0 && route < GamesConfig.LAKE_SPOKE_COUNT) {
			return route;
		}
		return ArenaCenterBuilder.nearestSpokeIndex(cx, cz, x, z);
	}

	/** Rotation of the waypoint fan used after repeated stuck recoveries. */
	static int waypointOffsetIndex(int iteration, int recoveryCount) {
		int count = WAYPOINT_OFFSETS.length;
		if (recoveryCount <= 0) {
			return iteration;
		}
		if (iteration == count - 1) {
			return 0;
		}
		int start = 1 + Math.floorMod(recoveryCount - 1, count - 1);
		return 1 + Math.floorMod(start - 1 + iteration, count - 1);
	}

	/**
	 * Moves toward a destination in short waypoint hops. When the destination is close it is
	 * used directly, so chests and structure floors keep their exact height. When the direct
	 * path fails, a walkable point closer to the destination is tried instead, so a target
	 * on a pillar, in water or behind an obstacle does not leave the tribute sprinting in place.
	 *
	 * @return true when a path or lake swim was started
	 */
	public static boolean moveToward(TributeEntity tribute, Vec3 destination, double speed, double maxStep) {
		ServerLevel serverLevel = tribute.level() instanceof ServerLevel level ? level : null;
		if (serverLevel != null) {
			boolean inWater = tribute.isInWater();
			boolean destinationInWater = isWaterAt(serverLevel, destination);
			if (inWater || destinationInWater) {
				// Natural water and any water outside the lake footprint: swim straight.
				double targetY;
				if (destinationInWater) {
					double surface = waterSurfaceYAt(serverLevel, destination);
					targetY = Math.min(destination.y, swimY(surface));
				} else {
					targetY = Math.min(destination.y, tribute.getY());
				}
				tribute.startSwimTo(new Vec3(destination.x, targetY, destination.z), speed);
				return true;
			}
		}
		// A land move replaces any old swim so the move control cannot override the path.
		tribute.stopLakeSwim();
		double dx = destination.x - tribute.getX();
		double dz = destination.z - tribute.getZ();
		double horizontal = Math.sqrt(dx * dx + dz * dz);
		if (horizontal < 1.0E-4D) {
			boolean ok = tribute.getNavigation().moveTo(destination.x, destination.y, destination.z, speed);
			if (!ok) {
				tribute.notePathFailure();
			}
			return ok;
		}
		if (horizontal <= maxStep && tribute.getNavigation().moveTo(destination.x, destination.y, destination.z, speed)) {
			return true;
		}
		double originX = tribute.getX();
		double originZ = tribute.getZ();
		double step = Math.min(maxStep, horizontal);
		if (horizontal <= maxStep) {
			step = Math.max(1.0D, Math.min(horizontal, horizontal * 0.7D));
		}
		if (tribute.level() instanceof ServerLevel level) {
			// Pick a walkable land waypoint. Try the straight line first, then angled points,
			// so a lake, tree or slope on the line does not leave the tribute with no path.
			// After a stuck recovery the fan starts at another angle to avoid the same obstacle.
			double baseAngle = Math.atan2(dz, dx);
			double originY = tribute.getY();
			int recovery = tribute.getMovementRecoveryCount();
			int attempts = 0;
			for (int i = 0; i < WAYPOINT_OFFSETS.length; i++) {
				double offset = WAYPOINT_OFFSETS[waypointOffsetIndex(i, recovery)];
				double angle = baseAngle + offset;
				double px = originX + Math.cos(angle) * step;
				double pz = originZ + Math.sin(angle) * step;
				Integer surface = surfaceY(level, Mth.floor(px), Mth.floor(pz));
				if (surface == null || Math.abs(surface - originY) > GamesConfig.ROAM_MAX_HEIGHT_STEP) {
					continue;
				}
				attempts++;
				if (tribute.getNavigation().moveTo(px, surface, pz, speed)) {
					return true;
				}
				if (attempts >= GamesConfig.ROAM_MAX_PATH_ATTEMPTS) {
					break;
				}
			}
		}
		// No walkable land waypoint found. If the straight line crosses water (a river
		// between the tribute and its target), swim across instead of failing the path.
		if (serverLevel != null) {
			Double waterSurface = pathWaterSurfaceY(serverLevel, tribute.position(), destination);
			if (waterSurface != null) {
				tribute.startSwimTo(new Vec3(destination.x, swimY(waterSurface), destination.z), speed);
				return true;
			}
		}
		// Fall back to moving part of the way at the current height instead of the
		// destination height, so a hill or unreachable target block does not fail the path.
		double fallbackStep = Math.max(1.0D, Math.min(horizontal, step * 0.5D));
		double wx = originX + dx / horizontal * fallbackStep;
		double wz = originZ + dz / horizontal * fallbackStep;
		boolean ok = tribute.getNavigation().moveTo(wx, tribute.getY(), wz, speed);
		if (!ok) {
			tribute.notePathFailure();
		}
		return ok;
	}
}
