package com.auranite.abloom.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.auranite.abloom.util.ElementType;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

class ClientResonanceAccumulationStorageTest {
    @AfterEach
    void clearStorage() {
        ClientResonanceAccumulationStorage.clearAll();
    }

    @Test
    void replacesAndRemovesEntitySnapshots() {
        ClientResonanceAccumulationStorage.updateEntityAccumulation(
                42, Map.of(ElementType.FIRE, 75));

        assertTrue(ClientResonanceAccumulationStorage.hasEntityAccumulation(42));
        assertEquals(
                75,
                ClientResonanceAccumulationStorage.getEntityAccumulation(42).get(ElementType.FIRE));

        ClientResonanceAccumulationStorage.removeEntityAccumulation(42);

        assertFalse(ClientResonanceAccumulationStorage.hasEntityAccumulation(42));
        assertTrue(ClientResonanceAccumulationStorage.getEntityAccumulation(42).isEmpty());
    }
}
