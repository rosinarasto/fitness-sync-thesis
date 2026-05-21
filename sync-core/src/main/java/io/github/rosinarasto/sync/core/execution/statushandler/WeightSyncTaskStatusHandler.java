package io.github.rosinarasto.sync.core.execution.statushandler;

import io.github.rosinarasto.sync.core.jpa.entity.SyncTaskStatusBaseEntity;
import io.github.rosinarasto.sync.core.jpa.entity.WeightSyncTaskStatusEntity;
import io.github.rosinarasto.sync.core.jpa.repository.WeightSyncTaskStatusRepository;
import io.github.rosinarasto.sync.core.model.SyncTaskType;
/**
 * {@link SyncTaskStatusHandler} implementation for {@link SyncTaskType#WEIGHT}.
 * <p>
 * Delegates persistence operations to {@link WeightSyncTaskStatusRepository}.
 */
public class WeightSyncTaskStatusHandler implements SyncTaskStatusHandler {

    private final WeightSyncTaskStatusRepository repository;

    public WeightSyncTaskStatusHandler(WeightSyncTaskStatusRepository repository) {
        this.repository = repository;
    }

    @Override
    public SyncTaskType getTaskType() {
        return SyncTaskType.WEIGHT;
    }

    @Override
    public WeightSyncTaskStatusEntity getByAthleteIdOrThrow(Long athleteId) {
        return repository.findByAthleteId(athleteId)
                .orElseThrow(() -> new IllegalStateException("Weight sync status does not exist for athleteId=" + athleteId));
    }

    @Override
    public WeightSyncTaskStatusEntity save(SyncTaskStatusBaseEntity status) {
        WeightSyncTaskStatusEntity entity = (WeightSyncTaskStatusEntity) status;
        return repository.save(entity);
    }

    @Override
    public void onSuccess(SyncTaskStatusBaseEntity status) {
        status.setPriorityBoost(0);
    }
}
