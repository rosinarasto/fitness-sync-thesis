package io.github.rosinarasto.sync.adapter.strava.synctask;

import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaActivitiesCursorEntity;
import io.github.rosinarasto.sync.adapter.strava.model.StravaActivitiesCursorPhase;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaTokenEntity;
import io.github.rosinarasto.sync.adapter.strava.jpa.repository.StravaTokenRepository;
import io.github.rosinarasto.sync.adapter.strava.service.StravaActivitiesCursorService;
import io.github.rosinarasto.sync.adapter.strava.service.TokenManagementService;
import io.github.rosinarasto.sync.core.config.settings.ActivitiesSyncSettings;
import io.github.rosinarasto.sync.core.execution.statushandler.ActivitiesSyncTaskStatusHandler;
import io.github.rosinarasto.sync.core.jpa.entity.ActivitiesSyncTaskStatusEntity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ActivitiesSyncTaskTest {

    private static final ActivitiesSyncSettings DEFAULT_ACTIVITIES_SYNC_SETTINGS = new ActivitiesSyncSettings(Duration.ofDays(7), false);
    private static final Long DEFAULT_ATHLETE_ID = 123L;

    @Mock
    private TokenManagementService tokenManagementService;

    @Mock
    private ActivitiesSyncTaskStatusHandler statusHandler;

    @Mock
    private StravaTokenRepository tokenRepository;

    @Mock
    private StravaActivitiesCursorService cursorService;

    @Mock
    private ActivitiesSyncRunner runner;

    private ActivitiesSyncTask activitiesSyncTask;

    @BeforeEach
    void setUp() {
        activitiesSyncTask = new ActivitiesSyncTask(
                tokenManagementService,
                DEFAULT_ACTIVITIES_SYNC_SETTINGS,
                statusHandler,
                tokenRepository,
                cursorService,
                runner
        );
    }

    @Test
    void execute_usesOverridesWhenSet_andStoresLatestFetchedUntil() {
        var token = createStravaTokenEntity();
        var status =  createActivitiesSyncTaskStatusEntity(Duration.ofDays(7), true);
        var cursor = createStravaActivitiesCursorEntity(7, true);

        when(tokenRepository.findById(DEFAULT_ATHLETE_ID)).thenReturn(Optional.of(token));
        when(statusHandler.getByAthleteIdOrThrow(DEFAULT_ATHLETE_ID)).thenReturn(status);
        when(cursorService.getOrCreate(DEFAULT_ATHLETE_ID, 7, true)).thenReturn(cursor);

        activitiesSyncTask.execute(DEFAULT_ATHLETE_ID);

        verify(runner).runOneStep(DEFAULT_ATHLETE_ID, token, status, cursor, status.getFetchedUntil(), Duration.ofDays(7), true);
    }

    @Test
    void execute_setsFetchedUntilNullWhenNoActivities() {
        var token = createStravaTokenEntity();
        var status = createActivitiesSyncTaskStatusEntity(null, false);
        var cursor = createStravaActivitiesCursorEntity(7, false);

        when(tokenRepository.findById(DEFAULT_ATHLETE_ID)).thenReturn(Optional.of(token));
        when(statusHandler.getByAthleteIdOrThrow(DEFAULT_ATHLETE_ID)).thenReturn(status);
        when(cursorService.getOrCreate(DEFAULT_ATHLETE_ID, 7, false)).thenReturn(cursor);

        activitiesSyncTask.execute(DEFAULT_ATHLETE_ID);

        verify(runner).runOneStep(DEFAULT_ATHLETE_ID, token, status, cursor, status.getFetchedUntil(), Duration.ofDays(7), false);
    }

    private StravaTokenEntity createStravaTokenEntity() {
        return new StravaTokenEntity(ActivitiesSyncTaskTest.DEFAULT_ATHLETE_ID, "access", "refresh", Instant.EPOCH);
    }

    private ActivitiesSyncTaskStatusEntity createActivitiesSyncTaskStatusEntity(Duration lookBackWindow, boolean isUpdate) {
        var status = new ActivitiesSyncTaskStatusEntity(ActivitiesSyncTaskTest.DEFAULT_ATHLETE_ID);
        status.setOverrideLookBackWindow(lookBackWindow);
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
