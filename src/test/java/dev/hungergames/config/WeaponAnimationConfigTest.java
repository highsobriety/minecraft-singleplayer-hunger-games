package dev.hungergames.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WeaponAnimationConfigTest {
	@Test
	void customWeaponAnimationsHaveDurations() {
		assertEquals(WeaponConfig.SPEAR_ANIM_TICKS, WeaponConfig.meleeAnimTicks(WeaponConfig.ATTACK_ANIM_SPEAR));
		assertEquals(WeaponConfig.SCYTHE_ANIM_TICKS, WeaponConfig.meleeAnimTicks(WeaponConfig.ATTACK_ANIM_SCYTHE));
		assertEquals(0, WeaponConfig.meleeAnimTicks(WeaponConfig.ATTACK_ANIM_NONE));
		assertTrue(WeaponConfig.SPEAR_ANIM_TICKS > 0 && WeaponConfig.SCYTHE_ANIM_TICKS > 0);
		assertTrue(WeaponConfig.SPEAR_ANIM_TICKS <= WeaponConfig.SPEAR_COOLDOWN_TICKS);
		assertTrue(WeaponConfig.SCYTHE_ANIM_TICKS <= WeaponConfig.SCYTHE_COOLDOWN_TICKS);
	}
}
