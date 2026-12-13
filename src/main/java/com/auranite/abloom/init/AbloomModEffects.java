package com.auranite.abloom.init;

import com.auranite.abloom.AbloomMod;
import com.auranite.abloom.effect.BleedingEffect;
import com.auranite.abloom.effect.BloomEffect;
import com.auranite.abloom.effect.BreakEffect;
import com.auranite.abloom.effect.BurnEffect;
import com.auranite.abloom.effect.CorruptionEffect;
import com.auranite.abloom.effect.CriticalGainEffect;
import com.auranite.abloom.effect.DispersionEffect;
import com.auranite.abloom.effect.EclipseEffect;
import com.auranite.abloom.effect.FreezeEffect;
import com.auranite.abloom.effect.OverloadEffect;
import com.auranite.abloom.effect.PlaceholderResonanceEffect;
import com.auranite.abloom.effect.PrismEffect;
import com.auranite.abloom.effect.ReflectionBuffEffect;
import com.auranite.abloom.effect.ReinforcementEffect;
import com.auranite.abloom.effect.ResonanceGainEffect;
import com.auranite.abloom.effect.RuptureEffect;
import com.auranite.abloom.effect.ShockEffect;
import com.auranite.abloom.effect.StunEffect;
import com.auranite.abloom.effect.SuppressionEffect;
import com.auranite.abloom.effect.TauntEffect;
import com.auranite.abloom.effect.WetnessEffect;
import com.auranite.abloom.effect.WindsweptEffect;
import com.auranite.abloom.util.TauntTargetGoal;

import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

public class AbloomModEffects {
    public static final DeferredRegister<MobEffect> REGISTRY =
            DeferredRegister.create(Registries.MOB_EFFECT, AbloomMod.MODID);
    public static final DeferredHolder<MobEffect, MobEffect> BURN =
            REGISTRY.register("burn", () -> new BurnEffect(0xFF5500));
    public static final DeferredHolder<MobEffect, MobEffect> WETNESS =
            REGISTRY.register("wetness", () -> new WetnessEffect(0x0080FF));
    public static final DeferredHolder<MobEffect, MobEffect> STUN =
            REGISTRY.register("stun", () -> new StunEffect(0x8B4513));
    public static final DeferredHolder<MobEffect, MobEffect> FREEZE =
            REGISTRY.register("freeze", () -> new FreezeEffect(0x00BFFF));
    public static final DeferredHolder<MobEffect, MobEffect> SHOCK =
            REGISTRY.register("shock", () -> new ShockEffect(0xFF19FF));
    public static final DeferredHolder<MobEffect, MobEffect> BREAK =
            REGISTRY.register("break", () -> new BreakEffect(0x9400D3));
    public static final DeferredHolder<MobEffect, MobEffect> RUPTURE =
            REGISTRY.register("rupture", () -> new RuptureEffect(0xC0C0C0));
    public static final DeferredHolder<MobEffect, MobEffect> BLOOM =
            REGISTRY.register("bloom", () -> new BloomEffect(0x32CD32));
    public static final DeferredHolder<MobEffect, MobEffect> OVERLOAD =
            REGISTRY.register("overload", () -> new OverloadEffect(0xFF00FF));
    public static final DeferredHolder<MobEffect, MobEffect> WINDSWEPT =
            REGISTRY.register("windswept", () -> new WindsweptEffect(0x00FFFF));
    public static final DeferredHolder<MobEffect, MobEffect> CORRUPTION =
            REGISTRY.register("corruption", () -> new CorruptionEffect(0x24B3A7));
    public static final DeferredHolder<MobEffect, MobEffect> TAUNT =
            REGISTRY.register("taunt", () -> new TauntEffect(0x9B2D30));
    public static final DeferredHolder<MobEffect, MobEffect> DISPERSION =
            REGISTRY.register("dispersion", () -> new DispersionEffect(0xFFFFE0));
    public static final DeferredHolder<MobEffect, MobEffect> REFLECTION_BUFF =
            REGISTRY.register("reflection_buff", () -> new ReflectionBuffEffect());
    public static final DeferredHolder<MobEffect, MobEffect> ECLIPSE =
            REGISTRY.register("eclipse", () -> new EclipseEffect(0x4B0082));
    public static final DeferredHolder<MobEffect, MobEffect> CRITICAL_GAIN =
            REGISTRY.register("critical_gain", () -> new CriticalGainEffect(0xFFD700));
    public static final DeferredHolder<MobEffect, MobEffect> RESONANCE_GAIN =
            REGISTRY.register("resonance_gain", () -> new ResonanceGainEffect(0xFFD700));
    public static final DeferredHolder<MobEffect, MobEffect> PRISM =
            REGISTRY.register("prism", () -> new PrismEffect(0xFFFFFF));
    public static final DeferredHolder<MobEffect, MobEffect> SUPPRESSION =
            REGISTRY.register("suppression", () -> new SuppressionEffect(0xEE204D));
    public static final DeferredHolder<MobEffect, MobEffect> BLEEDING =
            REGISTRY.register("bleeding", () -> new BleedingEffect(0xCC0033));
    public static final DeferredHolder<MobEffect, MobEffect> REINFORCEMENT =
            REGISTRY.register("reinforcement", () -> new ReinforcementEffect(0x6B8BA4));

    // ==================== Auto-generated resonance display effects ====================
    // These effects are used solely for rendering resonance icons (textures)
    public static final DeferredHolder<MobEffect, MobEffect> FIRE_RESONANCE =
            REGISTRY.register("fire_resonance", () -> new PlaceholderResonanceEffect(0xFF5500));
    public static final DeferredHolder<MobEffect, MobEffect> WIND_RESONANCE =
            REGISTRY.register("wind_resonance", () -> new PlaceholderResonanceEffect(0x00FFFF));
    public static final DeferredHolder<MobEffect, MobEffect> EARTH_RESONANCE =
            REGISTRY.register("earth_resonance", () -> new PlaceholderResonanceEffect(0x8B4513));
    public static final DeferredHolder<MobEffect, MobEffect> WATER_RESONANCE =
            REGISTRY.register("water_resonance", () -> new PlaceholderResonanceEffect(0x0080FF));
    public static final DeferredHolder<MobEffect, MobEffect> ICE_RESONANCE =
            REGISTRY.register("ice_resonance", () -> new PlaceholderResonanceEffect(0x00BFFF));
    public static final DeferredHolder<MobEffect, MobEffect> ELECTRIC_RESONANCE =
            REGISTRY.register("electric_resonance", () -> new PlaceholderResonanceEffect(0xFF19FF));
    public static final DeferredHolder<MobEffect, MobEffect> ENERGY_RESONANCE =
            REGISTRY.register("energy_resonance", () -> new PlaceholderResonanceEffect(0xFF00FF));
    public static final DeferredHolder<MobEffect, MobEffect> NATURAL_RESONANCE =
            REGISTRY.register("natural_resonance", () -> new PlaceholderResonanceEffect(0x32CD32));
    public static final DeferredHolder<MobEffect, MobEffect> QUANTUM_RESONANCE =
            REGISTRY.register("quantum_resonance", () -> new PlaceholderResonanceEffect(0x9400D3));
    public static final DeferredHolder<MobEffect, MobEffect> ETHER_RESONANCE =
            REGISTRY.register("ether_resonance", () -> new PlaceholderResonanceEffect(0x24B3A7));
    public static final DeferredHolder<MobEffect, MobEffect> LIGHT_RESONANCE =
            REGISTRY.register("light_resonance", () -> new PlaceholderResonanceEffect(0xFFFFE0));
    public static final DeferredHolder<MobEffect, MobEffect> SHADOW_RESONANCE =
            REGISTRY.register("shadow_resonance", () -> new PlaceholderResonanceEffect(0x4B0082));
    public static final DeferredHolder<MobEffect, MobEffect> PHYSICAL_RESONANCE =
            REGISTRY.register("physical_resonance", () -> new PlaceholderResonanceEffect(0xC0C0C0));
    public static final DeferredHolder<MobEffect, MobEffect> PRISMATIC_RESONANCE =
            REGISTRY.register(
                    "prismatic_resonance", () -> new PlaceholderResonanceEffect(0xFFFFFF));

    @SubscribeEvent
    public static void onEffectRemoved(MobEffectEvent.Remove event) {
        MobEffectInstance effectInstance = event.getEffectInstance();
        if (effectInstance != null) {
            expireEffects(event.getEntity(), effectInstance);
        }
    }

    @SubscribeEvent
    public static void onEffectExpired(MobEffectEvent.Expired event) {
        MobEffectInstance effectInstance = event.getEffectInstance();
        if (effectInstance != null) {
            expireEffects(event.getEntity(), effectInstance);
        }
    }

    private static void expireEffects(Entity entity, MobEffectInstance effectInstance) {
        if (effectInstance.is(PRISM) && entity instanceof LivingEntity living
                && !entity.level().isClientSide) {
            AbloomModAttachments.clearAttackerPrismType(living);
        }
        if (effectInstance.is(AbloomModEffects.TAUNT)) {
            // Сброс агрессии мобов, когда эффект Taunt заканчивается
            if (entity.level() instanceof ServerLevel serverLevel) {
                List<Mob> mobs =
                        serverLevel.getEntitiesOfClass(
                                Mob.class, entity.getBoundingBox().inflate(16.0));
                for (Mob mob : mobs) {
                    // Если текущая цель моба имеет эффект Taunt, проверяем, нужен ли ему
                    // TauntTargetGoal
                    if (mob.getTarget() != null
                            && mob.getTarget().hasEffect(AbloomModEffects.TAUNT)) {
                        // Проверяем, есть ли активный TauntTargetGoal
                        boolean hasActiveTauntGoal = false;
                        for (Goal goal : mob.goalSelector.getAvailableGoals()) {
                            if (goal instanceof TauntTargetGoal && goal.canUse()) {
                                hasActiveTauntGoal = true;
                                break;
                            }
                        }
                        // Если нет активного TauntGoal и у цели больше нет эффекта Taunt,
                        // сбрасываем цель
                        if (!hasActiveTauntGoal) {
                            mob.setTarget(null);
                        }
                    } else if (mob.getTarget() == entity) {
                        // Если цель моба - это тот, у кого закончился эффект Taunt
                        mob.setTarget(null);
                    }
                }
            }
        }
    }
}
