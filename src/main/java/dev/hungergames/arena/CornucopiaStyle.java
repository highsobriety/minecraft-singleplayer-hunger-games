package dev.hungergames.arena;

import dev.hungergames.config.GamesConfig;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Palette of the Cornucopia horn. Most matches use the classic gold look; sometimes the
 * arena picks another colour style instead.
 */
public enum CornucopiaStyle {
	CLASSIC_GOLD("classic_gold", Blocks.GOLD_BLOCK,
			new Block[]{Blocks.GOLD_BLOCK, Blocks.YELLOW_TERRACOTTA, Blocks.HONEYCOMB_BLOCK, Blocks.RAW_GOLD_BLOCK}),
	EMERALD("emerald", Blocks.EMERALD_BLOCK,
			new Block[]{Blocks.EMERALD_BLOCK, Blocks.QUARTZ_BLOCK, Blocks.PRISMARINE_BRICKS, Blocks.DARK_PRISMARINE}),
	FROST("frost", Blocks.DIAMOND_BLOCK,
			new Block[]{Blocks.DIAMOND_BLOCK, Blocks.QUARTZ_BLOCK, Blocks.PACKED_ICE, Blocks.PRISMARINE_BRICKS}),
	AMETHYST("amethyst", Blocks.PURPUR_BLOCK,
			new Block[]{Blocks.AMETHYST_BLOCK, Blocks.PURPUR_BLOCK, Blocks.QUARTZ_BLOCK, Blocks.DARK_PRISMARINE}),
	IRON("iron", Blocks.IRON_BLOCK,
			new Block[]{Blocks.IRON_BLOCK, Blocks.QUARTZ_BLOCK, Blocks.STONE_BRICKS, Blocks.POLISHED_ANDESITE}),
	OCEAN("ocean", Blocks.PRISMARINE,
			new Block[]{Blocks.PRISMARINE, Blocks.DARK_PRISMARINE, Blocks.PRISMARINE_BRICKS, Blocks.SEA_LANTERN}),
	NETHER("nether", Blocks.NETHER_BRICKS,
			new Block[]{Blocks.NETHER_BRICKS, Blocks.RED_NETHER_BRICKS, Blocks.GLOWSTONE, Blocks.BLACKSTONE});

	private final String id;
	private final Block frameBlock;
	private final Block[] bands;

	CornucopiaStyle(String id, Block frameBlock, Block[] bands) {
		this.id = id;
		this.frameBlock = frameBlock;
		this.bands = bands;
	}

	public String id() {
		return id;
	}

	/** Block for the thick rim and closed tip of the horn. */
	public Block frameBlock() {
		return frameBlock;
	}

	/** One of the four repeating band blocks, chosen by {@code index % 4}. */
	public Block band(int index) {
		return bands[Math.floorMod(index, bands.length)];
	}

	public Block[] bands() {
		return bands;
	}

	/** Picks the classic gold style most of the time, and a random variant otherwise. */
	public static CornucopiaStyle pick(RandomSource random) {
		if (random.nextDouble() >= GamesConfig.CORNUCOPIA_STYLE_VARIANT_CHANCE) {
			return CLASSIC_GOLD;
		}
		CornucopiaStyle[] values = values();
		return values[1 + random.nextInt(values.length - 1)];
	}
}
