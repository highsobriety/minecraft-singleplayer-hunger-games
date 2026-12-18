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
import java.util.List;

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
 * sculpture, a glowing stone circle, a circular hedge maze, or a bonfire camp. Optional random
 * structures come from {@link ArenaStructures}.</p>
 */
public final class ArenaBuilder {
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
		plantTrees(level, floorCenter, random, settings, theme);
		// A dense tree belt surrounds the flat base, with more trees spread through the natural land.
		plantOutskirtTrees(level, floorCenter, random, settings, theme);
		// Optional random structures with extra loot chests. Built after trees so they clear their spot.
		chestPositions.addAll(ArenaStructures.build(level, floorCenter, random, settings, theme));
		// The dome always scales with the arena radius, so bigger arenas get a bigger dome.
		ArenaDome.build(level, floorCenter, settings);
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

		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				double r = Math.sqrt(dx * dx + dz * dz);
				if (r > radius) {
					continue;
				}
				BlockState topState;
				if (r <= plazaRadius) {
					topState = r > plazaRadius - 1.5 ? plazaEdge : plazaCenter;
				} else {
					topState = ground;
					if (patch != null && theme.patchChance() > 0.0F && random.nextFloat() < theme.patchChance()) {
						topState = patch;
					}
				}

				for (int dy = -GamesConfig.BASE_DEPTH; dy <= GamesConfig.CLEAR_HEIGHT; dy++) {
					BlockState target;
					if (dy > 0) {
						target = air;
					} else if (dy == 0) {
						target = topState;
					} else if (dy >= -2) {
						target = filler;
					} else {
						target = stone;
					}
					cursor.set(cx + dx, floorY + dy, cz + dz);
					setIfChanged(level, cursor, target);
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

		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				double r = Math.sqrt(dx * dx + dz * dz);
				if (r < forestInner + 1.5 || r > radius - 1.0) {
					continue;
				}
				BlockPos groundPos = new BlockPos(cx + dx, floorY, cz + dz);
				if (!theme.isGround(level.getBlockState(groundPos))) {
					continue;
				}
				if (random.nextFloat() < theme.coverChance()) {
					BlockPos plantPos = groundPos.above();
					if (level.getBlockState(plantPos).isAir()) {
						Block plant = cover[random.nextInt(cover.length)];
						level.setBlock(plantPos, plant.defaultBlockState(), 2);
					}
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
					level.setBlock(column.offset(ox, 0, oz), state, 2);
				}
			}
			if (centerStyle == ArenaCenterStyle.LAKE) {
				// A pillar from the platform down through the water to the lake bed.
				for (int depth = 0; depth >= -GamesConfig.LAKE_DEPTH; depth--) {
					level.setBlock(column.offset(0, -GamesConfig.PLATFORM_HEIGHT + depth, 0), base, 2);
				}
			}
		}
	}

	private static void plantTrees(ServerLevel level, BlockPos floorCenter, RandomSource random,
			MatchSettings settings, ArenaTheme theme) {
		if (theme.trees().length == 0) {
			return;
		}
		int cx = floorCenter.getX();
		int cz = floorCenter.getZ();
		int floorY = floorCenter.getY();
		int radius = settings.arenaRadius();
		double forestInner = settings.forestInnerRadius();
		List<BlockPos> trunks = new ArrayList<>();
		int attempts = 0;

		while (trunks.size() < settings.treeMaxCount() && attempts < settings.treeAttempts()) {
			attempts++;
			double angle = random.nextDouble() * Math.PI * 2.0;
			double r = Mth.nextDouble(random, forestInner + 1.0, radius - 2.2);
			int dx = (int) Math.round(Math.cos(angle) * r);
			int dz = (int) Math.round(Math.sin(angle) * r);
			double actualR = Math.sqrt(dx * dx + dz * dz);
			if (actualR < forestInner + 1.0 || actualR > radius - 1.8) {
				continue;
			}

			BlockPos trunkBase = new BlockPos(cx + dx, floorY, cz + dz);
			if (!level.getBlockState(trunkBase).is(theme.groundBlock())) {
				continue;
			}
			boolean tooClose = false;
			for (BlockPos other : trunks) {
				if (Math.abs(other.getX() - trunkBase.getX()) <= 2 && Math.abs(other.getZ() - trunkBase.getZ()) <= 2) {
					tooClose = true;
					break;
				}
			}
			if (tooClose) {
				continue;
			}

			ArenaTheme.TreeType tree = theme.pickTree(random);
			if (tree == null) {
				continue;
			}
			growTree(level, trunkBase, 4 + random.nextInt(3), tree.log(), tree.leaves());
			trunks.add(trunkBase.immutable());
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
		List<BlockPos> trunks = new ArrayList<>();

		// Belt right outside the flat base: the tree line around the arena center.
		double lineSpacing = GamesConfig.TREE_LINE_SPACING;
		int lineLimit = (int) Math.ceil(lineOuter / lineSpacing);
		for (int ix = -lineLimit; ix <= lineLimit; ix++) {
			for (int iz = -lineLimit; iz <= lineLimit; iz++) {
				int dx = (int) Math.round(ix * lineSpacing + (random.nextDouble() - 0.5D) * lineSpacing * 0.8D);
				int dz = (int) Math.round(iz * lineSpacing + (random.nextDouble() - 0.5D) * lineSpacing * 0.8D);
				double r = Math.sqrt((double) dx * dx + (double) dz * dz);
				if (r < lineInner || r > Math.min(lineOuter, maxRadius)) {
					continue;
				}
				if (random.nextDouble() >= GamesConfig.TREE_LINE_CHANCE) {
					continue;
				}
				tryGrowOutskirtTree(level, floorCenter, cx + dx, cz + dz, dx, dz, random, theme, trunks,
						domeRadius, domeHeight, domeDepth, floorY);
			}
		}

		// Scattered trees through the rest of the natural land, out to near the dome.
		double scatterInner = Math.min(maxRadius, lineOuter + 1.5D);
		double spacing = GamesConfig.OUTSKIRT_TREE_SPACING;
		int limit = (int) Math.ceil(maxRadius / spacing);
		for (int ix = -limit; ix <= limit; ix++) {
			for (int iz = -limit; iz <= limit; iz++) {
				int dx = (int) Math.round(ix * spacing + (random.nextDouble() - 0.5D) * spacing * 0.8D);
				int dz = (int) Math.round(iz * spacing + (random.nextDouble() - 0.5D) * spacing * 0.8D);
				double r = Math.sqrt((double) dx * dx + (double) dz * dz);
				if (r < scatterInner || r > maxRadius) {
					continue;
				}
				if (random.nextDouble() >= GamesConfig.OUTSKIRT_TREE_CHANCE) {
					continue;
				}
				tryGrowOutskirtTree(level, floorCenter, cx + dx, cz + dz, dx, dz, random, theme, trunks,
						domeRadius, domeHeight, domeDepth, floorY);
			}
		}
	}

	private static void tryGrowOutskirtTree(ServerLevel level, BlockPos floorCenter, int x, int z,
			int dx, int dz, RandomSource random, ArenaTheme theme, List<BlockPos> trunks,
			double domeRadius, double domeHeight, int domeDepth, int floorY) {
		int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
		if (y <= level.getMinBuildHeight() + 2 || y >= level.getMaxBuildHeight() - 12) {
			return;
		}
		BlockPos stand = new BlockPos(x, y, z);
		BlockState above = level.getBlockState(stand);
		if (!above.isAir() && !above.canBeReplaced()) {
			return;
		}
		BlockPos base = stand.below();
		BlockState ground = level.getBlockState(base);
		if (!ground.isSolid() || !ground.getFluidState().isEmpty()
				|| ground.getBlock() instanceof LeavesBlock || ground.is(BlockTags.LOGS)) {
			return;
		}
		for (BlockPos other : trunks) {
			if (Math.abs(other.getX() - x) <= 2 && Math.abs(other.getZ() - z) <= 2) {
				return;
			}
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
		trunks.add(base.immutable());
	}

	private static void growTree(ServerLevel level, BlockPos trunkBase, int trunkHeight, Block log, Block leaves) {
		for (int y = 1; y <= trunkHeight; y++) {
			BlockPos trunkPos = trunkBase.above(y);
			if (level.getBlockState(trunkPos).isAir() || level.getBlockState(trunkPos).canBeReplaced()) {
				level.setBlock(trunkPos, log.defaultBlockState(), 2);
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
					level.setBlock(leafPos, leafState, 2);
				}
			}
		}
	}

	private static void setIfChanged(ServerLevel level, BlockPos pos, BlockState state) {
		if (level.getBlockState(pos) != state) {
			level.setBlock(pos, state, 2);
		}
	}
}
