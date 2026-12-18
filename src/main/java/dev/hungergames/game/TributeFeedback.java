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
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;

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
					// Vanilla explosion sound stands in for the Hunger Games cannon.
					level.playSound(null, tribute.getX(), tribute.getY(), tribute.getZ(),
							SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL,
							GamesConfig.CANON_SOUND_VOLUME, GamesConfig.CANON_SOUND_PITCH);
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
}
