package com.auranite.abloom.datapack;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.google.gson.JsonParser;

import org.junit.jupiter.api.Test;

class CustomElementDataTest {
    @Test
    void parsesNamespacedElementAndEffectConfiguration() {
        CustomElementData data =
                CustomElementData.fromJson(
                        JsonParser.parseString(
                                        """
                                        {
                                          "element_id":"yourmod:blue_fire",
                                          "override_damage_types":["yourmod:blue_fire_damage"],
                                          "color":"0x4488FF",
                                          "element_translation_key":"element.yourmod.blue_fire",
                                          "resonance_translation_key":"resonance.yourmod.blue_fire",
                                          "base_element":"FIRE",
                                          "can_resonance_accumulation":false,
                                          "resonance_dmg_multiplier":1.5,
                                          "resonance_effect":{
                                            "effect":"abloom:burn",
                                            "config":{"duration":240,"amplifier":1}
                                          },
                                          "resonance_display_effect":"abloom:fire_resonance"
                                        }
                                        """)
                                .getAsJsonObject());

        assertEquals("yourmod:blue_fire", data.elementId().toString());
        assertEquals(0x4488FF, data.color());
        assertEquals("BLUE_FIRE", data.getElementName());
        assertEquals("CUSTOM__YOURMOD__BLUE_5FFIRE", data.getRegistryName());
        assertEquals("yourmod:blue_fire_dmg", data.getDamageTypeId());
        assertEquals("Blue_fire", data.getDisplayName());
        assertEquals(1, data.overrideDamageTypes().length);
        assertEquals("yourmod:blue_fire_damage", data.overrideDamageTypes()[0].toString());
        assertEquals(240, data.resonanceEffect().duration());
        assertEquals(1, data.resonanceEffect().amplifier());
    }

    @Test
    void requiresEffectConfigValuesToBeValid() {
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        CustomElementData.fromJson(
                                JsonParser.parseString(
                                                """
{
  "element_id":"yourmod:bad",
  "resonance_effect":{"effect":"abloom:burn","config":{"duration":0,"amplifier":0}}
}
""")
                                        .getAsJsonObject()));
    }
}
