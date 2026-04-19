package io.github.rosinarasto.sync.core.execution.statushandler;

import io.github.rosinarasto.sync.core.jpa.entity.ActivitiesSyncTaskStatusEntity;
import io.github.rosinarasto.sync.core.jpa.entity.SyncTaskStatusBaseEntity;
import io.github.rosinarasto.sync.core.jpa.repository.ActivitiesSyncTaskStatusRepository;
import io.github.rosinarasto.sync.core.model.SyncTaskType;
/**
 * {@link SyncTaskStatusHandler} implementation for {@link SyncTaskType#ACTIVITIES}.
 * <p>
 * Delegates persistence operations to {@link ActivitiesSyncTaskStatusRepository}.
 */
public class ActivitiesSyncTaskStatusHandler implements SyncTaskStatusHandler {

    private final ActivitiesSyncTaskStatusRepository repository;

    public ActivitiesSyncTaskStatusHandler(ActivitiesSyncTaskStatusRepository repository) {
        this.repository = repository;
    }

    @Override
    public SyncTaskType getTaskType() {
        return SyncTaskType.ACTIVITIES;
    }

    @Override
    public ActivitiesSyncTaskStatusEntity getByAthleteIdOrThrow(Long athleteId) {
        return repository
                .findByAthleteId(athleteId)
                .orElseThrow(() -> new IllegalStateException("Activities sync status does not exist for athleteId=" + athleteId));
    }

    @Override
    public ActivitiesSyncTaskStatusEntity save(SyncTaskStatusBaseEntity status) {
        ActivitiesSyncTaskStatusEntity entity = (ActivitiesSyncTaskStatusEntity) status;
        return repository.save(entity);
    }

    @Override
    public void onSuccess(SyncTaskStatusBaseEntity status) {
        ActivitiesSyncTaskStatusEntity entity = (ActivitiesSyncTaskStatusEntity) status;
        if (entity.getNextBlockedUntilHint() != null) {
            entity.setBlockedUntil(entity.getNextBlockedUntilHint());
            entity.clearNextBlockedUntilHint();
        }
        if (entity.getNextPriorityBoostHint() != null) {
            entity.setPriorityBoost(entity.getNextPriorityBoostHint());
            entity.clearNextPriorityBoostHint();
        }
    }
}
