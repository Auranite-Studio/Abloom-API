package com.auranite.abloom.datapack;

import com.auranite.abloom.AbloomMod;
import com.auranite.abloom.datapack.ElementalWeaponData.WeaponStage;
import com.auranite.abloom.registries.ElementalWeaponRegistry;
import com.auranite.abloom.util.ElementType;
import com.auranite.abloom.util.IElementalType;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

import java.util.Map;

/** Loads legacy single-element and multi-stage weapon definitions. */
public class ElementalWeaponProvider {
    public static final String DATAPACK_PATH = "elemental_weapons";

    public static void loadFromResources() {
        ElementalWeaponRegistry.clearDatapackRegistrations();
        DatapackJsonResources.loadFromMods(
                DATAPACK_PATH, (source, modId, json) -> registerWeapon(source, modId, json, false));
    }

    /** Reloads weapon definitions from the active server datapacks. */
    public static void loadFromResourceManager(ResourceManager resourceManager) {
        loadFromJsonResources(DatapackJsonResources.read(resourceManager, DATAPACK_PATH));
    }

    /** Replaces weapon registrations from parsed resource manager or network resources. */
    public static void loadFromJsonResources(Map<ResourceLocation, JsonElement> resources) {
        // Restore bundled defaults before applying the active overrides.
        loadFromResources();
        int loaded =
                DatapackJsonResources.loadDefinitions(
                        DATAPACK_PATH,
                        resources,
                        (source, modId, json) -> registerWeapon(source, modId, json, true));
        AbloomMod.LOGGER.info(
                "Loaded {} elemental weapon overrides from active datapacks ({} total registered)",
                loaded,
                ElementalWeaponRegistry.getRegisteredCount());
    }

    private static boolean registerWeapon(
            String source, String modId, JsonObject json, boolean replaceExisting) {
        ElementalWeaponData data = ElementalWeaponData.fromJson(json);
        var item = data.getItemResourceLocation();
        if (item.isEmpty()) {
            AbloomMod.LOGGER.warn("Invalid item location in {} (from mod {})", source, modId);
            return false;
        }

        ResourceLocation id = item.get();
        if (replaceExisting) {
            ElementalWeaponRegistry.removeDatapackWeapon(id);
        }

        var baseElement = data.getBaseElementType();
        if (baseElement.isEmpty()) {
            AbloomMod.LOGGER.warn("Missing base_element in {} (from mod {})", source, modId);
            return false;
        }
        ElementalWeaponRegistry.setDatapackBaseElement(id, baseElement.get());

        if (data.hasStages()) {
            for (WeaponStage stage : data.getStages()) {
                IElementalType element =
                        stage.getStageElementType()
                                .orElseGet(
                                        () -> {
                                            AbloomMod.LOGGER.warn(
                                                    "Invalid element type in stage {} of {} (from"
                                                            + " mod {}): {}, using PHYSICAL",
                                                    stage.getStageNumber(),
                                                    id,
                                                    modId,
                                                    stage.getStageElementString());
                                            return ElementType.PHYSICAL;
                                        });
                ElementalWeaponRegistry.registerDatapackWeaponWithStage(
                        id,
                        stage.getStageNumber(),
                        element,
                        stage.getAccumulationMultiplier(),
                        stage.getDamageMultiplier(),
                        data.getCritChance(),
                        data.getCritDamage(),
                        data.getResonanceFrequency());
            }
        } else {
            ElementalWeaponRegistry.registerDatapackWeapon(
                    id,
                    baseElement.get(),
                    data.getAccumulationMultiplier(),
                    data.getCritChance(),
                    data.getCritDamage(),
                    data.getResonanceFrequency());
        }
        AbloomMod.LOGGER.debug(
                "Registered elemental weapon {} with {} stages from mod {}",
                id,
                data.getStages().size(),
                modId);
        return true;
    }
}
