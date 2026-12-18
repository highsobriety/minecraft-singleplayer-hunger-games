package dev.hungergames.arena;

import dev.hungergames.config.GamesConfig;
import dev.hungergames.game.MatchSettings;
import dev.hungergames.loot.LootTable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds the Cornucopia in the center of the arena and stocks the chests around it.
 *
 * <p>The horn is a hollow voxel shell following a curved spine. Its mouth points east,
 * toward the player's starting platform. Its block palette comes from {@link CornucopiaStyle}:
 * usually the classic gold look, and sometimes another style picked at random. Some horns are
 * built with an open entrance in the mouth and extra richer chests inside.</p>
 */
public final class CornucopiaBuilder {
	private static final int SPINE_SAMPLES = 160;
	private static final int MAX_DX = 9;
	private static final int MAX_DY = 13;
	private static final int MAX_DZ = 6;
	private static final double WALL_THICKNESS = 1.25;
	/** Inner chest positions relative to the floor center at ground level (dx, dz). */
	private static final int[][] INNER_CHEST_OFFSETS = {{2, -1}, {2, 1}, {4, -1}, {4, 1}};

	// Cubic Bezier control points in the X/Y plane, relative to the arena floor.
	private static final double[] SPINE_X = new double[SPINE_SAMPLES + 1];
	private static final double[] SPINE_Y = new double[SPINE_SAMPLES + 1];

	static {
		// Mouth (east, low) -> belly -> curling tip (west, high).
		double p0x = 4.2, p0y = 3.8;
		double p1x = 0.4, p1y = 2.4;
		double p2x = -4.0, p2y = 4.0;
		double p3x = -4.6, p3y = 9.6;
		for (int i = 0; i <= SPINE_SAMPLES; i++) {
			double t = i / (double) SPINE_SAMPLES;
			double mt = 1.0 - t;
			SPINE_X[i] = mt * mt * mt * p0x + 3.0 * mt * mt * t * p1x + 3.0 * mt * t * t * p2x + t * t * t * p3x;
			SPINE_Y[i] = mt * mt * mt * p0y + 3.0 * mt * mt * t * p1y + 3.0 * mt * t * t * p2y + t * t * t * p3y;
		}
	}

	private CornucopiaBuilder() {
	}

	/** True when this Cornucopia should be built hollow with an open entrance. */
	public static boolean chooseHollow(RandomSource random) {
		return random.nextDouble() < GamesConfig.CORNUCOPIA_HOLLOW_CHANCE;
	}

	/** Number of extra chests placed inside a hollow Cornucopia. */
	public static int innerChestCount() {
		return INNER_CHEST_OFFSETS.length;
	}

	/**
	 * Builds the horn and chests. A hollow horn also gets an open entrance and inner chests.
	 *
	 * @return the positions of the stocked chests that were placed
	 */
	public static List<BlockPos> build(ServerLevel level, BlockPos floorCenter, RandomSource random, MatchSettings settings) {
		CornucopiaStyle style = CornucopiaStyle.pick(random);
		buildHorn(level, floorCenter, style);
		boolean hollow = chooseHollow(random);
		if (hollow) {
			carveEntrance(level, floorCenter);
		}
		List<BlockPos> placed = new ArrayList<>();
		if (hollow) {
			placeInnerChests(level, floorCenter, random, placed);
		}
		placeAndStockChests(level, floorCenter, random, settings, placed, hollow);
		return List.copyOf(placed);
	}

	/**
	 * Places and stocks the normal ring of outer chests around the arena center without a
	 * Cornucopia. Used by center styles that put another structure in the middle.
	 */
	public static List<BlockPos> placeCenterChests(ServerLevel level, BlockPos floorCenter, RandomSource random,
			MatchSettings settings) {
		List<BlockPos> placed = new ArrayList<>();
		placeAndStockChests(level, floorCenter, random, settings, placed, false);
		return List.copyOf(placed);
	}

	private static double radiusAt(double t) {
		// Wide open mouth at t = 0, narrow closed tip at t = 1.
		return 3.3 - 2.65 * Math.pow(t, 1.15);
	}

	private static BlockState hornBlock(double t, CornucopiaStyle style) {
		if (t < 0.05 || t > 0.90) {
			return style.frameBlock().defaultBlockState();
		}
		int band = (int) (t * 9.0) % 4;
		return style.band(band).defaultBlockState();
	}

	private static void buildHorn(ServerLevel level, BlockPos floorCenter, CornucopiaStyle style) {
		for (int dx = -MAX_DX; dx <= MAX_DX; dx++) {
			for (int dy = 0; dy <= MAX_DY; dy++) {
				for (int dz = -MAX_DZ; dz <= MAX_DZ; dz++) {
					double bestDistSq = Double.MAX_VALUE;
					double bestT = 0.0;
					for (int i = 0; i <= SPINE_SAMPLES; i++) {
						double ddx = dx - SPINE_X[i];
						double ddy = dy - SPINE_Y[i];
						double distSq = ddx * ddx + ddy * ddy + dz * dz;
						if (distSq < bestDistSq) {
							bestDistSq = distSq;
							bestT = i / (double) SPINE_SAMPLES;
						}
					}
					double dist = Math.sqrt(bestDistSq);
					double radius = radiusAt(bestT);
					boolean insideHorn = dist <= radius;
					boolean inWall = dist >= radius - WALL_THICKNESS;
					boolean closedTip = bestT > 0.95;
					if (insideHorn && (inWall || closedTip)) {
						level.setBlock(floorCenter.offset(dx, dy, dz), hornBlock(bestT, style), ArenaBuilder.ARENA_BLOCK_FLAGS);
					}
				}
			}
		}
	}

	/** Opens a 3-wide, 3-high entrance on the east side of the horn, from the floor into the belly. */
	private static void carveEntrance(ServerLevel level, BlockPos floorCenter) {
		BlockState air = Blocks.AIR.defaultBlockState();
		for (int dx = 2; dx <= 8; dx++) {
			for (int dy = 1; dy <= 3; dy++) {
				for (int dz = -1; dz <= 1; dz++) {
					level.setBlock(floorCenter.offset(dx, dy, dz), air, ArenaBuilder.ARENA_BLOCK_FLAGS);
				}
			}
		}
	}

	private static void placeInnerChests(ServerLevel level, BlockPos floorCenter, RandomSource random, List<BlockPos> placed) {
		for (int[] offset : INNER_CHEST_OFFSETS) {
			BlockPos pos = floorCenter.offset(offset[0], 1, offset[1]);
			if (!level.getBlockState(pos).isAir() || !level.getBlockState(pos.above()).isAir()
					|| !level.getBlockState(pos.below()).isSolid()) {
				continue;
			}
			Direction facing = offset[1] < 0 ? Direction.SOUTH : Direction.NORTH;
			level.setBlock(pos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing), ArenaBuilder.ARENA_BLOCK_FLAGS);
			if (level.getBlockEntity(pos) instanceof ChestBlockEntity chest) {
				LootTable.stockInnerChest(chest, random);
				placed.add(pos.immutable());
			}
		}
	}

	private static void placeAndStockChests(ServerLevel level, BlockPos floorCenter, RandomSource random,
			MatchSettings settings, List<BlockPos> placed, boolean hollow) {
		int chestCount = settings.chestCount();
		for (int i = 0; i < chestCount; i++) {
			// Offset by half a step so no chest sits exactly at the horn's mouth or the platform axis.
			double angle = Math.PI * 2.0 * (i + 0.5) / chestCount;
			for (double radius : GamesConfig.CORNUCOPIA_CHEST_RADII) {
				int dx = (int) Math.round(Math.cos(angle) * radius);
				int dz = (int) Math.round(Math.sin(angle) * radius);
				if (hollow && dx >= 2 && Math.abs(dz) <= 1) {
					continue;
				}
				BlockPos chestPos = floorCenter.offset(dx, 1, dz);
				if (!canPlaceChest(level, chestPos, placed)) {
					continue;
				}
				Direction facing = cardinalDirection(dx, dz);
				level.setBlock(chestPos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing), ArenaBuilder.ARENA_BLOCK_FLAGS);
				if (level.getBlockEntity(chestPos) instanceof ChestBlockEntity chest) {
					LootTable.stockChest(chest, random);
					placed.add(chestPos.immutable());
					break;
				}
			}
		}
	}

	private static boolean canPlaceChest(ServerLevel level, BlockPos pos, List<BlockPos> placed) {
		// A chest needs a solid floor and two free blocks for the chest and its lid.
		if (!level.getBlockState(pos.below()).isSolid()) {
			return false;
		}
		if (!level.getBlockState(pos).isAir() || !level.getBlockState(pos.above()).isAir()) {
			return false;
		}
		// Keep chests apart so they never merge into double chests or block each other's loot access.
		for (BlockPos other : placed) {
			if (Math.abs(other.getX() - pos.getX()) <= 1 && Math.abs(other.getZ() - pos.getZ()) <= 1) {
				return false;
			}
		}
		return true;
	}

	private static Direction cardinalDirection(double dx, double dz) {
		if (Math.abs(dx) >= Math.abs(dz)) {
			return dx >= 0 ? Direction.EAST : Direction.WEST;
		}
		return dz >= 0 ? Direction.SOUTH : Direction.NORTH;
	}
}
