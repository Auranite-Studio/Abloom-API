package com.auranite.abloom.init;

import com.auranite.abloom.AbloomMod;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

@EventBusSubscriber
public class AbloomModAttributes {
    public static final DeferredRegister<Attribute> REGISTRY =
            DeferredRegister.create(BuiltInRegistries.ATTRIBUTE, AbloomMod.MODID);

    private static DeferredHolder<Attribute, Attribute> attribute(String name, double min, double max) {
        return REGISTRY.register(name,
                () -> new RangedAttribute("attribute.power." + name, 0, min, max).setSyncable(true));
    }

    public static final DeferredHolder<Attribute, Attribute> CRIT_DMG =
            attribute("crit_dmg", -10, 10);
    public static final DeferredHolder<Attribute, Attribute> CRIT_CHANCE =
            attribute("crit_chance", -2, 2);
    public static final DeferredHolder<Attribute, Attribute> RESONANCE_ACCUMULATION_BUILDUP =
            attribute("resonance_accumulation_buildup", -1, 1);
    public static final DeferredHolder<Attribute, Attribute> RESONANCE_FREQUENCY_BONUS =
            attribute("resonance_frequency_bonus", -500, 500);
    public static final DeferredHolder<Attribute, Attribute> RESONANCE_CRIT_CHANCE =
            attribute("resonance_crit_chance", -2, 2);
    public static final DeferredHolder<Attribute, Attribute> RESONANCE_CRIT_DMG =
            attribute("resonance_crit_dmg", -10, 10);
    public static final DeferredHolder<Attribute, Attribute> FIRE_DMG_BONUS =
            attribute("fire_dmg_bonus", -1, 1);
    public static final DeferredHolder<Attribute, Attribute> PHYSICAL_DMG_BONUS =
            attribute("physical_dmg_bonus", -1, 1);
    public static final DeferredHolder<Attribute, Attribute> WIND_DMG_BONUS =
            attribute("wind_dmg_bonus", -1, 1);
    public static final DeferredHolder<Attribute, Attribute> EARTH_DMG_BONUS =
            attribute("earth_dmg_bonus", -1, 1);
    public static final DeferredHolder<Attribute, Attribute> WATER_DMG_BONUS =
            attribute("water_dmg_bonus", -1, 1);
    public static final DeferredHolder<Attribute, Attribute> ICE_DMG_BONUS =
            attribute("ice_dmg_bonus", -1, 1);
    public static final DeferredHolder<Attribute, Attribute> ELECTRIC_DMG_BONUS =
            attribute("electric_dmg_bonus", -1, 1);
    public static final DeferredHolder<Attribute, Attribute> ENERGY_DMG_BONUS =
            attribute("energy_dmg_bonus", -1, 1);
    public static final DeferredHolder<Attribute, Attribute> NATURAL_DMG_BONUS =
            attribute("natural_dmg_bonus", -1, 1);
    public static final DeferredHolder<Attribute, Attribute> QUANTUM_DMG_BONUS =
            attribute("quantum_dmg_bonus", -1, 1);
    public static final DeferredHolder<Attribute, Attribute> ETHER_DMG_BONUS =
            attribute("ether_dmg_bonus", -1, 1);
    public static final DeferredHolder<Attribute, Attribute> LIGHT_DMG_BONUS =
            attribute("light_dmg_bonus", -1, 1);
    public static final DeferredHolder<Attribute, Attribute> SHADOW_DMG_BONUS =
            attribute("shadow_dmg_bonus", -1, 1);
    public static final DeferredHolder<Attribute, Attribute> FIRE_RESIST_MOD =
            attribute("fire_resist_mod", -1, 1);
    public static final DeferredHolder<Attribute, Attribute> PHYSICAL_RESIST_MOD =
            attribute("physical_resist_mod", -1, 1);
    public static final DeferredHolder<Attribute, Attribute> WIND_RESIST_MOD =
            attribute("wind_resist_mod", -1, 1);
    public static final DeferredHolder<Attribute, Attribute> EARTH_RESIST_MOD =
            attribute("earth_resist_mod", -1, 1);
    public static final DeferredHolder<Attribute, Attribute> WATER_RESIST_MOD =
            attribute("water_resist_mod", -1, 1);
    public static final DeferredHolder<Attribute, Attribute> ICE_RESIST_MOD =
            attribute("ice_resist_mod", -1, 1);
    public static final DeferredHolder<Attribute, Attribute> ELECTRIC_RESIST_MOD =
            attribute("electric_resist_mod", -1, 1);
    public static final DeferredHolder<Attribute, Attribute> ENERGY_RESIST_MOD =
            attribute("energy_resist_mod", -1, 1);
    public static final DeferredHolder<Attribute, Attribute> NATURAL_RESIST_MOD =
            attribute("natural_resist_mod", -1, 1);
    public static final DeferredHolder<Attribute, Attribute> QUANTUM_RESIST_MOD =
            attribute("quantum_resist_mod", -1, 1);
    public static final DeferredHolder<Attribute, Attribute> ETHER_RESIST_MOD =
            attribute("ether_resist_mod", -1, 1);
    public static final DeferredHolder<Attribute, Attribute> LIGHT_RESIST_MOD =
            attribute("light_resist_mod", -1, 1);
    public static final DeferredHolder<Attribute, Attribute> SHADOW_RESIST_MOD =
            attribute("shadow_resist_mod", -1, 1);
    public static final DeferredHolder<Attribute, Attribute> FIRE_RES_SHRED =
            attribute("fire_res_shred", 0, 1);
    public static final DeferredHolder<Attribute, Attribute> PHYSICAL_RES_SHRED =
            attribute("physical_res_shred", 0, 1);
    public static final DeferredHolder<Attribute, Attribute> WIND_RES_SHRED =
            attribute("wind_res_shred", 0, 1);
    public static final DeferredHolder<Attribute, Attribute> EARTH_RES_SHRED =
            attribute("earth_res_shred", 0, 1);
    public static final DeferredHolder<Attribute, Attribute> WATER_RES_SHRED =
            attribute("water_res_shred", 0, 1);
    public static final DeferredHolder<Attribute, Attribute> ICE_RES_SHRED =
            attribute("ice_res_shred", 0, 1);
    public static final DeferredHolder<Attribute, Attribute> ELECTRIC_RES_SHRED =
            attribute("electric_res_shred", 0, 1);
    public static final DeferredHolder<Attribute, Attribute> ENERGY_RES_SHRED =
            attribute("energy_res_shred", 0, 1);
    public static final DeferredHolder<Attribute, Attribute> NATURAL_RES_SHRED =
            attribute("natural_res_shred", 0, 1);
    public static final DeferredHolder<Attribute, Attribute> QUANTUM_RES_SHRED =
            attribute("quantum_res_shred", 0, 1);
    public static final DeferredHolder<Attribute, Attribute> ETHER_RES_SHRED =
            attribute("ether_res_shred", 0, 1);
    public static final DeferredHolder<Attribute, Attribute> LIGHT_RES_SHRED =
            attribute("light_res_shred", 0, 1);
    public static final DeferredHolder<Attribute, Attribute> SHADOW_RES_SHRED =
            attribute("shadow_res_shred", 0, 1);
    public static final DeferredHolder<Attribute, Attribute> ALL_RESIST_MOD =
            attribute("all_resist_mod", -1, 1);
    public static final DeferredHolder<Attribute, Attribute> ALL_RES_SHRED =
            attribute("all_res_shred", 0, 1);
    public static final DeferredHolder<Attribute, Attribute> DMG_BONUS =
            attribute("dmg_bonus", -1, 1);
    public static final DeferredHolder<Attribute, Attribute> INCOMING_DMG =
            attribute("incoming_dmg", -1, 1);

    @SubscribeEvent
    public static void addAttributes(EntityAttributeModificationEvent event) {
        for (var attribute : REGISTRY.getEntries()) {
            for (var entity : event.getTypes()) event.add(entity, attribute);
        }
    }
}
