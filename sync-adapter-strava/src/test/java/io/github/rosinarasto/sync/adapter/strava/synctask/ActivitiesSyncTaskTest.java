package io.github.rosinarasto.sync.adapter.strava.synctask;

import io.github.rosinarasto.sync.adapter.strava.api.StravaDataSink;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaTokenEntity;
import io.github.rosinarasto.sync.adapter.strava.jpa.repository.StravaTokenRepository;
import io.github.rosinarasto.sync.adapter.strava.model.dto.StravaActivityDto;
import io.github.rosinarasto.sync.adapter.strava.service.StravaActivitiesService;
import io.github.rosinarasto.sync.adapter.strava.service.TokenManagementService;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaActivitiesCursorEntity;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaActivitiesCursorPhase;
import io.github.rosinarasto.sync.adapter.strava.jpa.repository.StravaActivitiesCursorRepository;
import io.github.rosinarasto.sync.adapter.strava.service.StravaActivitiesCursorService;
import io.github.rosinarasto.sync.adapter.strava.service.ActivityIdPage;
import io.github.rosinarasto.sync.core.config.settings.ActivitiesSyncSettings;
import io.github.rosinarasto.sync.core.execution.statushandler.ActivitiesSyncTaskStatusHandler;
import io.github.rosinarasto.sync.core.jpa.entity.ActivitiesSyncTaskStatusEntity;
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

    @Mock
    TokenManagementService tokenManagementService;

    @Mock
    StravaActivitiesService stravaActivitiesService;

    @Mock
    StravaDataSink stravaDataSink;

    @Mock
    ActivitiesSyncTaskStatusHandler statusHandler;

    @Mock
    StravaTokenRepository tokenRepository;

    @Mock
    StravaActivitiesCursorRepository cursorRepository;

    @Test
    void execute_usesOverridesWhenSet_andStoresLatestFetchedUntil() {
        var token = new StravaTokenEntity(123L, "access", "refresh", Instant.EPOCH);
        when(tokenRepository.findById(123L)).thenReturn(Optional.of(token));

        var status = new ActivitiesSyncTaskStatusEntity(123L);
        status.setOverrideDays(7);
        status.setOverrideIsUpdate(true);
        when(statusHandler.getByAthleteIdOrThrow(123L)).thenReturn(status);

        var cursor = new StravaActivitiesCursorEntity();
        cursor.setAthleteId(123L);
        cursor.setDays(7);
        cursor.setUpdate(true);
        cursor.setPhase(StravaActivitiesCursorPhase.LIST_IDS);
        cursor.setNextPage(1);
        cursor.setPendingIds(List.of());
        cursor.setPendingIndex(0);
        cursor.setLastPage(false);
        cursor.setCreatedAt(Instant.EPOCH);
        cursor.setUpdatedAt(Instant.EPOCH);

        when(cursorRepository.findById(123L)).thenReturn(Optional.of(cursor));

        when(stravaActivitiesService.getActivityIds(token, 1, 7, null, true)).thenReturn(new ActivityIdPage(List.of(1L), true));
        var activity = new StravaActivityDto(1L, Instant.parse("2024-01-02T10:00:00Z"), null, 0.0, null, null, null, null, null, "Ride");
        when(stravaActivitiesService.fetchActivity(token, 1L)).thenReturn(activity);

        when(cursorRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(stravaDataSink.persistActivity(123L, activity, true)).thenReturn(1L);

        var cursorService = new StravaActivitiesCursorService(cursorRepository, java.time.Clock.systemUTC());

        var task = new ActivitiesSyncTask(
                tokenManagementService,
                stravaActivitiesService,
                stravaDataSink,
                new ActivitiesSyncSettings(15, false),
                statusHandler,
                tokenRepository,
                cursorService
        );

        // 1st tick: fetch IDs page
        task.execute(123L);
        assertEquals(StravaActivitiesCursorPhase.FETCH_DETAILS, cursor.getPhase());
        assertEquals(List.of(1L), cursor.getPendingIds());

        // 2nd tick: fetch one detail and finish
        task.execute(123L);

        verify(tokenManagementService, times(2)).ensureValidToken(token);

        verify(stravaDataSink).persistActivity(123L, activity, true);

        assertEquals(Instant.parse("2024-01-02T10:00:00Z"), status.getFetchedUntil());
        verify(statusHandler).save(status);
    }

    @Test
    void execute_setsFetchedUntilNullWhenNoActivities() {
        var token = new StravaTokenEntity(123L, "access", "refresh", Instant.EPOCH);
        when(tokenRepository.findById(123L)).thenReturn(Optional.of(token));

        var status = new ActivitiesSyncTaskStatusEntity(123L);
        when(statusHandler.getByAthleteIdOrThrow(123L)).thenReturn(status);

        var cursor = new StravaActivitiesCursorEntity();
        cursor.setAthleteId(123L);
        cursor.setDays(15);
        cursor.setUpdate(false);
        cursor.setPhase(StravaActivitiesCursorPhase.LIST_IDS);
        cursor.setNextPage(1);
        cursor.setPendingIds(List.of());
        cursor.setPendingIndex(0);
        cursor.setLastPage(false);
        cursor.setCreatedAt(Instant.EPOCH);
        cursor.setUpdatedAt(Instant.EPOCH);

        when(cursorRepository.findById(123L)).thenReturn(Optional.of(cursor));

        when(stravaActivitiesService.getActivityIds(token, 1, 15, null, false)).thenReturn(new ActivityIdPage(List.of(), true));

        when(cursorRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        doNothing().when(cursorRepository).deleteById(123L);

        var cursorService = new StravaActivitiesCursorService(cursorRepository, java.time.Clock.systemUTC());

        var task = new ActivitiesSyncTask(
                tokenManagementService,
                stravaActivitiesService,
                stravaDataSink,
                new ActivitiesSyncSettings(15, false),
                statusHandler,
                tokenRepository,
                cursorService
        );

        // 1st tick: fetch empty IDs page
        task.execute(123L);
        // 2nd tick: no details, finish
        task.execute(123L);

        assertNull(status.getFetchedUntil());
        verify(statusHandler).save(status);
    }
}
