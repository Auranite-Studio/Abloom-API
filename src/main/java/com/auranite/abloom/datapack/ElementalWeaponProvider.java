package com.auranite.abloom.datapack;

import com.auranite.abloom.AbloomMod;
import com.auranite.abloom.registries.ElementalWeaponRegistry;
import com.google.gson.JsonElement;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

import java.util.LinkedHashMap;
import java.util.Map;

/** Loads legacy single-element and multi-stage weapon definitions. */
public class ElementalWeaponProvider {
    public static final String DATAPACK_PATH = "elemental_weapons";

    public static void loadFromResources() {
        loadFromJsonResources(null);
    }

    public static void loadFromResourceManager(ResourceManager resourceManager) {
        loadFromJsonResources(DatapackJsonResources.read(resourceManager, DATAPACK_PATH));
    }

    public static void loadFromJsonResources(Map<ResourceLocation, JsonElement> resources) {
        Map<ResourceLocation, ElementalWeaponData> definitions = new LinkedHashMap<>();
        DatapackJsonResources.DefinitionLoader loader = (source, modId, json) -> {
            var data = ElementalWeaponData.fromJson(json);
            var id = data.getItemResourceLocation();
            if (id.isEmpty() || data.getBaseElementType().isEmpty()) {
                AbloomMod.LOGGER.warn("Ignoring invalid weapon definition {} from {}", source, modId);
                return false;
            }
            definitions.put(id.get(), data);
            return true;
        };
        // Invalid or removed overrides must leave the bundled definition intact.
        DatapackJsonResources.loadFromMods(DATAPACK_PATH, loader);
        DatapackJsonResources.loadDefinitions(DATAPACK_PATH, resources, loader);
        ElementalWeaponRegistry.replaceDatapackWeapons(definitions);
    }
}
