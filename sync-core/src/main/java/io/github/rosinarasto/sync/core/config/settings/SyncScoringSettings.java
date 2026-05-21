package io.github.rosinarasto.sync.core.config.settings;

import java.time.Duration;

/**
 * Tuning knobs for {@code SyncScoringService}.
 * <p>
 * Intentionally kept as a plain type (no Spring Boot annotations) so sync-core stays portable.
 */
public record SyncScoringSettings(
        int baseScore,
        int failurePenalty,
        int priorityBoostMultiplier,
        Duration staleSuccessStep,
        Duration staleSuccessCap,
        int staleSuccessRewardPerStep,
        Duration recentAttemptThreshold,
        int recentAttemptPenalty
) {

    public static SyncScoringSettings defaults() {
        return new SyncScoringSettings(
                100,
                5,
                10,
                Duration.ofHours(8),
                Duration.ofHours(72),
                2,
                Duration.ofHours(1),
                5
        );
    }
}
