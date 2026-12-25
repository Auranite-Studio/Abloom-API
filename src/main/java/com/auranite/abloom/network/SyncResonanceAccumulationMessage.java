package com.auranite.abloom.network;

import com.auranite.abloom.AbloomMod;
import com.auranite.abloom.init.AbloomModAttachments;
import com.auranite.abloom.util.IElementalType;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.HashMap;
import java.util.Map;

@EventBusSubscriber(modid = AbloomMod.MODID)
public record SyncResonanceAccumulationMessage(int entityId, Map<IElementalType, Integer> points)
        implements CustomPacketPayload {
    private static final int MAX_SYNCED_ELEMENTS = 256;

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(AbloomMod.MODID, "sync_resonance_accumulation");
    public static final Type<SyncResonanceAccumulationMessage> TYPE = new Type<>(ID);
    public static final StreamCodec<FriendlyByteBuf, SyncResonanceAccumulationMessage>
            STREAM_CODEC =
                    StreamCodec.ofMember(
                            SyncResonanceAccumulationMessage::encode,
                            SyncResonanceAccumulationMessage::new);

    public SyncResonanceAccumulationMessage {
        if (points.size() > MAX_SYNCED_ELEMENTS) {
            var visible = new HashMap<IElementalType, Integer>();
            points.entrySet().stream().sorted(Map.Entry.<IElementalType, Integer>comparingByValue().reversed()
                    .thenComparing(entry -> entry.getKey().name())).limit(MAX_SYNCED_ELEMENTS)
                    .forEach(entry -> visible.put(entry.getKey(), entry.getValue()));
            points = visible;
        }
        points = Map.copyOf(points);
    }

    public static SyncResonanceAccumulationMessage snapshot(LivingEntity entity) {
        var points = new HashMap<IElementalType, Integer>();
        AbloomModAttachments.getAccumulator(entity).forEach((type, count) -> {
            if (count > 0) points.put(type, count);
        });
        return new SyncResonanceAccumulationMessage(entity.getId(), points);
    }

    public SyncResonanceAccumulationMessage(FriendlyByteBuf buf) {
        this(buf.readInt(), readPoints(buf));
    }

    private static Map<IElementalType, Integer> readPoints(FriendlyByteBuf buf) {
        int size = buf.readInt();
        if (size < 0 || size > MAX_SYNCED_ELEMENTS) {
            throw new IllegalArgumentException("Invalid synchronized element count: " + size);
        }
        Map<IElementalType, Integer> map = new HashMap<>();
        for (int i = 0; i < size; i++) {
            String typeName = buf.readUtf();
            IElementalType type = IElementalType.byName(typeName).orElse(null);
            int points = buf.readInt();
            if (type != null) {
                map.put(type, points);
            }
        }
        return map;
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeInt(this.entityId);
        buf.writeInt(this.points.size());
        for (Map.Entry<IElementalType, Integer> entry : this.points.entrySet()) {
            buf.writeUtf(entry.getKey().name());
            buf.writeInt(entry.getValue());
        }
    }

    public void handle(IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            var player = ctx.player();
            if (player != null && player.level().getEntity(entityId) instanceof LivingEntity) {
                ClientResonanceAccumulationStorage.updateEntityAccumulation(entityId, points);
            }
        });
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    @SubscribeEvent
    public static void onPlayerStartTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getTarget() instanceof LivingEntity target) {
            var message = snapshot(target);
            if (!message.points().isEmpty()) PacketDistributor.sendToPlayer(player, message);
        }
    }
}
