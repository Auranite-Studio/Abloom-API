package com.auranite.abloom;

import com.auranite.abloom.client.ClientEventHandler;
import com.auranite.abloom.config.AbloomConfig;
import com.auranite.abloom.datapack.AbloomDataReloadListener;
import com.auranite.abloom.datapack.ArmorResistanceProvider;
import com.auranite.abloom.datapack.CustomElementProvider;
import com.auranite.abloom.datapack.ElementalWeaponProvider;
import com.auranite.abloom.handler.ElementDamageHandler;
import com.auranite.abloom.init.AbloomModAttachments;
import com.auranite.abloom.init.AbloomModAttributes;
import com.auranite.abloom.init.AbloomModEffects;
import com.auranite.abloom.init.AbloomModElementalProjectiles;
import com.auranite.abloom.init.AbloomModItems;
import com.auranite.abloom.init.AbloomModTabs;
import com.auranite.abloom.network.ClientEntityEffectsStorage;
import com.auranite.abloom.network.EffectDisplayNetworking;
import com.auranite.abloom.network.SpawnDamageNumberPacket;
import com.auranite.abloom.network.SpawnStatusTextPacket;
import com.auranite.abloom.network.SyncAbloomDataMessage;
import com.auranite.abloom.registries.ElementResistanceRegistry;
import com.auranite.abloom.registries.ElementalProjectileRegistry;
import com.auranite.abloom.util.ElementResistanceManager;
import com.auranite.abloom.util.TauntTargetGoal;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.util.Tuple;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.fml.util.thread.SidedThreadGroups;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadHandler;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;

@Mod("abloom")
public class AbloomMod {
    public static final Logger LOGGER = LogManager.getLogger(AbloomMod.class);
    public static final String MODID = "abloom";

    public AbloomMod(IEventBus modEventBus, ModContainer modContainer) {

        NeoForge.EVENT_BUS.register(this);

        if (FMLLoader.getDist().isClient()) {
            NeoForge.EVENT_BUS.register(new ClientEventHandler());
        }
        modEventBus.addListener(this::registerNetworking);
        modEventBus.addListener(EffectDisplayNetworking::register);

        modContainer.registerConfig(ModConfig.Type.CLIENT, AbloomConfig.CLIENT_SPEC);
        modContainer.registerConfig(ModConfig.Type.SERVER, AbloomConfig.SERVER_SPEC);

        modEventBus.addListener(AbloomConfig::onConfigLoad);
        modEventBus.addListener(AbloomConfig::onConfigReload);

        AbloomModAttachments.ATTACHMENT_TYPES.register(modEventBus);
        AbloomModEffects.REGISTRY.register(modEventBus);
        AbloomModItems.REGISTRY.register(modEventBus);
        AbloomModTabs.REGISTRY.register(modEventBus);
        AbloomModAttributes.REGISTRY.register(modEventBus);

        ElementDamageHandler.initEnchantmentElementMapping();
        NeoForge.EVENT_BUS.register(AbloomModEffects.class);
        ElementalProjectileRegistry.register(modEventBus);
        modEventBus.addListener(AbloomModElementalProjectiles::onCommonSetup);
        modEventBus.addListener(this::setup);
        modEventBus.addListener(this::onClientSetup);
    }

    private void setup(final FMLCommonSetupEvent event) {
        event.enqueueWork(
                () -> {
                    CustomElementProvider.loadFromResources();
                    ElementalWeaponProvider.loadFromResources();
                    ArmorResistanceProvider.loadFromResources();
                });
    }

    private void onClientSetup(final FMLClientSetupEvent event) {
        event.enqueueWork(
                () -> {
                    try {
                        new com.auranite.abloom.client.DamageNumbers(
                                net.neoforged.fml.loading.FMLPaths.CONFIGDIR.get());
                    } catch (Exception e) {
                        LOGGER.error("Failed to initialize DamageNumbers: {}", e.getMessage());
                    }
                });
    }

    private void handleSpawnDamageNumber(
            SpawnDamageNumberPacket packet,
            net.neoforged.neoforge.network.handling.IPayloadContext context) {
        context.enqueueWork(
                () -> {
                    com.auranite.abloom.client.DamageNumbers.getHandler()
                            .spawnDamageNumber(
                                    packet.entityId(),
                                    packet.damage(),
                                    packet.elementType(),
                                    packet.color(),
                                    packet.isCrit(),
                                    packet.hasBreak(),
                                    packet.isMultiCrit(),
                                    packet.resistancePercent());
                });
    }

    private void handleSpawnStatusText(
            SpawnStatusTextPacket packet,
            net.neoforged.neoforge.network.handling.IPayloadContext context) {
        context.enqueueWork(
                () -> {
                    com.auranite.abloom.client.DamageNumbers.getHandler()
                            .spawnStatusText(packet.entityId(), packet.text(), packet.color());
                });
    }

    private static boolean networkingRegistered = false;
    private static final Map<CustomPacketPayload.Type<?>, NetworkMessage<?>> MESSAGES =
            new HashMap<>();

    private record NetworkMessage<T extends CustomPacketPayload>(
            StreamCodec<? extends FriendlyByteBuf, T> reader, IPayloadHandler<T> handler) {}

    public static <T extends CustomPacketPayload> void addNetworkMessage(
            CustomPacketPayload.Type<T> id,
            StreamCodec<? extends FriendlyByteBuf, T> reader,
            IPayloadHandler<T> handler) {
        if (networkingRegistered)
            throw new IllegalStateException(
                    "Cannot register new network messages after networking has been registered");
        MESSAGES.put(id, new NetworkMessage<>(reader, handler));
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private void registerNetworking(final RegisterPayloadHandlersEvent event) {
        final PayloadRegistrar registrar = event.registrar(MODID);
        MESSAGES.forEach(
                (id, networkMessage) ->
                        registrar.playBidirectional(
                                id,
                                ((NetworkMessage) networkMessage).reader(),
                                ((NetworkMessage) networkMessage).handler()));

        // Register damage number packets
        registrar.playToClient(
                SpawnDamageNumberPacket.TYPE,
                SpawnDamageNumberPacket.STREAM_CODEC,
                (packet, context) -> handleSpawnDamageNumber(packet, context));
        registrar.playToClient(
                SpawnStatusTextPacket.TYPE,
                SpawnStatusTextPacket.STREAM_CODEC,
                (packet, context) -> handleSpawnStatusText(packet, context));

        networkingRegistered = true;
    }

    private static final Collection<Tuple<Runnable, Integer>> workQueue =
            new ConcurrentLinkedQueue<>();

    public static void queueServerWork(int tick, Runnable action) {
        if (Thread.currentThread().getThreadGroup() == SidedThreadGroups.SERVER)
            workQueue.add(new Tuple<>(action, tick));
    }

    @SubscribeEvent
    public void onPlayerLoggedOut(
            net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
        ClientEntityEffectsStorage.clearAll();
    }

    @SubscribeEvent
    public void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new AbloomDataReloadListener());
    }

    @SubscribeEvent
    public void onTagsUpdated(TagsUpdatedEvent event) {
        if (!event.shouldUpdateStaticData()) return;
        ElementResistanceRegistry.init(event.getRegistryAccess());
    }

    @SubscribeEvent
    public void onPlayerLoggedIn(
            net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player) {
            PacketDistributor.sendToPlayer(player, SyncAbloomDataMessage.getActive());
        }
    }

    @SubscribeEvent
    public void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof Mob mob && !mob.level().isClientSide()) {
            // Фильтр: только враждебные (MONSTER) и нейтральные мобы
            boolean isHostileOrNeutral =
                    mob.getType().getCategory() == MobCategory.MONSTER
                            || (!(mob instanceof net.minecraft.world.entity.animal.Animal)
                                    && !(mob
                                            instanceof
                                            net.minecraft.world.entity.animal.WaterAnimal));

            if (isHostileOrNeutral) {
                mob.goalSelector.addGoal(1, new TauntTargetGoal(mob));
            }
        }
    }

    @SubscribeEvent
    public void tick(ServerTickEvent.Post event) {
        List<Tuple<Runnable, Integer>> actions = new ArrayList<>();
        workQueue.forEach(
                work -> {
                    work.setB(work.getB() - 1);
                    if (work.getB() == 0) actions.add(work);
                });
        actions.forEach(e -> e.getA().run());
        workQueue.removeAll(actions);
    }

    @SubscribeEvent
    public void onWorldLoad(net.neoforged.neoforge.event.level.LevelEvent.Load event) {
        if (event.getLevel() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            net.minecraft.core.HolderLookup.Provider lookupProvider = serverLevel.registryAccess();
            ElementResistanceRegistry.init(lookupProvider);
            ElementResistanceManager.debugPrintRegistry();
        }
    }
}
