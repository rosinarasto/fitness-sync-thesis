package io.github.rosinarasto.sync.core.util;

import java.time.Duration;
import java.util.Objects;

/**
 * Validates tick interval values provided by the embedding application.
 */
public final class TickIntervalValidator {

    private TickIntervalValidator() {
    }

    public static void validate(Duration tickInterval) {
        Objects.requireNonNull(tickInterval, "tickInterval must be provided");
        if (tickInterval.isZero() || tickInterval.isNegative()) {
            throw new IllegalArgumentException("tickInterval must be a positive duration");
        }
    }
}
