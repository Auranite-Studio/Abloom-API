package com.auranite.abloom.handler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.util.RandomSource;

import org.junit.jupiter.api.Test;

class CriticalHitCalculatorTest {
    @Test
    void appliesCriticalBonusWhenChanceIsCertain() {
        CritResult result = CriticalHitCalculator.roll(RandomSource.create(0L), 10.0f, 1.0, 0.5);

        assertEquals(15.0f, result.damage());
        assertTrue(result.isCrit());
        assertFalse(result.isMultiCrit());
    }

    @Test
    void clampsChanceAndAppliesGuaranteedMultiCritAtTwo() {
        CritResult result = CriticalHitCalculator.roll(RandomSource.create(0L), 10.0f, 99.0, 0.0);

        assertEquals(20.0f, result.damage());
        assertTrue(result.isCrit());
        assertTrue(result.isMultiCrit());
    }

    @Test
    void nullAttackerLeavesDamageUnchanged() {
        CritResult result = CriticalHitCalculator.apply(null, 7.5f, false);

        assertEquals(7.5f, result.damage());
        assertFalse(result.isCrit());
        assertFalse(result.isMultiCrit());
    }
}
