package io.github.rosinarasto.sync.core.service.impl;

import io.github.rosinarasto.sync.core.api.ActivitiesSyncTaskService;
import io.github.rosinarasto.sync.core.jpa.entity.ActivitiesSyncTaskStatusEntity;
import io.github.rosinarasto.sync.core.jpa.repository.ActivitiesSyncTaskStatusRepository;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Default {@link ActivitiesSyncTaskService} implementation.
 */
@Service
public class ActivitiesSyncTaskServiceImpl implements ActivitiesSyncTaskService {

    private final ActivitiesSyncTaskStatusRepository activitiesSyncTaskStatusRepository;

    public ActivitiesSyncTaskServiceImpl(
            ActivitiesSyncTaskStatusRepository activitiesSyncTaskStatusRepository
    ) {
        this.activitiesSyncTaskStatusRepository = activitiesSyncTaskStatusRepository;
    }

    @Override
    public void initActivitiesSyncTask(Long athleteId) {
        activitiesSyncTaskStatusRepository.save(new ActivitiesSyncTaskStatusEntity(athleteId));
    }

    @Override
    public List<Long> setManualBoost(int days, boolean isUpdate) {
        var tasks = activitiesSyncTaskStatusRepository.findAll();
        tasks.forEach(task -> {
            task.setManualBoost(task.getManualBoost() + 1);
            task.setOverrideDays(days);
            task.setOverrideIsUpdate(isUpdate);
        });

        activitiesSyncTaskStatusRepository.saveAll(tasks);

        return tasks.stream().map(task -> task.getId().getAthleteId()).toList();

    }

    @Override
    public void setManualBoostForAthlete(Long athleteId, int days, boolean isUpdate) {
        var task = activitiesSyncTaskStatusRepository.findByAthleteId(athleteId).orElseThrow();
        task.setManualBoost(task.getManualBoost() + 1);
        task.setOverrideDays(days);
        task.setOverrideIsUpdate(isUpdate);

        activitiesSyncTaskStatusRepository.save(task);
    }
}
