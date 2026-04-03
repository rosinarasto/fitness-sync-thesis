package io.github.rosinarasto.sync.core.config.settings;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SyncScoringSettingsTest {

    @Test
    void recommendedSyncScoringSettings_scalesRecentAttemptThresholdToRoundRobinWindow() {
        SyncScoringSettings recommended = SyncScoringSettings.recommendedSyncScoringSettings(
                10_000,
                Duration.ofMinutes(1),
                20
        );

        assertEquals(Duration.ofMinutes(500), recommended.recentAttemptThreshold());
    }

    @Test
    void recommendedSyncScoringSettings_setsPenaltyAboveMaximumStaleReward() {
        SyncScoringSettings recommended = SyncScoringSettings.recommendedSyncScoringSettings(
                1_000,
                Duration.ofMinutes(1),
                20
        );

        assertEquals(23, recommended.recentAttemptPenalty());
    }

    @Test
    void recommendedSyncScoringSettings_preservesDefaultNonFairnessWeights() {
        SyncScoringSettings defaults = SyncScoringSettings.defaults();

        SyncScoringSettings recommended = SyncScoringSettings.recommendedSyncScoringSettings(
                1_000,
                Duration.ofMinutes(1),
                20
        );

        assertEquals(defaults.baseScore(), recommended.baseScore());
        assertEquals(defaults.failurePenalty(), recommended.failurePenalty());
        assertEquals(defaults.manualBoostMultiplier(), recommended.manualBoostMultiplier());
        assertEquals(defaults.staleSuccessStep(), recommended.staleSuccessStep());
        assertEquals(defaults.staleSuccessCap(), recommended.staleSuccessCap());
        assertEquals(defaults.staleSuccessRewardPerStep(), recommended.staleSuccessRewardPerStep());
    }

    @Test
    void recommendedSyncScoringSettings_rejectsInvalidArguments() {
        assertThrows(IllegalArgumentException.class, () ->
                SyncScoringSettings.recommendedSyncScoringSettings(0, Duration.ofMinutes(1), 20));

        assertThrows(IllegalArgumentException.class, () ->
                SyncScoringSettings.recommendedSyncScoringSettings(100, Duration.ZERO, 20));

        assertThrows(IllegalArgumentException.class, () ->
                SyncScoringSettings.recommendedSyncScoringSettings(100, Duration.ofMinutes(1), 0));
    }
}
