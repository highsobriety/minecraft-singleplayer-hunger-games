package dev.hungergames.ai;

import dev.hungergames.HungerGamesMod;
import dev.hungergames.config.GamesConfig;
import dev.hungergames.config.WeaponConfig;
import dev.hungergames.entity.ThrowingKnifeEntity;
import dev.hungergames.entity.TributeEntity;
import dev.hungergames.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;
import java.util.List;
import java.util.Set;

/**
 * Shared actions used by every tribute brain: looting a chest, healing, melee attacks and
 * shooting arrows. Keeping them here means all brains behave the same way in these basics.
 */
public final class TributeActions {
	/** Healing supply a tribute can use. */
	public enum HealKind {
		POTION,
		GOLDEN_APPLE,
		BANDAGE,
		FOOD
	}

	private static final ResourceLocation BANDAGE_ID =
			ResourceLocation.fromNamespaceAndPath(HungerGamesMod.MOD_ID, "bandage");

	private TributeActions() {
	}

	/** True when the stack is our custom bandage item. Uses the registry name so tests need no mod item init. */
	public static boolean isBandageStack(ItemStack stack) {
		if (stack.isEmpty()) {
			return false;
		}
		return BANDAGE_ID.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
	}

	// ======================================================================================
	// Target checks
	// ======================================================================================

	/** Returns true if {@code candidate} is a living enemy for {@code attacker}. Allied tributes are not enemies. */
	public static boolean isHostileTarget(TributeEntity attacker, LivingEntity candidate) {
		if (candidate == null || candidate == attacker || !candidate.isAlive() || candidate.isSpectator()) {
			return false;
		}
		if (candidate.level() != attacker.level()) {
			return false;
		}
		if (candidate instanceof TributeEntity other) {
			if (!other.getTributeState().isActive()) {
				return false;
			}
			if (TributeAlliances.areAllied(attacker, other)) {
				return false;
			}
			if (!attacker.isBloodthirsty() && !other.isBloodthirsty()
					&& TributeDuels.isOnBreak(attacker, other)) {
				return false;
			}
		} else if (candidate instanceof Player player) {
			if (player.isCreative() || player.isSpectator() || !player.isAlive()) {
				return false;
			}
		} else {
			return false;
		}
		return TributeHooks.isHostileTarget(attacker, candidate);
	}

	// ======================================================================================
	// Looting
	// ======================================================================================

	public static boolean hasUsefulLoot(TributeEntity tribute, BlockPos pos) {
		if (!(tribute.level().getBlockEntity(pos) instanceof ChestBlockEntity chest)) {
			return false;
		}
		for (int slot = 0; slot < chest.getContainerSize(); slot++) {
			ItemStack stack = chest.getItem(slot);
			if (!stack.isEmpty() && TributeLootPolicy.score(tribute, stack) > 0) {
				return true;
			}
		}
		return false;
	}

	/** True when the chest block is inside the flat arena base (Cornucopia chests). */
	public static boolean isInsideArenaBase(TributeContext context, BlockPos pos) {
		long dx = pos.getX() - context.arenaCenter().getX();
		long dz = pos.getZ() - context.arenaCenter().getZ();
		long radius = context.arenaRadius();
		return dx * dx + dz * dz <= radius * radius;
	}

	@Nullable
	public static BlockPos findNearestChestWithLoot(TributeEntity tribute, TributeContext context, @Nullable BlockPos exclude) {
		return findNearestChestWithLoot(tribute, context, exclude == null ? Set.of() : Set.of(exclude));
	}

	/**
	 * Finds the nearest chest with useful loot for this tribute. Chests inside the arena base
	 * (the Cornucopia) come first, so the first rush goes to the middle. Outer structure chests
	 * are used only when no base chest has useful loot left. Excluded chests are skipped for
	 * this looting trip, so a chest that cannot be reached is not chosen again.
	 */
	@Nullable
	public static BlockPos findNearestChestWithLoot(TributeEntity tribute, TributeContext context, Set<BlockPos> excluded) {
		BlockPos inside = findNearestChestWithLoot(tribute, context, excluded, true, false);
		return inside != null ? inside : findNearestChestWithLoot(tribute, context, excluded, false, false);
	}

	/** Finds the nearest chest with useful loot in the natural ring outside the flat base. */
	@Nullable
	public static BlockPos findNearestOuterChestWithLoot(TributeEntity tribute, TributeContext context, Set<BlockPos> excluded) {
		return findNearestChestWithLoot(tribute, context, excluded, false, true);
	}

	@Nullable
	private static BlockPos findNearestChestWithLoot(TributeEntity tribute, TributeContext context,
			Set<BlockPos> excluded, boolean insideBaseOnly, boolean outsideBaseOnly) {
		BlockPos best = null;
		double bestDistSqr = Double.MAX_VALUE;
		for (BlockPos pos : context.chestPositions()) {
			if (excluded.contains(pos)) {
				continue;
			}
			boolean inside = isInsideArenaBase(context, pos);
			if (insideBaseOnly && !inside) {
				continue;
			}
			if (outsideBaseOnly && inside) {
				continue;
			}
			double distSqr = tribute.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
			if (distSqr < bestDistSqr && hasUsefulLoot(tribute, pos)) {
				bestDistSqr = distSqr;
				best = pos;
			}
		}
		return best;
	}

	/**
	 * Takes the highest-priority useful item from the chest.
	 *
	 * @return the taken stack, or {@code null} when nothing useful is left
	 */
	@Nullable
	public static ItemStack lootOneItem(TributeEntity tribute, BlockPos pos) {
		if (!(tribute.level().getBlockEntity(pos) instanceof ChestBlockEntity chest)) {
			return null;
		}
		int bestSlot = -1;
		int bestScore = 0;
		for (int slot = 0; slot < chest.getContainerSize(); slot++) {
			ItemStack stack = chest.getItem(slot);
			if (stack.isEmpty()) {
				continue;
			}
			int score = TributeLootPolicy.score(tribute, stack);
			if (score > bestScore) {
				bestScore = score;
				bestSlot = slot;
			}
		}
		if (bestSlot < 0) {
			return null;
		}

		ItemStack inSlot = chest.getItem(bestSlot);
		int count = Math.min(inSlot.getCount(), TributeLootPolicy.takeCount(tribute, inSlot));
		if (count <= 0) {
			return null;
		}
		ItemStack taken = inSlot.copyWithCount(count);
		ItemStack remaining = inSlot.copy();
		remaining.shrink(count);
		chest.setItem(bestSlot, remaining.isEmpty() ? ItemStack.EMPTY : remaining);
		chest.setChanged();

		// collect() copies the stack where needed, so no extra copy is required here.
		TributeLootPolicy.collect(tribute, taken);
		tribute.level().playSound(null, tribute.getX(), tribute.getY(), tribute.getZ(),
				SoundEvents.ITEM_PICKUP, SoundSource.HOSTILE, 0.35F, 1.1F + tribute.getRandom().nextFloat() * 0.3F);
		TributeHooks.fireTributeLooted(tribute, pos.immutable(), taken);
		return taken;
	}

	// ======================================================================================
	// Healing
	// ======================================================================================

	/** True when {@code stack} is the given kind of healing supply. */
	public static boolean isHealKind(ItemStack stack, HealKind kind) {
		return switch (kind) {
			case POTION -> stack.is(Items.POTION) || stack.is(Items.SPLASH_POTION);
			case GOLDEN_APPLE -> stack.is(Items.GOLDEN_APPLE);
			case BANDAGE -> isBandageStack(stack);
			case FOOD -> TributeLootPolicy.isOrdinaryFood(stack) && stack.has(DataComponents.FOOD);
		};
	}

	/** Picks the best healing supply in the pack: potion, golden apple, bandage, then food. */
	@Nullable
	public static HealKind pickHealKind(List<ItemStack> pack) {
		boolean apple = false;
		boolean bandage = false;
		boolean food = false;
		for (ItemStack stack : pack) {
			if (stack.is(Items.POTION) || stack.is(Items.SPLASH_POTION)) {
				return HealKind.POTION;
			}
			if (stack.is(Items.GOLDEN_APPLE)) {
				apple = true;
			} else if (isBandageStack(stack)) {
				bandage = true;
			} else if (TributeLootPolicy.isOrdinaryFood(stack) && stack.has(DataComponents.FOOD)) {
				food = true;
			}
		}
		if (apple) {
			return HealKind.GOLDEN_APPLE;
		}
		if (bandage) {
			return HealKind.BANDAGE;
		}
		return food ? HealKind.FOOD : null;
	}

	/** Ticks the item takes to use. NPCs stand still for this time before healing applies. */
	public static int healUseTicks(HealKind kind) {
		return switch (kind) {
			case POTION -> GamesConfig.POTION_USE_TICKS;
			case GOLDEN_APPLE -> GamesConfig.GOLDEN_APPLE_USE_TICKS;
			case BANDAGE -> GamesConfig.BANDAGE_USE_TICKS;
			case FOOD -> GamesConfig.FOOD_USE_TICKS;
		};
	}

	public static boolean hasHealingItem(TributeEntity tribute) {
		return pickHealKind(tribute.getPack()) != null;
	}

	public static boolean hasHealKind(TributeEntity tribute, HealKind kind) {
		for (ItemStack stack : tribute.getPack()) {
			if (!stack.isEmpty() && isHealKind(stack, kind)) {
				return true;
			}
		}
		return false;
	}

	/** Sound when a tribute starts using a healing item. */
	public static void playHealStartSound(TributeEntity tribute, HealKind kind) {
		SoundEvent sound = switch (kind) {
			case POTION -> SoundEvents.GENERIC_DRINK;
			case GOLDEN_APPLE, FOOD -> SoundEvents.GENERIC_EAT;
			case BANDAGE -> SoundEvents.ARMOR_EQUIP_LEATHER.value();
		};
		float pitch = kind == HealKind.BANDAGE ? 1.25F : 1.0F;
		tribute.level().playSound(null, tribute.getX(), tribute.getY(), tribute.getZ(),
				sound, SoundSource.HOSTILE, 0.7F, pitch);
	}

	/**
	 * Uses up one carried supply and applies its healing. Called when a timed heal finishes.
	 *
	 * @return true if a supply was found and used
	 */
	public static boolean applyHeal(TributeEntity tribute, HealKind kind) {
		switch (kind) {
			case POTION -> {
				ItemStack potion = tribute.removeOneFromPack(stack -> stack.is(Items.POTION) || stack.is(Items.SPLASH_POTION));
				if (potion.isEmpty()) {
					return false;
				}
				tribute.setHealth(Math.min(tribute.getMaxHealth(), tribute.getHealth() + GamesConfig.POTION_HEAL));
				tribute.level().playSound(null, tribute.getX(), tribute.getY(), tribute.getZ(),
						SoundEvents.GENERIC_DRINK, SoundSource.HOSTILE, 0.8F, 1.0F);
				return true;
			}
			case GOLDEN_APPLE -> {
				ItemStack apple = tribute.removeOneFromPack(stack -> stack.is(Items.GOLDEN_APPLE));
				if (apple.isEmpty()) {
					return false;
				}
				tribute.setHealth(Math.min(tribute.getMaxHealth(), tribute.getHealth() + GamesConfig.GOLDEN_APPLE_HEAL));
				tribute.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 200, 0));
				tribute.level().playSound(null, tribute.getX(), tribute.getY(), tribute.getZ(),
						SoundEvents.GENERIC_EAT, SoundSource.HOSTILE, 0.8F, 1.0F);
				return true;
			}
			case BANDAGE -> {
				ItemStack bandage = tribute.removeOneFromPack(TributeActions::isBandageStack);
				if (bandage.isEmpty()) {
					return false;
				}
				tribute.setHealth(Math.min(tribute.getMaxHealth(), tribute.getHealth() + GamesConfig.BANDAGE_HEAL));
				tribute.addEffect(new MobEffectInstance(MobEffects.REGENERATION, GamesConfig.BANDAGE_REGEN_TICKS,
						GamesConfig.BANDAGE_REGEN_AMPLIFIER));
				tribute.level().playSound(null, tribute.getX(), tribute.getY(), tribute.getZ(),
						SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.HOSTILE, 0.8F, 1.15F);
				return true;
			}
			case FOOD -> {
				ItemStack food = tribute.removeOneFromPack(stack -> TributeLootPolicy.isOrdinaryFood(stack)
						&& stack.has(DataComponents.FOOD));
				if (food.isEmpty()) {
					return false;
				}
				tribute.setHealth(Math.min(tribute.getMaxHealth(), tribute.getHealth() + GamesConfig.FOOD_HEAL));
				tribute.level().playSound(null, tribute.getX(), tribute.getY(), tribute.getZ(),
						SoundEvents.GENERIC_EAT, SoundSource.HOSTILE, 0.8F, 1.0F);
				return true;
			}
			default -> {
				return false;
			}
		}
	}

	// ======================================================================================
	// Melee and arrows
	// ======================================================================================

	/**
	 * Makes one melee attack with the held weapon.
	 *
	 * @return the cooldown in ticks the brain must wait before the next attack
	 */
	public static int meleeAttack(TributeEntity tribute, LivingEntity victim) {
		ItemStack weapon = tribute.getMainHandItem();
		double damage = GamesConfig.meleeDamage(weapon);
		tribute.getLookControl().setLookAt(victim, 30.0F, 30.0F);
		tribute.swing(InteractionHand.MAIN_HAND);
		if (weapon.is(ModItems.SPEAR)) {
			tribute.startMeleeAnimation(WeaponConfig.ATTACK_ANIM_SPEAR);
		} else if (weapon.is(ModItems.SCYTHE)) {
			tribute.startMeleeAnimation(WeaponConfig.ATTACK_ANIM_SCYTHE);
		}
		boolean hit = victim.hurt(tribute.damageSources().mobAttack(tribute), (float) damage);
		int cooldown = GamesConfig.meleeCooldownTicks(weapon);
		if (!hit) {
			return cooldown;
		}

		// Knockback with a small upward lift makes hits readable and can push targets off platforms.
		double dx = victim.getX() - tribute.getX();
		double dz = victim.getZ() - tribute.getZ();
		double length = Math.sqrt(dx * dx + dz * dz);
		if (length > 1.0E-4D) {
			dx /= length;
			dz /= length;
		} else {
			dx = 0.0D;
			dz = 0.0D;
		}
		victim.knockback(GamesConfig.MELEE_KNOCKBACK, dx, dz);
		victim.setDeltaMovement(victim.getDeltaMovement().x,
				Math.max(victim.getDeltaMovement().y, GamesConfig.MELEE_KNOCKBACK_Y),
				victim.getDeltaMovement().z);
		victim.hurtMarked = true;

		tribute.level().playSound(null, tribute.getX(), tribute.getY(), tribute.getZ(),
				SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.HOSTILE, 1.0F, 0.9F + tribute.getRandom().nextFloat() * 0.2F);
		TributeHooks.fireTributeAttack(tribute, victim, (float) damage);
		return cooldown;
	}

	/** Counts living hostile targets within {@code range} blocks of the tribute. */
	public static int countNearbyEnemies(TributeEntity tribute, double range) {
		return tribute.level().getEntitiesOfClass(LivingEntity.class,
				tribute.getBoundingBox().inflate(range),
				candidate -> isHostileTarget(tribute, candidate)).size();
	}

	/** True when {@code target} is running away from {@code pursuer}. */
	public static boolean isRunningAway(LivingEntity pursuer, LivingEntity target) {
		if (target instanceof TributeEntity other) {
			return TributeFlees.isFleeing(other);
		}
		if (target instanceof Player player) {
			return isPlayerRunningAway(pursuer, player);
		}
		return false;
	}

	/** True when the player is moving away from {@code pursuer} and sprinting or already far. */
	public static boolean isPlayerRunningAway(LivingEntity pursuer, Player player) {
		return isMovingAway(pursuer.position(), player.position(), player.getDeltaMovement(), player.isSprinting());
	}

	/** Pure rule: the target moves away from the pursuer and is sprinting or far away. */
	public static boolean isMovingAway(Vec3 pursuerPos, Vec3 targetPos, Vec3 velocity, boolean sprinting) {
		double speedSqr = velocity.x * velocity.x + velocity.z * velocity.z;
		if (speedSqr < 0.015D) {
			return false;
		}
		double awayX = targetPos.x - pursuerPos.x;
		double awayZ = targetPos.z - pursuerPos.z;
		double dot = awayX * velocity.x + awayZ * velocity.z;
		if (dot <= 0.0D) {
			return false;
		}
		return sprinting || awayX * awayX + awayZ * awayZ > 9.0D * 9.0D;
	}

	/** True when at least one throwing knife is in the pack; stops at the first knife. */
	public static boolean hasThrowingKnife(TributeEntity tribute) {
		for (ItemStack stack : tribute.getPack()) {
			if (stack.is(ModItems.THROWING_KNIFE)) {
				return true;
			}
		}
		return false;
	}

	/** Total throwing knives the tribute carries in its pack. */
	public static int countThrowingKnives(TributeEntity tribute) {
		int count = 0;
		for (ItemStack stack : tribute.getPack()) {
			if (stack.is(ModItems.THROWING_KNIFE)) {
				count += stack.getCount();
			}
		}
		return count;
	}

	/** Counts other active, living NPC tributes within {@code range} blocks. */
	public static int countOtherActiveTributes(TributeEntity tribute, double range) {
		return tribute.level().getEntitiesOfClass(TributeEntity.class,
				tribute.getBoundingBox().inflate(range),
				other -> other != tribute && other.isAlive() && other.getTributeState().isActive()).size();
	}

	/** Counts active, living NPC tributes in the arena, including {@code tribute} itself. */
	public static int countAllActiveTributes(TributeEntity tribute) {
		return countAllActiveTributes(tribute, GamesConfig.LAST_ENEMY_RANGE * 2.0D);
	}

	/** Counts active, living NPC tributes within {@code range} blocks, including {@code tribute} itself. */
	public static int countAllActiveTributes(TributeEntity tribute, double range) {
		return tribute.level().getEntitiesOfClass(TributeEntity.class,
				tribute.getBoundingBox().inflate(range),
				other -> other.isAlive() && other.getTributeState().isActive()).size();
	}

	/**
	 * Counts living combatants for late-game pressure: all living tributes in the shared context
	 * plus the living player when not in spectator mode. Falls back to a world count when no
	 * context list is available.
	 */
	public static int countLivingCombatants(TributeEntity tribute, @Nullable TributeContext context) {
		if (context != null && !context.activeCombatants().isEmpty()) {
			int count = 0;
			for (LivingEntity other : context.activeCombatants()) {
				if (other instanceof TributeEntity otherTribute) {
					if (otherTribute.isAlive() && otherTribute.getTributeState().isActive()) {
						count++;
					}
				} else if (other instanceof Player player) {
					if (player.isAlive() && !player.isCreative() && !player.isSpectator()) {
						count++;
					}
				}
			}
			return Math.max(1, count);
		}
		return Math.max(1, countAllActiveTributes(tribute));
	}

	/** Counts active, living NPC tributes from the shared roster, with a world fallback. */
	public static int countAllActiveTributes(TributeEntity tribute, @Nullable TributeContext context) {
		if (context != null && !context.activeCombatants().isEmpty()) {
			int count = 0;
			for (LivingEntity other : context.activeCombatants()) {
				if (other instanceof TributeEntity otherTribute && otherTribute.isAlive()
						&& otherTribute.getTributeState().isActive()) {
					count++;
				}
			}
			return Math.max(1, count);
		}
		return countAllActiveTributes(tribute);
	}

	/** True when no other active tribute is near, so this tribute is alone and less alert. */
	public static boolean isObserverAlone(TributeEntity tribute) {
		return countOtherActiveTributes(tribute, GamesConfig.SNEAK_LONE_RANGE) == 0;
	}

	/** True when no other active tribute is left, so the player is the last enemy. */
	public static boolean isPlayerLastEnemy(TributeEntity tribute) {
		return isPlayerLastEnemy(tribute, GamesConfig.LAST_ENEMY_RANGE);
	}

	/** Like {@link #isPlayerLastEnemy}, but searches {@code range} blocks (the whole arena on big presets). */
	public static boolean isPlayerLastEnemy(TributeEntity tribute, double range) {
		return tribute.level().getEntitiesOfClass(TributeEntity.class,
				tribute.getBoundingBox().inflate(range),
				other -> other != tribute && other.isAlive() && other.getTributeState().isActive()).isEmpty();
	}

	/** Fast roster check for the last enemy rule, with a world fallback. */
	public static boolean isPlayerLastEnemy(TributeEntity tribute, @Nullable TributeContext context) {
		if (context != null && !context.activeCombatants().isEmpty()) {
			for (LivingEntity other : context.activeCombatants()) {
				if (other != tribute && other instanceof TributeEntity otherTribute && otherTribute.isAlive()
						&& otherTribute.getTributeState().isActive()) {
					return false;
				}
			}
			return true;
		}
		return isPlayerLastEnemy(tribute);
	}

	/**
	 * Throws one carried knife at {@code target} when it is in range and in sight.
	 *
	 * @return true if a knife was thrown
	 */
	public static boolean tryThrowKnife(TributeEntity tribute, LivingEntity target, double dist) {
		if (dist < WeaponConfig.THROWING_KNIFE_MIN_RANGE || dist > WeaponConfig.THROWING_KNIFE_MAX_RANGE) {
			return false;
		}
		if (!hasThrowingKnife(tribute)) {
			return false;
		}
		if (!tribute.getSensing().hasLineOfSight(target)) {
			return false;
		}
		if (!(tribute.level() instanceof ServerLevel level)) {
			return false;
		}
		ItemStack removed = tribute.removeOneFromPack(stack -> stack.is(ModItems.THROWING_KNIFE));
		if (removed.isEmpty()) {
			return false;
		}

		ThrowingKnifeEntity knife = new ThrowingKnifeEntity(level, tribute);
		knife.setItem(new ItemStack(ModItems.THROWING_KNIFE));
		double dx = target.getX() - tribute.getX();
		double dy = target.getY(0.55D) - tribute.getEyeY();
		double dz = target.getZ() - tribute.getZ();
		double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
		knife.setPos(tribute.getX(), tribute.getEyeY() - 0.1D, tribute.getZ());
		knife.shoot(dx, dy + distance * 0.06D, dz, WeaponConfig.THROWING_KNIFE_SPEED, 1.0F);
		level.addFreshEntity(knife);

		tribute.startThrowAnimation();
		level.playSound(null, tribute.getX(), tribute.getY(), tribute.getZ(),
				SoundEvents.ARROW_SHOOT, SoundSource.HOSTILE, 0.65F,
				1.3F + tribute.getRandom().nextFloat() * 0.2F);
		return true;
	}

	/** Fires one arrow from the held bow at {@code target}. Returns false if it could not shoot. */
	public static boolean shootArrow(TributeEntity tribute, LivingEntity target) {
		if (tribute.countArrows() <= 0) {
			return false;
		}
		if (!(tribute.level() instanceof ServerLevel level)) {
			return false;
		}
		ItemStack bow = tribute.getMainHandItem();
		if (!(bow.getItem() instanceof BowItem)) {
			return false;
		}

		double dx = target.getX() - tribute.getX();
		double dy = target.getY(0.55D) - tribute.getEyeY();
		double dz = target.getZ() - tribute.getZ();
		double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);

		// The pickup stack must not be empty: vanilla saves it as NBT, and an empty stack fails world saves.
		Arrow arrow = new Arrow(level, tribute, new ItemStack(Items.ARROW), bow.copy());
		arrow.setPos(tribute.getX(), tribute.getEyeY() - 0.1D, tribute.getZ());
		// Add a little arc so long shots still land near the target.
		arrow.shoot(dx, dy + distance * 0.075D, dz, GamesConfig.ARROW_SPEED, 1.5F);
		arrow.setBaseDamage(GamesConfig.ARROW_BASE_DAMAGE);
		arrow.setCritArrow(true);
		level.addFreshEntity(arrow);

		tribute.takeArrows(1);
		level.playSound(null, tribute.getX(), tribute.getY(), tribute.getZ(),
				SoundEvents.ARROW_SHOOT, SoundSource.HOSTILE, 0.9F, 0.9F + tribute.getRandom().nextFloat() * 0.2F);
		return true;
	}

	/** Horizontal unit vector from {@code from} to {@code to}, or zero when they overlap. */
	static Vec3 horizontalDirection(Vec3 from, Vec3 to) {
		double dx = to.x - from.x;
		double dz = to.z - from.z;
		double length = Math.sqrt(dx * dx + dz * dz);
		if (length < 1.0E-4D) {
			return Vec3.ZERO;
		}
		return new Vec3(dx / length, 0.0D, dz / length);
	}
}
