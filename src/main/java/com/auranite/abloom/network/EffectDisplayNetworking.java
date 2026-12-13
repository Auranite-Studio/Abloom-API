package com.auranite.abloom.network;

import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.ArrayList;
import java.util.HashMap;

@EventBusSubscriber(modid = "abloom")
public class EffectDisplayNetworking {
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(
                SyncEntityEffectsMessage.TYPE,
                SyncEntityEffectsMessage.STREAM_CODEC,
                SyncEntityEffectsMessage::handle);
        registrar.playToClient(
                SyncResonanceAccumulationMessage.TYPE,
                SyncResonanceAccumulationMessage.STREAM_CODEC,
                SyncResonanceAccumulationMessage::handle);
        registrar.playToClient(
                SyncAbloomDataMessage.TYPE,
                SyncAbloomDataMessage.STREAM_CODEC,
                SyncAbloomDataMessage::handle);
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        LivingEntity entity = event.getEntity();
        if (!entity.level().isClientSide) {
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                    entity, new SyncEntityEffectsMessage(entity.getId(), new ArrayList<>()));
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                    entity, new SyncResonanceAccumulationMessage(entity.getId(), new HashMap<>()));
        }
    }
}
