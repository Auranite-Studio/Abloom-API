package com.auranite.abloom.util;

import com.auranite.abloom.registries.ArmorResistanceRegistry;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;

import java.util.Map;

/**
 * Legacy default-component hook retained for binary compatibility. Armor resistance values are now
 * read from the live registry so datapack reloads take effect.
 */
public class ArmorResistanceApplier {

    @SubscribeEvent
    public static void applyDatapackResistances(ModifyDefaultComponentsEvent event) {
        // Apply datapack armor resistances to items
        var allResistances = ArmorResistanceRegistry.getAllRegisteredResistances();

        for (var entry : allResistances.entrySet()) {
            var itemLocation = entry.getKey();
            var resistances = entry.getValue();

            var optionalItem =
                    net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(itemLocation);
            if (optionalItem.isPresent()) {
                var item = optionalItem.get();

                // Build the custom data with resistances
                CustomData resistancesData =
                        CustomData.EMPTY.update(
                                tag -> {
                                    var resistanceTag =
                                            tag.getCompound("elemental_resistance_bonus");
                                    for (Map.Entry<IElementalType, Float> resistanceEntry :
                                            resistances.entrySet()) {
                                        IElementalType type = resistanceEntry.getKey();
                                        Float value = resistanceEntry.getValue();
                                        if (type != null && value != null) {
                                            resistanceTag.putFloat(type.name(), value);
                                        }
                                    }
                                    tag.put("elemental_resistance_bonus", resistanceTag);
                                });

                // Apply to the item using the builder
                event.modify(
                        item, builder -> builder.set(DataComponents.CUSTOM_DATA, resistancesData));
            }
        }
    }
}
