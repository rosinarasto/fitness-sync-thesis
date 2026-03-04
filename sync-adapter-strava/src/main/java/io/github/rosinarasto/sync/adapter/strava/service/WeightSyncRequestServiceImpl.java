package io.github.rosinarasto.sync.adapter.strava.service;

import io.github.rosinarasto.sync.adapter.strava.api.WeightSyncRequestService;
import io.github.rosinarasto.sync.core.api.WeightSyncTaskService;
import org.springframework.stereotype.Service;

/**
 * Default implementation of {@link WeightSyncRequestService}.
 */
@Service
public class WeightSyncRequestServiceImpl implements WeightSyncRequestService {

    private final WeightSyncTaskService weightSyncTaskService;

    public WeightSyncRequestServiceImpl(WeightSyncTaskService weightSyncTaskService) {
        this.weightSyncTaskService = weightSyncTaskService;
    }

    @Override
    public void refreshWeights() {
        weightSyncTaskService.setManualBoost();
    }

    @Override
    public void refreshAthleteWeight(String athleteId) {
        weightSyncTaskService.setManualBoostForSubject(athleteId);
    }
}
