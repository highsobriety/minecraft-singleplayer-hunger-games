package dev.hungergames.arena;

import dev.hungergames.config.GamesConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Terrain look of the arena, chosen from the biome the player stands in when the games start.
 *
 * <p>A snow or frozen biome gives a snow arena with spruce trees. A desert or badlands biome
 * gives sand or red sand. Savanna, taiga and jungle biomes get their own ground cover and trees.
 * Every other biome uses the temperate grass arena.</p>
 */
public enum ArenaTheme {
	TEMPERATE("temperate", Blocks.GRASS_BLOCK, Blocks.DIRT,
			Blocks.POLISHED_ANDESITE, Blocks.STONE_BRICKS, null, 0.0F, 0.08F,
			new Block[]{Blocks.SHORT_GRASS, Blocks.SHORT_GRASS, Blocks.POPPY, Blocks.DANDELION,
					Blocks.CORNFLOWER, Blocks.OXEYE_DAISY, Blocks.AZURE_BLUET},
			new TreeType[]{
					new TreeType(Blocks.OAK_LOG, Blocks.OAK_LEAVES, 65),
					new TreeType(Blocks.BIRCH_LOG, Blocks.BIRCH_LEAVES, 35)
			}),
	SNOWY("snowy", Blocks.SNOW_BLOCK, Blocks.DIRT,
			Blocks.QUARTZ_BLOCK, Blocks.STONE_BRICKS, Blocks.PACKED_ICE, 0.05F, 0.10F,
			new Block[]{Blocks.SNOW, Blocks.SNOW, Blocks.FERN},
			new TreeType[]{
					new TreeType(Blocks.SPRUCE_LOG, Blocks.SPRUCE_LEAVES, 100)
			}),
	DESERT("desert", Blocks.SAND, Blocks.SANDSTONE,
			Blocks.SMOOTH_SANDSTONE, Blocks.SANDSTONE, null, 0.0F, 0.03F,
			new Block[]{Blocks.DEAD_BUSH},
			new TreeType[0]),
	BADLANDS("badlands", Blocks.RED_SAND, Blocks.TERRACOTTA,
			Blocks.TERRACOTTA, Blocks.RED_SANDSTONE, Blocks.ORANGE_TERRACOTTA, 0.12F, 0.03F,
			new Block[]{Blocks.DEAD_BUSH},
			new TreeType[0]),
	SAVANNA("savanna", Blocks.GRASS_BLOCK, Blocks.DIRT,
			Blocks.POLISHED_ANDESITE, Blocks.STONE_BRICKS, Blocks.COARSE_DIRT, 0.18F, 0.10F,
			new Block[]{Blocks.SHORT_GRASS, Blocks.SHORT_GRASS, Blocks.DANDELION},
			new TreeType[]{
					new TreeType(Blocks.ACACIA_LOG, Blocks.ACACIA_LEAVES, 100)
			}),
	TAIGA("taiga", Blocks.GRASS_BLOCK, Blocks.DIRT,
			Blocks.POLISHED_ANDESITE, Blocks.MOSSY_STONE_BRICKS, Blocks.PODZOL, 0.25F, 0.10F,
			new Block[]{Blocks.FERN, Blocks.FERN, Blocks.SHORT_GRASS},
			new TreeType[]{
					new TreeType(Blocks.SPRUCE_LOG, Blocks.SPRUCE_LEAVES, 100)
			}),
	JUNGLE("jungle", Blocks.GRASS_BLOCK, Blocks.DIRT,
			Blocks.MOSSY_STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.PODZOL, 0.10F, 0.12F,
			new Block[]{Blocks.FERN, Blocks.FERN, Blocks.SHORT_GRASS},
			new TreeType[]{
					new TreeType(Blocks.JUNGLE_LOG, Blocks.JUNGLE_LEAVES, 100)
			});

	/** One tree type that can grow in this theme. Higher weight means more common. */
	public record TreeType(Block log, Block leaves, int weight) {
	}

	private final String id;
	private final Block groundBlock;
	private final Block fillerBlock;
	private final Block plazaCenterBlock;
	private final Block plazaEdgeBlock;
	private final Block patchBlock;
	private final float patchChance;
	private final float coverChance;
	private final Block[] coverBlocks;
	private final TreeType[] trees;

	ArenaTheme(String id, Block groundBlock, Block fillerBlock, Block plazaCenterBlock, Block plazaEdgeBlock,
			Block patchBlock, float patchChance, float coverChance, Block[] coverBlocks, TreeType[] trees) {
		this.id = id;
		this.groundBlock = groundBlock;
		this.fillerBlock = fillerBlock;
		this.plazaCenterBlock = plazaCenterBlock;
		this.plazaEdgeBlock = plazaEdgeBlock;
		this.patchBlock = patchBlock;
		this.patchChance = patchChance;
		this.coverChance = coverChance;
		this.coverBlocks = coverBlocks;
		this.trees = trees;
	}

	public String id() {
		return id;
	}

	public Block groundBlock() {
		return groundBlock;
	}

	public Block fillerBlock() {
		return fillerBlock;
	}

	public Block plazaCenterBlock() {
		return plazaCenterBlock;
	}

	public Block plazaEdgeBlock() {
		return plazaEdgeBlock;
	}

	public Block patchBlock() {
		return patchBlock;
	}

	public float patchChance() {
		return patchChance;
	}

	public float coverChance() {
		return coverChance;
	}

	public Block[] coverBlocks() {
		return coverBlocks;
	}

	public TreeType[] trees() {
		return trees;
	}

	/** True if this block state is natural ground for this theme (the top block or its patch block). */
	public boolean isGround(BlockState state) {
		return state.is(groundBlock) || (patchBlock != null && state.is(patchBlock));
	}

	/** Picks a tree type using the theme weights. */
	public TreeType pickTree(RandomSource random) {
		if (trees.length == 0) {
			return null;
		}
		int total = 0;
		for (TreeType tree : trees) {
			total += Math.max(0, tree.weight());
		}
		if (total <= 0) {
			return trees[0];
		}
		int pick = random.nextInt(total);
		for (TreeType tree : trees) {
			pick -= Math.max(0, tree.weight());
			if (pick < 0) {
				return tree;
			}
		}
		return trees[0];
	}

	/** Picks a theme from a biome path such as {@code snowy_plains} or {@code desert}. */
	public static ArenaTheme fromBiomePath(String path) {
		if (path == null || path.isEmpty()) {
			return TEMPERATE;
		}
		String name = path.toLowerCase();
		if (name.contains("snow") || name.contains("frozen") || name.contains("ice")
				|| name.contains("grove") || name.contains("jagged_peaks")) {
			return SNOWY;
		}
		if (name.contains("badlands") || name.contains("mesa")) {
			return BADLANDS;
		}
		if (name.contains("desert")) {
			return DESERT;
		}
		if (name.contains("savanna")) {
			return SAVANNA;
		}
		if (name.contains("taiga")) {
			return TAIGA;
		}
		if (name.contains("jungle")) {
			return JUNGLE;
		}
		return TEMPERATE;
	}

	/** Reads the biome at {@code pos} and returns the matching theme. */
	public static ArenaTheme forLevel(ServerLevel level, BlockPos pos) {
		if (!GamesConfig.ARENA_BIOME_THEME_ENABLED) {
			return TEMPERATE;
		}
		Holder<Biome> biome = level.getBiome(pos);
		String path = biome.unwrapKey()
				.map(key -> key.location().getPath())
				.orElse("");
		return fromBiomePath(path);
	}
}
