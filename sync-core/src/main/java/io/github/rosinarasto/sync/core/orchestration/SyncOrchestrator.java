package io.github.rosinarasto.sync.core.orchestration;

import io.github.rosinarasto.sync.core.api.RateLimitService;
import io.github.rosinarasto.sync.core.jpa.entity.SyncTaskStatusBaseEntity;
import io.github.rosinarasto.sync.core.model.SyncCandidate;
import io.github.rosinarasto.sync.core.service.SyncScoringService;
import io.github.rosinarasto.sync.core.service.SyncTaskStatusService;
import io.github.rosinarasto.sync.core.util.TickIntervalValidator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.Comparator;
import java.util.List;

/**
 * Computes which athlete should be synced next based on current task statuses, scoring and rate limits.
 */
public class SyncOrchestrator {

    private static final Logger log = LoggerFactory.getLogger(SyncOrchestrator.class);

    private final SyncScoringService syncScoringService;
    private final SyncTaskStatusService syncTaskStatusService;
    private final RateLimitService rateLimitService;

    public SyncOrchestrator(
            SyncScoringService syncScoringService,
            SyncTaskStatusService syncTaskStatusService,
            RateLimitService rateLimitService
    ) {
        this.syncScoringService = syncScoringService;
        this.syncTaskStatusService = syncTaskStatusService;
        this.rateLimitService = rateLimitService;
    }

    public List<SyncCandidate> computeCandidates(Duration tickInterval) {
        TickIntervalValidator.validate(tickInterval);

        var syncTaskStatuses = syncTaskStatusService.getAllNonBlockedTasks();

        log.debug("Computing sync candidates for tickInterval={}, nonBlockedTasks={}", tickInterval, syncTaskStatuses.size());

        syncTaskStatuses.sort(Comparator
                .<SyncTaskStatusBaseEntity>comparingInt(status -> syncScoringService.score(status, tickInterval))
                .reversed());

        int allowed = rateLimitService.allowedFor(tickInterval);
        log.debug("Rate limit allows {} tasks for tickInterval={}", allowed, tickInterval);

        return syncTaskStatuses.stream()
                .limit(allowed)
                .map(status -> new SyncCandidate(status.getId().getTaskType(), status.getId().getAthleteId()))
                .toList();
    }
}
