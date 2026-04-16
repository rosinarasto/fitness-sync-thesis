package io.github.rosinarasto.sync.core.orchestration;

import io.github.rosinarasto.sync.core.api.RateLimitService;
import io.github.rosinarasto.sync.core.orchestration.registry.SyncTaskRegistry;
import io.github.rosinarasto.sync.core.execution.statushandler.SyncTaskStatusHandler;
import io.github.rosinarasto.sync.core.orchestration.registry.SyncTaskStatusHandlerRegistry;
import io.github.rosinarasto.sync.core.jpa.entity.ActivitiesSyncTaskStatusEntity;
import io.github.rosinarasto.sync.core.jpa.entity.WeightSyncTaskStatusEntity;
import io.github.rosinarasto.sync.core.model.ExecutableSyncCandidate;
import io.github.rosinarasto.sync.core.model.SyncTaskType;
import io.github.rosinarasto.sync.core.service.SyncScoringService;
import io.github.rosinarasto.sync.core.service.SyncTaskStatusService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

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

    @Mock
    private SyncTaskRegistry syncTaskRegistry;

    @Mock
    private SyncTaskStatusHandlerRegistry statusHandlerRegistry;

    @InjectMocks
    private SyncOrchestrator orchestrator;

    @Test
    void computeCandidates_sortsByHighestScoreAndAppliesRateLimit() {
        var a1 = new ActivitiesSyncTaskStatusEntity(1L);
        var a2 = new ActivitiesSyncTaskStatusEntity(2L);
        var w1 = new WeightSyncTaskStatusEntity(1L);

        when(syncTaskStatusService.getAllNonBlockedTasks()).thenReturn(new ArrayList<>(List.of(a1, a2, w1)));

        when(rateLimitService.allowedFor(Duration.ofSeconds(60))).thenReturn(2);
        when(syncScoringService.score(a1)).thenReturn(10);
        when(syncScoringService.score(a2)).thenReturn(30);
        when(syncScoringService.score(w1)).thenReturn(20);
        when(syncTaskRegistry.get(SyncTaskType.ACTIVITIES)).thenReturn(Optional.of(org.mockito.Mockito.mock(io.github.rosinarasto.sync.core.api.SyncTask.class)));
        when(syncTaskRegistry.get(SyncTaskType.WEIGHT)).thenReturn(Optional.of(org.mockito.Mockito.mock(io.github.rosinarasto.sync.core.api.SyncTask.class)));
        when(statusHandlerRegistry.get(SyncTaskType.ACTIVITIES)).thenReturn(Optional.of(org.mockito.Mockito.mock(SyncTaskStatusHandler.class)));
        when(statusHandlerRegistry.get(SyncTaskType.WEIGHT)).thenReturn(Optional.of(org.mockito.Mockito.mock(SyncTaskStatusHandler.class)));

        var activitiesTask = org.mockito.Mockito.mock(io.github.rosinarasto.sync.core.api.SyncTask.class);
        var weightTask = org.mockito.Mockito.mock(io.github.rosinarasto.sync.core.api.SyncTask.class);
        var activitiesHandler = org.mockito.Mockito.mock(SyncTaskStatusHandler.class);
        var weightHandler = org.mockito.Mockito.mock(SyncTaskStatusHandler.class);

        when(syncTaskRegistry.get(SyncTaskType.ACTIVITIES)).thenReturn(Optional.of(activitiesTask));
        when(syncTaskRegistry.get(SyncTaskType.WEIGHT)).thenReturn(Optional.of(weightTask));
        when(statusHandlerRegistry.get(SyncTaskType.ACTIVITIES)).thenReturn(Optional.of(activitiesHandler));
        when(statusHandlerRegistry.get(SyncTaskType.WEIGHT)).thenReturn(Optional.of(weightHandler));

        List<ExecutableSyncCandidate> candidates = orchestrator.computeCandidates(Duration.ofSeconds(60));

        assertEquals(
                List.of(
                        new ExecutableSyncCandidate(SyncTaskType.ACTIVITIES, 2L, activitiesTask, activitiesHandler),
                        new ExecutableSyncCandidate(SyncTaskType.WEIGHT, 1L, weightTask, weightHandler)
                ),
                candidates
        );
    }

    @Test
    void computeCandidates_skipsTaskTypesWithoutRegisteredTaskBean() {
        var a1 = new ActivitiesSyncTaskStatusEntity(1L);
        var w1 = new WeightSyncTaskStatusEntity(1L);

        when(syncTaskStatusService.getAllNonBlockedTasks()).thenReturn(new ArrayList<>(List.of(a1, w1)));
        when(rateLimitService.allowedFor(Duration.ofSeconds(60))).thenReturn(10);
        when(syncScoringService.score(a1)).thenReturn(50);
        when(syncScoringService.score(w1)).thenReturn(40);

        var weightTask = org.mockito.Mockito.mock(io.github.rosinarasto.sync.core.api.SyncTask.class);
        var activitiesHandler = org.mockito.Mockito.mock(SyncTaskStatusHandler.class);
        var weightHandler = org.mockito.Mockito.mock(SyncTaskStatusHandler.class);

        when(syncTaskRegistry.get(SyncTaskType.ACTIVITIES)).thenReturn(Optional.empty());
        when(syncTaskRegistry.get(SyncTaskType.WEIGHT)).thenReturn(Optional.of(weightTask));
        when(statusHandlerRegistry.get(SyncTaskType.ACTIVITIES)).thenReturn(Optional.of(activitiesHandler));
        when(statusHandlerRegistry.get(SyncTaskType.WEIGHT)).thenReturn(Optional.of(weightHandler));

        List<ExecutableSyncCandidate> candidates = orchestrator.computeCandidates(Duration.ofSeconds(60));

        assertEquals(List.of(new ExecutableSyncCandidate(SyncTaskType.WEIGHT, 1L, weightTask, weightHandler)), candidates);
    }

    @Test
    void computeCandidates_breaksScoreTiesByOldestAttemptThenOldestSuccessThenAthleteId() {
        var a1 = new ActivitiesSyncTaskStatusEntity(1L);
        var a2 = new ActivitiesSyncTaskStatusEntity(2L);
        var a3 = new ActivitiesSyncTaskStatusEntity(3L);

        a1.setLastAttemptAt(Instant.parse("2026-01-01T10:00:00Z"));
        a1.setLastSuccessAt(Instant.parse("2026-01-01T09:00:00Z"));

        a2.setLastAttemptAt(Instant.parse("2026-01-01T08:00:00Z"));
        a2.setLastSuccessAt(Instant.parse("2026-01-01T09:30:00Z"));

        a3.setLastAttemptAt(Instant.parse("2026-01-01T08:00:00Z"));
        a3.setLastSuccessAt(Instant.parse("2026-01-01T08:30:00Z"));

        when(syncTaskStatusService.getAllNonBlockedTasks()).thenReturn(new ArrayList<>(List.of(a1, a2, a3)));
        when(rateLimitService.allowedFor(Duration.ofSeconds(60))).thenReturn(3);
        when(syncScoringService.score(a1)).thenReturn(50);
        when(syncScoringService.score(a2)).thenReturn(50);
        when(syncScoringService.score(a3)).thenReturn(50);

        var activitiesTask = org.mockito.Mockito.mock(io.github.rosinarasto.sync.core.api.SyncTask.class);
        var activitiesHandler = org.mockito.Mockito.mock(SyncTaskStatusHandler.class);
        when(syncTaskRegistry.get(SyncTaskType.ACTIVITIES)).thenReturn(Optional.of(activitiesTask));
        when(statusHandlerRegistry.get(SyncTaskType.ACTIVITIES)).thenReturn(Optional.of(activitiesHandler));

        List<ExecutableSyncCandidate> candidates = orchestrator.computeCandidates(Duration.ofSeconds(60));

        assertEquals(
                List.of(
                        new ExecutableSyncCandidate(SyncTaskType.ACTIVITIES, 3L, activitiesTask, activitiesHandler),
                        new ExecutableSyncCandidate(SyncTaskType.ACTIVITIES, 2L, activitiesTask, activitiesHandler),
                        new ExecutableSyncCandidate(SyncTaskType.ACTIVITIES, 1L, activitiesTask, activitiesHandler)
                ),
                candidates
        );
    }

    @Test
    void computeCandidates_usesAthleteIdAsFinalDeterministicFallback() {
        var a9 = new ActivitiesSyncTaskStatusEntity(9L);
        var a4 = new ActivitiesSyncTaskStatusEntity(4L);

        a9.setLastAttemptAt(Instant.parse("2026-01-01T08:00:00Z"));
        a9.setLastSuccessAt(Instant.parse("2026-01-01T08:00:00Z"));
        a4.setLastAttemptAt(Instant.parse("2026-01-01T08:00:00Z"));
        a4.setLastSuccessAt(Instant.parse("2026-01-01T08:00:00Z"));

        when(syncTaskStatusService.getAllNonBlockedTasks()).thenReturn(new ArrayList<>(List.of(a9, a4)));
        when(rateLimitService.allowedFor(Duration.ofSeconds(60))).thenReturn(2);
        when(syncScoringService.score(a9)).thenReturn(50);
        when(syncScoringService.score(a4)).thenReturn(50);

        var activitiesTask = org.mockito.Mockito.mock(io.github.rosinarasto.sync.core.api.SyncTask.class);
        var activitiesHandler = org.mockito.Mockito.mock(SyncTaskStatusHandler.class);
        when(syncTaskRegistry.get(SyncTaskType.ACTIVITIES)).thenReturn(Optional.of(activitiesTask));
        when(statusHandlerRegistry.get(SyncTaskType.ACTIVITIES)).thenReturn(Optional.of(activitiesHandler));

        List<ExecutableSyncCandidate> candidates = orchestrator.computeCandidates(Duration.ofSeconds(60));

        assertEquals(
                List.of(
                        new ExecutableSyncCandidate(SyncTaskType.ACTIVITIES, 4L, activitiesTask, activitiesHandler),
                        new ExecutableSyncCandidate(SyncTaskType.ACTIVITIES, 9L, activitiesTask, activitiesHandler)
                ),
                candidates
        );
    }
}
