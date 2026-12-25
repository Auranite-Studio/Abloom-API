package com.auranite.abloom.handler;

import com.auranite.abloom.init.AbloomModEffects;
import com.auranite.abloom.util.ElementType;

import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;

import java.util.EnumMap;
import java.util.Map;

/** One source of effect identities for threshold hits, Prism conversion and client icons. */
public record BuiltinResonance(Holder<MobEffect> effect, int duration, String statusKey) {
    private static final EnumMap<ElementType, BuiltinResonance> THRESHOLDS = new EnumMap<>(ElementType.class);

    static {
        THRESHOLDS.put(ElementType.FIRE, new BuiltinResonance(AbloomModEffects.BURN, 240, "overheating"));
        THRESHOLDS.put(ElementType.PHYSICAL, new BuiltinResonance(AbloomModEffects.RUPTURE, 240, "rupture"));
        THRESHOLDS.put(ElementType.WIND, new BuiltinResonance(AbloomModEffects.WINDSWEPT, 300, "wind_whirlwind"));
        THRESHOLDS.put(ElementType.EARTH, new BuiltinResonance(AbloomModEffects.STUN, 80, "earth_petrify"));
        THRESHOLDS.put(ElementType.WATER, new BuiltinResonance(AbloomModEffects.WETNESS, 300, "water_flood"));
        THRESHOLDS.put(ElementType.ICE, new BuiltinResonance(AbloomModEffects.FREEZE, 280, "ice_freeze"));
        THRESHOLDS.put(ElementType.ELECTRIC, new BuiltinResonance(AbloomModEffects.SHOCK, 280, "electric_shock"));
        THRESHOLDS.put(ElementType.ENERGY, new BuiltinResonance(AbloomModEffects.OVERLOAD, 280, "energy_overload"));
        THRESHOLDS.put(ElementType.NATURAL, new BuiltinResonance(AbloomModEffects.BLOOM, 240, "natural_bloom"));
        THRESHOLDS.put(ElementType.QUANTUM, new BuiltinResonance(AbloomModEffects.BREAK, 80, "quantum_flux"));
        THRESHOLDS.put(ElementType.ETHER, new BuiltinResonance(AbloomModEffects.CORRUPTION, 240, "ether_resonance"));
        THRESHOLDS.put(ElementType.LIGHT, new BuiltinResonance(AbloomModEffects.DISPERSION, 300, "light_dispersion"));
        THRESHOLDS.put(ElementType.SHADOW, new BuiltinResonance(AbloomModEffects.ECLIPSE, 280, "shadow_eclipse"));
    }

    static Iterable<Map.Entry<ElementType, BuiltinResonance>> thresholds() {
        return THRESHOLDS.entrySet();
    }

    static BuiltinResonance forType(ElementType type) {
        return THRESHOLDS.get(type);
    }

    public static Holder<MobEffect> effectFor(ElementType type) {
        return type == ElementType.PRISMATIC ? AbloomModEffects.PRISM : forType(type).effect();
    }

    public static ElementType typeFor(Holder<MobEffect> effect) {
        if (effect.is(AbloomModEffects.PRISM.getKey())) return ElementType.PRISMATIC;
        for (var entry : thresholds()) {
            if (effect.value() == entry.getValue().effect().value()) return entry.getKey();
        }
        return null;
    }
}
