package com.auranite.abloom.datapack;

import com.auranite.abloom.AbloomMod;
import com.auranite.abloom.registries.CustomElementRegistry;
import com.google.gson.JsonElement;

import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Loads custom elemental type definitions from datapack JSON files.
 *
 * <p>Searches for files in {@code data/{modid}/elemental_types/} directory within each mod's
 * resources. Each JSON file defines one custom element type.
 *
 * <p>Example JSON format:
 *
 * <pre>{@code
 * {
 *   "element_id": "yourmod:custom_element",
 *   "override_damage_types": ["yourmod:custom_element_damage_source", "minecraft:generic"],
 *   "color": 2891628,
 *   "element_translation_key": "element.yourmod.custom",
 *   "resonance_translation_key": "resonance_text.yourmod.custom",
 *   "base_element": "FIRE",
 *   "can_resonance_accumulation": true,
 *   "resonance_dmg_multiplier": 2.0,
 *   "dispersion_bonus": 0.25,
 *   "resonance_effect": {
 *     "effect": "yourmod:custom_resonance_effect",
 *     "config": {
 *       "duration": 100,
 *       "amplifier": 0
 *     }
 *   }
 * }
 * }</pre>
 */
public class CustomElementProvider {

    public static final String DATAPACK_PATH = "elemental_types";

    /** Startup only. World packs and network snapshots cannot change the attribute registry. */
    public static Set<ResourceLocation> attributeOwnersFromMods() {
        Set<ResourceLocation> owners = new LinkedHashSet<>();
        DatapackJsonResources.loadFromMods(DATAPACK_PATH, (source, modId, json) -> {
            var flag = json.get("register_attributes");
            if (flag == null || flag.isJsonNull()) return false;
            if (!flag.isJsonPrimitive() || !flag.getAsJsonPrimitive().isBoolean()) {
                throw new IllegalArgumentException("register_attributes must be a boolean");
            }
            if (!flag.getAsBoolean()) return false;
            var data = CustomElementData.fromJson(json);
            if (data.baseElement() != null && !data.baseElement().isBlank()) return false;
            return owners.add(data.elementId());
        });
        return owners;
    }

    /**
     * Loads all custom elemental types from all mod resources. Should be called during mod
     * initialization.
     */
    public static void loadFromResources() {
        List<CustomElementData> definitions = new ArrayList<>();
        DatapackJsonResources.loadFromMods(DATAPACK_PATH,
                (source, modId, json) -> definitions.add(CustomElementData.fromJson(json)));
        CustomElementRegistry.replaceDatapackElements(definitions);
    }

    public static void loadFromJsonResources(Map<ResourceLocation, JsonElement> resources) {
        List<CustomElementData> definitions = new ArrayList<>();
        DatapackJsonResources.loadDefinitions(DATAPACK_PATH, resources,
                (source, modId, json) -> definitions.add(CustomElementData.fromJson(json)));
        CustomElementRegistry.replaceDatapackElements(definitions);
        AbloomMod.LOGGER.debug("Loaded {} custom elements", definitions.size());
    }
}
