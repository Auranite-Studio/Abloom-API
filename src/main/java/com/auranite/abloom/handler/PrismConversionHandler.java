package com.auranite.abloom.handler;

import com.auranite.abloom.init.AbloomModAttachments;
import com.auranite.abloom.init.AbloomModEffects;
import com.auranite.abloom.util.ElementType;
import com.auranite.abloom.util.IElementalType;

import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;

/** Stores, refreshes and applies the attacker's Prism conversion independently of accumulation. */
final class PrismConversionHandler {
    private static final int PRISM_DURATION = 40 * 20;

    private PrismConversionHandler() {}

    static IElementalType convert(LivingEntity target, LivingEntity attacker, IElementalType type) {
        if (!type.isPrismatic() || attacker == null) return type;

        IElementalType targetResonance = ResonanceHandler.getActiveResonanceType(target);
        if (attacker.hasEffect(AbloomModEffects.PRISM)) {
            IElementalType storedType = AbloomModAttachments.getAttackerPrismType(attacker);
            if (targetResonance == null)
                return storedType != null ? storedType : ElementType.PRISMATIC;

            boolean changed =
                    storedType == null || !targetResonance.name().equals(storedType.name());
            refreshPrism(attacker);
            AbloomModAttachments.setAttackerPrismType(attacker, targetResonance);
            if (changed) showConversion(target);
            return targetResonance;
        }

        if (targetResonance != null && !targetResonance.isPrismatic()) {
            AbloomModAttachments.setAttackerPrismType(attacker, targetResonance);
            attacker.addEffect(
                    new MobEffectInstance(AbloomModEffects.PRISM, PRISM_DURATION, 0, false, true));
            showConversion(target);
            return targetResonance;
        }
        return type;
    }

    private static void refreshPrism(LivingEntity attacker) {
        attacker.removeEffect(AbloomModEffects.PRISM);
        attacker.addEffect(
                new MobEffectInstance(AbloomModEffects.PRISM, PRISM_DURATION, 0, false, true));
    }

    private static void showConversion(LivingEntity target) {
        ElementDamageDisplay.spawnStatusText(
                target, Component.translatable("elemental.tooltip.conversion"), 0xFFFFFF);
    }
}
