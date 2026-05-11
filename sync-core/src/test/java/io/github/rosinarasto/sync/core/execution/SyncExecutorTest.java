package io.github.rosinarasto.sync.core.execution;

import io.github.rosinarasto.sync.core.api.SyncTask;
import io.github.rosinarasto.sync.core.exception.PermanentApiException;
import io.github.rosinarasto.sync.core.exception.TransientApiException;
import io.github.rosinarasto.sync.core.execution.statushandler.SyncTaskStatusHandler;
import io.github.rosinarasto.sync.core.execution.statushandler.ActivitiesSyncTaskStatusHandler;
import io.github.rosinarasto.sync.core.execution.statushandler.WeightSyncTaskStatusHandler;
import io.github.rosinarasto.sync.core.jpa.entity.ActivitiesSyncTaskStatusEntity;
import io.github.rosinarasto.sync.core.jpa.entity.SyncTaskStatusBaseEntity;
import io.github.rosinarasto.sync.core.jpa.entity.WeightSyncTaskStatusEntity;
import io.github.rosinarasto.sync.core.jpa.repository.ActivitiesSyncTaskStatusRepository;
import io.github.rosinarasto.sync.core.jpa.repository.WeightSyncTaskStatusRepository;
import io.github.rosinarasto.sync.core.model.ExecutableSyncCandidate;
import io.github.rosinarasto.sync.core.model.SyncTaskType;
import io.github.rosinarasto.sync.core.model.TaskState;
import io.github.rosinarasto.sync.core.policy.BackoffPolicy;
import io.github.rosinarasto.sync.core.policy.RetryPolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SyncExecutorTest {

    private static final Instant NOW = Instant.parse("2026-02-23T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    @Mock
    private BackoffPolicy backoffPolicy;

    @Mock
    private RetryPolicy retryPolicy;

    @Mock
    private SyncTaskStatusHandler statusHandler;

    @Captor
    private ArgumentCaptor<SyncTaskStatusBaseEntity> savedStatusCaptor;

    private SyncExecutor syncExecutor;

    @BeforeEach
    void setUp() {
        syncExecutor = new SyncExecutor(
                CLOCK,
                backoffPolicy,
                retryPolicy
        );
    }

    @Test
    void execute_success_resetsFailureFields_andSaves() {
        SyncTask task = mock(SyncTask.class);
        var candidate = new ExecutableSyncCandidate(SyncTaskType.ACTIVITIES, 1L, task, statusHandler);

        var status = new ActivitiesSyncTaskStatusEntity(1L);
        status.setPriorityBoost(3);
        status.setConsecutiveFailures(2);
        status.setLastError("boom");
        status.setBlockedUntil(NOW.plusSeconds(60));

        when(statusHandler.getByAthleteIdOrThrow(1L)).thenReturn(status);

        syncExecutor.execute(candidate);

        verify(task).execute(1L);
        verify(statusHandler).save(savedStatusCaptor.capture());

        var saved = savedStatusCaptor.getValue();
        assertNotNull(saved.getLastAttemptAt());
        assertNotNull(saved.getLastSuccessAt());
        assertEquals(0, saved.getConsecutiveFailures());
        assertEquals(3, saved.getPriorityBoost());
        assertNull(saved.getLastError());
    }

    @Test
    void execute_success_callsStatusHandlerOnSuccess() {
        SyncTask task = mock(SyncTask.class);
        var candidate = new ExecutableSyncCandidate(SyncTaskType.ACTIVITIES, 1L, task, statusHandler);
        var status = new ActivitiesSyncTaskStatusEntity(1L);

        when(statusHandler.getByAthleteIdOrThrow(1L)).thenReturn(status);

        syncExecutor.execute(candidate);

        verify(task).execute(1L);
        verify(statusHandler).onSuccess(status);
        verify(statusHandler).save(any());
    }

    @Test
    void execute_success_preservesPriorityBoostForOngoingActivitiesSync() {
        ActivitiesSyncTaskStatusRepository repository = mock(ActivitiesSyncTaskStatusRepository.class);
        ActivitiesSyncTaskStatusHandler handler = new ActivitiesSyncTaskStatusHandler(repository);
        var status = new ActivitiesSyncTaskStatusEntity(1L);
        status.setPriorityBoost(1);

        SyncTask task = mock(SyncTask.class);
        var candidate = new ExecutableSyncCandidate(SyncTaskType.ACTIVITIES, 1L, task, handler);

        when(repository.findByAthleteId(1L)).thenReturn(Optional.of(status));
        doAnswer(invocation -> {
            status.setPriorityBoost(status.getPriorityBoost() + 4);
            return null;
        }).when(task).execute(1L);

        syncExecutor.execute(candidate);

        ArgumentCaptor<ActivitiesSyncTaskStatusEntity> activitiesStatusCaptor =
                ArgumentCaptor.forClass(ActivitiesSyncTaskStatusEntity.class);
        verify(repository).save(activitiesStatusCaptor.capture());
        var saved = activitiesStatusCaptor.getValue();

        assertEquals(5, saved.getPriorityBoost());
        assertEquals(0, saved.getConsecutiveFailures());
        assertNull(saved.getLastError());
    }

    @Test
    void execute_success_clearsManualBoostForOneStepWeightSync() {
        WeightSyncTaskStatusRepository repository = mock(WeightSyncTaskStatusRepository.class);
        WeightSyncTaskStatusHandler handler = new WeightSyncTaskStatusHandler(repository);
        var status = new WeightSyncTaskStatusEntity(1L);
        status.setPriorityBoost(1);

        SyncTask task = mock(SyncTask.class);
        var candidate = new ExecutableSyncCandidate(SyncTaskType.WEIGHT, 1L, task, handler);

        when(repository.findByAthleteId(1L)).thenReturn(Optional.of(status));

        syncExecutor.execute(candidate);

        ArgumentCaptor<WeightSyncTaskStatusEntity> weightStatusCaptor =
                ArgumentCaptor.forClass(WeightSyncTaskStatusEntity.class);
        verify(repository).save(weightStatusCaptor.capture());
        var saved = weightStatusCaptor.getValue();

        assertEquals(0, saved.getPriorityBoost());
    }

    @Test
    void execute_failure_retryable_blocksUntilBackoffDelay() {
        SyncTask task = mock(SyncTask.class);
        var candidate = new ExecutableSyncCandidate(SyncTaskType.ACTIVITIES, 1L, task, statusHandler);

        var status = new ActivitiesSyncTaskStatusEntity(1L);
        status.setConsecutiveFailures(1);

        when(statusHandler.getByAthleteIdOrThrow(1L)).thenReturn(status);

        doThrow(new TransientApiException("temporary"))
                .when(task)
                .execute(1L);

        when(retryPolicy.shouldRetry(any())).thenReturn(true);
        when(backoffPolicy.nextDelay(2)).thenReturn(Duration.ofHours(2));

        syncExecutor.execute(candidate);

        verify(statusHandler).save(savedStatusCaptor.capture());
        var saved = savedStatusCaptor.getValue();

        assertEquals(2, saved.getConsecutiveFailures());
        assertNotNull(saved.getLastAttemptAt());
        assertNotNull(saved.getLastError());
        assertTrue(saved.getLastError().contains("TransientApiException"));
        assertNotNull(saved.getBlockedUntil());
        assertEquals(NOW.plus(Duration.ofHours(2)), saved.getBlockedUntil());
        assertEquals(TaskState.ACTIVE, saved.getTaskState());
    }

    @Test
    void execute_failure_nonRetryable_marksPermanentlyFailed() {
        SyncTask task = mock(SyncTask.class);
        var candidate = new ExecutableSyncCandidate(SyncTaskType.ACTIVITIES, 1L, task, statusHandler);

        var status = new ActivitiesSyncTaskStatusEntity(1L);

        when(statusHandler.getByAthleteIdOrThrow(1L)).thenReturn(status);

        doThrow(new PermanentApiException("permanent"))
                .when(task)
                .execute(1L);

        when(retryPolicy.shouldRetry(any())).thenReturn(false);

        syncExecutor.execute(candidate);

        verify(statusHandler).save(savedStatusCaptor.capture());
        var saved = savedStatusCaptor.getValue();

        assertEquals(TaskState.PERMANENTLY_FAILED, saved.getTaskState());
        assertEquals(1, saved.getConsecutiveFailures());
        assertNotNull(saved.getLastError());
        assertTrue(saved.getLastError().contains("PermanentApiException"));
    }
}
