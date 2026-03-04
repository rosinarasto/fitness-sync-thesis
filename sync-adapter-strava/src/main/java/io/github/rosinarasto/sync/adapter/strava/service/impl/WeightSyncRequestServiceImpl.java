package io.github.rosinarasto.sync.adapter.strava.service.impl;

import io.github.rosinarasto.sync.adapter.strava.api.WeightSyncRequestService;
import io.github.rosinarasto.sync.adapter.strava.service.validator.StravaTokenValidator;
import io.github.rosinarasto.sync.core.api.WeightSyncTaskService;
import org.springframework.stereotype.Service;

/**
 * Default implementation of {@link WeightSyncRequestService}.
 */
@Service
public class WeightSyncRequestServiceImpl implements WeightSyncRequestService {

    private final WeightSyncTaskService weightSyncTaskService;
    private final StravaTokenValidator stravaTokenValidator;

    public WeightSyncRequestServiceImpl(
            WeightSyncTaskService weightSyncTaskService,
            StravaTokenValidator stravaTokenValidator
    ) {
        this.weightSyncTaskService = weightSyncTaskService;
        this.stravaTokenValidator = stravaTokenValidator;
    }

    @Override
    public void refreshWeights() {
        weightSyncTaskService.setManualBoost();
    }

    @Override
    public void refreshAthleteWeight(Long athleteId) {
        stravaTokenValidator.validateAthleteId(athleteId);
        weightSyncTaskService.setManualBoostForAthlete(athleteId);
    }
}
