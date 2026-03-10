package io.github.rosinarasto.sync.core.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Configuration properties for sync scoring.
 */
@ConfigurationProperties(prefix = "sync.scoring")
public record SyncScoringProperties(
        Integer baseScore,
        Integer failurePenalty,
        Integer manualBoostMultiplier,
        Duration staleSuccessThreshold,
        Integer staleSuccessReward,
        Duration recentAttemptThreshold,
        Integer recentAttemptPenalty
) {

    public SyncScoringProperties() {
        this(
                100,
                5,
                10,
                Duration.ofHours(24),
                5,
                Duration.ofHours(1),
                5
        );
    }
}
