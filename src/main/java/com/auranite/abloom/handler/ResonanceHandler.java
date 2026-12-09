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
    private static final EnumMap<ElementType, ResonanceDefinition> DEFINITIONS = createDefinitions();

    private record ResonanceDefinition(Holder<MobEffect> effect, int duration, String statusKey) {}
    private record ResonanceResult(float damage, boolean applied) {}

    private ResonanceHandler() {}

    private static EnumMap<ElementType, ResonanceDefinition> createDefinitions() {
        EnumMap<ElementType, ResonanceDefinition> definitions = new EnumMap<>(ElementType.class);
        definitions.put(ElementType.FIRE, new ResonanceDefinition(AbloomModEffects.BURN, 240, "overheating"));
        definitions.put(ElementType.PHYSICAL, new ResonanceDefinition(AbloomModEffects.RUPTURE, 240, "rupture"));
        definitions.put(ElementType.WIND, new ResonanceDefinition(AbloomModEffects.WINDSWEPT, 300, "wind_whirlwind"));
        definitions.put(ElementType.EARTH, new ResonanceDefinition(AbloomModEffects.STUN, 80, "earth_petrify"));
        definitions.put(ElementType.WATER, new ResonanceDefinition(AbloomModEffects.WETNESS, 300, "water_flood"));
        definitions.put(ElementType.ICE, new ResonanceDefinition(AbloomModEffects.FREEZE, 280, "ice_freeze"));
        definitions.put(ElementType.ELECTRIC, new ResonanceDefinition(AbloomModEffects.SHOCK, 280, "electric_shock"));
        definitions.put(ElementType.ENERGY, new ResonanceDefinition(AbloomModEffects.OVERLOAD, 280, "energy_overload"));
        definitions.put(ElementType.NATURAL, new ResonanceDefinition(AbloomModEffects.BLOOM, 240, "natural_bloom"));
        definitions.put(ElementType.QUANTUM, new ResonanceDefinition(AbloomModEffects.BREAK, 80, "quantum_flux"));
        definitions.put(ElementType.ETHER, new ResonanceDefinition(AbloomModEffects.CORRUPTION, 240, "ether_resonance"));
        definitions.put(ElementType.LIGHT, new ResonanceDefinition(AbloomModEffects.DISPERSION, 300, "light_dispersion"));
        definitions.put(ElementType.SHADOW, new ResonanceDefinition(AbloomModEffects.ECLIPSE, 280, "shadow_eclipse"));
        return definitions;
    }

    static boolean tryTriggerWindswept(LivingEntity target, IElementalType type, boolean windsweptActive) {
        if (!windsweptActive || type.name().equals("WIND")) return false;
        long currentTime = target.level().getGameTime();
        long lastTime = WINDSWEPT_COOLDOWNS.getOrDefault(target.getId(), 0L);
        if (currentTime - lastTime < WINDSWEPT_COOLDOWN_TICKS) return false;

        ElementDamageDisplay.spawnStatusText(target, Component.translatable("elemental.tooltip.vortex_convert"), 0x00FFFF);
        WINDSWEPT_COOLDOWNS.put(target.getId(), currentTime);
        return true;
    }

    static float applyThreshold(LivingEntity target, IElementalType type, float damage,
                                float frequency, LivingEntity attacker) {
        return applyResonance(target, type, damage, frequency, attacker, false).damage();
    }

    static float triggerShattered(LivingEntity target, IElementalType type, float damage,
                                  float frequency, LivingEntity attacker) {
        if (target == null || type == null || target.level().isClientSide) return damage;
        ResonanceResult result = applyResonance(target, type, damage, frequency, attacker, true);
        return result.applied() ? CriticalHitCalculator.apply(attacker, result.damage(), true).damage() : result.damage();
    }

    private static ResonanceResult applyResonance(LivingEntity target, IElementalType type, float damage,
                                                  float frequency, LivingEntity attacker, boolean shattered) {
        if (type.isCustom()) {
            var customData = CustomElementRegistry.getData(type);
            if (customData.isEmpty()) {
                AbloomMod.LOGGER.warn("Custom element {} has no CustomElementData, skipping resonance", type.name());
                return new ResonanceResult(damage, false);
            }
            var data = customData.get();
            if (!data.canResonanceAccumulation()) {
                AbloomMod.LOGGER.debug("Custom element {} does not support resonance accumulation", type.name());
                return new ResonanceResult(damage, false);
            }
            applyCustomEffect(target, type, data.resonanceEffect(), shattered);
            ElementDamageDisplay.spawnStatusText(target, getCustomStatusText(type), CustomElementRegistry.getColor(type));
            float multiplier = (float) data.resonanceDmgMultiplier() + frequency * 0.01f;
            return new ResonanceResult(damage * multiplier, true);
        }

        ElementType builtin = (ElementType) type;
        ResonanceDefinition definition = DEFINITIONS.get(builtin);
        // PRISMATIC has conversion, but no threshold effect to apply.
        if (definition == null) return new ResonanceResult(damage, false);
        int duration = shattered ? definition.duration() / 2 : definition.duration();
        if (builtin == ElementType.LIGHT && !shattered) {
            applyDispersion(target, attacker, duration);
        } else {
            target.addEffect(new MobEffectInstance(definition.effect(), duration, 0, false, true));
        }
        int color = ElementDamageDisplay.getDamageColor(type);
        // Normal LIGHT/QUANTUM resonance text historically uses its own color.
        if (!shattered && builtin == ElementType.LIGHT) color = 0xFFFFE0;
        if (!shattered && builtin == ElementType.QUANTUM) color = 0xFF00FF;
        ElementDamageDisplay.spawnStatusText(target,
                Component.translatable("elemental.tooltip." + definition.statusKey()), color);
        return new ResonanceResult(damage * (ElementType.getBaseThresholdMultiplier(builtin) + frequency * 0.01f), true);
    }

    private static void applyDispersion(LivingEntity target, LivingEntity attacker, int duration) {
        int amplifier = 0;
        var dispersion = target.getEffect(AbloomModEffects.DISPERSION);
        if (dispersion != null) {
            amplifier = dispersion.getAmplifier();
            if (amplifier < 2) amplifier++;
            target.removeEffect(AbloomModEffects.DISPERSION);
        }
        target.addEffect(new MobEffectInstance(AbloomModEffects.DISPERSION, duration, amplifier, false, true));
        if (attacker != null) {
            attacker.removeEffect(AbloomModEffects.REFLECTION_BUFF);
            attacker.addEffect(new MobEffectInstance(AbloomModEffects.REFLECTION_BUFF, 45 * 20, amplifier, false, true));
        }
    }

    private static void applyCustomEffect(LivingEntity target, IElementalType type,
                                          CustomElementData.ResonanceEffectConfig config, boolean shattered) {
        if (config == null) return;
        try {
            var effect = BuiltInRegistries.MOB_EFFECT.getHolder(config.effect());
            if (effect.isEmpty()) {
                AbloomMod.LOGGER.warn("Resonance effect {} not found for custom element {}", config.effect(), type.name());
                return;
            }
            int duration = shattered ? config.duration() / 2 : config.duration();
            target.addEffect(new MobEffectInstance(effect.get(), duration, config.amplifier(), false, true));
        } catch (Exception e) {
            AbloomMod.LOGGER.error("Failed to apply resonance effect for custom element {}", type.name(), e);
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
        // Resolve custom effects against the current registry, so reloads do not leave cached definitions.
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
