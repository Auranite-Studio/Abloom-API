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
import net.minecraft.world.entity.LivingEntity;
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
    public static final CustomPacketPayload.Type<SyncEntityEffectsMessage> TYPE = new Type<>(ID);

    public SyncEntityEffectsMessage {
        effects = effects.stream().limit(MAX_SYNCED_EFFECTS).map(MobEffectInstance::new).toList();
    }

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
        ctx.enqueueWork(() -> {
            var player = ctx.player();
            if (player != null && player.level().getEntity(entityId) instanceof LivingEntity) {
                ClientEntityEffectsStorage.updateEntityEffects(entityId, effects);
            }
        });
    }

    @SubscribeEvent
    public static void onPlayerStartTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getTarget() instanceof LivingEntity target
                && !target.getActiveEffects().isEmpty()) {
            PacketDistributor.sendToPlayer(player,
                    new SyncEntityEffectsMessage(target.getId(), List.copyOf(target.getActiveEffects())));
        }
    }

    @SubscribeEvent
    public static void updateAllEntityEffects(MobEffectEvent.Added event) {
        LivingEntity entity = event.getEntity();
        if (!(entity.level() instanceof ServerLevel)) return;
        var effects = new ArrayList<>(entity.getActiveEffects());
        var added = event.getEffectInstance();
        if (added != null && effects.stream().noneMatch(e -> e.getEffect().equals(added.getEffect()))) {
            effects.add(added);
        }
        broadcast(entity, effects);
    }

    @SubscribeEvent
    public static void updateAllEntityEffects(MobEffectEvent.Remove event) {
        syncEffectsAfterRemoval(event.getEffectInstance(), event.getEntity());
    }

    @SubscribeEvent
    public static void updateAllEntityEffects(MobEffectEvent.Expired event) {
        syncEffectsAfterRemoval(event.getEffectInstance(), event.getEntity());
    }

    public static void syncEffectsAfterRemoval(MobEffectInstance removed, LivingEntity entity) {
        if (entity.level().isClientSide) return;
        var remaining = entity.getActiveEffects().stream()
                .filter(effect -> removed == null || !effect.getEffect().equals(removed.getEffect())).toList();
        broadcast(entity, remaining);
    }

    private static void broadcast(LivingEntity entity, List<MobEffectInstance> effects) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(entity,
                new SyncEntityEffectsMessage(entity.getId(), effects));
    }
}
