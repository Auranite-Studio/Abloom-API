package com.auranite.abloom.datapack;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.auranite.abloom.network.SyncAbloomDataMessage;
import com.auranite.abloom.registries.ArmorResistanceRegistry;
import com.auranite.abloom.util.ElementType;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

import io.netty.buffer.Unpooled;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

class DatapackJsonResourcesTest {
    @Test
    void armorOverridesApplyInResourceOrderAndSurvivePacketRoundTrip() {
        var armor = new LinkedHashMap<ResourceLocation, JsonElement>();
        armor.put(
                ResourceLocation.parse("example:armor_resistances/z.json"),
                JsonParser.parseString(
                        """
                        {"item":"example:helmet","resistances":{"FIRE":0.25}}
                        """));
        armor.put(
                ResourceLocation.parse("example:armor_resistances/a.json"),
                JsonParser.parseString(
                        """
                        {"item":"example:helmet","resistances":{"FIRE":1.5}}
                        """));
        var item = ResourceLocation.parse("example:helmet");
        var packet = SyncAbloomDataMessage.fromJsonResources(Map.of(), Map.of(), armor);
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            ArmorResistanceProvider.loadFromJsonResources(armor);
            assertEquals(
                    Map.of(ElementType.FIRE, 0.99f),
                    ArmorResistanceRegistry.getResistancesById(item));

            SyncAbloomDataMessage.STREAM_CODEC.encode(buffer, packet);
            var decoded = SyncAbloomDataMessage.STREAM_CODEC.decode(buffer);
            assertEquals(
                    List.copyOf(armor.keySet()),
                    decoded.armor().stream().map(SyncAbloomDataMessage.JsonResource::id).toList());
            assertEquals(packet, decoded);
        } finally {
            buffer.release();
            ArmorResistanceRegistry.clearDatapackRegistrations();
        }
    }

    @Test
    void skipsMalformedDefinitionsAndCountsAcceptedEntriesInOrder() {
        var resources = new LinkedHashMap<ResourceLocation, JsonElement>();
        resources.put(ResourceLocation.parse("example:first"), new JsonObject());
        resources.put(ResourceLocation.parse("example:invalid"), new JsonPrimitive(42));
        resources.put(ResourceLocation.parse("example:last"), new JsonObject());
        var visited = new ArrayList<String>();

        int loaded =
                DatapackJsonResources.loadDefinitions(
                        "elemental_weapons",
                        resources,
                        (source, modId, json) -> {
                            assertEquals("example", modId);
                            visited.add(source);
                            return source.equals("example:last");
                        });

        assertEquals(List.of("example:first", "example:last"), visited);
        assertEquals(1, loaded);
    }
}
