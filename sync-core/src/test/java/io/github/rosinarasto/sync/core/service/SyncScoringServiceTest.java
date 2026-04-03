package io.github.rosinarasto.sync.core.service;

import io.github.rosinarasto.sync.core.config.settings.SyncScoringSettings;
import io.github.rosinarasto.sync.core.jpa.entity.ActivitiesSyncTaskStatusEntity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import static org.junit.jupiter.api.Assertions.assertEquals;

@ExtendWith(MockitoExtension.class)
class SyncScoringServiceTest {

    private static final Instant NOW = Instant.parse("2026-02-23T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private SyncScoringService syncScoringService;
    private SyncScoringSettings settings;

    @BeforeEach
    void setUp() {
        settings = SyncScoringSettings.defaults();
        syncScoringService = new SyncScoringService(CLOCK);
    }

    @Test
    void score_appliesManualBoostFailures() {
        var status = new ActivitiesSyncTaskStatusEntity(1L);
        status.setConsecutiveFailures(2); // -10
        status.setManualBoost(1); // +10

        // 100 - 10 + 10 = 100
        assertEquals(100, syncScoringService.score(status, settings));
    }

    @Test
    void score_addsPriorityBasedOnTimeSinceLastSuccessInSteps() {
        var status = new ActivitiesSyncTaskStatusEntity(1L);
        status.setLastSuccessAt(NOW.minus(Duration.ofHours(25)));

        // Defaults: +2 per 8 hours, capped at 72 hours.
        // 25h => floor(25/8)=3 steps => +6
        assertEquals(106, syncScoringService.score(status, settings));
    }

    @Test
    void score_capsStaleSuccessRewardAt72Hours() {
        var status = new ActivitiesSyncTaskStatusEntity(1L);
        status.setLastSuccessAt(NOW.minus(Duration.ofHours(200)));

        // cap 72h => floor(72/8)=9 steps => +18
        assertEquals(118, syncScoringService.score(status, settings));
    }

    @Test
    void score_reducesPriorityWhenLastAttemptWasLessThan1HourAgo() {
        var status = new ActivitiesSyncTaskStatusEntity(1L);
        status.setLastAttemptAt(NOW.minus(Duration.ofMinutes(30)));

        // recentAttemptThreshold defaults to 1 hour.
        assertEquals(95, syncScoringService.score(status, settings));
    }

    @Test
    void score_isFlooredAtZero() {
        var status = new ActivitiesSyncTaskStatusEntity(1L);
        status.setConsecutiveFailures(50); // -250

        assertEquals(0, syncScoringService.score(status, settings));
    }
}
