package com.auranite.abloom.network;

import com.auranite.abloom.AbloomMod;
import com.auranite.abloom.datapack.ArmorResistanceProvider;
import com.auranite.abloom.datapack.CustomElementProvider;
import com.auranite.abloom.datapack.ElementalWeaponProvider;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Synchronizes the active server datapack data used by Abloom's registries. */
public record SyncAbloomDataMessage(
        List<JsonResource> customElements,
        List<JsonResource> weapons,
        List<JsonResource> armor
) implements CustomPacketPayload {
    private static final int MAX_RESOURCES = 2048;
    private static final int MAX_JSON_LENGTH = 16_384;
    private static final int MAX_TOTAL_JSON_BYTES = 1_500_000;

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(AbloomMod.MODID, "sync_datapack_data");
    public static final Type<SyncAbloomDataMessage> TYPE = new Type<>(ID);
    public static final StreamCodec<FriendlyByteBuf, SyncAbloomDataMessage> STREAM_CODEC =
            StreamCodec.ofMember(SyncAbloomDataMessage::encode, SyncAbloomDataMessage::new);

    private static volatile SyncAbloomDataMessage active = new SyncAbloomDataMessage(List.of(), List.of(), List.of());

    public SyncAbloomDataMessage {
        customElements = List.copyOf(customElements);
        weapons = List.copyOf(weapons);
        armor = List.copyOf(armor);
    }

    public SyncAbloomDataMessage(FriendlyByteBuf buf) {
        this(readResources(buf), readResources(buf), readResources(buf));
    }

    public static SyncAbloomDataMessage fromResourceManager(
            Map<ResourceLocation, JsonElement> customElements, ResourceManager resourceManager) {
        List<JsonResource> custom = customElements.entrySet().stream()
                .map(entry -> new JsonResource(entry.getKey(), entry.getValue().toString()))
                .toList();
        return new SyncAbloomDataMessage(
                custom,
                readResources(resourceManager, ElementalWeaponProvider.DATAPACK_PATH),
                readResources(resourceManager, ArmorResistanceProvider.DATAPACK_PATH));
    }

    public static void setActive(SyncAbloomDataMessage message) {
        active = message;
    }

    public static SyncAbloomDataMessage getActive() {
        return active;
    }

    private static List<JsonResource> readResources(ResourceManager resourceManager, String directory) {
        List<JsonResource> resources = new ArrayList<>();
        for (Map.Entry<ResourceLocation, Resource> entry : resourceManager
                .listResources(directory, id -> id.getPath().endsWith(".json")).entrySet()) {
            try (var reader = entry.getValue().openAsReader()) {
                resources.add(new JsonResource(entry.getKey(), JsonParser.parseReader(reader).toString()));
            } catch (IOException | RuntimeException e) {
                AbloomMod.LOGGER.error("Failed to prepare {} datapack resource {} for client sync", directory, entry.getKey(), e);
            }
        }
        return List.copyOf(resources);
    }

    private static List<JsonResource> readResources(FriendlyByteBuf buf) {
        int size = buf.readVarInt();
        if (size < 0 || size > MAX_RESOURCES) {
            throw new IllegalArgumentException("Invalid Abloom datapack resource count: " + size);
        }

        List<JsonResource> resources = new ArrayList<>(size);
        int totalBytes = 0;
        for (int i = 0; i < size; i++) {
            ResourceLocation id = buf.readResourceLocation();
            String json = buf.readUtf(MAX_JSON_LENGTH);
            totalBytes += json.getBytes(StandardCharsets.UTF_8).length;
            if (totalBytes > MAX_TOTAL_JSON_BYTES) {
                throw new IllegalArgumentException("Abloom datapack sync payload exceeds the size limit");
            }
            resources.add(new JsonResource(id, json));
        }
        return resources;
    }

    private void encode(FriendlyByteBuf buf) {
        int totalBytes = 0;
        totalBytes = writeResources(buf, customElements, totalBytes);
        totalBytes = writeResources(buf, weapons, totalBytes);
        writeResources(buf, armor, totalBytes);
    }

    private static int writeResources(FriendlyByteBuf buf, List<JsonResource> resources, int totalBytes) {
        if (resources.size() > MAX_RESOURCES) {
            throw new IllegalArgumentException("Too many Abloom datapack resources: " + resources.size());
        }
        buf.writeVarInt(resources.size());
        for (JsonResource resource : resources) {
            int jsonBytes = resource.json().getBytes(StandardCharsets.UTF_8).length;
            if (resource.json().length() > MAX_JSON_LENGTH || (totalBytes += jsonBytes) > MAX_TOTAL_JSON_BYTES) {
                throw new IllegalArgumentException("Abloom datapack sync payload exceeds the size limit");
            }
            buf.writeResourceLocation(resource.id());
            buf.writeUtf(resource.json(), MAX_JSON_LENGTH);
        }
        return totalBytes;
    }

    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> {
            CustomElementProvider.loadFromJsonResources(toJsonMap(customElements));
            ElementalWeaponProvider.loadFromJsonResources(toJsonMap(weapons));
            ArmorResistanceProvider.loadFromJsonResources(toJsonMap(armor));
        });
    }

    private static Map<ResourceLocation, JsonElement> toJsonMap(List<JsonResource> resources) {
        Map<ResourceLocation, JsonElement> parsed = new HashMap<>();
        for (JsonResource resource : resources) {
            try {
                parsed.put(resource.id(), JsonParser.parseString(resource.json()));
            } catch (RuntimeException e) {
                AbloomMod.LOGGER.error("Ignoring invalid synchronized Abloom resource {}", resource.id(), e);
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
