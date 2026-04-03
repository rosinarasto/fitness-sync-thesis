package io.github.rosinarasto.sync.core.config.settings;

import io.github.rosinarasto.sync.core.util.TickIntervalValidator;

import java.time.Duration;

/**
 * Tuning knobs for {@code SyncScoringService}.
 * <p>
 * Intentionally kept as a plain type (no Spring Boot annotations) so sync-core stays portable.
 */
public record SyncScoringSettings(
        int baseScore,
        int failurePenalty,
        int manualBoostMultiplier,
        Duration staleSuccessStep,
        Duration staleSuccessCap,
        int staleSuccessRewardPerStep,
        Duration recentAttemptThreshold,
        int recentAttemptPenalty
) {

    private static final int RECOMMENDED_PENALTY_MARGIN = 5;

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

    /**
     * Recommends scoring tuned for fair round-robin coverage under a bounded per-tick request budget.
     * <p>
     * The recent-attempt threshold is scaled to approximately one full pass over the currently
     * competing candidate population:
     * {@code ceil(candidateCount / allowedRequestsPerTick) * tickInterval}. The penalty is then set
     * high enough to dominate the maximum stale-success reward so that recently served candidates do
     * not jump ahead of candidates that have not been served yet.
     */
    public static SyncScoringSettings recommendedSyncScoringSettings(
            int candidateCount,
            Duration tickInterval,
            int allowedRequestsPerTick
    ) {
        if (candidateCount <= 0) {
            throw new IllegalArgumentException("candidateCount must be positive");
        }
        TickIntervalValidator.validate(tickInterval);
        if (allowedRequestsPerTick <= 0) {
            throw new IllegalArgumentException("allowedRequestsPerTick must be positive");
        }

        SyncScoringSettings defaults = defaults();

        long roundRobinTicks = Math.max(1L, ceilDiv(candidateCount, allowedRequestsPerTick));
        Duration recentAttemptThreshold = tickInterval.multipliedBy(roundRobinTicks);
        int recentAttemptPenalty = defaults.maxStaleSuccessReward() + RECOMMENDED_PENALTY_MARGIN;

        return new SyncScoringSettings(
                defaults.baseScore(),
                defaults.failurePenalty(),
                defaults.manualBoostMultiplier(),
                defaults.staleSuccessStep(),
                defaults.staleSuccessCap(),
                defaults.staleSuccessRewardPerStep(),
                recentAttemptThreshold,
                recentAttemptPenalty
        );
    }

    private int maxStaleSuccessReward() {
        long stepMillis = staleSuccessStep.toMillis();
        if (stepMillis <= 0) {
            return 0;
        }

        long fullSteps = staleSuccessCap.toMillis() / stepMillis;
        long reward = fullSteps * staleSuccessRewardPerStep;
        return reward >= Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) reward;
    }

    private static long ceilDiv(int dividend, int divisor) {
        return (dividend + (long) divisor - 1L) / divisor;
    }
}
