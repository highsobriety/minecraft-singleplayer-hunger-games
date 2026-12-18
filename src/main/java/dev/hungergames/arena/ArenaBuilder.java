package dev.hungergames.arena;

import dev.hungergames.config.GamesConfig;
import dev.hungergames.game.MatchSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Builds the arena: a flat circular base area with a plaza and Cornucopia in the middle,
 * starting platforms in a ring, and a themed forest ring on the outside of the base.
 *
 * <p>The land beyond the base is left as natural terrain and wildlife. A glass
 * {@link ArenaDome} wraps the base, the natural ring and an underground skirt so everyone
 * stays inside the play area during the match.</p>
 *
 * <p>Sizes come from the {@link MatchSettings} for this match, so the same builder can make
 * small and large arenas. The dome radius is derived from the same arena radius, so it grows
 * with every preset. Terrain follows the biome at the center through {@link ArenaTheme},
 * the platforms and Cornucopia sometimes use a random style from {@link PlatformStyle} and
 * {@link CornucopiaStyle}. The flat center is picked at random from {@link ArenaCenterStyle}:
 * the classic Cornucopia plaza, a lake with an island and twelve spokes, a flower garden with a
 * sculpture, a glowing stone circle, a circular hedge maze, a bonfire camp, a stepped stone
 * amphitheater, an open crystal geode, or a grove of giant glowing mushrooms. Optional random
 * structures come from {@link ArenaStructures}.</p>
 */
public final class ArenaBuilder {
	/** Block flags for arena edits: send updates to clients and never drop items from broken plants. */
	public static final int ARENA_BLOCK_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS;

	private ArenaBuilder() {
	}

	/**
	 * Builds the complete arena and returns the positions of the stocked Cornucopia chests.
	 *
	 * @param floorCenter block position of the center of the arena floor
	 * @param settings    match options chosen in the setup screen
	 */
	public static List<BlockPos> build(ServerLevel level, BlockPos floorCenter, RandomSource random, MatchSettings settings) {
		ArenaTheme theme = ArenaTheme.forLevel(level, floorCenter);
		PlatformStyle platformStyle = PlatformStyle.pick(random);
		ArenaCenterStyle centerStyle = ArenaCenterStyle.pick(random);
		ArenaDomeData.get(level).setCenterStyle(centerStyle);
		layGround(level, floorCenter, random, settings, theme);
		decorateForestFloor(level, floorCenter, random, settings, theme);
		// Builds the random flat-center look (classic Cornucopia, lake or sculpture garden) and its chests.
		List<BlockPos> chestPositions = new ArrayList<>(
				ArenaCenterBuilder.build(level, floorCenter, random, settings, theme, centerStyle));
		buildPlatforms(level, floorCenter, settings, platformStyle, centerStyle);
		TreeGrid centerRing = new TreeGrid();
		plantTrees(level, floorCenter, random, settings, theme, centerStyle, centerRing);
		// Bushes, cacti, flowers, ruins and style features in a pattern around the flat center.
		ArenaCenterDecor.decorate(level, floorCenter, random, settings, theme, centerStyle, centerRing);
		// A dense tree belt surrounds the flat base, with more trees spread through the natural land.
		plantOutskirtTrees(level, floorCenter, random, settings, theme);
		// Optional random structures with extra loot chests. Built after trees so they clear their spot.
		chestPositions.addAll(ArenaStructures.build(level, floorCenter, random, settings, theme));
		// The dome always scales with the arena radius, so bigger arenas get a bigger dome.
		ArenaDome.build(level, floorCenter, settings);
		// Clear any items or stray mobs left on the flat floor by generation.
		ArenaCleanup.clearFloorEntities(level, floorCenter, settings);
		ArenaWildlife.spawn(level, floorCenter, random, settings, theme);
		return List.copyOf(chestPositions);
	}

	/** Lays the flat base: themed top block, filler and a solid foundation. Outer land is untouched. */
	private static void layGround(ServerLevel level, BlockPos floorCenter, RandomSource random,
			MatchSettings settings, ArenaTheme theme) {
		int cx = floorCenter.getX();
		int cz = floorCenter.getZ();
		int floorY = floorCenter.getY();
		int radius = settings.arenaRadius();
		double plazaRadius = settings.plazaRadius();
		BlockState air = Blocks.AIR.defaultBlockState();
		BlockState stone = Blocks.STONE.defaultBlockState();
		BlockState filler = theme.fillerBlock().defaultBlockState();
		BlockState ground = theme.groundBlock().defaultBlockState();
		BlockState patch = theme.patchBlock() == null ? null : theme.patchBlock().defaultBlockState();
		BlockState plazaCenter = theme.plazaCenterBlock().defaultBlockState();
		BlockState plazaEdge = theme.plazaEdgeBlock().defaultBlockState();
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
		double radiusSq = (double) radius * radius;
		double plazaSq = plazaRadius * plazaRadius;
		double plazaEdgeSq = (plazaRadius - 1.5D) * (plazaRadius - 1.5D);
		float patchChance = patch != null ? theme.patchChance() : 0.0F;

		for (int dx = -radius; dx <= radius; dx++) {
			double dxSq = (double) dx * dx;
			if (dxSq > radiusSq) {
				continue;
			}
			// Only visit columns inside the circle, and compare squared radii (no sqrt per block).
			int dzLimit = (int) Math.sqrt(radiusSq - dxSq);
			for (int dz = -dzLimit; dz <= dzLimit; dz++) {
				double rSq = dxSq + (double) dz * dz;
				BlockState topState;
				if (rSq <= plazaSq) {
					topState = rSq > plazaEdgeSq ? plazaEdge : plazaCenter;
				} else {
					topState = ground;
					if (patchChance > 0.0F && random.nextFloat() < patchChance) {
						topState = patch;
					}
				}

				int wx = cx + dx;
				int wz = cz + dz;
				cursor.set(wx, floorY, wz);
				setIfChanged(level, cursor, topState);
				for (int dy = 1; dy <= GamesConfig.CLEAR_HEIGHT; dy++) {
					cursor.set(wx, floorY + dy, wz);
					setIfChanged(level, cursor, air);
				}
				for (int dy = -1; dy >= -GamesConfig.BASE_DEPTH; dy--) {
					cursor.set(wx, floorY + dy, wz);
					setIfChanged(level, cursor, dy >= -2 ? filler : stone);
				}
			}
		}
	}

	private static void decorateForestFloor(ServerLevel level, BlockPos floorCenter, RandomSource random,
			MatchSettings settings, ArenaTheme theme) {
		Block[] cover = theme.coverBlocks();
		if (cover.length == 0 || theme.coverChance() <= 0.0F) {
			return;
		}
		int cx = floorCenter.getX();
		int cz = floorCenter.getZ();
		int floorY = floorCenter.getY();
		int radius = settings.arenaRadius();
		double forestInner = settings.forestInnerRadius();
		double innerSq = (forestInner + 1.5D) * (forestInner + 1.5D);
		double outerSq = (radius - 1.0D) * (radius - 1.0D);
		float coverChance = theme.coverChance();
		if (outerSq <= innerSq) {
			return;
		}
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

		for (int dx = -(int) Math.ceil(radius - 1.0D); dx <= (int) Math.ceil(radius - 1.0D); dx++) {
			double dxSq = (double) dx * dx;
			if (dxSq > outerSq) {
				continue;
			}
			int dzLimit = (int) Math.sqrt(outerSq - dxSq);
			for (int dz = -dzLimit; dz <= dzLimit; dz++) {
				if (dxSq + (double) dz * dz < innerSq) {
					continue;
				}
				// Roll first: most columns get no plant, so skip the block lookups for them.
				if (random.nextFloat() >= coverChance) {
					continue;
				}
				int wx = cx + dx;
				int wz = cz + dz;
				cursor.set(wx, floorY, wz);
				if (!theme.isGround(level.getBlockState(cursor))) {
					continue;
				}
				cursor.setY(floorY + 1);
				if (level.getBlockState(cursor).isAir()) {
					Block plant = cover[random.nextInt(cover.length)];
					level.setBlock(cursor, plant.defaultBlockState(), ARENA_BLOCK_FLAGS);
				}
			}
		}
	}

	private static void buildPlatforms(ServerLevel level, BlockPos floorCenter, MatchSettings settings,
			PlatformStyle style, ArenaCenterStyle centerStyle) {
		BlockState base = style.baseBlock().defaultBlockState();
		BlockState corner = style.cornerBlock().defaultBlockState();
		BlockState center = style.centerBlock().defaultBlockState();
		int half = GamesConfig.PLATFORM_HALF_SIZE;

		for (int index = 0; index < settings.platformCount(); index++) {
			BlockPos column = ArenaLayout.platformColumn(settings, floorCenter, index);
			for (int ox = -half; ox <= half; ox++) {
				for (int oz = -half; oz <= half; oz++) {
					boolean isCenter = ox == 0 && oz == 0;
					boolean isCorner = Math.abs(ox) == half && Math.abs(oz) == half;
					BlockState state = isCenter ? center : (isCorner ? corner : base);
					level.setBlock(column.offset(ox, 0, oz), state, ARENA_BLOCK_FLAGS);
				}
			}
			if (centerStyle == ArenaCenterStyle.LAKE) {
				// A pillar from the platform down through the water to the lake bed.
				for (int depth = 0; depth >= -GamesConfig.LAKE_DEPTH; depth--) {
					level.setBlock(column.offset(0, -GamesConfig.PLATFORM_HEIGHT + depth, 0), base, ARENA_BLOCK_FLAGS);
				}
			}
		}
	}

	private static void plantTrees(ServerLevel level, BlockPos floorCenter, RandomSource random,
			MatchSettings settings, ArenaTheme theme, ArenaCenterStyle centerStyle, TreeGrid trunks) {
		if (theme.trees().length == 0) {
			return;
		}
		int cx = floorCenter.getX();
		int cz = floorCenter.getZ();
		int floorY = floorCenter.getY();
		int radius = settings.arenaRadius();
		double forestInner = settings.forestInnerRadius();
		int treeCount = 0;
		int maxTrees = settings.treeMaxCount();
		if (centerStyle != ArenaCenterStyle.CLASSIC && centerStyle != ArenaCenterStyle.LAKE) {
			maxTrees = Math.max(4, (int) Math.round(maxTrees * GamesConfig.CENTER_DECOR_TREE_SHARE));
		}
		int attempts = 0;
		int maxAttempts = settings.treeAttempts();
		double minR = forestInner + 1.0D;
		double maxR = radius - 2.2D;
		BlockPos.MutableBlockPos trunkCursor = new BlockPos.MutableBlockPos();

		while (treeCount < maxTrees && attempts < maxAttempts) {
			attempts++;
			double angle = random.nextDouble() * Math.PI * 2.0;
			double r = Mth.nextDouble(random, minR, maxR);
			int dx = (int) Math.round(Math.cos(angle) * r);
			int dz = (int) Math.round(Math.sin(angle) * r);
			double actualR = Math.sqrt(dx * dx + dz * dz);
			if (actualR < minR || actualR > radius - 1.8) {
				continue;
			}

			int wx = cx + dx;
			int wz = cz + dz;
			trunkCursor.set(wx, floorY, wz);
			if (!level.getBlockState(trunkCursor).is(theme.groundBlock())) {
				continue;
			}
			if (trunks.tooClose(wx, wz)) {
				continue;
			}

			ArenaTheme.TreeType tree = theme.pickTree(random);
			if (tree == null) {
				continue;
			}
			growTree(level, trunkCursor.set(wx, floorY, wz), 4 + random.nextInt(3), tree.log(), tree.leaves());
			trunks.add(wx, wz);
			treeCount++;
		}
	}

	/**
	 * Plants a tree belt just outside the flat base and scattered trees across the rest of
	 * the natural ring. Trees use the biome theme and stay clear of the dome shell.
	 */
	private static void plantOutskirtTrees(ServerLevel level, BlockPos floorCenter, RandomSource random,
			MatchSettings settings, ArenaTheme theme) {
		if (theme.trees().length == 0) {
			return;
		}
		int cx = floorCenter.getX();
		int cz = floorCenter.getZ();
		int floorY = floorCenter.getY();
		double domeRadius = settings.domeRadius();
		double domeHeight = ArenaDome.domeHeight(level, floorY, domeRadius);
		int domeDepth = ArenaDome.domeDepth(level, floorY);
		double maxRadius = domeRadius - GamesConfig.TREE_DOME_GAP;
		double lineInner = settings.arenaRadius() + 1.5D;
		double lineOuter = lineInner + GamesConfig.TREE_LINE_WIDTH;
		if (maxRadius <= lineInner + 2.0D) {
			return;
		}
		BlockPos.MutableBlockPos standCursor = new BlockPos.MutableBlockPos();
		BlockPos.MutableBlockPos baseCursor = new BlockPos.MutableBlockPos();
		TreeGrid trunks = new TreeGrid();

		// Belt right outside the flat base: the tree line around the arena center.
		double lineSpacing = GamesConfig.TREE_LINE_SPACING;
		int lineLimit = (int) Math.ceil(lineOuter / lineSpacing);
		double lineMinSq = lineInner * lineInner;
		double lineMax = Math.min(lineOuter, maxRadius);
		double lineMaxSq = lineMax * lineMax;
		for (int ix = -lineLimit; ix <= lineLimit; ix++) {
			for (int iz = -lineLimit; iz <= lineLimit; iz++) {
				int dx = (int) Math.round(ix * lineSpacing + (random.nextDouble() - 0.5D) * lineSpacing * 0.8D);
				int dz = (int) Math.round(iz * lineSpacing + (random.nextDouble() - 0.5D) * lineSpacing * 0.8D);
				double rSq = (double) dx * dx + (double) dz * dz;
				if (rSq < lineMinSq || rSq > lineMaxSq) {
					continue;
				}
				if (random.nextDouble() >= GamesConfig.TREE_LINE_CHANCE) {
					continue;
				}
				tryGrowOutskirtTree(level, cx + dx, cz + dz, dx, dz, random, theme, trunks,
						standCursor, baseCursor, domeRadius, domeHeight, domeDepth, floorY);
			}
		}

		// Scattered trees through the rest of the natural land, out to near the dome.
		double scatterInner = Math.min(maxRadius, lineOuter + 1.5D);
		double scatterMinSq = scatterInner * scatterInner;
		double scatterMaxSq = maxRadius * maxRadius;
		double spacing = GamesConfig.OUTSKIRT_TREE_SPACING;
		int limit = (int) Math.ceil(maxRadius / spacing);
		for (int ix = -limit; ix <= limit; ix++) {
			for (int iz = -limit; iz <= limit; iz++) {
				int dx = (int) Math.round(ix * spacing + (random.nextDouble() - 0.5D) * spacing * 0.8D);
				int dz = (int) Math.round(iz * spacing + (random.nextDouble() - 0.5D) * spacing * 0.8D);
				double rSq = (double) dx * dx + (double) dz * dz;
				if (rSq < scatterMinSq || rSq > scatterMaxSq) {
					continue;
				}
				if (random.nextDouble() >= GamesConfig.OUTSKIRT_TREE_CHANCE) {
					continue;
				}
				tryGrowOutskirtTree(level, cx + dx, cz + dz, dx, dz, random, theme, trunks,
						standCursor, baseCursor, domeRadius, domeHeight, domeDepth, floorY);
			}
		}
	}

	private static void tryGrowOutskirtTree(ServerLevel level, int x, int z,
			int dx, int dz, RandomSource random, ArenaTheme theme, TreeGrid trunks,
			BlockPos.MutableBlockPos stand, BlockPos.MutableBlockPos base,
			double domeRadius, double domeHeight, int domeDepth, int floorY) {
		int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
		if (y <= level.getMinBuildHeight() + 2 || y >= level.getMaxBuildHeight() - 12) {
			return;
		}
		stand.set(x, y, z);
		BlockState above = level.getBlockState(stand);
		if (!above.isAir() && !above.canBeReplaced()) {
			return;
		}
		base.set(x, y - 1, z);
		BlockState ground = level.getBlockState(base);
		if (!ground.isSolid() || !ground.getFluidState().isEmpty()
				|| ground.getBlock() instanceof LeavesBlock || ground.is(BlockTags.LOGS)) {
			return;
		}
		if (trunks.tooClose(x, z)) {
			return;
		}
		ArenaTheme.TreeType tree = theme.pickTree(random);
		if (tree == null) {
			return;
		}
		int height = 5 + random.nextInt(3);
		int topDy = base.getY() + height + 2 - floorY;
		if (!ArenaDome.isInside(dx, topDy, dz, domeRadius, domeHeight, domeDepth)) {
			return;
		}
		growTree(level, base, height, tree.log(), tree.leaves());
		trunks.add(x, z);
	}

	/** O(1) trunk proximity check over a small grid, replacing a scan of every placed tree. */
	static final class TreeGrid {
		private final Set<Long> cells = new HashSet<>();

		private static long key(int x, int z) {
			return ((long) x << 32) ^ (z & 0xFFFFFFFFL);
		}

		boolean tooClose(int x, int z) {
			for (int dx = -2; dx <= 2; dx++) {
				for (int dz = -2; dz <= 2; dz++) {
					if (cells.contains(key(x + dx, z + dz))) {
						return true;
					}
				}
			}
			return false;
		}

		void add(int x, int z) {
			cells.add(key(x, z));
		}
	}

	private static void growTree(ServerLevel level, BlockPos trunkBase, int trunkHeight, Block log, Block leaves) {
		for (int y = 1; y <= trunkHeight; y++) {
			BlockPos trunkPos = trunkBase.above(y);
			if (level.getBlockState(trunkPos).isAir() || level.getBlockState(trunkPos).canBeReplaced()) {
				level.setBlock(trunkPos, log.defaultBlockState(), ARENA_BLOCK_FLAGS);
			}
		}
		BlockState leafState = leaves.defaultBlockState()
				.setValue(LeavesBlock.DISTANCE, 1)
				.setValue(LeavesBlock.PERSISTENT, true);
		placeLeafLayer(level, trunkBase, trunkHeight + 1, 1, false, leafState);
		placeLeafLayer(level, trunkBase, trunkHeight, 2, false, leafState);
		placeLeafLayer(level, trunkBase, trunkHeight - 1, 2, true, leafState);
		placeLeafLayer(level, trunkBase, trunkHeight - 2, 1, false, leafState);
	}

	private static void placeLeafLayer(ServerLevel level, BlockPos trunkBase, int relativeY, int radius, boolean includeCorners, BlockState leafState) {
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				boolean corner = Math.abs(dx) == radius && Math.abs(dz) == radius;
				if (corner && !includeCorners) {
					continue;
				}
				BlockPos leafPos = trunkBase.offset(dx, relativeY, dz);
				if (level.getBlockState(leafPos).isAir()) {
					level.setBlock(leafPos, leafState, ARENA_BLOCK_FLAGS);
				}
			}
		}
	}

	private static void setIfChanged(ServerLevel level, BlockPos pos, BlockState state) {
		if (level.getBlockState(pos) != state) {
			level.setBlock(pos, state, ARENA_BLOCK_FLAGS);
		}
	}
}
