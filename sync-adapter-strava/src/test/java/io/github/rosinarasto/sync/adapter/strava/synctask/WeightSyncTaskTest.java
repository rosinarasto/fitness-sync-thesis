package io.github.rosinarasto.sync.adapter.strava.synctask;

import io.github.rosinarasto.sync.adapter.strava.api.StravaDataSink;
import io.github.rosinarasto.sync.adapter.strava.jpa.entity.StravaTokenEntity;
import io.github.rosinarasto.sync.adapter.strava.jpa.repository.StravaTokenRepository;
import io.github.rosinarasto.sync.adapter.strava.model.dto.StravaAthleteWeightDto;
import io.github.rosinarasto.sync.adapter.strava.service.StravaAthleteService;
import io.github.rosinarasto.sync.adapter.strava.service.TokenManagementService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WeightSyncTaskTest {

    @Mock
    TokenManagementService tokenManagementService;

    @Mock
    StravaAthleteService stravaAthleteService;

    @Mock
    StravaDataSink stravaDataSink;

    @Mock
    StravaTokenRepository tokenRepository;

    @Test
    void execute_refreshesToken_fetchesWeight_andPersists() {
        var token = new StravaTokenEntity(123L, "access", "refresh", Instant.EPOCH);
        when(tokenRepository.findById(123L)).thenReturn(Optional.of(token));

        var weight = new StravaAthleteWeightDto(123L, 75.5, LocalDate.of(2024, 1, 1));
        when(stravaAthleteService.fetchAthleteWeight(token)).thenReturn(weight);

        var task = new WeightSyncTask(
                tokenManagementService,
                stravaAthleteService,
                stravaDataSink,
                tokenRepository
        );

        task.execute(123L);

        verify(tokenManagementService).ensureValidToken(token);
        verify(stravaAthleteService).fetchAthleteWeight(token);
        verify(stravaDataSink).persistWeight(weight);
    }
}
