package io.github.rosinarasto.sync.adapter.strava.service;

import io.github.rosinarasto.sync.core.api.ActivitiesSyncTaskService;
import io.github.rosinarasto.sync.core.jpa.repository.ActivitiesSyncConfigRepository;
import org.springframework.stereotype.Service;

/**
 * Service responsible for activities sync request.
 */
@Service
public class ActivitiesSyncRequestService {

    private final ActivitiesSyncTaskService activitiesSyncTaskService;

    private final ActivitiesSyncConfigRepository activitiesSyncTaskParamRepository;

    public ActivitiesSyncRequestService(
            ActivitiesSyncTaskService activitiesSyncTaskService,
            ActivitiesSyncConfigRepository activitiesSyncTaskParamRepository
    ) {
        this.activitiesSyncTaskService = activitiesSyncTaskService;
        this.activitiesSyncTaskParamRepository = activitiesSyncTaskParamRepository;
    }

    /**
     * Triggers manual activities sync for all athletes by enabling a manual boost and updating per-athlete sync params.
     *
     * @param days     how many days back to sync
     * @param isUpdate whether already-known activities should be re-processed/updated
     */
    public void refreshActivities(int days, boolean isUpdate) {
        var subjects = activitiesSyncTaskService.setManualBoost();

        var activityParams = activitiesSyncTaskParamRepository.findAllById(subjects);

        activityParams.forEach(
                activityParam -> {
                    activityParam.setUpdate(isUpdate);
                    activityParam.setDays(days);
                }
        );

        activitiesSyncTaskParamRepository.saveAll(activityParams);
    }

    /**
     * Triggers manual activities sync for a single athlete by enabling a manual boost and updating sync params.
     *
     * @param subjectId athlete/subject id
     * @param days      how many days back to sync
     * @param isUpdate  whether already-known activities should be re-processed/updated
     */
    public void refreshAthleteActivities(String subjectId, int days, boolean isUpdate) {
        activitiesSyncTaskService.setManualBoostForSubject(subjectId);

        var activityParams = activitiesSyncTaskParamRepository.findById(subjectId).orElseThrow();

        activityParams.setUpdate(isUpdate);
        activityParams.setDays(days);

        activitiesSyncTaskParamRepository.save(activityParams);
    }
}
