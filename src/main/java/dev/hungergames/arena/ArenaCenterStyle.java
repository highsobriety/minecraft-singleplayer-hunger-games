package dev.hungergames.arena;

import dev.hungergames.config.GamesConfig;
import net.minecraft.util.RandomSource;

/**
 * Random look of the flat center of the arena, chosen for each match.
 *
 * <p>{@link #CLASSIC} is the familiar themed flat base with the Cornucopia and its ring of
 * chests. {@link #LAKE} turns the flat base into a round lake with a central Cornucopia
 * island, twelve land spokes and starting platforms on pillars in the water. {@link #SCULPTURE}
 * replaces the Cornucopia with a white crystal sculpture on a flower meadow. {@link #STONE_CIRCLE}
 * builds a ring of standing stones around a glowing monolith. {@link #HEDGE_MAZE} wraps the
 * center in three circular hedge or wall rings with four gates. {@link #BONFIRE} builds a large
 * bonfire camp with log benches and lantern posts. {@link #AMPHITHEATER} builds stepped stone
 * seating around the center with broken pillars and lights. {@link #CRYSTAL_GEODE} builds an
 * open amethyst geode shell with crystal spires. {@link #MUSHROOM_GROVE} builds a ring of giant
 * glowing mushrooms around the center. The builder blends each style with the biome theme
 * (beach and lake bed, flowers, stone, wood, leaves, snow and sand).</p>
 */
public enum ArenaCenterStyle {
	CLASSIC("classic", GamesConfig.CENTER_STYLE_CLASSIC_WEIGHT),
	LAKE("lake", GamesConfig.CENTER_STYLE_LAKE_WEIGHT),
	SCULPTURE("sculpture", GamesConfig.CENTER_STYLE_SCULPTURE_WEIGHT),
	STONE_CIRCLE("stone_circle", GamesConfig.CENTER_STYLE_STONE_CIRCLE_WEIGHT),
	HEDGE_MAZE("hedge_maze", GamesConfig.CENTER_STYLE_HEDGE_MAZE_WEIGHT),
	BONFIRE("bonfire", GamesConfig.CENTER_STYLE_BONFIRE_WEIGHT),
	AMPHITHEATER("amphitheater", GamesConfig.CENTER_STYLE_AMPHITHEATER_WEIGHT),
	CRYSTAL_GEODE("crystal_geode", GamesConfig.CENTER_STYLE_CRYSTAL_GEODE_WEIGHT),
	MUSHROOM_GROVE("mushroom_grove", GamesConfig.CENTER_STYLE_MUSHROOM_GROVE_WEIGHT);

	private final String id;
	private final int weight;

	ArenaCenterStyle(String id, int weight) {
		this.id = id;
		this.weight = weight;
	}

	public String id() {
		return id;
	}

	public int weight() {
		return weight;
	}

	/** Picks a style using the configured weights. Falls back to CLASSIC if all weights are 0. */
	public static ArenaCenterStyle pick(RandomSource random) {
		int total = 0;
		for (ArenaCenterStyle style : values()) {
			total += Math.max(0, style.weight);
		}
		if (total <= 0) {
			return CLASSIC;
		}
		int roll = random.nextInt(total);
		for (ArenaCenterStyle style : values()) {
			roll -= Math.max(0, style.weight);
			if (roll < 0) {
				return style;
			}
		}
		return CLASSIC;
	}

	public static ArenaCenterStyle byId(String id) {
		for (ArenaCenterStyle style : values()) {
			if (style.id.equals(id)) {
				return style;
			}
		}
		return CLASSIC;
	}
}
