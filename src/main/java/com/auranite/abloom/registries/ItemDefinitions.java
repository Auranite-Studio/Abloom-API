package com.auranite.abloom.registries;

import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** A reload replaces only the datapack layer. Readers always see a complete item definition. */
final class ItemDefinitions<T> {
    final Map<ResourceLocation, T> registered = new ConcurrentHashMap<>();
    private volatile Map<ResourceLocation, T> datapack = new ConcurrentHashMap<>();

    T get(ResourceLocation id) {
        if (id == null) return null;
        T value = datapack.get(id);
        return value != null ? value : registered.get(id);
    }

    Map<ResourceLocation, T> datapack() {
        return datapack;
    }

    void replace(Map<ResourceLocation, T> definitions) {
        datapack = new ConcurrentHashMap<>(definitions);
    }

    Map<ResourceLocation, T> snapshot() {
        Map<ResourceLocation, T> result = new HashMap<>(registered);
        result.putAll(datapack);
        return result;
    }
}
