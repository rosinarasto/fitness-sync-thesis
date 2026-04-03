package io.github.rosinarasto.sync.core.orchestration;

import io.github.rosinarasto.sync.core.api.RateLimitService;
import io.github.rosinarasto.sync.core.api.SyncTask;
import io.github.rosinarasto.sync.core.config.settings.SyncScoringSettings;
import io.github.rosinarasto.sync.core.config.settings.SyncScoringSettingsResolver;
import io.github.rosinarasto.sync.core.orchestration.registry.SyncTaskRegistry;
import io.github.rosinarasto.sync.core.execution.statushandler.SyncTaskStatusHandler;
import io.github.rosinarasto.sync.core.orchestration.registry.SyncTaskStatusHandlerRegistry;
import io.github.rosinarasto.sync.core.jpa.entity.SyncTaskStatusBaseEntity;
import io.github.rosinarasto.sync.core.model.ExecutableSyncCandidate;
import io.github.rosinarasto.sync.core.model.SyncTaskType;
import io.github.rosinarasto.sync.core.service.SyncScoringService;
import io.github.rosinarasto.sync.core.service.SyncTaskStatusService;
import io.github.rosinarasto.sync.core.util.TickIntervalValidator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Computes which athlete should be synced next based on current task statuses, scoring and rate limits.
 */
public class SyncOrchestrator {

    private static final Logger log = LoggerFactory.getLogger(SyncOrchestrator.class);

    private final SyncScoringService syncScoringService;
    private final SyncScoringSettingsResolver syncScoringSettingsResolver;
    private final SyncTaskStatusService syncTaskStatusService;
    private final RateLimitService rateLimitService;
    private final SyncTaskRegistry syncTaskRegistry;
    private final SyncTaskStatusHandlerRegistry statusHandlerRegistry;

    public SyncOrchestrator(
            SyncScoringService syncScoringService,
            SyncScoringSettingsResolver syncScoringSettingsResolver,
            SyncTaskStatusService syncTaskStatusService,
            RateLimitService rateLimitService,
            SyncTaskRegistry syncTaskRegistry,
            SyncTaskStatusHandlerRegistry statusHandlerRegistry
    ) {
        this.syncScoringService = syncScoringService;
        this.syncScoringSettingsResolver = syncScoringSettingsResolver;
        this.syncTaskStatusService = syncTaskStatusService;
        this.rateLimitService = rateLimitService;
        this.syncTaskRegistry = syncTaskRegistry;
        this.statusHandlerRegistry = statusHandlerRegistry;
    }

    public List<ExecutableSyncCandidate> computeCandidates(Duration tickInterval) {
        TickIntervalValidator.validate(tickInterval);

        var syncTaskStatuses = syncTaskStatusService.getAllNonBlockedTasks();

        log.debug("Computing sync candidates for tickInterval={}, nonBlockedTasks={}", tickInterval, syncTaskStatuses.size());

        int allowed = rateLimitService.allowedFor(tickInterval);
        SyncScoringSettings scoringSettings = syncScoringSettingsResolver.resolve(tickInterval, allowed);

        syncTaskStatuses.sort(Comparator
                .comparingInt((SyncTaskStatusBaseEntity status) -> syncScoringService.score(status, scoringSettings))
                .reversed());

        log.debug("Rate limit allows {} tasks for tickInterval={}, scoringSettings={}", allowed, tickInterval, scoringSettings);

        return syncTaskStatuses.stream()
                .map(this::toExecutableCandidate)
                .flatMap(Optional::stream)
                .limit(allowed)
                .toList();
    }

    private Optional<ExecutableSyncCandidate> toExecutableCandidate(SyncTaskStatusBaseEntity status) {
        SyncTaskType taskType = status.getId().getTaskType();
        Optional<SyncTask> task = syncTaskRegistry.get(taskType);
        Optional<SyncTaskStatusHandler> handler = statusHandlerRegistry.get(taskType);

        if (task.isEmpty() || handler.isEmpty()) {
            log.debug("Skipping taskType={} because executable components are missing (taskPresent={}, handlerPresent={})",
                    taskType, task.isPresent(), handler.isPresent());
            return Optional.empty();
        }

        return Optional.of(new ExecutableSyncCandidate(
                taskType,
                status.getId().getAthleteId(),
                task.get(),
                handler.get()
        ));
    }
}
