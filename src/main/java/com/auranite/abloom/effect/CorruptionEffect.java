package com.auranite.abloom.effect;

import com.auranite.abloom.AbloomMod;
import com.auranite.abloom.init.AbloomModAttributes;
import com.auranite.abloom.init.AbloomModEffects;
import com.auranite.abloom.util.ElementType;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

public class CorruptionEffect extends MobEffect {
    public CorruptionEffect(int color) {
        super(MobEffectCategory.HARMFUL, color);
        float resistModValue = -0.20f;
        this.addAttributeModifier(
                AbloomModAttributes.ALL_RESIST_MOD,
                ResourceLocation.fromNamespaceAndPath(AbloomMod.MODID, "effect.corruption_resist"),
                resistModValue,
                AttributeModifier.Operation.ADD_VALUE);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return true;
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {

        return EffectDamage.tick(entity, AbloomModEffects.CORRUPTION, ElementType.ETHER, amplifier);
    }
}
