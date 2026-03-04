package io.github.rosinarasto.sync.core.model;

/**
 * Candidate selected for execution by the sync engine.
 *
 * @param syncTaskType type of task to execute
 * @param athleteId athlete identifier
 */
public record SyncCandidate(
        SyncTaskType syncTaskType,
        Long athleteId
) {
}
