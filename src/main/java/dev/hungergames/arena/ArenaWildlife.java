package dev.hungergames.arena;

import dev.hungergames.config.GamesConfig;
import dev.hungergames.game.MatchSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Adds a few passive animals in the natural ring between the flat base area and the dome.
 * Biome-themed: rabbits and foxes in snow, camels in the desert, cows and horses in the
 * savanna, parrots in the jungle, and so on. Animals already living there are left alone.
 */
public final class ArenaWildlife {
	private ArenaWildlife() {
	}

	public static EntityType<?>[] typesFor(ArenaTheme theme) {
		return switch (theme) {
			case TEMPERATE -> new EntityType<?>[]{
					EntityType.COW, EntityType.SHEEP, EntityType.PIG, EntityType.CHICKEN, EntityType.RABBIT};
			case SNOWY -> new EntityType<?>[]{
					EntityType.RABBIT, EntityType.RABBIT, EntityType.FOX, EntityType.WOLF, EntityType.SHEEP};
			case DESERT -> new EntityType<?>[]{
					EntityType.RABBIT, EntityType.CAMEL, EntityType.RABBIT};
			case BADLANDS -> new EntityType<?>[]{
					EntityType.RABBIT, EntityType.CAMEL};
			case SAVANNA -> new EntityType<?>[]{
					EntityType.COW, EntityType.SHEEP, EntityType.HORSE, EntityType.CHICKEN};
			case TAIGA -> new EntityType<?>[]{
					EntityType.RABBIT, EntityType.FOX, EntityType.WOLF, EntityType.SHEEP};
			case JUNGLE -> new EntityType<?>[]{
					EntityType.PARROT, EntityType.CHICKEN, EntityType.COW};
		};
	}

	public static void spawn(ServerLevel level, BlockPos floorCenter, RandomSource random,
			MatchSettings settings, ArenaTheme theme) {
		EntityType<?>[] types = typesFor(theme);
		int target = Mth.clamp((int) Math.round(GamesConfig.WILDLIFE_MAX_COUNT
				* settings.scale() * settings.scale()), 3, GamesConfig.WILDLIFE_MAX_CAP);
		double minRadius = settings.arenaRadius() + 4.0D;
		double maxRadius = settings.domeRadius() - 5.0D;
		if (maxRadius <= minRadius) {
			return;
		}
		double domeRadius = settings.domeRadius();
		int floorY = floorCenter.getY();
		double domeHeight = ArenaDome.domeHeight(level, floorY, domeRadius);
		int domeDepth = ArenaDome.domeDepth(level, floorY);
		int spawned = 0;
		int attempts = Math.max(GamesConfig.WILDLIFE_SPAWN_ATTEMPTS, target * GamesConfig.WILDLIFE_ATTEMPTS_PER_ANIMAL);

		for (int attempt = 0; attempt < attempts && spawned < target; attempt++) {
			double angle = random.nextDouble() * Math.PI * 2.0D;
			double r = Mth.nextDouble(random, minRadius, maxRadius);
			int x = floorCenter.getX() + (int) Math.round(Math.cos(angle) * r);
			int z = floorCenter.getZ() + (int) Math.round(Math.sin(angle) * r);
			int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
			if (y <= level.getMinBuildHeight() + 1 || y >= level.getMaxBuildHeight() - 2) {
				continue;
			}
			BlockPos spawnPos = new BlockPos(x, y, z);
			if (!level.getBlockState(spawnPos).isAir() || !level.getBlockState(spawnPos.below()).isSolid()) {
				continue;
			}
			int dx = x - floorCenter.getX();
			int dy = y - floorY;
			int dz = z - floorCenter.getZ();
			if (!ArenaDome.isInside(dx, dy, dz, domeRadius, domeHeight, domeDepth)) {
				continue;
			}
			EntityType<?> type = types[random.nextInt(types.length)];
			Entity entity = type.create(level);
			if (entity == null) {
				continue;
			}
			entity.moveTo(x + 0.5D, y, z + 0.5D, random.nextFloat() * 360.0F, 0.0F);
			if (entity instanceof Mob mob) {
				mob.setPersistenceRequired();
			}
			if (level.addFreshEntity(entity)) {
				spawned++;
			} else {
				entity.discard();
			}
		}
	}
}
