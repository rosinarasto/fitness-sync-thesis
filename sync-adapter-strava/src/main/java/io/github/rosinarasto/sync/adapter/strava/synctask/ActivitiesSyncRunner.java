package io.github.rosinarasto.sync.adapter.strava.synctask;

import io.github.rosinarasto.sync.adapter.strava.api.StravaDataSink;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaActivitiesCursorEntity;
import io.github.rosinarasto.sync.adapter.strava.model.StravaActivitiesCursorPhase;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaTokenEntity;
import io.github.rosinarasto.sync.adapter.strava.model.dto.StravaActivityDto;
import io.github.rosinarasto.sync.adapter.strava.model.ActivityIdPage;
import io.github.rosinarasto.sync.adapter.strava.service.StravaActivitiesCursorService;
import io.github.rosinarasto.sync.adapter.strava.service.StravaActivitiesService;
import io.github.rosinarasto.sync.core.execution.statushandler.ActivitiesSyncTaskStatusHandler;
import io.github.rosinarasto.sync.core.jpa.entity.ActivitiesSyncTaskStatusEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.LinkedHashSet;

/**
 * Extracted state-machine logic for activities sync.
 * <p>
 * One call performs at most one Strava list-IDs call OR one Strava activity-detail call.
 */
public class ActivitiesSyncRunner {

    private static final Logger log = LoggerFactory.getLogger(ActivitiesSyncRunner.class);

    private final StravaActivitiesService stravaActivitiesService;
    private final StravaDataSink stravaDataSink;
    private final ActivitiesSyncTaskStatusHandler activitiesSyncTaskStatusHandler;
    private final StravaActivitiesCursorService cursorService;
    private final Clock clock;

    public ActivitiesSyncRunner(
            StravaActivitiesService stravaActivitiesService,
            StravaDataSink stravaDataSink,
            ActivitiesSyncTaskStatusHandler activitiesSyncTaskStatusHandler,
            StravaActivitiesCursorService cursorService,
            Clock clock
    ) {
        this.stravaActivitiesService = stravaActivitiesService;
        this.stravaDataSink = stravaDataSink;
        this.activitiesSyncTaskStatusHandler = activitiesSyncTaskStatusHandler;
        this.cursorService = cursorService;
        this.clock = clock;
    }

    public void runOneStep(
            Long athleteId,
            StravaTokenEntity token,
            ActivitiesSyncTaskStatusEntity status,
            StravaActivitiesCursorEntity cursor,
            Instant fetchedUntil,
            Duration lookBackWindow,
            boolean isUpdate
    ) {
        log.debug(
                "Activities sync step athleteId={} phase={} nextPage={} pendingIndex={} pendingSize={} lastPage={} fetchedUntil={} lookBackWindow={} isUpdate={} maxStartDate={}",
                athleteId,
                cursor.getPhase(),
                cursor.getNextPage(),
                cursor.getPendingIndex(),
                cursor.getPendingIds() == null ? null : cursor.getPendingIds().size(),
                cursor.isLastPage(),
                fetchedUntil,
                lookBackWindow,
                isUpdate,
                cursor.getMaxStartDate()
        );

        if (cursor.getPhase() == StravaActivitiesCursorPhase.LIST_IDS) {
            fetchOneIdsPage(status, cursor, token, fetchedUntil, lookBackWindow, isUpdate);
            return;
        }

        fetchOneActivityDetail(cursor, athleteId, token, isUpdate);

        if (cursorCompleted(cursor)) {
            log.info(
                    "Activities sync completed athleteId={} maxStartDate={} lastPage={} nextPage={}",
                    athleteId,
                    cursor.getMaxStartDate(),
                    cursor.isLastPage(),
                    cursor.getNextPage()
            );
            status.setFetchedUntil(cursor.getMaxStartDate());
            activitiesSyncTaskStatusHandler.save(status);
            cursorService.delete(athleteId);
            return;
        }

        cursorService.save(cursor);
    }

    private void fetchOneIdsPage(
            ActivitiesSyncTaskStatusEntity status,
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
        ActivityIdPage pageResult = stravaActivitiesService.getActivityIds(
                token,
                cursor.getNextPage(),
                lookBackWindow,
                fetchedUntil,
                isUpdate
        );

        List<Long> pagePendingIds = resolvePendingIds(cursor.getAthleteId(), pageResult.ids(), isUpdate);
        updateMaxStartDate(cursor, pageResult.maxStartDate());

        log.debug(
                "Listed activity IDs athleteId={} page={} ids={} lastPage={}",
                cursor.getAthleteId(),
                cursor.getNextPage(),
                pagePendingIds.size(),
                pageResult.lastPage()
        );

        List<Long> accumulatedPendingIds = accumulatePendingIds(cursor.getPendingIds(), pagePendingIds);
        Instant now = clock.instant();

        if (accumulatedPendingIds.isEmpty() && pageResult.lastPage()) {
            status.markDiscoveryEmpty(now, now.plus(discoveryBackoff(status.getConsecutiveEmptyDiscoveries() + 1)));
            status.setFetchedUntil(cursor.getMaxStartDate());
            activitiesSyncTaskStatusHandler.save(status);
            cursorService.delete(cursor.getAthleteId());
            return;
        }

        if (!accumulatedPendingIds.isEmpty()) {
            status.markDiscoveryFoundData(now);
            activitiesSyncTaskStatusHandler.save(status);
        }

        cursor.setPendingIds(accumulatedPendingIds);
        cursor.setLastPage(pageResult.lastPage());

        if (pageResult.lastPage()) {
            cursor.setPendingIndex(0);
            cursor.setPhase(StravaActivitiesCursorPhase.FETCH_DETAILS);
        } else {
            cursor.setNextPage(cursor.getNextPage() + 1);
            cursor.setPhase(StravaActivitiesCursorPhase.LIST_IDS);
        }

        cursorService.save(cursor);
    }

    private Duration discoveryBackoff(int consecutiveEmptyDiscoveries) {
        if (consecutiveEmptyDiscoveries <= 1) {
            return Duration.ofHours(6);
        }

        if (consecutiveEmptyDiscoveries == 2) {
            return Duration.ofHours(24);
        }

        return Duration.ofHours(72);
    }

    private void updateMaxStartDate(StravaActivitiesCursorEntity cursor, Instant candidateStartDate) {
        if (candidateStartDate == null) {
            return;
        }

        if (cursor.getMaxStartDate() == null || candidateStartDate.isAfter(cursor.getMaxStartDate())) {
            cursor.setMaxStartDate(candidateStartDate);
        }
    }

    private List<Long> accumulatePendingIds(List<Long> existingPendingIds, List<Long> pagePendingIds) {
        if ((existingPendingIds == null || existingPendingIds.isEmpty()) && pagePendingIds.isEmpty()) {
            return new ArrayList<>();
        }

        Set<Long> accumulated = new LinkedHashSet<>();
        if (existingPendingIds != null) {
            accumulated.addAll(existingPendingIds);
        }

        accumulated.addAll(pagePendingIds);

        return new ArrayList<>(accumulated);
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

    private void fetchOneActivityDetail(
            StravaActivitiesCursorEntity cursor,
            Long athleteId,
            StravaTokenEntity token,
            boolean isUpdate
    ) {
        List<Long> pending = cursor.getPendingIds();
        int idx = cursor.getPendingIndex();

        if (pending == null || pending.isEmpty() || idx >= pending.size()) {
            return;
        }

        long activityId = pending.get(idx);
        log.debug(
                "Fetching activity detail athleteId={} activityId={} pendingIndex={}/{} isUpdate={}",
                athleteId,
                activityId,
                idx,
                pending.size(),
                isUpdate
        );
        StravaActivityDto activity = stravaActivitiesService.fetchActivity(token, activityId);

        stravaDataSink.persistActivity(athleteId, activity, isUpdate);

        updateMaxStartDate(cursor, activity != null ? activity.startDate() : null);

        cursor.setPendingIndex(idx + 1);
    }

    private boolean cursorCompleted(StravaActivitiesCursorEntity cursor) {
        if (cursor.getPhase() == StravaActivitiesCursorPhase.LIST_IDS) {
            return false;
        }

        List<Long> pending = cursor.getPendingIds();
        if (pending == null) {
            return cursor.isLastPage();
        }

        return cursor.isLastPage() && cursor.getPendingIndex() >= pending.size();
    }
}
