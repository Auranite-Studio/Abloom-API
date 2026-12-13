package com.auranite.abloom.handler;

import com.auranite.abloom.init.AbloomModAttachments;
import com.auranite.abloom.init.AbloomModAttributes;
import com.auranite.abloom.init.AbloomModEffects;
import com.auranite.abloom.network.SyncResonanceAccumulationMessage;
import com.auranite.abloom.util.ElementResistanceManager;
import com.auranite.abloom.util.IElementalType;

import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.WeakHashMap;
import java.util.Map;

/** Accumulation math, attachment access, synchronization and inactivity tracking. */
final class ResonanceAccumulator {
    static final int THRESHOLD = 100;
    private static final int RESET_DELAY_TICKS = 300;
    private static float baseAccumulation = 0.0f;
    // Server thread only. Weak keys allow unloaded entities to disappear even without a leave event.
    private static final Map<LivingEntity, Map<IElementalType, Long>> LAST_DAMAGE_TIME =
            new WeakHashMap<>();

    private ResonanceAccumulator() {}

    static float getBaseAccumulation() {
        return baseAccumulation;
    }

    static void setBaseAccumulation(float value) {
        baseAccumulation = value;
    }

    static int getEventPoints(
            LivingEntity target, LivingEntity attacker, float accumulation, float resistance) {
        accumulation *= getWetnessMultiplier(target);
        if (attacker != null) {
            accumulation *=
                    1.0f
                            + (float)
                                    ElementDamageAttributes.getValue(
                                            attacker,
                                            AbloomModAttributes.RESONANCE_ACCUMULATION_BUILDUP);
        }
        return calculatePoints((int) baseAccumulation + accumulation, resistance);
    }

    static int getDirectPoints(LivingEntity target, float accumulation, float resistance) {
        // Direct damage applies Wetness to base points too, and does not apply buildup.
        return calculatePoints(
                ((int) baseAccumulation + accumulation) * getWetnessMultiplier(target), resistance);
    }

    static int calculatePoints(float points, float resistance) {
        return Math.round(Math.round(points) * Math.max(0.001f, 1.0f - resistance));
    }

    private static float getWetnessMultiplier(LivingEntity target) {
        var wetness = target.getEffect(AbloomModEffects.WETNESS);
        return wetness == null ? 1.0f : 1.0f + (wetness.getAmplifier() + 1) * 0.5f;
    }

    static int getPoints(LivingEntity entity, IElementalType type) {
        return AbloomModAttachments.getPoints(entity, type);
    }

    static void addDamagePoints(LivingEntity entity, IElementalType type, int points) {
        if (points > 0) AbloomModAttachments.addPoints(entity, type, points);
        if (getPoints(entity, type) <= 0) return;
        LAST_DAMAGE_TIME.computeIfAbsent(entity, ignored -> new HashMap<>())
                .put(type, entity.level().getGameTime());
        if (points > 0) sync(entity);
    }

    static void addElementPoints(LivingEntity entity, IElementalType type, int points) {
        if (entity.level().isClientSide || !ResonanceHandler.canResonate(type)) return;
        addDamagePoints(entity, type,
                ElementResistanceManager.calculateAccumulationPoints(entity, type, points));
    }

    static void resetElementPoints(LivingEntity entity, IElementalType type) {
        if (entity.level().isClientSide) return;
        AbloomModAttachments.resetPoints(entity, type);
        var times = LAST_DAMAGE_TIME.get(entity);
        if (times != null) {
            times.remove(type);
            if (times.isEmpty()) removeEntity(entity);
        }
        sync(entity);
    }

    static void resetAllElementPoints(LivingEntity entity) {
        if (entity.level().isClientSide) return;
        AbloomModAttachments.clearAllPoints(entity);
        removeEntity(entity);
        sync(entity);
    }

    static void resetInactivePoints(long currentTime) {
        var changed = new ArrayList<LivingEntity>();
        LAST_DAMAGE_TIME.entrySet().removeIf(entry -> {
            var entity = entry.getKey();
            if (entity == null || !entity.isAlive()) return true;
            var times = entry.getValue();
            boolean expired = times.entrySet().removeIf(time -> {
                if (currentTime - time.getValue() < RESET_DELAY_TICKS) return false;
                AbloomModAttachments.resetPoints(entity, time.getKey());
                return true;
            });
            if (expired) changed.add(entity);
            return times.isEmpty();
        });
        changed.forEach(ResonanceAccumulator::sync);
    }

    static void sync(LivingEntity entity) {
        if (entity.level().isClientSide) return;
        Map<IElementalType, Integer> nonZeroPoints = new HashMap<>();
        AbloomModAttachments.getAccumulator(entity)
                .forEach(
                        (type, points) -> {
                            if (points > 0) nonZeroPoints.put(type, points);
                        });
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                entity, new SyncResonanceAccumulationMessage(entity.getId(), nonZeroPoints));
    }

    static void removeEntity(LivingEntity entity) {
        LAST_DAMAGE_TIME.remove(entity);
    }

    static void clear() {
        LAST_DAMAGE_TIME.clear();
    }
}
