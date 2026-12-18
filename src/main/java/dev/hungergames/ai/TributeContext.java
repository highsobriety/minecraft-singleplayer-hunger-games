package dev.hungergames.ai;

import dev.hungergames.arena.ArenaCenterBuilder;
import dev.hungergames.arena.ArenaCenterStyle;
import dev.hungergames.config.GamesConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;

import java.util.List;

/**
 * Read-only snapshot of the running Games that the AI is allowed to see.
 *
 * <p>This is the place to expose future world information to the AI, for example
 * the current safe zone, active random events, or team/alliance data.</p>
 *
 * @param arenaCenter       block position of the center of the arena floor
 * @param chestPositions    all loot chest positions in this match (Cornucopia and structures)
 * @param arenaRadius       flat base radius of this match (Cornucopia and inner chests)
 * @param roamRadius        full playable radius including the natural land, used for movement
 * @param centerStyle       center style chosen when the arena was built, including the lake layout
 * @param activeCombatants  living NPC tributes (plus the living player in play mode) for late-game hunting
 */
public record TributeContext(BlockPos arenaCenter, List<BlockPos> chestPositions, int arenaRadius, int roamRadius,
		ArenaCenterStyle centerStyle, List<LivingEntity> activeCombatants) {
	public TributeContext {
		chestPositions = List.copyOf(chestPositions);
		roamRadius = Math.max(arenaRadius, roamRadius);
		centerStyle = centerStyle == null ? ArenaCenterStyle.CLASSIC : centerStyle;
		activeCombatants = activeCombatants == null ? List.of() : List.copyOf(activeCombatants);
	}

	/** Compatibility constructor for callers that do not know the combatant list. */
	public TributeContext(BlockPos arenaCenter, List<BlockPos> chestPositions, int arenaRadius, int roamRadius,
			ArenaCenterStyle centerStyle) {
		this(arenaCenter, chestPositions, arenaRadius, roamRadius, centerStyle, List.of());
	}

	/** Compatibility constructor for older callers that do not know the center style. */
	public TributeContext(BlockPos arenaCenter, List<BlockPos> chestPositions, int arenaRadius, int roamRadius) {
		this(arenaCenter, chestPositions, arenaRadius, roamRadius, ArenaCenterStyle.CLASSIC);
	}

	/** Compatibility constructor: derives the full roam radius from the flat base radius. */
	public TributeContext(BlockPos arenaCenter, List<BlockPos> chestPositions, int arenaRadius) {
		this(arenaCenter, chestPositions, arenaRadius, GamesConfig.roamRadiusFor(arenaRadius));
	}

	/** Compatibility constructor for callers that only know the center and chests. */
	public TributeContext(BlockPos arenaCenter, List<BlockPos> chestPositions) {
		this(arenaCenter, chestPositions, GamesConfig.ARENA_RADIUS);
	}

	public boolean isLakeCenter() {
		return centerStyle == ArenaCenterStyle.LAKE;
	}

	public double lakeIslandRadius() {
		return ArenaCenterBuilder.islandRadiusFor(arenaRadius);
	}

	public double lakeRadius() {
		return ArenaCenterBuilder.lakeRadiusFor(arenaRadius);
	}

	public double lakeSpokeOuterRadius() {
		return ArenaCenterBuilder.spokeOuterFor(arenaRadius);
	}
}
