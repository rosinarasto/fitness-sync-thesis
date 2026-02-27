package io.github.rosinarasto.sync.adapter.strava.service;

import io.github.rosinarasto.sync.core.api.WeightSyncTaskService;
import org.springframework.stereotype.Service;

/**
 * Service responsible for weight sync request.
 */
@Service
public class WeightSyncRequestService {

    private final WeightSyncTaskService weightSyncTaskService;

    public WeightSyncRequestService(
            WeightSyncTaskService weightSyncTaskService
    ) {
        this.weightSyncTaskService = weightSyncTaskService;
    }

    /**
     * Triggers manual weight sync for all athletes.
     */
    public void refreshWeights() {
        weightSyncTaskService.setManualBoost();
    }

    /**
     * Triggers manual weight sync for a single athlete.
     *
     * @param subjectId athlete/subject id
     */
    public void refreshAthleteWeight(String subjectId) {
        weightSyncTaskService.setManualBoostForSubject(subjectId);
    }
}
