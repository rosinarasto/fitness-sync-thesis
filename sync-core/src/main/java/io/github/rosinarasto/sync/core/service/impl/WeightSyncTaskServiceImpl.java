package io.github.rosinarasto.sync.core.service.impl;

import io.github.rosinarasto.sync.core.api.WeightSyncTaskService;
import io.github.rosinarasto.sync.core.jpa.entity.WeightSyncTaskStatusEntity;
import io.github.rosinarasto.sync.core.jpa.entity.id.SyncTaskStatusId;
import io.github.rosinarasto.sync.core.jpa.repository.WeightSyncTaskStatusRepository;
import io.github.rosinarasto.sync.core.model.SyncTaskType;
import io.github.rosinarasto.sync.core.service.SyncTaskStatusService;
import io.github.rosinarasto.sync.core.util.DeterministicJitter;
import io.github.rosinarasto.sync.core.util.Validation;

import java.time.Clock;
import java.time.Duration;
import java.util.List;

/**
 * Default {@link WeightSyncTaskService} implementation.
 */
public class WeightSyncTaskServiceImpl implements WeightSyncTaskService {

    private static final Duration INITIAL_WEIGHT_JITTER_WINDOW = Duration.ofHours(24);

    private final Clock clock;

    private final WeightSyncTaskStatusRepository weightSyncTaskStatusRepository;

    private final SyncTaskStatusService syncTaskStatusService;

    public WeightSyncTaskServiceImpl(
            Clock clock,
            WeightSyncTaskStatusRepository weightSyncTaskStatusRepository,
            SyncTaskStatusService syncTaskStatusService
    ) {
        this.clock = clock;
        this.weightSyncTaskStatusRepository = weightSyncTaskStatusRepository;
        this.syncTaskStatusService = syncTaskStatusService;
    }

    @Override
    public void initWeightSyncTask(Long athleteId) {
        validateAthleteId(athleteId);
        WeightSyncTaskStatusEntity status = new WeightSyncTaskStatusEntity(athleteId);
        status.setLastAttemptAt(clock.instant().minus(initialAttemptJitter(athleteId)));
        weightSyncTaskStatusRepository.save(status);
    }

    @Override
    public List<Long> setManualBoost() {
        var tasks = weightSyncTaskStatusRepository.findAll();
        tasks.forEach(task -> {
            task.setPriorityBoost(task.getPriorityBoost() + 1);
            reactivate(task);
        });

        weightSyncTaskStatusRepository.saveAll(tasks);

        return tasks.stream().map(task -> task.getId().getAthleteId()).toList();
    }

    @Override
    public void setManualBoostForAthlete(Long athleteId) {
        validateAthleteId(athleteId);
        var task = weightSyncTaskStatusRepository
                .findById(new SyncTaskStatusId(athleteId, SyncTaskType.WEIGHT))
                .orElseThrow(() -> new IllegalArgumentException("Weight sync task does not exist for athleteId=" + athleteId));
        task.setPriorityBoost(task.getPriorityBoost() + 1);
        reactivate(task);

        weightSyncTaskStatusRepository.save(task);
    }

    private void reactivate(WeightSyncTaskStatusEntity task) {
        syncTaskStatusService.reactivate(task);
    }

    private void validateAthleteId(Long athleteId) {
        Validation.validateAthleteId(athleteId);
    }

    private Duration initialAttemptJitter(Long athleteId) {
        return DeterministicJitter.fromId(athleteId, INITIAL_WEIGHT_JITTER_WINDOW);
    }
}
