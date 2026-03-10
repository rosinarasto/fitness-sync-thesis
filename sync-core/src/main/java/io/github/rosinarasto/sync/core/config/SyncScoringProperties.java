package io.github.rosinarasto.sync.core.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for sync scoring.
 */
@ConfigurationProperties(prefix = "sync.scoring")
public record SyncScoringProperties(
        int baseScore,
        int failurePenalty,
        int manualBoostMultiplier,
        long staleSuccessThresholdTicks,
        int staleSuccessReward,
        long recentAttemptThresholdTicks,
        int recentAttemptPenalty
) {

    public SyncScoringProperties() {
        this(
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
