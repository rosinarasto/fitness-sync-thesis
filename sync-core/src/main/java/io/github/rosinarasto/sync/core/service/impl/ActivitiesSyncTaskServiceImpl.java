package io.github.rosinarasto.sync.core.service.impl;

import io.github.rosinarasto.sync.core.api.ActivitiesSyncTaskService;
import io.github.rosinarasto.sync.core.jpa.entity.ActivitiesSyncTaskStatusEntity;
import io.github.rosinarasto.sync.core.jpa.repository.ActivitiesSyncTaskStatusRepository;
import io.github.rosinarasto.sync.core.util.Validation;
import java.util.List;

/**
 * Default {@link ActivitiesSyncTaskService} implementation.
 */
public class ActivitiesSyncTaskServiceImpl implements ActivitiesSyncTaskService {

    private final ActivitiesSyncTaskStatusRepository activitiesSyncTaskStatusRepository;

    public ActivitiesSyncTaskServiceImpl(
            ActivitiesSyncTaskStatusRepository activitiesSyncTaskStatusRepository
    ) {
        this.activitiesSyncTaskStatusRepository = activitiesSyncTaskStatusRepository;
    }

    @Override
    public void initActivitiesSyncTask(Long athleteId) {
        validateAthleteId(athleteId);
        activitiesSyncTaskStatusRepository.save(new ActivitiesSyncTaskStatusEntity(athleteId));
    }

    @Override
    public List<Long> setManualBoost(int days, boolean isUpdate) {
        validateDays(days);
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
        validateAthleteId(athleteId);
        validateDays(days);
        var task = activitiesSyncTaskStatusRepository.findByAthleteId(athleteId)
                .orElseThrow(() -> new IllegalArgumentException("Activities sync task does not exist for athleteId=" + athleteId));
        task.setManualBoost(task.getManualBoost() + 1);
        task.setOverrideDays(days);
        task.setOverrideIsUpdate(isUpdate);

        activitiesSyncTaskStatusRepository.save(task);
    }

    private void validateAthleteId(Long athleteId) {
        Validation.requireNonNull(athleteId, "Athlete ID must be provided.");
        Validation.requirePositive(athleteId, "Athlete ID must be a positive number.");
    }

    private void validateDays(int days) {
        Validation.requirePositive(days, "Days must be a positive number.");
    }
}
