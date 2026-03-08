package io.github.rosinarasto.sync.adapter.strava.synctask;

import io.github.rosinarasto.sync.adapter.strava.api.StravaDataSink;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaTokenEntity;
import io.github.rosinarasto.sync.adapter.strava.jpa.repository.StravaTokenRepository;
import io.github.rosinarasto.sync.adapter.strava.model.dto.StravaActivityDto;
import io.github.rosinarasto.sync.adapter.strava.service.StravaActivitiesService;
import io.github.rosinarasto.sync.adapter.strava.service.TokenManagementService;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaActivitiesCursorEntity;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaActivitiesCursorPhase;
import io.github.rosinarasto.sync.adapter.strava.service.StravaActivitiesCursorService;
import io.github.rosinarasto.sync.adapter.strava.service.ActivityIdPage;
import io.github.rosinarasto.sync.core.config.settings.ActivitiesSyncSettings;
import io.github.rosinarasto.sync.core.execution.statushandler.ActivitiesSyncTaskStatusHandler;
import io.github.rosinarasto.sync.core.jpa.entity.ActivitiesSyncTaskStatusEntity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ActivitiesSyncTaskTest {

    private static final ActivitiesSyncSettings DEFAULT_ACTIVITIES_SYNC_SETTINGS = new ActivitiesSyncSettings(15, false);
    private static final Long DEFAULT_ATHLETE_ID = 123L;
    private static final StravaActivityDto DEFAULT_ACTIVITY_DTO = new StravaActivityDto(1L, Instant.parse("2024-01-02T10:00:00Z"), null, 0.0, null, null, null, null, null, "Ride");


    @Mock
    private TokenManagementService tokenManagementService;

    @Mock
    private StravaActivitiesService stravaActivitiesService;

    @Mock
    private StravaDataSink stravaDataSink;

    @Mock
    private ActivitiesSyncTaskStatusHandler statusHandler;

    @Mock
    private StravaTokenRepository tokenRepository;

    @Mock
    private StravaActivitiesCursorService cursorService;

    private ActivitiesSyncTask activitiesSyncTask;

    @BeforeEach
    void setUp() {
        activitiesSyncTask = new ActivitiesSyncTask(
                tokenManagementService,
                stravaActivitiesService,
                stravaDataSink,
                DEFAULT_ACTIVITIES_SYNC_SETTINGS,
                statusHandler,
                tokenRepository,
                cursorService
        );
    }

    @Test
    void execute_usesOverridesWhenSet_andStoresLatestFetchedUntil() {
        var token = createStravaTokenEntity();
        var status =  createActivitiesSyncTaskStatusEntity(7, true);
        var cursor = createStravaActivitiesCursorEntity(7, true);

        when(tokenRepository.findById(DEFAULT_ATHLETE_ID)).thenReturn(Optional.of(token));
        when(statusHandler.getByAthleteIdOrThrow(DEFAULT_ATHLETE_ID)).thenReturn(status);
        when(cursorService.getOrCreate(DEFAULT_ATHLETE_ID, 7, true)).thenReturn(cursor);
        when(stravaActivitiesService.getActivityIds(token, 1, 7, null, true)).thenReturn(new ActivityIdPage(List.of(1L), true));
        when(stravaActivitiesService.fetchActivity(token, 1L)).thenReturn(DEFAULT_ACTIVITY_DTO);
        when(stravaDataSink.persistActivity(DEFAULT_ATHLETE_ID, DEFAULT_ACTIVITY_DTO, true)).thenReturn(1L);

        // 1st tick: fetch IDs page
        activitiesSyncTask.execute(DEFAULT_ATHLETE_ID);
        assertEquals(StravaActivitiesCursorPhase.FETCH_DETAILS, cursor.getPhase());
        assertEquals(List.of(1L), cursor.getPendingIds());

        verify(cursorService).save(cursor);

        // 2nd tick: fetch one detail and finish
        activitiesSyncTask.execute(DEFAULT_ATHLETE_ID);

        verify(tokenManagementService, times(2)).ensureValidToken(token);

        verify(stravaDataSink).persistActivity(DEFAULT_ATHLETE_ID, DEFAULT_ACTIVITY_DTO, true);

        assertEquals(Instant.parse("2024-01-02T10:00:00Z"), status.getFetchedUntil());
        verify(statusHandler).save(status);

        verify(cursorService).delete(DEFAULT_ATHLETE_ID);
    }

    @Test
    void execute_setsFetchedUntilNullWhenNoActivities() {
        var token = createStravaTokenEntity();
        var status = createActivitiesSyncTaskStatusEntity(15, false);
        var cursor = createStravaActivitiesCursorEntity(15, false);

        when(tokenRepository.findById(DEFAULT_ATHLETE_ID)).thenReturn(Optional.of(token));
        when(statusHandler.getByAthleteIdOrThrow(DEFAULT_ATHLETE_ID)).thenReturn(status);
        when(cursorService.getOrCreate(DEFAULT_ATHLETE_ID, 15, false)).thenReturn(cursor);
        when(stravaActivitiesService.getActivityIds(token, 1, 15, null, false)).thenReturn(new ActivityIdPage(List.of(), true));

        // 1st tick: fetch empty IDs page
        activitiesSyncTask.execute(DEFAULT_ATHLETE_ID);
        verify(cursorService).save(cursor);
        // 2nd tick: no details, finish
        activitiesSyncTask.execute(DEFAULT_ATHLETE_ID);

        assertNull(status.getFetchedUntil());
        verify(statusHandler).save(status);

        verify(cursorService).delete(DEFAULT_ATHLETE_ID);
    }

    private StravaTokenEntity createStravaTokenEntity() {
        return new StravaTokenEntity(ActivitiesSyncTaskTest.DEFAULT_ATHLETE_ID, "access", "refresh", Instant.EPOCH);
    }

    private ActivitiesSyncTaskStatusEntity createActivitiesSyncTaskStatusEntity(int days, boolean isUpdate) {
        var status = new ActivitiesSyncTaskStatusEntity(ActivitiesSyncTaskTest.DEFAULT_ATHLETE_ID);
        status.setOverrideDays(days);
        status.setOverrideIsUpdate(isUpdate);
        return status;
    }

    private StravaActivitiesCursorEntity createStravaActivitiesCursorEntity(int days, boolean isUpdate) {
        var cursor = new StravaActivitiesCursorEntity();
        cursor.setAthleteId(ActivitiesSyncTaskTest.DEFAULT_ATHLETE_ID);
        cursor.setDays(days);
        cursor.setUpdate(isUpdate);
        cursor.setPhase(StravaActivitiesCursorPhase.LIST_IDS);
        cursor.setNextPage(1);
        cursor.setPendingIds(List.of());
        cursor.setPendingIndex(0);
        cursor.setLastPage(false);
        cursor.setCreatedAt(Instant.EPOCH);
        cursor.setUpdatedAt(Instant.EPOCH);
        return cursor;
    }
}
