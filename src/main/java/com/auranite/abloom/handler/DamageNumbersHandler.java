package com.auranite.abloom.handler;

import com.auranite.abloom.util.IElementalType;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface DamageNumbersHandler {
    void onEntityHealthChange(@NotNull LivingEntity entity, float oldHealth, float newHealth);

    void spawnDamageNumber(
            int entityId,
            float damage,
            @Nullable IElementalType elementType,
            int color,
            boolean isCrit,
            boolean hasBreak,
            boolean isMultiCrit,
            float resistancePercent);

    void spawnStatusText(int entityId, @NotNull Component text, int color);
}
