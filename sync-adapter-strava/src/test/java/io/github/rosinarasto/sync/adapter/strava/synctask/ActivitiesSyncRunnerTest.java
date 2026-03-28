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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ActivitiesSyncRunnerTest {

    private static final Long ATHLETE_ID = 123L;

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
        runner = new ActivitiesSyncRunner(stravaActivitiesService, stravaDataSink, statusHandler, cursorService);
    }

    @Test
    void runOneStep_whenListingIds_fetchesOnePage_andTransitionsCursorToFetchDetails() {
        var token = new StravaTokenEntity(ATHLETE_ID, "access", "refresh", Instant.EPOCH);
        var status = new ActivitiesSyncTaskStatusEntity(ATHLETE_ID);
        var cursor = new StravaActivitiesCursorEntity();
        cursor.setAthleteId(ATHLETE_ID);
        cursor.setPhase(StravaActivitiesCursorPhase.LIST_IDS);
        cursor.setNextPage(1);

        when(stravaActivitiesService.getActivityIds(token, 1, Duration.ofDays(15), null, false))
                .thenReturn(new ActivityIdPage(List.of(1L, 2L), true));

        runner.runOneStep(ATHLETE_ID, token, status, cursor, null, Duration.ofDays(15), false);

        assertEquals(StravaActivitiesCursorPhase.FETCH_DETAILS, cursor.getPhase());
        assertEquals(List.of(1L, 2L), cursor.getPendingIds());
        assertEquals(0, cursor.getPendingIndex());
        assertTrue(cursor.isLastPage());
        verify(cursorService).save(cursor);
        verify(stravaDataSink).findExistingActivityIds(ATHLETE_ID, List.of(1L, 2L));
    }

    @Test
    void runOneStep_whenListingIdsDuringRefresh_filtersOutExistingActivities() {
        var token = new StravaTokenEntity(ATHLETE_ID, "access", "refresh", Instant.EPOCH);
        var status = new ActivitiesSyncTaskStatusEntity(ATHLETE_ID);
        var cursor = new StravaActivitiesCursorEntity();
        cursor.setAthleteId(ATHLETE_ID);
        cursor.setPhase(StravaActivitiesCursorPhase.LIST_IDS);
        cursor.setNextPage(1);

        when(stravaActivitiesService.getActivityIds(token, 1, Duration.ofDays(15), null, false))
                .thenReturn(new ActivityIdPage(List.of(1L, 2L, 3L), true));
        when(stravaDataSink.findExistingActivityIds(ATHLETE_ID, List.of(1L, 2L, 3L)))
                .thenReturn(Set.of(2L));

        runner.runOneStep(ATHLETE_ID, token, status, cursor, null, Duration.ofDays(15), false);

        assertEquals(List.of(1L, 3L), cursor.getPendingIds());
        verify(cursorService).save(cursor);
    }

    @Test
    void runOneStep_whenListingIdsDuringRefresh_deduplicatesIdsBeforeFiltering() {
        var token = new StravaTokenEntity(ATHLETE_ID, "access", "refresh", Instant.EPOCH);
        var status = new ActivitiesSyncTaskStatusEntity(ATHLETE_ID);
        var cursor = new StravaActivitiesCursorEntity();
        cursor.setAthleteId(ATHLETE_ID);
        cursor.setPhase(StravaActivitiesCursorPhase.LIST_IDS);
        cursor.setNextPage(1);

        when(stravaActivitiesService.getActivityIds(token, 1, Duration.ofDays(15), null, false))
                .thenReturn(new ActivityIdPage(List.of(1L, 2L, 1L, 3L, 2L), true));
        when(stravaDataSink.findExistingActivityIds(ATHLETE_ID, List.of(1L, 2L, 3L)))
                .thenReturn(Set.of(2L));

        runner.runOneStep(ATHLETE_ID, token, status, cursor, null, Duration.ofDays(15), false);

        assertEquals(List.of(1L, 3L), cursor.getPendingIds());
        verify(stravaDataSink).findExistingActivityIds(ATHLETE_ID, List.of(1L, 2L, 3L));
        verify(cursorService).save(cursor);
    }

    @Test
    void runOneStep_whenListingIdsDuringUpdate_doesNotFilterExistingActivities() {
        var token = new StravaTokenEntity(ATHLETE_ID, "access", "refresh", Instant.EPOCH);
        var status = new ActivitiesSyncTaskStatusEntity(ATHLETE_ID);
        var cursor = new StravaActivitiesCursorEntity();
        cursor.setAthleteId(ATHLETE_ID);
        cursor.setPhase(StravaActivitiesCursorPhase.LIST_IDS);
        cursor.setNextPage(1);

        when(stravaActivitiesService.getActivityIds(token, 1, Duration.ofDays(15), null, true))
                .thenReturn(new ActivityIdPage(List.of(1L, 2L, 3L), true));

        runner.runOneStep(ATHLETE_ID, token, status, cursor, null, Duration.ofDays(15), true);

        assertEquals(List.of(1L, 2L, 3L), cursor.getPendingIds());
        verify(stravaDataSink, never()).findExistingActivityIds(anyLong(), any());
        verify(cursorService).save(cursor);
    }

    @Test
    void runOneStep_whenFetchingDetails_fetchesOneActivity_persists_andFinishesWhenLastPage() {
        var token = new StravaTokenEntity(ATHLETE_ID, "access", "refresh", Instant.EPOCH);
        var status = new ActivitiesSyncTaskStatusEntity(ATHLETE_ID);
        var cursor = new StravaActivitiesCursorEntity();
        cursor.setAthleteId(ATHLETE_ID);
        cursor.setPhase(StravaActivitiesCursorPhase.FETCH_DETAILS);
        cursor.setPendingIds(List.of(10L));
        cursor.setPendingIndex(0);
        cursor.setLastPage(true);

        var activity = new StravaActivityDto(10L, Instant.parse("2024-01-02T10:00:00Z"), null, 0.0, null, null, null, null, null, "Ride");
        when(stravaActivitiesService.fetchActivity(token, 10L)).thenReturn(activity);

        runner.runOneStep(ATHLETE_ID, token, status, cursor, null, Duration.ofDays(15), true);

        verify(stravaDataSink).persistActivity(ATHLETE_ID, activity, true);
        assertEquals(1, cursor.getPendingIndex());
        assertEquals(Instant.parse("2024-01-02T10:00:00Z"), cursor.getMaxStartDate());

        // completed -> status saved + cursor deleted
        assertEquals(cursor.getMaxStartDate(), status.getFetchedUntil());
        verify(statusHandler).save(status);
        verify(cursorService).delete(ATHLETE_ID);
    }

    @Test
    void runOneStep_whenNoPendingIds_andNotLastPage_switchesBackToListIdsAndIncrementsPage() {
        var token = new StravaTokenEntity(ATHLETE_ID, "access", "refresh", Instant.EPOCH);
        var status = new ActivitiesSyncTaskStatusEntity(ATHLETE_ID);
        var cursor = new StravaActivitiesCursorEntity();
        cursor.setAthleteId(ATHLETE_ID);
        cursor.setPhase(StravaActivitiesCursorPhase.FETCH_DETAILS);
        cursor.setPendingIds(List.of());
        cursor.setPendingIndex(0);
        cursor.setLastPage(false);
        cursor.setNextPage(1);

        runner.runOneStep(ATHLETE_ID, token, status, cursor, null, Duration.ofDays(15), false);

        assertEquals(StravaActivitiesCursorPhase.LIST_IDS, cursor.getPhase());
        assertEquals(2, cursor.getNextPage());
        verify(cursorService).save(cursor);
        verifyNoInteractions(statusHandler);
        verifyNoInteractions(stravaDataSink);
    }
}
