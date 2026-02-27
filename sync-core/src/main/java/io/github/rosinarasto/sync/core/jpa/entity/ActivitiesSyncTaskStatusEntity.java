package io.github.rosinarasto.sync.core.jpa.entity;

import io.github.rosinarasto.sync.core.model.SyncTaskType;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/**
 * Sync task status entity for the {@link SyncTaskType#ACTIVITIES} task type.
 */
@Entity
@DiscriminatorValue("ACTIVITIES")
public class ActivitiesSyncTaskStatusEntity extends SyncTaskStatusBaseEntity {

    protected ActivitiesSyncTaskStatusEntity() {
    }

    public ActivitiesSyncTaskStatusEntity(String subjectId) {
        super(subjectId, SyncTaskType.ACTIVITIES);
    }
}
