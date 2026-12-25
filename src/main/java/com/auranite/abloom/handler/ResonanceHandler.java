package com.auranite.abloom.handler;

import com.auranite.abloom.AbloomMod;
import com.auranite.abloom.datapack.CustomElementData;
import com.auranite.abloom.init.AbloomModEffects;
import com.auranite.abloom.registries.CustomElementRegistry;
import com.auranite.abloom.util.ElementType;
import com.auranite.abloom.util.IElementalType;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;

import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Resonance effects, status text, frequency multipliers and Windswept cooldowns. */
final class ResonanceHandler {
    private static final int WINDSWEPT_COOLDOWN_TICKS = 100;
    private static final Map<Integer, Long> WINDSWEPT_COOLDOWNS = new ConcurrentHashMap<>();
    private static final EnumMap<ElementType, ResonanceDefinition> DEFINITIONS =
            createDefinitions();

    private record ResonanceDefinition(Holder<MobEffect> effect, int duration, String statusKey) {}

    static boolean canResonate(IElementalType type) {
        if (type == null || type.isPrismatic()) return false;
        return !type.isCustom() || CustomElementRegistry.getData(type)
                .map(CustomElementData::canResonanceAccumulation).orElse(false);
    }

    static float multiplier(IElementalType type, float frequency) {
        float base = type.isCustom()
                ? (float) CustomElementRegistry.getData(type).orElseThrow().resonanceDmgMultiplier()
                : ElementType.getBaseThresholdMultiplier((ElementType) type);
        return base + frequency * 0.01f;
    }

    private ResonanceHandler() {}

    private static EnumMap<ElementType, ResonanceDefinition> createDefinitions() {
        EnumMap<ElementType, ResonanceDefinition> definitions = new EnumMap<>(ElementType.class);
        definitions.put(
                ElementType.FIRE,
                new ResonanceDefinition(AbloomModEffects.BURN, 240, "overheating"));
        definitions.put(
                ElementType.PHYSICAL,
                new ResonanceDefinition(AbloomModEffects.RUPTURE, 240, "rupture"));
        definitions.put(
                ElementType.WIND,
                new ResonanceDefinition(AbloomModEffects.WINDSWEPT, 300, "wind_whirlwind"));
        definitions.put(
                ElementType.EARTH,
                new ResonanceDefinition(AbloomModEffects.STUN, 80, "earth_petrify"));
        definitions.put(
                ElementType.WATER,
                new ResonanceDefinition(AbloomModEffects.WETNESS, 300, "water_flood"));
        definitions.put(
                ElementType.ICE,
                new ResonanceDefinition(AbloomModEffects.FREEZE, 280, "ice_freeze"));
        definitions.put(
                ElementType.ELECTRIC,
                new ResonanceDefinition(AbloomModEffects.SHOCK, 280, "electric_shock"));
        definitions.put(
                ElementType.ENERGY,
                new ResonanceDefinition(AbloomModEffects.OVERLOAD, 280, "energy_overload"));
        definitions.put(
                ElementType.NATURAL,
                new ResonanceDefinition(AbloomModEffects.BLOOM, 240, "natural_bloom"));
        definitions.put(
                ElementType.QUANTUM,
                new ResonanceDefinition(AbloomModEffects.BREAK, 80, "quantum_flux"));
        definitions.put(
                ElementType.ETHER,
                new ResonanceDefinition(AbloomModEffects.CORRUPTION, 240, "ether_resonance"));
        definitions.put(
                ElementType.LIGHT,
                new ResonanceDefinition(AbloomModEffects.DISPERSION, 300, "light_dispersion"));
        definitions.put(
                ElementType.SHADOW,
                new ResonanceDefinition(AbloomModEffects.ECLIPSE, 280, "shadow_eclipse"));
        return definitions;
    }

    static boolean canTriggerWindswept(LivingEntity target, IElementalType type) {
        if (type == ElementType.WIND || !target.hasEffect(AbloomModEffects.WINDSWEPT)) return false;
        Long lastTime = WINDSWEPT_COOLDOWNS.get(target.getId());
        return lastTime == null || target.level().getGameTime() - lastTime >= WINDSWEPT_COOLDOWN_TICKS;
    }

    static void consumeWindswept(LivingEntity target) {
        WINDSWEPT_COOLDOWNS.put(target.getId(), target.level().getGameTime());
        ElementDamageDisplay.spawnStatusText(
                target, Component.translatable("elemental.tooltip.vortex_convert"), 0x00FFFF);
    }

    static float triggerShattered(LivingEntity target, IElementalType type, float damage,
            float frequency, LivingEntity attacker) {
        if (target == null || target.level().isClientSide || !canResonate(type)) return damage;
        float amplified = damage * multiplier(type, frequency);
        applyEffect(target, type, attacker, true);
        return CriticalHitCalculator.apply(attacker, amplified, true,
                ElementTypeResolver.weaponStats(attacker), target, type).damage();
    }

    static void applyEffect(LivingEntity target, IElementalType type, LivingEntity attacker, boolean shattered) {
        boolean applied = applyResonance(target, type, attacker, shattered);
        for (var listener : ElementDamageHandler.LISTENERS) {
            listener.onResonance(target, attacker, type, shattered, applied);
        }
    }

    private static boolean addEffect(LivingEntity target, LivingEntity attacker, IElementalType type,
            MobEffectInstance effect) {
        for (var listener : ElementDamageHandler.LISTENERS) {
            effect = listener.modifyEffect(target, attacker, type, effect);
        }
        return target.addEffect(effect);
    }

    private static boolean applyResonance(LivingEntity target, IElementalType type, LivingEntity attacker, boolean shattered) {
        if (type.isCustom()) {
            var data = CustomElementRegistry.getData(type).orElseThrow();
            boolean applied = applyCustomEffect(target, attacker, type, data.resonanceEffect(), shattered);
            ElementDamageDisplay.spawnStatusText(
                    target, getCustomStatusText(type), CustomElementRegistry.getColor(type));
            return applied;
        }

        ElementType builtin = (ElementType) type;
        ResonanceDefinition definition = DEFINITIONS.get(builtin);
        // PRISMATIC has conversion, but no threshold effect to apply.
        if (definition == null) return false;
        int duration = shattered ? definition.duration() / 2 : definition.duration();
        boolean applied;
        if (builtin == ElementType.LIGHT && !shattered) {
            applied = applyDispersion(target, attacker, duration);
        } else {
            applied = addEffect(target, attacker, type, new MobEffectInstance(definition.effect(), duration, 0, false, true));
        }
        int color = ElementDamageDisplay.getDamageColor(type);
        // Normal LIGHT/QUANTUM resonance text historically uses its own color.
        if (!shattered && builtin == ElementType.LIGHT) color = 0xFFFFE0;
        if (!shattered && builtin == ElementType.QUANTUM) color = 0xFF00FF;
        ElementDamageDisplay.spawnStatusText(
                target,
                Component.translatable("elemental.tooltip." + definition.statusKey()),
                color);
        return applied;
    }

    private static boolean applyDispersion(LivingEntity target, LivingEntity attacker, int duration) {
        int amplifier = 0;
        var dispersion = target.getEffect(AbloomModEffects.DISPERSION);
        if (dispersion != null) {
            amplifier = dispersion.getAmplifier();
            if (amplifier < 2) amplifier++;
            target.removeEffect(AbloomModEffects.DISPERSION);
        }
        boolean applied = addEffect(target, attacker, ElementType.LIGHT,
                new MobEffectInstance(
                        AbloomModEffects.DISPERSION, duration, amplifier, false, true));
        if (attacker != null) {
            attacker.removeEffect(AbloomModEffects.REFLECTION_BUFF);
            attacker.addEffect(
                    new MobEffectInstance(
                            AbloomModEffects.REFLECTION_BUFF, 45 * 20, amplifier, false, true));
        }
        return applied;
    }

    private static boolean applyCustomEffect(
            LivingEntity target,
            LivingEntity attacker,
            IElementalType type,
            CustomElementData.ResonanceEffectConfig config,
            boolean shattered) {
        if (config == null) return false;
        try {
            var effect = BuiltInRegistries.MOB_EFFECT.getHolder(config.effect());
            if (effect.isEmpty()) {
                AbloomMod.LOGGER.warn(
                        "Resonance effect {} not found for custom element {}",
                        config.effect(),
                        type.name());
                return false;
            }
            int duration = shattered ? config.duration() / 2 : config.duration();
            return addEffect(target, attacker, type,
                    new MobEffectInstance(effect.get(), duration, config.amplifier(), false, true));
        } catch (Exception e) {
            AbloomMod.LOGGER.error(
                    "Failed to apply resonance effect for custom element {}", type.name(), e);
            return false;
        }
    }

    private static Component getCustomStatusText(IElementalType type) {
        if (type instanceof ElementType.CustomElementType custom) {
            String key = custom.getRawResonanceTranslationKey();
            if (key != null && !key.isEmpty()) return Component.translatable(key);
        }
        return Component.translatable("elemental.tooltip.resonance", type.getDisplayName());
    }

    static IElementalType getActiveResonanceType(LivingEntity target) {
        for (var entry : DEFINITIONS.entrySet()) {
            if (target.hasEffect(entry.getValue().effect())) return entry.getKey();
        }
        // Resolve custom effects against the current registry, so reloads do not leave cached
        // definitions.
        for (String name : ElementType.getCustomTypeNames()) {
            IElementalType type = ElementType.getCustomTypeByName(name).orElse(null);
            if (type == null) continue;
            var config = CustomElementRegistry.getResonanceEffectConfig(type);
            if (config.isPresent()) {
                var effect = BuiltInRegistries.MOB_EFFECT.getHolder(config.get().effect());
                if (effect.isPresent() && target.hasEffect(effect.get())) return type;
            }
        }
        return null;
    }

    static void removeEntity(LivingEntity entity) {
        WINDSWEPT_COOLDOWNS.remove(entity.getId());
    }

    static void clear() {
        WINDSWEPT_COOLDOWNS.clear();
    }
}
