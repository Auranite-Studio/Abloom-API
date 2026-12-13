package com.auranite.abloom.network;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

@EventBusSubscriber(modid = "abloom")
public record SyncEntityEffectsMessage(int entityId, List<MobEffectInstance> effects)
        implements CustomPacketPayload {
    private static final int MAX_SYNCED_EFFECTS = 256;

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath("abloom", "sync_entity_effects");
    public static final StreamCodec<FriendlyByteBuf, SyncEntityEffectsMessage> STREAM_CODEC =
            StreamCodec.ofMember(SyncEntityEffectsMessage::encode, SyncEntityEffectsMessage::new);
    public static final CustomPacketPayload.Type<SyncEntityEffectsMessage> TYPE;

    public SyncEntityEffectsMessage(FriendlyByteBuf buf) {
        this(buf.readInt(), readEffects(buf));
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeInt(this.entityId);
        buf.writeInt(this.effects.size());

        for (MobEffectInstance effect : this.effects) {
            writeEffectInstance(buf, effect);
        }
    }

    private static List<MobEffectInstance> readEffects(FriendlyByteBuf buf) {
        int size = buf.readInt();
        if (size < 0 || size > MAX_SYNCED_EFFECTS) {
            throw new IllegalArgumentException("Invalid synchronized effect count: " + size);
        }
        List<MobEffectInstance> effects = new ArrayList<>(size);

        for (int i = 0; i < size; ++i) {
            MobEffectInstance effect = readEffectInstance(buf);
            if (effect != null) {
                effects.add(effect);
            }
        }

        return effects;
    }

    private static MobEffectInstance readEffectInstance(FriendlyByteBuf buf) {
        ResourceLocation effectId = buf.readResourceLocation();
        int duration = buf.readInt();
        int amplifier = buf.readInt();
        boolean visible = buf.readBoolean();
        boolean showIcon = buf.readBoolean();

        MobEffect effect = BuiltInRegistries.MOB_EFFECT.get(effectId);
        if (effect == null) {
            return null;
        }
        Holder<MobEffect> holder = BuiltInRegistries.MOB_EFFECT.wrapAsHolder(effect);
        return new MobEffectInstance(holder, duration, amplifier, false, visible, showIcon);
    }

    private static void writeEffectInstance(FriendlyByteBuf buf, MobEffectInstance effect) {
        Holder<MobEffect> holder = effect.getEffect();
        ResourceLocation effectId =
                holder.unwrapKey()
                        .map(key -> key.location())
                        .orElseThrow(() -> new IllegalArgumentException("Unknown MobEffect"));
        buf.writeResourceLocation(effectId);
        buf.writeInt(effect.getDuration());
        buf.writeInt(effect.getAmplifier());
        buf.writeBoolean(effect.isVisible());
        buf.writeBoolean(effect.showIcon());
    }

    public static SyncEntityEffectsMessage decode(FriendlyByteBuf buf) {
        return new SyncEntityEffectsMessage(buf);
    }

    public CustomPacketPayload.@NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public void handle(IPayloadContext ctx) {
        ctx.enqueueWork(
                () -> {
                    Player player = ctx.player();
                    if (player != null) {
                        Level level = player.level();
                        Entity entity = level.getEntity(this.entityId);
                        if (entity instanceof LivingEntity) {
                            LivingEntity livingEntity = (LivingEntity) entity;
                            if (this.effects.isEmpty()) {
                                ClientEntityEffectsStorage.removeEntityEffects(this.entityId);
                            } else {
                                ClientEntityEffectsStorage.updateEntityEffects(
                                        this.entityId, this.effects);
                            }
                        }
                    }
                });
    }

    @SubscribeEvent
    public static void onPlayerStartTracking(PlayerEvent.StartTracking event) {
        if (!event.getEntity().level().isClientSide()
                && event.getTarget() instanceof LivingEntity
                && event.getEntity() instanceof ServerPlayer) {
            ServerPlayer player = (ServerPlayer) event.getEntity();
            LivingEntity targetEntity = (LivingEntity) event.getTarget();
            ArrayList<MobEffectInstance> effects = new ArrayList<>(targetEntity.getActiveEffects());
            if (effects.isEmpty()) {
                return;
            }

            PacketDistributor.sendToPlayer(
                    player, new SyncEntityEffectsMessage(targetEntity.getId(), effects));
        }
    }

    @SubscribeEvent
    public static void updateAllEntityEffects(MobEffectEvent.Added event) {
        LivingEntity entity = event.getEntity();
        if (!entity.level().isClientSide && entity.level() instanceof ServerLevel) {
            List<MobEffectInstance> currentEffects = new ArrayList<>(entity.getActiveEffects());
            boolean effectExists =
                    currentEffects.stream()
                            .anyMatch(
                                    (effect) ->
                                            effect.getEffect()
                                                    .equals(
                                                            ((MobEffectInstance)
                                                                            java.util.Objects
                                                                                    .requireNonNull(
                                                                                            event
                                                                                                    .getEffectInstance()))
                                                                    .getEffect()));
            if (!effectExists) {
                currentEffects.add(event.getEffectInstance());
            }

            PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                    entity,
                    new SyncEntityEffectsMessage(entity.getId(), new ArrayList<>(currentEffects)));
        }
    }

    @SubscribeEvent
    public static void updateAllEntityEffects(MobEffectEvent.Remove event) {
        syncEffectsAfterRemoval(event.getEffectInstance(), event.getEntity());
    }

    @SubscribeEvent
    public static void updateAllEntityEffects(MobEffectEvent.Expired event) {
        LivingEntity target = event.getEntity();
        syncEffectsAfterRemoval(event.getEffectInstance(), target);
    }

    public static void syncEffectsAfterRemoval(
            MobEffectInstance effectInstance, LivingEntity entity2) {
        if (!entity2.level().isClientSide()) {
            List<MobEffectInstance> effects =
                    entity2.getActiveEffects().stream()
                            .filter(
                                    (effect) ->
                                            effectInstance == null
                                                    || effect.getEffect().value()
                                                            != effectInstance.getEffect().value())
                            .toList();
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                    entity2, new SyncEntityEffectsMessage(entity2.getId(), effects));
        }
    }

    static {
        TYPE = new CustomPacketPayload.Type<>(ID);
    }
}
