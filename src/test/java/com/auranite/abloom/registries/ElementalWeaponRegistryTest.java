package com.auranite.abloom.registries;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.auranite.abloom.util.ElementType;

import net.minecraft.resources.ResourceLocation;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ElementalWeaponRegistryTest {
    private static final ResourceLocation WEAPON =
            ResourceLocation.fromNamespaceAndPath("yourmod", "staged_weapon");

    @BeforeEach
    @AfterEach
    void clearRegistry() {
        ElementalWeaponRegistry.clear();
    }

    @Test
    void storesDatapackWeaponStagesAndSharedStats() {
        ElementalWeaponRegistry.registerDatapackWeaponWithStage(
                WEAPON, 0, ElementType.PHYSICAL, 10.0f, 0.2f, 0.5f, 1.0f, 125.0f);
        ElementalWeaponRegistry.registerDatapackWeaponWithStage(
                WEAPON, 1, ElementType.FIRE, 35.0f, 1.0f, 0.5f, 1.0f, 125.0f);

        assertTrue(ElementalWeaponRegistry.hasStages(WEAPON));
        assertEquals(2, ElementalWeaponRegistry.getStages(WEAPON).size());
        assertEquals(
                ElementType.PHYSICAL,
                ElementalWeaponRegistry.getStageByNumber(WEAPON, 0).element());
        assertEquals(0.2f, ElementalWeaponRegistry.getStageByNumber(WEAPON, 0).damageMultiplier());
        assertEquals(45.0f, ElementalWeaponRegistry.getTotalAccumulationMultiplier(WEAPON));
        assertEquals(0.5f, ElementalWeaponRegistry.getWeaponDataById(WEAPON).critChance());
        assertEquals(
                125.0f, ElementalWeaponRegistry.getWeaponDataById(WEAPON).resonanceFrequency());
    }

    @Test
    void replacingDatapackWeaponRemovesItsStages() {
        ElementalWeaponRegistry.registerDatapackWeaponWithStage(
                WEAPON, 0, ElementType.FIRE, 3.0f, 1.0f, 0.0f, 0.0f, 0.0f);
        assertTrue(ElementalWeaponRegistry.hasStages(WEAPON));

        ElementalWeaponRegistry.registerDatapackWeapon(
                WEAPON, ElementType.WATER, 2.0f, 0.0f, 0.0f, 0.0f);

        assertFalse(ElementalWeaponRegistry.hasStages(WEAPON));
        assertEquals(ElementType.WATER, ElementalWeaponRegistry.getWeaponDataById(WEAPON).type());
        assertEquals(
                2.0f, ElementalWeaponRegistry.getWeaponDataById(WEAPON).accumulationMultiplier());
    }
}
