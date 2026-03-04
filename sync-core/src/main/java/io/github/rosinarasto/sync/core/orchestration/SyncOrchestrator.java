package io.github.rosinarasto.sync.core.orchestration;

import io.github.rosinarasto.sync.core.api.RateLimitService;
import io.github.rosinarasto.sync.core.model.SyncCandidate;
import io.github.rosinarasto.sync.core.service.SyncScoringService;
import io.github.rosinarasto.sync.core.service.SyncTaskStatusService;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;

/**
 * Computes which subjects should be synced next based on current task statuses, scoring and rate limits.
 */
@Component
public class SyncOrchestrator {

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

    public List<SyncCandidate> computeCandidates() {
        var syncTaskStatuses = syncTaskStatusService.getAllNonBlockedTasks();

        syncTaskStatuses.sort(Comparator.comparingInt(syncScoringService::score).reversed());

        return syncTaskStatuses.stream()
                .limit(rateLimitService.allowedNow())
                .map(status -> new SyncCandidate(status.getId().getTaskType(), status.getId().getAthleteId()))
                .toList();
    }
}
