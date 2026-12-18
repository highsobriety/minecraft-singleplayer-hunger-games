package dev.hungergames.arena;

import dev.hungergames.config.GamesConfig;
import dev.hungergames.game.MatchSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Biome and center-style decoration for the forest ring around the flat center.
 *
 * <p>Instead of only trees, each center style gets a tidy ring of bushes, cacti, flowers,
 * small ruins or style features (pedestals, standing stones, hedges, camp logs, crystals
 * or giant mushrooms). Features sit in evenly spaced angular slots with a slight radial wave,
 * so the ring has a clear pattern around the middle area. Desert and badlands themes use
 * cacti, dead bushes and sandstone or terracotta ruins instead of leafy bushes.</p>
 */
public final class ArenaCenterDecor {
	/** Feature types used in the patterned center ring. */
	public enum OutskirtFeature {
		CACTUS,
		LEAF_BUSH,
		FLOWERS,
		RUIN,
		STANDING_STONE,
		HEDGE,
		CAMP_LOG,
		CRYSTAL_CLUSTER,
		MUSHROOM_CLUSTER,
		PEDESTAL
	}

	private ArenaCenterDecor() {
	}

	/** Number of angular slots around a ring of this radius. */
	public static int outskirtSlotCount(double ringRadius) {
		return Math.max(12, (int) Math.round(Math.PI * 2.0D * ringRadius
				/ Math.max(1.0D, GamesConfig.CENTER_DECOR_SLOT_SPACING)));
	}

	/** Feature cycle for this biome theme and center style. */
	public static List<OutskirtFeature> featuresFor(ArenaTheme theme, ArenaCenterStyle style) {
		List<OutskirtFeature> features = new ArrayList<>();
		OutskirtFeature signature = switch (style) {
			case SCULPTURE -> OutskirtFeature.PEDESTAL;
			case STONE_CIRCLE -> OutskirtFeature.STANDING_STONE;
			case HEDGE_MAZE -> OutskirtFeature.HEDGE;
			case BONFIRE -> OutskirtFeature.CAMP_LOG;
			case AMPHITHEATER -> OutskirtFeature.RUIN;
			case CRYSTAL_GEODE -> OutskirtFeature.CRYSTAL_CLUSTER;
			case MUSHROOM_GROVE -> OutskirtFeature.MUSHROOM_CLUSTER;
			case CLASSIC, LAKE -> null;
		};
		boolean dry = theme == ArenaTheme.DESERT || theme == ArenaTheme.BADLANDS;
		if (dry) {
			features.add(OutskirtFeature.CACTUS);
			features.add(OutskirtFeature.RUIN);
			features.add(OutskirtFeature.FLOWERS);
			features.add(OutskirtFeature.CACTUS);
			if (signature != null && signature != OutskirtFeature.RUIN) {
				features.add(signature);
			}
		} else {
			if (signature != null) {
				features.add(signature);
			}
			features.add(OutskirtFeature.LEAF_BUSH);
			features.add(OutskirtFeature.FLOWERS);
			if (signature != OutskirtFeature.RUIN) {
				features.add(OutskirtFeature.RUIN);
			}
			if (features.size() < 4) {
				features.add(OutskirtFeature.LEAF_BUSH);
			}
		}
		return List.copyOf(features);
	}

	/** Plants the patterned ring of features around the flat center. */
	public static void decorate(ServerLevel level, BlockPos floorCenter, RandomSource random, MatchSettings settings,
			ArenaTheme theme, ArenaCenterStyle style, ArenaBuilder.TreeGrid occupied) {
		int floorY = floorCenter.getY();
		double inset = GamesConfig.CENTER_DECOR_RING_INSET;
		double inner = settings.forestInnerRadius() + inset;
		double outer = settings.arenaRadius() - inset - 1.0D;
		if (outer <= inner + 0.5D) {
			return;
		}
		double mid = (inner + outer) * 0.5D;
		int slots = outskirtSlotCount(mid);
		int step = Math.max(1, GamesConfig.CENTER_DECOR_SLOT_STEP);
		double phase = (style.ordinal() * 0.6180339887498949D + random.nextDouble() * 0.05D) * Math.PI * 2.0D;
		List<OutskirtFeature> features = featuresFor(theme, style);
		int cycleOffset = Math.floorMod(style.ordinal() + theme.ordinal() * 2, features.size());
		for (int slot = 0; slot < slots; slot += step) {
			int index = slot / step;
			double angle = phase + slot * Math.PI * 2.0D / slots + (random.nextDouble() - 0.5D) * 0.08D;
			double wave = ((index & 1) == 0 ? -1.0D : 1.0D) * GamesConfig.CENTER_DECOR_RADIAL_WAVE;
			double ringRadius = Mth.clamp(mid + wave + (random.nextDouble() - 0.5D) * 0.4D, inner, outer);
			int x = floorCenter.getX() + (int) Math.round(Math.cos(angle) * ringRadius);
			int z = floorCenter.getZ() + (int) Math.round(Math.sin(angle) * ringRadius);
			if (occupied.tooClose(x, z) || !isOpenGround(level, x, floorY, z, theme)) {
				continue;
			}
			OutskirtFeature feature = features.get(Math.floorMod(index + cycleOffset, features.size()));
			if (placeFeature(level, random, theme, feature, x, floorY, z, angle)) {
				occupied.add(x, z);
				if (feature != OutskirtFeature.FLOWERS) {
					scatterFlowers(level, random, theme, x, floorY, z);
				}
			}
		}
	}

	private static boolean isOpenGround(ServerLevel level, int x, int floorY, int z, ArenaTheme theme) {
		BlockPos groundPos = new BlockPos(x, floorY, z);
		return theme.isGround(level.getBlockState(groundPos))
				&& level.getBlockState(groundPos.above()).isAir();
	}

	private static boolean put(ServerLevel level, int x, int y, int z, BlockState state) {
		BlockPos pos = new BlockPos(x, y, z);
		BlockState current = level.getBlockState(pos);
		if (!current.isAir() && !current.canBeReplaced()) {
			return false;
		}
		level.setBlock(pos, state, ArenaBuilder.ARENA_BLOCK_FLAGS);
		return true;
	}

	private static boolean placeFeature(ServerLevel level, RandomSource random, ArenaTheme theme,
			OutskirtFeature feature, int x, int floorY, int z, double angle) {
		return switch (feature) {
			case CACTUS -> placeCactus(level, random, theme, x, floorY, z, angle);
			case LEAF_BUSH -> placeLeafBush(level, random, theme, x, floorY, z);
			case FLOWERS -> placeFlowers(level, random, theme, x, floorY, z);
			case RUIN -> placeRuin(level, random, theme, x, floorY, z, angle);
			case STANDING_STONE -> placeStandingStone(level, random, theme, x, floorY, z);
			case HEDGE -> placeHedge(level, random, theme, x, floorY, z, angle);
			case CAMP_LOG -> placeCampLogs(level, random, theme, x, floorY, z);
			case CRYSTAL_CLUSTER -> placeCrystalCluster(level, random, theme, x, floorY, z);
			case MUSHROOM_CLUSTER -> placeMushroomCluster(level, random, x, floorY, z);
			case PEDESTAL -> placePedestal(level, random, theme, x, floorY, z);
		};
	}

	private static boolean placeCactus(ServerLevel level, RandomSource random, ArenaTheme theme,
			int x, int floorY, int z, double angle) {
		if (!isOpenGround(level, x, floorY, z, theme)) {
			return false;
		}
		int height = 2 + random.nextInt(2);
		boolean placed = false;
		BlockState cactus = Blocks.CACTUS.defaultBlockState();
		for (int oy = 1; oy <= height; oy++) {
			placed |= put(level, x, floorY + oy, z, cactus);
		}
		// A smaller companion cactus beside the main one.
		double tangent = angle + Math.PI / 2.0D;
		int ox = (int) Math.round(Math.cos(tangent) * 2.0D);
		int oz = (int) Math.round(Math.sin(tangent) * 2.0D);
		int sx = x + ox;
		int sz = z + oz;
		if (isOpenGround(level, sx, floorY, sz, theme)) {
			int small = 1 + random.nextInt(2);
			for (int oy = 1; oy <= small; oy++) {
				put(level, sx, floorY + oy, sz, cactus);
			}
			placed = true;
		}
		return placed;
	}

	private static boolean placeLeafBush(ServerLevel level, RandomSource random, ArenaTheme theme,
			int x, int floorY, int z) {
		BlockState leaves = leavesState(leafBlockFor(theme, random));
		int height = 2 + random.nextInt(2);
		boolean placed = false;
		for (int layer = 0; layer < height; layer++) {
			boolean top = layer == height - 1;
			for (int dx = -1; dx <= 1; dx++) {
				for (int dz = -1; dz <= 1; dz++) {
					boolean corner = Math.abs(dx) == 1 && Math.abs(dz) == 1;
					if (corner && (top || random.nextBoolean())) {
						continue;
					}
					placed |= put(level, x + dx, floorY + 1 + layer, z + dz, leaves);
				}
			}
		}
		return placed;
	}

	private static boolean placeFlowers(ServerLevel level, RandomSource random, ArenaTheme theme,
			int x, int floorY, int z) {
		Block[] choices = flowerChoices(theme);
		int target = 6 + random.nextInt(5);
		int placed = 0;
		for (int attempt = 0; attempt < target * 4 && placed < target; attempt++) {
			int dx = random.nextInt(7) - 3;
			int dz = random.nextInt(7) - 3;
			if (dx * dx + dz * dz > 10) {
				continue;
			}
			int fx = x + dx;
			int fz = z + dz;
			if (!isOpenGround(level, fx, floorY, fz, theme)) {
				continue;
			}
			Block flower = choices[random.nextInt(choices.length)];
			if (put(level, fx, floorY + 1, fz, flower.defaultBlockState())) {
				placed++;
			}
		}
		return placed > 0;
	}

	private static boolean placeRuin(ServerLevel level, RandomSource random, ArenaTheme theme,
			int x, int floorY, int z, double angle) {
		Block[] palette = ruinPalette(theme);
		double tangent = angle + Math.PI / 2.0D;
		double tx = Math.cos(tangent);
		double tz = Math.sin(tangent);
		boolean alongX = Math.abs(tx) >= Math.abs(tz);
		int sign = alongX ? (tx >= 0.0D ? 1 : -1) : (tz >= 0.0D ? 1 : -1);
		int[] heights = {2, 1, 3};
		int variant = random.nextInt(3);
		boolean placed = false;
		for (int step = -1; step <= 1; step++) {
			int wx = x + (alongX ? step * sign : 0);
			int wz = z + (alongX ? 0 : step * sign);
			if (!isOpenGround(level, wx, floorY, wz, theme)) {
				continue;
			}
			int height = heights[Math.floorMod(step + 1 + variant, heights.length)];
			for (int oy = 1; oy <= height; oy++) {
				Block block = palette[random.nextInt(palette.length)];
				placed |= put(level, wx, floorY + oy, wz, block.defaultBlockState());
			}
		}
		// A little rubble beside the broken wall.
		int rx = x + (alongX ? 0 : 1);
		int rz = z + (alongX ? 1 : 0);
		if (isOpenGround(level, rx, floorY, rz, theme) && put(level, rx, floorY + 1, rz,
				palette[random.nextInt(palette.length)].defaultBlockState())) {
			placed = true;
		}
		return placed;
	}

	private static boolean placeStandingStone(ServerLevel level, RandomSource random, ArenaTheme theme,
			int x, int floorY, int z) {
		Block[] palette = stonePalette(theme);
		int height = 2 + random.nextInt(3);
		boolean placed = false;
		for (int oy = 1; oy <= height; oy++) {
			Block block = palette[random.nextInt(palette.length)];
			placed |= put(level, x, floorY + oy, z, block.defaultBlockState());
		}
		if (placed) {
			// A low mossy base stone gives it a weathered, natural shape.
			int bx = x + (random.nextBoolean() ? 1 : -1);
			int bz = z + (random.nextBoolean() ? 1 : -1);
			if (isOpenGround(level, bx, floorY, bz, theme)) {
				put(level, bx, floorY + 1, bz, palette[random.nextInt(palette.length)].defaultBlockState());
			}
		}
		return placed;
	}

	private static boolean placeHedge(ServerLevel level, RandomSource random, ArenaTheme theme,
			int x, int floorY, int z, double angle) {
		BlockState leaves = leavesState(leafBlockFor(theme, random));
		double tangent = angle + Math.PI / 2.0D;
		double tx = Math.cos(tangent);
		double tz = Math.sin(tangent);
		boolean alongX = Math.abs(tx) >= Math.abs(tz);
		int sign = alongX ? (tx >= 0.0D ? 1 : -1) : (tz >= 0.0D ? 1 : -1);
		boolean placed = false;
		for (int step = -1; step <= 1; step++) {
			for (int radial = -1; radial <= 0; radial++) {
				int wx = x + (alongX ? step * sign : radial);
				int wz = z + (alongX ? radial : step * sign);
				if (!isOpenGround(level, wx, floorY, wz, theme)) {
					continue;
				}
				for (int oy = 1; oy <= 2; oy++) {
					placed |= put(level, wx, floorY + oy, wz, leaves);
				}
			}
		}
		return placed;
	}

	private static boolean placeCampLogs(ServerLevel level, RandomSource random, ArenaTheme theme,
			int x, int floorY, int z) {
		Block log = logBlockFor(theme, random);
		boolean placed = false;
		int[][] spots = {{0, 0}, {2, 0}, {0, 2}, {-2, 1}};
		for (int i = 0; i < spots.length; i++) {
			if (i > 0 && random.nextFloat() < 0.3F) {
				continue;
			}
			int wx = x + spots[i][0];
			int wz = z + spots[i][1];
			if (!isOpenGround(level, wx, floorY, wz, theme)) {
				continue;
			}
			int height = i == 0 ? 2 : 1;
			for (int oy = 1; oy <= height; oy++) {
				placed |= put(level, wx, floorY + oy, wz, log.defaultBlockState());
			}
		}
		return placed;
	}

	private static boolean placeCrystalCluster(ServerLevel level, RandomSource random, ArenaTheme theme,
			int x, int floorY, int z) {
		BlockState calcite = Blocks.CALCITE.defaultBlockState();
		BlockState amethystBlock = Blocks.AMETHYST_BLOCK.defaultBlockState();
		BlockState[] crystals = {
				Blocks.AMETHYST_CLUSTER.defaultBlockState(),
				Blocks.LARGE_AMETHYST_BUD.defaultBlockState(),
				Blocks.MEDIUM_AMETHYST_BUD.defaultBlockState(),
				Blocks.SMALL_AMETHYST_BUD.defaultBlockState()
		};
		boolean placed = false;
		if (isOpenGround(level, x, floorY, z, theme)) {
			placed |= put(level, x, floorY + 1, z, calcite);
			placed |= put(level, x, floorY + 2, z, amethystBlock);
			placed |= put(level, x, floorY + 3, z, crystals[0]);
		}
		int[][] arms = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
		for (int[] arm : arms) {
			if (random.nextFloat() < 0.25F) {
				continue;
			}
			int wx = x + arm[0];
			int wz = z + arm[1];
			if (!isOpenGround(level, wx, floorY, wz, theme)) {
				continue;
			}
			if (put(level, wx, floorY + 1, wz, calcite)) {
				placed = true;
				if (random.nextBoolean()) {
					put(level, wx, floorY + 2, wz, crystals[1 + random.nextInt(3)]);
				}
			}
		}
		return placed;
	}

	private static boolean placeMushroomCluster(ServerLevel level, RandomSource random, int x, int floorY, int z) {
		int height = 2 + random.nextInt(2);
		Block capBlock = random.nextBoolean() ? Blocks.RED_MUSHROOM_BLOCK : Blocks.BROWN_MUSHROOM_BLOCK;
		BlockState stem = Blocks.MUSHROOM_STEM.defaultBlockState();
		BlockState cap = capBlock.defaultBlockState();
		boolean placed = false;
		for (int oy = 1; oy <= height; oy++) {
			placed |= put(level, x, floorY + oy, z, stem);
		}
		if (placed) {
			int capY = floorY + height + 1;
			for (int dx = -1; dx <= 1; dx++) {
				for (int dz = -1; dz <= 1; dz++) {
					if (Math.abs(dx) == 1 && Math.abs(dz) == 1) {
						continue;
					}
					put(level, x + dx, capY, z + dz, cap);
				}
			}
			put(level, x, capY + 1, z, cap);
		}
		// Small mushrooms around the stem.
		for (int i = 0; i < 3; i++) {
			int mx = x + random.nextInt(5) - 2;
			int mz = z + random.nextInt(5) - 2;
			BlockPos groundPos = new BlockPos(mx, floorY, mz);
			if (level.getBlockState(groundPos).isSolid() && level.getBlockState(groundPos.above()).isAir()) {
				Block small = random.nextBoolean() ? Blocks.RED_MUSHROOM : Blocks.BROWN_MUSHROOM;
				put(level, mx, floorY + 1, mz, small.defaultBlockState());
			}
		}
		return placed;
	}

	private static boolean placePedestal(ServerLevel level, RandomSource random, ArenaTheme theme,
			int x, int floorY, int z) {
		boolean placed = false;
		placed |= put(level, x, floorY + 1, z, Blocks.QUARTZ_BLOCK.defaultBlockState());
		placed |= put(level, x, floorY + 2, z, Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState());
		if (placed) {
			if (random.nextFloat() < 0.5F) {
				put(level, x, floorY + 3, z, Blocks.SEA_LANTERN.defaultBlockState());
			} else {
				Block[] choices = flowerChoices(theme);
				put(level, x, floorY + 3, z, choices[random.nextInt(choices.length)].defaultBlockState());
			}
		}
		return placed;
	}

	private static void scatterFlowers(ServerLevel level, RandomSource random, ArenaTheme theme,
			int x, int floorY, int z) {
		Block[] choices = flowerChoices(theme);
		int count = 2 + random.nextInt(3);
		for (int i = 0; i < count; i++) {
			double angle = random.nextDouble() * Math.PI * 2.0D;
			double radius = 2.0D + random.nextDouble() * 1.4D;
			int fx = x + (int) Math.round(Math.cos(angle) * radius);
			int fz = z + (int) Math.round(Math.sin(angle) * radius);
			if (isOpenGround(level, fx, floorY, fz, theme)) {
				Block flower = choices[random.nextInt(choices.length)];
				put(level, fx, floorY + 1, fz, flower.defaultBlockState());
			}
		}
	}

	private static BlockState leavesState(Block leaf) {
		return leaf.defaultBlockState()
				.setValue(LeavesBlock.DISTANCE, 1)
				.setValue(LeavesBlock.PERSISTENT, true);
	}

	private static Block leafBlockFor(ArenaTheme theme, RandomSource random) {
		ArenaTheme.TreeType tree = theme.pickTree(random);
		return tree != null ? tree.leaves() : Blocks.OAK_LEAVES;
	}

	private static Block logBlockFor(ArenaTheme theme, RandomSource random) {
		ArenaTheme.TreeType tree = theme.pickTree(random);
		return tree != null ? tree.log() : Blocks.OAK_LOG;
	}

	private static Block[] flowerChoices(ArenaTheme theme) {
		return switch (theme) {
			case TEMPERATE -> new Block[]{Blocks.POPPY, Blocks.DANDELION, Blocks.CORNFLOWER,
					Blocks.OXEYE_DAISY, Blocks.AZURE_BLUET, Blocks.SHORT_GRASS};
			case SNOWY -> new Block[]{Blocks.FERN, Blocks.SNOW, Blocks.SHORT_GRASS};
			case DESERT, BADLANDS -> new Block[]{Blocks.DEAD_BUSH};
			case SAVANNA -> new Block[]{Blocks.DANDELION, Blocks.SHORT_GRASS, Blocks.SHORT_GRASS};
			case TAIGA -> new Block[]{Blocks.FERN, Blocks.FERN, Blocks.POPPY, Blocks.LILY_OF_THE_VALLEY};
			case JUNGLE -> new Block[]{Blocks.FERN, Blocks.BLUE_ORCHID, Blocks.POPPY, Blocks.SHORT_GRASS};
		};
	}

	private static Block[] ruinPalette(ArenaTheme theme) {
		return switch (theme) {
			case DESERT -> new Block[]{Blocks.SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.CUT_SANDSTONE};
			case BADLANDS -> new Block[]{Blocks.RED_SANDSTONE, Blocks.TERRACOTTA, Blocks.ORANGE_TERRACOTTA};
			case SNOWY -> new Block[]{Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS, Blocks.PACKED_ICE};
			case TAIGA, JUNGLE -> new Block[]{Blocks.MOSSY_STONE_BRICKS, Blocks.MOSSY_COBBLESTONE,
					Blocks.STONE_BRICKS};
			case SAVANNA -> new Block[]{Blocks.SANDSTONE, Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE};
			case TEMPERATE -> new Block[]{Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.STONE_BRICKS};
		};
	}

	private static Block[] stonePalette(ArenaTheme theme) {
		return switch (theme) {
			case DESERT, SAVANNA -> new Block[]{Blocks.SANDSTONE, Blocks.SMOOTH_SANDSTONE, Blocks.SANDSTONE};
			case BADLANDS -> new Block[]{Blocks.RED_SANDSTONE, Blocks.TERRACOTTA, Blocks.RED_SANDSTONE};
			case SNOWY -> new Block[]{Blocks.STONE_BRICKS, Blocks.PACKED_ICE, Blocks.STONE_BRICKS};
			case TAIGA, JUNGLE -> new Block[]{Blocks.MOSSY_STONE_BRICKS, Blocks.MOSSY_COBBLESTONE,
					Blocks.STONE_BRICKS};
			case TEMPERATE -> new Block[]{Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.COBBLESTONE};
		};
	}
}
