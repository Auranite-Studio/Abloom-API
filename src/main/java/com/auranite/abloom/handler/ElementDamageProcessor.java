package com.auranite.abloom.handler;

import com.auranite.abloom.AbloomMod;
import com.auranite.abloom.registries.ElementalWeaponRegistry.WeaponData;
import com.auranite.abloom.util.IElementalType;
import com.auranite.abloom.util.DamageModificationManager;

import net.minecraft.core.registries.Registries;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

import java.util.ArrayDeque;
import java.util.Deque;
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

    // A later listener may start another hit between Pre and Post on the same server thread.
    private static final ThreadLocal<Deque<Pending>> PENDING = ThreadLocal.withInitial(ArrayDeque::new);

    static void clearPending() {
        PENDING.remove();
    }

    static void beforeDamage(LivingDamageEvent.Pre event) {
        if (isProcessingDamage() || event.getEntity().level().isClientSide) return;
        Pending pending = prepare(event.getEntity(), event.getSource(), event.getOriginalDamage(), event.getNewDamage());
        event.setNewDamage(pending.damage());
        PENDING.get().push(pending);
    }

    static void afterDamage(LivingDamageEvent.Post event) {
        if (event.getSource() instanceof DirectSource source && event.getEntity() == source.target) {
            source.dealt = event.getNewDamage();
            return;
        }
        if (isProcessingDamage() || event.getEntity().level().isClientSide) return;
        Deque<Pending> stack = PENDING.get();
        Pending pending = stack.peek();
        if (pending == null || pending.target() != event.getEntity() || pending.source() != event.getSource()) return;
        stack.pop().finish(event.getNewDamage());
    }

    /** Manual callers have no Post event. Their final callback decides the outcome. */
    static float process(LivingEntity target, DamageSource source, float original, float current) {
        Pending pending = prepare(target, source, original, current);
        pending.finish(pending.damage());
        return pending.damage();
    }

    private record Pending(LivingEntity target, DamageSource source, Hit hit, float damage) {
        void finish(float actual) {
            if (hit != null && damage > 0 && actual > 0) {
                withProcessingDamage(() -> {
                    hit.commit(actual);
                    return null;
                });
            }
        }
    }

    private static Pending prepare(LivingEntity target, DamageSource source, float base, float current) {
        float input = DamageModificationManager.processHighPriorityDamage(target, source, base, current);
        Hit hit = input > 0 && !target.level().isClientSide ? Hit.resolve(target, source) : null;
        float calculated = hit == null ? input : withProcessingDamage(() -> hit.process(input));
        float damage = DamageModificationManager.processLowPriorityDamage(target, source, base, calculated);
        return new Pending(target, source, hit, Math.max(0, damage));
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

    private enum Resonance { NONE, THRESHOLD, SHATTERED, FORCED }

    private record Result(CritResult crit, float resistance, int points, Resonance resonance) {}

    /** One invocation owns the roll and all pending changes until the hit is confirmed. */
    private static final class Hit {
        private final ElementalCombatListener.Hit context;
        private final WeaponData weapon;
        private final boolean prismatic;
        private final float accumulation;
        private final PrismConversionHandler.Conversion conversion;
        private Result result;

        Hit(ElementalCombatListener.Hit context, WeaponData weapon, boolean prismatic,
                float accumulation, PrismConversionHandler.Conversion conversion) {
            this.context = context;
            this.weapon = weapon;
            this.prismatic = prismatic;
            this.accumulation = accumulation;
            this.conversion = conversion;
        }

        static Hit resolve(LivingEntity target, DamageSource source) {
            LivingEntity attacker = source.getEntity() instanceof LivingEntity living ? living : null;
            var weapon = ElementTypeResolver.weaponStats(attacker);
            var attack = ElementTypeResolver.resolve(target, attacker, source, weapon);
            if (attack.type() == null) return null;
            var conversion = PrismConversionHandler.resolve(target, attacker, attack.type());
            var context = new ElementalCombatListener.Hit(target, attacker, source,
                    conversion.type(), attack.stage(), false);
            return new Hit(context, weapon, attack.type().isPrismatic(), attack.accumulation(), conversion);
        }

        float process(float amount) {
            return around(context.stage() == null ? amount : amount * context.stage().damageMultiplier(), 0);
        }

        private float around(float amount, int index) {
            var listeners = ElementDamageHandler.LISTENERS;
            if (index < listeners.size()) {
                return listeners.get(index).aroundHit(context, amount, () -> around(amount, index + 1));
            }
            float modified = amount;
            for (var listener : listeners) modified = listener.modifyAmount(context, modified);
            result = calculate(modified, accumulation);
            float damage = result.crit().damage();
            if (context.direct() && damage > 0) {
                DirectSource source = (DirectSource) context.source();
                if (withProcessingDamage(() -> context.target().hurt(source, damage))) commit(source.dealt);
            }
            return damage;
        }

        Result calculate(float amount, float accumulation) {
            var target = context.target();
            var attacker = context.attacker();
            var type = context.type();
            boolean direct = context.direct();
            float resistance = ElementDamageAttributes.getResistance(target, attacker, type, type.isPrismatic());
            float damage = ElementDamageAttributes.applyDamageModifiers(target, attacker, type, amount, resistance);
            if (damage <= 0) return new Result(new CritResult(0, false, false), resistance, 0, Resonance.NONE);
            int points = 0;
            Resonance resonance = Resonance.NONE;
            if (ResonanceHandler.canResonate(type)) {
                boolean forced = false;
                for (var listener : ElementDamageHandler.LISTENERS) forced |= listener.forceShattered(context);
                if (forced) {
                    resonance = Resonance.FORCED;
                } else if (!direct && ResonanceHandler.canTriggerWindswept(target, type)) {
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
                    resonance != Resonance.NONE, weapon, target, type);
            for (var listener : ElementDamageHandler.LISTENERS) {
                listener.onCriticalRoll(context, ElementDamageHandler.isCritical(crit),
                        ElementDamageHandler.isDoubleCritical(crit));
            }
            return new Result(crit, resistance, points, resonance);
        }

        void commit(float actual) {
            if (result == null || !(actual > 0) || !(result.crit().damage() > 0)) return;
            var target = context.target();
            var attacker = context.attacker();
            var type = context.type();
            if (conversion != null) conversion.apply(target, attacker);
            if (target.isAlive()) {
                if (result.resonance() == Resonance.THRESHOLD) {
                    ResonanceAccumulator.resetElementPoints(target, type);
                } else {
                    ResonanceAccumulator.addDamagePoints(target, type, result.points());
                }
                if (result.resonance() == Resonance.SHATTERED) ResonanceHandler.consumeWindswept(target);
                if (result.resonance() != Resonance.NONE) {
                    ResonanceHandler.applyEffect(target, type, attacker, result.resonance() != Resonance.THRESHOLD);
                }
            }
            var roll = result.crit();
            ElementDamageDisplay.showDamage(target, new CritResult(actual, roll.isCrit(), roll.isMultiCrit()),
                    type, result.resistance());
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
        var source = new DirectSource(damageType.get(), attacker, livingTarget, bypassKnockback);
        LivingEntity livingAttacker = attacker instanceof LivingEntity living ? living : null;
        var context = new ElementalCombatListener.Hit(livingTarget, livingAttacker, source, type, null, true);
        new Hit(context, ElementTypeResolver.weaponStats(livingAttacker), type.isPrismatic(), accumulation, null)
                .process(amount);
    }

    /** Carries the damage confirmed by Post back to the originating direct call. */
    private static final class DirectSource extends DamageSource {
        private final LivingEntity target;
        private final boolean bypassKnockback;
        private float dealt;

        DirectSource(net.minecraft.core.Holder<DamageType> type, Entity attacker,
                LivingEntity target, boolean bypassKnockback) {
            super(type, attacker, attacker);
            this.target = target;
            this.bypassKnockback = bypassKnockback;
        }

        @Override
        public boolean is(TagKey<DamageType> tag) {
            return (bypassKnockback && tag.equals(DamageTypeTags.NO_KNOCKBACK)) || super.is(tag);
        }
    }
}
