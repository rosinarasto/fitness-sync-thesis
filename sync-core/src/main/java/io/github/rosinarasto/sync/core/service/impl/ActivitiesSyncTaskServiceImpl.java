package io.github.rosinarasto.sync.core.service.impl;

import io.github.rosinarasto.sync.core.api.ActivitiesSyncTaskService;
import io.github.rosinarasto.sync.core.jpa.entity.ActivitiesSyncTaskStatusEntity;
import io.github.rosinarasto.sync.core.jpa.entity.id.SyncTaskStatusId;
import io.github.rosinarasto.sync.core.jpa.repository.ActivitiesSyncTaskStatusRepository;
import io.github.rosinarasto.sync.core.model.SyncTaskType;
import io.github.rosinarasto.sync.core.model.TaskState;
import io.github.rosinarasto.sync.core.util.Validation;

import java.time.Duration;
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
    public List<Long> setManualBoost(Duration lookBackWindow, boolean isUpdate) {
        validateLookBackWindow(lookBackWindow);
        var tasks = activitiesSyncTaskStatusRepository.findAll();
        tasks.forEach(task -> {
            task.setManualBoost(task.getManualBoost() + 1);
            task.setOverrideLookBackWindow(lookBackWindow);
            task.setOverrideIsUpdate(isUpdate);
            reactivate(task);
        });

        activitiesSyncTaskStatusRepository.saveAll(tasks);

        return tasks.stream().map(task -> task.getId().getAthleteId()).toList();

    }

    @Override
    public void setManualBoostForAthlete(Long athleteId, Duration lookBackWindow, boolean isUpdate) {
        validateAthleteId(athleteId);
        validateLookBackWindow(lookBackWindow);
        var task = activitiesSyncTaskStatusRepository.findById(new SyncTaskStatusId(athleteId, SyncTaskType.ACTIVITIES))
                .orElseThrow(() -> new IllegalArgumentException("Activities sync task does not exist for athleteId=" + athleteId));
        task.setManualBoost(task.getManualBoost() + 1);
        task.setOverrideLookBackWindow(lookBackWindow);
        task.setOverrideIsUpdate(isUpdate);
        reactivate(task);

        activitiesSyncTaskStatusRepository.save(task);
    }

    private void reactivate(ActivitiesSyncTaskStatusEntity task) {
        task.setTaskState(TaskState.ACTIVE);
        task.setBlockedUntil(null);
        task.resetDiscoveryBackoff();
    }

    private void validateAthleteId(Long athleteId) {
        Validation.requireNonNull(athleteId, "Athlete ID must be provided.");
        Validation.requirePositive(athleteId, "Athlete ID must be a positive number.");
    }

    private void validateLookBackWindow(Duration lookBackWindow) {
        Validation.requireNonNull(lookBackWindow, "Look-back window must be provided.");
        if (lookBackWindow.isZero() || lookBackWindow.isNegative()) {
            throw new IllegalArgumentException("Look-back window must be a positive duration.");
        }
    }
}
