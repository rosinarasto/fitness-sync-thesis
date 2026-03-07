package io.github.rosinarasto.sync.core.engine;

import io.github.rosinarasto.sync.core.api.SyncEngine;
import io.github.rosinarasto.sync.core.execution.SyncExecutor;
import io.github.rosinarasto.sync.core.orchestration.SyncOrchestrator;
import java.time.Duration;
/**
 * Default {@link SyncEngine} implementation.
 */
public class SyncEngineImpl implements SyncEngine {

    private final SyncExecutor syncExecutor;
    private final SyncOrchestrator syncOrchestrator;

    public SyncEngineImpl(
            SyncExecutor syncExecutor,
            SyncOrchestrator syncOrchestrator
    ) {
        this.syncExecutor = syncExecutor;
        this.syncOrchestrator = syncOrchestrator;
    }

    public void tick(Duration tickInterval) {
        syncOrchestrator.computeCandidates(tickInterval).forEach(syncExecutor::execute);
    }
}
