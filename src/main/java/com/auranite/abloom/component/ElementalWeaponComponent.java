package com.auranite.abloom.component;

import com.auranite.abloom.util.IElementalType;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.Optional;

public class ElementalWeaponComponent {

    public static final String ELEMENT_TYPE_KEY = "element_type";
    public static final String ACCUM_POINTS_KEY = "accum_points";
    public static final String CRIT_CHANCE_KEY = "crit_chance";
    public static final String CRIT_DAMAGE_KEY = "crit_damage";
    public static final String RESONANCE_FREQUENCY_KEY = "resonance_frequency";

    private static final CustomData EMPTY_DATA = CustomData.EMPTY;

    public static ItemStack withElement(ItemStack stack, IElementalType type) {
        return withElementAndAccum(stack, type, 1f, 0.0f, 0.0f);
    }

    public static ItemStack withElementAndAccum(
            ItemStack stack, IElementalType type, float accumPoints) {
        return withElementAndAccum(stack, type, accumPoints, 0.0f, 0.0f);
    }

    public static ItemStack withElementAndAccum(
            ItemStack stack,
            IElementalType type,
            float accumPoints,
            float critChance,
            float critDamage) {
        return withElementAndAccum(stack, type, accumPoints, critChance, critDamage, 0.0f);
    }

    public static ItemStack withElementAndAccum(
            ItemStack stack,
            IElementalType type,
            float accumPoints,
            float critChance,
            float critDamage,
            float resonanceFrequency) {
        if (stack == null || stack.isEmpty() || type == null) return stack;

        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, EMPTY_DATA);
        customData = customData.update(
                tag -> {
                    tag.putString(ELEMENT_TYPE_KEY, type.name());
                    tag.putFloat(ACCUM_POINTS_KEY, accumPoints);
                    tag.putFloat(CRIT_CHANCE_KEY, critChance);
                    tag.putFloat(CRIT_DAMAGE_KEY, critDamage);
                    tag.putFloat(RESONANCE_FREQUENCY_KEY, resonanceFrequency);
                });
        stack.set(DataComponents.CUSTOM_DATA, customData);

        return stack;
    }

    public record Stats(IElementalType element, float accumulation, float chance, float bonus, float frequency) {}

    private static final Stats EMPTY_STATS = new Stats(null, 1, 0, 0, 0);

    /** Read the stack once for a complete hit, including any per-stack crit modifiers. */
    public static Stats snapshot(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return EMPTY_STATS;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return EMPTY_STATS;
        var tag = data.copyTag();
        String name = tag.getString(ELEMENT_TYPE_KEY);
        return new Stats(name.isEmpty() ? null : IElementalType.byName(name).orElse(null),
                tag.getFloat(ACCUM_POINTS_KEY), tag.getFloat(CRIT_CHANCE_KEY),
                tag.getFloat(CRIT_DAMAGE_KEY), tag.getFloat(RESONANCE_FREQUENCY_KEY));
    }

    public static Optional<IElementalType> getElement(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return Optional.empty();

        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData == null) return Optional.empty();

        String typeName = customData.copyTag().getString(ELEMENT_TYPE_KEY);
        return Optional.ofNullable(IElementalType.byName(typeName).orElse(null));
    }

    public static float getAccumMultiplier(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 1.0f;

        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData == null) return 1.0f;

        return customData.copyTag().getFloat(ACCUM_POINTS_KEY);
    }

    public static float getCritChance(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 0.0f;

        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData == null) return 0.0f;

        return customData.copyTag().getFloat(CRIT_CHANCE_KEY);
    }

    public static float getCritDamage(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 0.0f;

        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData == null) return 0.0f;

        return customData.copyTag().getFloat(CRIT_DAMAGE_KEY);
    }

    public static float getResonanceFrequency(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 0.0f;

        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData == null) return 0.0f;

        return customData.copyTag().getFloat(RESONANCE_FREQUENCY_KEY);
    }

    public static boolean hasElement(ItemStack stack) {
        return getElement(stack).isPresent();
    }

    public static ItemStack removeElement(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return stack;

        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData != null) {
            customData = customData.update(
                    tag -> {
                        tag.remove(ELEMENT_TYPE_KEY);
                        tag.remove(ACCUM_POINTS_KEY);
                        tag.remove(CRIT_CHANCE_KEY);
                        tag.remove(CRIT_DAMAGE_KEY);
                        tag.remove(RESONANCE_FREQUENCY_KEY);
                    });
            stack.set(DataComponents.CUSTOM_DATA, customData);
        }

        return stack;
    }
}
