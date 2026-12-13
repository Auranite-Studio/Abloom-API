package com.auranite.abloom.network;

import com.auranite.abloom.AbloomMod;
import com.auranite.abloom.datapack.ArmorResistanceProvider;
import com.auranite.abloom.datapack.CustomElementProvider;
import com.auranite.abloom.datapack.DatapackJsonResources;
import com.auranite.abloom.datapack.ElementalWeaponProvider;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Synchronizes the active server datapack data used by Abloom's registries. */
public record SyncAbloomDataMessage(
        List<JsonResource> customElements, List<JsonResource> weapons, List<JsonResource> armor)
        implements CustomPacketPayload {
    private static final int MAX_RESOURCES = 2048;
    private static final int MAX_JSON_LENGTH = 16_384;
    private static final int MAX_TOTAL_JSON_BYTES = 1_500_000;

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(AbloomMod.MODID, "sync_datapack_data");
    public static final Type<SyncAbloomDataMessage> TYPE = new Type<>(ID);
    public static final StreamCodec<FriendlyByteBuf, SyncAbloomDataMessage> STREAM_CODEC =
            StreamCodec.ofMember(SyncAbloomDataMessage::encode, SyncAbloomDataMessage::new);

    private static volatile SyncAbloomDataMessage active =
            new SyncAbloomDataMessage(List.of(), List.of(), List.of());

    public SyncAbloomDataMessage {
        customElements = List.copyOf(customElements);
        weapons = List.copyOf(weapons);
        armor = List.copyOf(armor);
        var budget = new Budget();
        for (var group : List.of(customElements, weapons, armor)) {
            budget.checkSize(group.size());
            for (var resource : group) budget.add(resource.json());
        }
    }

    public SyncAbloomDataMessage(FriendlyByteBuf buf) {
        this(buf, new Budget());
    }

    private SyncAbloomDataMessage(FriendlyByteBuf buf, Budget budget) {
        this(readResources(buf, budget), readResources(buf, budget), readResources(buf, budget));
    }

    public static SyncAbloomDataMessage fromResourceManager(
            Map<ResourceLocation, JsonElement> customElements, ResourceManager resourceManager) {
        return fromJsonResources(
                customElements,
                DatapackJsonResources.read(resourceManager, ElementalWeaponProvider.DATAPACK_PATH),
                DatapackJsonResources.read(resourceManager, ArmorResistanceProvider.DATAPACK_PATH));
    }

    public static SyncAbloomDataMessage fromJsonResources(
            Map<ResourceLocation, JsonElement> customElements,
            Map<ResourceLocation, JsonElement> weapons,
            Map<ResourceLocation, JsonElement> armor) {
        return new SyncAbloomDataMessage(
                toResources(customElements), toResources(weapons), toResources(armor));
    }

    public static void setActive(SyncAbloomDataMessage message) {
        active = message;
    }

    public static SyncAbloomDataMessage getActive() {
        return active;
    }

    private static List<JsonResource> toResources(Map<ResourceLocation, JsonElement> resources) {
        return resources.entrySet().stream()
                .map(entry -> new JsonResource(entry.getKey(), entry.getValue().toString()))
                .toList();
    }

    private static final class Budget {
        private int bytes;

        void checkSize(int count) {
            if (count < 0 || count > MAX_RESOURCES) {
                throw new IllegalArgumentException("Invalid Abloom datapack resource count: " + count);
            }
        }

        void add(String json) {
            if (json.length() > MAX_JSON_LENGTH
                    || (bytes += json.getBytes(StandardCharsets.UTF_8).length) > MAX_TOTAL_JSON_BYTES) {
                throw new IllegalArgumentException("Abloom datapack sync payload exceeds the size limit");
            }
        }
    }

    private static List<JsonResource> readResources(FriendlyByteBuf buf, Budget budget) {
        int size = buf.readVarInt();
        budget.checkSize(size);
        List<JsonResource> resources = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            ResourceLocation id = buf.readResourceLocation();
            String json = buf.readUtf(MAX_JSON_LENGTH);
            budget.add(json);
            resources.add(new JsonResource(id, json));
        }
        return resources;
    }

    private void encode(FriendlyByteBuf buf) {
        // The immutable snapshot was validated before publication.
        for (var group : List.of(customElements, weapons, armor)) {
            buf.writeVarInt(group.size());
            for (var resource : group) {
                buf.writeResourceLocation(resource.id());
                buf.writeUtf(resource.json(), MAX_JSON_LENGTH);
            }
        }
    }

    public void handle(IPayloadContext context) {
        context.enqueueWork(
                () -> {
                    CustomElementProvider.loadFromJsonResources(toJsonMap(customElements));
                    ElementalWeaponProvider.loadFromJsonResources(toJsonMap(weapons));
                    ArmorResistanceProvider.loadFromJsonResources(toJsonMap(armor));
                });
    }

    private static Map<ResourceLocation, JsonElement> toJsonMap(List<JsonResource> resources) {
        Map<ResourceLocation, JsonElement> parsed = new LinkedHashMap<>();
        for (JsonResource resource : resources) {
            try {
                parsed.put(resource.id(), JsonParser.parseString(resource.json()));
            } catch (RuntimeException e) {
                AbloomMod.LOGGER.error(
                        "Ignoring invalid synchronized Abloom resource {}", resource.id(), e);
            }
        }
        return parsed;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public record JsonResource(ResourceLocation id, String json) {}
}
