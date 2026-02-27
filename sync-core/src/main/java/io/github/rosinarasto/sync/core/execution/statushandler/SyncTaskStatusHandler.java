package io.github.rosinarasto.sync.core.execution.statushandler;

import io.github.rosinarasto.sync.core.jpa.entity.SyncTaskStatusBaseEntity;
import io.github.rosinarasto.sync.core.model.SyncTaskType;

/**
 * Strategy for task-type specific sync status persistence.
 *
 * <p>This keeps the sync execution flow free of task-type branching when we have
 * one entity/repository per {@link SyncTaskType}.
 */
public interface SyncTaskStatusHandler {

    SyncTaskType getTaskType();

    SyncTaskStatusBaseEntity getBySubjectIdOrThrow(String subjectId);

    SyncTaskStatusBaseEntity save(SyncTaskStatusBaseEntity status);
}
