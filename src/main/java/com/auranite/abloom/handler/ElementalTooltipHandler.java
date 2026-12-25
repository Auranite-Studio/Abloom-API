package com.auranite.abloom.handler;

import com.auranite.abloom.AbloomMod;
import com.auranite.abloom.client.ElementIcons;
import com.auranite.abloom.component.ElementalResistanceComponent;
import com.auranite.abloom.init.AbloomModAttributes;
import com.auranite.abloom.registries.ElementalWeaponRegistry;
import com.auranite.abloom.util.ElementType;
import com.auranite.abloom.util.IElementalType;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import com.auranite.abloom.component.ElementalWeaponComponent;
import com.auranite.abloom.registries.ArmorResistanceRegistry;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.List;
import java.util.Locale;

@EventBusSubscriber(modid = AbloomMod.MODID, value = net.neoforged.api.distmarker.Dist.CLIENT)
public class ElementalTooltipHandler {
    private static final Style ICON_STYLE = Style.EMPTY
            .withFont(ResourceLocation.fromNamespaceAndPath(AbloomMod.MODID, "elements"))
            .withColor(0xFFFFFF);

    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event) {
        var stack = event.getItemStack();
        if (stack.isEmpty()) return;
        var component = ElementalWeaponComponent.snapshot(stack);
        if (component.element() != null || ElementalWeaponRegistry.hasWeaponData(stack)) {
            weaponTooltip(stack, event, component);
        }
        resistanceTooltip(stack, event.getToolTip());
    }

    private static void weaponTooltip(ItemStack stack, ItemTooltipEvent event, ElementalWeaponComponent.Stats stats) {
        var lines = event.getToolTip();
        var stages = ElementalWeaponRegistry.getStages(BuiltInRegistries.ITEM.getKey(stack.getItem()));
        if (!stages.isEmpty()) {
            addStat(lines, "attack_stages_count", stages.size());
            for (var stage : stages) {
                var text = Component.translatable("elemental.tooltip.stage_damage", stage.stageNumber() + 1,
                        getElementText(stage.element()), Math.round(stage.damageMultiplier() * 100f));
                lines.add(Component.literal(" ").append(text.withColor(color(stage.element()))));
            }
        }
        var type = ElementDamageHandler.getOverrideFromStack(stack);
        if (type == null) type = stats.element() != null ? stats.element() : ElementalWeaponRegistry.getElementType(stack);
        lines.add(Math.min(1, lines.size()), getElementText(type));
        var player = event.getEntity();
        double chance = (stats.chance() + ElementalWeaponRegistry.getCritChance(stack))
                + ElementDamageAttributes.getValue(player, AbloomModAttributes.CRIT_CHANCE);
        double bonus = (stats.bonus() + ElementalWeaponRegistry.getCritDamage(stack))
                + ElementDamageAttributes.getValue(player, AbloomModAttributes.CRIT_DMG);
        if (chance > 0) addStat(lines, "crit_chance", Math.round((float) Math.min(2, chance) * 100) + "%");
        if (bonus > 0) addStat(lines, "crit_damage", Math.round((float) bonus * 100) + "%");
        float points = stats.accumulation() != 1f ? stats.accumulation()
                : ElementalWeaponRegistry.getAccumulationMultiplier(stack);
        points *= 1f + (float) ElementDamageAttributes.getValue(player, AbloomModAttributes.RESONANCE_ACCUMULATION_BUILDUP);
        if (points <= 1 || type.isPrismatic()) return;
        float frequency = stats.frequency() + ElementalWeaponRegistry.getResonanceFrequency(stack)
                + (float) ElementDamageAttributes.getValue(player, AbloomModAttributes.RESONANCE_FREQUENCY_BONUS);
        if (frequency > 0) addStat(lines, "resonance_frequency", Math.round(frequency));
        addStat(lines, "accum_points", Integer.toString(Math.round(points)));
    }

    private static void addStat(List<Component> lines, String name, Object value) {
        lines.add(Component.literal(" ").append(Component.translatable("elemental.tooltip." + name, value)
                .withColor(0x00AA00)));
    }

    private static int color(IElementalType type) {
        return ElementDamageDisplay.getDamageColor(type) & 0xFFFFFF;
    }

    private static MutableComponent label(IElementalType type, String prefix) {
        if (type instanceof ElementType) {
            return Component.translatable(prefix + type.name().toLowerCase(Locale.ROOT)).withColor(color(type));
        }
        if (type instanceof ElementType.CustomElementType custom) {
            String key = custom.getRawElementTranslationKey();
            if (key != null && !key.isEmpty()) return Component.translatable(key).withColor(color(type));
        }
        return Component.translatable(prefix + "element", type.getDisplayName()).withColor(color(type));
    }

    private static MutableComponent getElementText(IElementalType type) {
        return withIcon(type, label(type, "elemental.tooltip."));
    }

    private static MutableComponent withIcon(IElementalType type, MutableComponent text) {
        if (!(type instanceof ElementType element)) {
            if (ElementIcons.tooltip(type) == null) return text;
            // Reserve the icon width during vanilla wrapping, including translated stage lines.
            return Component.empty().append(Component.literal("\uE00E")
                    .setStyle(ICON_STYLE.withInsertion(type.name()))).append(" ").append(text);
        }

        String glyph = switch (element) {
            case FIRE -> "\uE000";
            case PHYSICAL -> "\uE001";
            case WIND -> "\uE002";
            case EARTH -> "\uE003";
            case WATER -> "\uE004";
            case ICE -> "\uE005";
            case ELECTRIC -> "\uE006";
            case ENERGY -> "\uE007";
            case NATURAL -> "\uE008";
            case QUANTUM -> "\uE009";
            case ETHER -> "\uE00A";
            case LIGHT -> "\uE00B";
            case SHADOW -> "\uE00C";
            case PRISMATIC -> "\uE00D";
        };
        return Component.empty()
                .append(Component.literal(glyph).setStyle(ICON_STYLE))
                .append(" ")
                .append(text);
    }

    private static void resistanceTooltip(ItemStack stack, List<Component> lines) {
        var values = ElementalResistanceComponent.getAllResistances(stack);
        ArmorResistanceRegistry.getResistances(stack).forEach((type, value) -> values.merge(type, value, Float::sum));
        values.values().removeIf(value -> value == 0);
        if (values.isEmpty()) return;
        lines.add(Component.translatable("elemental.resistance.header").withColor(0xAAAAAA));
        values.forEach((type, resistance) -> {
            int percent = Math.round(resistance * 100);
            String amount = (percent > 0 ? " +" : " ") + percent + "%";
            lines.add(withIcon(type, label(type, "elemental.resistance.")).append(Component.literal(amount)
                    .withColor(percent >= 0 ? 0x00FF00 : 0xFF0000)));
        });
    }
}
