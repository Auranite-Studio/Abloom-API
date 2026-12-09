package com.auranite.abloom.handler;

import com.auranite.abloom.AbloomMod;
import com.auranite.abloom.component.ElementalResistanceComponent;
import com.auranite.abloom.init.AbloomModAttributes;
import com.auranite.abloom.registries.ArmorResistanceRegistry;
import com.auranite.abloom.registries.CustomElementRegistry;
import com.auranite.abloom.util.ElementResistanceManager;
import com.auranite.abloom.util.ElementType;
import com.auranite.abloom.util.ElementalWeaponUtils;
import com.auranite.abloom.util.IElementalType;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

/** Attribute lookup and the modifiers shared by event damage and direct elemental damage. */
final class ElementDamageAttributes {
    private ElementDamageAttributes() {}

    static double getValue(LivingEntity entity, Holder<Attribute> attribute) {
        if (entity == null) return 0.0;
        AttributeInstance instance = entity.getAttribute(attribute);
        return instance != null ? instance.getValue() : 0.0;
    }

    static float getEventResistance(LivingEntity target, LivingEntity attacker, IElementalType type,
                                    boolean purePrismatic) {
        if (purePrismatic) return 0.0f;
        float resistance = ElementResistanceManager.getResistance(target, type).getValue();
        resistance += getElementValue(target, type, "resist_mod", AbloomModAttributes.ALL_RESIST_MOD);
        resistance += getArmorResistance(target, type);
        if (attacker != null) {
            resistance -= getElementValue(attacker, type, "res_shred", AbloomModAttributes.ALL_RES_SHRED);
        }
        return clampResistance(resistance);
    }

    static float getDirectResistance(LivingEntity target, LivingEntity attacker, IElementalType type) {
        float resistance = ElementResistanceManager.getResistance(target, type).getValue();
        resistance += getArmorResistance(target, type);
        // The direct API historically reads RESIST_MOD from the attacker, unlike event damage.
        if (attacker != null) {
            resistance += getElementValue(attacker, type, "resist_mod", AbloomModAttributes.ALL_RESIST_MOD);
            resistance -= (float) getElementValue(attacker, type, "res_shred", AbloomModAttributes.ALL_RES_SHRED);
        }
        return clampResistance(resistance);
    }

    static float applyDamageModifiers(LivingEntity target, LivingEntity attacker, IElementalType type,
                                      float damage, float resistance) {
        damage = Math.max(0.001f, damage * (1.0f - resistance));
        double incomingBonus = getValue(target, AbloomModAttributes.INCOMING_DMG);
        if (incomingBonus != 0.0) {
            damage = Math.max(0.001f, damage * (1.0f + (float) incomingBonus));
        }
        if (attacker != null) {
            double bonus = getElementValue(attacker, type, "dmg_bonus", AbloomModAttributes.DMG_BONUS);
            if (bonus != 0.0) damage = Math.max(0.0f, damage * (1.0f + (float) bonus));
        }
        return damage;
    }

    static float getResonanceFrequency(LivingEntity attacker) {
        if (attacker == null) return 0.0f;
        return ElementalWeaponUtils.getResonanceFrequency(attacker.getMainHandItem())
                + (float) getValue(attacker, AbloomModAttributes.RESONANCE_FREQUENCY_BONUS);
    }

    private static float clampResistance(float resistance) {
        return Math.max(-0.99f, Math.min(0.99f, resistance));
    }

    private static float getArmorResistance(LivingEntity entity, IElementalType type) {
        float total = 0.0f;
        for (ItemStack stack : entity.getArmorSlots()) {
            if (!stack.isEmpty()) {
                total += ElementalResistanceComponent.getResistance(stack, type)
                        + ArmorResistanceRegistry.getResistance(stack, type);
            }
        }
        return clampResistance(total);
    }

    private static double getElementValue(LivingEntity entity, IElementalType type, String suffix,
                                          Holder<Attribute> globalAttribute) {
        double value = 0.0;
        if (type.isCustom()) {
            ResourceLocation attributeId = getCustomAttributeId(type, suffix);
            if (attributeId == null) return 0.0;
            var holder = BuiltInRegistries.ATTRIBUTE.getHolder(attributeId);
            // Preserve the custom-element API's fallback when its personal attribute is absent.
            if (holder.isEmpty()) return 0.0;
            value = getValue(entity, holder.get());
        } else if (type != ElementType.PRISMATIC) {
            String elementName = type.damageTypeId().replace("_dmg", "");
            ResourceLocation attributeId = ResourceLocation.fromNamespaceAndPath(
                    AbloomMod.MODID, elementName + "_" + suffix);
            value = getValue(entity, BuiltInRegistries.ATTRIBUTE.getHolderOrThrow(
                    ResourceKey.create(Registries.ATTRIBUTE, attributeId)));
        }
        return value + getValue(entity, globalAttribute);
    }

    private static ResourceLocation getCustomAttributeId(IElementalType type, String suffix) {
        var data = CustomElementRegistry.getData(type);
        if (data.isEmpty()) return null;

        ResourceLocation elementId = data.get().elementId();
        String namespace = elementId.getNamespace();
        String elementName = elementId.getPath().toLowerCase(Locale.ROOT);
        String baseElement = CustomElementRegistry.getBaseElement(type);
        if (baseElement != null && !baseElement.isEmpty()) {
            if (baseElement.contains(":")) {
                ResourceLocation baseId = ResourceLocation.tryParse(baseElement);
                if (baseId != null) {
                    namespace = baseId.getNamespace();
                    elementName = baseId.getPath().toLowerCase(Locale.ROOT);
                }
            } else {
                ElementType baseType = ElementType.safeValueOf(baseElement);
                if (baseType != null) {
                    namespace = AbloomMod.MODID;
                    elementName = baseType.damageTypeId().replace("_dmg", "");
                }
            }
        }
        return ResourceLocation.tryParse(namespace + ":" + elementName + "_" + suffix);
    }
}
