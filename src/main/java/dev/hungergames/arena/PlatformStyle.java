package dev.hungergames.arena;

import dev.hungergames.config.GamesConfig;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Look of the starting platforms. Most matches use the classic stone brick style; sometimes
 * the arena picks one of the other styles instead.
 */
public enum PlatformStyle {
	CLASSIC("classic", Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, Blocks.SEA_LANTERN),
	SANDSTONE("sandstone", Blocks.SANDSTONE, Blocks.CUT_SANDSTONE, Blocks.GLOWSTONE),
	PRISMARINE("prismarine", Blocks.PRISMARINE_BRICKS, Blocks.DARK_PRISMARINE, Blocks.SEA_LANTERN),
	DEEPSLATE("deepslate", Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_TILES, Blocks.SHROOMLIGHT),
	NETHER("nether", Blocks.NETHER_BRICKS, Blocks.RED_NETHER_BRICKS, Blocks.GLOWSTONE),
	QUARTZ("quartz", Blocks.QUARTZ_BRICKS, Blocks.QUARTZ_BLOCK, Blocks.OCHRE_FROGLIGHT),
	END("end", Blocks.END_STONE_BRICKS, Blocks.PURPUR_BLOCK, Blocks.SEA_LANTERN),
	MOSSY("mossy", Blocks.MOSSY_STONE_BRICKS, Blocks.BRICKS, Blocks.GLOWSTONE);

	private final String id;
	private final Block baseBlock;
	private final Block cornerBlock;
	private final Block centerBlock;

	PlatformStyle(String id, Block baseBlock, Block cornerBlock, Block centerBlock) {
		this.id = id;
		this.baseBlock = baseBlock;
		this.cornerBlock = cornerBlock;
		this.centerBlock = centerBlock;
	}

	public String id() {
		return id;
	}

	public Block baseBlock() {
		return baseBlock;
	}

	public Block cornerBlock() {
		return cornerBlock;
	}

	public Block centerBlock() {
		return centerBlock;
	}

	/** Picks the classic style most of the time, and a random variant otherwise. */
	public static PlatformStyle pick(RandomSource random) {
		if (random.nextDouble() >= GamesConfig.PLATFORM_STYLE_VARIANT_CHANCE) {
			return CLASSIC;
		}
		PlatformStyle[] values = values();
		return values[1 + random.nextInt(values.length - 1)];
	}
}
