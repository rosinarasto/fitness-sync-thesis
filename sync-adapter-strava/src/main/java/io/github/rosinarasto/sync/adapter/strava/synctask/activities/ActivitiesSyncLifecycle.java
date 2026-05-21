package io.github.rosinarasto.sync.adapter.strava.synctask.activities;

import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaActivitiesCursorEntity;
import io.github.rosinarasto.sync.adapter.strava.service.StravaActivitiesCursorService;
import io.github.rosinarasto.sync.core.execution.statushandler.ActivitiesSyncTaskStatusHandler;
import io.github.rosinarasto.sync.core.jpa.entity.ActivitiesSyncTaskStatusEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.time.Instant;

/**
 * Encapsulates shared status and cursor lifecycle side effects for activities sync.
 */
public final class ActivitiesSyncLifecycle {

    private static final Logger log = LoggerFactory.getLogger(ActivitiesSyncLifecycle.class);
    private static final Duration FIRST_EMPTY_DISCOVERY_BACKOFF = Duration.ofHours(6);
    private static final Duration SECOND_EMPTY_DISCOVERY_BACKOFF = Duration.ofHours(24);
    private static final Duration REPEATED_EMPTY_DISCOVERY_BACKOFF = Duration.ofHours(72);

    private final ActivitiesSyncTaskStatusHandler statusHandler;
    private final StravaActivitiesCursorService cursorService;

    public ActivitiesSyncLifecycle(
            ActivitiesSyncTaskStatusHandler statusHandler,
            StravaActivitiesCursorService cursorService
    ) {
        this.statusHandler = statusHandler;
        this.cursorService = cursorService;
    }

    void completeCursor(
            ActivitiesSyncTaskStatusEntity status,
            StravaActivitiesCursorEntity cursor,
            Long athleteId
    ) {
        log.info(
                "Activities sync completed athleteId={} maxStartDate={} lastPage={} nextPage={}",
                athleteId,
                cursor.getMaxStartDate(),
                cursor.isLastPage(),
                cursor.getNextPage()
        );
        status.setFetchedUntil(cursor.getMaxStartDate());
        status.markSyncFlowCompleted();
        statusHandler.save(status);
        cursorService.delete(athleteId);
    }

    void completeEmptyDiscovery(
            ActivitiesSyncTaskStatusEntity status,
            StravaActivitiesCursorEntity cursor,
            Instant discoveredAt
    ) {
        status.markDiscoveryEmpty(
                discoveredAt,
                discoveredAt.plus(discoveryBackoff(status.getConsecutiveEmptyDiscoveries() + 1))
        );
        status.setFetchedUntil(cursor.getMaxStartDate());
        status.markSyncFlowCompleted();
        statusHandler.save(status);
        cursorService.delete(cursor.getAthleteId());
    }

    void markDiscoveryFoundData(ActivitiesSyncTaskStatusEntity status, Instant discoveredAt) {
        status.markDiscoveryFoundData(discoveredAt);
        statusHandler.save(status);
    }

    void persistOngoingProgress(
            ActivitiesSyncTaskStatusEntity status,
            StravaActivitiesCursorEntity cursor
    ) {
        cursorService.save(cursor);
    }

    void addPendingPriorityBoost(ActivitiesSyncTaskStatusEntity status, int pendingCount) {
        if (pendingCount > 0) {
            status.setPriorityBoost(status.getPriorityBoost() + pendingCount);
        }
    }

    void consumeFetchedDetailPriorityBoost(ActivitiesSyncTaskStatusEntity status) {
        status.setPriorityBoost(Math.max(0, status.getPriorityBoost() - 1));
    }

    private Duration discoveryBackoff(int consecutiveEmptyDiscoveries) {
        if (consecutiveEmptyDiscoveries <= 1) {
            return FIRST_EMPTY_DISCOVERY_BACKOFF;
        }

        if (consecutiveEmptyDiscoveries == 2) {
            return SECOND_EMPTY_DISCOVERY_BACKOFF;
        }

        return REPEATED_EMPTY_DISCOVERY_BACKOFF;
    }
}
