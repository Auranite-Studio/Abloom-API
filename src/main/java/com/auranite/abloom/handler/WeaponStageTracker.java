package com.auranite.abloom.handler;

import com.auranite.abloom.AbloomMod;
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
final class WeaponStageTracker {
    private static final int STALE_TICKS = 600;
    private static final Map<EntityPair, StageProgress> STAGES = new ConcurrentHashMap<>();

    private record EntityPair(int attackerId, int targetId) {
        boolean contains(int entityId) {
            return attackerId == entityId || targetId == entityId;
        }
    }

    private record StageProgress(int stage, long lastAccess) {}

    private WeaponStageTracker() {}

    static ElementalWeaponRegistry.StageData nextStage(LivingEntity attacker, LivingEntity target, DamageSource source) {
        Entity directEntity = source.getDirectEntity();
        if (attacker == null || (directEntity != null && ElementalProjectileRegistry.isElementalProjectile(directEntity))) {
            return null;
        }
        ResourceLocation weaponId = BuiltInRegistries.ITEM.getKey(attacker.getMainHandItem().getItem());
        if (!ElementalWeaponRegistry.hasStages(weaponId)) return null;
        var stages = ElementalWeaponRegistry.getStages(weaponId);
        if (stages.isEmpty()) return null;

        EntityPair key = new EntityPair(attacker.getId(), target.getId());
        StageProgress previous = STAGES.get(key);
        long currentTime = target.level().getGameTime();
        boolean cooldownExpired = ElementalWeaponRegistry.isCooldownExpired(attacker, target, currentTime);
        int stage;
        if (previous == null || previous.stage() == -1) {
            stage = 0;
        } else if (!cooldownExpired) {
            stage = (previous.stage() + 1) % stages.size();
        } else {
            // Preserve the existing reset marker: this hit and the next both use stage zero.
            stage = -1;
        }
        ElementalWeaponRegistry.resetStagesAndCooldown(attacker, target, currentTime);
        STAGES.put(key, new StageProgress(stage, currentTime));
        AbloomMod.LOGGER.debug("Multi-stage weapon {} uses stage {} (previous: {}, cooldown expired: {})",
                weaponId, stage, previous, cooldownExpired);
        return stages.get(stage == -1 ? 0 : stage);
    }

    static void cleanupStale(long currentTime) {
        STAGES.entrySet().removeIf(entry -> currentTime - entry.getValue().lastAccess() > STALE_TICKS);
    }

    static void removeEntity(LivingEntity entity) {
        STAGES.keySet().removeIf(key -> key.contains(entity.getId()));
        ElementalWeaponRegistry.cleanupEntityCooldowns(entity);
    }

    static void clear() {
        STAGES.clear();
        ElementalWeaponRegistry.clearCooldownTracking();
    }
}
