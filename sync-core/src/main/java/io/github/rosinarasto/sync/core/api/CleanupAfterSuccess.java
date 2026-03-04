package io.github.rosinarasto.sync.core.api;

/**
 * Hook interface for performing cleanup actions after a successful synchronization for an athlete.
 */
public interface CleanupAfterSuccess {

    /**
     * Performs cleanup for the given athlete.
     *
     * @param athleteId identifier of the athlete whose data should be cleaned up
     */
    void cleanup(Long athleteId);
}
