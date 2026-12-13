package com.auranite.abloom.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.auranite.abloom.network.SyncAbloomDataMessage.JsonResource;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;

class SyncAbloomDataMessageTest {
    private static final ResourceLocation ID = ResourceLocation.parse("pack:ice");

    @Test
    void roundTripsAllGroups() {
        var message = new SyncAbloomDataMessage(List.of(new JsonResource(ID, "{\"color\":123}")),
                List.of(new JsonResource(ID, "{}")), List.of());
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            SyncAbloomDataMessage.STREAM_CODEC.encode(buffer, message);
            assertEquals(message, SyncAbloomDataMessage.STREAM_CODEC.decode(buffer));
            assertEquals(0, buffer.readableBytes());
        } finally {
            buffer.release();
        }
    }

    @Test
    void countsUtf8AcrossGroupsBeforePublicationAndOnRead() {
        var entry = new JsonResource(ID, "\"" + "я".repeat(10_000) + "\"");
        var group = Collections.nCopies(38, entry);
        assertThrows(IllegalArgumentException.class,
                () -> new SyncAbloomDataMessage(group, List.of(), group));
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            for (var resources : List.of(group, List.<JsonResource>of(), group)) {
                buffer.writeVarInt(resources.size());
                for (var resource : resources) {
                    buffer.writeResourceLocation(resource.id());
                    buffer.writeUtf(resource.json());
                }
            }
            assertThrows(IllegalArgumentException.class, () -> new SyncAbloomDataMessage(buffer));
        } finally {
            buffer.release();
        }
    }
}
