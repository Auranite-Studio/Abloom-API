package com.auranite.abloom.datapack;

import com.auranite.abloom.AbloomMod;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.neoforged.fml.ModList;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;

/** Reads JSON definitions from mod files and active datapacks. */
public final class DatapackJsonResources {
    private DatapackJsonResources() {}

    public static Map<ResourceLocation, JsonElement> read(
            ResourceManager resourceManager, String directory) {
        Map<ResourceLocation, JsonElement> resources = new LinkedHashMap<>();
        for (var entry :
                resourceManager
                        .listResources(directory, id -> id.getPath().endsWith(".json"))
                        .entrySet()) {
            try (var reader = entry.getValue().openAsReader()) {
                resources.put(entry.getKey(), JsonParser.parseReader(reader));
            } catch (IOException | RuntimeException e) {
                AbloomMod.LOGGER.error(
                        "Failed to read {} datapack resource {}", directory, entry.getKey(), e);
            }
        }
        return resources;
    }

    static void loadFromMods(String directory, DefinitionLoader loader) {
        var modList = ModList.get();
        int total = 0;
        for (var modInfo : modList.getMods()) {
            String modId = modInfo.getModId();
            var modFile = modList.getModFileById(modId);
            if (modFile == null) {
                continue;
            }

            var root = modFile.getFile().getSecureJar().getRootPath();
            var definitions = root.resolve("data/" + modId + "/" + directory);
            if (!Files.exists(definitions)) {
                continue;
            }

            int loaded = 0;
            try (var paths = Files.walk(definitions)) {
                var files =
                        paths.filter(Files::isRegularFile)
                                .filter(path -> path.toString().endsWith(".json"))
                                .iterator();
                while (files.hasNext()) {
                    var file = files.next();
                    String source = root.relativize(file).toString().replace('\\', '/');
                    try {
                        JsonElement json = JsonParser.parseString(Files.readString(file));
                        if (loader.load(source, modId, json.getAsJsonObject())) {
                            loaded++;
                        }
                    } catch (IOException | RuntimeException e) {
                        AbloomMod.LOGGER.error(
                                "Failed to load {} from {} (mod {})", directory, source, modId, e);
                    }
                }
            } catch (IOException | UncheckedIOException e) {
                AbloomMod.LOGGER.error(
                        "Failed to scan {} resources in mod {}", directory, modId, e);
            }
            if (loaded > 0) {
                AbloomMod.LOGGER.info(
                        "Loaded {} {} definitions from mod '{}'", loaded, directory, modId);
                total += loaded;
            }
        }
        AbloomMod.LOGGER.info("Loaded {} {} definitions from all mods", total, directory);
    }

    static int loadDefinitions(
            String directory,
            Map<ResourceLocation, JsonElement> resources,
            DefinitionLoader loader) {
        if (resources == null) {
            return 0;
        }

        int loaded = 0;
        for (var entry : resources.entrySet()) {
            ResourceLocation id = entry.getKey();
            try {
                if (loader.load(
                        id.toString(), id.getNamespace(), entry.getValue().getAsJsonObject())) {
                    loaded++;
                }
            } catch (RuntimeException e) {
                AbloomMod.LOGGER.error("Failed to load {} from {}", directory, id, e);
            }
        }
        return loaded;
    }

    @FunctionalInterface
    interface DefinitionLoader {
        boolean load(String source, String modId, JsonObject json);
    }
}
