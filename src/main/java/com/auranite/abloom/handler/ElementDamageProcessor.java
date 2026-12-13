package com.auranite.abloom.handler;

import com.auranite.abloom.AbloomMod;
import com.auranite.abloom.registries.ElementalWeaponRegistry.WeaponData;
import com.auranite.abloom.util.IElementalType;

import net.minecraft.core.registries.Registries;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.function.Supplier;

/**
 * Coordinates the event and direct API paths, retaining their distinct damage/accumulation rules.
 */
final class ElementDamageProcessor {
    private static final ThreadLocal<Boolean> IS_PROCESSING_DAMAGE =
            ThreadLocal.withInitial(() -> false);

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

    private static float doProcessLivingHurt(
            LivingEntity target, DamageSource source, float currentDamage) {
        if (currentDamage <= 0 || target.level().isClientSide) return currentDamage;
        LivingEntity attacker = source.getEntity() instanceof LivingEntity living ? living : null;
        WeaponData weapon = ElementTypeResolver.weaponStats(attacker);
        var stage = WeaponStageTracker.nextStage(attacker, target, source);
        IElementalType type = stage == null
                ? ElementTypeResolver.getElementTypeFromSource(source, weapon) : stage.element();
        IElementalType override = ElementTypeResolver.getOverrideFromEnchantments(attacker);
        if (override != null) type = override;
        if (type == null) {
            ElementDamageDisplay.showDamage(target, new CritResult(currentDamage, false, false), null, 0);
            return currentDamage;
        }
        boolean prismatic = type.isPrismatic();
        type = PrismConversionHandler.convert(target, attacker, type);
        float amount = currentDamage * (stage == null ? 1 : stage.damageMultiplier());
        float accumulation = ElementTypeResolver.getAccumulation(source, stage, weapon);
        Hit hit = new Hit(target, attacker, type, weapon, false, prismatic);
        Result result = hit.calculate(amount, accumulation);
        hit.commit(result);
        return result.crit().damage();
    }

    private enum Resonance { NONE, THRESHOLD, SHATTERED }

    private record Result(CritResult crit, float resistance, int points, Resonance resonance) {}

    /** Direct hits use supplied points and skip the attack-only stage and conversion rules. */
    private record Hit(LivingEntity target, LivingEntity attacker, IElementalType type,
            WeaponData weapon, boolean direct, boolean prismatic) {
        Result calculate(float amount, float accumulation) {
            float resistance = ElementDamageAttributes.getResistance(target, attacker, type, type.isPrismatic());
            float damage = ElementDamageAttributes.applyDamageModifiers(target, attacker, type, amount, resistance);
            if (damage <= 0) return new Result(new CritResult(0, false, false), resistance, 0, Resonance.NONE);
            int points = 0;
            Resonance resonance = Resonance.NONE;
            if (ResonanceHandler.canResonate(type)) {
                if (!direct && ResonanceHandler.canTriggerWindswept(target, type)) {
                    resonance = Resonance.SHATTERED;
                } else if (!prismatic) {
                    points = direct ? ResonanceAccumulator.getDirectPoints(target, accumulation, resistance)
                            : ResonanceAccumulator.getEventPoints(target, attacker, accumulation, resistance);
                    if ((!direct || points > 0) && (long) ResonanceAccumulator.getPoints(target, type)
                            + points >= ResonanceAccumulator.THRESHOLD) {
                        resonance = Resonance.THRESHOLD;
                    }
                }
            }
            if (resonance != Resonance.NONE) {
                float frequency = ElementDamageAttributes.getResonanceFrequency(attacker, weapon.resonanceFrequency());
                damage *= ResonanceHandler.multiplier(type, frequency);
            }
            CritResult crit = CriticalHitCalculator.apply(attacker, Math.max(0, damage),
                    resonance != Resonance.NONE, weapon);
            return new Result(crit, resistance, points, resonance);
        }

        void commit(Result result) {
            if (result.crit().damage() <= 0) return;
            if (target.isAlive()) {
                if (result.resonance() == Resonance.THRESHOLD) {
                    ResonanceAccumulator.resetElementPoints(target, type);
                } else {
                    ResonanceAccumulator.addDamagePoints(target, type, result.points());
                }
                if (result.resonance() == Resonance.SHATTERED) ResonanceHandler.consumeWindswept(target);
                if (result.resonance() != Resonance.NONE) {
                    ResonanceHandler.applyEffect(target, type, attacker, result.resonance() == Resonance.SHATTERED);
                }
            }
            ElementDamageDisplay.showDamage(target, result.crit(), type, result.resistance());
        }
    }

    static void dealElementDamage(Entity target, IElementalType type, float amount,
            float accumulation, Entity attacker, boolean bypassKnockback) {
        if (!(target instanceof LivingEntity livingTarget) || type == null || amount <= 0
                || !(target.level() instanceof ServerLevel level)) return;
        var registry = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE);
        String id = type.damageTypeId();
        ResourceLocation damageId = id.contains(":") ? ResourceLocation.parse(id)
                : ResourceLocation.fromNamespaceAndPath(AbloomMod.MODID, id);
        var damageType = registry.getHolder(damageId);
        if (damageType.isEmpty() && type.isCustom()) {
            damageType = registry.getHolder(ResourceLocation.fromNamespaceAndPath(AbloomMod.MODID, "physical_dmg"));
        }
        if (damageType.isEmpty()) return;
        DamageSource source = new DamageSource(damageType.get(), attacker, attacker) {
            @Override
            public boolean is(TagKey<DamageType> tag) {
                return (bypassKnockback && tag.equals(DamageTypeTags.NO_KNOCKBACK)) || super.is(tag);
            }
        };
        LivingEntity livingAttacker = attacker instanceof LivingEntity living ? living : null;
        Hit hit = new Hit(livingTarget, livingAttacker, type, ElementTypeResolver.weaponStats(livingAttacker),
                true, type.isPrismatic());
        Result result = hit.calculate(amount, accumulation);
        float damage = result.crit().damage();
        if (damage > 0 && withProcessingDamage(() -> livingTarget.hurt(source, damage))) {
            hit.commit(result);
        }
    }
}
