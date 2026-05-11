package io.github.rosinarasto.sync.adapter.strava.synctask.activities;

import io.github.rosinarasto.sync.adapter.strava.api.StravaDataSink;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaActivitiesCursorEntity;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaTokenEntity;
import io.github.rosinarasto.sync.adapter.strava.model.dto.StravaActivityDto;
import io.github.rosinarasto.sync.adapter.strava.service.StravaActivitiesService;
import io.github.rosinarasto.sync.core.jpa.entity.ActivitiesSyncTaskStatusEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * Executes one {@code FETCH_DETAILS} step of the activities sync state machine.
 */
public final class ActivitiesFetchDetailsStep {

    private static final Logger log = LoggerFactory.getLogger(ActivitiesFetchDetailsStep.class);

    private final StravaActivitiesService stravaActivitiesService;
    private final StravaDataSink stravaDataSink;
    private final ActivitiesSyncLifecycle lifecycle;

    public ActivitiesFetchDetailsStep(
            StravaActivitiesService stravaActivitiesService,
            StravaDataSink stravaDataSink,
            ActivitiesSyncLifecycle lifecycle
    ) {
        this.stravaActivitiesService = stravaActivitiesService;
        this.stravaDataSink = stravaDataSink;
        this.lifecycle = lifecycle;
    }

    void run(
            Long athleteId,
            StravaTokenEntity token,
            ActivitiesSyncTaskStatusEntity status,
            StravaActivitiesCursorEntity cursor,
            boolean isUpdate
    ) {
        boolean fetchedDetail = fetchOneActivityDetail(cursor, athleteId, token, isUpdate);
        if (fetchedDetail) {
            lifecycle.consumeFetchedDetailPriorityBoost(status);
        }

        if (ActivitiesCursorState.cursorCompleted(cursor)) {
            lifecycle.completeCursor(status, cursor, athleteId);
            return;
        }

        lifecycle.persistOngoingProgress(status, cursor);
    }

    private boolean fetchOneActivityDetail(
            StravaActivitiesCursorEntity cursor,
            Long athleteId,
            StravaTokenEntity token,
            boolean isUpdate
    ) {
        List<Long> pending = cursor.getPendingIds();
        int idx = cursor.getPendingIndex();

        if (pending == null || pending.isEmpty() || idx >= pending.size()) {
            return false;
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
        ActivitiesCursorState.updateMaxStartDate(cursor, activity != null ? activity.startDate() : null);
        cursor.setPendingIndex(idx + 1);
        return true;
    }
}
