package io.github.rosinarasto.sync.adapter.strava.service.impl;

import io.github.rosinarasto.sync.adapter.strava.api.ActivitiesSyncRequestService;
import io.github.rosinarasto.sync.adapter.strava.service.StravaActivitiesCursorService;
import io.github.rosinarasto.sync.adapter.strava.service.StravaTokenLookupService;
import io.github.rosinarasto.sync.adapter.strava.service.validator.StravaRequestValidator;
import io.github.rosinarasto.sync.core.api.ActivitiesSyncTaskService;

import java.time.Duration;
import java.util.List;

/**
 * Default implementation of {@link ActivitiesSyncRequestService}.
 */
public class ActivitiesSyncRequestServiceImpl implements ActivitiesSyncRequestService {

    private final ActivitiesSyncTaskService activitiesSyncTaskService;
    private final StravaActivitiesCursorService cursorService;
    private final StravaTokenLookupService stravaTokenLookupService;
    private final StravaRequestValidator stravaRequestValidator;

    public ActivitiesSyncRequestServiceImpl(
            ActivitiesSyncTaskService activitiesSyncTaskService,
            StravaActivitiesCursorService cursorService,
            StravaTokenLookupService stravaTokenLookupService,
            StravaRequestValidator stravaRequestValidator
    ) {
        this.activitiesSyncTaskService = activitiesSyncTaskService;
        this.cursorService = cursorService;
        this.stravaTokenLookupService = stravaTokenLookupService;
        this.stravaRequestValidator = stravaRequestValidator;
    }

    @Override
    public void refreshActivities(Duration lookBackWindow, boolean isUpdate) {
        stravaRequestValidator.validateLookBackWindow(lookBackWindow);
        List<Long> boosted = activitiesSyncTaskService.setManualBoost(lookBackWindow, isUpdate);
        cursorService.deleteAll(boosted);
    }

    @Override
    public void refreshAthleteActivities(Long athleteId, Duration lookBackWindow, boolean isUpdate) {
        stravaTokenLookupService.assertAthleteExists(athleteId);
        stravaRequestValidator.validateLookBackWindow(lookBackWindow);
        activitiesSyncTaskService.setManualBoostForAthlete(athleteId, lookBackWindow, isUpdate);
        cursorService.delete(athleteId);
    }
}
