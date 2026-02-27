package io.github.rosinarasto.sync.core.execution.statushandler;

import io.github.rosinarasto.sync.core.jpa.entity.ActivitiesSyncTaskStatusEntity;
import io.github.rosinarasto.sync.core.jpa.entity.SyncTaskStatusBaseEntity;
import io.github.rosinarasto.sync.core.jpa.repository.ActivitiesSyncTaskStatusRepository;
import io.github.rosinarasto.sync.core.model.SyncTaskType;
import org.springframework.stereotype.Component;

/**
 * {@link SyncTaskStatusHandler} implementation for {@link SyncTaskType#ACTIVITIES}.
 * <p>
 * Delegates persistence operations to {@link ActivitiesSyncTaskStatusRepository}.
 */
@Component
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
    public ActivitiesSyncTaskStatusEntity getBySubjectIdOrThrow(String subjectId) {
        return repository.findBySubjectId(subjectId).orElseThrow();
    }

    @Override
    public ActivitiesSyncTaskStatusEntity save(SyncTaskStatusBaseEntity status) {
        ActivitiesSyncTaskStatusEntity entity = (ActivitiesSyncTaskStatusEntity) status;
        return repository.save(entity);
    }
}
