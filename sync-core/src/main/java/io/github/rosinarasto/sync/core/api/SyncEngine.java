package io.github.rosinarasto.sync.core.api;

import java.time.Duration;

/**
 * Main entry point for advancing the synchronization process.
 * <p>
 * A single {@link #tick(Duration)} call should perform one step of the engine (e.g. pick work and execute it)
 * without blocking indefinitely.
 */
public interface SyncEngine {

    /**
     * Advances the sync engine by one iteration.
     */
    void tick();

    /**
     * Advances the sync engine by one iteration.
     *
     * @param tickInterval expected time between calls to {@link #tick(Duration)} as driven by the main application
     */
    void tick(Duration tickInterval);
}
