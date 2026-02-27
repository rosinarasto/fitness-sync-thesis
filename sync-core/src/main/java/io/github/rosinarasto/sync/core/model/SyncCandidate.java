package io.github.rosinarasto.sync.core.model;

/**
 * Candidate selected for execution by the sync engine.
 *
 * @param syncTaskType type of task to execute
 * @param subjectId subject identifier
 */
public record SyncCandidate(
        SyncTaskType syncTaskType,
        String subjectId
) {
}
