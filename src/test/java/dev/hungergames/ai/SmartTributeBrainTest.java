package dev.hungergames.ai;

import dev.hungergames.TestSupport;
import dev.hungergames.config.GamesConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Repeatable checks for the smart brain rules: bow back-away, retreat to heal and
 * lava/fire trap avoidance. Run with {@code ./gradlew test}.
 */
class SmartTributeBrainTest {
	@BeforeAll
	static void bootstrap() {
		TestSupport.ensureBootstrapped();
	}

	/** Tiny headless world: a flat stone floor at floorY with optional extra blocks. */
	private static final class TestWorld implements BlockGetter {
		private final Map<BlockPos, BlockState> blocks = new HashMap<>();
		private final int floorY;

		TestWorld(int floorY, int radius) {
			this.floorY = floorY;
			for (int x = -radius; x <= radius; x++) {
				for (int z = -radius; z <= radius; z++) {
					blocks.put(new BlockPos(x, floorY, z), Blocks.STONE.defaultBlockState());
				}
			}
		}

		void set(int x, int y, int z, BlockState state) {
			BlockPos pos = new BlockPos(x, y, z);
			if (state.isAir()) {
				blocks.remove(pos);
			} else {
				blocks.put(pos, state);
			}
		}

		@Override
		public BlockEntity getBlockEntity(BlockPos pos) {
			return null;
		}

		@Override
		public BlockState getBlockState(BlockPos pos) {
			return blocks.getOrDefault(pos, Blocks.AIR.defaultBlockState());
		}

		@Override
		public FluidState getFluidState(BlockPos pos) {
			return Fluids.EMPTY.defaultFluidState();
		}

		@Override
		public int getHeight() {
			return 384;
		}

		@Override
		public int getMinBuildHeight() {
			return -64;
		}
	}

	@Test
	void bowUserBacksAwayWhenEnemyClosesIn() {
		// With a bow and arrows, a close enemy makes the tribute keep its distance.
		assertEquals(SmartTributeBrain.CombatMode.BOW_KITE,
				SmartTributeBrain.chooseCombatMode(5.0D, true, false, true));
		assertEquals(SmartTributeBrain.CombatMode.BOW_KITE,
				SmartTributeBrain.chooseCombatMode(5.0D, true, true, true));
		assertEquals(SmartTributeBrain.KiteMove.BACK_AWAY, SmartTributeBrain.kiteMove(5.0D));
		assertEquals(SmartTributeBrain.KiteMove.BACK_AWAY,
				SmartTributeBrain.kiteMove(GamesConfig.BOW_KITE_MIN_RANGE - 0.5D));
		assertEquals(SmartTributeBrain.KiteMove.HOLD, SmartTributeBrain.kiteMove(12.0D));
		assertEquals(SmartTributeBrain.KiteMove.APPROACH,
				SmartTributeBrain.kiteMove(GamesConfig.BOW_KITE_MAX_RANGE + 4.0D));

		TestWorld world = new TestWorld(63, 16);
		Vec3 origin = new Vec3(0.5D, 64.0D, 0.5D);
		Vec3 enemy = new Vec3(-3.5D, 64.0D, 0.5D);
		Vec3 kiteSpot = TrapSensor.findSafeSpotAway(world, origin, enemy, 7.0D);
		assertNotNull(kiteSpot, "a flat arena must have a safe spot to back away to");
		assertTrue(kiteSpot.x > origin.x, "the kite spot must be on the far side from the enemy");
		assertTrue(TrapSensor.isSafeStandingSpot(world, BlockPos.containing(kiteSpot)));
	}

	@Test
	void hurtTributeRetreatsAndHeals() {
		// Retreat starts when hurt, off cooldown, with a healing supply in the pack.
		assertTrue(SmartTributeBrain.shouldRetreat(8.0F, 20.0F, 0, true, false));
		assertFalse(SmartTributeBrain.shouldRetreat(18.0F, 20.0F, 0, true, false));
		assertFalse(SmartTributeBrain.shouldRetreat(8.0F, 20.0F, 10, true, false));
		assertFalse(SmartTributeBrain.shouldRetreat(8.0F, 20.0F, 0, false, false));
		assertTrue(SmartTributeBrain.shouldRetreat(16.0F, 20.0F, 0, true, true),
				"defensive tributes retreat to heal sooner");

		TestWorld world = new TestWorld(63, 20);
		Vec3 origin = new Vec3(0.5D, 64.0D, 0.5D);
		Vec3 enemy = new Vec3(4.5D, 64.0D, 0.5D);
		Vec3 retreatSpot = TrapSensor.findSafeSpotAway(world, origin, enemy, GamesConfig.RETREAT_DISTANCE);
		assertNotNull(retreatSpot, "a flat arena must have a safe retreat spot");
		assertTrue(retreatSpot.x < origin.x, "the retreat spot must be away from the enemy");
		assertTrue(retreatSpot.distanceTo(enemy) >= GamesConfig.RETREAT_DISTANCE * 0.65D,
				"the retreat spot must gain real distance from the enemy");
		assertTrue(TrapSensor.isSafeStandingSpot(world, BlockPos.containing(retreatSpot)));

		// Healing picks the best supply first: potion, then golden apple, then food.
		ItemStack potion = PotionContents.createItemStack(Items.POTION, Potions.HEALING);
		ItemStack apple = new ItemStack(Items.GOLDEN_APPLE);
		ItemStack bread = new ItemStack(Items.BREAD);
		assertEquals(TributeActions.HealKind.POTION,
				TributeActions.pickHealKind(List.of(bread, apple, potion)));
		assertEquals(TributeActions.HealKind.GOLDEN_APPLE,
				TributeActions.pickHealKind(List.of(bread, apple)));
		assertEquals(TributeActions.HealKind.FOOD, TributeActions.pickHealKind(List.of(bread)));
		assertFalse(TributeActions.isBandageStack(apple), "vanilla items are not bandages");
		assertFalse(TributeActions.isBandageStack(bread), "food is not a bandage");
		assertNull(TributeActions.pickHealKind(List.of(new ItemStack(Items.STONE_SWORD))));
	}

	@Test
	void lavaAndFireTrapsAreAvoided() {
		assertTrue(TrapSensor.isHazard(Blocks.LAVA.defaultBlockState()));
		assertTrue(TrapSensor.isHazard(Blocks.FIRE.defaultBlockState()));
		assertFalse(TrapSensor.isHazard(Blocks.STONE.defaultBlockState()));

		Vec3 position = new Vec3(0.5D, 64.0D, 0.5D);
		Vec3 movingEast = new Vec3(0.2D, 0.0D, 0.0D);

		// Lava in the floor just ahead of the tribute.
		TestWorld lavaWorld = new TestWorld(63, 16);
		lavaWorld.set(2, 63, 0, Blocks.LAVA.defaultBlockState());
		Vec3 lavaEscape = SmartTributeBrain.findTrapEscape(lavaWorld, position, movingEast);
		assertNotNull(lavaEscape, "lava ahead must trigger trap avoidance");
		BlockPos lavaEscapePos = BlockPos.containing(lavaEscape);
		assertTrue(TrapSensor.isSafeStandingSpot(lavaWorld, lavaEscapePos));
		assertFalse(lavaWorld.getBlockState(lavaEscapePos).is(Blocks.LAVA));
		assertFalse(lavaWorld.getBlockState(lavaEscapePos.below()).is(Blocks.LAVA));

		// Fire burning at feet level just ahead of the tribute.
		TestWorld fireWorld = new TestWorld(63, 16);
		fireWorld.set(2, 64, 0, Blocks.FIRE.defaultBlockState());
		Vec3 fireEscape = SmartTributeBrain.findTrapEscape(fireWorld, position, movingEast);
		assertNotNull(fireEscape, "fire ahead must trigger trap avoidance");
		BlockPos fireEscapePos = BlockPos.containing(fireEscape);
		assertTrue(TrapSensor.isSafeStandingSpot(fireWorld, fireEscapePos));
		assertFalse(fireWorld.getBlockState(fireEscapePos).is(Blocks.FIRE));
		assertFalse(fireWorld.getBlockState(fireEscapePos.above()).is(Blocks.FIRE));

		// Clear ground: no escape needed.
		TestWorld clearWorld = new TestWorld(63, 16);
		assertNull(SmartTributeBrain.findTrapEscape(clearWorld, position, movingEast));
	}

	@Test
	void personalitiesAreChosenRandomly() {
		assertEquals(1.0D, GamesConfig.PERSONALITY_BOLD_CHANCE + GamesConfig.PERSONALITY_DEFENSIVE_CHANCE
				+ 0.45D, 1.0E-9D, "configured chances must cover every personality");

		RandomSource random = RandomSource.create(20261217L);
		int samples = 4000;
		int bold = 0;
		int defensive = 0;
		int team = 0;
		EnumSet<SmartTributeBrain.TributePersonality> seen =
				EnumSet.noneOf(SmartTributeBrain.TributePersonality.class);
		for (int i = 0; i < samples; i++) {
			SmartTributeBrain.TributePersonality picked = SmartTributeBrain.pickPersonality(random);
			assertNotNull(picked);
			seen.add(picked);
			switch (picked) {
				case BOLD -> bold++;
				case DEFENSIVE -> defensive++;
				case TEAM_PLAYER -> team++;
			}
		}
		assertEquals(3, seen.size(), "every personality must be possible");
		assertTrue(bold > 900 && bold < 1500, "bold chance should be near 30 percent");
		assertTrue(defensive > 700 && defensive < 1300, "defensive chance should be near 25 percent");
		assertTrue(team > 1500 && team < 2100, "team player chance should be near 45 percent");

		// A normal match should not force one personality to always appear or always be missing.
		EnumSet<SmartTributeBrain.TributePersonality> matchPlayers =
				EnumSet.noneOf(SmartTributeBrain.TributePersonality.class);
		for (int i = 0; i < GamesConfig.GAME_TRIBUTE_COUNT; i++) {
			matchPlayers.add(SmartTributeBrain.pickPersonality(random));
		}
		assertTrue(matchPlayers.size() >= 2, "tributes in a match should get mixed personalities");
	}

	@Test
	void hurtOrOutnumberedTributesCanChooseToFlee() {
		assertTrue(SmartTributeBrain.shouldConsiderFlee(8.0F, 20.0F, 0),
				"badly hurt tributes may flee even alone");
		assertFalse(SmartTributeBrain.shouldConsiderFlee(17.0F, 20.0F, 0),
				"healthy tributes with no enemies nearby do not flee");
		assertTrue(SmartTributeBrain.shouldConsiderFlee(15.0F, 20.0F, 2),
				"a hurt tribute near a team may flee");
		assertFalse(SmartTributeBrain.shouldConsiderFlee(15.0F, 20.0F, 1),
				"one enemy is not being outnumbered");
		assertTrue(GamesConfig.FLEE_CHANCE > 0.0D && GamesConfig.FLEE_CHANCE < 1.0D,
				"fleeing must be a random chance, not certain");
		assertTrue(GamesConfig.CHASE_CHANCE > 0.0D && GamesConfig.CHASE_CHANCE < 1.0D,
				"chasing must be a random chance, not certain");
		assertTrue(GamesConfig.CHASE_GIVE_UP_CHANCE > 0.0D && GamesConfig.CHASE_GIVE_UP_CHANCE < 1.0D,
				"chasers must have a random chance to stop early");
		assertTrue(GamesConfig.CORN_VACATE_CHANCE > 0.0D && GamesConfig.CORN_VACATE_CHANCE < 1.0D,
				"only some tributes should choose to leave the center");
		// Late game: fewer combatants means more pressure, less fleeing and less teaming.
		assertTrue(SmartTributeBrain.lateGamePressure(3) > SmartTributeBrain.lateGamePressure(8),
				"late-game pressure must rise as fewer combatants remain");
		assertTrue(SmartTributeBrain.lateGamePressure(12) == 0.0D,
				"no late-game pressure with many combatants left");
		assertTrue(SmartTributeBrain.fleeChance(4) > 0.0D && SmartTributeBrain.fleeChance(4) < GamesConfig.FLEE_CHANCE,
				"fleeing drops late but never becomes impossible");
		assertTrue(SmartTributeBrain.fleeChance(2) > 0.0D
					&& SmartTributeBrain.fleeChance(2) < SmartTributeBrain.fleeChance(4),
				"even two survivors keep a small chance to run and heal");
		assertTrue(SmartTributeBrain.fleeChance(6) < GamesConfig.FLEE_CHANCE,
				"fleeing chance must drop as fewer combatants remain");
		assertTrue(SmartTributeBrain.allianceChance(6) > 0.0D
					&& SmartTributeBrain.allianceChance(6) < GamesConfig.ALLIANCE_CHANCE,
				"teaming drops late but can still happen");
		assertTrue(SmartTributeBrain.allianceChance(2) > 0.0D
					&& SmartTributeBrain.allianceChance(2) < SmartTributeBrain.allianceChance(6),
				"a rare late truce stays possible without becoming common");
		assertTrue(SmartTributeBrain.allianceBetrayalChance(6) > 0.0D
					&& SmartTributeBrain.allianceBetrayalChance(6) < 1.0D,
				"late-game pressure strains teams by chance, not with a forced break");
		assertTrue(SmartTributeBrain.allianceBetrayalChance(12) == 0.0D,
				"no betrayal pressure with many combatants left");
		assertTrue(SmartTributeBrain.chaseChance(3) > GamesConfig.CHASE_CHANCE,
				"chasers must be more likely to keep hunting in the late game");
		assertTrue(SmartTributeBrain.chaseGiveUpChance(3) < GamesConfig.CHASE_GIVE_UP_CHANCE,
				"chasers must give up less often in the late game");
		double boldHunt = SmartTributeBrain.lateGameHuntChance(8, SmartTributeBrain.TributePersonality.BOLD);
		double teamHunt = SmartTributeBrain.lateGameHuntChance(8, SmartTributeBrain.TributePersonality.TEAM_PLAYER);
		double defensiveHunt = SmartTributeBrain.lateGameHuntChance(8, SmartTributeBrain.TributePersonality.DEFENSIVE);
		assertTrue(teamHunt > 0.0D && teamHunt < 1.0D, "a late-game hunt mood is a chance, not a switch");
		assertTrue(boldHunt > teamHunt && teamHunt > defensiveHunt && defensiveHunt > 0.0D,
				"personalities nudge the hunt chance without removing anyone");
		assertTrue(SmartTributeBrain.lateGameHuntChance(3, SmartTributeBrain.TributePersonality.TEAM_PLAYER) > teamHunt,
				"hunt moods become more common as fewer combatants remain");
		assertTrue(SmartTributeBrain.lateGameHuntChance(12, SmartTributeBrain.TributePersonality.BOLD) == 0.0D,
				"no hunt moods with many combatants left");
		assertTrue(SmartTributeBrain.lateGameHuntChance(1, SmartTributeBrain.TributePersonality.BOLD) < 1.0D,
				"even at full pressure a tribute still has normal moments");
		assertTrue(GamesConfig.LATE_GAME_HUNT_DECISION_INTERVAL_TICKS > 0);
		assertTrue(GamesConfig.LATE_GAME_HUNT_MIN_TICKS > 0
					&& GamesConfig.LATE_GAME_HUNT_MAX_TICKS > GamesConfig.LATE_GAME_HUNT_MIN_TICKS,
				"hunt moods last for a short random time");
		assertTrue(GamesConfig.LATE_GAME_HUNT_ABANDON_CHANCE > 0.0D
					&& GamesConfig.LATE_GAME_HUNT_ABANDON_CHANCE < 1.0D,
				"only some hunt moods leave an area or outskirt trip");
		assertTrue(GamesConfig.LATE_GAME_TARGET_SCAN_INTERVAL_TICKS
					< GamesConfig.LATE_GAME_TARGET_SCAN_MAX_INTERVAL_TICKS
					&& GamesConfig.LATE_GAME_TARGET_SCAN_MAX_INTERVAL_TICKS < GamesConfig.TARGET_SCAN_INTERVAL_TICKS,
				"hunt moods scan a little faster, with a varying delay");
		assertTrue(SmartTributeBrain.territoryChance(3) > 0.0D
					&& SmartTributeBrain.territoryChance(3) < GamesConfig.TERRITORY_CHANCE,
				"territory claims become rare late but do not stop completely");
		assertTrue(TributeDuels.breakChance(12) == GamesConfig.DUEL_BREAK_CHANCE,
				"normal duel break chance stays the same with many combatants");
		assertTrue(TributeDuels.breakChance(4) > 0.0D
					&& TributeDuels.breakChance(4) < TributeDuels.breakChance(8)
					&& TributeDuels.breakChance(8) < GamesConfig.DUEL_BREAK_CHANCE,
				"duel breaks become rarer late but never impossible");
	}

	@Test
	void tributesSometimesTurnBloodthirstyForTheKill() {
		double healthyChance = SmartTributeBrain.bloodthirstChance(20.0F, 20.0F);
		double woundedChance = SmartTributeBrain.bloodthirstChance(5.0F, 20.0F);
		assertTrue(healthyChance > 0.0D && healthyChance < 0.5D,
				"bloodthirst should be an occasional event");
		assertTrue(woundedChance > healthyChance,
				"a badly hurt target makes a killing rush more likely");
		assertTrue(SmartTributeBrain.bloodthirstChance(20.0F, 20.0F, 3) > healthyChance,
				"a killing rush must be more likely in the late game");
		assertTrue(SmartTributeBrain.shouldBecomeBloodthirsty(20.0F, 20.0F, healthyChance - 0.001D));
		assertFalse(SmartTributeBrain.shouldBecomeBloodthirsty(20.0F, 20.0F, healthyChance));
		assertTrue(GamesConfig.BLOODTHIRSTY_MIN_TICKS > 0
					&& GamesConfig.BLOODTHIRSTY_MAX_TICKS > GamesConfig.BLOODTHIRSTY_MIN_TICKS,
				"a killing rush should last for a short positive time");
		assertTrue(GamesConfig.BLOODTHIRSTY_COOLDOWN_TICKS > 0,
				"a tribute should rest before another killing rush");
	}

	@Test
	void tributeSpeedIsNormalWalkAndRun() {
		assertTrue(GamesConfig.TRIBUTE_MOVEMENT_SPEED <= 0.26D,
				"tributes should move at normal mob speed, was " + GamesConfig.TRIBUTE_MOVEMENT_SPEED);
		assertTrue(GamesConfig.TRIBUTE_MOVEMENT_SPEED >= 0.2D, "tributes must still be able to move");
		assertEquals(0.9D, GamesConfig.TRIBUTE_WALK_SPEED, 1.0E-9D,
				"walking is the slow patrol baseline");
		// Measured on a server: 1.1 with the 30% sprinting bonus is about 5.5 blocks/s
		// (player sprint is about 5.6 blocks/s).
		assertTrue(GamesConfig.TRIBUTE_RUN_SPEED >= 1.04D,
				"tributes must run near player sprint speed, was " + GamesConfig.TRIBUTE_RUN_SPEED);
		assertTrue(GamesConfig.TRIBUTE_RUN_SPEED <= 1.16D,
				"running must not be faster than the player, was " + GamesConfig.TRIBUTE_RUN_SPEED);
		assertTrue(GamesConfig.TRIBUTE_RUN_SPEED * 1.3D >= GamesConfig.TRIBUTE_WALK_SPEED * 1.5D,
				"running (with sprinting bonus) must be clearly faster than patrol walking");
		assertEquals(1.0D, GamesConfig.PATROL_SPEED, 1.0E-9D, "patrols use the slow walk pace");
		assertTrue(GamesConfig.PATROL_MAX_REMAINING_TRIBUTES <= 8,
				"patrol walking only happens when few tributes are around");
		assertTrue(GamesConfig.MOVE_STUCK_TICKS >= 5 && GamesConfig.MOVE_STUCK_TICKS <= 20,
				"the movement watchdog must react in about half a second");
		assertTrue(GamesConfig.MOVE_PROGRESS_SQR > 0.0D, "real movement needs a positive progress threshold");
		assertTrue(GamesConfig.ROAM_MAX_PATH_ATTEMPTS >= 1 && GamesConfig.ROAM_MAX_PATH_ATTEMPTS <= 3,
				"one roam move must not start many path requests");
		assertTrue(GamesConfig.ROAM_MAX_HEIGHT_STEP > 0.0D, "waypoints must limit height jumps");
		assertTrue(GamesConfig.STUCK_TARGET_ATTEMPTS >= 2 && GamesConfig.STUCK_TARGET_IGNORE_TICKS > 0,
				"unreachable targets are ignored only after repeated stuck moves");
		assertEquals(0, TributeRoam.waypointOffsetIndex(0, 0), "normal moves try the straight waypoint first");
		assertEquals(1, TributeRoam.waypointOffsetIndex(0, 1), "a stuck retry starts with another angle");
		assertEquals(0, TributeRoam.waypointOffsetIndex(16, 1), "a stuck retry tries the straight line last");
		assertTrue(GamesConfig.SWIM_SPEED > 0.0D && GamesConfig.SWIM_SPEED <= GamesConfig.TRIBUTE_RUN_SPEED,
				"swim speed must be positive and no faster than land running");
		assertTrue(GamesConfig.SWIM_SURFACE_DEPTH > 0.0D && GamesConfig.SWIM_SURFACE_DEPTH < 1.0D,
				"swimmers stay just below the water surface so they do not bob out");
		assertEquals(64.0D - GamesConfig.SWIM_SURFACE_DEPTH, TributeRoam.swimY(64.0D), 1.0E-9D,
				"lake swim targets sit just under the water surface, not above it");
		assertTrue(GamesConfig.SWIM_WATER_SCAN_MAX >= 16.0D && GamesConfig.SWIM_WATER_SCAN_MAX <= 64.0D,
				"failed land paths scan a bounded distance for water");
	}

	@Test
	void sneakingIsRarelyNoticedAndWorksSometimes() {
		double normalRange = GamesConfig.TARGET_RANGE;
		RandomSource random = RandomSource.create(99L);
		// Beyond the reduced sneaking range nobody notices a sneaking target in a single scan.
		assertFalse(TributeStealth.canSpotSneaking(false, false, normalRange * 0.5D, normalRange, random),
				"a sneaking target at half the normal range is not noticed");
		// Right next to the observer a sneaking target is always noticed.
		assertTrue(TributeStealth.canSpotSneaking(false, false,
				GamesConfig.SNEAK_ALWAYS_NOTICE_DISTANCE - 0.1D, normalRange, random));
		assertTrue(GamesConfig.SNEAK_NOTICE_CHANCE > 0.0D && GamesConfig.SNEAK_NOTICE_CHANCE < 0.3D,
				"sneaking should rarely be noticed, not always or never");

		int normal = 0;
		int alone = 0;
		int escaped = 0;
		int samples = 5000;
		double distance = 8.0D;
		for (int i = 0; i < samples; i++) {
			if (TributeStealth.canSpotSneaking(false, false, distance, normalRange, random)) {
				normal++;
			}
			if (TributeStealth.canSpotSneaking(true, false, distance, normalRange, random)) {
				alone++;
			}
			if (TributeStealth.canSpotSneaking(false, true, distance, normalRange, random)) {
				escaped++;
			}
		}
		assertTrue(normal > 0, "sneaking can still fail and be noticed normally");
		assertTrue(alone > 0 && alone < normal,
				"a lone tribute rarely notices a sneaking target: normal=" + normal + " alone=" + alone);
		assertTrue(escaped > 0 && escaped < normal,
				"a tribute that just got away is less alert: normal=" + normal + " escaped=" + escaped);
	}

	@Test
	void patrolAndTerritoryActionsAreRandomAndTimed() {
		assertTrue(GamesConfig.PATROL_CHANCE > 0.0D && GamesConfig.PATROL_CHANCE < 1.0D,
				"patrolling is a random choice");
		assertTrue(GamesConfig.PATROL_MAX_TICKS > GamesConfig.PATROL_MIN_TICKS);
		assertTrue(GamesConfig.PATROL_MAX_REMAINING_TRIBUTES <= 8, "patrols start when few tributes remain");
		assertTrue(GamesConfig.TERRITORY_CHANCE > 0.0D && GamesConfig.TERRITORY_CHANCE < 1.0D,
				"taking over an area is a random choice");
		assertTrue(GamesConfig.TERRITORY_CORNUCOPIA_CHANCE > 0.0D && GamesConfig.TERRITORY_CORNUCOPIA_CHANCE < 1.0D,
				"both the Cornucopia and other areas can be claimed");
		assertTrue(GamesConfig.TERRITORY_MAX_TICKS > GamesConfig.TERRITORY_MIN_TICKS,
				"a territory is held only for a while");
		assertTrue(GamesConfig.TERRITORY_ALLY_SHARE_CHANCE > 0.0D && GamesConfig.TERRITORY_ALLY_SHARE_CHANCE < 1.0D,
				"team mates may join a territory at random");
		assertTrue(TributeTerritories.get(null) == null);
		TributeTerritories.clear();
	}

	@Test
	void weaponlessTributesGoBackToSearchChests() {
		assertTrue(TributeLootPolicy.needsLoot(false, false, false),
				"a tribute with no usable weapon should look for chests");
		assertFalse(TributeLootPolicy.needsLoot(true, false, false), "a melee weapon is loot");
		assertFalse(TributeLootPolicy.needsLoot(false, true, false), "a bow with arrows is loot");
		assertFalse(TributeLootPolicy.needsLoot(false, false, true), "throwing knives are loot");
		assertTrue(GamesConfig.LOOT_SEARCH_INTERVAL_TICKS > 0, "the search waits a while between tries");
		assertTrue(GamesConfig.LOOT_SEARCH_UNARMED_DELAY_TICKS > 0
				&& GamesConfig.LOOT_SEARCH_UNARMED_DELAY_TICKS < GamesConfig.LOOT_SEARCH_INTERVAL_TICKS,
				"a weaponless tribute goes back to chests sooner than an armed one");
		assertFalse(SmartTributeBrain.shouldStopLootingForThreat(false),
				"a weaponless tribute keeps looting instead of punching nearby enemies");
		assertTrue(SmartTributeBrain.shouldStopLootingForThreat(true),
				"an armed tribute stops looting to fight a nearby enemy");
		TributeContext centerChests = new TributeContext(BlockPos.ZERO, List.of(), 36);
		assertTrue(TributeActions.isInsideArenaBase(centerChests, new BlockPos(12, 1, -20)),
				"Cornucopia chests are inside the arena base");
		assertFalse(TributeActions.isInsideArenaBase(centerChests, new BlockPos(45, 1, 0)),
				"structure chests are outside the arena base");
		assertTrue(TributeState.FIGHTING.canTransitionTo(TributeState.LOOTING),
				"a fighting tribute can go back to looting chests");
		assertTrue(TributeState.LOOTING.canTransitionTo(TributeState.FIGHTING));
		assertFalse(TributeState.DEAD.canTransitionTo(TributeState.LOOTING));
	}

	@Test
	void closeEnemiesAreNeverIgnored() {
		RandomSource random = RandomSource.create(7L);
		// A sneaking target right next to a looting tribute is always noticed, even when the
		// reduced sneak range would be shorter than the always-notice distance.
		assertTrue(TributeStealth.canSpotSneaking(true, false, GamesConfig.SNEAK_ALWAYS_NOTICE_DISTANCE - 0.1D,
				GamesConfig.LOOT_THREAT_RANGE, random),
				"a sneaking target next to a looting tribute must be noticed");
		assertTrue(TributeStealth.canSpotSneaking(false, true, GamesConfig.SNEAK_ALWAYS_NOTICE_DISTANCE - 0.1D,
				GamesConfig.LOOT_THREAT_RANGE, random),
				"a tribute that just escaped still notices a target right next to it");
		// Close range keeps a high notice chance instead of the low long-range roll.
		int close = 0;
		int far = 0;
		int samples = 5000;
		double closeDistance = (GamesConfig.SNEAK_ALWAYS_NOTICE_DISTANCE + GamesConfig.SNEAK_CLOSE_DISTANCE) / 2.0D;
		for (int i = 0; i < samples; i++) {
			if (TributeStealth.canSpotSneaking(true, false, closeDistance, GamesConfig.TARGET_RANGE, random)) {
				close++;
			}
			if (TributeStealth.canSpotSneaking(true, false, 9.0D, GamesConfig.TARGET_RANGE, random)) {
				far++;
			}
		}
		assertTrue(close > far * 2, "close enemies must be noticed much more often: close=" + close + " far=" + far);
		assertTrue(GamesConfig.NEAR_ENEMY_RANGE >= 4.0D, "nearby enemies must be engaged at close range");
	}
}
