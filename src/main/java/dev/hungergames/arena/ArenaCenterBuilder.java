package dev.hungergames.arena;

import dev.hungergames.config.GamesConfig;
import dev.hungergames.game.MatchSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

import org.jetbrains.annotations.Nullable;
import java.util.List;

/**
 * Builds the random center decoration of the flat arena: the classic Cornucopia, a lake arena
 * with a central island and twelve spokes, a flower meadow with a white sculpture, a glowing
 * stone circle, a circular hedge maze, or a bonfire camp.
 *
 * <p>Every style keeps the same flat base radius, platform ring and chest rules, so the game
 * plays the same way in all of them. The lake uses the biome for its beach and lake bed and
 * keeps the biome's shore trees around the water. The sculpture garden plants flowers picked
 * for the biome in radial beds. The stone circle, hedge maze and bonfire camp take their
 * stone, leaves, snow, sand, wood and light blocks from the biome theme.</p>
 */
public final class ArenaCenterBuilder {
	private static final double TWO_PI = Math.PI * 2.0;
	/** Spokes sit halfway between the usual platform angles so platforms stay in the water. */
	private static final double SPOKE_ANGLE_OFFSET = Math.PI / 24.0;

	private ArenaCenterBuilder() {
	}

	/** Radius of the stone island (the old central plaza) under the Cornucopia in a lake arena. */
	public static double islandRadius(MatchSettings settings) {
		return settings.plazaRadius();
	}

	/** Outer radius of the lake. The rest of the flat base is beach and biome shore. */
	public static double lakeRadius(MatchSettings settings) {
		return lakeRadiusFor(settings.arenaRadius());
	}

	/** Stone island radius for an arena base radius, matching {@link MatchSettings#plazaRadius()}. */
	public static double islandRadiusFor(int arenaRadius) {
		double scale = arenaRadius / (double) GamesConfig.ARENA_RADIUS;
		return Math.max(GamesConfig.PLAZA_RADIUS,
				Math.round(GamesConfig.PLAZA_RADIUS * scale * 2.0D) / 2.0D);
	}

	/** Outer lake radius for an arena base radius. */
	public static double lakeRadiusFor(int arenaRadius) {
		return Math.max(islandRadiusFor(arenaRadius) + 8.0D,
				arenaRadius - GamesConfig.LAKE_SHORE_MARGIN);
	}

	/** Outer end radius of the land spokes for an arena base radius. */
	public static double spokeOuterFor(int arenaRadius) {
		return Math.min(arenaRadius - 1.0D,
				lakeRadiusFor(arenaRadius) + GamesConfig.LAKE_BEACH_WIDTH * 0.5D);
	}

	/** Index of the land spoke closest to the given world position around the arena center. */
	public static int nearestSpokeIndex(double centerX, double centerZ, double x, double z) {
		double angle = Math.atan2(z - centerZ, x - centerX);
		int best = 0;
		double bestDiff = Double.MAX_VALUE;
		for (int i = 0; i < GamesConfig.LAKE_SPOKE_COUNT; i++) {
			double diff = Math.abs(Math.atan2(Math.sin(angle - spokeAngle(i)), Math.cos(angle - spokeAngle(i))));
			if (diff < bestDiff) {
				bestDiff = diff;
				best = i;
			}
		}
		return best;
	}

	/** True if the world position lies on one of the land spokes between the two radii. */
	public static boolean isOnSpokeAt(double centerX, double centerZ, double x, double z,
			double innerRadius, double outerRadius) {
		return isOnSpoke(x - centerX, z - centerZ, innerRadius, outerRadius);
	}

	public static int spokeCount() {
		return GamesConfig.LAKE_SPOKE_COUNT;
	}

	/** Angle of spoke {@code index} in radians. */
	public static double spokeAngle(int index) {
		return SPOKE_ANGLE_OFFSET + index * (TWO_PI / GamesConfig.LAKE_SPOKE_COUNT);
	}

	/** True if the block offset (dx, dz) lies on one of the land spokes between the two radii. */
	public static boolean isOnSpoke(double dx, double dz, double innerRadius, double outerRadius) {
		double r = Math.sqrt(dx * dx + dz * dz);
		if (r <= innerRadius || r > outerRadius) {
			return false;
		}
		for (int i = 0; i < GamesConfig.LAKE_SPOKE_COUNT; i++) {
			double angle = spokeAngle(i);
			double px = Math.cos(angle);
			double pz = Math.sin(angle);
			if (dx * px + dz * pz <= 0.0D) {
				continue;
			}
			double perpendicular = Math.abs(dx * pz - dz * px);
			if (perpendicular <= GamesConfig.LAKE_SPOKE_HALF_WIDTH) {
				return true;
			}
		}
		return false;
	}

	/** Flowers used for the radial beds in a sculpture garden, picked to fit the biome theme. */
	public static Block[] flowerPalette(ArenaTheme theme) {
		return switch (theme) {
			case TEMPERATE -> new Block[]{Blocks.POPPY, Blocks.DANDELION, Blocks.CORNFLOWER,
					Blocks.OXEYE_DAISY, Blocks.AZURE_BLUET, Blocks.RED_TULIP, Blocks.ORANGE_TULIP,
					Blocks.WHITE_TULIP, Blocks.PINK_TULIP, Blocks.ALLIUM, Blocks.LILY_OF_THE_VALLEY};
			case SNOWY -> new Block[]{Blocks.WHITE_TULIP, Blocks.AZURE_BLUET, Blocks.CORNFLOWER,
					Blocks.LILY_OF_THE_VALLEY, Blocks.OXEYE_DAISY, Blocks.BLUE_ORCHID};
			case DESERT -> new Block[]{Blocks.DANDELION, Blocks.ORANGE_TULIP, Blocks.RED_TULIP,
					Blocks.POPPY, Blocks.CORNFLOWER};
			case BADLANDS -> new Block[]{Blocks.ORANGE_TULIP, Blocks.RED_TULIP, Blocks.POPPY,
					Blocks.DANDELION, Blocks.ALLIUM};
			case SAVANNA -> new Block[]{Blocks.ORANGE_TULIP, Blocks.DANDELION, Blocks.RED_TULIP,
					Blocks.CORNFLOWER, Blocks.OXEYE_DAISY, Blocks.POPPY};
			case TAIGA -> new Block[]{Blocks.POPPY, Blocks.CORNFLOWER, Blocks.WHITE_TULIP,
					Blocks.AZURE_BLUET, Blocks.LILY_OF_THE_VALLEY, Blocks.OXEYE_DAISY, Blocks.ALLIUM};
			case JUNGLE -> new Block[]{Blocks.BLUE_ORCHID, Blocks.ORANGE_TULIP, Blocks.RED_TULIP,
					Blocks.POPPY, Blocks.ALLIUM, Blocks.CORNFLOWER, Blocks.OXEYE_DAISY};
		};
	}

	/**
	 * Builds the chosen center style and returns the positions of the stocked chests around it.
	 */
	public static List<BlockPos> build(ServerLevel level, BlockPos floorCenter, RandomSource random,
			MatchSettings settings, ArenaTheme theme, ArenaCenterStyle style) {
		return switch (style) {
			case CLASSIC -> CornucopiaBuilder.build(level, floorCenter, random, settings);
			case LAKE -> buildLake(level, floorCenter, random, settings, theme);
			case SCULPTURE -> buildSculptureGarden(level, floorCenter, random, settings, theme);
			case STONE_CIRCLE -> buildStoneCircle(level, floorCenter, random, settings, theme);
			case HEDGE_MAZE -> buildHedgeMaze(level, floorCenter, random, settings, theme);
			case BONFIRE -> buildBonfireCamp(level, floorCenter, random, settings, theme);
		};
	}

	// ======================================================================================
	// Lake arena: central island, water, twelve spokes, beach and biome shore
	// ======================================================================================

	private static List<BlockPos> buildLake(ServerLevel level, BlockPos floorCenter, RandomSource random,
			MatchSettings settings, ArenaTheme theme) {
		int cx = floorCenter.getX();
		int cz = floorCenter.getZ();
		int floorY = floorCenter.getY();
		double arenaRadius = settings.arenaRadius();
		double islandRadius = islandRadius(settings);
		double lakeRadius = lakeRadius(settings);
		double spokeOuter = Math.min(arenaRadius - 1.0D, lakeRadius + GamesConfig.LAKE_BEACH_WIDTH * 0.5D);
		int range = (int) Math.ceil(arenaRadius);
		BlockState water = Blocks.WATER.defaultBlockState();
		BlockState air = Blocks.AIR.defaultBlockState();
		BlockState spokeBlock = theme.plazaEdgeBlock().defaultBlockState();
		BlockState islandCenter = theme.plazaCenterBlock().defaultBlockState();
		BlockState islandEdge = theme.plazaEdgeBlock().defaultBlockState();
		BlockState beach = beachBlock(theme);

		for (int dx = -range; dx <= range; dx++) {
			for (int dz = -range; dz <= range; dz++) {
				double r = Math.sqrt(dx * dx + dz * dz);
				if (r > arenaRadius) {
					continue;
				}
				BlockPos column = new BlockPos(cx + dx, floorY, cz + dz);
				if (r > lakeRadius) {
					if (r <= lakeRadius + GamesConfig.LAKE_BEACH_WIDTH) {
						level.setBlock(column, beach, 2);
					}
					continue;
				}
				if (r <= islandRadius) {
					// The island keeps the plaza look: themed stone center and a darker/edge rim.
					level.setBlock(column, r > islandRadius - 1.5D ? islandEdge : islandCenter, 2);
					continue;
				}
				if (isOnSpoke(dx, dz, islandRadius, spokeOuter)) {
					level.setBlock(column, spokeBlock, 2);
					continue;
				}
				for (int depth = 0; depth > -GamesConfig.LAKE_DEPTH; depth--) {
					level.setBlock(column.offset(0, depth, 0), water, 2);
				}
				level.setBlock(column.offset(0, -GamesConfig.LAKE_DEPTH, 0), lakeBedBlock(theme, random), 2);
			}
		}
		// Remove any plants above the water or beach (the flat base was cleared earlier).
		double clearRadius = lakeRadius + GamesConfig.LAKE_BEACH_WIDTH;
		for (int dx = -range; dx <= range; dx++) {
			for (int dz = -range; dz <= range; dz++) {
				double r = Math.sqrt(dx * dx + dz * dz);
				if (r <= clearRadius) {
					level.setBlock(new BlockPos(cx + dx, floorY + 1, cz + dz), air, 2);
				}
			}
		}
		// The Cornucopia sits on the central island, with its chests around it.
		return CornucopiaBuilder.build(level, floorCenter, random, settings);
	}

	private static BlockState beachBlock(ArenaTheme theme) {
		return switch (theme) {
			case SNOWY -> Blocks.SNOW_BLOCK.defaultBlockState();
			case BADLANDS -> Blocks.RED_SAND.defaultBlockState();
			default -> Blocks.SAND.defaultBlockState();
		};
	}

	private static BlockState lakeBedBlock(ArenaTheme theme, RandomSource random) {
		int roll = random.nextInt(100);
		return switch (theme) {
			case SNOWY -> roll < 50 ? Blocks.GRAVEL.defaultBlockState()
					: roll < 75 ? Blocks.SAND.defaultBlockState() : Blocks.CLAY.defaultBlockState();
			case BADLANDS -> roll < 50 ? Blocks.RED_SAND.defaultBlockState()
					: roll < 80 ? Blocks.TERRACOTTA.defaultBlockState() : Blocks.GRAVEL.defaultBlockState();
			default -> roll < 55 ? Blocks.SAND.defaultBlockState()
					: roll < 80 ? Blocks.CLAY.defaultBlockState() : Blocks.GRAVEL.defaultBlockState();
		};
	}

	// ======================================================================================
	// Sculpture garden: radial flower beds, white crystal sculpture and pedestal ring
	// ======================================================================================

	private static List<BlockPos> buildSculptureGarden(ServerLevel level, BlockPos floorCenter, RandomSource random,
			MatchSettings settings, ArenaTheme theme) {
		buildFlowerMeadow(level, floorCenter, settings, theme);
		buildSculpture(level, floorCenter);
		buildPedestals(level, floorCenter, settings);
		return CornucopiaBuilder.placeCenterChests(level, floorCenter, random, settings);
	}

	private static void buildFlowerMeadow(ServerLevel level, BlockPos floorCenter, MatchSettings settings,
			ArenaTheme theme) {
		int cx = floorCenter.getX();
		int cz = floorCenter.getZ();
		int floorY = floorCenter.getY();
		double inner = settings.plazaRadius() + 1.0D;
		double outer = settings.forestInnerRadius() - 0.5D;
		int range = (int) Math.ceil(outer);
		Block[] palette = flowerPalette(theme);
		BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
		BlockState air = Blocks.AIR.defaultBlockState();
		BlockState shortGrass = Blocks.SHORT_GRASS.defaultBlockState();
		double sectors = 12.0D;
		double sectorSize = TWO_PI / sectors;

		for (int dx = -range; dx <= range; dx++) {
			for (int dz = -range; dz <= range; dz++) {
				double r = Math.sqrt(dx * dx + dz * dz);
				if (r < inner || r > outer) {
					continue;
				}
				BlockPos groundPos = new BlockPos(cx + dx, floorY, cz + dz);
				level.setBlock(groundPos, grass, 2);
				BlockPos plantPos = groundPos.above();
				// A green ray every fourth sector, like paths between the flower beds.
				double angle = Math.atan2(dz, dx);
				int sector = Math.floorMod((int) Math.floor((angle + Math.PI) / sectorSize), 12);
				double bandPos = (r - inner) / 3.0D;
				int band = (int) Math.floor(bandPos);
				if (sector % 4 == 3 || band % 4 == 3) {
					level.setBlock(plantPos, (sector + band) % 2 == 0 ? shortGrass : air, 2);
					continue;
				}
				if ((dx * 3 + dz * 5 + band * 7) % 11 == 0) {
					level.setBlock(plantPos, shortGrass, 2);
					continue;
				}
				int colorIndex = Math.floorMod(sector + (band / 2) * 3, palette.length);
				level.setBlock(plantPos, palette[colorIndex].defaultBlockState(), 2);
			}
		}
	}

	/** One leaning white crystal shard of the sculpture: base offset, height, base radius and lean. */
	private record Shard(int ox, int oz, int height, double baseRadius, double leanX, double leanZ) {
	}

	private static final Shard[] SCULPTURE_SHARDS = {
			new Shard(0, 0, 16, 2.0D, 0.0D, 0.0D),
			new Shard(2, 0, 12, 1.4D, 0.6D, 0.0D),
			new Shard(-2, 1, 13, 1.5D, -0.5D, 0.3D),
			new Shard(1, -2, 10, 1.3D, 0.2D, -0.6D),
			new Shard(-1, -2, 11, 1.2D, -0.4D, -0.5D),
			new Shard(2, 2, 9, 1.1D, 0.5D, 0.4D),
			new Shard(-2, -1, 14, 1.4D, -0.7D, -0.2D)
	};

	private static void buildSculpture(ServerLevel level, BlockPos floorCenter) {
		BlockState quartz = Blocks.QUARTZ_BLOCK.defaultBlockState();
		BlockState smooth = Blocks.SMOOTH_QUARTZ.defaultBlockState();
		BlockState white = Blocks.WHITE_CONCRETE.defaultBlockState();
		BlockState lightGray = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
		// Two-step white podium above the plaza floor.
		for (int dx = -4; dx <= 4; dx++) {
			for (int dz = -4; dz <= 4; dz++) {
				double r = Math.sqrt(dx * dx + dz * dz);
				if (r > 4.0D) {
					continue;
				}
				level.setBlock(floorCenter.offset(dx, 1, dz), r > 3.0D ? quartz : smooth, 2);
			}
		}
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				if (dx * dx + dz * dz <= 7) {
					level.setBlock(floorCenter.offset(dx, 2, dz), white, 2);
				}
			}
		}
		// Angular crystal spires that lean slightly apart.
		for (Shard shard : SCULPTURE_SHARDS) {
			for (int dy = 0; dy < shard.height(); dy++) {
				double t = dy / (double) shard.height();
				double radius = Math.max(0.55D, shard.baseRadius() * (1.0D - 0.85D * t));
				int shiftX = (int) Math.round(shard.leanX() * dy * 0.3D);
				int shiftZ = (int) Math.round(shard.leanZ() * dy * 0.3D);
				int reach = (int) Math.ceil(radius);
				for (int ox = -reach; ox <= reach; ox++) {
					for (int oz = -reach; oz <= reach; oz++) {
						if (ox * ox + oz * oz > radius * radius) {
							continue;
						}
						int key = Math.floorMod(dy + ox * 2 + oz * 3 + shard.ox(), 6);
						BlockState state = switch (key) {
							case 0 -> lightGray;
							case 1 -> smooth;
							case 2, 3 -> white;
							default -> quartz;
						};
						level.setBlock(floorCenter.offset(shard.ox() + shiftX + ox, 3 + dy,
								shard.oz() + shiftZ + oz), state, 2);
					}
				}
			}
		}
	}

	private static void buildPedestals(ServerLevel level, BlockPos floorCenter, MatchSettings settings) {
		int count = GamesConfig.SCULPTURE_PEDESTAL_COUNT;
		double radius = settings.plazaRadius() + 2.5D;
		BlockState base = Blocks.QUARTZ_BLOCK.defaultBlockState();
		BlockState middle = Blocks.SMOOTH_QUARTZ.defaultBlockState();
		BlockState top = Blocks.SEA_LANTERN.defaultBlockState();
		for (int i = 0; i < count; i++) {
			double angle = TWO_PI * i / count + Math.PI / 24.0D;
			int dx = (int) Math.round(Math.cos(angle) * radius);
			int dz = (int) Math.round(Math.sin(angle) * radius);
			BlockPos pos = floorCenter.offset(dx, 1, dz);
			level.setBlock(pos, base, 2);
			level.setBlock(pos.above(), middle, 2);
			level.setBlock(pos.above(2), top, 2);
		}
	}

	// ======================================================================================
	// Shared biome palettes for the extra center styles
	// ======================================================================================

	/** Main stone block for monuments in this biome theme. */
	public static Block themeStone(ArenaTheme theme) {
		return switch (theme) {
			case TEMPERATE -> Blocks.STONE_BRICKS;
			case SNOWY -> Blocks.STONE_BRICKS;
			case DESERT -> Blocks.SMOOTH_SANDSTONE;
			case BADLANDS -> Blocks.TERRACOTTA;
			case SAVANNA -> Blocks.POLISHED_ANDESITE;
			case TAIGA -> Blocks.MOSSY_STONE_BRICKS;
			case JUNGLE -> Blocks.MOSSY_STONE_BRICKS;
		};
	}

	/** Accent stone, trim or snow/sand block for monuments in this biome theme. */
	public static Block themeAccent(ArenaTheme theme) {
		return switch (theme) {
			case TEMPERATE -> Blocks.MOSSY_STONE_BRICKS;
			case SNOWY -> Blocks.PACKED_ICE;
			case DESERT -> Blocks.CHISELED_SANDSTONE;
			case BADLANDS -> Blocks.ORANGE_TERRACOTTA;
			case SAVANNA -> Blocks.SMOOTH_SANDSTONE;
			case TAIGA -> Blocks.STONE_BRICKS;
			case JUNGLE -> Blocks.STONE_BRICKS;
		};
	}

	/** Warm or cool light block that fits this biome theme. */
	public static Block themeLight(ArenaTheme theme) {
		return switch (theme) {
			case TEMPERATE, SNOWY -> Blocks.SEA_LANTERN;
			case DESERT, BADLANDS, SAVANNA -> Blocks.GLOWSTONE;
			case TAIGA, JUNGLE -> Blocks.SHROOMLIGHT;
		};
	}

	// ======================================================================================
	// Stone circle: standing stones, glowing monolith and a stepped stone dais
	// ======================================================================================

	/** Radius of the ring of standing stones. Stays outside the chest ring and inside the forest. */
	public static double stoneCircleRadius(MatchSettings settings) {
		return Math.max(10.5D, settings.plazaRadius() - 0.5D);
	}

	private static List<BlockPos> buildStoneCircle(ServerLevel level, BlockPos floorCenter, RandomSource random,
			MatchSettings settings, ArenaTheme theme) {
		int floorY = floorCenter.getY();
		double ringRadius = stoneCircleRadius(settings);
		double daisRadius = GamesConfig.STONE_CIRCLE_DAIS_RADIUS;
		BlockState stone = themeStone(theme).defaultBlockState();
		BlockState accent = themeAccent(theme).defaultBlockState();
		BlockState light = themeLight(theme).defaultBlockState();
		int range = (int) Math.ceil(ringRadius + 2.0D);

		for (int dx = -range; dx <= range; dx++) {
			for (int dz = -range; dz <= range; dz++) {
				double r = Math.sqrt((double) dx * dx + (double) dz * dz);
				if (r <= daisRadius) {
					// A raised round dais under the monolith; it stays clear of the chest ring.
					level.setBlock(floorCenter.offset(dx, 1, dz), r > daisRadius - 1.0D ? accent : stone, 2);
					continue;
				}
				if (Math.abs(r - ringRadius) <= 1.8D) {
					// A worn stone path ring around the standing stones.
					level.setBlock(floorCenter.offset(dx, 0, dz),
							Math.floorMod(dx + dz, 2) == 0 ? accent : stone, 2);
				}
			}
		}

		int stoneCount = GamesConfig.STONE_CIRCLE_STONES;
		for (int i = 0; i < stoneCount; i++) {
			// Offset half a step so no standing stone sits on a starting-platform axis.
			double angle = TWO_PI * (i + 0.5D) / stoneCount;
			int bx = (int) Math.round(Math.cos(angle) * ringRadius);
			int bz = (int) Math.round(Math.sin(angle) * ringRadius);
			int height = 3 + (i * 5) % 3;
			boolean lit = i % 3 == 0;
			for (int ox = 0; ox <= 1; ox++) {
				for (int oz = 0; oz <= 1; oz++) {
					for (int dy = 1; dy <= height; dy++) {
						BlockState state = dy % 3 == 0 || dy == height ? accent : stone;
						level.setBlock(floorCenter.offset(bx + ox, dy, bz + oz), state, 2);
					}
					if (lit) {
						level.setBlock(floorCenter.offset(bx + ox, height + 1, bz + oz), light, 2);
					}
				}
			}
		}

		// Central glowing monolith: a broad base that narrows to a light-topped spire.
		int totalHeight = 9 + random.nextInt(3);
		for (int dy = 2; dy <= totalHeight; dy++) {
			int reach = dy <= 4 ? 1 : 0;
			for (int ox = -reach; ox <= reach; ox++) {
				for (int oz = -reach; oz <= reach; oz++) {
					BlockState state = dy % 3 == 0 ? accent : stone;
					level.setBlock(floorCenter.offset(ox, dy, oz), state, 2);
				}
			}
		}
		level.setBlock(floorCenter.offset(0, totalHeight + 1, 0), light, 2);
		level.setBlock(floorCenter.offset(0, totalHeight + 2, 0), accent, 2);
		return CornucopiaBuilder.placeCenterChests(level, floorCenter, random, settings);
	}

	// ======================================================================================
	// Hedge maze: three circular hedge or wall rings with four gates each and lantern posts
	// ======================================================================================

	/** Radii of the concentric maze rings. They stay outside the chests and inside the platforms. */
	public static double[] mazeRingRadii(MatchSettings settings) {
		double inner = Math.max(settings.plazaRadius(), GamesConfig.MAZE_INNER_CLEAR_RADIUS);
		double outerLimit = settings.platformRingRadius() - GamesConfig.MAZE_PLATFORM_GAP;
		double outer = Math.min(outerLimit, settings.plazaRadius() + GamesConfig.MAZE_OUTER_EXTRA);
		if (outer < inner + 4.0D) {
			outer = Math.min(settings.platformRingRadius() - GamesConfig.MAZE_PLATFORM_GAP,
					Math.max(inner + 4.0D, outer));
		}
		int count = Math.max(2, GamesConfig.MAZE_RING_COUNT);
		double[] radii = new double[count];
		for (int i = 0; i < count; i++) {
			radii[i] = inner + (outer - inner) * i / (count - 1);
		}
		return radii;
	}

	/**
	 * True when the block offset lies in a gate opening of the given maze ring. Even rings
	 * have gates on the four cardinal directions; odd rings have gates on the diagonals. This
	 * makes approaching tributes weave between the rings.
	 */
	public static boolean isMazeGateOpen(int dx, int dz, int ringIndex) {
		double halfWidth = GamesConfig.MAZE_GATE_HALF_WIDTH;
		if (Math.floorMod(ringIndex, 2) == 1) {
			return Math.abs(Math.abs(dx) - Math.abs(dz)) <= halfWidth * Math.sqrt(2.0D);
		}
		return Math.min(Math.abs(dx), Math.abs(dz)) <= halfWidth;
	}

	/** Wall block of the maze for this biome theme: leaves, sandstone or terracotta. */
	public static Block hedgeWallBlock(ArenaTheme theme) {
		return switch (theme) {
			case TEMPERATE -> Blocks.OAK_LEAVES;
			case SNOWY, TAIGA -> Blocks.SPRUCE_LEAVES;
			case DESERT -> Blocks.SANDSTONE;
			case BADLANDS -> Blocks.TERRACOTTA;
			case SAVANNA -> Blocks.ACACIA_LEAVES;
			case JUNGLE -> Blocks.JUNGLE_LEAVES;
		};
	}

	/** Decorative top layer of the maze wall, or null for plain leaf hedges. */
	@Nullable
	public static Block hedgeCapBlock(ArenaTheme theme) {
		return switch (theme) {
			case SNOWY -> Blocks.SNOW;
			case DESERT -> Blocks.SMOOTH_SANDSTONE;
			case BADLANDS -> Blocks.ORANGE_TERRACOTTA;
			default -> null;
		};
	}

	private static boolean mazeUsesLeaves(ArenaTheme theme) {
		return theme != ArenaTheme.DESERT && theme != ArenaTheme.BADLANDS;
	}

	private static List<BlockPos> buildHedgeMaze(ServerLevel level, BlockPos floorCenter, RandomSource random,
			MatchSettings settings, ArenaTheme theme) {
		double[] rings = mazeRingRadii(settings);
		double outerRadius = rings[rings.length - 1];
		int range = (int) Math.ceil(outerRadius + 2.0D);
		Block wallBlock = hedgeWallBlock(theme);
		BlockState wallState = mazeUsesLeaves(theme)
				? wallBlock.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true).setValue(LeavesBlock.DISTANCE, 1)
				: wallBlock.defaultBlockState();
		Block capBlock = hedgeCapBlock(theme);
		BlockState capState = capBlock == null ? null : capBlock.defaultBlockState();

		for (int dx = -range; dx <= range; dx++) {
			for (int dz = -range; dz <= range; dz++) {
				double r = Math.sqrt((double) dx * dx + (double) dz * dz);
				if (r > outerRadius + GamesConfig.MAZE_WALL_HALF_THICKNESS) {
					continue;
				}
				for (int ring = 0; ring < rings.length; ring++) {
					if (Math.abs(r - rings[ring]) > GamesConfig.MAZE_WALL_HALF_THICKNESS
							|| isMazeGateOpen(dx, dz, ring)) {
						continue;
					}
					level.setBlock(floorCenter.offset(dx, 1, dz), wallState, 2);
					level.setBlock(floorCenter.offset(dx, 2, dz), wallState, 2);
					if (capState != null) {
						level.setBlock(floorCenter.offset(dx, 3, dz), capState, 2);
					}
					break;
				}
			}
		}

		// Gate posts with lights just outside the four outer cardinal gates.
		BlockState post = themeStone(theme).defaultBlockState();
		BlockState light = themeLight(theme).defaultBlockState();
		double postRadius = outerRadius + 1.0D;
		double sideOffset = GamesConfig.MAZE_GATE_HALF_WIDTH + 1.0D;
		for (int gate = 0; gate < 4; gate++) {
			double angle = gate * Math.PI / 2.0D;
			double ux = Math.cos(angle);
			double uz = Math.sin(angle);
			double tx = -uz;
			double tz = ux;
			for (int side = -1; side <= 1; side += 2) {
				int px = (int) Math.round(ux * postRadius + tx * sideOffset * side);
				int pz = (int) Math.round(uz * postRadius + tz * sideOffset * side);
				for (int dy = 1; dy <= 3; dy++) {
					level.setBlock(floorCenter.offset(px, dy, pz), post, 2);
				}
				level.setBlock(floorCenter.offset(px, 4, pz), light, 2);
			}
		}
		// A small lantern pillar marks the middle of the maze.
		level.setBlock(floorCenter.offset(0, 1, 0), post, 2);
		level.setBlock(floorCenter.offset(0, 2, 0), post, 2);
		level.setBlock(floorCenter.offset(0, 3, 0), light, 2);
		return CornucopiaBuilder.placeCenterChests(level, floorCenter, random, settings);
	}

	// ======================================================================================
	// Bonfire camp: a large fire on a stone plinth, log benches and lantern posts
	// ======================================================================================

	/** Radius of the bench and lantern ring around the bonfire. */
	public static double bonfireBenchRadius(MatchSettings settings) {
		return Math.max(GamesConfig.BONFIRE_BENCH_RADIUS_MIN, settings.plazaRadius() - 1.0D);
	}

	private static List<BlockPos> buildBonfireCamp(ServerLevel level, BlockPos floorCenter, RandomSource random,
			MatchSettings settings, ArenaTheme theme) {
		BlockState stone = themeStone(theme).defaultBlockState();
		BlockState accent = themeAccent(theme).defaultBlockState();
		BlockState light = themeLight(theme).defaultBlockState();
		ArenaTheme.TreeType tree = theme.pickTree(random);
		Block bench = tree == null ? themeStone(theme) : tree.log();
		BlockState benchState = bench.defaultBlockState();
		BlockState campfire = (theme == ArenaTheme.SNOWY || theme == ArenaTheme.TAIGA)
				? Blocks.SOUL_CAMPFIRE.defaultBlockState() : Blocks.CAMPFIRE.defaultBlockState();
		double plinthRadius = GamesConfig.BONFIRE_PLINTH_RADIUS;
		int range = (int) Math.ceil(plinthRadius);
		for (int dx = -range; dx <= range; dx++) {
			for (int dz = -range; dz <= range; dz++) {
				double r = Math.sqrt((double) dx * dx + (double) dz * dz);
				if (r <= plinthRadius) {
					level.setBlock(floorCenter.offset(dx, 1, dz),
							r > plinthRadius - 0.9D ? accent : stone, 2);
				}
			}
		}
		// Five campfires form one big blaze on the plinth.
		int[][] fires = {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}};
		for (int[] fire : fires) {
			level.setBlock(floorCenter.offset(fire[0], 2, fire[1]), campfire, 2);
		}

		int benchCount = GamesConfig.BONFIRE_BENCH_COUNT;
		double benchRadius = bonfireBenchRadius(settings);
		for (int i = 0; i < benchCount; i++) {
			double angle = TWO_PI * (i + 0.5D) / benchCount;
			double ux = Math.cos(angle);
			double uz = Math.sin(angle);
			double tx = -uz;
			double tz = ux;
			for (int step = -1; step <= 1; step++) {
				int px = (int) Math.round(ux * benchRadius + tx * step);
				int pz = (int) Math.round(uz * benchRadius + tz * step);
				level.setBlock(floorCenter.offset(px, 1, pz), benchState, 2);
			}
		}

		// Four lantern posts at the cardinal directions, just behind the benches.
		double postRadius = benchRadius + 1.5D;
		for (int post = 0; post < 4; post++) {
			double angle = post * Math.PI / 2.0D;
			int px = (int) Math.round(Math.cos(angle) * postRadius);
			int pz = (int) Math.round(Math.sin(angle) * postRadius);
			for (int dy = 1; dy <= 3; dy++) {
				level.setBlock(floorCenter.offset(px, dy, pz), benchState, 2);
			}
			level.setBlock(floorCenter.offset(px, 4, pz), light, 2);
		}
		return CornucopiaBuilder.placeCenterChests(level, floorCenter, random, settings);
	}
}
