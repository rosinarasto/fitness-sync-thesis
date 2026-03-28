package io.github.rosinarasto.sync.adapter.strava.service.impl;

import io.github.rosinarasto.sync.adapter.strava.service.StravaActivitiesCursorService;
import io.github.rosinarasto.sync.adapter.strava.service.StravaTokenLookupService;
import io.github.rosinarasto.sync.adapter.strava.service.validator.StravaRequestValidator;
import io.github.rosinarasto.sync.core.api.ActivitiesSyncTaskService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.util.List;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ActivitiesSyncRequestServiceImplTest {

    @Mock
    private ActivitiesSyncTaskService activitiesSyncTaskService;

    @Mock
    private StravaActivitiesCursorService cursorService;

    @Mock
    private StravaTokenLookupService tokenLookupService;

    @Mock
    private StravaRequestValidator requestValidator;

    private ActivitiesSyncRequestServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ActivitiesSyncRequestServiceImpl(
                activitiesSyncTaskService,
                cursorService,
                tokenLookupService,
                requestValidator
        );
    }

    @Test
    void refreshActivities_clearsCursorsForBoostedAthletes() {
        when(activitiesSyncTaskService.setManualBoost(Duration.ofDays(7), false)).thenReturn(List.of(1L, 2L, 3L));

        service.refreshActivities(Duration.ofDays(7), false);

        verify(cursorService).deleteAll(List.of(1L, 2L, 3L));
    }

    @Test
    void refreshAthleteActivities_clearsCursorForThatAthlete() {
        service.refreshAthleteActivities(10L, Duration.ofDays(7), true);

        verify(tokenLookupService).assertAthleteExists(10L);
        verify(activitiesSyncTaskService).setManualBoostForAthlete(10L, Duration.ofDays(7), true);
        verify(cursorService).delete(10L);
    }

    @Test
    void refreshActivities_doesNotDeleteAllWhenNoAthletesBoosted() {
        when(activitiesSyncTaskService.setManualBoost(Duration.ofDays(7), false)).thenReturn(List.of());

        service.refreshActivities(Duration.ofDays(7), false);

        verify(cursorService).deleteAll(List.of());
        verifyNoMoreInteractions(cursorService);
    }
}
