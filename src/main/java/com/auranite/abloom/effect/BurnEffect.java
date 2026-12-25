package com.auranite.abloom.effect;

import com.auranite.abloom.handler.ElementDamageHandler;
import com.auranite.abloom.init.AbloomModEffects;
import com.auranite.abloom.util.ElementType;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

public class BurnEffect extends MobEffect {
    private static final int TICK_INTERVAL = 20;

    public BurnEffect(int color) {
        super(MobEffectCategory.HARMFUL, color);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return duration % TICK_INTERVAL == 0;
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        Level level = entity.level();

        var position = entity.blockPosition();
        boolean exposedToRain = level.isRaining() && level.canSeeSkyFromBelowWater(position) && !entity.isInWater();
        if (level.isWaterAt(position) || exposedToRain || entity.isFreezing() || entity.hasEffect(AbloomModEffects.FREEZE)) {
            ElementDamageHandler.dealElementDamage(entity, ElementType.FIRE, 1f, 0, null, true);
        } else if (!entity.isOnFire()) {
            entity.igniteForSeconds(1);
        }
        return true;
    }
}
