package com.auranite.abloom.effect;

import com.auranite.abloom.handler.ElementDamageHandler;
import com.auranite.abloom.util.ElementType;

import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;

/** Bloom and Corruption share a one-second cadence based on remaining effect time. */
final class EffectDamage {
    private EffectDamage() {}

    static boolean tick(LivingEntity entity, Holder<MobEffect> effect, ElementType type, int amplifier) {
        if (entity.level().isClientSide) return true;
        var instance = entity.getEffect(effect);
        if (instance == null) return false;
        if (instance.getDuration() % 20 == 0) {
            ElementDamageHandler.dealElementDamage(entity, type, 1f + amplifier * 0.5f, 0);
        }
        return true;
    }
}
