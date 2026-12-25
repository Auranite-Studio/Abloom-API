package com.auranite.abloom.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.entity.EntityType;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

class ElementResistanceManagerTest {
    @BeforeEach
    @AfterEach
    void clearRegistry() {
        ElementResistanceManager.clearAllResistances();
    }

    @Test
    void appliesResistanceAndWeaknessToDamageAndAccumulation() {
        ElementResistanceManager.registerResistance(
                EntityType.ZOMBIE,
                Map.of(ElementType.FIRE, ElementResistanceManager.Resistance.HALF_RESIST));

        assertEquals(
                0.5f,
                ElementResistanceManager.getResistance(EntityType.ZOMBIE, ElementType.FIRE)
                        .getValue());
        assertEquals(
                5.0f,
                ElementResistanceManager.calculateReducedDamage(
                        EntityType.ZOMBIE, ElementType.FIRE, 10.0f));
        assertEquals(
                5,
                ElementResistanceManager.calculateAccumulationPoints(
                        EntityType.ZOMBIE, ElementType.FIRE, 10));
        assertTrue(ElementResistanceManager.hasResistanceFor(EntityType.ZOMBIE, ElementType.FIRE));

        ElementResistanceManager.registerResistance(
                EntityType.ZOMBIE,
                Map.of(ElementType.WATER, ElementResistanceManager.Resistance.WEAKNESS));
        assertEquals(
                15.0f,
                ElementResistanceManager.calculateReducedDamage(
                        EntityType.ZOMBIE, ElementType.WATER, 10.0f));
    }

    @Test
    void programmaticResistanceDoesNotCreateATagIndicator() {
        ElementResistanceManager.registerResistance(EntityType.COW,
                Map.of(ElementType.WATER, ElementResistanceManager.Resistance.WEAKNESS));
        assertEquals(ElementResistanceManager.Resistance.ZERO,
                ElementResistanceManager.getTagResistance(EntityType.COW, ElementType.WATER));
        assertTrue(ElementResistanceManager.isWeakness(EntityType.COW, ElementType.WATER));
    }

    @Test
    void resistanceEnumHasExpectedRawTransformations() {
        assertEquals(5.0f, ElementResistanceManager.Resistance.HALF_RESIST.applyToDamage(10.0f));
        assertEquals(5, ElementResistanceManager.Resistance.HALF_RESIST.applyToAccumulation(10));
        assertEquals(0.0f, ElementResistanceManager.Resistance.IMMUNE.applyToDamage(10.0f));
    }
}
