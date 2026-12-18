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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Optional random structures around the arena: wooden huts, stone watchtowers, ruins, a camp,
 * a shrine and giant trees. Each structure is rolled at random and may hold a loot chest.
 * A few small traps (TNT pressure plate, lava pit or water pit) also spawn near the dome edge.
 * Chests placed here are added to the match chest list, so tributes can loot them too.
 *
 * <p>Structures sit outside the main arena (the flat base with the platforms and the Cornucopia),
 * in the natural ring of surrounding land between the base edge and the dome. They keep clear of
 * the dome shell and each other, and every site gets a small pad so it sits on the natural
 * terrain. Turned on by the "Structures" option in the Horn menu.</p>
 */
public final class ArenaStructures {
	/** How many ticks worth of structure layouts exist; used only for picking randomly. */
	private static final int TYPE_COUNT = 6;
	/** Half-width of the pad prepared under every structure (7x7). */
	private static final int SITE_HALF = 3;
	/** Half-width of the pad prepared under every trap (5x5). */
	private static final int TRAP_SITE_HALF = 2;
	/** Number of trap layouts: TNT pressure plate, lava pit, water pit. */
	private static final int TRAP_TYPE_COUNT = 3;
	/** Vertical ground search range for the natural ring (blocks above and below the floor). */
	private static final int GROUND_SCAN_UP = 10;
	private static final int GROUND_SCAN_DOWN = 8;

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
		List<BlockPos> placed = new ArrayList<>();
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
			for (int attempt = 0; attempt < 80; attempt++) {
				double angle = sectorAngle + (random.nextDouble() - 0.5D) * sector * 0.8D;
				double radius = sampleAreaRadius(random, minRadius, maxRadius);
				int dx = (int) Math.round(Math.cos(angle) * radius);
				int dz = (int) Math.round(Math.sin(angle) * radius);
				if (tooCloseToStructure(placed, floorCenter, dx, dz)) {
					continue;
				}
				BlockPos base = findGround(level, floorCenter, dx, dz);
				if (base == null) {
					continue;
				}
				// Prepare a small pad and clear the footprint so the structure sits on natural ground.
				prepareSite(level, base, theme);
				int type = random.nextInt(TYPE_COUNT);
				switch (type) {
					case 0 -> buildHut(level, base, random, chests);
					case 1 -> buildTower(level, base, random, chests);
					case 2 -> buildRuin(level, base, random, chests);
					case 3 -> buildGiantTree(level, base, random, theme, chests);
					case 4 -> buildCamp(level, base, random, chests);
					default -> buildShrine(level, base, random, chests);
				}
				placed.add(base.immutable());
				break;
			}
		}
		placeTraps(level, floorCenter, random, settings, theme, placed);
		return chests;
	}

	/** Samples a radius evenly by ring area, so the wide outer land gets its share of structures. */
	private static double sampleAreaRadius(RandomSource random, double minRadius, double maxRadius) {
		double lo = Math.max(0.0D, minRadius);
		double hi = Math.max(lo, maxRadius);
		return Math.sqrt(lo * lo + random.nextDouble() * (hi * hi - lo * lo));
	}

	/** Finds solid natural ground with room above it near the arena floor height. */
	@Nullable
	private static BlockPos findGround(ServerLevel level, BlockPos floorCenter, int dx, int dz) {
		int x = floorCenter.getX() + dx;
		int z = floorCenter.getZ() + dz;
		int floorY = floorCenter.getY();
		for (int dy = GROUND_SCAN_UP; dy >= -GROUND_SCAN_DOWN; dy--) {
			BlockPos pos = new BlockPos(x, floorY + dy, z);
			BlockState state = level.getBlockState(pos);
			if (!state.isSolid() || !state.getFluidState().isEmpty()) {
				continue;
			}
			if (state.getBlock() instanceof LeavesBlock || state.is(BlockTags.LOGS)) {
				continue;
			}
			BlockPos above = pos.above();
			if (level.getBlockState(above).canBeReplaced() && level.getBlockState(above.above()).canBeReplaced()) {
				return pos.immutable();
			}
		}
		return null;
	}

	private static boolean tooCloseToStructure(List<BlockPos> placed, BlockPos floorCenter, int dx, int dz) {
		return tooClose(placed, floorCenter.getX() + dx, floorCenter.getZ() + dz, GamesConfig.STRUCTURE_SPACING);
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

	/** Clears plants, leaves and logs above the site and builds a small pad under the structure. */
	private static void prepareSite(ServerLevel level, BlockPos base, ArenaTheme theme) {
		BlockState air = Blocks.AIR.defaultBlockState();
		BlockState pad = theme.groundBlock().defaultBlockState();
		BlockState filler = theme.fillerBlock().defaultBlockState();
		for (int ox = -SITE_HALF; ox <= SITE_HALF; ox++) {
			for (int oz = -SITE_HALF; oz <= SITE_HALF; oz++) {
				// A flat pad at ground level so walls never float over slopes.
				level.setBlock(base.offset(ox, 0, oz), pad, 2);
				for (int below = 1; below <= 3; below++) {
					BlockPos fillPos = base.offset(ox, -below, oz);
					if (level.getBlockState(fillPos).isAir()) {
						level.setBlock(fillPos, filler, 2);
					}
				}
				for (int oy = 1; oy <= 18; oy++) {
					BlockPos pos = base.offset(ox, oy, oz);
					if (!level.getBlockState(pos).isAir()) {
						level.setBlock(pos, air, 2);
					}
				}
			}
		}
	}

	private static void set(ServerLevel level, BlockPos base, int ox, int oy, int oz, BlockState state) {
		level.setBlock(base.offset(ox, oy, oz), state, 2);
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
				BlockPos base = findGround(level, floorCenter, dx, dz);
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

	/** Clears plants and trees and prepares a small 5x5 flat pad for a trap. */
	private static void prepareTrapSite(ServerLevel level, BlockPos base, ArenaTheme theme) {
		BlockState air = Blocks.AIR.defaultBlockState();
		BlockState pad = theme.groundBlock().defaultBlockState();
		BlockState filler = theme.fillerBlock().defaultBlockState();
		for (int ox = -TRAP_SITE_HALF; ox <= TRAP_SITE_HALF; ox++) {
			for (int oz = -TRAP_SITE_HALF; oz <= TRAP_SITE_HALF; oz++) {
				level.setBlock(base.offset(ox, 0, oz), pad, 2);
				for (int below = 1; below <= 3; below++) {
					BlockPos fillPos = base.offset(ox, -below, oz);
					if (level.getBlockState(fillPos).isAir()) {
						level.setBlock(fillPos, filler, 2);
					}
				}
				for (int oy = 1; oy <= 12; oy++) {
					BlockPos pos = base.offset(ox, oy, oz);
					if (!level.getBlockState(pos).isAir()) {
						level.setBlock(pos, air, 2);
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
		level.setBlock(pos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing), 2);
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
}
