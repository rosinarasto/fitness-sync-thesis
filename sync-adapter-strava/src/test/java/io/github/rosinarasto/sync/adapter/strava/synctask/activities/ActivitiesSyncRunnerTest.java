package io.github.rosinarasto.sync.adapter.strava.synctask.activities;

import io.github.rosinarasto.sync.adapter.strava.api.StravaDataSink;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaActivitiesCursorEntity;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaTokenEntity;
import io.github.rosinarasto.sync.adapter.strava.model.ActivityIdPage;
import io.github.rosinarasto.sync.adapter.strava.model.StravaActivitiesCursorPhase;
import io.github.rosinarasto.sync.adapter.strava.model.dto.StravaActivityDto;
import io.github.rosinarasto.sync.adapter.strava.service.StravaActivitiesCursorService;
import io.github.rosinarasto.sync.adapter.strava.service.StravaActivitiesService;
import io.github.rosinarasto.sync.core.execution.statushandler.ActivitiesSyncTaskStatusHandler;
import io.github.rosinarasto.sync.core.jpa.entity.ActivitiesSyncTaskStatusEntity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ActivitiesSyncRunnerTest {

    private static final Long ATHLETE_ID = 123L;
    private static final Instant NOW = Instant.parse("2026-04-06T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    @Mock
    private StravaActivitiesService stravaActivitiesService;

    @Mock
    private StravaDataSink stravaDataSink;

    @Mock
    private ActivitiesSyncTaskStatusHandler statusHandler;

    @Mock
    private StravaActivitiesCursorService cursorService;

    private ActivitiesSyncRunner runner;

    @BeforeEach
    void setUp() {
        ActivitiesSyncLifecycle lifecycle = new ActivitiesSyncLifecycle(statusHandler, cursorService);
        ActivitiesListIdsStep listIdsStep = new ActivitiesListIdsStep(stravaActivitiesService, stravaDataSink, lifecycle, CLOCK);
        ActivitiesFetchDetailsStep fetchDetailsStep = new ActivitiesFetchDetailsStep(stravaActivitiesService, stravaDataSink, lifecycle);
        runner = new ActivitiesSyncRunner(listIdsStep, fetchDetailsStep);
    }

    @Test
    void runOneStep_whenListPhase_executesListFlow() {
        var token = new StravaTokenEntity(ATHLETE_ID, "access", "refresh", Instant.EPOCH);
        var status = new ActivitiesSyncTaskStatusEntity(ATHLETE_ID);
        var cursor = new StravaActivitiesCursorEntity();
        cursor.setAthleteId(ATHLETE_ID);
        cursor.setPhase(StravaActivitiesCursorPhase.LIST_IDS);
        cursor.setNextPage(1);

        when(stravaActivitiesService.getActivityIds(token, 1, Duration.ofDays(15), null, false))
                .thenReturn(new ActivityIdPage(List.of(1L, 2L), Instant.parse("2024-01-02T10:00:00Z"), true));
        when(stravaDataSink.findExistingActivityIds(ATHLETE_ID, List.of(1L, 2L))).thenReturn(Set.of());

        runner.runOneStep(ATHLETE_ID, token, status, cursor, null, Duration.ofDays(15), false);

        assertEquals(StravaActivitiesCursorPhase.FETCH_DETAILS, cursor.getPhase());
        assertEquals(List.of(1L, 2L), cursor.getPendingIds());
        assertEquals(0, cursor.getPendingIndex());
        assertEquals(2, status.getPriorityBoost());
        assertTrue(cursor.isLastPage());
        assertEquals(Instant.parse("2024-01-02T10:00:00Z"), cursor.getMaxStartDate());
        verify(statusHandler).save(status);
        verify(cursorService).save(cursor);
    }

    @Test
    void runOneStep_whenFetchPhase_executesFetchFlow() {
        var token = new StravaTokenEntity(ATHLETE_ID, "access", "refresh", Instant.EPOCH);
        var status = new ActivitiesSyncTaskStatusEntity(ATHLETE_ID);
        status.setOverrideIsUpdate(true);
        status.setOverrideLookBackWindow(Duration.ofDays(7));
        status.setPriorityBoost(2);
        var cursor = new StravaActivitiesCursorEntity();
        cursor.setAthleteId(ATHLETE_ID);
        cursor.setPhase(StravaActivitiesCursorPhase.FETCH_DETAILS);
        cursor.setPendingIds(List.of(10L));
        cursor.setPendingIndex(0);
        cursor.setLastPage(true);

        var activity = new StravaActivityDto(10L, Instant.parse("2024-01-02T10:00:00Z"), null, 0.0, null, null, null, null, null, "Ride");
        when(stravaActivitiesService.fetchActivity(token, 10L)).thenReturn(activity);

        runner.runOneStep(ATHLETE_ID, token, status, cursor, null, Duration.ofDays(15), true);

        assertEquals(1, cursor.getPendingIndex());
        assertEquals(Instant.parse("2024-01-02T10:00:00Z"), cursor.getMaxStartDate());
        assertEquals(cursor.getMaxStartDate(), status.getFetchedUntil());
        assertEquals(1, status.getPriorityBoost());
        assertEquals(Boolean.TRUE, status.getOverrideIsUpdate());
        assertEquals(Duration.ofDays(7), status.getOverrideLookBackWindow());
        assertTrue(status.isSyncFlowCompleted());
        verify(stravaDataSink).persistActivity(ATHLETE_ID, activity, true);
        verify(statusHandler).save(status);
        verify(cursorService).delete(ATHLETE_ID);
    }

    @Test
    void runOneStep_whenFetchPhaseHasMorePending_decrementsPriorityBoost() {
        var token = new StravaTokenEntity(ATHLETE_ID, "access", "refresh", Instant.EPOCH);
        var status = new ActivitiesSyncTaskStatusEntity(ATHLETE_ID);
        status.setPriorityBoost(3);
        var cursor = new StravaActivitiesCursorEntity();
        cursor.setAthleteId(ATHLETE_ID);
        cursor.setPhase(StravaActivitiesCursorPhase.FETCH_DETAILS);
        cursor.setPendingIds(List.of(10L, 11L));
        cursor.setPendingIndex(0);
        cursor.setLastPage(true);

        var activity = new StravaActivityDto(10L, Instant.parse("2024-01-02T10:00:00Z"), null, 0.0, null, null, null, null, null, "Ride");
        when(stravaActivitiesService.fetchActivity(token, 10L)).thenReturn(activity);

        runner.runOneStep(ATHLETE_ID, token, status, cursor, null, Duration.ofDays(15), true);

        assertEquals(1, cursor.getPendingIndex());
        assertEquals(2, status.getPriorityBoost());
        verify(stravaDataSink).persistActivity(ATHLETE_ID, activity, true);
        verify(cursorService).save(cursor);
    }
}
