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
    static final Map<ResourceLocation, IElementalType> ENCHANTMENT_ELEMENT_MAP = new ConcurrentHashMap<>();

    private ElementTypeResolver() {}

    static void initEnchantmentElementMapping() {
        ENCHANTMENT_ELEMENT_MAP.put(ResourceLocation.withDefaultNamespace("fire_aspect"), ElementType.FIRE);
        ENCHANTMENT_ELEMENT_MAP.put(ResourceLocation.withDefaultNamespace("flame"), ElementType.FIRE);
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
            ResourceLocation enchantmentId = entry.getKey().unwrapKey().map(ResourceKey::location).orElse(null);
            if (enchantmentId != null) {
                IElementalType type = ENCHANTMENT_ELEMENT_MAP.get(enchantmentId);
                if (type != null) {
                    AbloomMod.LOGGER.debug("Enchantment override: {} (level {}) on {} -> {}",
                            enchantmentId, entry.getIntValue(), stack.getHoverName(), type);
                    return type;
                }
            }
        }
        return null;
    }

    static IElementalType getElementTypeFromSource(DamageSource source) {
        Entity directEntity = source.getDirectEntity();
        if (directEntity != null) {
            Optional<IElementalType> projectileType = ElementalProjectileRegistry.getElementForEntity(directEntity);
            if (projectileType.isPresent()) return projectileType.get();
        }

        Optional<ResourceLocation> damageTypeId = source.typeHolder().unwrapKey().map(ResourceKey::location);
        if (damageTypeId.isPresent()) {
            Optional<IElementalType> customOverride = CustomElementRegistry.getElementForDamageType(damageTypeId.get());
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
            IElementalType weaponType = getElementTypeFromItem(weapon);
            if (weaponType != null) return weaponType;
        }

        String messageId = source.type().msgId();
        if (messageId == null) return null;
        Optional<? extends IElementalType> type = IElementalType.byDamageTypeId(messageId);
        if (type.isPresent()) return type.get();
        return ElementType.fromVanillaDamageType(messageId);
    }

    static IElementalType getElementTypeFromItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        Optional<? extends IElementalType> componentType = ElementalWeaponComponent.getElement(stack);
        return componentType.isPresent() ? componentType.get() : ElementalWeaponRegistry.getRegisteredElementType(stack);
    }

    static float getAccumulation(DamageSource source, ElementalWeaponRegistry.StageData stage) {
        float accumulation = 0.0f;
        if (source.getDirectEntity() != null) {
            accumulation = ElementalProjectileRegistry.getAccumulationMultiplierForEntity(source.getDirectEntity())
                    .orElse(0.0f);
        }
        if (accumulation == 0.0f && source.getEntity() instanceof LivingEntity attacker) {
            ItemStack weapon = attacker.getMainHandItem();
            if (stage != null) {
                accumulation = stage.accumulation();
            } else if (ElementalWeaponComponent.hasElement(weapon)) {
                accumulation = ElementalWeaponComponent.getAccumMultiplier(weapon);
            } else if (ElementalWeaponRegistry.getWeaponData(weapon) != null) {
                accumulation = ElementalWeaponRegistry.getAccumulationMultiplier(weapon);
            }
        }
        return accumulation;
    }
}
