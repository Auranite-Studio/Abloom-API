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

    record Conversion(IElementalType type, boolean refresh, boolean changed) {
        void apply(LivingEntity target, LivingEntity attacker) {
            if (!refresh) return;
            attacker.removeEffect(AbloomModEffects.PRISM);
            AbloomModAttachments.setAttackerPrismType(attacker, type);
            attacker.addEffect(new MobEffectInstance(AbloomModEffects.PRISM, PRISM_DURATION, 0, false, true));
            if (changed) ElementDamageDisplay.spawnStatusText(target,
                    Component.translatable("elemental.tooltip.conversion"), 0xFFFFFF);
        }
    }

    static Conversion resolve(LivingEntity target, LivingEntity attacker, IElementalType type) {
        if (!type.isPrismatic() || attacker == null) return new Conversion(type, false, false);
        var resonance = ResonanceHandler.getActiveResonanceType(target);
        boolean active = attacker.hasEffect(AbloomModEffects.PRISM);
        var stored = active ? AbloomModAttachments.getAttackerPrismType(attacker) : null;
        if (resonance == null || resonance.isPrismatic()) {
            var fallback = active ? ElementType.PRISMATIC : type;
            return new Conversion(stored != null ? stored : fallback, false, false);
        }
        return new Conversion(resonance, true, !resonance.equals(stored));
    }

    static IElementalType convert(LivingEntity target, LivingEntity attacker, IElementalType type) {
        var conversion = resolve(target, attacker, type);
        conversion.apply(target, attacker);
        return conversion.type();
    }
}
