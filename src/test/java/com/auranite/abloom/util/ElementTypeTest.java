package com.auranite.abloom.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.resources.ResourceLocation;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

class ElementTypeTest {
    @AfterEach
    void clearCustomTypes() {
        ElementType.clearCustomTypes();
    }

    @Test
    void resolvesBuiltInTypesAndVanillaDamageIds() {
        assertEquals(Optional.of(ElementType.FIRE), IElementalType.byName("FIRE"));
        assertEquals(
                Optional.of(ElementType.FIRE), IElementalType.byDamageTypeId("abloom:fire_dmg"));
        assertEquals(Optional.of(ElementType.FIRE), IElementalType.byDamageTypeId("fire_dmg"));
        assertTrue(IElementalType.byName("not_an_element").isEmpty());

        assertEquals(
                ElementType.ELECTRIC, ElementType.fromVanillaDamageType("minecraft:lightningBolt"));
        assertEquals(ElementType.FIRE, ElementType.fromVanillaDamageType("minecraft:lava"));
        assertEquals(
                ElementType.PHYSICAL,
                ElementType.fromVanillaDamageType("minecraft:unknown_damage"));
    }

    @Test
    void customTypeKeyKeepsNamespacesDistinct() {
        ResourceLocation first = ResourceLocation.fromNamespaceAndPath("mod_a", "void");
        ResourceLocation second = ResourceLocation.fromNamespaceAndPath("mod_b", "void");

        assertNotEquals(ElementType.customTypeKey(first), ElementType.customTypeKey(second));
        assertTrue(ElementType.customTypeKey(first).startsWith("CUSTOM__"));
    }

    @Test
    void customTypeRegistrationValidatesNamesAndIsIdempotent() {
        assertTrue(ElementType.registerCustomElementType("VOID_TEAR", "yourmod:void_tear_dmg"));
        assertFalse(ElementType.registerCustomElementType("VOID_TEAR", "yourmod:void_tear_dmg"));
        assertEquals(1, ElementType.getCustomTypeCount());
        assertTrue(IElementalType.byName("VOID_TEAR").isPresent());

        org.junit.jupiter.api.Assertions.assertThrows(
                IllegalArgumentException.class,
                () -> ElementType.registerCustomElementType("void_tear", "yourmod:other_dmg"));
    }
}
