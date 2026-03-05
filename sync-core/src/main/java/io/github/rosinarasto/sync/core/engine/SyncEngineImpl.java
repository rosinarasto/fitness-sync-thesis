package io.github.rosinarasto.sync.core.engine;

import io.github.rosinarasto.sync.core.api.SyncEngine;
import io.github.rosinarasto.sync.core.execution.SyncExecutor;
import io.github.rosinarasto.sync.core.orchestration.SyncOrchestrator;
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

    public void tick() {
        syncOrchestrator.computeCandidates().forEach(syncExecutor::execute);
    }
}
