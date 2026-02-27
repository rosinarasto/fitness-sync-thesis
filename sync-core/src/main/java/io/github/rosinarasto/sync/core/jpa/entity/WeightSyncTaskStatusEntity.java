package io.github.rosinarasto.sync.core.jpa.entity;

import io.github.rosinarasto.sync.core.model.SyncTaskType;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/**
 * Sync task status entity for the {@link SyncTaskType#WEIGHT} task type.
 */
@Entity
@DiscriminatorValue("WEIGHT")
public class WeightSyncTaskStatusEntity extends SyncTaskStatusBaseEntity {

    protected WeightSyncTaskStatusEntity() {
    }

    public WeightSyncTaskStatusEntity(String subjectId) {
        super(subjectId, SyncTaskType.WEIGHT);
    }
}
