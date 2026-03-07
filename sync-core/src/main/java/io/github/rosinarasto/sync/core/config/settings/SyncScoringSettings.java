package io.github.rosinarasto.sync.core.config.settings;

/**
 * Tuning knobs for {@code SyncScoringService}.
 * <p>
 * Intentionally kept as a plain type (no Spring Boot annotations) so sync-core stays portable.
 */
public record SyncScoringSettings(
        int baseScore,
        int failurePenalty,
        int manualBoostMultiplier,
        long staleSuccessThresholdTicks,
        int staleSuccessReward,
        long recentAttemptThresholdTicks,
        int recentAttemptPenalty
) {

    public static SyncScoringSettings defaults() {
        return new SyncScoringSettings(
                100,
                5,
                10,
                24 * 60,
                5,
                1,
                5
        );
    }
}
