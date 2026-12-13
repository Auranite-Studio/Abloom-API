package com.auranite.abloom.handler;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.auranite.abloom.handler.WeaponStageTracker.StageProgress;
import org.junit.jupiter.api.Test;

class WeaponStageTrackerTest {
    @Test
    void cycleAndRepeatOpeningHitAtCooldownBoundary() {
        StageProgress progress = null;
        int[] ticks = {0, 41, 42, 43, 85, 86, 87};
        int[] stages = {0, 1, 2, 0, 0, 0, 1};
        for (int i = 0; i < ticks.length; i++) {
            progress = StageProgress.advance(progress, ticks[i], 42, 3);
            assertEquals(stages[i], progress.stage(), "tick " + ticks[i]);
        }
    }
}
