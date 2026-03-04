package io.github.rosinarasto.sync.core.execution.statushandler.registry;

import io.github.rosinarasto.sync.core.execution.statushandler.SyncTaskStatusHandler;
import io.github.rosinarasto.sync.core.model.SyncTaskType;
import io.github.rosinarasto.sync.core.util.RegistryMaps;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * Registry for {@link SyncTaskStatusHandler} implementations.
 */
@Component
public class SyncTaskStatusHandlerRegistry {

    private final Map<SyncTaskType, SyncTaskStatusHandler> handlers;

    public SyncTaskStatusHandlerRegistry(List<SyncTaskStatusHandler> statusHandlerList) {
        this.handlers = RegistryMaps.toUnmodifiableMap(
                statusHandlerList,
                SyncTaskStatusHandler::getTaskType,
                handler -> "Duplicate SyncTaskStatusHandler implementation for task type: " + handler.getTaskType()
        );
    }

    public SyncTaskStatusHandler getOrThrow(SyncTaskType taskType) {
        SyncTaskStatusHandler handler = handlers.get(taskType);
        if (handler == null) {
            throw new IllegalStateException("No SyncTaskStatusHandler registered for " + taskType);
        }
        return handler;
    }
}

