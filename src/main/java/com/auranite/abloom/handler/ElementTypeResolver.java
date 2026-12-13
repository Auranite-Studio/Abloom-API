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
import java.util.Optional;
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

    static IElementalType getElementTypeFromSource(DamageSource source, ElementalWeaponRegistry.WeaponData stats) {
        Entity directEntity = source.getDirectEntity();
        if (directEntity != null) {
            Optional<IElementalType> projectileType =
                    ElementalProjectileRegistry.getElementForEntity(directEntity);
            if (projectileType.isPresent()) return projectileType.get();
        }

        Optional<ResourceLocation> damageTypeId =
                source.typeHolder().unwrapKey().map(ResourceKey::location);
        if (damageTypeId.isPresent()) {
            Optional<IElementalType> customOverride =
                    CustomElementRegistry.getElementForDamageType(damageTypeId.get());
            if (customOverride.isPresent()) return customOverride.get();
        }

        if (source.getEntity() instanceof LivingEntity attacker) {
            ItemStack weapon = attacker.getMainHandItem();
            ResourceLocation weaponId = BuiltInRegistries.ITEM.getKey(weapon.getItem());
            if (ElementalWeaponRegistry.hasStages(weaponId)) {
                IElementalType baseType = ElementalWeaponRegistry.getBaseElement(weaponId);
                if (baseType != null) return baseType;
                var stages = ElementalWeaponRegistry.getStages(weaponId);
                if (!stages.isEmpty()) return stages.get(0).element();
            }
            IElementalType weaponType = stats.type();
            if (weaponType != null) return weaponType;
        }

        String messageId = source.type().msgId();
        if (messageId == null) return null;
        Optional<? extends IElementalType> type = IElementalType.byDamageTypeId(messageId);
        if (type.isPresent()) return type.get();
        return ElementType.fromVanillaDamageType(messageId);
    }

    static float getAccumulation(DamageSource source, ElementalWeaponRegistry.StageData stage,
            ElementalWeaponRegistry.WeaponData stats) {
        if (source.getDirectEntity() != null) {
            float projectile = ElementalProjectileRegistry.getAccumulationMultiplierForEntity(
                    source.getDirectEntity()).orElse(0.0f);
            if (projectile != 0) return projectile;
        }
        if (stage != null) return stage.accumulation();
        if (source.getEntity() instanceof LivingEntity attacker) {
            var id = BuiltInRegistries.ITEM.getKey(attacker.getMainHandItem().getItem());
            if (ElementalWeaponRegistry.hasStages(id)) {
                return ElementalWeaponRegistry.getTotalAccumulationMultiplier(id);
            }
        }
        return stats.accumulationMultiplier();
    }
}
