package com.auranite.abloom.datapack;

import com.auranite.abloom.AbloomMod;
import com.auranite.abloom.registries.ArmorResistanceRegistry;
import com.auranite.abloom.util.IElementalType;
import com.google.gson.JsonElement;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

import java.util.LinkedHashMap;
import java.util.Map;

public class ArmorResistanceProvider {
    public static final String DATAPACK_PATH = "armor_resistances";

    public static void loadFromResources() {
        loadFromJsonResources(null);
    }

    public static void loadFromResourceManager(ResourceManager resourceManager) {
        loadFromJsonResources(DatapackJsonResources.read(resourceManager, DATAPACK_PATH));
    }

    public static void loadFromJsonResources(Map<ResourceLocation, JsonElement> resources) {
        Map<ResourceLocation, Map<IElementalType, Float>> definitions = new LinkedHashMap<>();
        DatapackJsonResources.DefinitionLoader loader = (source, modId, json) -> {
            var data = ArmorResistanceData.fromJson(json);
            var id = data.getItemResourceLocation();
            if (id.isEmpty() || data.getResistances().isEmpty()) {
                AbloomMod.LOGGER.warn("Ignoring invalid armor definition {} from {}", source, modId);
                return false;
            }
            definitions.put(id.get(), data.getResistances());
            return true;
        };
        if (resources == null) DatapackJsonResources.loadFromMods(DATAPACK_PATH, loader);
        DatapackJsonResources.loadDefinitions(DATAPACK_PATH, resources, loader);
        ArmorResistanceRegistry.replaceDatapackArmor(definitions);
    }
}
