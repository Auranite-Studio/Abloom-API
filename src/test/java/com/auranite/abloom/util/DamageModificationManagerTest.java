package com.auranite.abloom.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

class DamageModificationManagerTest {
    @AfterEach
    void clearModifiers() {
        DamageModificationManager.clearAllModifiers();
    }

    @Test
    void callsModifiersByPriorityAndPreservesCurrentDamage() {
        List<String> calls = new ArrayList<>();
        DamageModificationManager.registerModifier(
                (target, source, base, current) -> {
                    calls.add("high:" + base + ":" + current);
                    return current + 2.0f;
                },
                200);
        DamageModificationManager.registerModifier(
                (target, source, base, current) -> {
                    calls.add("normal:" + base + ":" + current);
                    return current * 2.0f;
                });
        DamageModificationManager.registerModifier(
                (target, source, base, current) -> {
                    calls.add("low:" + base + ":" + current);
                    return current - 1.0f;
                },
                -100);

        float afterHigh =
                DamageModificationManager.processHighPriorityDamage(null, null, 10.0f, 5.0f);
        float result =
                DamageModificationManager.processLowPriorityDamage(null, null, 10.0f, afterHigh);

        assertEquals(7.0f, afterHigh);
        assertEquals(13.0f, result);
        assertEquals(List.of("high:10.0:5.0", "normal:10.0:7.0", "low:10.0:14.0"), calls);
    }

    @Test
    void equalPrioritiesAreProcessedInRegistrationOrder() {
        List<Integer> calls = new ArrayList<>();
        DamageModificationManager.registerModifier(
                (target, source, base, current) -> {
                    calls.add(1);
                    return current;
                },
                50);
        DamageModificationManager.registerModifier(
                (target, source, base, current) -> {
                    calls.add(2);
                    return current;
                },
                50);

        DamageModificationManager.processHighPriorityDamage(null, null, 1.0f);

        assertEquals(List.of(1, 2), calls);
        assertEquals(2, DamageModificationManager.getRegisteredModifierCount());
    }
}
