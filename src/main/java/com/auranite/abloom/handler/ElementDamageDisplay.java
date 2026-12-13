package com.auranite.abloom.handler;

import com.auranite.abloom.init.AbloomModEffects;
import com.auranite.abloom.network.SpawnDamageNumberPacket;
import com.auranite.abloom.network.SpawnStatusTextPacket;
import com.auranite.abloom.registries.CustomElementRegistry;
import com.auranite.abloom.util.ElementType;
import com.auranite.abloom.util.IElementalType;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;

/** Server-side damage/status packets. */
final class ElementDamageDisplay {
    private ElementDamageDisplay() {}

    static void showDamage(
            LivingEntity entity, CritResult result, IElementalType type, float resistance) {
        if (entity.level().isClientSide) return;

        PacketDistributor.sendToPlayersTrackingEntity(
                entity,
                new SpawnDamageNumberPacket(
                        entity.getId(),
                        result.damage(),
                        type,
                        getDamageColor(type),
                        result.isCrit(),
                        entity.hasEffect(AbloomModEffects.BREAK),
                        result.isMultiCrit(),
                        resistance * 100.0f));
    }

    static void spawnStatusText(LivingEntity entity, Component text, int color) {
        if (entity.level().isClientSide) return;
        PacketDistributor.sendToPlayersTrackingEntity(
                entity, new SpawnStatusTextPacket(entity.getId(), text, color));
    }

    static int getDamageColor(IElementalType type) {
        if (type == null) return 0xFFFFFF;
        if (type.isCustom()) return CustomElementRegistry.getColor(type);
        return switch ((ElementType) type) {
            case FIRE -> 0xFF5500;
            case PHYSICAL -> 0xC0C0C0;
            case WIND -> 0x00FFFF;
            case WATER -> 0x0080FF;
            case EARTH -> 0x8B4513;
            case ICE -> 0x00BFFF;
            case ELECTRIC -> 0xFF19FF;
            case ENERGY -> 0xFFFF00;
            case NATURAL -> 0x32CD32;
            case QUANTUM -> 0x9400D3;
            case ETHER -> 0x24B3A7;
            case LIGHT -> 0xFFF1A5;
            case SHADOW -> 0x4B0082;
            case PRISMATIC -> -1;
        };
    }
}
