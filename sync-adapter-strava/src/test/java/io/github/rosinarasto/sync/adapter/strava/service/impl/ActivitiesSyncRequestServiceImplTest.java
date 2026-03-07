package io.github.rosinarasto.sync.adapter.strava.service.impl;

import io.github.rosinarasto.sync.adapter.strava.service.StravaActivitiesCursorService;
import io.github.rosinarasto.sync.adapter.strava.service.StravaTokenLookupService;
import io.github.rosinarasto.sync.adapter.strava.service.validator.StravaRequestValidator;
import io.github.rosinarasto.sync.core.api.ActivitiesSyncTaskService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ActivitiesSyncRequestServiceImplTest {

    @Mock
    ActivitiesSyncTaskService activitiesSyncTaskService;

    @Mock
    StravaActivitiesCursorService cursorService;

    @Mock
    StravaTokenLookupService tokenLookupService;

    private final StravaRequestValidator requestValidator = new StravaRequestValidator();

    @Test
    void refreshActivities_clearsCursorsForBoostedAthletes() {
        when(activitiesSyncTaskService.setManualBoost(7, false)).thenReturn(List.of(1L, 2L, 3L));

        var service = new ActivitiesSyncRequestServiceImpl(
                activitiesSyncTaskService,
                cursorService,
                tokenLookupService,
                requestValidator
        );

        service.refreshActivities(7, false);

        verify(cursorService).deleteAll(List.of(1L, 2L, 3L));
    }

    @Test
    void refreshAthleteActivities_clearsCursorForThatAthlete() {
        var service = new ActivitiesSyncRequestServiceImpl(
                activitiesSyncTaskService,
                cursorService,
                tokenLookupService,
                requestValidator
        );

        service.refreshAthleteActivities(10L, 7, true);

        verify(tokenLookupService).assertAthleteExists(10L);
        verify(activitiesSyncTaskService).setManualBoostForAthlete(10L, 7, true);
        verify(cursorService).delete(10L);
    }

    @Test
    void refreshActivities_doesNotDeleteAllWhenNoAthletesBoosted() {
        when(activitiesSyncTaskService.setManualBoost(7, false)).thenReturn(List.of());

        var service = new ActivitiesSyncRequestServiceImpl(
                activitiesSyncTaskService,
                cursorService,
                tokenLookupService,
                requestValidator
        );

        service.refreshActivities(7, false);

        verify(cursorService).deleteAll(List.of());
        verify(cursorService, never()).delete(anyLong());
    }
}
