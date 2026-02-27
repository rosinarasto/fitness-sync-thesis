package io.github.rosinarasto.sync.core.api;

/**
 * Hook interface for performing cleanup actions after a successful synchronization for a subject.
 */
public interface CleanupAfterSuccess {

    /**
     * Performs cleanup for the given subject.
     *
     * @param subjectId identifier of the subject whose data should be cleaned up
     */
    void cleanup(String subjectId);
}
