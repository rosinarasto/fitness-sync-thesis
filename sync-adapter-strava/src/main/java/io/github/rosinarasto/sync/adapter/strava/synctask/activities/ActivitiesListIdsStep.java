package io.github.rosinarasto.sync.adapter.strava.synctask.activities;

import io.github.rosinarasto.sync.adapter.strava.api.StravaDataSink;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaActivitiesCursorEntity;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaTokenEntity;
import io.github.rosinarasto.sync.adapter.strava.model.ActivityIdPage;
import io.github.rosinarasto.sync.adapter.strava.model.StravaActivitiesCursorPhase;
import io.github.rosinarasto.sync.adapter.strava.service.StravaActivitiesService;
import io.github.rosinarasto.sync.core.jpa.entity.ActivitiesSyncTaskStatusEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Executes one {@code LIST_IDS} step of the activities sync state machine.
 */
public final class ActivitiesListIdsStep {

    private static final Logger log = LoggerFactory.getLogger(ActivitiesListIdsStep.class);

    private final StravaActivitiesService stravaActivitiesService;
    private final StravaDataSink stravaDataSink;
    private final ActivitiesSyncLifecycle lifecycle;
    private final Clock clock;

    public ActivitiesListIdsStep(
            StravaActivitiesService stravaActivitiesService,
            StravaDataSink stravaDataSink,
            ActivitiesSyncLifecycle lifecycle,
            Clock clock
    ) {
        this.stravaActivitiesService = stravaActivitiesService;
        this.stravaDataSink = stravaDataSink;
        this.lifecycle = lifecycle;
        this.clock = clock;
    }

    void run(
            ActivitiesSyncTaskStatusEntity status,
            StravaActivitiesCursorEntity cursor,
            StravaTokenEntity token,
            Instant fetchedUntil,
            Duration lookBackWindow,
            boolean isUpdate
    ) {
        ActivityIdPage pageResult = fetchActivityIdsPage(cursor, token, fetchedUntil, lookBackWindow, isUpdate);
        List<Long> accumulatedPendingIds = collectPendingIds(cursor, pageResult, isUpdate);
        Instant now = clock.instant();

        if (shouldCompleteAsEmptyDiscovery(accumulatedPendingIds, pageResult)) {
            lifecycle.completeEmptyDiscovery(status, cursor, now);
            return;
        }

        if (ActivitiesCursorState.hasPendingIds(accumulatedPendingIds)) {
            lifecycle.markDiscoveryFoundData(status, now);
        }

        advanceCursorAfterListing(cursor, accumulatedPendingIds, pageResult.lastPage());
        if (pageResult.lastPage()) {
            lifecycle.addPendingPriorityBoost(status, accumulatedPendingIds.size());
        }
        lifecycle.persistOngoingProgress(status, cursor);
    }

    private ActivityIdPage fetchActivityIdsPage(
            StravaActivitiesCursorEntity cursor,
            StravaTokenEntity token,
            Instant fetchedUntil,
            Duration lookBackWindow,
            boolean isUpdate
    ) {
        log.debug(
                "Listing activity IDs athleteId={} page={} lookBackWindow={} fetchedUntil={} isUpdate={}",
                cursor.getAthleteId(),
                cursor.getNextPage(),
                lookBackWindow,
                fetchedUntil,
                isUpdate
        );

        return stravaActivitiesService.getActivityIds(
                token,
                cursor.getNextPage(),
                lookBackWindow,
                fetchedUntil,
                isUpdate
        );
    }

    private List<Long> collectPendingIds(
            StravaActivitiesCursorEntity cursor,
            ActivityIdPage pageResult,
            boolean isUpdate
    ) {
        List<Long> pagePendingIds = resolvePendingIds(cursor.getAthleteId(), pageResult.ids(), isUpdate);
        ActivitiesCursorState.updateMaxStartDate(cursor, pageResult.maxStartDate());

        log.debug(
                "Listed activity IDs athleteId={} page={} ids={} lastPage={}",
                cursor.getAthleteId(),
                cursor.getNextPage(),
                pagePendingIds.size(),
                pageResult.lastPage()
        );

        return accumulatePendingIds(cursor.getPendingIds(), pagePendingIds);
    }

    private List<Long> resolvePendingIds(Long athleteId, List<Long> pageIds, boolean isUpdate) {
        List<Long> uniqueIds = new ArrayList<>(new LinkedHashSet<>(pageIds));
        if (isUpdate || uniqueIds.isEmpty()) {
            return uniqueIds;
        }

        Set<Long> existingIds = stravaDataSink.findExistingActivityIds(athleteId, uniqueIds);
        if (existingIds.isEmpty()) {
            return uniqueIds;
        }

        Set<Long> existingIdsSet = new HashSet<>(existingIds);

        return uniqueIds.stream()
                .filter(activityId -> !existingIdsSet.contains(activityId))
                .toList();
    }

    private void advanceCursorAfterListing(
            StravaActivitiesCursorEntity cursor,
            List<Long> accumulatedPendingIds,
            boolean lastPage
    ) {
        cursor.setPendingIds(accumulatedPendingIds);
        cursor.setLastPage(lastPage);

        if (lastPage) {
            cursor.setPendingIndex(0);
            cursor.setPhase(StravaActivitiesCursorPhase.FETCH_DETAILS);
            return;
        }

        cursor.setNextPage(cursor.getNextPage() + 1);
        cursor.setPhase(StravaActivitiesCursorPhase.LIST_IDS);
    }

    private boolean shouldCompleteAsEmptyDiscovery(List<Long> accumulatedPendingIds, ActivityIdPage pageResult) {
        return !ActivitiesCursorState.hasPendingIds(accumulatedPendingIds) && pageResult.lastPage();
    }

    private List<Long> accumulatePendingIds(List<Long> existingPendingIds, List<Long> pagePendingIds) {
        if (!ActivitiesCursorState.hasPendingIds(existingPendingIds) && !ActivitiesCursorState.hasPendingIds(pagePendingIds)) {
            return new ArrayList<>();
        }

        Set<Long> accumulated = new LinkedHashSet<>();
        if (existingPendingIds != null) {
            accumulated.addAll(existingPendingIds);
        }
        if (pagePendingIds != null) {
            accumulated.addAll(pagePendingIds);
        }

        return new ArrayList<>(accumulated);
    }
}
