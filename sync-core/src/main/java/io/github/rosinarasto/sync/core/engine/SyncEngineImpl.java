package io.github.rosinarasto.sync.core.engine;

import io.github.rosinarasto.sync.core.api.SyncEngine;
import io.github.rosinarasto.sync.core.execution.SyncExecutor;
import io.github.rosinarasto.sync.core.orchestration.SyncOrchestrator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.time.Duration;
/**
 * Default {@link SyncEngine} implementation.
 */
public class SyncEngineImpl implements SyncEngine {

    private static final Logger log = LoggerFactory.getLogger(SyncEngineImpl.class);

    private final SyncExecutor syncExecutor;
    private final SyncOrchestrator syncOrchestrator;

    public SyncEngineImpl(
            SyncExecutor syncExecutor,
            SyncOrchestrator syncOrchestrator
    ) {
        this.syncExecutor = syncExecutor;
        this.syncOrchestrator = syncOrchestrator;
    }

    @Override
    public void tick() {
        tick(Duration.ofSeconds(60));
    }

    @Override
    public void tick(Duration tickInterval) {
        var candidates = syncOrchestrator.computeCandidates(tickInterval);
        log.debug("Tick candidates={}", candidates.size());
        candidates.forEach(syncExecutor::execute);
    }
}
