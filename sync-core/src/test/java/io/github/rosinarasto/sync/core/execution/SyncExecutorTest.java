package io.github.rosinarasto.sync.core.execution;

import io.github.rosinarasto.sync.core.api.CleanupAfterSuccess;
import io.github.rosinarasto.sync.core.api.SyncTask;
import io.github.rosinarasto.sync.core.exception.PermanentApiException;
import io.github.rosinarasto.sync.core.exception.TransientApiException;
import io.github.rosinarasto.sync.core.execution.registry.SyncTaskRegistry;
import io.github.rosinarasto.sync.core.execution.statushandler.SyncTaskStatusHandler;
import io.github.rosinarasto.sync.core.execution.statushandler.registry.SyncTaskStatusHandlerRegistry;
import io.github.rosinarasto.sync.core.jpa.entity.ActivitiesSyncTaskStatusEntity;
import io.github.rosinarasto.sync.core.jpa.entity.SyncTaskStatusBaseEntity;
import io.github.rosinarasto.sync.core.model.SyncCandidate;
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

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SyncExecutorTest {

    private static final Instant NOW = Instant.parse("2026-02-23T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    @Mock
    BackoffPolicy backoffPolicy;

    @Mock
    RetryPolicy retryPolicy;

    @Mock
    SyncTaskRegistry taskRegistry;

    @Mock
    SyncTaskStatusHandlerRegistry statusHandlerRegistry;

    @Mock
    SyncTaskStatusHandler statusHandler;

    @Captor
    ArgumentCaptor<SyncTaskStatusBaseEntity> savedStatusCaptor;

    SyncExecutor syncExecutor;

    @BeforeEach
    void setUp() {
        syncExecutor = new SyncExecutor(
                CLOCK,
                backoffPolicy,
                retryPolicy,
                taskRegistry,
                statusHandlerRegistry
        );
    }

    @Test
    void execute_success_resetsFailureFields_andSaves() {
        var candidate = new SyncCandidate(SyncTaskType.ACTIVITIES, "subj-1");
        SyncTask task = mock(SyncTask.class);

        var status = new ActivitiesSyncTaskStatusEntity("subj-1");
        status.setManualBoost(3);
        status.setConsecutiveFailures(2);
        status.setLastError("boom");
        status.setBlockedUntil(NOW.plusSeconds(60));

        when(taskRegistry.getOrThrow(SyncTaskType.ACTIVITIES)).thenReturn(task);
        when(statusHandlerRegistry.getOrThrow(SyncTaskType.ACTIVITIES)).thenReturn(statusHandler);
        when(statusHandler.getBySubjectIdOrThrow("subj-1")).thenReturn(status);

        syncExecutor.execute(candidate);

        verify(task).execute("subj-1");
        verify(statusHandler).save(savedStatusCaptor.capture());

        var saved = savedStatusCaptor.getValue();
        assertNotNull(saved.getLastAttemptAt());
        assertNotNull(saved.getLastSuccessAt());
        assertEquals(0, saved.getConsecutiveFailures());
        assertEquals(0, saved.getManualBoost());
        assertNull(saved.getLastError());
    }

    @Test
    void execute_success_callsCleanupWhenSupported() {
        var candidate = new SyncCandidate(SyncTaskType.ACTIVITIES, "subj-1");

        class CleanupTask implements SyncTask, CleanupAfterSuccess {
            boolean executed;
            boolean cleaned;

            @Override
            public SyncTaskType getTaskType() {
                return SyncTaskType.ACTIVITIES;
            }

            @Override
            public void execute(String subjectId) {
                executed = true;
            }

            @Override
            public void cleanup(String subjectId) {
                cleaned = true;
            }
        }

        var task = new CleanupTask();
        var status = new ActivitiesSyncTaskStatusEntity("subj-1");

        when(taskRegistry.getOrThrow(SyncTaskType.ACTIVITIES)).thenReturn(task);
        when(statusHandlerRegistry.getOrThrow(SyncTaskType.ACTIVITIES)).thenReturn(statusHandler);
        when(statusHandler.getBySubjectIdOrThrow("subj-1")).thenReturn(status);

        syncExecutor.execute(candidate);

        assertTrue(task.executed);
        assertTrue(task.cleaned);
        verify(statusHandler).save(any());
    }

    @Test
    void execute_failure_retryable_blocksUntilBackoffDelay() {
        var candidate = new SyncCandidate(SyncTaskType.ACTIVITIES, "subj-1");
        SyncTask task = mock(SyncTask.class);

        var status = new ActivitiesSyncTaskStatusEntity("subj-1");
        status.setConsecutiveFailures(1);

        when(taskRegistry.getOrThrow(SyncTaskType.ACTIVITIES)).thenReturn(task);
        when(statusHandlerRegistry.getOrThrow(SyncTaskType.ACTIVITIES)).thenReturn(statusHandler);
        when(statusHandler.getBySubjectIdOrThrow("subj-1")).thenReturn(status);

        doThrow(new TransientApiException("temporary"))
                .when(task)
                .execute("subj-1");

        when(retryPolicy.shouldRetry(any())).thenReturn(true);
        when(backoffPolicy.nextDelay(2)).thenReturn(Duration.ofHours(2));

        syncExecutor.execute(candidate);

        verify(statusHandler).save(savedStatusCaptor.capture());
        var saved = savedStatusCaptor.getValue();

        assertEquals(2, saved.getConsecutiveFailures());
        assertNotNull(saved.getLastAttemptAt());
        assertEquals("temporary", saved.getLastError());
        assertNotNull(saved.getBlockedUntil());
        assertEquals(NOW.plus(Duration.ofHours(2)), saved.getBlockedUntil());
        assertEquals(TaskState.ACTIVE, saved.getTaskState());
    }

    @Test
    void execute_failure_nonRetryable_marksPermanentlyFailed() {
        var candidate = new SyncCandidate(SyncTaskType.ACTIVITIES, "subj-1");
        SyncTask task = mock(SyncTask.class);

        var status = new ActivitiesSyncTaskStatusEntity("subj-1");

        when(taskRegistry.getOrThrow(SyncTaskType.ACTIVITIES)).thenReturn(task);
        when(statusHandlerRegistry.getOrThrow(SyncTaskType.ACTIVITIES)).thenReturn(statusHandler);
        when(statusHandler.getBySubjectIdOrThrow("subj-1")).thenReturn(status);

        doThrow(new PermanentApiException("permanent"))
                .when(task)
                .execute("subj-1");

        when(retryPolicy.shouldRetry(any())).thenReturn(false);

        syncExecutor.execute(candidate);

        verify(statusHandler).save(savedStatusCaptor.capture());
        var saved = savedStatusCaptor.getValue();

        assertEquals(TaskState.PERMANENTLY_FAILED, saved.getTaskState());
        assertEquals(1, saved.getConsecutiveFailures());
        assertEquals("permanent", saved.getLastError());
    }
}
