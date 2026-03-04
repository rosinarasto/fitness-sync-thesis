package io.github.rosinarasto.sync.core.service;

import io.github.rosinarasto.sync.core.config.settings.SyncScoringSettings;
import io.github.rosinarasto.sync.core.jpa.entity.SyncTaskStatusBaseEntity;
import io.github.rosinarasto.sync.core.orchestration.taskcomplexity.TaskComplexityCalculator;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * Computes a priority score for sync task statuses.
 * <p>
 * Higher score means higher priority.
 */
@Service
public class SyncScoringService {

    private final Clock clock;
    
    private final TaskComplexityCalculator taskComplexityCalculator;

    private final SyncScoringSettings settings;

    public SyncScoringService(
            Clock clock,
            TaskComplexityCalculator taskComplexityCalculator,
            SyncScoringSettings settings
    ) {
        this.clock = clock;
        this.taskComplexityCalculator = taskComplexityCalculator;
        this.settings = settings;
    }

    public int score(SyncTaskStatusBaseEntity status) {
        int baseScore = settings.baseScore();
        Instant now = clock.instant();

        baseScore -= status.getConsecutiveFailures() * settings.failurePenalty();
        baseScore += status.getManualBoost() * settings.manualBoostMultiplier();

        Optional<Integer> complexityPenalty = taskComplexityCalculator.calculateComplexity(
                status.getId().getTaskType(),
                status.getId().getAthleteId()
        );

        if (complexityPenalty.isPresent()) {
            baseScore -= complexityPenalty.get();
        }

        if (status.getLastSuccessAt() != null) {
            long hoursSinceSuccess = Duration.between(status.getLastSuccessAt(), now).toHours();
            if (hoursSinceSuccess > settings.staleSuccessThresholdHours()) {
                baseScore += settings.staleSuccessReward();
            }
        }

        if (status.getLastAttemptAt() != null) {
            long hoursSinceAttempt = Duration.between(status.getLastAttemptAt(), now).toHours();
            if (hoursSinceAttempt < settings.recentAttemptThresholdHours()) {
                baseScore -= settings.recentAttemptPenalty();
            }
        }

        return Math.max(baseScore, 0);
    }
}
