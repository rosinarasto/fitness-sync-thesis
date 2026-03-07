package io.github.rosinarasto.sync.core.service;

import io.github.rosinarasto.sync.core.config.settings.SyncScoringSettings;
import io.github.rosinarasto.sync.core.jpa.entity.SyncTaskStatusBaseEntity;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Computes a priority score for sync task statuses.
 * <p>
 * Higher score means higher priority.
 */
public class SyncScoringService {

    private final Clock clock;

    private final SyncScoringSettings settings;

    public SyncScoringService(
            Clock clock,
            SyncScoringSettings settings
    ) {
        this.clock = clock;
        this.settings = settings;
    }

    public int score(SyncTaskStatusBaseEntity status, Duration tickInterval) {
        int baseScore = settings.baseScore();
        Instant now = clock.instant();

        baseScore -= status.getConsecutiveFailures() * settings.failurePenalty();
        baseScore += status.getManualBoost() * settings.manualBoostMultiplier();

        if (status.getLastSuccessAt() != null) {
            long ticksSinceSuccess = Duration.between(status.getLastSuccessAt(), now).toSeconds() /
                    Math.max(1, tickInterval.toSeconds());
            if (ticksSinceSuccess > settings.staleSuccessThresholdTicks()) {
                baseScore += settings.staleSuccessReward();
            }
        }

        if (status.getLastAttemptAt() != null) {
            long ticksSinceAttempt = Duration.between(status.getLastAttemptAt(), now).toSeconds() /
                    Math.max(1, tickInterval.toSeconds());
            if (ticksSinceAttempt < settings.recentAttemptThresholdTicks()) {
                baseScore -= settings.recentAttemptPenalty();
            }
        }

        return Math.max(baseScore, 0);
    }
}
