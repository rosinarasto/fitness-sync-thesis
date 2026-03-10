package io.github.rosinarasto.sync.core.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * Configuration properties for sync scoring.
 */
@ConfigurationProperties(prefix = "sync.scoring")
public record SyncScoringProperties(
        @DefaultValue("100") Integer baseScore,
        @DefaultValue("5") Integer failurePenalty,
        @DefaultValue("10") Integer manualBoostMultiplier,
        @DefaultValue("24h") Duration staleSuccessThreshold,
        @DefaultValue("5") Integer staleSuccessReward,
        @DefaultValue("1h") Duration recentAttemptThreshold,
        @DefaultValue("5") Integer recentAttemptPenalty
) {
}
