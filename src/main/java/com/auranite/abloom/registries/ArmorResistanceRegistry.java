package com.auranite.abloom.registries;

import com.auranite.abloom.AbloomMod;
import com.auranite.abloom.util.IElementalType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.HashSet;
import java.util.Set;

public class ArmorResistanceRegistry {

    private static final Map<Item, Map<IElementalType, Float>> ARMOR_RESISTANCES = new WeakHashMap<>();
	private static final Map<ResourceLocation, Map<IElementalType, Float>> ARMOR_RESISTANCES_BY_ID = new WeakHashMap<>();
	private static final Map<ResourceLocation, Map<IElementalType, Float>> DATAPACK_ARMOR_RESISTANCES = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Set<ResourceLocation> BUILTIN_REGISTRATIONS = new HashSet<>();

    private ArmorResistanceRegistry() {}

    public static void registerArmor(Item item, Map<IElementalType, Float> resistanceMap) {
        if (item == null || resistanceMap == null || resistanceMap.isEmpty()) return;
        
        // Check for duplicates
        if (ARMOR_RESISTANCES.containsKey(item)) {
            AbloomMod.LOGGER.warn("Armor {} already registered, skipping duplicate registration", item.getDescriptionId());
            return;
        }
        
        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(item);
        if (ARMOR_RESISTANCES_BY_ID.containsKey(itemId)) {
            AbloomMod.LOGGER.warn("Armor {} already registered by ID, skipping duplicate registration", itemId);
            return;
        }
        
        Map<IElementalType, Float> clampedMap = new HashMap<>();
        for (Map.Entry<IElementalType, Float> entry : resistanceMap.entrySet()) {
            if (entry.getKey() != null && entry.getValue() != null) {
                float clampedValue = Math.max(-0.99f, Math.min(0.99f, entry.getValue()));
                clampedMap.put(entry.getKey(), clampedValue);
            }
        }
        
        ARMOR_RESISTANCES.put(item, clampedMap);
        ARMOR_RESISTANCES_BY_ID.put(itemId, clampedMap);
        AbloomMod.LOGGER.debug("Registered armor resistance: {} → {}", 
            item.getDescriptionId(), clampedMap);
    }

    public static void registerArmor(Item item, IElementalType type, float resistance) {
        if (item == null || type == null) return;
        registerArmor(item, Map.of(type, resistance));
    }

    /**
     * Register armor from datapack (builtin)
     */
	public static void registerBuiltinArmor(ResourceLocation itemLocation, Map<IElementalType, Float> resistanceMap) {
        if (itemLocation == null || resistanceMap == null || resistanceMap.isEmpty()) return;
        
        // Check for conflicts
        if (BUILTIN_REGISTRATIONS.contains(itemLocation)) {
            AbloomMod.LOGGER.warn("Duplicate builtin registration for {}: skipping", itemLocation);
            return;
        }
        
        // Clamp values
        Map<IElementalType, Float> clampedMap = new HashMap<>();
        for (Map.Entry<IElementalType, Float> entry : resistanceMap.entrySet()) {
            if (entry.getKey() != null && entry.getValue() != null) {
                float clampedValue = Math.max(-0.99f, Math.min(0.99f, entry.getValue()));
                clampedMap.put(entry.getKey(), clampedValue);
            }
        }
        
        // Try to get the item from registry
        var optionalItem = BuiltInRegistries.ITEM.getOptional(itemLocation);
        if (optionalItem.isPresent()) {
            Item item = optionalItem.get();
            registerArmor(item, clampedMap);
            BUILTIN_REGISTRATIONS.add(itemLocation);
            ARMOR_RESISTANCES_BY_ID.put(itemLocation, clampedMap);
            AbloomMod.LOGGER.info("Registered builtin armor resistance: {} → {}", 
                itemLocation, clampedMap);
        } else {
            AbloomMod.LOGGER.warn("Item not found for builtin registration: {}", itemLocation);
        }
    }

	/** Registers armor values from the active datapack set, replacing the previous reload's value. */
	public static void registerDatapackArmor(ResourceLocation itemLocation, Map<IElementalType, Float> resistanceMap) {
		if (itemLocation == null || resistanceMap == null || resistanceMap.isEmpty()) return;
		Map<IElementalType, Float> clampedMap = new HashMap<>();
		for (Map.Entry<IElementalType, Float> entry : resistanceMap.entrySet()) {
			if (entry.getKey() != null && entry.getValue() != null) {
				clampedMap.put(entry.getKey(), Math.max(-0.99f, Math.min(0.99f, entry.getValue())));
			}
		}
		DATAPACK_ARMOR_RESISTANCES.put(itemLocation, Map.copyOf(clampedMap));
	}

	public static void clearDatapackRegistrations() {
		DATAPACK_ARMOR_RESISTANCES.clear();
	}

	public static Map<IElementalType, Float> getResistances(ItemStack stack) {
		if (stack == null || stack.isEmpty()) return Map.of();
		ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
		Map<IElementalType, Float> datapackValues = DATAPACK_ARMOR_RESISTANCES.get(itemId);
		return datapackValues != null ? datapackValues : ARMOR_RESISTANCES.getOrDefault(stack.getItem(), Map.of());
    }

	public static Map<IElementalType, Float> getResistancesById(ResourceLocation itemLocation) {
		if (itemLocation == null) return Map.of();
		Map<IElementalType, Float> datapackValues = DATAPACK_ARMOR_RESISTANCES.get(itemLocation);
		return datapackValues != null ? datapackValues : ARMOR_RESISTANCES_BY_ID.getOrDefault(itemLocation, Map.of());
    }

    public static float getResistance(ItemStack stack, IElementalType type) {
        if (stack == null || stack.isEmpty() || type == null) return 0.0f;
        Map<IElementalType, Float> resistances = getResistances(stack);
        return resistances.getOrDefault(type, 0.0f);
    }

	public static boolean isBuiltinRegistered(ResourceLocation itemLocation) {
		return BUILTIN_REGISTRATIONS.contains(itemLocation) || DATAPACK_ARMOR_RESISTANCES.containsKey(itemLocation);
    }

    public static boolean hasResistances(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        return !getResistances(stack).isEmpty();
    }

    public static void clear() {
        ARMOR_RESISTANCES.clear();
        ARMOR_RESISTANCES_BY_ID.clear();
		BUILTIN_REGISTRATIONS.clear();
		clearDatapackRegistrations();
    }

    public static int getRegisteredCount() {
        Set<ResourceLocation> ids = new HashSet<>(ARMOR_RESISTANCES_BY_ID.keySet());
        ids.addAll(DATAPACK_ARMOR_RESISTANCES.keySet());
        return ids.size();
    }
    
    /**
     * Get all registered armor resistances by item location
     */
	public static Map<ResourceLocation, Map<IElementalType, Float>> getAllRegisteredResistances() {
		Map<ResourceLocation, Map<IElementalType, Float>> result = new java.util.HashMap<>(ARMOR_RESISTANCES_BY_ID);
		DATAPACK_ARMOR_RESISTANCES.forEach((id, values) -> {
			result.put(id, values);
		});
		return result;
    }
}
