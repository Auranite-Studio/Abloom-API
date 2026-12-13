package com.auranite.abloom.datapack;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.auranite.abloom.util.ElementType;
import com.google.gson.JsonParser;

import org.junit.jupiter.api.Test;

class ElementalWeaponDataTest {
    @Test
    void parsesLegacyWeaponDefaults() {
        ElementalWeaponData data =
                ElementalWeaponData.fromJson(
                        JsonParser.parseString(
                                        """
                                        {"item":"minecraft:stick"}
                                        """)
                                .getAsJsonObject());

        assertEquals("minecraft:stick", data.getItem());
        assertEquals(ElementType.PHYSICAL, data.getBaseElementType().orElseThrow());
        assertEquals(1.0f, data.getAccumulationMultiplier());
        assertEquals(0.0f, data.getCritChance());
        assertEquals(0.0f, data.getResonanceFrequency());
        assertFalse(data.hasStages());
        assertEquals("minecraft:stick", data.getItemResourceLocation().orElseThrow().toString());
    }

    @Test
    void parsesOrderedStagesAndDropsStagesAfterTheFirstGap() {
        ElementalWeaponData data =
                ElementalWeaponData.fromJson(
                        JsonParser.parseString(
                                        """
{
  "item":"minecraft:diamond_sword",
  "base_element":"FIRE",
  "crit_chance":0.5,
  "crit_damage":1.0,
  "resonance_frequency":125,
  "stages": {
    "1":{"element":"PHYSICAL","accumulation_multiplier":10.0,"damage_multiplier":0.2},
    "2":{"element":"FIRE","accumulation_multiplier":35.0,"damage_multiplier":1.0},
    "4":{"element":"WATER","accumulation_multiplier":50.0}
  }
}
""")
                                .getAsJsonObject());

        assertTrue(data.hasStages());
        assertEquals(2, data.getStages().size());
        assertEquals(0, data.getStages().get(0).getStageNumber());
        assertEquals(
                ElementType.PHYSICAL, data.getStages().get(0).getStageElementType().orElseThrow());
        assertEquals(0.2f, data.getStages().get(0).getDamageMultiplier());
        assertEquals(1, data.getStages().get(1).getStageNumber());
        assertEquals(
                ElementType.FIRE, data.getStageByNumber(1).getStageElementType().orElseThrow());
        assertEquals(1.0f, data.getStageByNumber(1).getDamageMultiplier());
        assertEquals(0.5f, data.getCritChance());
        assertEquals(1.0f, data.getCritDamage());
        assertEquals(125.0f, data.getResonanceFrequency());
        assertNotNull(data.getCurrentStage());
    }

    @Test
    void parsesArrayStagesAndCapsThePublicStageCount() {
        StringBuilder json = new StringBuilder("{\"item\":\"minecraft:stick\",\"stages\":[");
        for (int i = 0; i < 8; i++) {
            if (i > 0) json.append(',');
            json.append("{\"element\":\"FIRE\"}");
        }
        json.append("]}");

        ElementalWeaponData data =
                ElementalWeaponData.fromJson(
                        JsonParser.parseString(json.toString()).getAsJsonObject());

        assertEquals(ElementalWeaponData.MAX_STAGES, data.getStages().size());
        assertEquals(5, data.getStages().get(5).getStageNumber());
        assertEquals(6, data.getStages().get(5).getDisplayStageNumber());
    }
}
