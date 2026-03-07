package io.github.rosinarasto.sync.core.orchestration;

import java.time.Duration;
import java.util.Objects;

/**
 * Validates tick interval values provided by the embedding application.
 */
final class TickIntervalValidator {

    private TickIntervalValidator() {
    }

    static void validate(Duration tickInterval) {
        Objects.requireNonNull(tickInterval, "tickInterval must be provided");
        if (tickInterval.isZero() || tickInterval.isNegative()) {
            throw new IllegalArgumentException("tickInterval must be a positive duration");
        }
    }
}
