package io.github.rosinarasto.sync.core.service.impl;

import io.github.rosinarasto.sync.core.api.WeightSyncTaskService;
import io.github.rosinarasto.sync.core.jpa.entity.WeightSyncTaskStatusEntity;
import io.github.rosinarasto.sync.core.jpa.repository.WeightSyncTaskStatusRepository;
import io.github.rosinarasto.sync.core.util.Validation;
import java.util.List;

/**
 * Default {@link WeightSyncTaskService} implementation.
 */
public class WeightSyncTaskServiceImpl implements WeightSyncTaskService {

    private final WeightSyncTaskStatusRepository weightSyncTaskStatusRepository;

    public WeightSyncTaskServiceImpl(
            WeightSyncTaskStatusRepository weightSyncTaskStatusRepository
    ) {
        this.weightSyncTaskStatusRepository = weightSyncTaskStatusRepository;
    }

    @Override
    public void initWeightSyncTask(Long athleteId) {
        validateAthleteId(athleteId);
        weightSyncTaskStatusRepository.save(new WeightSyncTaskStatusEntity(athleteId));
    }

    @Override
    public List<Long> setManualBoost() {
        var tasks = weightSyncTaskStatusRepository.findAll();
        tasks.forEach(task -> task.setManualBoost(task.getManualBoost() + 1));

        weightSyncTaskStatusRepository.saveAll(tasks);

        return tasks.stream().map(task -> task.getId().getAthleteId()).toList();
    }

    @Override
    public void setManualBoostForAthlete(Long athleteId) {
        validateAthleteId(athleteId);
        var task = weightSyncTaskStatusRepository.findByAthleteId(athleteId)
                .orElseThrow(() -> new IllegalArgumentException("Weight sync task does not exist for athleteId=" + athleteId));
        task.setManualBoost(task.getManualBoost() + 1);

        weightSyncTaskStatusRepository.save(task);
    }

    private void validateAthleteId(Long athleteId) {
        Validation.requireNonNull(athleteId, "Athlete ID must be provided.");
        Validation.requirePositive(athleteId, "Athlete ID must be a positive number.");
    }
}
