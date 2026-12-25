package com.auranite.abloom.component;

import com.auranite.abloom.util.IElementalType;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.HashMap;
import java.util.Map;

public class ElementalResistanceComponent {

    public static final String ELEMENT_RESISTANCE_KEY = "elemental_resistance_bonus";
    public static final String RESISTANCE_ENTRY_KEY = "resistance_entry";
    public static final String ELEMENT_TYPE_KEY = "element_type";
    public static final String RESISTANCE_VALUE_KEY = "resistance_value";

    private static final float MIN_RESISTANCE = -0.99f;
    private static final float MAX_RESISTANCE = 0.99f;

    private static void merge(CompoundTag root, Map<IElementalType, Float> values) {
        CompoundTag resistances = root.getCompound(ELEMENT_RESISTANCE_KEY);
        values.forEach((type, value) -> {
            if (type != null && value != null) {
                resistances.putFloat(type.name(), Math.clamp(value, MIN_RESISTANCE, MAX_RESISTANCE));
            }
        });
        root.put(ELEMENT_RESISTANCE_KEY, resistances);
    }

    public static CustomData createDefaultResistanceData(Map<IElementalType, Float> resistanceMap) {
        if (resistanceMap == null || resistanceMap.isEmpty()) return CustomData.EMPTY;
        return CustomData.EMPTY.update(tag -> merge(tag, resistanceMap));
    }

    public static ItemStack withResistance(ItemStack stack, IElementalType type, float resistance) {
        return type == null ? stack : withResistances(stack, Map.of(type, resistance));
    }

    public static ItemStack withResistances(ItemStack stack, Map<IElementalType, Float> resistanceMap) {
        if (stack == null || stack.isEmpty() || resistanceMap == null) return stack;
        var data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        stack.set(DataComponents.CUSTOM_DATA, data.update(tag -> merge(tag, resistanceMap)));
        return stack;
    }

    private static CompoundTag read(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? null : data.copyTag().getCompound(ELEMENT_RESISTANCE_KEY);
    }

    public static float getResistance(ItemStack stack, IElementalType type) {
        var values = read(stack);
        return values == null || type == null ? 0 : values.getFloat(type.name());
    }

    public static Map<IElementalType, Float> getAllResistances(ItemStack stack) {
        var result = new HashMap<IElementalType, Float>();
        var values = read(stack);
        if (values != null) {
            for (String name : values.getAllKeys()) {
                IElementalType.byName(name).ifPresent(type -> result.put(type, values.getFloat(name)));
            }
        }
        return result;
    }

    public static boolean hasResistance(ItemStack stack) {
        var values = read(stack);
        if (values == null) return false;
        for (String name : values.getAllKeys()) {
            if (values.getFloat(name) != 0 && IElementalType.byName(name).isPresent()) return true;
        }
        return false;
    }

    public static boolean hasResistance(ItemStack stack, IElementalType type) {
        return getResistance(stack, type) != 0;
    }

    public static ItemStack removeResistance(ItemStack stack) {
        return remove(stack, null);
    }

    public static ItemStack removeResistance(ItemStack stack, IElementalType type) {
        return type == null ? stack : remove(stack, type);
    }

    private static ItemStack remove(ItemStack stack, IElementalType type) {
        if (stack == null || stack.isEmpty()) return stack;
        var data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return stack;
        stack.set(DataComponents.CUSTOM_DATA, data.update(tag -> {
            var values = tag.getCompound(ELEMENT_RESISTANCE_KEY);
            if (type != null) values.remove(type.name());
            if (type == null || values.isEmpty()) tag.remove(ELEMENT_RESISTANCE_KEY);
        }));
        return stack;
    }
}
