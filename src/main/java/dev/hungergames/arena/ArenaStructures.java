package dev.hungergames.arena;

import dev.hungergames.config.GamesConfig;
import dev.hungergames.game.MatchSettings;
import dev.hungergames.loot.LootTable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Optional random structures around the arena: wooden huts, stone watchtowers, ruins, a camp,
 * a shrine and giant trees, plus the rare small volcano and the rare ruined ghost town.
 * Each structure is rolled at random and may hold a loot chest.
 * A few small traps (TNT pressure plate, lava pit or water pit) also spawn near the dome edge.
 * Chests placed here are added to the match chest list, so tributes can loot them too.
 *
 * <p>Structures sit outside the main arena (the flat base with the platforms and the Cornucopia),
 * in the natural ring of surrounding land between the base edge and the dome. They keep clear of
 * the dome shell and each other, and every site gets a small pad so it sits on the natural
 * terrain. The rare volcano and ghost town get a bigger pad and need more space around them.
 * Turned on by the "Structures" option in the Horn menu.</p>
 */
public final class ArenaStructures {
	/** Normal structure layouts: hut, tower, ruin, giant tree, camp, shrine. */
	private static final StructureKind[] NORMAL_KINDS = {
			StructureKind.HUT, StructureKind.TOWER, StructureKind.RUIN,
			StructureKind.GIANT_TREE, StructureKind.CAMP, StructureKind.SHRINE
	};
	/** Half-width of the pad prepared under a normal structure (7x7). */
	private static final int SITE_HALF = 3;

	/** All random structure layouts. Rare kinds have larger footprints and their own chance. */
	public enum StructureKind {
		HUT(3),
		TOWER(3),
		RUIN(3),
		GIANT_TREE(3),
		CAMP(3),
		SHRINE(3),
		VOLCANO(7),
		GHOST_TOWN(7);

		private final int halfSize;

		StructureKind(int halfSize) {
			this.halfSize = halfSize;
		}

		/** Half-width of the pad and footprint of this structure. */
		public int halfSize() {
			return halfSize;
		}

		/** True for the two rare landmark layouts. */
		public boolean isRare() {
			return this == VOLCANO || this == GHOST_TOWN;
		}
	}

	/** A placed structure with its kind, so larger layouts keep extra clearance from neighbors. */
	private record Site(BlockPos pos, StructureKind kind) {
	}

	/** Half-width of the pad prepared under every trap (5x5). */
	private static final int TRAP_SITE_HALF = 2;
	/** Number of trap layouts: TNT pressure plate, lava pit, water pit. */
	private static final int TRAP_TYPE_COUNT = 3;
	/** Vertical ground search range for the natural ring (blocks above and below the floor). */
	private static final int GROUND_SCAN_UP = 16;
	private static final int GROUND_SCAN_DOWN = 12;
	/** How far down a footprint column scans through leaves or trunks to find real ground. */
	private static final int FOOTPRINT_SCAN_DEPTH = 26;
	/** Marker for a footprint column with no usable land (water, cliff, or no ground). */
	private static final int NO_GROUND = Integer.MIN_VALUE;

	private ArenaStructures() {
	}

	/** Inner radius of the structure ring: just outside the flat base edge. */
	public static double minStructureRadius(MatchSettings settings) {
		return settings.arenaRadius() + GamesConfig.STRUCTURE_OUTER_MARGIN;
	}

	/** Outer radius of the structure ring: safely inside the dome shell. */
	public static double maxStructureRadius(MatchSettings settings) {
		return settings.domeRadius() - GamesConfig.STRUCTURE_DOME_GAP;
	}

	/** Number of structures this arena tries to place: grows with the arena area. */
	public static int structureTarget(MatchSettings settings) {
		return Mth.clamp((int) Math.round(GamesConfig.STRUCTURE_TARGET_AT_SCALE_ONE
				* settings.scale() * settings.scale()), 3, GamesConfig.STRUCTURE_MAX_COUNT);
	}

	/** Number of traps placed in the arena for these settings. */
	public static int trapTarget(MatchSettings settings) {
		return Mth.clamp((int) Math.round(GamesConfig.TRAP_TARGET_AT_SCALE_ONE * settings.scale()),
				GamesConfig.TRAP_MIN_COUNT, GamesConfig.TRAP_MAX_COUNT);
	}

	/** Outer radius of the trap band: close to the dome edge but clear of TNT blast range. */
	public static double maxTrapRadius(MatchSettings settings) {
		return settings.domeRadius() - GamesConfig.TRAP_DOME_GAP;
	}

	/** Inner radius of the trap band: the outer strip of the natural ring, near the dome edge. */
	public static double minTrapRadius(MatchSettings settings) {
		return Math.max(minStructureRadius(settings), maxTrapRadius(settings) - GamesConfig.TRAP_EDGE_WIDTH);
	}

	/** Picks a random structure kind: rare volcano or ghost town, otherwise one of the six common kinds. */
	public static StructureKind chooseStructureType(RandomSource random) {
		double roll = random.nextDouble();
		double volcano = Math.max(0.0D, GamesConfig.STRUCTURE_VOLCANO_CHANCE);
		double ghostTown = Math.max(0.0D, GamesConfig.STRUCTURE_GHOST_TOWN_CHANCE);
		if (roll < volcano) {
			return StructureKind.VOLCANO;
		}
		if (roll < volcano + ghostTown) {
			return StructureKind.GHOST_TOWN;
		}
		return NORMAL_KINDS[random.nextInt(NORMAL_KINDS.length)];
	}

	/** Minimum center distance between two structure kinds so their pads never overlap. */
	public static double minSeparation(StructureKind first, StructureKind second) {
		return Math.max(GamesConfig.STRUCTURE_SPACING,
				first.halfSize() + second.halfSize() + 2.0D);
	}

	/** Maximum allowed ground height spread (blocks) inside a footprint of this kind. */
	public static int maxSiteHeightSpread(StructureKind kind) {
		return kind.isRare() ? GamesConfig.STRUCTURE_RARE_MAX_SITE_SLOPE : GamesConfig.STRUCTURE_MAX_SITE_SLOPE;
	}

	/** True when a footprint's ground height spread is gentle enough for this kind. */
	public static boolean fitsSiteFootprint(int heightSpread, StructureKind kind) {
		return heightSpread >= 0 && heightSpread <= maxSiteHeightSpread(kind);
	}

	/**
	 * Places random structures when {@link MatchSettings#structures()} is true.
	 *
	 * @return positions of the loot chests placed inside the structures
	 */
	public static List<BlockPos> build(ServerLevel level, BlockPos floorCenter, RandomSource random,
			MatchSettings settings, ArenaTheme theme) {
		List<BlockPos> chests = new ArrayList<>();
		if (!settings.structures()) {
			return chests;
		}
		int target = structureTarget(settings);
		List<Site> placed = new ArrayList<>();
		double minRadius = minStructureRadius(settings);
		double maxRadius = maxStructureRadius(settings);
		if (maxRadius <= minRadius + 2.0D) {
			return chests;
		}

		// One structure per compass sector, so there is loot and a landmark in every direction.
		double offset = random.nextDouble() * Math.PI * 2.0D;
		double sector = Math.PI * 2.0D / target;
		for (int i = 0; i < target; i++) {
			double sectorAngle = offset + i * sector;
			StructureKind kind = chooseStructureType(random);
			int half = kind.halfSize();
			// Keep the whole footprint outside the flat base and clear of the dome shell.
			double minKindRadius = Math.max(minRadius, settings.arenaRadius() + half + 0.5D);
			double maxKindRadius = Math.min(maxRadius,
					settings.domeRadius() - GamesConfig.STRUCTURE_DOME_GAP - half * 1.45D);
			if (maxKindRadius <= minKindRadius) {
				continue;
			}
			for (int attempt = 0; attempt < 140; attempt++) {
				double angle = sectorAngle + (random.nextDouble() - 0.5D) * sector * 0.8D;
				double radius = sampleAreaRadius(random, minKindRadius, maxKindRadius);
				int dx = (int) Math.round(Math.cos(angle) * radius);
				int dz = (int) Math.round(Math.sin(angle) * radius);
				if (tooCloseToStructure(placed, floorCenter, dx, dz, kind)) {
					continue;
				}
				// Only build on gentle land: every footprint column must have solid ground
				// and the height spread must be small, so no structure sits in the air or on a cliff.
				BlockPos base = findFlatGround(level, floorCenter, dx, dz, half, maxSiteHeightSpread(kind));
				if (base == null) {
					continue;
				}
				prepareSite(level, base, theme, kind, random);
				switch (kind) {
					case HUT -> buildHut(level, base, random, chests);
					case TOWER -> buildTower(level, base, random, chests);
					case RUIN -> buildRuin(level, base, random, chests);
					case GIANT_TREE -> buildGiantTree(level, base, random, theme, chests);
					case CAMP -> buildCamp(level, base, random, chests);
					case SHRINE -> buildShrine(level, base, random, chests);
					case VOLCANO -> buildVolcano(level, base, random, chests);
					case GHOST_TOWN -> buildGhostTown(level, base, random, chests);
				}
				decorateSiteEdges(level, base, random, theme, half);
				placed.add(new Site(base.immutable(), kind));
				break;
			}
		}
		List<BlockPos> structurePositions = new ArrayList<>(placed.size());
		for (Site site : placed) {
			structurePositions.add(site.pos());
		}
		placeTraps(level, floorCenter, random, settings, theme, structurePositions);
		return chests;
	}

	/** Samples a radius evenly by ring area, so the wide outer land gets its share of structures. */
	private static double sampleAreaRadius(RandomSource random, double minRadius, double maxRadius) {
		double lo = Math.max(0.0D, minRadius);
		double hi = Math.max(lo, maxRadius);
		return Math.sqrt(lo * lo + random.nextDouble() * (hi * hi - lo * lo));
	}

	/** True for solid natural ground that can support a structure pad. */
	private static boolean isSupport(BlockState state) {
		return state.isSolid() && state.getFluidState().isEmpty()
				&& !(state.getBlock() instanceof LeavesBlock) && !state.is(BlockTags.LOGS);
	}

	/** Ground surface Y for one column, skipping trees and plants, or NO_GROUND for water and cliffs. */
	private static int groundSurfaceY(ServerLevel level, int x, int z, int floorY) {
		int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
		int minY = Math.max(level.getMinBuildHeight() + 1, top - FOOTPRINT_SCAN_DEPTH);
		for (int y = top - 1; y >= minY; y--) {
			BlockPos pos = new BlockPos(x, y, z);
			BlockState state = level.getBlockState(pos);
			if (state.isAir()) {
				continue;
			}
			if (state.getBlock() instanceof LeavesBlock || state.is(BlockTags.LOGS)) {
				continue;
			}
			if (!state.getFluidState().isEmpty()) {
				return NO_GROUND;
			}
			if (!state.isSolid()) {
				continue;
			}
			if (y < floorY - GROUND_SCAN_DOWN || y > floorY + GROUND_SCAN_UP) {
				return NO_GROUND;
			}
			return y;
		}
		return NO_GROUND;
	}

	/**
	 * Finds a flat, dry land footprint near the arena floor. Every column of the footprint must
	 * be on solid land (not water, lava, leaves or logs), and the ground heights must fit
	 * within {@code maxSpread}. The base Y is the median column height, so the pad sits on the
	 * land with shallow cuts and fills instead of floating over a slope.
	 */
	@Nullable
	private static BlockPos findFlatGround(ServerLevel level, BlockPos floorCenter, int dx, int dz,
			int halfSize, int maxSpread) {
		int cx = floorCenter.getX() + dx;
		int cz = floorCenter.getZ() + dz;
		int floorY = floorCenter.getY();
		int centerY = groundSurfaceY(level, cx, cz, floorY);
		if (centerY == NO_GROUND) {
			return null;
		}
		int side = halfSize * 2 + 1;
		int[] heights = new int[side * side];
		int index = 0;
		int minY = centerY;
		int maxY = centerY;
		for (int ox = -halfSize; ox <= halfSize; ox++) {
			for (int oz = -halfSize; oz <= halfSize; oz++) {
				if (ox == 0 && oz == 0) {
					heights[index++] = centerY;
					continue;
				}
				int y = groundSurfaceY(level, cx + ox, cz + oz, floorY);
				if (y == NO_GROUND) {
					return null;
				}
				heights[index++] = y;
				if (y < minY) {
					minY = y;
				}
				if (y > maxY) {
					maxY = y;
				}
				if (maxY - minY > maxSpread) {
					return null;
				}
			}
		}
		Arrays.sort(heights);
		return new BlockPos(cx, heights[heights.length / 2], cz);
	}

	private static boolean tooCloseToStructure(List<Site> placed, BlockPos floorCenter, int dx, int dz,
			StructureKind kind) {
		int x = floorCenter.getX() + dx;
		int z = floorCenter.getZ() + dz;
		for (Site site : placed) {
			double spacing = minSeparation(kind, site.kind());
			double ddx = site.pos().getX() - x;
			double ddz = site.pos().getZ() - z;
			if (ddx * ddx + ddz * ddz < spacing * spacing) {
				return true;
			}
		}
		return false;
	}

	private static boolean tooClose(List<BlockPos> placed, int x, int z, double spacing) {
		double minDistSqr = spacing * spacing;
		for (BlockPos other : placed) {
			double ddx = other.getX() - x;
			double ddz = other.getZ() - z;
			if (ddx * ddx + ddz * ddz < minDistSqr) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Prepares a chamfered flat pad under a structure: keeps natural solid ground at pad level,
	 * fills every air gap under the pad down to solid ground, then clears plants and trees above.
	 * This keeps walls on land and stops any pad edge from floating over a slope.
	 */
	private static void prepareSite(ServerLevel level, BlockPos base, ArenaTheme theme,
			StructureKind kind, RandomSource random) {
		BlockState air = Blocks.AIR.defaultBlockState();
		BlockState padGround = theme.groundBlock().defaultBlockState();
		BlockState padPatch = theme.patchBlock() == null ? null : theme.patchBlock().defaultBlockState();
		BlockState filler = theme.fillerBlock().defaultBlockState();
		int halfSize = kind.halfSize();
		for (int ox = -halfSize; ox <= halfSize; ox++) {
			for (int oz = -halfSize; oz <= halfSize; oz++) {
				boolean corner = Math.abs(ox) == halfSize && Math.abs(oz) == halfSize;
				if (corner && kind != StructureKind.SHRINE) {
					// Chamfer the unused outer corners so the pad looks less like a square slab.
					continue;
				}
				BlockPos padPos = base.offset(ox, 0, oz);
				BlockState existing = level.getBlockState(padPos);
				if (!isSupport(existing)) {
					BlockState pad = padGround;
					if (padPatch != null && theme.patchChance() > 0.0F
							&& random.nextFloat() < theme.patchChance()) {
						pad = padPatch;
					}
					setIfChanged(level, padPos, pad);
				}
				// Fill all the way down to solid ground so no pad block hangs over air.
				for (int below = 1; below <= GamesConfig.STRUCTURE_FOUNDATION_DEPTH; below++) {
					BlockPos fillPos = base.offset(ox, -below, oz);
					BlockState belowState = level.getBlockState(fillPos);
					if (isSupport(belowState)) {
						break;
					}
					level.setBlock(fillPos, filler, ArenaBuilder.ARENA_BLOCK_FLAGS);
				}
				for (int oy = 1; oy <= 18; oy++) {
					BlockPos pos = base.offset(ox, oy, oz);
					if (!level.getBlockState(pos).isAir()) {
						level.setBlock(pos, air, ArenaBuilder.ARENA_BLOCK_FLAGS);
					}
				}
			}
		}
	}

	/** Adds natural biome cover (grass, flowers, dead bushes, ferns) around a finished structure. */
	private static void decorateSiteEdges(ServerLevel level, BlockPos base, RandomSource random,
			ArenaTheme theme, int halfSize) {
		Block[] cover = theme.coverBlocks();
		if (cover.length == 0 || theme.coverChance() <= 0.0F) {
			return;
		}
		int target = 6 + random.nextInt(6);
		int placed = 0;
		for (int attempt = 0; attempt < 60 && placed < target; attempt++) {
			double angle = random.nextDouble() * Math.PI * 2.0D;
			double radius = halfSize + 1.0D + random.nextDouble() * 2.2D;
			int ox = (int) Math.round(Math.cos(angle) * radius);
			int oz = (int) Math.round(Math.sin(angle) * radius);
			if (Math.abs(ox) <= halfSize && Math.abs(oz) <= halfSize) {
				continue;
			}
			for (int dy = 2; dy >= -2; dy--) {
				BlockPos groundPos = base.offset(ox, dy, oz);
				BlockState ground = level.getBlockState(groundPos);
				if (!isSupport(ground)) {
					continue;
				}
				if (!theme.isGround(ground) && !ground.isSolid()) {
					continue;
				}
				BlockPos above = groundPos.above();
				if (level.getBlockState(above).isAir()) {
					Block plant = cover[random.nextInt(cover.length)];
					level.setBlock(above, plant.defaultBlockState(), ArenaBuilder.ARENA_BLOCK_FLAGS);
					placed++;
				}
				break;
			}
		}
	}

	/** Sets a block only when its state changes, so repeated layout writes skip extra block updates. */
	private static void setIfChanged(ServerLevel level, BlockPos pos, BlockState state) {
		if (level.getBlockState(pos) != state) {
			level.setBlock(pos, state, ArenaBuilder.ARENA_BLOCK_FLAGS);
		}
	}

	private static void set(ServerLevel level, BlockPos base, int ox, int oy, int oz, BlockState state) {
		setIfChanged(level, base.offset(ox, oy, oz), state);
	}

	// ======================================================================================
	// Small traps near the dome edge
	// ======================================================================================

	/** Places a few spread-out traps in the outer strip of the natural ring, near the dome edge. */
	private static void placeTraps(ServerLevel level, BlockPos floorCenter, RandomSource random,
			MatchSettings settings, ArenaTheme theme, List<BlockPos> structures) {
		double minRadius = minTrapRadius(settings);
		double maxRadius = maxTrapRadius(settings);
		if (maxRadius <= minRadius + 2.0D) {
			return;
		}
		int target = trapTarget(settings);
		List<BlockPos> traps = new ArrayList<>();
		int startType = random.nextInt(TRAP_TYPE_COUNT);
		double offset = random.nextDouble() * Math.PI * 2.0D;
		for (int i = 0; i < target; i++) {
			double sector = Math.PI * 2.0D / target;
			double baseAngle = offset + i * sector;
			for (int attempt = 0; attempt < 60; attempt++) {
				double angle = baseAngle + (random.nextDouble() - 0.5D) * sector * 0.7D;
				double radius = Mth.nextDouble(random, minRadius, maxRadius);
				int dx = (int) Math.round(Math.cos(angle) * radius);
				int dz = (int) Math.round(Math.sin(angle) * radius);
				int x = floorCenter.getX() + dx;
				int z = floorCenter.getZ() + dz;
				if (tooClose(structures, x, z, GamesConfig.TRAP_STRUCTURE_SPACING)
						|| tooClose(traps, x, z, GamesConfig.TRAP_SPACING)) {
					continue;
				}
				BlockPos base = findFlatGround(level, floorCenter, dx, dz, TRAP_SITE_HALF, 2);
				if (base == null) {
					continue;
				}
				prepareTrapSite(level, base, theme);
				int type = (startType + i) % TRAP_TYPE_COUNT;
				switch (type) {
					case 0 -> buildTntTrap(level, base);
					case 1 -> buildLavaTrap(level, base);
					default -> buildWaterTrap(level, base);
				}
				traps.add(base.immutable());
				break;
			}
		}
	}

	/** Clears plants and trees and prepares a supported 5x5 flat pad for a trap. */
	private static void prepareTrapSite(ServerLevel level, BlockPos base, ArenaTheme theme) {
		BlockState air = Blocks.AIR.defaultBlockState();
		BlockState pad = theme.groundBlock().defaultBlockState();
		BlockState filler = theme.fillerBlock().defaultBlockState();
		for (int ox = -TRAP_SITE_HALF; ox <= TRAP_SITE_HALF; ox++) {
			for (int oz = -TRAP_SITE_HALF; oz <= TRAP_SITE_HALF; oz++) {
				BlockPos padPos = base.offset(ox, 0, oz);
				if (!isSupport(level.getBlockState(padPos))) {
					setIfChanged(level, padPos, pad);
				}
				for (int below = 1; below <= GamesConfig.STRUCTURE_FOUNDATION_DEPTH; below++) {
					BlockPos fillPos = base.offset(ox, -below, oz);
					if (isSupport(level.getBlockState(fillPos))) {
						break;
					}
					level.setBlock(fillPos, filler, ArenaBuilder.ARENA_BLOCK_FLAGS);
				}
				for (int oy = 1; oy <= 12; oy++) {
					BlockPos pos = base.offset(ox, oy, oz);
					if (!level.getBlockState(pos).isAir()) {
						level.setBlock(pos, air, ArenaBuilder.ARENA_BLOCK_FLAGS);
					}
				}
			}
		}
	}

	/** A TNT block set flush with the ground and a stone pressure plate on top. */
	private static void buildTntTrap(ServerLevel level, BlockPos base) {
		BlockState bricks = Blocks.STONE_BRICKS.defaultBlockState();
		for (int ox = -1; ox <= 1; ox++) {
			for (int oz = -1; oz <= 1; oz++) {
				if (ox == 0 && oz == 0) {
					continue;
				}
				set(level, base, ox, 0, oz, bricks);
			}
		}
		set(level, base, 0, 0, 0, Blocks.TNT.defaultBlockState());
		set(level, base, 0, 1, 0, Blocks.STONE_PRESSURE_PLATE.defaultBlockState());
	}

	/** A small recessed 3x3 lava pit with a stone brick rim, 2 blocks deep. */
	private static void buildLavaTrap(ServerLevel level, BlockPos base) {
		buildTrapRim(level, base);
		BlockState air = Blocks.AIR.defaultBlockState();
		BlockState lava = Blocks.LAVA.defaultBlockState();
		for (int ox = -1; ox <= 1; ox++) {
			for (int oz = -1; oz <= 1; oz++) {
				set(level, base, ox, 0, oz, air);
				set(level, base, ox, -1, oz, air);
				set(level, base, ox, -2, oz, lava);
				set(level, base, ox, -3, oz, Blocks.STONE.defaultBlockState());
			}
		}
	}

	/** A small recessed 3x3 water pit with a stone brick rim, 3 blocks deep. */
	private static void buildWaterTrap(ServerLevel level, BlockPos base) {
		buildTrapRim(level, base);
		BlockState air = Blocks.AIR.defaultBlockState();
		BlockState water = Blocks.WATER.defaultBlockState();
		for (int ox = -1; ox <= 1; ox++) {
			for (int oz = -1; oz <= 1; oz++) {
				set(level, base, ox, 0, oz, air);
				for (int oy = -1; oy >= -3; oy--) {
					set(level, base, ox, oy, oz, water);
				}
				set(level, base, ox, -4, oz, Blocks.STONE.defaultBlockState());
			}
		}
	}

	/** 5x5 stone brick rim around the 3x3 pit traps. */
	private static void buildTrapRim(ServerLevel level, BlockPos base) {
		BlockState rim = Blocks.STONE_BRICKS.defaultBlockState();
		for (int ox = -2; ox <= 2; ox++) {
			for (int oz = -2; oz <= 2; oz++) {
				if (Math.abs(ox) == 2 || Math.abs(oz) == 2) {
					set(level, base, ox, 0, oz, rim);
				}
			}
		}
	}

	private static void placeChest(ServerLevel level, BlockPos base, int ox, int oy, int oz, RandomSource random,
			List<BlockPos> chests, double chance) {
		if (random.nextDouble() >= chance) {
			return;
		}
		BlockPos pos = base.offset(ox, oy, oz);
		if (!level.getBlockState(pos).isAir()) {
			return;
		}
		Direction facing = Direction.Plane.HORIZONTAL.getRandomDirection(random);
		level.setBlock(pos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing), ArenaBuilder.ARENA_BLOCK_FLAGS);
		if (level.getBlockEntity(pos) instanceof ChestBlockEntity chest) {
			LootTable.stockChest(chest, random);
			chests.add(pos.immutable());
		}
	}

	// ======================================================================================
	// Structure layouts. (ox, oz) are relative to the base ground block; oy = 1 is the first air block.
	// ======================================================================================

	/** 5x5 wooden hut with a door on the east side and a small roof. */
	private static void buildHut(ServerLevel level, BlockPos base, RandomSource random, List<BlockPos> chests) {
		BlockState wall = Blocks.OAK_PLANKS.defaultBlockState();
		BlockState log = Blocks.OAK_LOG.defaultBlockState();
		BlockState roof = Blocks.DARK_OAK_PLANKS.defaultBlockState();
		for (int ox = -2; ox <= 2; ox++) {
			for (int oz = -2; oz <= 2; oz++) {
				boolean edge = Math.abs(ox) == 2 || Math.abs(oz) == 2;
				if (!edge) {
					continue;
				}
				boolean corner = Math.abs(ox) == 2 && Math.abs(oz) == 2;
				boolean door = ox == 2 && oz == 0;
				for (int oy = 1; oy <= 3; oy++) {
					if (door && oy <= 2) {
						continue;
					}
					boolean window = oy == 2 && ((ox == 0 && Math.abs(oz) == 2) || (ox == -2 && oz == 0));
					if (window) {
						continue;
					}
					set(level, base, ox, oy, oz, corner ? log : wall);
				}
			}
		}
		for (int ox = -2; ox <= 2; ox++) {
			for (int oz = -2; oz <= 2; oz++) {
				set(level, base, ox, 4, oz, roof);
			}
		}
		for (int ox = -1; ox <= 1; ox++) {
			for (int oz = -1; oz <= 1; oz++) {
				set(level, base, ox, 5, oz, roof);
			}
		}
		placeChest(level, base, -1, 1, -1, random, chests, GamesConfig.STRUCTURE_CHEST_CHANCE);
		placeChest(level, base, -1, 1, 1, random, chests, GamesConfig.STRUCTURE_SECOND_CHEST_CHANCE);
	}

	/** 5x5 stone watchtower, 6 to 9 blocks tall, with windows, a door and battlements. */
	private static void buildTower(ServerLevel level, BlockPos base, RandomSource random, List<BlockPos> chests) {
		BlockState bricks = Blocks.STONE_BRICKS.defaultBlockState();
		BlockState cracked = Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
		BlockState chiseled = Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
		BlockState mossy = Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
		int height = 6 + random.nextInt(4);
		for (int ox = -2; ox <= 2; ox++) {
			for (int oz = -2; oz <= 2; oz++) {
				boolean edge = Math.abs(ox) == 2 || Math.abs(oz) == 2;
				if (!edge) {
					continue;
				}
				boolean corner = Math.abs(ox) == 2 && Math.abs(oz) == 2;
				boolean door = ox == 2 && oz == 0;
				for (int oy = 1; oy <= height; oy++) {
					if (door && oy <= 2) {
						continue;
					}
					boolean window = oy >= 4 && oy <= 5
							&& ((ox == -2 && oz == 0) || (oz == -2 && ox == 0));
					if (window) {
						continue;
					}
					BlockState state = bricks;
					if (corner) {
						state = chiseled;
					} else if (oy == height - 1) {
						state = mossy;
					} else if (((ox + oz + oy) & 3) == 0) {
						state = cracked;
					}
					set(level, base, ox, oy, oz, state);
				}
				// Battlements on top: corners and every other wall block.
				if (corner || ((ox + oz) & 1) == 0) {
					set(level, base, ox, height + 1, oz, bricks);
				}
			}
		}
		// A small inner floor at the top so the tower looks finished.
		for (int ox = -1; ox <= 1; ox++) {
			for (int oz = -1; oz <= 1; oz++) {
				set(level, base, ox, height, oz, bricks);
			}
		}
		placeChest(level, base, -1, 1, -1, random, chests, GamesConfig.STRUCTURE_CHEST_CHANCE);
		placeChest(level, base, 1, 1, 1, random, chests, GamesConfig.STRUCTURE_SECOND_CHEST_CHANCE);
	}

	/** 5x5 mossy ruin with broken walls of different heights. */
	private static void buildRuin(ServerLevel level, BlockPos base, RandomSource random, List<BlockPos> chests) {
		BlockState mossy = Blocks.MOSSY_COBBLESTONE.defaultBlockState();
		BlockState cobble = Blocks.COBBLESTONE.defaultBlockState();
		for (int ox = -2; ox <= 2; ox++) {
			for (int oz = -2; oz <= 2; oz++) {
				boolean edge = Math.abs(ox) == 2 || Math.abs(oz) == 2;
				if (!edge) {
					continue;
				}
				boolean corner = Math.abs(ox) == 2 && Math.abs(oz) == 2;
				boolean entrance = ox == 2 && oz == 0;
				int height = entrance ? random.nextInt(2) : 1 + random.nextInt(3);
				if (corner) {
					height += 1;
				}
				for (int oy = 1; oy <= height; oy++) {
					if (oy == height && !corner && random.nextFloat() < 0.3F) {
						continue;
					}
					set(level, base, ox, oy, oz, random.nextFloat() < 0.6F ? mossy : cobble);
				}
			}
		}
		placeChest(level, base, 0, 1, 1, random, chests, GamesConfig.STRUCTURE_CHEST_CHANCE);
		placeChest(level, base, 1, 1, -1, random, chests, GamesConfig.STRUCTURE_SECOND_CHEST_CHANCE);
	}

	/** A giant tree with a 2x2 trunk, roots and a wide leaf canopy, plus a chest at its roots. */
	private static void buildGiantTree(ServerLevel level, BlockPos base, RandomSource random, ArenaTheme theme,
			List<BlockPos> chests) {
		ArenaTheme.TreeType tree = theme.pickTree(random);
		BlockState log = (tree != null ? tree.log() : Blocks.OAK_LOG).defaultBlockState();
		BlockState leaves = (tree != null ? tree.leaves() : Blocks.OAK_LEAVES).defaultBlockState()
				.setValue(LeavesBlock.DISTANCE, 1)
				.setValue(LeavesBlock.PERSISTENT, true);
		int height = 8 + random.nextInt(4);
		for (int oy = 1; oy <= height; oy++) {
			for (int ox = -1; ox <= 0; ox++) {
				for (int oz = -1; oz <= 0; oz++) {
					set(level, base, ox, oy, oz, log);
				}
			}
		}
		// Roots around the trunk base.
		for (int ox = -2; ox <= 1; ox++) {
			for (int oz = -2; oz <= 1; oz++) {
				boolean ring = ox == -2 || ox == 1 || oz == -2 || oz == 1;
				if (ring && ((ox + oz) & 1) == 0) {
					set(level, base, ox, 1, oz, log);
				}
			}
		}
		// Two branch arms near the top.
		for (int step = 1; step <= 3; step++) {
			set(level, base, -1 - step, height - 2 + step / 2, -1, log);
			set(level, base, 1 + step, height - 3 + step / 2, 0, log);
		}
		// Leaf canopy: rounded layers that get smaller toward the top.
		int[] layerRadii = {2, 4, 4, 3, 2};
		for (int layer = 0; layer < layerRadii.length; layer++) {
			int radius = layerRadii[layer];
			int y = height - 2 + layer;
			for (int ox = -radius; ox <= radius; ox++) {
				for (int oz = -radius; oz <= radius; oz++) {
					if (ox * ox + oz * oz > radius * radius + 1) {
						continue;
					}
					if (level.getBlockState(base.offset(ox, y, oz)).isAir()) {
						set(level, base, ox, y, oz, leaves);
					}
				}
			}
		}
		placeChest(level, base, 2, 1, -1, random, chests, GamesConfig.STRUCTURE_CHEST_CHANCE);
		placeChest(level, base, -1, 1, 2, random, chests, GamesConfig.STRUCTURE_SECOND_CHEST_CHANCE);
	}

	/** A small camp with a campfire, log benches and a wool tent. */
	private static void buildCamp(ServerLevel level, BlockPos base, RandomSource random, List<BlockPos> chests) {
		BlockState log = Blocks.OAK_LOG.defaultBlockState();
		BlockState wool = (random.nextBoolean() ? Blocks.WHITE_WOOL : Blocks.RED_WOOL).defaultBlockState();
		set(level, base, 1, 1, 0, Blocks.CAMPFIRE.defaultBlockState());
		set(level, base, 2, 1, 1, log);
		set(level, base, 2, 1, -1, log);
		set(level, base, 0, 1, 2, log);
		// Tent on the west side.
		for (int oz = -2; oz <= 2; oz++) {
			for (int oy = 1; oy <= 3; oy++) {
				set(level, base, -2, oy, oz, wool);
				if (oy <= 2) {
					set(level, base, -1, oy, oz, oy == 2 ? Blocks.AIR.defaultBlockState() : wool);
				}
			}
		}
		for (int ox = -2; ox <= 0; ox++) {
			for (int oz = -2; oz <= 2; oz++) {
				if (Math.abs(oz) == 2 || ox == 0) {
					set(level, base, ox, 3, oz, wool);
				}
			}
		}
		placeChest(level, base, 2, 1, 2, random, chests, GamesConfig.STRUCTURE_CHEST_CHANCE);
		placeChest(level, base, 3, 1, -1, random, chests, GamesConfig.STRUCTURE_SECOND_CHEST_CHANCE);
	}

	/** A 7x7 raised stone shrine with four quartz pillars, a roof and a chest in the middle. */
	private static void buildShrine(ServerLevel level, BlockPos base, RandomSource random, List<BlockPos> chests) {
		BlockState floor = Blocks.STONE_BRICKS.defaultBlockState();
		BlockState pattern = Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
		BlockState pillar = Blocks.QUARTZ_BLOCK.defaultBlockState();
		BlockState roof = Blocks.SMOOTH_QUARTZ.defaultBlockState();
		for (int ox = -3; ox <= 3; ox++) {
			for (int oz = -3; oz <= 3; oz++) {
				boolean ring = Math.abs(ox) == 3 || Math.abs(oz) == 3;
				set(level, base, ox, 1, oz, ring ? floor : (((ox + oz) & 1) == 0 ? pattern : floor));
			}
		}
		for (int ox = -3; ox <= 3; ox += 6) {
			for (int oz = -3; oz <= 3; oz += 6) {
				for (int oy = 2; oy <= 5; oy++) {
					set(level, base, ox, oy, oz, pillar);
				}
			}
		}
		for (int ox = -3; ox <= 3; ox++) {
			for (int oz = -3; oz <= 3; oz++) {
				set(level, base, ox, 6, oz, roof);
			}
		}
		for (int ox = -1; ox <= 1; ox++) {
			for (int oz = -1; oz <= 1; oz++) {
				set(level, base, ox, 7, oz, roof);
			}
		}
		placeChest(level, base, 0, 2, 0, random, chests, GamesConfig.STRUCTURE_CHEST_CHANCE);
		placeChest(level, base, 1, 2, 1, random, chests, GamesConfig.STRUCTURE_SECOND_CHEST_CHANCE);
	}

	// ======================================================================================
	// Rare landmark structures: small volcano and ruined ghost town
	// ======================================================================================

	/**
	 * A small volcano (15x15 pad): a tuff, basalt and stone cone with a crater lava pool,
	 * a narrow walled lava channel that pours down the east side, and a rimmed 3x3 lava pool
	 * at the foot. All lava is enclosed by stone, basalt and obsidian walls so it stays inside
	 * the site and never reaches the dome. A chest sits on a safe stone ledge on the west side.
	 */
	private static void buildVolcano(ServerLevel level, BlockPos base, RandomSource random, List<BlockPos> chests) {
		BlockState stone = Blocks.STONE.defaultBlockState();
		BlockState tuff = Blocks.TUFF.defaultBlockState();
		BlockState basalt = Blocks.BASALT.defaultBlockState();
		BlockState smoothBasalt = Blocks.SMOOTH_BASALT.defaultBlockState();
		BlockState blackstone = Blocks.BLACKSTONE.defaultBlockState();
		BlockState andesite = Blocks.ANDESITE.defaultBlockState();
		BlockState cobble = Blocks.COBBLESTONE.defaultBlockState();
		BlockState obsidian = Blocks.OBSIDIAN.defaultBlockState();
		BlockState magma = Blocks.MAGMA_BLOCK.defaultBlockState();
		BlockState air = Blocks.AIR.defaultBlockState();
		BlockState lava = Blocks.LAVA.defaultBlockState();
		BlockState[] conePalette = {stone, tuff, basalt, andesite, smoothBasalt, blackstone};
		int height = 6 + random.nextInt(2);
		int craterY = height - 2;
		double coneRadius = 5.4D;

		// Solid cinder cone with a magma-flecked base and a rounded top.
		for (int dx = -6; dx <= 6; dx++) {
			for (int dz = -6; dz <= 6; dz++) {
				double dist = Math.sqrt((double) dx * dx + (double) dz * dz);
				if (dist > coneRadius) {
					continue;
				}
				int top = 1 + (int) Math.round((height - 1) * (1.0D - dist / coneRadius));
				if (top < 1) {
					top = 1;
				}
				for (int y = 1; y <= top; y++) {
					boolean surface = y == top;
					BlockState state = surface && dist > coneRadius - 0.9D
							&& Math.floorMod(dx * 3 + dz * 5 + height, 7) == 0
							? magma : conePalette[Math.floorMod(dx * 3 + dz * 5 + y * 2, conePalette.length)];
					set(level, base, dx, y, dz, state);
				}
			}
		}

		// Crater cavity: a 3x3 bowl with a raised rim around it.
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				for (int y = craterY + 1; y <= height + 2; y++) {
					set(level, base, dx, y, dz, air);
				}
			}
		}
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				if (Math.max(Math.abs(dx), Math.abs(dz)) != 2) {
					continue;
				}
				if (dx == 2 && dz == 0) {
					continue; // Outlet notch for the lava pour.
				}
				boolean corner = Math.abs(dx) == 2 && Math.abs(dz) == 2;
				for (int y = 1; y <= craterY + 1; y++) {
					BlockState rim = corner && y == craterY + 1 ? obsidian : blackstone;
					set(level, base, dx, y, dz, rim);
				}
			}
		}

		// Foot pool on the east side: a 3x3 lava pool inside a 5x5 stone rim.
		for (int dx = 3; dx <= 7; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				boolean perimeter = dx == 3 || dx == 7 || Math.abs(dz) == 2;
				if (!perimeter) {
					continue;
				}
				set(level, base, dx, 0, dz, stone);
				set(level, base, dx, 1, dz, (dx + dz) % 3 == 0 ? basalt : cobble);
				set(level, base, dx, 2, dz, (dx + dz) % 4 == 0 ? blackstone : stone);
			}
		}

		// Walled stairs down the east slope from the crater to the foot pool.
		int lastChannelX = 1;
		for (int x = 2; x <= 6; x++) {
			int y = craterY - (x - 2);
			if (y < 2) {
				break;
			}
			lastChannelX = x;
			set(level, base, x, y - 1, 0, basalt);
			for (int wallY = y - 1; wallY <= y + 2; wallY++) {
				set(level, base, x, wallY, -1, (wallY == y + 2 && x % 2 == 0) ? obsidian : blackstone);
				set(level, base, x, wallY, 1, (wallY == y + 2 && x % 2 == 0) ? obsidian : blackstone);
			}
			for (int clearY = y + 1; clearY <= y + 3; clearY++) {
				set(level, base, x, clearY, 0, air);
			}
		}

		// Place lava last, after every wall and basin block is solid, so it stays contained.
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				set(level, base, dx, craterY, dz, lava);
			}
		}
		for (int x = 2; x <= lastChannelX; x++) {
			int y = craterY - (x - 2);
			if (y >= 2) {
				set(level, base, x, y, 0, lava);
			}
		}
		for (int x = 4; x <= 6; x++) {
			for (int z = -1; z <= 1; z++) {
				set(level, base, x, 1, z, lava);
			}
		}

		// Safe chest rewards on the west side, away from the lava pour.
		placeChest(level, base, -5, 1, 4, random, chests, 1.0D);
		placeChest(level, base, -5, 1, -4, random, chests, GamesConfig.STRUCTURE_SECOND_CHEST_CHANCE);
	}

	/**
	 * A rare mini ghost town (15x15 pad): four small ruined houses around a broken crossroad,
	 * with cracked gravel and cobble streets, a covered stone well in the middle, and a few
	 * loot chests in the ruined homes. Walls are broken cobble, mossy stone and weathered wood.
	 */
	private static void buildGhostTown(ServerLevel level, BlockPos base, RandomSource random, List<BlockPos> chests) {
		BlockState air = Blocks.AIR.defaultBlockState();
		BlockState cobble = Blocks.COBBLESTONE.defaultBlockState();
		BlockState mossy = Blocks.MOSSY_COBBLESTONE.defaultBlockState();
		BlockState stoneBricks = Blocks.STONE_BRICKS.defaultBlockState();
		BlockState cracked = Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
		BlockState beam = (random.nextBoolean() ? Blocks.OAK_LOG : Blocks.SPRUCE_LOG).defaultBlockState();
		BlockState planks = (random.nextBoolean() ? Blocks.SPRUCE_PLANKS : Blocks.DARK_OAK_PLANKS).defaultBlockState();
		BlockState gravel = Blocks.GRAVEL.defaultBlockState();
		BlockState water = Blocks.WATER.defaultBlockState();
		BlockState[] walls = {cobble, mossy, stoneBricks, cracked};

		// Broken crossroad at ground level: leave some gaps so the old street looks cracked.
		for (int ox = -7; ox <= 7; ox++) {
			for (int oz = -7; oz <= 7; oz++) {
				boolean road = Math.abs(ox) <= 1 || Math.abs(oz) <= 1;
				if (!road || Math.floorMod(ox * 5 + oz * 3, 7) == 0) {
					continue;
				}
				BlockState state = Math.floorMod(ox * 2 + oz * 5, 9) == 0 ? mossy
						: (Math.floorMod(ox + oz * 3, 4) == 0 ? gravel : cobble);
				set(level, base, ox, 0, oz, state);
			}
		}

		// Covered stone well in the middle: a ring at ground level, corner posts and a small roof.
		for (int ox = -1; ox <= 1; ox++) {
			for (int oz = -1; oz <= 1; oz++) {
				boolean ring = ox != 0 || oz != 0;
				set(level, base, ox, 1, oz, ring ? ((ox + oz) % 2 == 0 ? mossy : cobble) : water);
			}
		}
		for (int ox = -1; ox <= 1; ox += 2) {
			for (int oz = -1; oz <= 1; oz += 2) {
				set(level, base, ox, 2, oz, beam);
			}
		}
		for (int ox = -1; ox <= 1; ox++) {
			for (int oz = -1; oz <= 1; oz++) {
				set(level, base, ox, 3, oz, planks);
			}
		}

		// Four ruined houses at the corners, doors facing the crossroad.
		buildRuinedHouse(level, base, -4, -4, 1, random, walls, beam, planks, air,
				chests, GamesConfig.STRUCTURE_CHEST_CHANCE);
		buildRuinedHouse(level, base, 4, -4, -1, random, walls, beam, planks, air,
				chests, GamesConfig.STRUCTURE_CHEST_CHANCE);
		buildRuinedHouse(level, base, -4, 4, 1, random, walls, beam, planks, air,
				chests, GamesConfig.STRUCTURE_SECOND_CHEST_CHANCE);
		buildRuinedHouse(level, base, 4, 4, -1, random, walls, beam, planks, air, chests, 0.0D);
	}

	/** Builds one 5x5 ruined house with broken walls, window holes, an open door and a patchy roof. */
	private static void buildRuinedHouse(ServerLevel level, BlockPos base, int houseX, int houseZ, int doorSide,
			RandomSource random, BlockState[] walls, BlockState beam, BlockState planks, BlockState air,
			List<BlockPos> chests, double chestChance) {
		int wallHeight = 3 + random.nextInt(2);
		for (int lx = -2; lx <= 2; lx++) {
			for (int lz = -2; lz <= 2; lz++) {
				boolean edge = Math.abs(lx) == 2 || Math.abs(lz) == 2;
				if (!edge) {
					continue;
				}
				boolean corner = Math.abs(lx) == 2 && Math.abs(lz) == 2;
				boolean door = lx == doorSide * 2 && lz == 0;
				boolean window = !door && ((Math.abs(lx) == 2 && lz == 0) || (lx == 0 && Math.abs(lz) == 2));
				int top = corner ? wallHeight + 1 : wallHeight;
				if (!corner && random.nextFloat() < 0.22F) {
					top = Math.max(1, top - 1);
				}
				for (int oy = 1; oy <= top; oy++) {
					if (door && oy <= 2) {
						continue;
					}
					if (window && oy == 2) {
						continue;
					}
					if (oy == top && !corner && random.nextFloat() < 0.35F) {
						continue;
					}
					BlockState state = corner ? beam
							: walls[Math.floorMod(lx * 3 + lz * 5 + oy + houseX, walls.length)];
					set(level, base, houseX + lx, oy, houseZ + lz, state);
				}
			}
		}
		// Wooden lintel over the doorway.
		set(level, base, houseX + doorSide * 2, 3, houseZ, beam);
		// Patchy roof: scattered planks at the eaves, with many holes.
		int roofY = wallHeight + 2;
		for (int lx = -2; lx <= 2; lx++) {
			for (int lz = -2; lz <= 2; lz++) {
				if (random.nextFloat() < 0.40F) {
					set(level, base, houseX + lx, roofY, houseZ + lz, planks);
				}
			}
		}
		if (chestChance > 0.0D) {
			int chestX = houseX - doorSide;
			placeChest(level, base, chestX, 1, houseZ - 1, random, chests, chestChance);
		}
	}
}
