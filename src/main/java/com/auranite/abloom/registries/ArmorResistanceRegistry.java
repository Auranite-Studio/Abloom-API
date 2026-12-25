package com.auranite.abloom.registries;

import com.auranite.abloom.AbloomMod;
import com.auranite.abloom.util.IElementalType;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class ArmorResistanceRegistry {

    private static final ItemDefinitions<Map<IElementalType, Float>> ARMOR = new ItemDefinitions<>();
    private static final Set<ResourceLocation> BUILTIN_REGISTRATIONS = ConcurrentHashMap.newKeySet();

    private ArmorResistanceRegistry() {}

    public static void registerArmor(Item item, Map<IElementalType, Float> resistanceMap) {
        if (item == null || resistanceMap == null || resistanceMap.isEmpty()) return;

        // Check for duplicates
        var id = BuiltInRegistries.ITEM.getKey(item);
        if (ARMOR.registered.putIfAbsent(id, clampResistances(resistanceMap)) != null) {
            AbloomMod.LOGGER.warn("Armor {} already registered, skipping duplicate registration", id);
        }
    }

    public static void registerArmor(Item item, IElementalType type, float resistance) {
        if (item == null || type == null) return;
        registerArmor(item, Map.of(type, resistance));
    }

    /** Register armor from datapack (builtin) */
    public static void registerBuiltinArmor(
            ResourceLocation itemLocation, Map<IElementalType, Float> resistanceMap) {
        if (itemLocation == null || resistanceMap == null || resistanceMap.isEmpty()) return;

        // Check for conflicts
        if (!BuiltInRegistries.ITEM.containsKey(itemLocation)) {
            AbloomMod.LOGGER.warn("Unknown builtin armor {}", itemLocation);
        } else if (BUILTIN_REGISTRATIONS.add(itemLocation)) {
            ARMOR.registered.putIfAbsent(itemLocation, clampResistances(resistanceMap));
        }
    }

    public static void replaceDatapackArmor(Map<ResourceLocation, Map<IElementalType, Float>> values) {
        Map<ResourceLocation, Map<IElementalType, Float>> result = new HashMap<>();
        values.forEach((id, data) -> result.put(id, clampResistances(data)));
        ARMOR.replace(result);
    }

    public static void registerDatapackArmor(
            ResourceLocation itemLocation, Map<IElementalType, Float> resistanceMap) {
        if (itemLocation == null || resistanceMap == null || resistanceMap.isEmpty()) return;
        ARMOR.datapack().put(itemLocation, clampResistances(resistanceMap));
    }

    private static Map<IElementalType, Float> clampResistances(
            Map<IElementalType, Float> resistanceMap) {
        Map<IElementalType, Float> clampedMap = new HashMap<>();
        for (Map.Entry<IElementalType, Float> entry : resistanceMap.entrySet()) {
            if (entry.getKey() != null && entry.getValue() != null) {
                clampedMap.put(entry.getKey(), Math.max(-0.99f, Math.min(0.99f, entry.getValue())));
            }
        }
        return Map.copyOf(clampedMap);
    }

    public static void clearDatapackRegistrations() {
        ARMOR.replace(Map.of());
    }

    public static Map<IElementalType, Float> getResistances(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return Map.of();
        return getResistancesById(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    public static Map<IElementalType, Float> getResistancesById(ResourceLocation itemLocation) {
        var data = ARMOR.get(itemLocation);
        return data == null ? Map.of() : data;
    }

    public static float getResistance(ItemStack stack, IElementalType type) {
        if (stack == null || stack.isEmpty() || type == null) return 0.0f;
        Map<IElementalType, Float> resistances = getResistances(stack);
        return resistances.getOrDefault(type, 0.0f);
    }

    public static boolean isBuiltinRegistered(ResourceLocation itemLocation) {
        return BUILTIN_REGISTRATIONS.contains(itemLocation)
                || ARMOR.datapack().containsKey(itemLocation);
    }

    public static boolean hasResistances(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        return !getResistances(stack).isEmpty();
    }

    public static void clear() {
        ARMOR.registered.clear();
        BUILTIN_REGISTRATIONS.clear();
        clearDatapackRegistrations();
    }

    public static int getRegisteredCount() {
        return ARMOR.snapshot().size();
    }

    public static Map<ResourceLocation, Map<IElementalType, Float>> getAllRegisteredResistances() {
        return ARMOR.snapshot();
    }
}
