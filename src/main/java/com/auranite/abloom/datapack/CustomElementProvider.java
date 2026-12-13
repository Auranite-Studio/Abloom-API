package com.auranite.abloom.datapack;

import com.auranite.abloom.AbloomMod;
import com.auranite.abloom.registries.CustomElementRegistry;
import com.auranite.abloom.util.ElementType;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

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

    /**
     * Loads all custom elemental types from all mod resources. Should be called during mod
     * initialization.
     */
    public static void loadFromResources() {
        CustomElementRegistry.clearDatapackElements();
        DatapackJsonResources.loadFromMods(
                DATAPACK_PATH, CustomElementProvider::loadElementFromJson);
    }

    /** Loads custom element definitions from the active server datapack resource manager. */
    public static void loadFromJsonResources(Map<ResourceLocation, JsonElement> resources) {
        List<CustomElementData> definitions = new ArrayList<>();
        DatapackJsonResources.loadDefinitions(
                DATAPACK_PATH,
                resources,
                (source, modId, json) -> definitions.add(CustomElementData.fromJson(json)));
        CustomElementRegistry.replaceDatapackElements(definitions);
        AbloomMod.LOGGER.info(
                "Loaded {} custom element types from active datapacks", definitions.size());
    }

    private static boolean loadElementFromJson(
            String sourcePath, String modId, JsonObject jsonObject) {
        try {
            CustomElementData elementData = CustomElementData.fromJson(jsonObject);

            // Validate element_id
            ResourceLocation elementId = elementData.elementId();
            if (elementId == null) {
                AbloomMod.LOGGER.warn("Missing element_id in {} (from mod {})", sourcePath, modId);
                return false;
            }

            // Generate enum-style name and damage type ID
            String elementName = elementData.getRegistryName();
            String damageTypeId = elementData.getDamageTypeId();

            // Register the custom element type
            boolean registered =
                    ElementType.registerDatapackCustomElementType(
                            elementName,
                            damageTypeId,
                            elementData.getDisplayName(),
                            elementData.getRawElementTranslationKey(),
                            elementData.getRawResonanceTranslationKey(),
                            elementData.baseElement());

            if (!registered) {
                AbloomMod.LOGGER.warn(
                        "Duplicate custom element type '{}' in {} (from mod {}), skipping",
                        elementName,
                        sourcePath,
                        modId);
                return false;
            }

            // Register element data with CustomElementRegistry for runtime lookup
            CustomElementRegistry.registerDatapack(elementData);

            // Register override damage types if present
            ResourceLocation[] overrideDamageTypes = elementData.overrideDamageTypes();
            if (overrideDamageTypes != null && overrideDamageTypes.length > 0) {
                AbloomMod.LOGGER.debug(
                        "Registered {} override damage types for element '{}' from mod {}",
                        overrideDamageTypes.length,
                        elementName,
                        modId);
                for (ResourceLocation damageType : overrideDamageTypes) {
                    AbloomMod.LOGGER.debug("  - {}", damageType);
                }
            }

            // Log element configuration
            AbloomMod.LOGGER.info(
                    "Loaded custom element '{}' (color: 0x{:06X}, base_element: {}, resonance: {},"
                            + " multiplier: {:.1f}) from mod {}",
                    elementName,
                    elementData.color() & 0xFFFFFF,
                    elementData.baseElement() != null ? elementData.baseElement() : "none",
                    elementData.canResonanceAccumulation(),
                    elementData.resonanceDmgMultiplier(),
                    modId);

            // Log resonance effect if present
            if (elementData.resonanceEffect() != null) {
                CustomElementData.ResonanceEffectConfig resonanceEffect =
                        elementData.resonanceEffect();
                AbloomMod.LOGGER.info(
                        "  Resonance effect: {} (duration: {} ticks, amplifier: {})",
                        resonanceEffect.effect(),
                        resonanceEffect.duration(),
                        resonanceEffect.amplifier());
            }

            return true;
        } catch (Exception e) {
            AbloomMod.LOGGER.error(
                    "Failed to load custom element from {} (from mod {})", sourcePath, modId, e);
            return false;
        }
    }
}
