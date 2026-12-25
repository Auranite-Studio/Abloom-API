package com.auranite.abloom.handler;

import com.auranite.abloom.handler.ElementalCombatListener.ResonanceCritical;
import com.auranite.abloom.init.AbloomModAttributes;
import com.auranite.abloom.util.IElementalType;
import com.auranite.abloom.registries.ElementalWeaponRegistry;

import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;

/** Shares the crit roll while keeping weapon and resonance attributes independent. */
final class CriticalHitCalculator {
    private CriticalHitCalculator() {}

    static CritResult apply(LivingEntity attacker, float damage, boolean resonance) {
        return apply(attacker, damage, resonance, ElementTypeResolver.weaponStats(attacker), null, null);
    }

    static CritResult apply(LivingEntity attacker, float damage, boolean resonance,
            ElementalWeaponRegistry.WeaponData weapon, LivingEntity target, IElementalType type) {
        if (attacker == null) return new CritResult(damage, false, false);

        double chance;
        double bonus;
        if (resonance) {
            chance =
                    ElementDamageAttributes.getValue(
                            attacker, AbloomModAttributes.RESONANCE_CRIT_CHANCE);
            bonus =
                    ElementDamageAttributes.getValue(
                            attacker, AbloomModAttributes.RESONANCE_CRIT_DMG);
            if (target != null && type != null && !ElementDamageHandler.LISTENERS.isEmpty()) {
                var critical = new ResonanceCritical(chance, bonus);
                for (var listener : ElementDamageHandler.LISTENERS) {
                    critical = listener.modifyResonanceCritical(target, attacker, type, critical);
                }
                chance = critical.chance();
                bonus = critical.bonus();
            }
        } else {
            chance =
                    ElementDamageAttributes.getValue(attacker, AbloomModAttributes.CRIT_CHANCE)
                            + weapon.critChance();
            bonus =
                    ElementDamageAttributes.getValue(attacker, AbloomModAttributes.CRIT_DMG)
                            + weapon.critDamage();
        }

        // A disabled resonance crit does not consume a random value. Regular hits still do.
        if (resonance && chance <= 0.0) return new CritResult(damage, false, false);
        return roll(attacker.level().random, damage, chance, bonus);
    }

    static CritResult roll(RandomSource random, float damage, double chance, double bonus) {
        chance = Math.max(0.0, Math.min(2.0, chance));
        bonus = Math.max(0.0, Math.min(10.0, bonus));
        if (random.nextFloat() < chance) {
            float critDamage = damage * (1.0f + (float) bonus);
            boolean multiCrit = chance > 1.0 && random.nextFloat() < chance - 1.0;
            if (multiCrit) critDamage *= 2.0f;
            return new CritResult(critDamage, true, multiCrit);
        }
        return new CritResult(damage, false, false);
    }
}
