package io.github.rosinarasto.sync.core.execution.statushandler;

import io.github.rosinarasto.sync.core.jpa.entity.SyncTaskStatusBaseEntity;
import io.github.rosinarasto.sync.core.jpa.entity.WeightSyncTaskStatusEntity;
import io.github.rosinarasto.sync.core.jpa.repository.WeightSyncTaskStatusRepository;
import io.github.rosinarasto.sync.core.model.SyncTaskType;
import org.springframework.stereotype.Component;

/**
 * {@link SyncTaskStatusHandler} implementation for {@link SyncTaskType#WEIGHT}.
 * <p>
 * Delegates persistence operations to {@link WeightSyncTaskStatusRepository}.
 */
@Component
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
    public WeightSyncTaskStatusEntity getBySubjectIdOrThrow(String subjectId) {
        return repository.findBySubjectId(subjectId).orElseThrow();
    }

    @Override
    public WeightSyncTaskStatusEntity save(SyncTaskStatusBaseEntity status) {
        WeightSyncTaskStatusEntity entity = (WeightSyncTaskStatusEntity) status;
        return repository.save(entity);
    }
}
