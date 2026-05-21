package io.github.rosinarasto.sync.adapter.strava.synctask.activities;

import io.github.rosinarasto.sync.adapter.strava.api.StravaDataSink;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaActivitiesCursorEntity;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaTokenEntity;
import io.github.rosinarasto.sync.adapter.strava.model.StravaActivitiesCursorPhase;
import io.github.rosinarasto.sync.adapter.strava.model.dto.StravaActivityDto;
import io.github.rosinarasto.sync.adapter.strava.service.StravaActivitiesService;
import io.github.rosinarasto.sync.core.jpa.entity.ActivitiesSyncTaskStatusEntity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ActivitiesFetchDetailsStepTest {

    private static final Long ATHLETE_ID = 123L;

    @Mock
    private StravaActivitiesService stravaActivitiesService;

    @Mock
    private StravaDataSink stravaDataSink;

    @Mock
    private ActivitiesSyncLifecycle lifecycle;

    private ActivitiesFetchDetailsStep step;

    @BeforeEach
    void setUp() {
        step = new ActivitiesFetchDetailsStep(stravaActivitiesService, stravaDataSink, lifecycle);
    }

    @Test
    void run_whenLastPendingDetail_completesCursor() {
        var token = new StravaTokenEntity(ATHLETE_ID, "access", "refresh", Instant.EPOCH);
        var status = new ActivitiesSyncTaskStatusEntity(ATHLETE_ID);
        var cursor = cursor(List.of(10L), 0, true);
        var activity = new StravaActivityDto(10L, Instant.parse("2024-01-02T10:00:00Z"), null, 0.0, null, null, null, null, null, "Ride");

        when(stravaActivitiesService.fetchActivity(token, 10L)).thenReturn(activity);

        step.run(ATHLETE_ID, token, status, cursor, true);

        assertEquals(1, cursor.getPendingIndex());
        assertEquals(Instant.parse("2024-01-02T10:00:00Z"), cursor.getMaxStartDate());
        verify(stravaDataSink).persistActivity(ATHLETE_ID, activity, true);
        verify(lifecycle).completeCursor(status, cursor, ATHLETE_ID);
        verify(lifecycle, never()).persistOngoingProgress(status, cursor);
    }

    @Test
    void run_whenMorePendingDetailsRemain_persistsOngoingProgress() {
        var token = new StravaTokenEntity(ATHLETE_ID, "access", "refresh", Instant.EPOCH);
        var status = new ActivitiesSyncTaskStatusEntity(ATHLETE_ID);
        var cursor = cursor(List.of(10L, 11L), 0, true);
        var activity = new StravaActivityDto(10L, Instant.parse("2024-01-02T10:00:00Z"), null, 0.0, null, null, null, null, null, "Ride");

        when(stravaActivitiesService.fetchActivity(token, 10L)).thenReturn(activity);

        step.run(ATHLETE_ID, token, status, cursor, false);

        assertEquals(1, cursor.getPendingIndex());
        verify(lifecycle).persistOngoingProgress(status, cursor);
        verify(lifecycle, never()).completeCursor(status, cursor, ATHLETE_ID);
    }

    @Test
    void run_whenNoPendingIdsAndNotLastPage_onlyPersistsProgress() {
        var token = new StravaTokenEntity(ATHLETE_ID, "access", "refresh", Instant.EPOCH);
        var status = new ActivitiesSyncTaskStatusEntity(ATHLETE_ID);
        var cursor = cursor(List.of(), 0, false);

        step.run(ATHLETE_ID, token, status, cursor, false);

        verify(lifecycle).persistOngoingProgress(status, cursor);
        verify(lifecycle, never()).completeCursor(status, cursor, ATHLETE_ID);
    }

    private StravaActivitiesCursorEntity cursor(List<Long> pendingIds, int pendingIndex, boolean lastPage) {
        var cursor = new StravaActivitiesCursorEntity();
        cursor.setAthleteId(ATHLETE_ID);
        cursor.setPhase(StravaActivitiesCursorPhase.FETCH_DETAILS);
        cursor.setPendingIds(pendingIds);
        cursor.setPendingIndex(pendingIndex);
        cursor.setLastPage(lastPage);
        return cursor;
    }
}
