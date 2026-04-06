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

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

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
        runner = new ActivitiesSyncRunner(stravaActivitiesService, stravaDataSink, statusHandler, cursorService, CLOCK);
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
                .thenReturn(new ActivityIdPage(List.of(1L, 2L), Instant.parse("2024-01-02T10:00:00Z"), true));

        runner.runOneStep(ATHLETE_ID, token, status, cursor, null, Duration.ofDays(15), false);

        assertEquals(StravaActivitiesCursorPhase.FETCH_DETAILS, cursor.getPhase());
        assertEquals(List.of(1L, 2L), cursor.getPendingIds());
        assertEquals(0, cursor.getPendingIndex());
        assertTrue(cursor.isLastPage());
        assertEquals(Instant.parse("2024-01-02T10:00:00Z"), cursor.getMaxStartDate());
        assertEquals(NOW, status.getLastDiscoveryAt());
        assertEquals(0, status.getConsecutiveEmptyDiscoveries());
        verify(statusHandler).save(status);
        verify(cursorService).save(cursor);
        verify(stravaDataSink).findExistingActivityIds(ATHLETE_ID, List.of(1L, 2L));
    }

    @Test
    void runOneStep_whenListingIdsAndMorePagesExist_accumulatesIdsAndStaysInListPhase() {
        var token = new StravaTokenEntity(ATHLETE_ID, "access", "refresh", Instant.EPOCH);
        var status = new ActivitiesSyncTaskStatusEntity(ATHLETE_ID);
        var cursor = new StravaActivitiesCursorEntity();
        cursor.setAthleteId(ATHLETE_ID);
        cursor.setPhase(StravaActivitiesCursorPhase.LIST_IDS);
        cursor.setNextPage(1);
        cursor.setPendingIds(List.of(10L));

        when(stravaActivitiesService.getActivityIds(token, 1, Duration.ofDays(15), null, false))
                .thenReturn(new ActivityIdPage(List.of(1L, 2L, 10L), Instant.parse("2024-01-03T10:00:00Z"), false));
        when(stravaDataSink.findExistingActivityIds(ATHLETE_ID, List.of(1L, 2L, 10L)))
                .thenReturn(Set.of());

        runner.runOneStep(ATHLETE_ID, token, status, cursor, null, Duration.ofDays(15), false);

        assertEquals(StravaActivitiesCursorPhase.LIST_IDS, cursor.getPhase());
        assertEquals(2, cursor.getNextPage());
        assertEquals(List.of(10L, 1L, 2L), cursor.getPendingIds());
        assertEquals(0, cursor.getPendingIndex());
        assertFalse(cursor.isLastPage());
        assertEquals(NOW, status.getLastDiscoveryAt());
        assertEquals(0, status.getConsecutiveEmptyDiscoveries());
        verify(statusHandler).save(status);
        verify(cursorService).save(cursor);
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
                .thenReturn(new ActivityIdPage(List.of(1L, 2L, 3L), Instant.parse("2024-01-03T10:00:00Z"), true));
        when(stravaDataSink.findExistingActivityIds(ATHLETE_ID, List.of(1L, 2L, 3L)))
                .thenReturn(Set.of(2L));

        runner.runOneStep(ATHLETE_ID, token, status, cursor, null, Duration.ofDays(15), false);

        assertEquals(List.of(1L, 3L), cursor.getPendingIds());
        assertEquals(NOW, status.getLastDiscoveryAt());
        assertEquals(0, status.getConsecutiveEmptyDiscoveries());
        verify(statusHandler).save(status);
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
                .thenReturn(new ActivityIdPage(List.of(1L, 2L, 1L, 3L, 2L), Instant.parse("2024-01-03T10:00:00Z"), true));
        when(stravaDataSink.findExistingActivityIds(ATHLETE_ID, List.of(1L, 2L, 3L)))
                .thenReturn(Set.of(2L));

        runner.runOneStep(ATHLETE_ID, token, status, cursor, null, Duration.ofDays(15), false);

        assertEquals(List.of(1L, 3L), cursor.getPendingIds());
        verify(stravaDataSink).findExistingActivityIds(ATHLETE_ID, List.of(1L, 2L, 3L));
        verify(statusHandler).save(status);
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
                .thenReturn(new ActivityIdPage(List.of(1L, 2L, 3L), Instant.parse("2024-01-03T10:00:00Z"), true));

        runner.runOneStep(ATHLETE_ID, token, status, cursor, null, Duration.ofDays(15), true);

        assertEquals(List.of(1L, 2L, 3L), cursor.getPendingIds());
        assertEquals(NOW, status.getLastDiscoveryAt());
        assertEquals(0, status.getConsecutiveEmptyDiscoveries());
        verify(stravaDataSink, never()).findExistingActivityIds(anyLong(), any());
        verify(statusHandler).save(status);
        verify(cursorService).save(cursor);
    }

    @Test
    void runOneStep_whenLastIdsPageContainsOnlyExistingActivities_advancesFetchedUntil_andDeletesCursor() {
        var token = new StravaTokenEntity(ATHLETE_ID, "access", "refresh", Instant.EPOCH);
        var status = new ActivitiesSyncTaskStatusEntity(ATHLETE_ID);
        var cursor = new StravaActivitiesCursorEntity();
        cursor.setAthleteId(ATHLETE_ID);
        cursor.setPhase(StravaActivitiesCursorPhase.LIST_IDS);
        cursor.setNextPage(1);

        Instant newestSeen = Instant.parse("2024-01-05T10:00:00Z");
        when(stravaActivitiesService.getActivityIds(token, 1, Duration.ofDays(15), null, false))
                .thenReturn(new ActivityIdPage(List.of(1L, 2L), newestSeen, true));
        when(stravaDataSink.findExistingActivityIds(ATHLETE_ID, List.of(1L, 2L)))
                .thenReturn(Set.of(1L, 2L));

        runner.runOneStep(ATHLETE_ID, token, status, cursor, null, Duration.ofDays(15), false);

        assertEquals(newestSeen, status.getFetchedUntil());
        assertEquals(newestSeen, cursor.getMaxStartDate());
        assertEquals(NOW, status.getLastDiscoveryAt());
        assertEquals(1, status.getConsecutiveEmptyDiscoveries());
        assertEquals(NOW.plus(Duration.ofHours(6)), status.getNextBlockedUntilHint());
        verify(statusHandler).save(status);
        verify(cursorService).delete(ATHLETE_ID);
        verify(cursorService, never()).save(cursor);
        verify(stravaDataSink, never()).persistActivity(anyLong(), any(), anyBoolean());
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
    void runOneStep_whenEmptyDiscoveryRepeats_increasesCooldownBackoff() {
        var token = new StravaTokenEntity(ATHLETE_ID, "access", "refresh", Instant.EPOCH);
        var status = new ActivitiesSyncTaskStatusEntity(ATHLETE_ID);
        status.setConsecutiveEmptyDiscoveries(1);
        var cursor = new StravaActivitiesCursorEntity();
        cursor.setAthleteId(ATHLETE_ID);
        cursor.setPhase(StravaActivitiesCursorPhase.LIST_IDS);
        cursor.setNextPage(1);

        Instant newestSeen = Instant.parse("2024-01-05T10:00:00Z");
        when(stravaActivitiesService.getActivityIds(token, 1, Duration.ofDays(15), null, false))
                .thenReturn(new ActivityIdPage(List.of(1L, 2L), newestSeen, true));
        when(stravaDataSink.findExistingActivityIds(ATHLETE_ID, List.of(1L, 2L)))
                .thenReturn(Set.of(1L, 2L));

        runner.runOneStep(ATHLETE_ID, token, status, cursor, null, Duration.ofDays(15), false);

        assertEquals(2, status.getConsecutiveEmptyDiscoveries());
        assertEquals(NOW.plus(Duration.ofHours(24)), status.getNextBlockedUntilHint());
        verify(statusHandler).save(status);
        verify(cursorService).delete(ATHLETE_ID);
    }

    @Test
    void runOneStep_whenNoPendingIdsDuringFetchAndNotLastPage_doesNothing() {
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

        assertEquals(StravaActivitiesCursorPhase.FETCH_DETAILS, cursor.getPhase());
        assertEquals(1, cursor.getNextPage());
        verify(cursorService).save(cursor);
        verifyNoInteractions(statusHandler);
        verifyNoInteractions(stravaDataSink);
    }

    @Test
    void runOneStep_whenSnapshotListingFinishes_thenFetchesAccumulatedIdsOneByOne() {
        var token = new StravaTokenEntity(ATHLETE_ID, "access", "refresh", Instant.EPOCH);
        var status = new ActivitiesSyncTaskStatusEntity(ATHLETE_ID);
        var cursor = new StravaActivitiesCursorEntity();
        cursor.setAthleteId(ATHLETE_ID);
        cursor.setPhase(StravaActivitiesCursorPhase.LIST_IDS);
        cursor.setPendingIds(List.of(10L));
        cursor.setPendingIndex(0);
        cursor.setLastPage(false);
        cursor.setNextPage(2);

        var newer = new StravaActivityDto(10L, Instant.parse("2024-01-10T10:00:00Z"), null, 0.0, null, null, null, null, null, "Ride");
        var older = new StravaActivityDto(11L, Instant.parse("2024-01-08T12:00:00Z"), null, 0.0, null, null, null, null, null, "Ride");
        when(stravaActivitiesService.getActivityIds(
                token,
                2,
                Duration.ofDays(8),
                Instant.parse("2024-01-01T00:00:00Z"),
                false
        )).thenReturn(new ActivityIdPage(List.of(11L), Instant.parse("2024-01-10T10:00:00Z"), true));
        when(stravaDataSink.findExistingActivityIds(ATHLETE_ID, List.of(11L))).thenReturn(Set.of());
        when(stravaActivitiesService.fetchActivity(token, 10L)).thenReturn(newer);
        when(stravaActivitiesService.fetchActivity(token, 11L)).thenReturn(older);

        runner.runOneStep(ATHLETE_ID, token, status, cursor, Instant.parse("2024-01-01T00:00:00Z"), Duration.ofDays(8), false);
        runner.runOneStep(ATHLETE_ID, token, status, cursor, Instant.parse("2024-01-01T00:00:00Z"), Duration.ofDays(8), false);
        runner.runOneStep(ATHLETE_ID, token, status, cursor, Instant.parse("2024-01-01T00:00:00Z"), Duration.ofDays(8), false);

        assertEquals(Instant.parse("2024-01-10T10:00:00Z"), cursor.getMaxStartDate());
        assertEquals(StravaActivitiesCursorPhase.FETCH_DETAILS, cursor.getPhase());
        assertEquals(List.of(10L, 11L), cursor.getPendingIds());
        assertEquals(2, cursor.getPendingIndex());
        verify(stravaActivitiesService).getActivityIds(
                token,
                2,
                Duration.ofDays(8),
                Instant.parse("2024-01-01T00:00:00Z"),
                false
        );
        verify(statusHandler, atLeastOnce()).save(status);
        verify(cursorService).delete(ATHLETE_ID);
    }
}
