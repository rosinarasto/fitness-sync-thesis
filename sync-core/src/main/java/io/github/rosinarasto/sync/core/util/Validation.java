package io.github.rosinarasto.sync.core.util;

import java.util.Objects;

public final class Validation {

    private Validation() {
    }

    public static void requirePositive(long value, String message) {
        if (value <= 0) {
            throw new IllegalArgumentException(message);
        }
    }

    public static <T> T requireNonNull(T value, String message) {
        return Objects.requireNonNull(value, message);
    }
}