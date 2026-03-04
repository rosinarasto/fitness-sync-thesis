package io.github.rosinarasto.sync.core.service.impl;

import io.github.rosinarasto.sync.core.api.ActivitiesSyncTaskService;
import io.github.rosinarasto.sync.core.jpa.entity.ActivitiesSyncConfigEntity;
import io.github.rosinarasto.sync.core.jpa.entity.ActivitiesSyncTaskStatusEntity;
import io.github.rosinarasto.sync.core.jpa.repository.ActivitiesSyncConfigRepository;
import io.github.rosinarasto.sync.core.jpa.repository.ActivitiesSyncTaskStatusRepository;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Default {@link ActivitiesSyncTaskService} implementation.
 */
@Service
public class ActivitiesSyncTaskServiceImpl implements ActivitiesSyncTaskService {

    private final ActivitiesSyncConfigRepository activitiesSyncConfigRepository;
    private final ActivitiesSyncTaskStatusRepository activitiesSyncTaskStatusRepository;

    public ActivitiesSyncTaskServiceImpl(
            ActivitiesSyncConfigRepository activitiesSyncConfigRepository,
            ActivitiesSyncTaskStatusRepository activitiesSyncTaskStatusRepository
    ) {
        this.activitiesSyncConfigRepository = activitiesSyncConfigRepository;
        this.activitiesSyncTaskStatusRepository = activitiesSyncTaskStatusRepository;
    }

    @Override
    public void initActivitiesSyncTask(Long athleteId) {
        activitiesSyncTaskStatusRepository.save(new ActivitiesSyncTaskStatusEntity(athleteId));
        activitiesSyncConfigRepository.save(new ActivitiesSyncConfigEntity(athleteId));
    }

    @Override
    public List<Long> setManualBoost(int days, boolean isUpdate) {
        var tasks = activitiesSyncTaskStatusRepository.findAll();
        tasks.forEach(task -> task.setManualBoost(task.getManualBoost() + 1));

        activitiesSyncTaskStatusRepository.saveAll(tasks);

        var athleteIds = tasks.stream().map(task -> task.getId().getAthleteId()).toList();

        var activityParams = activitiesSyncConfigRepository.findAllById(athleteIds);

        activityParams.forEach(
                activityParam -> {
                    activityParam.setUpdate(isUpdate);
                    activityParam.setDays(days);
                }
        );

        activitiesSyncConfigRepository.saveAll(activityParams);

        return athleteIds;

    }

    @Override
    public void setManualBoostForAthlete(Long athleteId, int days, boolean isUpdate) {
        var task = activitiesSyncTaskStatusRepository.findByAthleteId(athleteId).orElseThrow();
        task.setManualBoost(task.getManualBoost() + 1);

        activitiesSyncTaskStatusRepository.save(task);

        var activityParams = activitiesSyncConfigRepository.findById(athleteId).orElseThrow();

        activityParams.setUpdate(isUpdate);
        activityParams.setDays(days);

        activitiesSyncConfigRepository.save(activityParams);
    }
}
