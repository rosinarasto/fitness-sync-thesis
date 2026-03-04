package io.github.rosinarasto.sync.core.service.impl;

import io.github.rosinarasto.sync.core.api.WeightSyncTaskService;
import io.github.rosinarasto.sync.core.jpa.entity.WeightSyncTaskStatusEntity;
import io.github.rosinarasto.sync.core.jpa.repository.WeightSyncTaskStatusRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;

/**
 * Default {@link WeightSyncTaskService} implementation.
 */
@Service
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
        var task = weightSyncTaskStatusRepository.findByAthleteId(athleteId).orElseThrow();
        task.setManualBoost(task.getManualBoost() + 1);

        weightSyncTaskStatusRepository.save(task);
    }

    private void validateAthleteId(Long athleteId) {
        Objects.requireNonNull(athleteId, "Athlete ID must be provided.");
        if (athleteId <= 0) {
            throw new IllegalArgumentException("Athlete ID must be a positive number.");
        }
    }
}
