package com.auranite.abloom.component;

import static org.junit.jupiter.api.Assertions.*;

import com.auranite.abloom.util.ElementType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import org.junit.jupiter.api.Test;

class ElementalWeaponComponentTest {
    @Test
    void stackRoundTripPreservesOtherModsData() {
        var stack = new ItemStack(Items.STICK);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt("other", 7));
        ElementalWeaponComponent.withElementAndAccum(stack, ElementType.ICE, 25, .25f, 1, 60);
        assertEquals(ElementType.ICE, ElementalWeaponComponent.getElement(stack).orElseThrow());
        assertEquals(new ElementalWeaponComponent.Stats(ElementType.ICE, 25, .25f, 1, 60),
                ElementalWeaponComponent.snapshot(stack.copy()));
        ElementalWeaponComponent.removeElement(stack);
        var tag = stack.get(DataComponents.CUSTOM_DATA).copyTag();
        assertEquals(1, tag.size());
        assertEquals(7, tag.getInt("other"));
    }
}
