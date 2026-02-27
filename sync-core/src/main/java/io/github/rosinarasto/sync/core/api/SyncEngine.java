package io.github.rosinarasto.sync.core.api;

/**
 * Main entry point for advancing the synchronization process.
 * <p>
 * A single {@link #tick()} call should perform one step of the engine (e.g. pick work and execute it)
 * without blocking indefinitely.
 */
public interface SyncEngine {

    /**
     * Advances the sync engine by one iteration.
     */
    void tick();
}
