package io.github.rosinarasto.sync.adapter.strava.synctask.activities;

import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaActivitiesCursorEntity;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaTokenEntity;
import io.github.rosinarasto.sync.adapter.strava.model.StravaActivitiesCursorPhase;
import io.github.rosinarasto.sync.core.jpa.entity.ActivitiesSyncTaskStatusEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.time.Instant;

/**
 * Extracted state-machine logic for activities sync.
 * <p>
 * One runner step performs exactly one state-machine transition backed by at most
 * one Strava API call.
 */
public class ActivitiesSyncRunner {

    private static final Logger log = LoggerFactory.getLogger(ActivitiesSyncRunner.class);

    private final ActivitiesListIdsStep listIdsStep;
    private final ActivitiesFetchDetailsStep fetchDetailsStep;

    public ActivitiesSyncRunner(
            ActivitiesListIdsStep listIdsStep,
            ActivitiesFetchDetailsStep fetchDetailsStep
    ) {
        this.listIdsStep = listIdsStep;
        this.fetchDetailsStep = fetchDetailsStep;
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
            listIdsStep.run(status, cursor, token, fetchedUntil, lookBackWindow, isUpdate);
            return;
        }

        fetchDetailsStep.run(athleteId, token, status, cursor, isUpdate);
    }
}
