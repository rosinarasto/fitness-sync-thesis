package io.github.rosinarasto.sync.core.execution;

import io.github.rosinarasto.sync.core.api.SyncTask;
import io.github.rosinarasto.sync.core.execution.registry.SyncTaskRegistry;
import io.github.rosinarasto.sync.core.execution.statushandler.SyncTaskStatusHandler;
import io.github.rosinarasto.sync.core.execution.statushandler.registry.SyncTaskStatusHandlerRegistry;
import io.github.rosinarasto.sync.core.jpa.entity.SyncTaskStatusBaseEntity;
import io.github.rosinarasto.sync.core.model.SyncCandidate;
import io.github.rosinarasto.sync.core.model.TaskState;
import io.github.rosinarasto.sync.core.policy.BackoffPolicy;
import io.github.rosinarasto.sync.core.policy.RetryPolicy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Executes a single {@link SyncCandidate} by locating the corresponding
 * {@link SyncTask} implementation and updating its persisted status.
 */
public class SyncExecutor {

    private static final Logger log = LoggerFactory.getLogger(SyncExecutor.class);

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
            log.debug("Executing sync task={} athleteId={}", syncCandidate.syncTaskType(), syncCandidate.athleteId());
            task.execute(syncCandidate.athleteId());
            updateStatusSuccess(status, now);
            statusHandler.onSuccess(status);
        } catch (Exception e) {
            log.warn(
                    "Sync task failed task={} athleteId={} consecutiveFailures={} error={}",
                    syncCandidate.syncTaskType(),
                    syncCandidate.athleteId(),
                    status.getConsecutiveFailures() + 1,
                    e.getMessage(),
                    e
            );
            updateStatusFailure(status, e, now);
        } finally {
            statusHandler.save(status);
        }
    }

    private void updateStatusSuccess(SyncTaskStatusBaseEntity syncTaskStatus, Instant now) {
        syncTaskStatus.setTaskState(TaskState.ACTIVE);
        syncTaskStatus.setBlockedUntil(null);
        syncTaskStatus.setLastSuccessAt(now);
        syncTaskStatus.setManualBoost(0);
        syncTaskStatus.setConsecutiveFailures(0);
        syncTaskStatus.setLastError(null);
    }

    private void updateStatusFailure(SyncTaskStatusBaseEntity syncTaskStatus, Exception e, Instant now) {
        int consecutiveFailures = syncTaskStatus.getConsecutiveFailures() + 1;
        syncTaskStatus.setConsecutiveFailures(consecutiveFailures);
        syncTaskStatus.setLastError(e.getMessage());

        if (retryPolicy.shouldRetry(e)) {
            Duration delay = backoffPolicy.nextDelay(consecutiveFailures);
            syncTaskStatus.setBlockedUntil(now.plus(delay));
            log.debug("Task scheduled for retry in {} (blockedUntil={})", delay, syncTaskStatus.getBlockedUntil());
        } else {
            syncTaskStatus.setTaskState(TaskState.PERMANENTLY_FAILED);
            log.error("Task marked as permanently failed (no retry). lastError={}", e.getMessage());
        }
    }
}
