package com.auranite.abloom.network;

import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ClientEntityEffectsStorage {
    // Every message is a complete snapshot, so all durations share the same receive tick.
    private record Snapshot(List<MobEffectInstance> effects, long received) {}
    private static final Map<Integer, Snapshot> SNAPSHOTS = new HashMap<>();

    public static void updateEntityEffects(int entityId, List<MobEffectInstance> effects) {
        if (effects.isEmpty()) removeEntityEffects(entityId);
        else SNAPSHOTS.put(entityId, new Snapshot(List.copyOf(effects), getCurrentGameTick()));
    }

    private static long getCurrentGameTick() {
        var level = Minecraft.getInstance().level;
        return level != null ? level.getGameTime() : System.currentTimeMillis() / 50L;
    }

    public static int getRemainingTicks(int entityId, Holder<MobEffect> effectHolder, int snapshotDuration) {
        Snapshot snapshot = SNAPSHOTS.get(entityId);
        if (snapshot == null) return -1;
        for (var effect : snapshot.effects()) {
            if (effect.getEffect().equals(effectHolder)) {
                long elapsed = Math.max(0, getCurrentGameTick() - snapshot.received());
                return (int) Math.max(-1, snapshotDuration - elapsed);
            }
        }
        return -1;
    }

    public static List<MobEffectInstance> getEntityEffects(int entityId) {
        Snapshot snapshot = SNAPSHOTS.get(entityId);
        return snapshot == null ? List.of() : snapshot.effects();
    }

    public static void removeEntityEffects(int entityId) {
        SNAPSHOTS.remove(entityId);
    }

    public static boolean hasEntityEffects(int entityId) {
        return SNAPSHOTS.containsKey(entityId);
    }

    public static void clearAll() {
        SNAPSHOTS.clear();
    }
}
