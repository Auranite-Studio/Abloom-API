package com.auranite.abloom.handler;

import com.auranite.abloom.AbloomMod;
import com.auranite.abloom.component.ElementalWeaponComponent;
import com.auranite.abloom.registries.CustomElementRegistry;
import com.auranite.abloom.registries.ElementalProjectileRegistry;
import com.auranite.abloom.registries.ElementalWeaponRegistry;
import com.auranite.abloom.util.ElementType;
import com.auranite.abloom.util.ElementalWeaponUtils;
import com.auranite.abloom.util.IElementalType;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Resolves source, item and enchantment elements without advancing weapon stages. */
final class ElementTypeResolver {
    static final Map<ResourceLocation, IElementalType> ENCHANTMENT_ELEMENT_MAP =
            new ConcurrentHashMap<>();

    private ElementTypeResolver() {}

    static void initEnchantmentElementMapping() {
        ENCHANTMENT_ELEMENT_MAP.put(
                ResourceLocation.withDefaultNamespace("fire_aspect"), ElementType.FIRE);
        ENCHANTMENT_ELEMENT_MAP.put(
                ResourceLocation.withDefaultNamespace("flame"), ElementType.FIRE);
    }

    static IElementalType getEffectiveElementType(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        IElementalType override = getOverrideFromStack(stack);
        return override != null ? override : ElementalWeaponUtils.getElementType(stack);
    }

    static IElementalType getOverrideFromEnchantments(LivingEntity attacker) {
        if (attacker == null) return null;
        IElementalType override = getOverrideFromStack(attacker.getMainHandItem());
        return override != null ? override : getOverrideFromStack(attacker.getOffhandItem());
    }

    static IElementalType getOverrideFromStack(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        for (var entry : stack.getEnchantments().entrySet()) {
            ResourceLocation enchantmentId =
                    entry.getKey().unwrapKey().map(ResourceKey::location).orElse(null);
            if (enchantmentId != null) {
                IElementalType type = ENCHANTMENT_ELEMENT_MAP.get(enchantmentId);
                if (type != null) {
                    AbloomMod.LOGGER.debug(
                            "Enchantment override: {} (level {}) on {} -> {}",
                            enchantmentId,
                            entry.getIntValue(),
                            stack.getHoverName(),
                            type);
                    return type;
                }
            }
        }
        return null;
    }

    static IElementalType getElementTypeFromItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        return ElementalWeaponComponent.getElement(stack)
                .orElseGet(() -> ElementalWeaponRegistry.getRegisteredElementType(stack));
    }

    private static final ElementalWeaponRegistry.WeaponData NO_WEAPON =
            new ElementalWeaponRegistry.WeaponData(null, 0, 0, 0, 0);

    static ElementalWeaponRegistry.WeaponData weaponStats(LivingEntity attacker) {
        ItemStack stack = attacker == null ? ItemStack.EMPTY : attacker.getMainHandItem();
        if (stack.isEmpty()) return NO_WEAPON;
        var component = ElementalWeaponComponent.snapshot(stack);
        var registered = ElementalWeaponRegistry.getWeaponData(stack);
        if (registered == null) registered = NO_WEAPON;
        boolean hasElement = component.element() != null;
        return new ElementalWeaponRegistry.WeaponData(
                hasElement ? component.element() : registered.type(),
                hasElement ? component.accumulation() : registered.accumulationMultiplier(),
                component.chance() + registered.critChance(),
                component.bonus() + registered.critDamage(),
                component.frequency() + registered.resonanceFrequency());
    }

    record Attack(IElementalType type, ElementalWeaponRegistry.StageData stage, float accumulation) {}

    /** Projectile, damage override, stage, weapon and vanilla fallback. Enchantments apply last. */
    static Attack resolve(LivingEntity target, LivingEntity attacker, DamageSource source,
            ElementalWeaponRegistry.WeaponData stats) {
        Entity direct = source.getDirectEntity();
        var projectile = ElementalProjectileRegistry.getElementForEntity(direct);
        var stage = projectile.isPresent() ? null : WeaponStageTracker.nextStage(attacker, target);
        IElementalType type = projectile.orElseGet(() -> source.typeHolder().unwrapKey()
                .map(ResourceKey::location).flatMap(CustomElementRegistry::getElementForDamageType)
                .orElseGet(() -> stage != null ? stage.element() : weaponOrDamage(stats, source)));
        var enchantment = getOverrideFromEnchantments(attacker);
        float points = stage != null ? stage.accumulation() : stats.accumulationMultiplier();
        if (projectile.isPresent()) {
            // Registered zero means the projectile uses the shooter's weapon accumulation.
            float registered = ElementalProjectileRegistry.getAccumulationMultiplierForEntity(direct).orElse(0f);
            if (registered != 0) points = registered;
            else if (attacker != null) {
                var id = BuiltInRegistries.ITEM.getKey(attacker.getMainHandItem().getItem());
                if (ElementalWeaponRegistry.hasStages(id)) points = ElementalWeaponRegistry.getTotalAccumulationMultiplier(id);
            }
        }
        return new Attack(enchantment != null ? enchantment : type, stage, points);
    }

    private static IElementalType weaponOrDamage(ElementalWeaponRegistry.WeaponData stats, DamageSource source) {
        if (stats.type() != null) return stats.type();
        String id = source.type().msgId();
        if (id == null) return null;
        var type = IElementalType.byDamageTypeId(id);
        return type.isPresent() ? type.get() : ElementType.fromVanillaDamageType(id);
    }
}
