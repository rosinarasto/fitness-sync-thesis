package io.github.rosinarasto.sync.core.service;

import io.github.rosinarasto.sync.core.config.settings.SyncScoringSettings;
import io.github.rosinarasto.sync.core.jpa.entity.ActivitiesSyncTaskStatusEntity;
import io.github.rosinarasto.sync.core.orchestration.taskcomplexity.TaskComplexityCalculator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SyncScoringServiceTest {

    private static final Instant NOW = Instant.parse("2026-02-23T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    @Mock
    TaskComplexityCalculator taskComplexityCalculator;

    SyncScoringService syncScoringService;

    @BeforeEach
    void setUp() {
        syncScoringService = new SyncScoringService(CLOCK, taskComplexityCalculator, SyncScoringSettings.defaults());
    }

    @Test
    void score_appliesManualBoostFailuresAndComplexityPenalty() {
        var status = new ActivitiesSyncTaskStatusEntity("subj-1");
        status.setConsecutiveFailures(2); // -10
        status.setManualBoost(1); // +10

        when(taskComplexityCalculator.calculateComplexity(any(), any())).thenReturn(Optional.of(20)); // -20

        // 100 - 10 + 10 - 20 = 80
        assertEquals(80, syncScoringService.score(status));
    }

    @Test
    void score_addsPriorityWhenLastSuccessIsOlderThan24Hours() {
        var status = new ActivitiesSyncTaskStatusEntity("subj-1");
        status.setLastSuccessAt(NOW.minus(Duration.ofHours(25)));
        when(taskComplexityCalculator.calculateComplexity(any(), any())).thenReturn(Optional.empty());

        assertEquals(105, syncScoringService.score(status));
    }

    @Test
    void score_reducesPriorityWhenLastAttemptWasLessThan1HourAgo() {
        var status = new ActivitiesSyncTaskStatusEntity("subj-1");
        status.setLastAttemptAt(NOW.minus(Duration.ofMinutes(30)));
        when(taskComplexityCalculator.calculateComplexity(any(), any())).thenReturn(Optional.empty());

        assertEquals(95, syncScoringService.score(status));
    }

    @Test
    void score_isFlooredAtZero() {
        var status = new ActivitiesSyncTaskStatusEntity("subj-1");
        status.setConsecutiveFailures(50); // -250
        when(taskComplexityCalculator.calculateComplexity(any(), any())).thenReturn(Optional.empty());

        assertEquals(0, syncScoringService.score(status));
    }
}
