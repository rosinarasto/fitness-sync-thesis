package io.github.rosinarasto.sync.adapter.strava.synctask;

import io.github.rosinarasto.sync.adapter.strava.api.StravaDataSink;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaTokenEntity;
import io.github.rosinarasto.sync.adapter.strava.jpa.repository.StravaTokenRepository;
import io.github.rosinarasto.sync.adapter.strava.model.dto.StravaActivityBatch;
import io.github.rosinarasto.sync.adapter.strava.model.dto.StravaActivityDto;
import io.github.rosinarasto.sync.adapter.strava.service.StravaActivitiesService;
import io.github.rosinarasto.sync.adapter.strava.service.TokenManagementService;
import io.github.rosinarasto.sync.core.config.settings.ActivitiesSyncSettings;
import io.github.rosinarasto.sync.core.execution.statushandler.ActivitiesSyncTaskStatusHandler;
import io.github.rosinarasto.sync.core.jpa.entity.ActivitiesSyncTaskStatusEntity;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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

    @Test
    void execute_usesOverridesWhenSet_andStoresLatestFetchedUntil() {
        var token = new StravaTokenEntity(123L, "access", "refresh", Instant.EPOCH);
        when(tokenRepository.findById(123L)).thenReturn(Optional.of(token));

        var status = new ActivitiesSyncTaskStatusEntity(123L);
        status.setOverrideDays(7);
        status.setOverrideIsUpdate(true);
        when(statusHandler.getByAthleteIdOrThrow(123L)).thenReturn(status);

        when(stravaActivitiesService.getActivityIds(token, 7, null, true)).thenReturn(List.of(1L, 2L));

        var activities = List.of(
                new StravaActivityDto(1L, Instant.parse("2024-01-01T10:00:00Z"), null, 0.0, null, null, null, null, null, "Run"),
                new StravaActivityDto(2L, Instant.parse("2024-01-02T10:00:00Z"), null, 0.0, null, null, null, null, null, "Ride"),
                // null start date should be ignored when computing latest
                new StravaActivityDto(3L, null, null, 0.0, null, null, null, null, null, "Walk")
        );
        when(stravaActivitiesService.fetchActivities(token, List.of(1L, 2L))).thenReturn(activities);

        when(stravaDataSink.persistActivities(any())).thenReturn(2L);

        var task = new ActivitiesSyncTask(
                tokenManagementService,
                stravaActivitiesService,
                stravaDataSink,
                new ActivitiesSyncSettings(15, false),
                statusHandler,
                tokenRepository
        );

        task.execute(123L);

        verify(tokenManagementService).ensureValidToken(token);

        // Persist batch should use override isUpdate=true
        ArgumentCaptor<StravaActivityBatch> batchCaptor = ArgumentCaptor.forClass(StravaActivityBatch.class);
        verify(stravaDataSink).persistActivities(batchCaptor.capture());
        assertEquals(123L, batchCaptor.getValue().athleteId());
        assertEquals(activities, batchCaptor.getValue().activities());
        assertEquals(true, batchCaptor.getValue().isUpdate());

        // Latest instant should be 2024-01-02
        assertEquals(Instant.parse("2024-01-02T10:00:00Z"), status.getFetchedUntil());
        verify(statusHandler).save(status);
    }

    @Test
    void execute_setsFetchedUntilNullWhenNoActivities() {
        var token = new StravaTokenEntity(123L, "access", "refresh", Instant.EPOCH);
        when(tokenRepository.findById(123L)).thenReturn(Optional.of(token));

        var status = new ActivitiesSyncTaskStatusEntity(123L);
        when(statusHandler.getByAthleteIdOrThrow(123L)).thenReturn(status);

        when(stravaActivitiesService.getActivityIds(token, 15, null, false)).thenReturn(List.of());
        when(stravaActivitiesService.fetchActivities(token, List.of())).thenReturn(List.of());
        when(stravaDataSink.persistActivities(any())).thenReturn(0L);

        var task = new ActivitiesSyncTask(
                tokenManagementService,
                stravaActivitiesService,
                stravaDataSink,
                new ActivitiesSyncSettings(15, false),
                statusHandler,
                tokenRepository
        );

        task.execute(123L);

        assertNull(status.getFetchedUntil());
        verify(statusHandler).save(status);
    }
}
