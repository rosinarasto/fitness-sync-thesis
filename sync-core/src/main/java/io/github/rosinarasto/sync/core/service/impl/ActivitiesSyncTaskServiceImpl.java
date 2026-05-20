package io.github.rosinarasto.sync.core.service.impl;

import io.github.rosinarasto.sync.core.api.ActivitiesSyncTaskService;
import io.github.rosinarasto.sync.core.jpa.entity.ActivitiesSyncTaskStatusEntity;
import io.github.rosinarasto.sync.core.jpa.entity.id.SyncTaskStatusId;
import io.github.rosinarasto.sync.core.jpa.repository.ActivitiesSyncTaskStatusRepository;
import io.github.rosinarasto.sync.core.model.SyncTaskType;
import io.github.rosinarasto.sync.core.service.SyncTaskStatusService;
import io.github.rosinarasto.sync.core.util.DeterministicJitter;
import io.github.rosinarasto.sync.core.util.Validation;

import java.time.Clock;
import java.time.Duration;
import java.util.List;

/**
 * Default {@link ActivitiesSyncTaskService} implementation.
 */
public class ActivitiesSyncTaskServiceImpl implements ActivitiesSyncTaskService {

    private static final Duration INITIAL_ACTIVITIES_JITTER_WINDOW = Duration.ofHours(24);

    private final ActivitiesSyncTaskStatusRepository activitiesSyncTaskStatusRepository;

    private final Clock clock;

    private final SyncTaskStatusService syncTaskStatusService;

    public ActivitiesSyncTaskServiceImpl(
            Clock clock,
            ActivitiesSyncTaskStatusRepository activitiesSyncTaskStatusRepository,
            SyncTaskStatusService syncTaskStatusService
    ) {
        this.clock = clock;
        this.activitiesSyncTaskStatusRepository = activitiesSyncTaskStatusRepository;
        this.syncTaskStatusService = syncTaskStatusService;
    }

    @Override
    public void initActivitiesSyncTask(Long athleteId) {
        validateAthleteId(athleteId);
        ActivitiesSyncTaskStatusEntity status = new ActivitiesSyncTaskStatusEntity(athleteId);
        status.setLastAttemptAt(clock.instant().minus(initialAttemptJitter(athleteId)));
        activitiesSyncTaskStatusRepository.save(status);
    }

    @Override
    public List<Long> setManualBoost(Duration lookBackWindow, boolean isUpdate) {
        validateLookBackWindow(lookBackWindow);
        var tasks = activitiesSyncTaskStatusRepository.findAll();
        tasks.forEach(task -> applyManualBoost(task, lookBackWindow, isUpdate));

        activitiesSyncTaskStatusRepository.saveAll(tasks);

        return tasks.stream().map(task -> task.getId().getAthleteId()).toList();

    }

    @Override
    public void setManualBoostForAthlete(Long athleteId, Duration lookBackWindow, boolean isUpdate) {
        validateAthleteId(athleteId);
        validateLookBackWindow(lookBackWindow);
        var task = activitiesSyncTaskStatusRepository
                .findById(new SyncTaskStatusId(athleteId, SyncTaskType.ACTIVITIES))
                .orElseThrow(() -> new IllegalArgumentException("Activities sync task does not exist for athleteId=" + athleteId));
        applyManualBoost(task, lookBackWindow, isUpdate);

        activitiesSyncTaskStatusRepository.save(task);
    }

    private void applyManualBoost(
            ActivitiesSyncTaskStatusEntity task,
            Duration lookBackWindow,
            boolean isUpdate
    ) {
        // A manual activities request replaces the current cursor-backed work, so cursor-derived boost must not leak.
        task.setPriorityBoost(1);
        task.setOverrideLookBackWindow(lookBackWindow);
        task.setOverrideIsUpdate(isUpdate);
        reactivate(task);
    }

    private void reactivate(ActivitiesSyncTaskStatusEntity task) {
        syncTaskStatusService.reactivate(task);
        task.resetDiscoveryBackoff();
    }

    private void validateAthleteId(Long athleteId) {
        Validation.validateAthleteId(athleteId);
    }

    private void validateLookBackWindow(Duration lookBackWindow) {
        Validation.requireNonNull(lookBackWindow, "Look-back window must be provided.");
        if (lookBackWindow.isZero() || lookBackWindow.isNegative()) {
            throw new IllegalArgumentException("Look-back window must be a positive duration.");
        }
    }

    private Duration initialAttemptJitter(Long athleteId) {
        return DeterministicJitter.fromId(athleteId, INITIAL_ACTIVITIES_JITTER_WINDOW);
    }
}
