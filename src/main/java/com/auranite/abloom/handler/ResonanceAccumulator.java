package com.auranite.abloom.handler;

import com.auranite.abloom.init.AbloomModAttachments;
import com.auranite.abloom.init.AbloomModAttributes;
import com.auranite.abloom.init.AbloomModEffects;
import com.auranite.abloom.network.SyncResonanceAccumulationMessage;
import com.auranite.abloom.util.ElementResistanceManager;
import com.auranite.abloom.util.ElementType;
import com.auranite.abloom.util.IElementalType;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;

import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Accumulation math, attachment access, synchronization and inactivity tracking. */
final class ResonanceAccumulator {
    static final int THRESHOLD = 100;
    private static final int RESET_DELAY_TICKS = 300;
    private static float baseAccumulation = 0.0f;
    private static final Map<Integer, Map<IElementalType, Long>> LAST_DAMAGE_TIME = new ConcurrentHashMap<>();
    private static final Map<Integer, WeakReference<LivingEntity>> LIVING_ENTITIES = new ConcurrentHashMap<>();
    private static final Object LAST_DAMAGE_LOCK = new Object();

    private ResonanceAccumulator() {}

    static float getBaseAccumulation() {
        return baseAccumulation;
    }

    static void setBaseAccumulation(float value) {
        baseAccumulation = value;
    }

    static int getEventPoints(LivingEntity target, LivingEntity attacker, float accumulation, float resistance) {
        accumulation *= getWetnessMultiplier(target);
        if (attacker != null) {
            accumulation *= 1.0f + (float) ElementDamageAttributes.getValue(
                    attacker, AbloomModAttributes.RESONANCE_ACCUMULATION_BUILDUP);
        }
        return calculatePoints((int) baseAccumulation + accumulation, resistance);
    }

    static int getDirectPoints(LivingEntity target, float accumulation, float resistance) {
        // Direct damage applies Wetness to base points too, and does not apply buildup.
        return calculatePoints(((int) baseAccumulation + accumulation) * getWetnessMultiplier(target), resistance);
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

    /** Threshold hits are synchronized after their points have been reset. */
    static void addDamagePoints(LivingEntity entity, IElementalType type, int points) {
        AbloomModAttachments.addPoints(entity, type, points);
        int currentPoints = getPoints(entity, type);
        if (currentPoints > 0 && currentPoints < THRESHOLD) sync(entity);
    }

    static void resetAfterThreshold(LivingEntity entity, IElementalType type) {
        AbloomModAttachments.resetPoints(entity, type);
        sync(entity);
    }

    static void addElementPoints(LivingEntity entity, IElementalType type, int points) {
        AbloomModAttachments.addPoints(entity, type,
                ElementResistanceManager.calculateAccumulationPoints(entity, type, points));
        recordDamage(entity, type);
        sync(entity);
    }

    static void resetElementPoints(LivingEntity entity, IElementalType type) {
        AbloomModAttachments.resetPoints(entity, type);
        synchronized (LAST_DAMAGE_LOCK) {
            LAST_DAMAGE_TIME.computeIfPresent(entity.getId(), (id, times) -> {
                times.remove(type);
                return times.isEmpty() ? null : times;
            });
            if (!LAST_DAMAGE_TIME.containsKey(entity.getId())) LIVING_ENTITIES.remove(entity.getId());
        }
        sync(entity);
    }

    static void resetAllElementPoints(LivingEntity entity) {
        // Keep the existing API behavior: this reset covers built-in elements only.
        for (ElementType type : ElementType.values()) AbloomModAttachments.resetPoints(entity, type);
        removeEntity(entity);
        sync(entity);
    }

    static void recordDamage(LivingEntity entity, IElementalType type) {
        synchronized (LAST_DAMAGE_LOCK) {
            LAST_DAMAGE_TIME.computeIfAbsent(entity.getId(), id -> new HashMap<>())
                    .put(type, entity.level().getGameTime());
            LIVING_ENTITIES.put(entity.getId(), new WeakReference<>(entity));
        }
    }

    static void resetInactivePoints(long currentTime) {
        long expiryTime = currentTime - RESET_DELAY_TICKS;
        synchronized (LAST_DAMAGE_LOCK) {
            var entities = LAST_DAMAGE_TIME.entrySet().iterator();
            while (entities.hasNext()) {
                var entry = entities.next();
                WeakReference<LivingEntity> reference = LIVING_ENTITIES.get(entry.getKey());
                LivingEntity entity = reference != null ? reference.get() : null;
                if (entity == null || !entity.isAlive()) {
                    entities.remove();
                    LIVING_ENTITIES.remove(entry.getKey());
                    continue;
                }

                Iterator<Map.Entry<IElementalType, Long>> times = entry.getValue().entrySet().iterator();
                while (times.hasNext()) {
                    var time = times.next();
                    if (time.getValue() <= expiryTime) {
                        AbloomModAttachments.resetPoints(entity, time.getKey());
                        sync(entity);
                        times.remove();
                    }
                }
                if (entry.getValue().isEmpty()) {
                    entities.remove();
                    LIVING_ENTITIES.remove(entry.getKey());
                }
            }
        }
    }

    static void sync(LivingEntity entity) {
        if (entity.level().isClientSide) return;
        Map<IElementalType, Integer> nonZeroPoints = new HashMap<>();
        AbloomModAttachments.getAccumulator(entity).forEach((type, points) -> {
            if (points > 0) nonZeroPoints.put(type, points);
        });
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(entity,
                new SyncResonanceAccumulationMessage(entity.getId(), nonZeroPoints));
    }

    static void removeEntity(LivingEntity entity) {
        synchronized (LAST_DAMAGE_LOCK) {
            LAST_DAMAGE_TIME.remove(entity.getId());
            LIVING_ENTITIES.remove(entity.getId());
        }
    }

    static void clear() {
        synchronized (LAST_DAMAGE_LOCK) {
            LAST_DAMAGE_TIME.clear();
            LIVING_ENTITIES.clear();
        }
    }
}
