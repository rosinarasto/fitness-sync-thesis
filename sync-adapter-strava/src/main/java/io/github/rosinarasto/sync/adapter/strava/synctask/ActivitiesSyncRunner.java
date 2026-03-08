package io.github.rosinarasto.sync.adapter.strava.synctask;

import io.github.rosinarasto.sync.adapter.strava.api.StravaDataSink;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaActivitiesCursorEntity;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaActivitiesCursorPhase;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaTokenEntity;
import io.github.rosinarasto.sync.adapter.strava.model.dto.StravaActivityDto;
import io.github.rosinarasto.sync.adapter.strava.service.ActivityIdPage;
import io.github.rosinarasto.sync.adapter.strava.service.StravaActivitiesCursorService;
import io.github.rosinarasto.sync.adapter.strava.service.StravaActivitiesService;
import io.github.rosinarasto.sync.core.execution.statushandler.ActivitiesSyncTaskStatusHandler;
import io.github.rosinarasto.sync.core.jpa.entity.ActivitiesSyncTaskStatusEntity;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Extracted state-machine logic for activities sync.
 * <p>
 * One call performs at most one Strava list-IDs call OR one Strava activity-detail call.
 */
public class ActivitiesSyncRunner {

    private final StravaActivitiesService stravaActivitiesService;
    private final StravaDataSink stravaDataSink;
    private final ActivitiesSyncTaskStatusHandler activitiesSyncTaskStatusHandler;
    private final StravaActivitiesCursorService cursorService;

    public ActivitiesSyncRunner(
            StravaActivitiesService stravaActivitiesService,
            StravaDataSink stravaDataSink,
            ActivitiesSyncTaskStatusHandler activitiesSyncTaskStatusHandler,
            StravaActivitiesCursorService cursorService
    ) {
        this.stravaActivitiesService = stravaActivitiesService;
        this.stravaDataSink = stravaDataSink;
        this.activitiesSyncTaskStatusHandler = activitiesSyncTaskStatusHandler;
        this.cursorService = cursorService;
    }

    public void runOneStep(
            Long athleteId,
            StravaTokenEntity token,
            ActivitiesSyncTaskStatusEntity status,
            StravaActivitiesCursorEntity cursor,
            Instant fetchedUntil,
            int days,
            boolean isUpdate
    ) {
        if (cursor.getPhase() == StravaActivitiesCursorPhase.LIST_IDS) {
            fetchOneIdsPage(cursor, token, fetchedUntil, days, isUpdate);
            return;
        }

        fetchOneActivityDetail(cursor, athleteId, token, isUpdate);

        if (cursorCompleted(cursor)) {
            status.setFetchedUntil(cursor.getMaxStartDate());
            activitiesSyncTaskStatusHandler.save(status);
            cursorService.delete(athleteId);
            return;
        }

        cursorService.save(cursor);
    }

    private void fetchOneIdsPage(
            StravaActivitiesCursorEntity cursor,
            StravaTokenEntity token,
            Instant fetchedUntil,
            int days,
            boolean isUpdate
    ) {
        ActivityIdPage pageResult = stravaActivitiesService.getActivityIds(
                token,
                cursor.getNextPage(),
                days,
                fetchedUntil,
                isUpdate
        );

        cursor.setPendingIds(new ArrayList<>(pageResult.ids()));
        cursor.setPendingIndex(0);
        cursor.setLastPage(pageResult.lastPage());
        cursor.setPhase(StravaActivitiesCursorPhase.FETCH_DETAILS);
        cursorService.save(cursor);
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
            if (!cursor.isLastPage()) {
                cursor.setNextPage(cursor.getNextPage() + 1);
                cursor.setPhase(StravaActivitiesCursorPhase.LIST_IDS);
            }
            return;
        }

        long activityId = pending.get(idx);
        StravaActivityDto activity = stravaActivitiesService.fetchActivity(token, activityId);

        stravaDataSink.persistActivity(athleteId, activity, isUpdate);

        Instant startDate = activity != null ? activity.startDate() : null;
        if (startDate != null && (cursor.getMaxStartDate() == null || startDate.isAfter(cursor.getMaxStartDate()))) {
            cursor.setMaxStartDate(startDate);
        }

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
