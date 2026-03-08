package io.github.rosinarasto.sync.core.execution;

import io.github.rosinarasto.sync.core.api.SyncTask;
import io.github.rosinarasto.sync.core.execution.registry.SyncTaskRegistry;
import io.github.rosinarasto.sync.core.execution.statushandler.SyncTaskStatusHandler;
import io.github.rosinarasto.sync.core.execution.statushandler.registry.SyncTaskStatusHandlerRegistry;
import io.github.rosinarasto.sync.core.exception.PermanentApiException;
import io.github.rosinarasto.sync.core.exception.RateLimitExceededException;
import io.github.rosinarasto.sync.core.exception.TransientApiException;
import io.github.rosinarasto.sync.core.exception.UnauthorizedException;
import io.github.rosinarasto.sync.core.jpa.entity.SyncTaskStatusBaseEntity;
import io.github.rosinarasto.sync.core.model.SyncCandidate;
import io.github.rosinarasto.sync.core.model.TaskState;
import io.github.rosinarasto.sync.core.policy.BackoffPolicy;
import io.github.rosinarasto.sync.core.policy.RetryPolicy;
import io.github.rosinarasto.sync.core.util.BodyTruncator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.PrintWriter;
import java.io.StringWriter;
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
        } catch (PermanentApiException | TransientApiException | RateLimitExceededException | UnauthorizedException e) {
            updateStatusFailure(syncCandidate, status, e, now);
        } catch (RuntimeException e) {
            updateStatusFailure(syncCandidate, status, new TransientApiException("Unexpected sync task failure", e), now);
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

    private void updateStatusFailure(SyncCandidate syncCandidate, SyncTaskStatusBaseEntity syncTaskStatus, Exception e, Instant now) {
        int consecutiveFailures = syncTaskStatus.getConsecutiveFailures() + 1;
        syncTaskStatus.setConsecutiveFailures(consecutiveFailures);
        syncTaskStatus.setLastError(toPersistableError(e));

        if (retryPolicy.shouldRetry(e)) {
            Duration delay = backoffPolicy.nextDelay(consecutiveFailures);
            syncTaskStatus.setBlockedUntil(now.plus(delay));
            log.warn(
                    "Sync task failed (retry scheduled) task={} athleteId={} consecutiveFailures={} delay={} blockedUntil={} errorType={} error={}",
                    syncCandidate.syncTaskType(),
                    syncCandidate.athleteId(),
                    consecutiveFailures,
                    delay,
                    syncTaskStatus.getBlockedUntil(),
                    e.getClass().getSimpleName(),
                    e.getMessage(),
                    e
            );
        } else {
            syncTaskStatus.setTaskState(TaskState.PERMANENTLY_FAILED);
            log.error(
                    "Sync task marked as permanently failed (no retry) task={} athleteId={} consecutiveFailures={} errorType={} error={}",
                    syncCandidate.syncTaskType(),
                    syncCandidate.athleteId(),
                    consecutiveFailures,
                    e.getClass().getSimpleName(),
                    e.getMessage(),
                    e
            );
        }
    }

    private static String toPersistableError(Throwable t) {
        StringWriter sw = new StringWriter();
        t.printStackTrace(new PrintWriter(sw));

        return BodyTruncator.truncate(sw.toString(), 2000);
    }
}
