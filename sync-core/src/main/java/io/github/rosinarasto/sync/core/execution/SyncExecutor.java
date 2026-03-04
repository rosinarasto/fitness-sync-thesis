package io.github.rosinarasto.sync.core.execution;

import io.github.rosinarasto.sync.core.api.CleanupAfterSuccess;
import io.github.rosinarasto.sync.core.api.SyncTask;
import io.github.rosinarasto.sync.core.execution.registry.SyncTaskRegistry;
import io.github.rosinarasto.sync.core.execution.statushandler.SyncTaskStatusHandler;
import io.github.rosinarasto.sync.core.execution.statushandler.registry.SyncTaskStatusHandlerRegistry;
import io.github.rosinarasto.sync.core.jpa.entity.SyncTaskStatusBaseEntity;
import io.github.rosinarasto.sync.core.model.SyncCandidate;
import io.github.rosinarasto.sync.core.model.TaskState;
import io.github.rosinarasto.sync.core.policy.BackoffPolicy;
import io.github.rosinarasto.sync.core.policy.RetryPolicy;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Executes a single {@link SyncCandidate} by locating the corresponding
 * {@link SyncTask} implementation and updating its persisted status.
 */
@Component
public class SyncExecutor {

    private final Clock clock;

    private final BackoffPolicy backoffPolicy;
    private final RetryPolicy retryPolicy;

    private final SyncTaskRegistry taskRegistry;
    private final SyncTaskStatusHandlerRegistry statusHandlerRegistry;

    public SyncExecutor(
            Clock clock,
            BackoffPolicy backoffPolicy,
            RetryPolicy retryPolicy,
            SyncTaskRegistry taskRegistry,
            SyncTaskStatusHandlerRegistry statusHandlerRegistry
    ) {
        this.clock = clock;
        this.backoffPolicy = backoffPolicy;
        this.retryPolicy = retryPolicy;
        this.taskRegistry = taskRegistry;
        this.statusHandlerRegistry = statusHandlerRegistry;
    }

    public void execute(SyncCandidate syncCandidate) {
        SyncTask task = taskRegistry.getOrThrow(syncCandidate.syncTaskType());
        SyncTaskStatusHandler statusHandler = statusHandlerRegistry.getOrThrow(syncCandidate.syncTaskType());

        var status = statusHandler.getByAthleteIdOrThrow(syncCandidate.athleteId());

        var now = clock.instant();
        status.setLastAttemptAt(now);

        try {
            task.execute(syncCandidate.athleteId());
            updateStatusSuccess(status, task, now);
        } catch (Exception e) {
            updateStatusFailure(status, e, now);
        } finally {
            statusHandler.save(status);
        }
    }

    private void updateStatusSuccess(SyncTaskStatusBaseEntity syncTaskStatus, SyncTask syncTask, Instant now) {
        syncTaskStatus.setLastSuccessAt(now);
        syncTaskStatus.setManualBoost(0);
        syncTaskStatus.setConsecutiveFailures(0);
        syncTaskStatus.setLastError(null);

        if (syncTask instanceof CleanupAfterSuccess) {
            ((CleanupAfterSuccess) syncTask).cleanup(syncTaskStatus.getId().getAthleteId());
        }
    }

    private void updateStatusFailure(SyncTaskStatusBaseEntity syncTaskStatus, Exception e, Instant now) {
        int consecutiveFailures = syncTaskStatus.getConsecutiveFailures() + 1;
        syncTaskStatus.setConsecutiveFailures(consecutiveFailures);
        syncTaskStatus.setLastError(e.getMessage());

        if (retryPolicy.shouldRetry(e)) {
            Duration delay = backoffPolicy.nextDelay(consecutiveFailures);
            syncTaskStatus.setBlockedUntil(now.plus(delay));
        } else {
            syncTaskStatus.setTaskState(TaskState.PERMANENTLY_FAILED);
        }
    }
}
