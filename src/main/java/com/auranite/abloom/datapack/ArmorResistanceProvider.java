package com.auranite.abloom.datapack;

import com.auranite.abloom.AbloomMod;
import com.auranite.abloom.registries.ArmorResistanceRegistry;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

import java.util.Map;

public class ArmorResistanceProvider {
    public static final String DATAPACK_PATH = "armor_resistances";

    public static void loadFromResources() {
        ArmorResistanceRegistry.clearDatapackRegistrations();
        DatapackJsonResources.loadFromMods(DATAPACK_PATH, ArmorResistanceProvider::registerArmor);
    }

    /** Reloads armor resistance definitions from the active server datapacks. */
    public static void loadFromResourceManager(ResourceManager resourceManager) {
        loadFromJsonResources(DatapackJsonResources.read(resourceManager, DATAPACK_PATH));
    }

    /**
     * Replaces armor resistance registrations from parsed resource manager or network resources.
     */
    public static void loadFromJsonResources(Map<ResourceLocation, JsonElement> resources) {
        ArmorResistanceRegistry.clearDatapackRegistrations();
        int loaded =
                DatapackJsonResources.loadDefinitions(
                        DATAPACK_PATH, resources, ArmorResistanceProvider::registerArmor);
        AbloomMod.LOGGER.info(
                "Loaded {} armor resistance configurations from active datapacks", loaded);
    }

    private static boolean registerArmor(String source, String modId, JsonObject json) {
        ArmorResistanceData data = ArmorResistanceData.fromJson(json);
        ResourceLocation item = ResourceLocation.parse(data.getItem());
        if (data.getResistances().isEmpty()) {
            AbloomMod.LOGGER.warn("No valid resistances found in {} (from mod {})", source, modId);
            return false;
        }

        ArmorResistanceRegistry.registerDatapackArmor(item, data.getResistances());
        AbloomMod.LOGGER.debug(
                "Registered armor resistance: {} -> {} from mod {}",
                item,
                data.getResistances(),
                modId);
        return true;
    }
}
