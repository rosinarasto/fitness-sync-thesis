package io.github.rosinarasto.sync.core.execution.statushandler.registry;

import io.github.rosinarasto.sync.core.execution.statushandler.SyncTaskStatusHandler;
import io.github.rosinarasto.sync.core.model.SyncTaskType;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Registry for {@link SyncTaskStatusHandler} implementations.
 */
@Component
public class SyncTaskStatusHandlerRegistry {

    private final Map<SyncTaskType, SyncTaskStatusHandler> handlers;

    public SyncTaskStatusHandlerRegistry(List<SyncTaskStatusHandler> statusHandlerList) {
        this.handlers = statusHandlerList.stream()
                .collect(Collectors.toUnmodifiableMap(
                        SyncTaskStatusHandler::getTaskType,
                        Function.identity(),
                        (a, b) -> {
                            throw new IllegalStateException(
                                    "Duplicate SyncTaskStatusHandler implementation for task type: " + a.getTaskType()
                            );
                        }
                ));
    }

    public SyncTaskStatusHandler getOrThrow(SyncTaskType taskType) {
        SyncTaskStatusHandler handler = handlers.get(taskType);
        if (handler == null) {
            throw new IllegalStateException("No SyncTaskStatusHandler registered for " + taskType);
        }
        return handler;
    }
}

