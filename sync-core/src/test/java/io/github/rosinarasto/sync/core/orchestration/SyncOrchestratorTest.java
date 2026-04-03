package io.github.rosinarasto.sync.core.orchestration;

import io.github.rosinarasto.sync.core.api.RateLimitService;
import io.github.rosinarasto.sync.core.config.settings.SyncScoringSettings;
import io.github.rosinarasto.sync.core.config.settings.SyncScoringSettingsResolver;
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
    private SyncScoringSettingsResolver syncScoringSettingsResolver;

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
        SyncScoringSettings scoringSettings = SyncScoringSettings.defaults();
        when(syncScoringSettingsResolver.resolve(Duration.ofSeconds(60), 2)).thenReturn(scoringSettings);
        when(syncScoringService.score(a1, scoringSettings)).thenReturn(10);
        when(syncScoringService.score(a2, scoringSettings)).thenReturn(30);
        when(syncScoringService.score(w1, scoringSettings)).thenReturn(20);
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
        SyncScoringSettings scoringSettings = SyncScoringSettings.defaults();
        when(syncScoringSettingsResolver.resolve(Duration.ofSeconds(60), 10)).thenReturn(scoringSettings);
        when(syncScoringService.score(a1, scoringSettings)).thenReturn(50);
        when(syncScoringService.score(w1, scoringSettings)).thenReturn(40);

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
}
