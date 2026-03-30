package io.github.rosinarasto.sync.core.model;

import io.github.rosinarasto.sync.core.api.SyncTask;
import io.github.rosinarasto.sync.core.execution.statushandler.SyncTaskStatusHandler;

/**
 * Resolved candidate selected for execution by the sync engine.
 *
 * @param syncTaskType type of task to execute
 * @param athleteId athlete identifier
 * @param syncTask resolved sync task implementation
 * @param statusHandler resolved status handler for the task type
 */
public record ExecutableSyncCandidate(
        SyncTaskType syncTaskType,
        Long athleteId,
        SyncTask syncTask,
        SyncTaskStatusHandler statusHandler
) {
}