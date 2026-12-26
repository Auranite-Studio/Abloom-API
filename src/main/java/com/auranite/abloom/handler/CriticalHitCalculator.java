package com.auranite.abloom.handler;

import com.auranite.abloom.handler.ElementalCombatListener.ResonanceCritical;
import com.auranite.abloom.init.AbloomModAttributes;
import com.auranite.abloom.util.IElementalType;
import com.auranite.abloom.registries.ElementalWeaponRegistry;

import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;

/** Regular hits use attacker and weapon stats. Combat listeners supply resonance crits. */
final class CriticalHitCalculator {
    private static final ResonanceCritical NO_RESONANCE_CRIT = new ResonanceCritical(0, 0);

    private CriticalHitCalculator() {}

    static CritResult apply(LivingEntity attacker, float damage, boolean resonance) {
        return apply(attacker, damage, resonance, ElementTypeResolver.weaponStats(attacker), null, null);
    }

    static CritResult apply(LivingEntity attacker, float damage, boolean resonance,
            ElementalWeaponRegistry.WeaponData weapon, LivingEntity target, IElementalType type) {
        if (attacker == null) return new CritResult(damage, false, false);

        if (resonance) {
            if (target == null || type == null) return new CritResult(damage, false, false);
            var critical = NO_RESONANCE_CRIT;
            for (var listener : ElementDamageHandler.LISTENERS) {
                critical = listener.modifyResonanceCritical(target, attacker, type, critical);
            }
            if (critical.chance() <= 0.0) return new CritResult(damage, false, false);
            return roll(attacker.level().random, damage, critical.chance(), critical.bonus());
        }

        double chance = ElementDamageAttributes.getValue(attacker, AbloomModAttributes.CRIT_CHANCE)
                + weapon.critChance();
        double bonus = ElementDamageAttributes.getValue(attacker, AbloomModAttributes.CRIT_DMG)
                + weapon.critDamage();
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
