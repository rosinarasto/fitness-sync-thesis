package io.github.rosinarasto.sync.core.orchestration;

import io.github.rosinarasto.sync.core.api.RateLimitService;
import io.github.rosinarasto.sync.core.jpa.entity.ActivitiesSyncTaskStatusEntity;
import io.github.rosinarasto.sync.core.jpa.entity.WeightSyncTaskStatusEntity;
import io.github.rosinarasto.sync.core.model.SyncCandidate;
import io.github.rosinarasto.sync.core.model.SyncTaskType;
import io.github.rosinarasto.sync.core.service.SyncScoringService;
import io.github.rosinarasto.sync.core.service.SyncTaskStatusService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SyncOrchestratorTest {

    @Mock
    private SyncScoringService syncScoringService;

    @Mock
    private SyncTaskStatusService syncTaskStatusService;

    @Mock
    private RateLimitService rateLimitService;

    @InjectMocks
    private SyncOrchestrator orchestrator;

    @Test
    void computeCandidates_sortsByHighestScoreAndAppliesRateLimit() {
        var a1 = new ActivitiesSyncTaskStatusEntity(1L);
        var a2 = new ActivitiesSyncTaskStatusEntity(2L);
        var w1 = new WeightSyncTaskStatusEntity(1L);

        when(syncTaskStatusService.getAllNonBlockedTasks()).thenReturn(new ArrayList<>(List.of(a1, a2, w1)));

        when(syncScoringService.score(a1, Duration.ofSeconds(60))).thenReturn(10);
        when(syncScoringService.score(a2, Duration.ofSeconds(60))).thenReturn(30);
        when(syncScoringService.score(w1, Duration.ofSeconds(60))).thenReturn(20);

        when(rateLimitService.allowedFor(Duration.ofSeconds(60))).thenReturn(2);

        List<SyncCandidate> candidates = orchestrator.computeCandidates(Duration.ofSeconds(60));

        assertEquals(
                List.of(
                        new SyncCandidate(SyncTaskType.ACTIVITIES, 2L),
                        new SyncCandidate(SyncTaskType.WEIGHT, 1L)
                ),
                candidates
        );
    }
}
