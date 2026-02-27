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

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SyncOrchestratorTest {

    @Mock
    SyncScoringService syncScoringService;

    @Mock
    SyncTaskStatusService syncTaskStatusService;

    @Mock
    RateLimitService rateLimitService;

    @InjectMocks
    SyncOrchestrator orchestrator;

    @Test
    void computeCandidates_sortsByHighestScoreAndAppliesRateLimit() {
        var a1 = new ActivitiesSyncTaskStatusEntity("a-1");
        var a2 = new ActivitiesSyncTaskStatusEntity("a-2");
        var w1 = new WeightSyncTaskStatusEntity("w-1");

        when(syncTaskStatusService.getAllNonBlockedTasks()).thenReturn(new ArrayList<>(List.of(a1, a2, w1)));

        when(syncScoringService.score(a1)).thenReturn(10);
        when(syncScoringService.score(a2)).thenReturn(30);
        when(syncScoringService.score(w1)).thenReturn(20);

        when(rateLimitService.allowedNow()).thenReturn(2);

        List<SyncCandidate> candidates = orchestrator.computeCandidates();

        assertEquals(
                List.of(
                        new SyncCandidate(SyncTaskType.ACTIVITIES, "a-2"),
                        new SyncCandidate(SyncTaskType.WEIGHT, "w-1")
                ),
                candidates
        );
    }
}
