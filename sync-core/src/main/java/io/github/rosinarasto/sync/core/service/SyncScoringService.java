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

    public int score(SyncTaskStatusBaseEntity status) {
        long score = settings.baseScore();
        Instant now = clock.instant();

        score -= (long) status.getConsecutiveFailures() * settings.failurePenalty();
        score += (long) status.getPriorityBoost() * settings.priorityBoostMultiplier();

        if (status.getLastSuccessAt() != null) {
            Duration sinceSuccess = Duration.between(status.getLastSuccessAt(), now);
            score += staleSuccessReward(sinceSuccess);
        }

        if (status.getLastAttemptAt() != null) {
            Duration sinceAttempt = Duration.between(status.getLastAttemptAt(), now);
            if (sinceAttempt.compareTo(settings.recentAttemptThreshold()) < 0) {
                score -= settings.recentAttemptPenalty();
            }
        }

        if (score <= 0) {
            return 0;
        }

        if (score >= Integer.MAX_VALUE) {
            return Integer.MAX_VALUE;
        }

        return (int) score;
    }

    /**
     * Progressive reward based on time since last success.
     * <p>
     * For each full {@code staleSuccessStep} period since last success, add
     * {@code staleSuccessRewardPerStep}. The time considered is capped at
     * {@code staleSuccessCap}.
     * <p>
     * Example (defaults): +2 per 8 hours, capped at 72 hours => max +18.
     */
    private int staleSuccessReward(Duration sinceSuccess) {
        if (sinceSuccess == null || sinceSuccess.isNegative()) {
            return 0;
        }

        Duration step = settings.staleSuccessStep();
        Duration cap = settings.staleSuccessCap();

        long stepMillis = step != null ? step.toMillis() : 0;
        if (stepMillis <= 0) {
            return 0;
        }

        long cappedMillis;
        if (cap == null || cap.isNegative() || cap.isZero()) {
            cappedMillis = sinceSuccess.toMillis();
        } else {
            cappedMillis = Math.min(sinceSuccess.toMillis(), cap.toMillis());
        }

        long fullSteps = cappedMillis / stepMillis;
        if (fullSteps <= 0) {
            return 0;
        }

        long reward = fullSteps * (long) settings.staleSuccessRewardPerStep();

        if (reward >= Integer.MAX_VALUE) {
            return Integer.MAX_VALUE;
        }

        return (int) reward;
    }
}
