package com.auranite.abloom.init;

import com.auranite.abloom.AbloomMod;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class AbloomModTabs {
    public static final DeferredRegister<CreativeModeTab> REGISTRY =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, AbloomMod.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> ABLOOM_TAB =
            REGISTRY.register(
                    "abloom_api",
                    () ->
                            CreativeModeTab.builder()
                                    .title(Component.translatable("item_group.abloom.abloom_api"))
                                    .icon(() -> new ItemStack(Items.STICK))
                                    .displayItems(
                                            (parameters, tabData) -> {
                                                tabData.accept(AbloomModItems.FIRE_STICK.get());
                                                tabData.accept(AbloomModItems.PHYSICAL_STICK.get());
                                                tabData.accept(AbloomModItems.WIND_STICK.get());
                                                tabData.accept(AbloomModItems.WATER_STICK.get());
                                                tabData.accept(AbloomModItems.EARTH_STICK.get());
                                                tabData.accept(AbloomModItems.ICE_STICK.get());
                                                tabData.accept(AbloomModItems.ELECTRIC_STICK.get());
                                                tabData.accept(AbloomModItems.ENERGY_STICK.get());
                                                tabData.accept(AbloomModItems.NATURAL_STICK.get());
                                                tabData.accept(AbloomModItems.QUANTUM_STICK.get());
                                                tabData.accept(AbloomModItems.ETHER_STICK.get());
                                                tabData.accept(AbloomModItems.LIGHT_STICK.get());
                                                tabData.accept(AbloomModItems.SHADOW_STICK.get());
                                                tabData.accept(
                                                        AbloomModItems.PRISMATIC_STICK.get());
                                            })
                                    .build());
}
