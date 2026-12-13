package com.auranite.abloom.component;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.auranite.abloom.util.ElementType;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import org.junit.jupiter.api.Test;

class ElementalResistanceComponentTest {
    @Test
    void writesClampedResistanceAndRemovesIndividualEntries() {
        ItemStack stack = new ItemStack(Items.STICK);

        ElementalResistanceComponent.withResistance(stack, ElementType.FIRE, 2.0f);
        ElementalResistanceComponent.withResistance(stack, ElementType.WATER, -2.0f);

        assertEquals(0.99f, ElementalResistanceComponent.getResistance(stack, ElementType.FIRE));
        assertEquals(-0.99f, ElementalResistanceComponent.getResistance(stack, ElementType.WATER));
        assertTrue(ElementalResistanceComponent.hasResistance(stack));

        ElementalResistanceComponent.removeResistance(stack, ElementType.FIRE);
        assertEquals(0.0f, ElementalResistanceComponent.getResistance(stack, ElementType.FIRE));
        assertEquals(-0.99f, ElementalResistanceComponent.getResistance(stack, ElementType.WATER));

        ElementalResistanceComponent.removeResistance(stack, ElementType.WATER);
        assertFalse(ElementalResistanceComponent.hasResistance(stack));
    }
}
