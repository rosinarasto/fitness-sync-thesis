package io.github.rosinarasto.sync.core.config.settings;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SyncScoringSettingsTest {

    @Test
    void defaults_returnsStableDefaultValues() {
        SyncScoringSettings defaults = SyncScoringSettings.defaults();

        assertEquals(100, defaults.baseScore());
        assertEquals(5, defaults.failurePenalty());
        assertEquals(10, defaults.priorityBoostMultiplier());
        assertEquals(Duration.ofHours(8), defaults.staleSuccessStep());
        assertEquals(Duration.ofHours(72), defaults.staleSuccessCap());
        assertEquals(2, defaults.staleSuccessRewardPerStep());
        assertEquals(Duration.ofHours(1), defaults.recentAttemptThreshold());
        assertEquals(5, defaults.recentAttemptPenalty());
    }
}
