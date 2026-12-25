package com.auranite.abloom.init;

import com.auranite.abloom.AbloomMod;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public class AbloomModItems {
    public static final DeferredRegister.Items REGISTRY =
            DeferredRegister.createItems(AbloomMod.MODID);

    public static final DeferredItem<Item> FIRE_STICK = stick("fire_stick");
    public static final DeferredItem<Item> PHYSICAL_STICK = stick("physical_stick");
    public static final DeferredItem<Item> WIND_STICK = stick("wind_stick");
    public static final DeferredItem<Item> WATER_STICK = stick("water_stick");
    public static final DeferredItem<Item> EARTH_STICK = stick("earth_stick");
    public static final DeferredItem<Item> ICE_STICK = stick("ice_stick");
    public static final DeferredItem<Item> ELECTRIC_STICK = stick("electric_stick");
    public static final DeferredItem<Item> ENERGY_STICK = stick("energy_stick");
    public static final DeferredItem<Item> NATURAL_STICK = stick("natural_stick");
    public static final DeferredItem<Item> QUANTUM_STICK = stick("quantum_stick");
    public static final DeferredItem<Item> ETHER_STICK = stick("ether_stick");
    public static final DeferredItem<Item> LIGHT_STICK = stick("light_stick");
    public static final DeferredItem<Item> SHADOW_STICK = stick("shadow_stick");
    public static final DeferredItem<Item> PRISMATIC_STICK = stick("prismatic_stick");

    private static DeferredItem<Item> stick(String id) {
        return REGISTRY.register(id, () -> new Item(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    }
}
