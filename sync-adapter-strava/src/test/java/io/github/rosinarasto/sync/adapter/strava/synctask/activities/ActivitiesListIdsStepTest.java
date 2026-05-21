package io.github.rosinarasto.sync.adapter.strava.synctask.activities;

import io.github.rosinarasto.sync.adapter.strava.api.StravaDataSink;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaActivitiesCursorEntity;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaTokenEntity;
import io.github.rosinarasto.sync.adapter.strava.model.ActivityIdPage;
import io.github.rosinarasto.sync.adapter.strava.model.StravaActivitiesCursorPhase;
import io.github.rosinarasto.sync.adapter.strava.service.StravaActivitiesService;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ActivitiesListIdsStepTest {

    private static final Long ATHLETE_ID = 123L;
    private static final Instant NOW = Instant.parse("2026-04-06T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    @Mock
    private StravaActivitiesService stravaActivitiesService;

    @Mock
    private StravaDataSink stravaDataSink;

    @Mock
    private ActivitiesSyncLifecycle lifecycle;

    private ActivitiesListIdsStep step;

    @BeforeEach
    void setUp() {
        step = new ActivitiesListIdsStep(stravaActivitiesService, stravaDataSink, lifecycle, CLOCK);
    }

    @Test
    void run_whenLastPageWithPendingIds_transitionsToFetchDetails() {
        var token = new StravaTokenEntity(ATHLETE_ID, "access", "refresh", Instant.EPOCH);
        var status = new ActivitiesSyncTaskStatusEntity(ATHLETE_ID);
        var cursor = cursor(StravaActivitiesCursorPhase.LIST_IDS);

        when(stravaActivitiesService.getActivityIds(token, 1, Duration.ofDays(15), null, false))
                .thenReturn(new ActivityIdPage(List.of(1L, 2L), Instant.parse("2024-01-02T10:00:00Z"), true));
        when(stravaDataSink.findExistingActivityIds(ATHLETE_ID, List.of(1L, 2L))).thenReturn(Set.of());

        step.run(status, cursor, token, null, Duration.ofDays(15), false);

        assertEquals(StravaActivitiesCursorPhase.FETCH_DETAILS, cursor.getPhase());
        assertEquals(List.of(1L, 2L), cursor.getPendingIds());
        assertEquals(0, cursor.getPendingIndex());
        assertTrue(cursor.isLastPage());
        assertEquals(Instant.parse("2024-01-02T10:00:00Z"), cursor.getMaxStartDate());
        verify(lifecycle).markDiscoveryFoundData(status, NOW);
        verify(lifecycle).persistOngoingProgress(status, cursor);
    }

    @Test
    void run_whenMorePagesExist_accumulatesIdsAndStaysInListPhase() {
        var token = new StravaTokenEntity(ATHLETE_ID, "access", "refresh", Instant.EPOCH);
        var status = new ActivitiesSyncTaskStatusEntity(ATHLETE_ID);
        var cursor = cursor(StravaActivitiesCursorPhase.LIST_IDS);
        cursor.setPendingIds(List.of(10L));

        when(stravaActivitiesService.getActivityIds(token, 1, Duration.ofDays(15), null, false))
                .thenReturn(new ActivityIdPage(List.of(1L, 2L, 10L), Instant.parse("2024-01-03T10:00:00Z"), false));
        when(stravaDataSink.findExistingActivityIds(ATHLETE_ID, List.of(1L, 2L, 10L))).thenReturn(Set.of());

        step.run(status, cursor, token, null, Duration.ofDays(15), false);

        assertEquals(StravaActivitiesCursorPhase.LIST_IDS, cursor.getPhase());
        assertEquals(2, cursor.getNextPage());
        assertEquals(List.of(10L, 1L, 2L), cursor.getPendingIds());
        assertFalse(cursor.isLastPage());
        verify(lifecycle).markDiscoveryFoundData(status, NOW);
        verify(lifecycle).persistOngoingProgress(status, cursor);
    }

    @Test
    void run_whenRefresh_filtersOutExistingActivities() {
        var token = new StravaTokenEntity(ATHLETE_ID, "access", "refresh", Instant.EPOCH);
        var status = new ActivitiesSyncTaskStatusEntity(ATHLETE_ID);
        var cursor = cursor(StravaActivitiesCursorPhase.LIST_IDS);

        when(stravaActivitiesService.getActivityIds(token, 1, Duration.ofDays(15), null, false))
                .thenReturn(new ActivityIdPage(List.of(1L, 2L, 3L), Instant.parse("2024-01-03T10:00:00Z"), true));
        when(stravaDataSink.findExistingActivityIds(ATHLETE_ID, List.of(1L, 2L, 3L))).thenReturn(Set.of(2L));

        step.run(status, cursor, token, null, Duration.ofDays(15), false);

        assertEquals(List.of(1L, 3L), cursor.getPendingIds());
        verify(stravaDataSink).findExistingActivityIds(ATHLETE_ID, List.of(1L, 2L, 3L));
    }

    @Test
    void run_whenUpdate_doesNotFilterExistingActivities() {
        var token = new StravaTokenEntity(ATHLETE_ID, "access", "refresh", Instant.EPOCH);
        var status = new ActivitiesSyncTaskStatusEntity(ATHLETE_ID);
        var cursor = cursor(StravaActivitiesCursorPhase.LIST_IDS);

        when(stravaActivitiesService.getActivityIds(token, 1, Duration.ofDays(15), null, true))
                .thenReturn(new ActivityIdPage(List.of(1L, 2L, 3L), Instant.parse("2024-01-03T10:00:00Z"), true));

        step.run(status, cursor, token, null, Duration.ofDays(15), true);

        assertEquals(List.of(1L, 2L, 3L), cursor.getPendingIds());
        verify(stravaDataSink, never()).findExistingActivityIds(ATHLETE_ID, List.of(1L, 2L, 3L));
    }

    @Test
    void run_whenLastPageIsEmpty_completesEmptyDiscovery() {
        var token = new StravaTokenEntity(ATHLETE_ID, "access", "refresh", Instant.EPOCH);
        var status = new ActivitiesSyncTaskStatusEntity(ATHLETE_ID);
        var cursor = cursor(StravaActivitiesCursorPhase.LIST_IDS);

        when(stravaActivitiesService.getActivityIds(token, 1, Duration.ofDays(15), null, false))
                .thenReturn(new ActivityIdPage(List.of(1L, 2L), Instant.parse("2024-01-05T10:00:00Z"), true));
        when(stravaDataSink.findExistingActivityIds(ATHLETE_ID, List.of(1L, 2L))).thenReturn(Set.of(1L, 2L));

        step.run(status, cursor, token, null, Duration.ofDays(15), false);

        assertEquals(Instant.parse("2024-01-05T10:00:00Z"), cursor.getMaxStartDate());
        verify(lifecycle).completeEmptyDiscovery(status, cursor, NOW);
        verify(lifecycle, never()).persistOngoingProgress(status, cursor);
    }

    private StravaActivitiesCursorEntity cursor(StravaActivitiesCursorPhase phase) {
        var cursor = new StravaActivitiesCursorEntity();
        cursor.setAthleteId(ATHLETE_ID);
        cursor.setPhase(phase);
        cursor.setNextPage(1);
        return cursor;
    }
}
