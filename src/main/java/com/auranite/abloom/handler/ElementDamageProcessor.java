package com.auranite.abloom.handler;

import com.auranite.abloom.AbloomMod;
import com.auranite.abloom.init.AbloomModEffects;
import com.auranite.abloom.util.IElementalType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.function.Supplier;

/** Coordinates the event and direct API paths, retaining their distinct damage/accumulation rules. */
final class ElementDamageProcessor {
    private static final ThreadLocal<Boolean> IS_PROCESSING_DAMAGE = ThreadLocal.withInitial(() -> false);

    private ElementDamageProcessor() {}

    static boolean isProcessingDamage() {
        return IS_PROCESSING_DAMAGE.get();
    }

    static float processLivingHurt(LivingEntity target, DamageSource source, float currentDamage) {
        return withProcessingDamage(() -> doProcessLivingHurt(target, source, currentDamage));
    }

    private static <T> T withProcessingDamage(Supplier<T> action) {
        boolean wasProcessingDamage = IS_PROCESSING_DAMAGE.get();
        IS_PROCESSING_DAMAGE.set(true);
        try {
            return action.get();
        } finally {
            IS_PROCESSING_DAMAGE.set(wasProcessingDamage);
        }
    }

    private static float doProcessLivingHurt(LivingEntity target, DamageSource source, float currentDamage) {
        LivingEntity attacker = source.getEntity() instanceof LivingEntity living ? living : null;
        boolean windsweptActive = target.hasEffect(AbloomModEffects.WINDSWEPT);
        IElementalType type = ElementTypeResolver.getElementTypeFromSource(source);
        var stage = WeaponStageTracker.nextStage(attacker, target, source);
        if (stage != null) type = stage.element();

        // Enchantments override the element after advancing the stage, preserving its multipliers.
        IElementalType enchantmentType = ElementTypeResolver.getOverrideFromEnchantments(attacker);
        if (enchantmentType != null) type = enchantmentType;
        if (type == null) {
            ElementDamageDisplay.showDamage(target, new CritResult(currentDamage, false, false), null, 0.0f);
            return currentDamage;
        }

        IElementalType originalType = type;
        type = PrismConversionHandler.convert(target, attacker, type);
        float stageMultiplier = stage != null ? stage.damageMultiplier() : 1.0f;
        float resistance = ElementDamageAttributes.getEventResistance(
                target, attacker, type, originalType.isPrismatic() && type.isPrismatic());
        float accumulation = ElementTypeResolver.getAccumulation(source, stage);
        int points = ResonanceAccumulator.getEventPoints(target, attacker, accumulation, resistance);

        boolean shattered = ResonanceHandler.tryTriggerWindswept(target, type, windsweptActive);
        if (!originalType.isPrismatic() && !shattered) {
            ResonanceAccumulator.addDamagePoints(target, type, points);
        }
        boolean thresholdReached = !shattered
                && ResonanceAccumulator.getPoints(target, type) >= ResonanceAccumulator.THRESHOLD;

        float damage = ElementDamageAttributes.applyDamageModifiers(
                target, attacker, type, currentDamage * stageMultiplier, resistance);
        float frequency = ElementDamageAttributes.getResonanceFrequency(attacker);
        if (shattered) {
            // Keep the public shattered helper's crit and the event path's subsequent crit separate.
            damage = ResonanceHandler.triggerShattered(target, type, damage, frequency, attacker);
        } else if (thresholdReached) {
            damage = applyThresholdAndReset(target, attacker, type, damage, frequency);
        }

        CritResult result = CriticalHitCalculator.apply(attacker, damage, shattered || thresholdReached);
        ElementDamageDisplay.showDamage(target, result, type, resistance);
        ResonanceAccumulator.recordDamage(target, type);
        return result.damage();
    }

    static void dealElementDamage(Entity target, IElementalType type, float amount, float accumulation,
                                  Entity attacker, boolean bypassKnockback) {
        if (!(target instanceof LivingEntity livingTarget) || type == null) return;
        LivingEntity livingAttacker = attacker instanceof LivingEntity living ? living : null;

        float resistance = ElementDamageAttributes.getDirectResistance(livingTarget, livingAttacker, type);
        float damage = ElementDamageAttributes.applyDamageModifiers(livingTarget, livingAttacker, type, amount, resistance);
        int points = ResonanceAccumulator.getDirectPoints(livingTarget, accumulation, resistance);
        boolean thresholdReached = false;
        if (points > 0) {
            ResonanceAccumulator.addDamagePoints(livingTarget, type, points);
            thresholdReached = ResonanceAccumulator.getPoints(livingTarget, type) >= ResonanceAccumulator.THRESHOLD;
            if (thresholdReached) {
                damage = applyThresholdAndReset(livingTarget, livingAttacker, type, damage,
                        ElementDamageAttributes.getResonanceFrequency(livingAttacker));
            }
        }

        CritResult result = CriticalHitCalculator.apply(livingAttacker, damage, thresholdReached);
        ElementDamageDisplay.showDamage(livingTarget, result, type, resistance);
        hurtTarget(livingTarget, type, result.damage(), attacker, bypassKnockback);
        ResonanceAccumulator.recordDamage(livingTarget, type);
    }

    private static float applyThresholdAndReset(LivingEntity target, LivingEntity attacker, IElementalType type,
                                                float damage, float frequency) {
        float result = ResonanceHandler.applyThreshold(target, type, damage, frequency, attacker);
        ResonanceAccumulator.resetAfterThreshold(target, type);
        return result;
    }

    private static void hurtTarget(LivingEntity target, IElementalType type, float damage,
                                    Entity attacker, boolean bypassKnockback) {
        if (!(target.level() instanceof ServerLevel level)) return;
        var registry = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE);
        // Keep the direct API's physical damage source fallback for custom elements.
        ResourceLocation damageTypeId = ResourceLocation.fromNamespaceAndPath(
                AbloomMod.MODID, type.isCustom() ? "physical_dmg" : type.damageTypeId());
        var damageType = registry.getHolder(damageTypeId);
        if (damageType.isPresent()) {
            DamageSource source = new DamageSource(damageType.get(), attacker, attacker);
            withProcessingDamage(() -> target.hurt(source, damage));
            if (bypassKnockback) {
                target.setDeltaMovement(0.0, target.getDeltaMovement().y, 0.0);
            }
        }
    }
}
