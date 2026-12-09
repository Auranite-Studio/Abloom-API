package com.auranite.abloom.datapack;

import com.auranite.abloom.AbloomMod;
import com.auranite.abloom.util.IElementalType;
import com.auranite.abloom.registries.ElementalWeaponRegistry;
import com.auranite.abloom.datapack.ElementalWeaponData.WeaponStage;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.neoforged.fml.ModList;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

/**
 * Loads elemental weapon configurations from datapack JSON files.
 * Supports both legacy single-element format and new multi-stage attack format.
 */
public class ElementalWeaponProvider {

    public static final String DATAPACK_PATH = "elemental_weapons";

    public static void loadFromResources() {
        ElementalWeaponRegistry.clearDatapackRegistrations();
        var modList = ModList.get();

        AtomicInteger totalLoadedCount = new AtomicInteger();

        for (var modInfo : modList.getMods()) {
            String modId = modInfo.getModId();
            var modFileInfo = modList.getModFileById(modId);
            if (modFileInfo == null) {
                continue;
            }

            var modFile = modFileInfo.getFile();
            Path rootPath = modFile.getSecureJar().getRootPath();

            // Look for files in data/{modid}/elemental_weapons/
            Path weaponsDir = rootPath.resolve("data/" + modId + "/" + DATAPACK_PATH);

            if (!Files.exists(weaponsDir)) {
                continue;
            }

            AtomicInteger loadedCount = new AtomicInteger();

            try (Stream<Path> paths = Files.walk(weaponsDir)) {
                paths.filter(Files::isRegularFile)
                        .filter(p -> p.toString().endsWith(".json"))
                        .forEach(path -> {
                            try {
                                String jsonContent = Files.readString(path, StandardCharsets.UTF_8);
                                String sourcePath = rootPath.relativize(path).toString().replace('\\', '/');

                                loadWeaponFromJson(sourcePath, jsonContent, loadedCount, modId, false);
                            } catch (IOException e) {
                                AbloomMod.LOGGER.error("Failed to read elemental weapon from {}", path, e);
                            }
                        });
            } catch (IOException e) {
                AbloomMod.LOGGER.error("Failed to scan directory for elemental weapons in mod {}", modId, e);
            }

            if (loadedCount.get() > 0) {
                AbloomMod.LOGGER.info("Loaded {} elemental weapons from mod '{}'", loadedCount.get(), modId);
                totalLoadedCount.addAndGet(loadedCount.get());
            }
        }

        AbloomMod.LOGGER.info("Total: Loaded {} elemental weapons from all mods", totalLoadedCount.get());
    }

    /** Reloads weapon definitions from the active server datapacks. */
    public static void loadFromResourceManager(ResourceManager resourceManager) {
        Map<ResourceLocation, JsonElement> resources = new LinkedHashMap<>();
        for (var entry : resourceManager.listResources(DATAPACK_PATH, id -> id.getPath().endsWith(".json")).entrySet()) {
            ResourceLocation id = entry.getKey();
            Resource resource = entry.getValue();
            try (var reader = resource.openAsReader()) {
                resources.put(id, JsonParser.parseReader(reader));
            } catch (Exception e) {
                AbloomMod.LOGGER.error("Failed to read elemental weapon datapack resource {}", id, e);
            }
        }
        loadFromJsonResources(resources);
    }

    /** Replaces weapon registrations from a parsed set of resource manager or network resources. */
    public static void loadFromJsonResources(Map<ResourceLocation, JsonElement> resources) {
        // Restore the bundled mod defaults first. ResourceManager does not necessarily expose
        // mod-provided data through this listener on every reload, and an empty world datapack
        // must never erase the weapons loaded during common setup.
        loadFromResources();
        AtomicInteger loadedCount = new AtomicInteger();
        if (resources != null) {
            resources.forEach((id, json) -> loadWeaponFromJson(
                    id.toString(), json.toString(), loadedCount, id.getNamespace(), true));
        }
        AbloomMod.LOGGER.info("Loaded {} elemental weapon overrides from active datapacks ({} total registered)",
                loadedCount.get(), ElementalWeaponRegistry.getRegisteredCount());
    }

    private static void loadWeaponFromJson(String sourcePath, String jsonContent, AtomicInteger loadedCount,
            String modId, boolean replaceExisting) {
        try {
            JsonObject jsonObject = JsonParser.parseString(jsonContent).getAsJsonObject();

            // Parse using the new ElementalWeaponData class which supports stages
            ElementalWeaponData weaponData = ElementalWeaponData.fromJson(jsonObject);

            var itemLocation = weaponData.getItemResourceLocation();
            if (!itemLocation.isPresent()) {
                AbloomMod.LOGGER.warn("Invalid item location in {} (from mod {})", sourcePath, modId);
                return;
            }

            ResourceLocation location = itemLocation.get();
            if (replaceExisting) {
                ElementalWeaponRegistry.removeDatapackWeapon(location);
            }

            // Determine the base element for tooltip display
            Optional<IElementalType> baseElementOpt = weaponData.getBaseElementType();
            if (!baseElementOpt.isPresent()) {
                AbloomMod.LOGGER.warn("Missing base_element in {} (from mod {})", sourcePath, modId);
                return;
            }
            IElementalType baseElement = baseElementOpt.get();
            ElementalWeaponRegistry.setDatapackBaseElement(location, baseElement);

            // Handle multi-stage weapons
            if (weaponData.hasStages()) {
                List<WeaponStage> stages = weaponData.getStages();

                AbloomMod.LOGGER.info("Loading multi-stage weapon: {} ({} stages) from mod {}",
                        location, stages.size(), modId);

                for (WeaponStage stage : stages) {
                    Optional<IElementalType> stageElementOpt = stage.getStageElementType();
                    if (!stageElementOpt.isPresent()) {
                        AbloomMod.LOGGER.warn("Invalid element type in stage {} of {} (from mod {}): {}, using PHYSICAL",
                                stage.getStageNumber(), location, modId, stage.getStageElementString());
                        stageElementOpt = Optional.of(com.auranite.abloom.util.ElementType.PHYSICAL);
                    }
                    IElementalType stageElement = stageElementOpt.get();

                    // Register each stage separately with its element, accumulation, and damage multiplier
                    ElementalWeaponRegistry.registerDatapackWeaponWithStage(
                            location,
                            stage.getStageNumber(),
                            stageElement,
                            stage.getAccumulationMultiplier(),
                            stage.getDamageMultiplier(),
                            weaponData.getCritChance(),
                            weaponData.getCritDamage(),
                            weaponData.getResonanceFrequency()
                    );
                }

                loadedCount.getAndIncrement();
                AbloomMod.LOGGER.debug("Registered multi-stage elemental weapon: {} with {} stages from mod {}",
                        location, stages.size(), modId);
            } else {
                // Legacy single-element format
                IElementalType elementType = baseElement;

                ElementalWeaponRegistry.registerDatapackWeapon(
                        location,
                        elementType,
                        weaponData.getAccumulationMultiplier(),
                        weaponData.getCritChance(),
                        weaponData.getCritDamage(),
                        weaponData.getResonanceFrequency()
                );

                loadedCount.getAndIncrement();
                AbloomMod.LOGGER.debug("Registered elemental weapon: {} (multiplier: {}, crit: {:.0f}%/{:.0f}%, rf: {}) from mod {}",
                        location, elementType.getDisplayName(),
                        weaponData.getCritChance() * 100, weaponData.getCritDamage() * 100, weaponData.getResonanceFrequency(), modId);
            }
        } catch (Exception e) {
            AbloomMod.LOGGER.error("Failed to load elemental weapon from {} (from mod {})", sourcePath, modId, e);
        }
    }

}
