package dev.hungergames.game;

import dev.hungergames.ai.TributeAlliances;
import dev.hungergames.ai.TributeChatter;
import dev.hungergames.ai.TributeDuels;
import dev.hungergames.ai.TributeFlees;
import dev.hungergames.ai.TributeHealing;
import dev.hungergames.ai.TributeHooks;
import dev.hungergames.ai.TributeTerritories;
import dev.hungergames.config.GamesConfig;
import dev.hungergames.entity.TributeEntity;
import dev.hungergames.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Small match reactions that do not belong in a brain or the match manager:
 * a cannon boom when a tribute dies, and occasional tribute chat lines.
 * Registered on the public {@link TributeHooks} bus during mod init.
 */
public final class TributeFeedback {
	private static boolean registered;

	private TributeFeedback() {
	}

	public static void register() {
		if (registered) {
			return;
		}
		registered = true;
		TributeHooks.register(new TributeHooks.Listener() {
			@Override
			public void onGamesStarted(MinecraftServer server, BlockPos center) {
				// Singleplayer can reload worlds in the same game session; start clean each match.
				TributeAlliances.clear();
				TributeDuels.clear();
				TributeFlees.clear();
				TributeHealing.clear();
				TributeTerritories.clear();
				TributeChatter.reset();
			}

			@Override
			public void onTributeDied(TributeEntity tribute, DamageSource source) {
				TributeAlliances.remove(tribute);
				TributeDuels.remove(tribute);
				TributeFlees.remove(tribute);
				TributeHealing.cancel(tribute);
				TributeTerritories.remove(tribute);
				if (tribute.level() instanceof ServerLevel level) {
					playDeathCannon(level, tribute.position());
				}
				TributeChatter.death(tribute);
			}

			@Override
			public void onTributeAttack(TributeEntity attacker, LivingEntity victim, float damage) {
				if (victim instanceof TributeEntity tribute) {
					TributeChatter.hurt(tribute);
				}
			}

			@Override
			public void onTributeLooted(TributeEntity tribute, BlockPos chestPos, ItemStack taken) {
				if (GamesConfig.isMeleeWeapon(taken) || taken.getItem() instanceof BowItem
						|| taken.is(ModItems.THROWING_KNIFE)) {
					TributeChatter.foundWeapon(tribute, taken);
				}
			}

			@Override
			public void onGamesEnded(MinecraftServer server, boolean playerWon) {
				TributeAlliances.clear();
				TributeDuels.clear();
				TributeFlees.clear();
				TributeHealing.clear();
				TributeTerritories.clear();
				TributeChatter.reset();
			}
		});
	}

	/**
	 * Gives every player in the level the same sky cannon boom. The sound is placed at a fixed
	 * distance above and toward the death, so a far death is still heard clearly and a close
	 * death is not painfully loud.
	 */
	static void playDeathCannon(ServerLevel level, Vec3 deathPos) {
		for (ServerPlayer player : level.players()) {
			if (player.connection == null) {
				continue;
			}
			Vec3 listenerEye = new Vec3(player.getX(), player.getEyeY(), player.getZ());
			Vec3 soundPos = skyCannonPosition(listenerEye, deathPos);
			player.connection.send(new ClientboundSoundPacket(SoundEvents.GENERIC_EXPLODE,
					SoundSource.NEUTRAL, soundPos.x, soundPos.y, soundPos.z,
					GamesConfig.CANON_SOUND_VOLUME, GamesConfig.CANON_SOUND_PITCH,
					player.getRandom().nextLong()));
		}
	}

	/** Position of the sky cannon for a listener: fixed horizontal distance toward the death, high above. */
	public static Vec3 skyCannonPosition(Vec3 listenerEye, Vec3 deathPos) {
		double dx = deathPos.x - listenerEye.x;
		double dz = deathPos.z - listenerEye.z;
		double length = Math.sqrt(dx * dx + dz * dz);
		double dirX = 1.0D;
		double dirZ = 0.0D;
		if (length > 1.0E-4D) {
			dirX = dx / length;
			dirZ = dz / length;
		}
		return new Vec3(
				listenerEye.x + dirX * GamesConfig.CANON_SKY_HORIZONTAL_DISTANCE,
				listenerEye.y + GamesConfig.CANON_SKY_HEIGHT,
				listenerEye.z + dirZ * GamesConfig.CANON_SKY_HORIZONTAL_DISTANCE);
	}
}
