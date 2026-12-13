package com.auranite.abloom.handler;

import com.auranite.abloom.registries.ElementalProjectileRegistry;
import com.auranite.abloom.registries.ElementalWeaponRegistry;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Owns progression for each attacker/target pair; weapon definitions remain in the registry. */
public final class WeaponStageTracker {
    private static final int STALE_TICKS = 600;
    private static final Map<EntityPair, StageProgress> STAGES = new ConcurrentHashMap<>();

    private record EntityPair(int attackerId, int targetId) {
        boolean contains(int entityId) {
            return attackerId == entityId || targetId == entityId;
        }
    }

    // A combo belongs to the pair, even when the main hand changes.
    record StageProgress(int stage, long lastAttack, boolean repeatFirst) {
        static StageProgress advance(StageProgress previous, long now, int delay, int count) {
            if (previous == null || previous.repeatFirst()) return new StageProgress(0, now, false);
            if (now - previous.lastAttack() >= delay) return new StageProgress(0, now, true);
            return new StageProgress((previous.stage() + 1) % count, now, false);
        }
    }

    private WeaponStageTracker() {}

    static ElementalWeaponRegistry.StageData nextStage(
            LivingEntity attacker, LivingEntity target, DamageSource source) {
        Entity directEntity = source.getDirectEntity();
        if (attacker == null
                || (directEntity != null
                        && ElementalProjectileRegistry.isElementalProjectile(directEntity))) {
            return null;
        }
        ResourceLocation weaponId =
                BuiltInRegistries.ITEM.getKey(attacker.getMainHandItem().getItem());
        if (!ElementalWeaponRegistry.hasStages(weaponId)) return null;
        var stages = ElementalWeaponRegistry.getStages(weaponId);
        if (stages.isEmpty()) return null;

        EntityPair key = new EntityPair(attacker.getId(), target.getId());
        long now = target.level().getGameTime();
        int delay = ElementalWeaponRegistry.getAttackCooldownTicks(attacker);
        StageProgress progress = STAGES.compute(key,
                (pair, old) -> StageProgress.advance(old, now, delay, stages.size()));
        return stages.get(progress.stage());
    }

    public static boolean expired(LivingEntity attacker, LivingEntity target, long now) {
        var previous = STAGES.get(new EntityPair(attacker.getId(), target.getId()));
        return previous == null || now - previous.lastAttack()
                >= ElementalWeaponRegistry.getAttackCooldownTicks(attacker);
    }

    /** Refresh the timestamp without consuming a stage. */
    public static void markAttack(LivingEntity attacker, LivingEntity target, long now) {
        STAGES.compute(new EntityPair(attacker.getId(), target.getId()), (key, previous) ->
                previous == null ? new StageProgress(0, now, true)
                        : new StageProgress(previous.stage(), now, previous.repeatFirst()));
    }

    static void cleanupStale(long currentTime) {
        STAGES.entrySet()
                .removeIf(entry -> currentTime - entry.getValue().lastAttack() > STALE_TICKS);
    }

    public static void removeEntity(LivingEntity entity) {
        STAGES.keySet().removeIf(key -> key.contains(entity.getId()));
    }

    public static void clear() {
        STAGES.clear();
    }
}
