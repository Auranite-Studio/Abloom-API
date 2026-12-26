package com.auranite.abloom.handler;

import com.auranite.abloom.registries.ElementalWeaponRegistry.StageData;
import com.auranite.abloom.util.IElementalType;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/** Server-side extensions for resolved hits and both kinds of resonance. */
public interface ElementalCombatListener {
    record Hit(LivingEntity target, @Nullable LivingEntity attacker, DamageSource source,
               IElementalType type, @Nullable StageData stage, boolean direct) {}

    /** Call next exactly once, synchronously. Direct hits include hurt and its Post event. */
    default float aroundHit(Hit hit, float amount, Supplier<Float> next) {
        return next.get();
    }

    default float modifyAmount(Hit hit, float amount) { return amount; }

    /** Force a shattered hit without consuming points or the Windswept cooldown. */
    default boolean forceShattered(Hit hit) { return false; }

    record ResonanceCritical(double chance, double bonus) {}

    /** Called before the roll for threshold, forced and standalone shattered explosions.
     * Chance and bonus start at zero. Each listener receives the previous listener's result.
     * Chance 1 guarantees a single critical. Bonus 0.4 adds 40% damage. */
    default ResonanceCritical modifyResonanceCritical(LivingEntity target, LivingEntity attacker,
            IElementalType type, ResonanceCritical current) {
        return current;
    }

    default void onCriticalRoll(Hit hit, boolean critical) {}

    /** Reports both flags from the same roll; damage may still be cancelled after this callback. */
    default void onCriticalRoll(Hit hit, boolean critical, boolean doubleCritical) {
        onCriticalRoll(hit, critical);
    }

    default MobEffectInstance modifyEffect(LivingEntity target, @Nullable LivingEntity attacker,
            IElementalType type, MobEffectInstance effect) { return effect; }

    /** Also called when a previous, stronger effect prevented an update. */
    default void onResonance(LivingEntity target, @Nullable LivingEntity attacker,
            IElementalType type, boolean shattered, boolean effectApplied) {}
}
