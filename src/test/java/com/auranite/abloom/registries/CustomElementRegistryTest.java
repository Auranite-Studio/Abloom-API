package com.auranite.abloom.registries;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.auranite.abloom.datapack.CustomElementData;
import com.auranite.abloom.util.IElementalType;
import com.google.gson.JsonParser;

import net.minecraft.resources.ResourceLocation;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

class CustomElementRegistryTest {
    @BeforeEach
    @AfterEach
    void clearRegistry() {
        CustomElementRegistry.clearAll();
    }

    @Test
    void registersDatapackElementAndAllDamageTypeAliases() {
        CustomElementData data =
                CustomElementData.fromJson(
                        JsonParser.parseString(
                                        """
                                        {
                                          "element_id":"yourmod:blue_fire",
                                          "override_damage_types":["yourmod:blue_fire_damage"],
                                          "color":4497663,
                                          "base_element":"FIRE",
                                          "resonance_dmg_multiplier":1.5
                                        }
                                        """)
                                .getAsJsonObject());

        CustomElementRegistry.replaceDatapackElements(List.of(data));
        IElementalType type = IElementalType.byName("yourmod:blue_fire").orElseThrow();

        assertTrue(type.isCustom());
        assertEquals(1, CustomElementRegistry.getRegisteredCount());
        assertEquals(
                type,
                CustomElementRegistry.getElementForDamageType(
                                ResourceLocation.fromNamespaceAndPath("yourmod", "blue_fire_dmg"))
                        .orElseThrow());
        assertEquals(
                type,
                CustomElementRegistry.getElementForDamageType(
                                ResourceLocation.fromNamespaceAndPath(
                                        "yourmod", "blue_fire_damage"))
                        .orElseThrow());
        assertEquals(4497663, CustomElementRegistry.getColor(type));
        assertEquals(1.5f, CustomElementRegistry.getResonanceMultiplier(type));
        assertEquals("FIRE", CustomElementRegistry.getBaseElement(type));
        assertEquals(
                ResourceLocation.fromNamespaceAndPath("yourmod", "blue_fire_dmg"),
                CustomElementRegistry.getDamageTypeForElement(type).orElseThrow());
    }

    @Test
    void datapackReplacementRemovesPreviousData() {
        CustomElementData data =
                CustomElementData.fromJson(
                        JsonParser.parseString(
                                        """
                                        {"element_id":"yourmod:temporary"}
                                        """)
                                .getAsJsonObject());
        CustomElementRegistry.replaceDatapackElements(List.of(data));
        assertTrue(
                CustomElementRegistry.hasElement(
                        ResourceLocation.fromNamespaceAndPath("yourmod", "temporary")));

        CustomElementRegistry.replaceDatapackElements(List.of());

        assertFalse(
                CustomElementRegistry.hasElement(
                        ResourceLocation.fromNamespaceAndPath("yourmod", "temporary")));
        assertTrue(IElementalType.byName("yourmod:temporary").isEmpty());
        assertEquals(0, CustomElementRegistry.getRegisteredCount());
    }
}
