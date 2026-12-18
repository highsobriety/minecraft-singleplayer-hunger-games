package dev.hungergames.arena;

import dev.hungergames.config.GamesConfig;
import dev.hungergames.game.MatchSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

import org.jetbrains.annotations.Nullable;
import java.util.List;

/**
 * Builds the random center decoration of the flat arena: the classic Cornucopia, a lake arena
 * with a central island and twelve spokes, a flower meadow with a white sculpture, a glowing
 * stone circle, a circular hedge maze, a bonfire camp, a stepped stone amphitheater, an open
 * crystal geode, or a grove of giant glowing mushrooms.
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
	/** Half-angle of the crystal geode and mushroom grove entrance gaps. */
	private static final int NEW_STYLE_GATE_HALF_WIDTH = 2;
	/** Number of giant mushrooms in a mushroom grove. */
	private static final int MUSHROOM_GROVE_COUNT = 8;
	/** Precomputed unit vectors and angles for the lake spokes, so per-block checks need no trig. */
	private static final double[] SPOKE_COS = new double[GamesConfig.LAKE_SPOKE_COUNT];
	private static final double[] SPOKE_SIN = new double[GamesConfig.LAKE_SPOKE_COUNT];
	private static final double[] SPOKE_ANGLES = new double[GamesConfig.LAKE_SPOKE_COUNT];
	/** Precomputed half-width of the diagonal maze gates. */
	private static final double MAZE_DIAGONAL_GATE = GamesConfig.MAZE_GATE_HALF_WIDTH * Math.sqrt(2.0D);

	static {
		for (int i = 0; i < GamesConfig.LAKE_SPOKE_COUNT; i++) {
			SPOKE_ANGLES[i] = SPOKE_ANGLE_OFFSET + i * (TWO_PI / GamesConfig.LAKE_SPOKE_COUNT);
			SPOKE_COS[i] = Math.cos(SPOKE_ANGLES[i]);
			SPOKE_SIN[i] = Math.sin(SPOKE_ANGLES[i]);
		}
	}

	private ArenaCenterBuilder() {
	}

	/** Sets a block relative to a center column using a shared mutable cursor, to avoid allocations. */
	private static void setAt(ServerLevel level, BlockPos.MutableBlockPos cursor, int x, int y, int z, BlockState state) {
		cursor.set(x, y, z);
		level.setBlock(cursor, state, ArenaBuilder.ARENA_BLOCK_FLAGS);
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
		double dx = x - centerX;
		double dz = z - centerZ;
		int best = 0;
		double bestDot = -Double.MAX_VALUE;
		for (int i = 0; i < SPOKE_COS.length; i++) {
			// The spoke with the largest dot product is the nearest direction around the circle.
			double dot = dx * SPOKE_COS[i] + dz * SPOKE_SIN[i];
			if (dot > bestDot) {
				bestDot = dot;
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
		return SPOKE_ANGLES[Math.floorMod(index, SPOKE_ANGLES.length)];
	}

	/** True if the block offset (dx, dz) lies on one of the land spokes between the two radii. */
	public static boolean isOnSpoke(double dx, double dz, double innerRadius, double outerRadius) {
		double r2 = dx * dx + dz * dz;
		if (r2 <= innerRadius * innerRadius || r2 > outerRadius * outerRadius) {
			return false;
		}
		for (int i = 0; i < SPOKE_COS.length; i++) {
			double px = SPOKE_COS[i];
			double pz = SPOKE_SIN[i];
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
			case AMPHITHEATER -> buildAmphitheater(level, floorCenter, random, settings, theme);
			case CRYSTAL_GEODE -> buildCrystalGeode(level, floorCenter, random, settings, theme);
			case MUSHROOM_GROVE -> buildMushroomGrove(level, floorCenter, random, settings, theme);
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
		BlockState water = Blocks.WATER.defaultBlockState();
		BlockState spokeBlock = theme.plazaEdgeBlock().defaultBlockState();
		BlockState islandCenter = theme.plazaCenterBlock().defaultBlockState();
		BlockState islandEdge = theme.plazaEdgeBlock().defaultBlockState();
		BlockState beach = beachBlock(theme);
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
		double arenaSq = arenaRadius * arenaRadius;
		double lakeSq = lakeRadius * lakeRadius;
		double islandSq = islandRadius * islandRadius;
		double islandEdgeSq = (islandRadius - 1.5D) * (islandRadius - 1.5D);
		double shoreSq = (lakeRadius + GamesConfig.LAKE_BEACH_WIDTH) * (lakeRadius + GamesConfig.LAKE_BEACH_WIDTH);

		// Flowers and plants above the flat base were already cleared by ArenaBuilder.layGround.
		for (int dx = -(int) Math.ceil(arenaRadius); dx <= (int) Math.ceil(arenaRadius); dx++) {
			double dxSq = (double) dx * dx;
			if (dxSq > arenaSq) {
				continue;
			}
			// Trim each row to the circle edge instead of checking the square corners.
			int dzLimit = (int) Math.sqrt(arenaSq - dxSq);
			for (int dz = -dzLimit; dz <= dzLimit; dz++) {
				double rSq = dxSq + (double) dz * dz;
				int wx = cx + dx;
				int wz = cz + dz;
				if (rSq > lakeSq) {
					if (rSq <= shoreSq) {
						setAt(level, cursor, wx, floorY, wz, beach);
					}
					continue;
				}
				if (rSq <= islandSq) {
					// The island keeps the plaza look: themed stone center and a darker edge rim.
					setAt(level, cursor, wx, floorY, wz, rSq > islandEdgeSq ? islandEdge : islandCenter);
					continue;
				}
				if (isOnSpoke(dx, dz, islandRadius, spokeOuter)) {
					setAt(level, cursor, wx, floorY, wz, spokeBlock);
					continue;
				}
				cursor.set(wx, floorY, wz);
				level.setBlock(cursor, water, ArenaBuilder.ARENA_BLOCK_FLAGS);
				for (int depth = 1; depth < GamesConfig.LAKE_DEPTH; depth++) {
					cursor.setY(floorY - depth);
					level.setBlock(cursor, water, ArenaBuilder.ARENA_BLOCK_FLAGS);
				}
				cursor.set(wx, floorY - GamesConfig.LAKE_DEPTH, wz);
				level.setBlock(cursor, lakeBedBlock(theme, random), ArenaBuilder.ARENA_BLOCK_FLAGS);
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
		Block[] palette = flowerPalette(theme);
		BlockState[] paletteStates = new BlockState[palette.length];
		for (int i = 0; i < palette.length; i++) {
			paletteStates[i] = palette[i].defaultBlockState();
		}
		BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
		BlockState air = Blocks.AIR.defaultBlockState();
		BlockState shortGrass = Blocks.SHORT_GRASS.defaultBlockState();
		double sectorSize = TWO_PI / 12.0D;
		double innerSq = inner * inner;
		double outerSq = outer * outer;
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

		for (int dx = -(int) Math.ceil(outer); dx <= (int) Math.ceil(outer); dx++) {
			double dxSq = (double) dx * dx;
			if (dxSq > outerSq) {
				continue;
			}
			double outerRemaining = outerSq - dxSq;
			if (outerRemaining < 0.0D) {
				continue;
			}
			int dzMax = (int) Math.sqrt(outerRemaining);
			double innerRemaining = innerSq - dxSq;
			int dzMin = innerRemaining > 0.0D ? (int) Math.ceil(Math.sqrt(innerRemaining)) : 0;
			for (int dz = -dzMax; dz <= dzMax; dz++) {
				if (Math.abs(dz) < dzMin) {
					continue;
				}
				double rSq = dxSq + (double) dz * dz;
				if (rSq < innerSq || rSq > outerSq) {
					continue;
				}
				double r = Math.sqrt(rSq);
				int wx = cx + dx;
				int wz = cz + dz;
				setAt(level, cursor, wx, floorY, wz, grass);
				int plantY = floorY + 1;
				// A green ray every fourth sector, like paths between the flower beds.
				double angle = Math.atan2(dz, dx);
				int sector = Math.floorMod((int) Math.floor((angle + Math.PI) / sectorSize), 12);
				int band = (int) Math.floor((r - inner) / 3.0D);
				if (sector % 4 == 3 || band % 4 == 3) {
					setAt(level, cursor, wx, plantY, wz, (sector + band) % 2 == 0 ? shortGrass : air);
					continue;
				}
				if ((dx * 3 + dz * 5 + band * 7) % 11 == 0) {
					setAt(level, cursor, wx, plantY, wz, shortGrass);
					continue;
				}
				int colorIndex = Math.floorMod(sector + (band / 2) * 3, paletteStates.length);
				setAt(level, cursor, wx, plantY, wz, paletteStates[colorIndex]);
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
				level.setBlock(floorCenter.offset(dx, 1, dz), r > 3.0D ? quartz : smooth, ArenaBuilder.ARENA_BLOCK_FLAGS);
			}
		}
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				if (dx * dx + dz * dz <= 7) {
					level.setBlock(floorCenter.offset(dx, 2, dz), white, ArenaBuilder.ARENA_BLOCK_FLAGS);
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
								shard.oz() + shiftZ + oz), state, ArenaBuilder.ARENA_BLOCK_FLAGS);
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
			level.setBlock(pos, base, ArenaBuilder.ARENA_BLOCK_FLAGS);
			level.setBlock(pos.above(), middle, ArenaBuilder.ARENA_BLOCK_FLAGS);
			level.setBlock(pos.above(2), top, ArenaBuilder.ARENA_BLOCK_FLAGS);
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
					level.setBlock(floorCenter.offset(dx, 1, dz), r > daisRadius - 1.0D ? accent : stone, ArenaBuilder.ARENA_BLOCK_FLAGS);
					continue;
				}
				if (Math.abs(r - ringRadius) <= 1.8D) {
					// A worn stone path ring around the standing stones.
					level.setBlock(floorCenter.offset(dx, 0, dz),
							Math.floorMod(dx + dz, 2) == 0 ? accent : stone, ArenaBuilder.ARENA_BLOCK_FLAGS);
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
						level.setBlock(floorCenter.offset(bx + ox, dy, bz + oz), state, ArenaBuilder.ARENA_BLOCK_FLAGS);
					}
					if (lit) {
						level.setBlock(floorCenter.offset(bx + ox, height + 1, bz + oz), light, ArenaBuilder.ARENA_BLOCK_FLAGS);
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
					level.setBlock(floorCenter.offset(ox, dy, oz), state, ArenaBuilder.ARENA_BLOCK_FLAGS);
				}
			}
		}
		level.setBlock(floorCenter.offset(0, totalHeight + 1, 0), light, ArenaBuilder.ARENA_BLOCK_FLAGS);
		level.setBlock(floorCenter.offset(0, totalHeight + 2, 0), accent, ArenaBuilder.ARENA_BLOCK_FLAGS);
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
		if (Math.floorMod(ringIndex, 2) == 1) {
			return Math.abs(Math.abs(dx) - Math.abs(dz)) <= MAZE_DIAGONAL_GATE;
		}
		return Math.min(Math.abs(dx), Math.abs(dz)) <= GamesConfig.MAZE_GATE_HALF_WIDTH;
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
					level.setBlock(floorCenter.offset(dx, 1, dz), wallState, ArenaBuilder.ARENA_BLOCK_FLAGS);
					level.setBlock(floorCenter.offset(dx, 2, dz), wallState, ArenaBuilder.ARENA_BLOCK_FLAGS);
					if (capState != null) {
						level.setBlock(floorCenter.offset(dx, 3, dz), capState, ArenaBuilder.ARENA_BLOCK_FLAGS);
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
					level.setBlock(floorCenter.offset(px, dy, pz), post, ArenaBuilder.ARENA_BLOCK_FLAGS);
				}
				level.setBlock(floorCenter.offset(px, 4, pz), light, ArenaBuilder.ARENA_BLOCK_FLAGS);
			}
		}
		// A small lantern pillar marks the middle of the maze.
		level.setBlock(floorCenter.offset(0, 1, 0), post, ArenaBuilder.ARENA_BLOCK_FLAGS);
		level.setBlock(floorCenter.offset(0, 2, 0), post, ArenaBuilder.ARENA_BLOCK_FLAGS);
		level.setBlock(floorCenter.offset(0, 3, 0), light, ArenaBuilder.ARENA_BLOCK_FLAGS);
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
							r > plinthRadius - 0.9D ? accent : stone, ArenaBuilder.ARENA_BLOCK_FLAGS);
				}
			}
		}
		// Five campfires form one big blaze on the plinth.
		int[][] fires = {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}};
		for (int[] fire : fires) {
			level.setBlock(floorCenter.offset(fire[0], 2, fire[1]), campfire, ArenaBuilder.ARENA_BLOCK_FLAGS);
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
				level.setBlock(floorCenter.offset(px, 1, pz), benchState, ArenaBuilder.ARENA_BLOCK_FLAGS);
			}
		}

		// Four lantern posts at the cardinal directions, just behind the benches.
		double postRadius = benchRadius + 1.5D;
		for (int post = 0; post < 4; post++) {
			double angle = post * Math.PI / 2.0D;
			int px = (int) Math.round(Math.cos(angle) * postRadius);
			int pz = (int) Math.round(Math.sin(angle) * postRadius);
			for (int dy = 1; dy <= 3; dy++) {
				level.setBlock(floorCenter.offset(px, dy, pz), benchState, ArenaBuilder.ARENA_BLOCK_FLAGS);
			}
			level.setBlock(floorCenter.offset(px, 4, pz), light, ArenaBuilder.ARENA_BLOCK_FLAGS);
		}
		return CornucopiaBuilder.placeCenterChests(level, floorCenter, random, settings);
	}

	// ======================================================================================
	// Amphitheater: stepped stone seating, four gates and broken pillars
	// ======================================================================================

	/** Inner radius of the amphitheater seating, just outside the chest ring. */
	public static double amphitheaterInnerRadius(MatchSettings settings) {
		return Math.max(10.0D, settings.plazaRadius() + 0.5D);
	}

	/** Outer radius of the amphitheater seating, inside the platform and forest rings. */
	public static double amphitheaterOuterRadius(MatchSettings settings) {
		double inner = amphitheaterInnerRadius(settings);
		double limit = Math.min(settings.platformRingRadius() - 4.5D, settings.forestInnerRadius() - 2.5D);
		return Math.min(inner + 4.5D, Math.max(inner + 2.0D, limit));
	}

	/** True on the four cardinal gates through the amphitheater seating. */
	public static boolean isAmphitheaterGateOpen(int dx, int dz) {
		return Math.min(Math.abs(dx), Math.abs(dz)) <= NEW_STYLE_GATE_HALF_WIDTH;
	}

	private static List<BlockPos> buildAmphitheater(ServerLevel level, BlockPos floorCenter, RandomSource random,
			MatchSettings settings, ArenaTheme theme) {
		int cx = floorCenter.getX();
		int cz = floorCenter.getZ();
		int floorY = floorCenter.getY();
		double inner = amphitheaterInnerRadius(settings);
		double outer = amphitheaterOuterRadius(settings);
		double tierWidth = Math.max(1.0D, (outer - inner) / 3.0D);
		BlockState stone = themeStone(theme).defaultBlockState();
		BlockState accent = themeAccent(theme).defaultBlockState();
		BlockState light = themeLight(theme).defaultBlockState();
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
		double outerSq = outer * outer;
		double mosaicInnerSq = (inner - 2.0D) * (inner - 2.0D);
		double innerSq = inner * inner;

		for (int dx = -(int) Math.ceil(outer); dx <= (int) Math.ceil(outer); dx++) {
			double dxSq = (double) dx * dx;
			if (dxSq > outerSq) {
				continue;
			}
			int dzLimit = (int) Math.sqrt(outerSq - dxSq);
			for (int dz = -dzLimit; dz <= dzLimit; dz++) {
				double rSq = dxSq + (double) dz * dz;
				if (rSq > outerSq) {
					continue;
				}
				int wx = cx + dx;
				int wz = cz + dz;
				if (rSq >= mosaicInnerSq && rSq <= innerSq) {
					// A checkered stone walkway around the chest ring.
					setAt(level, cursor, wx, floorY, wz, ((dx + dz) & 1) == 0 ? accent : stone);
					continue;
				}
				if (rSq <= innerSq || isAmphitheaterGateOpen(dx, dz)) {
					continue;
				}
				double r = Math.sqrt(rSq);
				int tier = Math.min(2, (int) ((r - inner) / tierWidth));
				int height = 1 + tier;
				for (int dy = 1; dy <= height; dy++) {
					setAt(level, cursor, wx, floorY + dy, wz, dy == height ? accent : stone);
				}
			}
		}

		// Eight weathered pillars around the rim, with a light on the taller ones.
		double pillarRadius = outer + 0.9D;
		for (int i = 0; i < 8; i++) {
			double angle = TWO_PI * (i + 0.5D) / 8.0D;
			int px = (int) Math.round(Math.cos(angle) * pillarRadius);
			int pz = (int) Math.round(Math.sin(angle) * pillarRadius);
			int height = 3 + (i * 3 + random.nextInt(2)) % 3;
			for (int dy = 1; dy <= height; dy++) {
				setAt(level, cursor, cx + px, floorY + dy, cz + pz, dy == height ? accent : stone);
			}
			if (i % 2 == 0) {
				setAt(level, cursor, cx + px, floorY + height + 1, cz + pz, light);
			}
		}
		return CornucopiaBuilder.placeCenterChests(level, floorCenter, random, settings);
	}

	// ======================================================================================
	// Crystal geode: open amethyst shell, crystal spires and a crystal floor rim
	// ======================================================================================

	/** Inner radius of the crystal geode shell, just outside the chest ring. */
	public static double crystalGeodeInnerRadius(MatchSettings settings) {
		return Math.max(10.5D, settings.plazaRadius() + 0.5D);
	}

	/** Outer radius of the crystal geode shell, inside the platform and forest rings. */
	public static double crystalGeodeOuterRadius(MatchSettings settings) {
		double inner = crystalGeodeInnerRadius(settings);
		double limit = Math.min(settings.platformRingRadius() - 4.5D, settings.forestInnerRadius() - 2.5D);
		return Math.min(inner + 3.0D, Math.max(inner + 1.5D, limit));
	}

	/** True on the four cardinal entrances to the crystal geode. */
	public static boolean isCrystalGeodeGateOpen(int dx, int dz) {
		return Math.min(Math.abs(dx), Math.abs(dz)) <= NEW_STYLE_GATE_HALF_WIDTH;
	}

	private static List<BlockPos> buildCrystalGeode(ServerLevel level, BlockPos floorCenter, RandomSource random,
			MatchSettings settings, ArenaTheme theme) {
		int cx = floorCenter.getX();
		int cz = floorCenter.getZ();
		int floorY = floorCenter.getY();
		double inner = crystalGeodeInnerRadius(settings);
		double outer = crystalGeodeOuterRadius(settings);
		BlockState amethyst = Blocks.AMETHYST_BLOCK.defaultBlockState();
		BlockState budding = Blocks.BUDDING_AMETHYST.defaultBlockState();
		BlockState calcite = Blocks.CALCITE.defaultBlockState();
		BlockState basalt = Blocks.SMOOTH_BASALT.defaultBlockState();
		BlockState clusterUp = Blocks.AMETHYST_CLUSTER.defaultBlockState()
				.setValue(AmethystClusterBlock.FACING, Direction.UP);
		BlockState largeBudUp = Blocks.LARGE_AMETHYST_BUD.defaultBlockState()
				.setValue(AmethystClusterBlock.FACING, Direction.UP);
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
		double outerSq = outer * outer;
		double innerSq = inner * inner;
		double rimInnerSq = (inner - 1.8D) * (inner - 1.8D);
		double shellInnerEdgeSq = (outer - 1.0D) * (outer - 1.0D);

		for (int dx = -(int) Math.ceil(outer); dx <= (int) Math.ceil(outer); dx++) {
			double dxSq = (double) dx * dx;
			if (dxSq > outerSq) {
				continue;
			}
			int dzLimit = (int) Math.sqrt(outerSq - dxSq);
			for (int dz = -dzLimit; dz <= dzLimit; dz++) {
				double rSq = dxSq + (double) dz * dz;
				if (rSq > outerSq) {
					continue;
				}
				int wx = cx + dx;
				int wz = cz + dz;
				if (rSq >= rimInnerSq && rSq <= innerSq) {
					// A calcite and amethyst mosaic rim around the open center.
					setAt(level, cursor, wx, floorY, wz, ((dx + dz) & 1) == 0 ? calcite : amethyst);
					continue;
				}
				if (rSq <= innerSq || isCrystalGeodeGateOpen(dx, dz)) {
					continue;
				}
				boolean outerShell = rSq > shellInnerEdgeSq;
				int height = 2 + (Math.floorMod(dx * 7 + dz * 11, 5) == 0 ? 1 : 0);
				for (int dy = 1; dy <= height; dy++) {
					BlockState state;
					if (outerShell) {
						state = ((dx + dz) & 1) == 0 ? basalt : calcite;
					} else if (Math.floorMod(dx * 5 + dz * 3, 11) == 0) {
						state = budding;
					} else {
						state = amethyst;
					}
					setAt(level, cursor, wx, floorY + dy, wz, state);
				}
			}
		}

		// Eight jagged crystal spires rising from the shell.
		double spireRadius = inner + (outer - inner) * 0.55D;
		for (int i = 0; i < 8; i++) {
			double angle = TWO_PI * (i + 0.5D) / 8.0D;
			int bx = (int) Math.round(Math.cos(angle) * spireRadius);
			int bz = (int) Math.round(Math.sin(angle) * spireRadius);
			int height = 4 + (i * 3 + random.nextInt(2)) % 3;
			for (int ox = 0; ox <= 1; ox++) {
				for (int oz = 0; oz <= 1; oz++) {
					for (int dy = 1; dy <= height; dy++) {
						setAt(level, cursor, cx + bx + ox, floorY + dy, cz + bz + oz,
								dy == 1 ? calcite : amethyst);
					}
				}
			}
			setAt(level, cursor, cx + bx, floorY + height + 1, cz + bz,
					i % 2 == 0 ? clusterUp : largeBudUp);
		}

		// A few crystal clusters on the floor rim, clear of the chest ring.
		double clusterRadius = Math.max(inner - 1.6D, 9.5D);
		for (int i = 0; i < 8; i++) {
			double angle = TWO_PI * i / 8.0D + Math.PI / 8.0D;
			int px = cx + (int) Math.round(Math.cos(angle) * clusterRadius);
			int pz = cz + (int) Math.round(Math.sin(angle) * clusterRadius);
			cursor.set(px, floorY + 1, pz);
			if (level.getBlockState(cursor).isAir()) {
				level.setBlock(cursor, i % 2 == 0 ? clusterUp : largeBudUp, ArenaBuilder.ARENA_BLOCK_FLAGS);
			}
		}
		return CornucopiaBuilder.placeCenterChests(level, floorCenter, random, settings);
	}

	// ======================================================================================
	// Mushroom grove: giant glowing mushrooms and a mossy floor ring
	// ======================================================================================

	/** Number of giant mushrooms in a grove. */
	public static int mushroomGroveCount() {
		return MUSHROOM_GROVE_COUNT;
	}

	/** Radius of the ring of giant mushrooms, clear of the chest ring and platform ring. */
	public static double mushroomGroveRadius(MatchSettings settings) {
		double desired = Math.max(11.5D, settings.plazaRadius() + 1.0D);
		double limit = Math.min(settings.platformRingRadius() - 4.5D, settings.forestInnerRadius() - 3.5D);
		return Math.max(10.5D, Math.min(desired, limit));
	}

	private static List<BlockPos> buildMushroomGrove(ServerLevel level, BlockPos floorCenter, RandomSource random,
			MatchSettings settings, ArenaTheme theme) {
		int cx = floorCenter.getX();
		int cz = floorCenter.getZ();
		int floorY = floorCenter.getY();
		double radius = mushroomGroveRadius(settings);
		BlockState moss = Blocks.MOSS_BLOCK.defaultBlockState();
		BlockState shroomlight = Blocks.SHROOMLIGHT.defaultBlockState();
		BlockState stem = Blocks.MUSHROOM_STEM.defaultBlockState();
		BlockState redCap = Blocks.RED_MUSHROOM_BLOCK.defaultBlockState();
		BlockState brownCap = Blocks.BROWN_MUSHROOM_BLOCK.defaultBlockState();
		BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

		// A mossy floor ring with a few glowing spots, outside the chest ring.
		double innerSq = (radius - 1.6D) * (radius - 1.6D);
		double outerSq = radius * radius;
		for (int dx = -(int) Math.ceil(radius); dx <= (int) Math.ceil(radius); dx++) {
			double dxSq = (double) dx * dx;
			if (dxSq > outerSq) {
				continue;
			}
			int dzLimit = (int) Math.sqrt(outerSq - dxSq);
			for (int dz = -dzLimit; dz <= dzLimit; dz++) {
				double rSq = dxSq + (double) dz * dz;
				if (rSq < innerSq || rSq > outerSq) {
					continue;
				}
				BlockState state = Math.floorMod(dx * 5 + dz * 7, 13) == 0 ? shroomlight : moss;
				setAt(level, cursor, cx + dx, floorY, cz + dz, state);
			}
		}

		// A ring of tall glowing mushrooms, alternating red and brown caps.
		double angleOffset = random.nextDouble() * TWO_PI;
		int capY;
		for (int i = 0; i < MUSHROOM_GROVE_COUNT; i++) {
			double angle = angleOffset + TWO_PI * i / MUSHROOM_GROVE_COUNT;
			int bx = cx + (int) Math.round(Math.cos(angle) * radius);
			int bz = cz + (int) Math.round(Math.sin(angle) * radius);
			int height = 5 + random.nextInt(3);
			for (int dy = 1; dy <= height; dy++) {
				setAt(level, cursor, bx, floorY + dy, bz, stem);
			}
			BlockState cap = i % 2 == 0 ? redCap : brownCap;
			capY = floorY + height + 1;
			// Wide underside with a glowing plus in the middle.
			for (int ox = -2; ox <= 2; ox++) {
				for (int oz = -2; oz <= 2; oz++) {
					if (Math.abs(ox) == 2 && Math.abs(oz) == 2) {
						continue;
					}
					BlockState state = Math.abs(ox) + Math.abs(oz) <= 1 ? shroomlight : cap;
					setAt(level, cursor, bx + ox, capY, bz + oz, state);
				}
			}
			// Smaller top layer and a single cap block at the peak.
			for (int ox = -1; ox <= 1; ox++) {
				for (int oz = -1; oz <= 1; oz++) {
					setAt(level, cursor, bx + ox, capY + 1, bz + oz, cap);
				}
			}
			setAt(level, cursor, bx, capY + 2, bz, cap);
		}

		// Small mushrooms and moss patches scattered around the ring.
		for (int attempt = 0; attempt < 36; attempt++) {
			double angle = random.nextDouble() * TWO_PI;
			double r = Math.max(10.0D, radius - 2.5D + random.nextDouble() * 5.5D);
			int px = cx + (int) Math.round(Math.cos(angle) * r);
			int pz = cz + (int) Math.round(Math.sin(angle) * r);
			cursor.set(px, floorY + 1, pz);
			if (!level.getBlockState(cursor).isAir()) {
				continue;
			}
			cursor.set(px, floorY, pz);
			if (!level.getBlockState(cursor).isSolid()) {
				continue;
			}
			BlockState plant = random.nextBoolean() ? Blocks.RED_MUSHROOM.defaultBlockState()
					: Blocks.BROWN_MUSHROOM.defaultBlockState();
			cursor.set(px, floorY + 1, pz);
			level.setBlock(cursor, plant, ArenaBuilder.ARENA_BLOCK_FLAGS);
		}
		return CornucopiaBuilder.placeCenterChests(level, floorCenter, random, settings);
	}
}
